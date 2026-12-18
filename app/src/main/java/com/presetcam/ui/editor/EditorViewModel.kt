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
import com.presetcam.domain.edit.EditHistory
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.MaskTarget
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.processing.FaceFinder
import com.presetcam.processing.PhotoEditor
import com.presetcam.processing.StepReport
import java.io.File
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

data class EditorState(
    val source: Uri? = null,
    val loading: Boolean = false,
    val preview: Bitmap? = null,
    val before: Bitmap? = null,
    val detail: Boolean = false,
    val history: EditHistory = EditHistory(),
    val faces: Int = 0,
    val busy: String? = null,
    val progress: Float? = null,
    val reports: List<StepReport> = emptyList(),
    val message: String? = null,
    val library: Library = Library.Loading,
    val models: List<ModelRow> = emptyList(),
    val rejected: List<RejectedModel> = emptyList(),
    val usedMb: Int = 0,
    val saving: Boolean = false,
) {
    val lastStep: EditStep? get() = history.steps.lastOrNull()

    /** The installed model for each AI task. */
    val installed: Map<ModelTask, AcceptedModel>
        get() = models.filter { it.installed }.associate { it.model.spec.task to it.model }

    /** Why [tool] cannot be used now, or null. */
    fun unavailable(tool: EditTool): String? {
        val task = tool.modelTask
        return when {
            source == null -> "Choose a photo first"
            tool.needsFace && faces == 0 -> "No face found in this photo"
            task != null && models.none { it.model.spec.task == task } -> when (library) {
                Library.NotPublished -> "The model library isn't online yet"
                is Library.Offline -> "Connect to the internet once to get the model list"
                else -> "No model for this yet"
            }
            task != null && task !in installed -> "Download its model below first"
            else -> history.refusal(tool)
        }
    }
}

