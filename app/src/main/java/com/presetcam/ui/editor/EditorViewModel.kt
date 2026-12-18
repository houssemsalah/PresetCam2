package com.presetcam.ui.editor

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.presetcam.ai.DeviceProfiler
import com.presetcam.ai.ModelStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.AcceptedModel
import com.presetcam.domain.ai.DeviceGate
import com.presetcam.domain.ai.GateDecision
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.ai.RejectedModel
import com.presetcam.domain.edit.BrushPoint
import com.presetcam.domain.edit.EditHistory
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.EditorTab
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.edit.MaskTarget
import com.presetcam.domain.edit.Stroke
import com.presetcam.domain.edit.ToolKind
import com.presetcam.domain.edit.ToolMode
import com.presetcam.domain.edit.ToolSession
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.processing.FaceFinder
import com.presetcam.processing.PhotoEditor
import com.presetcam.processing.RenderResult
import com.presetcam.processing.StepReport
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The model library as the editor sees it. */
sealed interface Library {
    data object Loading : Library
    data object NotPublished : Library
    data class Offline(val reason: String) : Library
    data class Ready(val fromCache: Boolean) : Library
}

data class ModelRow(
    val model: AcceptedModel,
    val installed: Boolean,
    val downloaded: Float? = null,
    val error: String? = null,
)

/** A full-resolution render of the zoomed-in part of the photo, in original pixels. */
class DetailPatch(val bitmap: Bitmap, val area: Box)

data class EditorState(
    val source: Uri? = null,
    val loading: Boolean = false,
    val preview: Bitmap? = null,
    val before: Bitmap? = null,
    val originalWidth: Int = 0,
    val originalHeight: Int = 0,
    val tab: EditorTab = EditorTab.PORTRAIT,
    val session: ToolSession? = null,
    val eraser: Boolean = false,
    /** 0..1, mapped to a brush radius on screen. */
    val brushSize: Float = 0.45f,
    val history: EditHistory = EditHistory(),
    val faces: Int = 0,
    val busy: String? = null,
    val progress: Float? = null,
    /** Why the open tool changed nothing, shown in its panel. */
    val toolNote: String? = null,
    val detail: DetailPatch? = null,
    val message: String? = null,
    val library: Library = Library.Loading,
    val models: List<ModelRow> = emptyList(),
    val rejected: List<RejectedModel> = emptyList(),
    val usedMb: Int = 0,
    val saving: Boolean = false,
    val showModels: Boolean = false,
) {
    /** The installed model for each AI task. */
    val installed: Map<ModelTask, AcceptedModel>
        get() = models.filter { it.installed }.associate { it.model.spec.task to it.model }

    val canUndo: Boolean get() = session?.canUndoStroke ?: history.canUndo
    val canRedo: Boolean get() = session?.canRedoStroke ?: history.canRedo

    /** Why [tool] cannot be opened now, or null. */
    fun unavailable(tool: EditTool): String? {
        val task = tool.modelTask
        return when {
            source == null -> "Open a photo first"
            !tool.manual && tool.kind != ToolKind.AI && tool.kind != ToolKind.ADJUST && faces == 0 ->
                "No face found in this photo, so ${tool.label} can't work"
            task != null && models.none { it.model.spec.task == task } -> when (library) {
                Library.NotPublished -> "The AI models aren't online yet"
                is Library.Offline -> "Connect to the internet once to get the AI models"
                else -> "No model for this yet"
            }
            task != null && task !in installed -> "Download its model first: tap Models"
            else -> history.refusal(tool)
        }
    }
}

/**
 * The photo editor: the original photo, the committed edit recipe, the tool that is open (not
 * yet in the recipe), and the rendered preview. Every change re-renders from the original;
 * the committed edits are cached, so moving the open tool's slider only renders that tool.
 */
