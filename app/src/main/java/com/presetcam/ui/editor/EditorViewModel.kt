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
import com.presetcam.data.EditStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.AcceptedModel
import com.presetcam.domain.ai.AiEditLabel
import com.presetcam.domain.ai.AiStep
import com.presetcam.domain.ai.DeviceGate
import com.presetcam.domain.ai.GateDecision
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.ai.RejectedModel
import com.presetcam.domain.develop.DevelopAnalysis
import com.presetcam.domain.develop.DevelopFrame
import com.presetcam.domain.develop.DevelopGroup
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.DevelopUniforms
import com.presetcam.domain.develop.Histogram
import com.presetcam.domain.develop.PhotoDocument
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
import com.presetcam.processing.DevelopEngine
import com.presetcam.processing.FaceFinder
import com.presetcam.processing.PhotoEditor
import com.presetcam.processing.RenderResult
import com.presetcam.processing.StepReport
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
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

/** How the edited photo is set against another state of it. */
enum class CompareMode { OFF, SPLIT, SIDE_BY_SIDE }

/** The develop slider group shown on [this] tab, or null for the tool tabs. */
val EditorTab.developGroup: DevelopGroup?
    get() = when (this) {
        EditorTab.LIGHT -> DevelopGroup.LIGHT
        EditorTab.COLOR -> DevelopGroup.COLOR
        EditorTab.EFFECTS -> DevelopGroup.EFFECTS
        EditorTab.DETAIL -> DevelopGroup.DETAIL
        EditorTab.PORTRAIT, EditorTab.AI -> null
    }

data class EditorState(
    val source: Uri? = null,
    val loading: Boolean = false,
    val preview: Bitmap? = null,
    val before: Bitmap? = null,
    val originalWidth: Int = 0,
    val originalHeight: Int = 0,
    val tab: EditorTab = EditorTab.LIGHT,
    val session: ToolSession? = null,
    val eraser: Boolean = false,
    /** 0..1, mapped to a brush radius on screen. */
    val brushSize: Float = 0.45f,
    /** Every edit of the photo with its history and versions; saved beside the photo. */
    val document: PhotoDocument = PhotoDocument(),
    /** The develop settings on screen: the document's, or the slider being dragged. */
    val settings: DevelopSettings = DevelopSettings.DEFAULT,
    /** The slider being dragged now. */
    val dragging: DevelopParam? = null,
    val histogram: Histogram? = null,
    /** Clipped highlights and shadows drawn in colour on the photo. */
    val showClipping: Boolean = false,
    val compare: CompareMode = CompareMode.OFF,
    /** The version compared against; null compares with the original. */
    val compareWith: String? = null,
    /**
     * What the edit is compared against: the photo just before the open tool, before the open
     * slider tab's changes, a saved version, or the original. Used by split, side by side and
     * long press, so a compare only ever shows the change being worked on.
     */
    val compareImage: Bitmap? = null,
    /** The name of [compareImage], such as "Before Acne" or "Before Light". */
    val compareTitle: String = "Original",
    val showHistory: Boolean = false,
    /** Where the develop engine runs, for the info line. */
    val engine: String = "",
    val faces: Int = 0,
    val busy: String? = null,
    val progress: Float? = null,
    /** Why the open tool changed nothing, shown in its panel. */
    val toolNote: String? = null,
    /** The open tool couldn't run (model failed, not downloaded, blocked), so Apply is off. */
    val toolFailed: Boolean = false,
    val detail: DetailPatch? = null,
    val message: String? = null,
    val library: Library = Library.Loading,
    val models: List<ModelRow> = emptyList(),
    val rejected: List<RejectedModel> = emptyList(),
    val usedMb: Int = 0,
    val saving: Boolean = false,
    val showModels: Boolean = false,
) {
    /** The pixel steps (retouch and AI) of the current state, as the tools see them. */
    val history: EditHistory get() = EditHistory(document.current.steps)

    /** The installed model for each AI task. */
    val installed: Map<ModelTask, AcceptedModel>
        get() = models.filter { it.installed }.associate { it.model.spec.task to it.model }

    val canUndo: Boolean get() = session?.canUndoStroke ?: document.canUndo
    val canRedo: Boolean get() = session?.canRedoStroke ?: document.canRedo

    /** True when the photo differs from the original. */
    val edited: Boolean get() = !document.current.isOriginal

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
            task != null && task !in installed -> {
                val mb = models.filter { it.model.spec.task == task }.minOfOrNull { it.model.spec.sizeBytes }
                    ?.let { (it + 999_999) / 1_000_000 }
                if (mb != null) "${tool.label} needs a $mb MB download. It runs on the phone after that."
                else "${tool.label} needs a one-time download. It runs on the phone after that."
            }
            else -> history.refusal(tool)
        }
    }
}