/**
 * The photo editor: the original photo, the edit recipe and two rendered views (the whole
 * photo at screen size, and a 100% crop for judging fine detail). Every change re-renders from
 * the original; AI results are cached per recipe prefix so moving a later slider is quick.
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
    private val downloads = mutableMapOf<String, Job>()
    private val cache = mutableMapOf<Boolean, Cached>()

    private class Cached(val key: List<EditStep>, val bitmap: Bitmap, val faces: List<FaceLandmarks>, val reports: List<StepReport>)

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
        cache.clear()
        updateRow(id) { it.copy(installed = false, downloaded = null, error = null) }
        _state.update { it.copy(usedMb = (store.usedBytes() / MB).toInt()) }
        rerender(0)
    }

    private fun updateRow(id: String, change: (ModelRow) -> ModelRow) {
        _state.update { s -> s.copy(models = s.models.map { if (it.model.spec.id == id) change(it) else it }) }
    }

    fun open(uri: Uri) {
        renderJob?.cancel()
        cache.clear()
        previewCache = null
        detailCache = null
        _state.update { EditorState(source = uri, loading = true, library = it.library, models = it.models, rejected = it.rejected, usedMb = it.usedMb) }
        viewModelScope.launch {
            try {
                val bitmap = editor.load(uri)
                original = bitmap
                originalFaces = editor.findFaces(bitmap)
                _state.update { it.copy(loading = false, faces = originalFaces.size) }
                rerender(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Could not open the photo: ${e.message}")
                _state.update { it.copy(loading = false, source = null, message = "Could not open this photo: ${e.message}") }
            }
        }
    }

    fun addTool(tool: EditTool) {
        val s = _state.value
        val reason = s.unavailable(tool)
        if (reason != null) {
            _state.update { it.copy(message = reason) }
            return
        }
        val gate = gateFor(tool)
        if (gate != null) {
            _state.update { it.copy(message = gate) }
            return
        }
        setHistory(s.history.add(EditStep.of(tool)), delayMs = 0)
    }

    fun setIntensity(value: Int) {
        val last = _state.value.lastStep ?: return
        setHistory(_state.value.history.replaceLast(last.copy(intensity = value)), delayMs = SLIDER_DEBOUNCE_MS)
    }

    fun setMask(mask: MaskTarget) {
        val last = _state.value.lastStep ?: return
        if (mask !in last.tool.masks) return
        setHistory(_state.value.history.replaceLast(last.copy(mask = mask)), delayMs = 0)
    }

    fun undo() = setHistory(_state.value.history.undo(), 0)

    fun redo() = setHistory(_state.value.history.redo(), 0)

    fun setDetail(on: Boolean) {
        if (_state.value.detail == on) return
        _state.update { it.copy(detail = on) }
        rerender(0)
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    private fun setHistory(history: EditHistory, delayMs: Long) {
        _state.update { it.copy(history = history) }
        rerender(delayMs)
    }

    /** Memory and size check for an AI tool on the full photo, before it is added. */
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
        renderJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            val s = _state.value
            val detail = s.detail
            val (base, faces) = withContext(Dispatchers.Default) { if (detail) detailBase(photo) else previewBase(photo) }
            try {
                _state.update { it.copy(busy = "Rendering", progress = null) }
                val result = renderWithCache(detail, base, faces, s.history.steps)
                _state.update {
                    it.copy(
                        preview = result.first,
                        before = base,
                        reports = result.second,
                        busy = null,
                        progress = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Render failed: ${e.message}")
                _state.update { it.copy(busy = null, progress = null, message = "Could not render: ${e.message}") }
            }
        }
    }

    private suspend fun renderWithCache(detail: Boolean, base: Bitmap, faces: List<FaceLandmarks>, steps: List<EditStep>): Pair<Bitmap, List<StepReport>> {
        val lastAi = steps.indexOfLast { it.tool.modelTask != null }
        val installed = _state.value.installed
        val progress: (String, Float) -> Unit = { label, f -> _state.update { it.copy(busy = label, progress = f) } }
        if (lastAi < 0) {
            val r = editor.render(base, faces, steps, installed, checkIdentity = false, progress = progress)
            return r.bitmap to r.reports
        }
        val prefix = steps.take(lastAi + 1)
        val hit = cache[detail]?.takeIf { it.key == prefix && it.bitmap.width >= base.width }
        val cached = hit ?: editor.render(base, faces, prefix, installed, checkIdentity = !detail, progress = progress).let {
            Cached(prefix, it.bitmap, it.faces, it.reports).also { c -> cache[detail] = c }
        }
        val rest = editor.render(cached.bitmap, cached.faces, steps.drop(lastAi + 1), installed, checkIdentity = false, progress = progress)
        return rest.bitmap to (cached.reports + rest.reports)
    }

    private var previewCache: Pair<Bitmap, List<FaceLandmarks>>? = null
    private var detailCache: Pair<Bitmap, List<FaceLandmarks>>? = null

    private fun previewBase(photo: Bitmap): Pair<Bitmap, List<FaceLandmarks>> = previewCache ?: run {
        val small = editor.downscale(photo, PREVIEW_LONG_SIDE)
        val k = small.width.toFloat() / photo.width
        (small to originalFaces.map { FaceFinder.scaled(it, k) }).also { previewCache = it }
    }

    /** A 100% crop centred on the largest face, or on the middle of the photo. */
    private fun detailBase(photo: Bitmap): Pair<Bitmap, List<FaceLandmarks>> = detailCache ?: run {
        val size = min(DETAIL_SIZE, min(photo.width, photo.height))
        val centre = originalFaces.firstOrNull()?.bounds?.center
        val cx = (centre?.x ?: (photo.width / 2f)).roundToInt()
        val cy = (centre?.y ?: (photo.height / 2f)).roundToInt()
        val left = (cx - size / 2).coerceIn(0, photo.width - size)
        val top = (cy - size / 2).coerceIn(0, photo.height - size)
        val crop = Bitmap.createBitmap(photo, left, top, size, size).copy(Bitmap.Config.ARGB_8888, true)
        val faces = originalFaces
            .map { it.translated(-left.toFloat(), -top.toFloat()) }
            .filter { overlaps(it.bounds, size) }
        (crop to faces).also { detailCache = it }
    }

    private fun overlaps(b: Box, size: Int): Boolean = b.right > 0 && b.bottom > 0 && b.left < size && b.top < size

    /** Renders the full photo, saves it as a new picture and writes the edit report. */
    fun save() {
        val photo = original ?: return
        val uri = _state.value.source ?: return
        val history = _state.value.history
        if (history.steps.isEmpty()) {
            _state.update { it.copy(message = "Nothing to save yet") }
            return
        }
        renderJob?.cancel()
        _state.update { it.copy(saving = true, busy = "Saving", progress = null) }
        viewModelScope.launch {
            try {
                val result = editor.render(photo, originalFaces, history.steps, _state.value.installed, checkIdentity = true) { label, f ->
                    _state.update { it.copy(busy = "Full size: $label", progress = f) }
                }
                val applied = result.reports.filter { it.applied }
                if (applied.isEmpty()) {
                    _state.update { it.copy(saving = false, busy = null, progress = null, reports = result.reports, message = "Nothing was applied, so nothing was saved") }
                    return@launch
                }
                val summary = "PresetCam edits: " + applied.joinToString(", ") { "${EditTool.valueOf(it.tool).label} ${it.intensity}" }
                val saved = editor.saveCopy(result.bitmap, uri, summary)
                writeReport(uri, saved, photo, result.bitmap, history, result.reports)
                val skipped = result.reports.filter { !it.applied }
                val note = if (skipped.isEmpty()) "" else " Skipped: " + skipped.joinToString("; ") { "${EditTool.valueOf(it.tool).label} (${it.note})" }
                _state.update {
                    it.copy(saving = false, busy = null, progress = null, reports = result.reports,
                        message = "Saved as a new ${result.bitmap.width}×${result.bitmap.height} photo in Pictures/PresetCam. The original is unchanged.$note")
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
        private const val DETAIL_SIZE = 768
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