class EditorViewModel(
    private val context: Context,
    private val store: ModelStore,
    private val editor: PhotoEditor,
    private val profiler: DeviceProfiler,
    private val diagnostics: DiagnosticsLog,
) : ViewModel() {
    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private var original: Bitmap? = null
    private var originalFaces: List<FaceLandmarks> = emptyList()
    private var renderJob: Job? = null
    private var detailJob: Job? = null
    private var detailArea: Box? = null
    private val downloads = mutableMapOf<String, Job>()
    private var previewBase: RenderResult? = null
    private var committed: Pair<List<EditStep>, RenderResult>? = null
    private var aiPrefix: Pair<List<EditStep>, RenderResult>? = null

    init {
        refreshLibrary(refresh = true)
    }

    fun refreshLibrary(refresh: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(library = Library.Loading) }
            when (val result = store.manifest(refresh)) {
                is ModelStore.ManifestResult.Ready -> _state.update { s ->
                    s.copy(
                        library = Library.Ready(result.fromCache),
                        models = result.check.accepted.map { m -> ModelRow(m, store.isInstalled(m)) },
                        rejected = result.check.rejected,
                        usedMb = (store.usedBytes() / MB).toInt(),
                    )
                }
                ModelStore.ManifestResult.NotPublished -> _state.update { it.copy(library = Library.NotPublished) }
                is ModelStore.ManifestResult.Offline -> _state.update { it.copy(library = Library.Offline(result.reason)) }
            }
        }
    }

    fun download(id: String) {
        val row = _state.value.models.firstOrNull { it.model.spec.id == id } ?: return
        if (downloads[id]?.isActive == true) return
        downloads[id] = viewModelScope.launch {
            updateRow(id) { it.copy(downloaded = 0f, error = null) }
            try {
                store.download(row.model) { done, total -> updateRow(id) { r -> r.copy(downloaded = if (total > 0) done.toFloat() / total else 0f) } }
                updateRow(id) { it.copy(installed = true, downloaded = null) }
                _state.update { it.copy(usedMb = (store.usedBytes() / MB).toInt()) }
            } catch (e: CancellationException) {
                updateRow(id) { it.copy(downloaded = null) }
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Download of $id failed: ${e.message}")
                updateRow(id) { it.copy(downloaded = null, error = e.message ?: "Download failed") }
            }
        }
    }

    fun cancelDownload(id: String) {
        downloads.remove(id)?.cancel()
    }

    fun deleteModel(id: String) {
        val row = _state.value.models.firstOrNull { it.model.spec.id == id } ?: return
        editor.releaseModels()
        store.delete(row.model)
        committed = null
        aiPrefix = null
        updateRow(id) { it.copy(installed = false, downloaded = null, error = null) }
        _state.update { it.copy(usedMb = (store.usedBytes() / MB).toInt()) }
        rerender(0)
    }

    private fun updateRow(id: String, change: (ModelRow) -> ModelRow) {
        _state.update { s -> s.copy(models = s.models.map { if (it.model.spec.id == id) change(it) else it }) }
    }

    fun open(uri: Uri) {
        renderJob?.cancel()
        detailJob?.cancel()
        previewBase = null
        committed = null
        aiPrefix = null
        detailArea = null
        _state.update {
            EditorState(source = uri, loading = true, library = it.library, models = it.models, rejected = it.rejected, usedMb = it.usedMb, tab = it.tab, brushSize = it.brushSize)
        }
        viewModelScope.launch {
            try {
                val bitmap = editor.load(uri)
                original = bitmap
                originalFaces = editor.findFaces(bitmap)
                _state.update { it.copy(loading = false, faces = originalFaces.size, originalWidth = bitmap.width, originalHeight = bitmap.height) }
                rerender(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Could not open the photo: ${e.message}")
                _state.update { it.copy(loading = false, source = null, message = "Could not open this photo: ${e.message}") }
            }
        }
    }

    fun selectTab(tab: EditorTab) = _state.update { it.copy(tab = tab) }

    fun showModels(show: Boolean) {
        _state.update { it.copy(showModels = show) }
        if (show && _state.value.library !is Library.Ready) refreshLibrary(refresh = true)
    }

    /** Opens [tool] as a live, not-yet-applied edit. */
    fun openTool(tool: EditTool) {
        val s = _state.value
        s.unavailable(tool)?.let { reason ->
            _state.update { it.copy(message = reason) }
            if (tool.kind == ToolKind.AI && s.source != null && tool.modelTask !in s.installed) showModels(true)
            return
        }
        gateFor(tool)?.let { reason ->
            _state.update { it.copy(message = reason) }
            return
        }
        // With no face to work from, face tools start in Manual so they still do something.
        val mode = if (tool.manual && s.faces == 0 && tool.kind != ToolKind.ADJUST) ToolMode.MANUAL else ToolMode.AUTO
        val session = ToolSession(EditStep.of(tool, mode))
        _state.update { it.copy(session = session, eraser = false, toolNote = null) }
        rerender(0)
    }

    fun setIntensity(value: Int) = updateSession(SLIDER_DEBOUNCE_MS) { it.withIntensity(value) }

    fun setMode(mode: ToolMode) {
        _state.update { it.copy(eraser = false) }
        updateSession(0) { it.withMode(mode) }
    }

    fun setMask(mask: MaskTarget) = updateSession(0) { it.withMask(mask) }

    fun setBrushSize(size: Float) = _state.update { it.copy(brushSize = size.coerceIn(0f, 1f)) }

    fun setEraser(on: Boolean) = _state.update { it.copy(eraser = on) }

    /** A finished brush stroke, in original pixels. */
    fun addStroke(points: List<BrushPoint>, radius: Float) {
        val s = _state.value
        val session = s.session ?: return
        if (session.step.mode != ToolMode.MANUAL || points.isEmpty()) return
        val erase = s.eraser
        updateSession(0) { it.addStroke(Stroke(points, radius, erase)) }
    }

    fun undo() {
        val s = _state.value
        if (s.session != null) updateSession(0) { it.undoStroke() } else setHistory(s.history.undo())
    }

    fun redo() {
        val s = _state.value
        if (s.session != null) updateSession(0) { it.redoStroke() } else setHistory(s.history.redo())
    }

    /** Adds the open tool's edit to the photo. */
    fun applyTool() {
        val s = _state.value
        val session = s.session ?: return
        val step = session.step
        if (step.isNoOp) {
            _state.update { it.copy(session = null, toolNote = null) }
            rerender(0)
            return
        }
        val reason = s.history.refusal(step.tool)
        if (reason != null) {
            _state.update { it.copy(message = reason) }
            return
        }
        _state.update { it.copy(session = null, toolNote = null, history = it.history.add(step)) }
        rerender(0)
    }

    /** Closes the open tool without changing the photo. */
    fun cancelTool() {
        if (_state.value.session == null) return
        _state.update { it.copy(session = null, toolNote = null) }
        rerender(0)
    }

    /** The part of the photo the user has zoomed into (original pixels), or null when not zoomed. */
    fun requestDetail(area: Box?) {
        detailArea = area
        detailJob?.cancel()
        if (area == null) {
            _state.update { it.copy(detail = null) }
            return
        }
        renderDetail(DETAIL_DELAY_MS)
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    private fun updateSession(delayMs: Long, change: (ToolSession) -> ToolSession) {
        val session = _state.value.session ?: return
        val next = runCatching { change(session) }.getOrElse { e ->
            _state.update { it.copy(message = e.message) }
            return
        }
        _state.update { it.copy(session = next) }
        rerender(delayMs)
    }

    private fun setHistory(history: EditHistory) {
        _state.update { it.copy(history = history) }
        rerender(0)
    }

    /** Memory and size check for an AI tool on the full photo, before it is opened. */
    private fun gateFor(tool: EditTool): String? {
        val task = tool.modelTask ?: return null
        val model = _state.value.installed[task] ?: return null
        val photo = original ?: return null
        val scale = _state.value.history.scale
        return when (val d = DeviceGate.decide(model, profiler.profile(), photo.width * scale, photo.height * scale)) {
            is GateDecision.Blocked -> d.reason
            is GateDecision.Allowed -> null
        }
    }

    private fun rerender(delayMs: Long) {
        val photo = original ?: return
        renderJob?.cancel()
        detailJob?.cancel()
        renderJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            val s = _state.value
            try {
                val base = withContext(Dispatchers.Default) { previewBaseOf(photo) }
                _state.update { it.copy(busy = "Rendering", progress = null) }
                val done = committedRender(base, s.history.steps)
                val pending = s.session?.step?.takeIf { !it.isNoOp }
                var note: String? = null
                val shown = if (pending == null) {
                    done.bitmap
                } else {
                    val r = editor.render(done.bitmap, done.frame, done.faces, listOf(pending), s.installed, checkIdentity = false, progress = ::onProgress)
                    note = r.reports.firstOrNull()?.takeIf { !it.applied }?.note
                    r.bitmap
                }
                _state.update { it.copy(preview = shown, before = base.bitmap, busy = null, progress = null, toolNote = note) }
                if (detailArea != null) renderDetail(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Render failed: ${e.message}")
                _state.update { it.copy(busy = null, progress = null, message = "Could not render: ${e.message}") }
            }
        }
    }

    private fun onProgress(label: String, f: Float) = _state.update { it.copy(busy = label, progress = f) }

    /** The committed steps on the preview, cached; AI results are cached by recipe prefix too. */
    private suspend fun committedRender(base: RenderResult, steps: List<EditStep>): RenderResult {
        committed?.takeIf { it.first == steps }?.let { return it.second }
        val installed = _state.value.installed
        val lastAi = steps.indexOfLast { it.tool.kind == ToolKind.AI }
        val result = if (lastAi < 0) {
            editor.render(base.bitmap, base.frame, base.faces, steps, installed, checkIdentity = false, progress = ::onProgress)
        } else {
            val prefix = steps.take(lastAi + 1)
            val ai = aiPrefix?.takeIf { it.first == prefix }?.second
                ?: editor.render(base.bitmap, base.frame, base.faces, prefix, installed, checkIdentity = true, progress = ::onProgress)
                    .also { aiPrefix = prefix to it }
            editor.render(ai.bitmap, ai.frame, ai.faces, steps.drop(lastAi + 1), installed, checkIdentity = false, progress = ::onProgress)
        }
        committed = steps to result
        return result
    }

    private fun previewBaseOf(photo: Bitmap): RenderResult = previewBase ?: run {
        val small = editor.downscale(photo, PREVIEW_LONG_SIDE)
        val k = small.width.toFloat() / photo.width
        RenderResult(small, originalFaces.map { FaceFinder.scaled(it, k) }, Frame(0f, 0f, k), emptyList()).also { previewBase = it }
    }

    /**
     * Renders the zoomed-in area from the full-resolution original, at about screen size, so
     * fine detail and brush edges can be judged at 100% and beyond.
     */
    private fun renderDetail(delayMs: Long) {
        val photo = original ?: return
        val area = detailArea ?: return
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            val s = _state.value
            val left = area.left.roundToInt().coerceIn(0, photo.width - 1)
            val top = area.top.roundToInt().coerceIn(0, photo.height - 1)
            val right = area.right.roundToInt().coerceIn(left + 1, photo.width)
            val bottom = area.bottom.roundToInt().coerceIn(top + 1, photo.height)
            val w = right - left
            val h = bottom - top
            val k = min(1f, DETAIL_LONG_SIDE.toFloat() / max(w, h))
            // Below 1.3x the preview already shows the detail; no patch needed.
            val previewScale = previewBase?.frame?.scale ?: 1f
            if (k < previewScale * 1.3f) {
                _state.update { it.copy(detail = null) }
                return@launch
            }
            try {
                val crop = withContext(Dispatchers.Default) {
                    val c = Bitmap.createBitmap(photo, left, top, w, h)
                    if (k >= 1f) c.copy(Bitmap.Config.ARGB_8888, true) else Bitmap.createScaledBitmap(c, (w * k).roundToInt().coerceAtLeast(1), (h * k).roundToInt().coerceAtLeast(1), true)
                }
                val faces = originalFaces.map { FaceFinder.scaled(it.translated(-left.toFloat(), -top.toFloat()), k) }
                val steps = s.history.steps + listOfNotNull(s.session?.step?.takeIf { !it.isNoOp })
                val r = editor.render(crop, Frame(left.toFloat(), top.toFloat(), k, photo.width.toFloat(), photo.height.toFloat()), faces, steps, s.installed, checkIdentity = false)
                _state.update { it.copy(detail = DetailPatch(r.bitmap, Box(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()))) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Detail render failed: ${e.message}")
            }
        }
    }

    /** Renders the full photo, saves it as a new picture and writes the edit report. */
    fun save() {
        val photo = original ?: return
        val uri = _state.value.source ?: return
        if (_state.value.session != null) applyTool()
        val history = _state.value.history
        if (history.steps.isEmpty()) {
            _state.update { it.copy(message = "Nothing to save yet") }
            return
        }
        renderJob?.cancel()
        _state.update { it.copy(saving = true, busy = "Saving", progress = null) }
        viewModelScope.launch {
            try {
                val result = editor.render(photo, Frame.IDENTITY, originalFaces, history.steps, _state.value.installed, checkIdentity = true) { label, f ->
                    _state.update { it.copy(busy = "Full size: $label", progress = f) }
                }
                val applied = result.reports.filter { it.applied }
                if (applied.isEmpty()) {
                    _state.update { it.copy(saving = false, busy = null, progress = null, message = "Nothing was applied, so nothing was saved") }
                    return@launch
                }
                val summary = "PresetCam edits: " + applied.joinToString(", ") { "${EditTool.valueOf(it.tool).label} ${it.intensity}" }
                val saved = editor.saveCopy(result.bitmap, uri, summary)
                writeReport(uri, saved, photo, result.bitmap, history, result.reports)
                val skipped = result.reports.filter { !it.applied }
                val note = if (skipped.isEmpty()) "" else " Skipped: " + skipped.joinToString("; ") { "${EditTool.valueOf(it.tool).label} (${it.note})" }
                _state.update {
                    it.copy(saving = false, busy = null, progress = null,
                        message = "Saved a copy in Pictures/PresetCam. Your original is unchanged.$note")
                }
                result.bitmap.recycle()
            } catch (e: CancellationException) {
                _state.update { it.copy(saving = false, busy = null, progress = null) }
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Save failed: ${e.message}")
                _state.update { it.copy(saving = false, busy = null, progress = null, message = "Could not save: ${e.message}") }
            }
        }
    }

    private suspend fun writeReport(source: Uri, saved: Uri, before: Bitmap, after: Bitmap, history: EditHistory, reports: List<StepReport>) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, REPORT_DIR).apply { mkdirs() }
        val profile = profiler.profile()
        val report = EditReport(
            savedAt = System.currentTimeMillis(),
            source = source.toString(),
            saved = saved.toString(),
            beforeSize = "${before.width}×${before.height}",
            afterSize = "${after.width}×${after.height}",
            faces = originalFaces.size,
            steps = history.steps,
            results = reports,
            gpuDelegate = profile.gpuDelegate,
            totalRamMb = profile.totalRamMb,
        )
        File(dir, "edit-${report.savedAt}.json").writeText(JSON.encodeToString(EditReport.serializer(), report))
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(MAX_REPORTS)?.forEach { it.delete() }
    }

    override fun onCleared() {
        editor.close()
    }

    /** One saved edit, kept in the app for the AI comparison bench. */
    @Serializable
    data class EditReport(
        val savedAt: Long,
        val source: String,
        val saved: String,
        val beforeSize: String,
        val afterSize: String,
        val faces: Int,
        val steps: List<EditStep>,
        val results: List<StepReport>,
        val gpuDelegate: Boolean,
        val totalRamMb: Int,
    )

    companion object {
        const val REPORT_DIR: String = "edits"
        private const val TAG = "Editor"
        private const val MB = 1024L * 1024L
        private const val PREVIEW_LONG_SIDE = 2048
        private const val DETAIL_LONG_SIDE = 1600
        private const val DETAIL_DELAY_MS = 350L
        private const val SLIDER_DEBOUNCE_MS = 220L
        private const val MAX_REPORTS = 50
        private val JSON = Json { prettyPrint = true; encodeDefaults = true }

        fun factory(context: Context, diagnostics: DiagnosticsLog): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
                val store = ModelStore(app, diagnostics)
                val profiler = DeviceProfiler(app)
                EditorViewModel(app, store, PhotoEditor(app, store, profiler, diagnostics), profiler, diagnostics)
            }
        }
    }
}