/**
 * The photo editor. The original photo is never changed: the retouch and AI steps run on it
 * first, then the develop settings run on the result in a fixed order, on the GPU while a
 * slider moves. Edits, history and versions are kept beside the photo and come back when it
 * is opened again.
 */
class EditorViewModel(
    private val context: Context,
    private val store: ModelStore,
    private val editor: PhotoEditor,
    private val profiler: DeviceProfiler,
    private val diagnostics: DiagnosticsLog,
    private val edits: EditStore,
    private val engine: DevelopEngine,
) : ViewModel() {
    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private var original: Bitmap? = null
    private var originalFaces: List<FaceLandmarks> = emptyList()
    private var renderJob: Job? = null
    private var detailJob: Job? = null
    private var compareJob: Job? = null
    private var detailArea: Box? = null
    private val downloads = mutableMapOf<String, Job>()
    private var previewBase: RenderResult? = null
    private var committed: Pair<List<EditStep>, RenderResult>? = null
    private var aiPrefix: Pair<List<EditStep>, RenderResult>? = null

    /** The preview after the pixel steps, which the develop settings run on, and its steps. */
    private var pixelBase: Pair<List<EditStep>, RenderResult>? = null
    private var analysis: Pair<Bitmap, DevelopAnalysis>? = null
    private var compareAnalysis: Pair<Bitmap, DevelopAnalysis>? = null
    private var compareKey: List<Any?>? = null
    private val developRequests = Channel<Unit>(Channel.CONFLATED)
    private val saveRequests = Channel<Unit>(Channel.CONFLATED)
    private val outputs = arrayOfNulls<Bitmap>(OUTPUT_BUFFERS)
    private var nextOutput = 0

    init {
        refreshLibrary(refresh = true)
        viewModelScope.launch {
            engine.start()
            _state.update { it.copy(engine = engine.mode) }
        }
        viewModelScope.launch { for (r in developRequests) runDevelop() }
        viewModelScope.launch {
            for (r in saveRequests) {
                val uri = _state.value.source ?: continue
                runCatching { edits.save(uri, _state.value.document) }
                    .onFailure { diagnostics.warn(TAG, "Could not keep the edits: ${it.message}") }
            }
        }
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
        pixelBase = null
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
        compareJob?.cancel()
        previewBase = null
        committed = null
        aiPrefix = null
        pixelBase = null
        analysis = null
        compareAnalysis = null
        compareKey = null
        detailArea = null
        _state.update {
            EditorState(
                source = uri, loading = true, library = it.library, models = it.models, rejected = it.rejected,
                usedMb = it.usedMb, tab = it.tab, brushSize = it.brushSize, engine = it.engine, showClipping = it.showClipping,
            )
        }
        viewModelScope.launch {
            try {
                val bitmap = editor.load(uri)
                original = bitmap
                originalFaces = editor.findFaces(bitmap)
                val document = edits.load(uri) ?: PhotoDocument()
                _state.update {
                    it.copy(
                        loading = false, faces = originalFaces.size, originalWidth = bitmap.width, originalHeight = bitmap.height,
                        document = document, settings = document.current.settings,
                    )
                }
                rerender(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Could not open the photo: ${e.message}")
                _state.update { it.copy(loading = false, source = null, message = "Could not open this photo: ${e.message}") }
            }
        }
    }

    fun selectTab(tab: EditorTab) {
        if (_state.value.tab == tab) return
        _state.update { it.copy(tab = tab) }
        refreshCompare()
    }

    fun showModels(show: Boolean) {
        _state.update { it.copy(showModels = show) }
        if (show && _state.value.library !is Library.Ready) refreshLibrary(refresh = true)
    }

    // --- Develop sliders ---------------------------------------------------------------

    /** A finger went down on [param]'s slider. */
    fun startSlider(param: DevelopParam) {
        detailJob?.cancel()
        _state.update { it.copy(dragging = param, detail = null) }
    }

    /** [param]'s slider moved to [value]; the photo follows as fast as the GPU draws. */
    fun moveSlider(param: DevelopParam, value: Float) {
        val s = _state.value
        val next = s.settings.with(param, value)
        if (next == s.settings && s.dragging == param) return
        _state.update { it.copy(settings = next, dragging = param) }
        developRequests.trySend(Unit)
    }

    /** The finger left [param]'s slider: the move becomes one step of the history. */
    fun endSlider(param: DevelopParam) {
        _state.update { it.copy(dragging = null) }
        commitSettings(param, _state.value.settings)
    }

    /** Sets [param] to [value] in one go: a typed value or a double-tap reset. */
    fun setSlider(param: DevelopParam, value: Float) {
        val s = _state.value
        commitSettings(param, s.settings.with(param, value))
    }

    /** Every slider of [group] back to its default, as one step. */
    fun resetGroup(group: DevelopGroup) {
        val s = _state.value
        if (s.settings.isDefault(group)) return
        val next = s.settings.reset(group)
        commitDocument(s.document.commit("Reset ${group.label}", s.document.current.copy(settings = next), now()))
    }

    fun toggleClipping() {
        _state.update { it.copy(showClipping = !it.showClipping) }
        developRequests.trySend(Unit)
    }

    private fun commitSettings(param: DevelopParam, settings: DevelopSettings) {
        val s = _state.value
        val state = s.document.current.copy(settings = settings)
        commitDocument(s.document.commitSlider(param, state, now()))
    }

    /** Makes [document] current, keeps it, and draws what changed. */
    private fun commitDocument(document: PhotoDocument) {
        val before = _state.value.document.current
        _state.update { it.copy(document = document, settings = document.current.settings, dragging = null) }
        saveRequests.trySend(Unit)
        if (document.current.steps != before.steps) rerender(0) else afterSettingsChange()
    }

    private fun afterSettingsChange() {
        developRequests.trySend(Unit)
        if (detailArea != null) renderDetail(DETAIL_DELAY_MS)
        refreshCompare()
    }

    // --- History and versions ----------------------------------------------------------

    fun showHistory(show: Boolean) = _state.update { it.copy(showHistory = show) }

    fun jumpTo(index: Int) {
        if (_state.value.session != null) cancelTool()
        commitDocument(_state.value.document.jumpTo(index))
    }

    fun saveVersion(name: String) {
        val document = _state.value.document.saveVersion(name, now())
        _state.update { it.copy(document = document, message = "Saved ${document.versions.last().name}") }
        saveRequests.trySend(Unit)
    }

    fun restoreVersion(name: String) {
        val s = _state.value
        val version = s.document.versions.firstOrNull { it.name == name } ?: return
        if (s.session != null) cancelTool()
        commitDocument(_state.value.document.restore(version, now()))
    }

    fun deleteVersion(name: String) {
        val s = _state.value
        _state.update {
            it.copy(
                document = s.document.deleteVersion(name),
                compareWith = if (s.compareWith == name) null else s.compareWith,
            )
        }
        saveRequests.trySend(Unit)
        refreshCompare()
    }

    // --- Compare -----------------------------------------------------------------------

    fun setCompare(mode: CompareMode) {
        _state.update { it.copy(compare = mode) }
        refreshCompare()
    }

    /**
     * Compares with the version named [name], with the original for [COMPARE_ORIGINAL], or, when
     * null, with the photo just before the open tool or slider tab.
     */
    fun compareWith(name: String?) {
        _state.update { it.copy(compareWith = name, compare = if (it.compare == CompareMode.OFF) CompareMode.SPLIT else it.compare) }
        refreshCompare()
    }

    private fun refreshCompare() {
        val s = _state.value
        val base = previewBase ?: return
        val photo = original ?: return
        val name = s.compareWith
        val toOriginal = name == COMPARE_ORIGINAL
        val version = name?.takeIf { !toOriginal }?.let { n -> s.document.versions.firstOrNull { it.name == n } }
        if (name != null && !toOriginal && version == null) _state.update { it.copy(compareWith = null) }
        val session = s.session
        val group = s.tab.developGroup
        val developed = pixelBase
        // While a tool's slider moves, what it is compared with stays the same: don't redraw it.
        val key = listOf(toOriginal, version, session?.step?.tool, group, s.document.current, developed?.second?.bitmap?.takeIf { session == null }, base.bitmap)
        if (key == compareKey) return
        compareJob?.cancel()
        compareKey = key
        compareJob = viewModelScope.launch {
            try {
                val (title, image) = when {
                    toOriginal -> "Original" to base.bitmap
                    version != null -> {
                        val steps = version.state.steps
                        val pixels = if (steps.isEmpty()) base else editor.render(base.bitmap, base.frame, base.faces, steps, s.installed, checkIdentity = false)
                        val k = EditHistory(steps).scale
                        version.name to engine.develop(pixels.bitmap, version.state.settings, engine.analyse(pixels.bitmap), photo.width * k, photo.height * k)
                    }
                    // A tool is open: the photo with everything else, just without this tool.
                    session != null -> {
                        val steps = s.document.current.steps
                        val pixels = committedRender(base, steps)
                        val k = EditHistory(steps).scale
                        val a = compareAnalysisOf(pixels.bitmap)
                        "Before ${session.step.tool.label}" to engine.develop(pixels.bitmap, s.document.current.settings, a, photo.width * k, photo.height * k)
                    }
                    // A slider tab is open: the photo with every other change, without this tab's sliders.
                    group != null && developed != null -> {
                        val (steps, pixels) = developed
                        val k = EditHistory(steps).scale
                        "Before ${s.tab.label}" to engine.develop(pixels.bitmap, s.document.current.settings.reset(group), analysisOf(pixels.bitmap), photo.width * k, photo.height * k)
                    }
                    else -> "Original" to base.bitmap
                }
                _state.update { it.copy(compareImage = image, compareTitle = title) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Compare render failed: ${e.message}")
                compareKey = null
                _state.update { it.copy(compareImage = base.bitmap, compareTitle = "Original") }
            }
        }
    }

    /** Analysis of a compare image other than the one on screen, kept apart so the live one stays cached. */
    private suspend fun compareAnalysisOf(bitmap: Bitmap): DevelopAnalysis {
        if (bitmap === pixelBase?.second?.bitmap) return analysisOf(bitmap)
        compareAnalysis?.takeIf { it.first === bitmap }?.let { return it.second }
        return engine.analyse(bitmap).also { compareAnalysis = bitmap to it }
    }

    // --- Retouch and AI tools ----------------------------------------------------------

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
        val mode = when {
            ToolMode.AUTO !in tool.modes -> ToolMode.MANUAL
            tool.manual && s.faces == 0 && tool.kind != ToolKind.ADJUST -> ToolMode.MANUAL
            else -> ToolMode.AUTO
        }
        val session = ToolSession(EditStep.of(tool, mode))
        toolInfo = null
        _state.update { it.copy(session = session, eraser = false, toolNote = null, toolFailed = false) }
        if (tool == EditTool.AI_DENOISE) startDenoiseAtMeasuredNoise() else rerender(0)
    }

    /**
     * AI denoise starts at the strength the photo's own noise calls for, measured on the
     * full-resolution original, and says so: gentle on a clean daylight shot, full at night.
     */
    /** A line about the open tool that a render keeps showing unless the render has a problem to report. */
    private var toolInfo: String? = null

    private fun startDenoiseAtMeasuredNoise() {
        val photo = original
        if (photo == null) {
            rerender(0)
            return
        }
        viewModelScope.launch {
            val reading = runCatching { editor.measureNoise(photo) }.getOrNull()
            val session = _state.value.session
            if (reading != null && session != null && session.step.tool == EditTool.AI_DENOISE) {
                diagnostics.event(TAG, "Noise luma %.4f chroma %.4f -> AI denoise %d".format(reading.luma, reading.chroma, reading.suggestedDenoise))
                toolInfo = reading.summary
                _state.update { it.copy(session = session.withIntensity(reading.suggestedDenoise), toolNote = reading.summary) }
            }
            rerender(0)
        }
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
        if (s.session != null) updateSession(0) { it.undoStroke() } else commitDocument(s.document.undo())
    }

    fun redo() {
        val s = _state.value
        if (s.session != null) updateSession(0) { it.redoStroke() } else commitDocument(s.document.redo())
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
        if (s.toolFailed) {
            _state.update { it.copy(message = s.toolNote ?: "${step.tool.label} couldn't run on this photo") }
            return
        }
        val reason = s.history.refusal(step.tool)
        if (reason != null) {
            _state.update { it.copy(message = reason) }
            return
        }
        _state.update { it.copy(session = null, toolNote = null) }
        val current = s.document.current
        commitDocument(s.document.commit("${step.tool.label} ${step.intensity}", current.copy(steps = current.steps + step), now()))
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

    // --- Rendering ---------------------------------------------------------------------

    /** Runs the pixel steps (committed and open tool) on the preview, then develops it. */
    private fun rerender(delayMs: Long) {
        val photo = original ?: return
        renderJob?.cancel()
        detailJob?.cancel()
        renderJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            val s = _state.value
            try {
                val base = withContext(Dispatchers.Default) { previewBaseOf(photo) }
                val committedSteps = s.document.current.steps
                val pending = s.session?.step?.takeIf { !it.isNoOp }
                val steps = committedSteps + listOfNotNull(pending)
                if (pixelBase?.first != steps) {
                    _state.update { it.copy(busy = "Rendering", progress = null) }
                    val done = committedRender(base, committedSteps)
                    var note: String? = null
                    var failed = false
                    val pixels = if (pending == null) {
                        done
                    } else {
                        val r = editor.render(done.bitmap, done.frame, done.faces, listOf(pending), s.installed, checkIdentity = false, progress = ::onProgress)
                        val report = r.reports.firstOrNull()
                        failed = report != null && !report.applied
                        note = report?.takeIf { !it.applied }?.note
                        r
                    }
                    pixelBase = steps to pixels
                    _state.update { it.copy(toolNote = note ?: toolInfo, toolFailed = failed) }
                }
                _state.update { it.copy(before = base.bitmap, busy = null, progress = null) }
                developRequests.trySend(Unit)
                refreshCompare()
                if (detailArea != null) renderDetail(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Render failed: ${e.message}")
                _state.update { it.copy(busy = null, progress = null, message = "Could not render: ${e.message}") }
            }
        }
    }

    /** Develops the pixel base with the settings on screen; one runs at a time, the newest wins. */
    private suspend fun runDevelop() {
        val (steps, pixels) = pixelBase ?: return
        val photo = original ?: return
        val s = _state.value
        try {
            val a = analysisOf(pixels.bitmap)
            val clipping = s.showClipping || s.dragging in CLIPPING_WHILE_DRAGGING
            val k = EditHistory(steps).scale
            val target = outputFor(pixels.bitmap.width, pixels.bitmap.height)
            val out = engine.develop(pixels.bitmap, s.settings, a, photo.width * k, photo.height * k, clipping, target = target)
            val histogram = if (clipping) null else withContext(Dispatchers.Default) {
                val px = IntArray(out.width * out.height)
                out.getPixels(px, 0, out.width, 0, 0, out.width, out.height)
                Histogram.of(px, HISTOGRAM_STEP)
            }
            _state.update { it.copy(preview = out, histogram = histogram ?: it.histogram, engine = engine.mode) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            diagnostics.warn(TAG, "Develop failed: ${e.message}")
            _state.update { it.copy(message = "Could not draw the photo: ${e.message}") }
        }
    }

    /**
     * The bitmap the next preview is drawn into. A few are kept in turn, so the one on screen
     * is never written while it is drawn and a fast drag doesn't make a new bitmap each frame.
     */
    private fun outputFor(w: Int, h: Int): Bitmap {
        val i = nextOutput
        nextOutput = (nextOutput + 1) % OUTPUT_BUFFERS
        val current = outputs[i]
        if (current != null && current.width == w && current.height == h && !current.isRecycled) return current
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { outputs[i] = it }
    }

    private suspend fun analysisOf(bitmap: Bitmap): DevelopAnalysis {
        analysis?.takeIf { it.first === bitmap }?.let { return it.second }
        return engine.analyse(bitmap).also { analysis = bitmap to it }
    }

    private fun onProgress(label: String, f: Float) = _state.update { it.copy(busy = label, progress = f) }

    /** The committed steps on the preview, cached; AI results are cached by recipe prefix too. */
    private suspend fun committedRender(base: RenderResult, steps: List<EditStep>): RenderResult {
        if (steps.isEmpty()) return base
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
     * Renders the zoomed-in area from the full-resolution original, at about screen size, with
     * the same steps and settings as the save, so fine detail can be judged at 100% and beyond.
     */
    private fun renderDetail(delayMs: Long) {
        val photo = original ?: return
        val area = detailArea ?: return
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            val s = _state.value
            if (s.dragging != null) return@launch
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
                val steps = s.document.current.steps + listOfNotNull(s.session?.step?.takeIf { !it.isNoOp })
                val scale = EditHistory(steps).scale
                // Context around the area, so the develop blurs see past its edges.
                val probe = DevelopUniforms(s.settings, DevelopFrame(k, photo.width * scale.toFloat(), photo.height * scale.toFloat()))
                val margin = ceil(probe.pad / (k * scale)).toInt() + 1
                val el = max(0, left - margin)
                val et = max(0, top - margin)
                val er = min(photo.width, right + margin)
                val eb = min(photo.height, bottom + margin)
                val ew = er - el
                val eh = eb - et
                val crop = withContext(Dispatchers.Default) {
                    val c = Bitmap.createBitmap(photo, el, et, ew, eh)
                    if (k >= 1f) c.copy(Bitmap.Config.ARGB_8888, true) else Bitmap.createScaledBitmap(c, (ew * k).roundToInt().coerceAtLeast(1), (eh * k).roundToInt().coerceAtLeast(1), true)
                }
                val faces = originalFaces.map { FaceFinder.scaled(it.translated(-el.toFloat(), -et.toFloat()), k) }
                val r = editor.render(crop, Frame(el.toFloat(), et.toFloat(), k, photo.width.toFloat(), photo.height.toFloat()), faces, steps, s.installed, checkIdentity = false)
                // Pixels of the developed photo per original pixel, after any upscale.
                val f = r.bitmap.width / ew.toFloat()
                val frame = DevelopFrame(f / scale, photo.width * scale.toFloat(), photo.height * scale.toFloat())
                val a = pixelBase?.second?.bitmap?.let { analysisOf(it) } ?: engine.analyse(r.bitmap)
                val developed = engine.developRegion(r.bitmap, (el * f).roundToInt(), (et * f).roundToInt(), frame, s.settings, a)
                val cx = ((left - el) * f).roundToInt().coerceIn(0, developed.width - 1)
                val cy = ((top - et) * f).roundToInt().coerceIn(0, developed.height - 1)
                val cw = (w * f).roundToInt().coerceIn(1, developed.width - cx)
                val ch = (h * f).roundToInt().coerceIn(1, developed.height - cy)
                val core = Bitmap.createBitmap(developed, cx, cy, cw, ch)
                _state.update { it.copy(detail = DetailPatch(core, Box(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()))) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Detail render failed: ${e.message}")
            }
        }
    }

    /** What the saved copy says about AI: which AI steps changed it, and with which model. */
    private fun aiLabelOf(applied: List<StepReport>): AiEditLabel {
        val installed = _state.value.installed
        val steps = applied.mapNotNull { r ->
            val tool = runCatching { EditTool.valueOf(r.tool) }.getOrNull() ?: return@mapNotNull null
            val task = tool.modelTask?.takeIf { tool.kind == ToolKind.AI } ?: return@mapNotNull null
            AiStep(task, tool.label, installed[task]?.spec?.name)
        }
        return AiEditLabel.of(steps, "PresetCam editor")
    }

    /** Renders the full photo, saves it as a new picture and writes the edit report. */
    fun save() {
        val photo = original ?: return
        val uri = _state.value.source ?: return
        if (_state.value.session != null) applyTool()
        val current = _state.value.document.current
        val history = EditHistory(current.steps)
        val settings = current.settings
        if (current.isOriginal) {
            _state.update { it.copy(message = "Nothing to save yet") }
            return
        }
        renderJob?.cancel()
        _state.update { it.copy(saving = true, busy = "Saving", progress = null) }
        viewModelScope.launch {
            try {
                val result = if (history.steps.isEmpty()) {
                    RenderResult(photo, originalFaces, Frame.IDENTITY, emptyList())
                } else {
                    editor.render(photo, Frame.IDENTITY, originalFaces, history.steps, _state.value.installed, checkIdentity = true) { label, f ->
                        _state.update { it.copy(busy = "Full size: $label", progress = f) }
                    }
                }
                val applied = result.reports.filter { it.applied }
                if (applied.isEmpty() && settings.isDefault) {
                    _state.update { it.copy(saving = false, busy = null, progress = null, message = "Nothing was applied, so nothing was saved") }
                    return@launch
                }
                _state.update { it.copy(busy = "Full size: developing", progress = null) }
                // The guides come from the preview, as on screen, so the save matches it.
                val a = pixelBase?.takeIf { it.first == history.steps }?.second?.bitmap?.let { analysisOf(it) }
                    ?: run {
                        val small = editor.downscale(result.bitmap, PREVIEW_LONG_SIDE)
                        engine.analyse(small).also { small.recycle() }
                    }
                val developed = if (settings.isDefault) {
                    result.bitmap
                } else {
                    engine.develop(result.bitmap, settings, a, result.bitmap.width, result.bitmap.height, tile = SAVE_TILE)
                }
                val parts = applied.map { "${EditTool.valueOf(it.tool).label} ${it.intensity}" } + listOfNotNull(settings.summary().takeIf { it.isNotEmpty() })
                val label = aiLabelOf(applied)
                val summary = "PresetCam edits: " + parts.joinToString(", ") + ". " + label.summary
                val saved = editor.saveCopy(developed, uri, summary, label)
                writeReport(uri, saved, photo, developed, history, result.reports, settings)
                val skipped = result.reports.filter { !it.applied }
                val note = if (skipped.isEmpty()) "" else " Skipped: " + skipped.joinToString("; ") { "${EditTool.valueOf(it.tool).label} (${it.note})" }
                _state.update {
                    it.copy(saving = false, busy = null, progress = null,
                        message = "Saved a copy in Pictures/PresetCam. Your original is unchanged.$note")
                }
                if (developed !== photo) developed.recycle()
                if (result.bitmap !== photo && result.bitmap !== developed) result.bitmap.recycle()
            } catch (e: CancellationException) {
                _state.update { it.copy(saving = false, busy = null, progress = null) }
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Save failed: ${e.message}")
                _state.update { it.copy(saving = false, busy = null, progress = null, message = "Could not save: ${e.message}") }
            }
        }
    }

    private fun now(): Long = System.currentTimeMillis()

    private suspend fun writeReport(source: Uri, saved: Uri, before: Bitmap, after: Bitmap, history: EditHistory, reports: List<StepReport>, settings: DevelopSettings) = withContext(Dispatchers.IO) {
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
            settings = settings,
            gpuDelegate = profile.gpuDelegate,
            totalRamMb = profile.totalRamMb,
        )
        File(dir, "edit-${report.savedAt}.json").writeText(JSON.encodeToString(EditReport.serializer(), report))
        dir.listFiles { f -> f.isFile && f.name.startsWith("edit-") }?.sortedByDescending { it.lastModified() }?.drop(MAX_REPORTS)?.forEach { it.delete() }
    }

    override fun onCleared() {
        editor.close()
        engine.close()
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
        val settings: DevelopSettings = DevelopSettings.DEFAULT,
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
        /** [EditorState.compareWith] value that compares with the photo as taken. */
        const val COMPARE_ORIGINAL: String = "\u0001original"
        private const val OUTPUT_BUFFERS = 3
        private const val HISTOGRAM_STEP = 3
        private const val SAVE_TILE = 1024
        /** Sliders that show clipping on the photo while they are dragged, as in Lightroom. */
        private val CLIPPING_WHILE_DRAGGING = setOf(DevelopParam.WHITES, DevelopParam.BLACKS)
        private const val MAX_REPORTS = 50
        private val JSON = Json { prettyPrint = true; encodeDefaults = true }

        fun factory(context: Context, diagnostics: DiagnosticsLog): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
                val store = ModelStore(app, diagnostics)
                val profiler = DeviceProfiler(app)
                EditorViewModel(app, store, PhotoEditor(app, store, profiler, diagnostics), profiler, diagnostics, EditStore(app), DevelopEngine(diagnostics))
            }
        }
    }
}
