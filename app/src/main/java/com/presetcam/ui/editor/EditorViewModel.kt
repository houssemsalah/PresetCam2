package com.presetcam.ui.editor

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.presetcam.PresetCamApp
import com.presetcam.ai.DeviceProfiler
import com.presetcam.ai.ModelStore
import com.presetcam.data.EditStore
import com.presetcam.data.StyleRepository
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.AcceptedModel
import com.presetcam.domain.ai.DeviceGate
import com.presetcam.domain.edit.AiTimeEstimate
import com.presetcam.domain.ai.GateDecision
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.ai.NoiseLevel
import com.presetcam.domain.ai.RejectedModel
import com.presetcam.domain.develop.CurveChannel
import com.presetcam.domain.develop.CurvePoint
import com.presetcam.domain.develop.DevelopAnalysis
import com.presetcam.domain.develop.DevelopFrame
import com.presetcam.domain.develop.DevelopGroup
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.DevelopUniforms
import com.presetcam.domain.develop.Histogram
import com.presetcam.domain.develop.PhotoDocument
import com.presetcam.domain.FailureText
import com.presetcam.domain.Look
import com.presetcam.domain.develop.EditState
import com.presetcam.domain.geometry.GeometrySettings
import com.presetcam.domain.presetimport.CubeLut
import com.presetcam.domain.presetimport.StyleApply
import com.presetcam.domain.presetimport.UserStyle
import com.presetcam.ui.editor.crop.GeometryBitmap
import com.presetcam.domain.develop.Profile
import com.presetcam.domain.develop.CopiedEdits
import com.presetcam.domain.develop.EditPaste
import com.presetcam.data.EditClipboardStore
import com.presetcam.domain.edit.BrushPoint
import com.presetcam.domain.edit.EditHistory
import com.presetcam.domain.edit.EditProvenance
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.EditorTab
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.develop.DevelopAuto
import com.presetcam.domain.develop.DevelopSection
import com.presetcam.domain.develop.GradeZone
import com.presetcam.domain.develop.MixColour
import com.presetcam.domain.develop.MonoFilter
import com.presetcam.domain.develop.WhiteBalance
import com.presetcam.domain.develop.WhiteBalancePreset
import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.MaskTarget
import com.presetcam.domain.edit.ProgressClock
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
/** A zoomed area at full detail; [before] is the same area without the open AI tool, for compare. */
class DetailPatch(val bitmap: Bitmap, val area: Box, val before: Bitmap? = null)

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

/** What a tap on the photo picks while [EditorState.picking] is set. */
enum class PickTarget(val hint: String) {
    WHITE_BALANCE("Tap something white or grey"),
    MIX_COLOUR("Tap a colour to adjust it"),
}

/** One-tap tone and colour: Auto (light and colour) and Enhance (adds white balance and a little more depth). */
enum class AutoKind(val label: String) { AUTO("Auto"), ENHANCE("Enhance"), RETOUCH("Smart retouch") }

/**
 * An Auto, Enhance or Smart retouch result: [full] is its settings at 100%, scaled from [base] by
 * [amount] percent. Smart retouch also adds [steps] (face retouch, AI denoise) at 100% after
 * [stepsBase], the photo's steps before it; the Strength slider scales their strength too.
 */
data class AutoAmount(
    val kind: AutoKind,
    val base: DevelopSettings,
    val full: Map<DevelopParam, Float>,
    val amount: Float = 100f,
    val steps: List<EditStep> = emptyList(),
    val stepsBase: List<EditStep>? = null,
) {
    /** [steps] at the current [amount]; a step scaled to nothing is left out. */
    fun scaledSteps(): List<EditStep> = steps.mapNotNull { step ->
        val intensity = (step.intensity * amount / 100f).roundToInt().coerceIn(0, EditStep.MAX)
        step.copy(intensity = intensity).takeIf { intensity > 0 }
    }
}

data class EditorState(
    val source: Uri? = null,
    val loading: Boolean = false,
    val preview: Bitmap? = null,
    val before: Bitmap? = null,
    /** The open photo holds Display P3 values, drawn and saved as P3 (R-052). */
    val wideGamut: Boolean = false,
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
    /**
     * The adjustment last touched in the open tab. While it differs from its default, compare
     * shows that adjustment's own effect ("Before Exposure"); otherwise the whole edit against
     * the original.
     */
    val focusParam: DevelopParam? = null,
    val histogram: Histogram? = null,
    /** Clipped highlights and shadows drawn in colour on the photo. */
    val showClipping: Boolean = false,
    val compare: CompareMode = CompareMode.OFF,
    /** The version compared against; null compares with the original. */
    val compareWith: String? = null,
    /**
     * What the edit is compared against: the photo just before the open tool, without the
     * selected adjustment, a saved version, or the original. Used by split, side by side and
     * long press, so a compare only ever shows the change being worked on.
     */
    val compareImage: Bitmap? = null,
    /** The name of [compareImage], such as "Before Acne" or "Before Exposure". */
    val compareTitle: String = "Original",
    /** True when [compareImage] takes away only one section or tool, so the look is drawn over it too. */
    val compareLooked: Boolean = false,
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
    /** Models with personal-use (non-commercial) licences are offered (spec B-32). */
    val allowPersonalModels: Boolean = false,
    /** Which of the Colour panel's screens is open: the main sliders, Colour mix, Grading or Black & white. */
    val colourSection: DevelopSection = DevelopSection.BASIC,
    /** Which of the Light panel's screens is open: the main sliders or the tone curve. */
    val lightSection: DevelopSection = DevelopSection.BASIC,
    /** The curve the tone curve editor works on; null is the parametric curve. */
    val curveChannel: CurveChannel? = CurveChannel.MASTER,
    /** True while a finger moves a point of the tone curve. */
    val curveDragging: Boolean = false,
    /** The colour the Colour mix sliders work on. */
    val mixColour: MixColour = MixColour.RED,
    /** The grading wheel shown. */
    val gradeZone: GradeZone = GradeZone.MIDTONES,
    /** Set while the next tap on the photo picks a colour (white balance or a mixer colour). */
    val picking: PickTarget? = null,
    /** The last Auto or Enhance, while its Strength slider can still scale it. */
    val auto: AutoAmount? = null,
    /** Temp and Tint that Auto white balance found for this photo, once worked out. */
    val autoWhiteBalance: Pair<Float, Float>? = null,
    /** True while Auto, Enhance or Auto white balance are working out their settings. */
    val autoBusy: Boolean = false,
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
    /** Outlives the editor screen, so a save that is under way finishes after the screen closes (R-066). */
    private val outlives: CoroutineScope,
) : ViewModel(), EditorHooks {
    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    // --- Looks and share (EditorHooks). The look is drawn over the preview by the screen, never
    // into state.preview, so it is not applied twice; Save renders it into the full-size copy.
    private val _look = MutableStateFlow(LookChoice())
    override val lookChoice: StateFlow<LookChoice> = _look.asStateFlow()
    private val _saved = MutableStateFlow<Uri?>(null)
    override val savedCopy: StateFlow<Uri?> = _saved.asStateFlow()

    // --- Copy and paste of edits, kept across photos and restarts (Lightroom's Copy / Paste settings).
    private val clipboard = EditClipboardStore.get(context)
    val copiedEdits: StateFlow<CopiedEdits?> = clipboard.copied

    // --- Imported and saved styles (R-028): offered in the Looks tab, applied as develop settings.
    private val styleRepository = StyleRepository.get(context)
    private val _userStyles = MutableStateFlow<List<UserStyle>>(emptyList())
    val userStyles: StateFlow<List<UserStyle>> = _userStyles.asStateFlow()
    private val _styleThumbs = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    /** The tables of imported .cube styles read so far, by style id (R-053). */
    private val lutCache = mutableMapOf<String, CubeLut>()
    val styleThumbs: StateFlow<Map<String, Bitmap>> = _styleThumbs.asStateFlow()
    private var styleThumbJob: Job? = null

    /** What [savedCopy] was saved from, so Share re-saves only when the screen has changed since. */
    private var savedFor: Pair<EditState, LookChoice>? = null
    private var pendingShare: ((Uri) -> Unit)? = null

    override fun previewLook(choice: LookChoice) {
        _look.value = choice.clamped()
    }

    override fun commitLook(choice: LookChoice) {
        val c = choice.clamped()
        _look.value = c
        _saved.value = null
        val document = _state.value.document
        val doc = if (c.lutId != null) {
            document.withLut(c.lutId.takeIf { c.strength > 0f }, c.lutName ?: IMPORTED_STYLE, c.strength, now())
        } else {
            document.withLook(c.look.takeIf { c.active }, c.strength, now())
        }
        _state.update { it.copy(document = doc) }
        // Through the one save queue, so this write can't land after a newer one (R-036), and a
        // fresh develop so the histogram shows the look.
        saveRequests.trySend(Unit)
        developRequests.trySend(Unit)
    }

    override fun saveForShare(then: (Uri) -> Unit) {
        val key = _state.value.document.current to _look.value
        val saved = _saved.value
        if (saved != null && savedFor == key) {
            then(saved)
        } else {
            pendingShare = then
            save()
        }
    }

    /**
     * The photo at working size (see [WorkingSize]): the previews, compares and tools are drawn
     * from it. The full-size photo is not kept while the editor is open; it is decoded again
     * only for what needs every pixel (the zoomed-in detail, the noise reading, the save), held
     * while that lasts and then let go, so a 50 MP photo no longer sits in memory (about 200 MB)
     * the whole time the editor is open.
     */
    private var working: Bitmap? = null

    /** The size of the full photo, in pixels, as decoded. */
    private var fullWidth = 0
    private var fullHeight = 0

    /** The full-size photo while something needs it, and the photo it is of. */
    private var fullSize: Pair<Uri, Bitmap>? = null
    private val fullSizeLock = Mutex()
    private var originalFaces: List<FaceLandmarks> = emptyList()
    private var renderJob: Job? = null
    private var detailJob: Job? = null
    private var saveJob: Job? = null
    /** True once the screen has closed: a save still running then tells its result with a toast. */
    @Volatile private var cleared = false
    private val progressClock = ProgressClock()
    private var compareJob: Job? = null
    /** What the running compare job is drawing; [compareKey] is what the shown image was drawn for. */
    private var compareRunning: List<Any?>? = null
    private var detailArea: Box? = null
    private val downloads = mutableMapOf<String, Job>()
    private var previewBase: RenderResult? = null
    private var committed: Pair<List<EditStep>, RenderResult>? = null
    private var aiPrefix: Pair<List<EditStep>, RenderResult>? = null

    /**
     * The AI steps run at full size in the background as soon as they are added, so a save does
     * not start them from nothing (R-066). Runs in the app-wide scope, so a save in progress
     * keeps it when the editor closes.
     */
    private class FullAi(val steps: List<EditStep>, val job: Deferred<RenderResult>, val started: Long) {
        @Volatile var label: String = ""
        @Volatile var fraction: Float = 0f
    }
    private var fullAi: FullAi? = null

    /** The preview after the pixel steps, which the develop settings run on, and its steps. */
    private var pixelBase: Pair<List<EditStep>, RenderResult>? = null
    private var analysis: Pair<Bitmap, DevelopAnalysis>? = null
    private var autoWork: Pair<Bitmap, DevelopAuto.Work>? = null
    private var compareAnalysis: Pair<Bitmap, DevelopAnalysis>? = null
    /** Dehaze's skin guard and the photo the skin model read it on (see [withSkinGuard]). */
    private var skinGuard: Pair<Bitmap, com.presetcam.domain.image.Plane?>? = null
    /** The last analysis given the guard, and the guarded copy, kept so its identity stays the same. */
    private var guardedAnalysis: Triple<DevelopAnalysis, com.presetcam.domain.image.Plane?, DevelopAnalysis>? = null
    /** The pixel base and its smaller copy drawn while a slider moves (see [draftOf]). */
    private var draft: Pair<Bitmap, Bitmap>? = null
    private var compareKey: List<Any?>? = null
    private val developRequests = Channel<Unit>(Channel.CONFLATED)
    private val saveRequests = Channel<Unit>(Channel.CONFLATED)
    private val outputs = arrayOfNulls<Bitmap>(OUTPUT_BUFFERS)
    private var nextOutput = 0

    init {
        refreshLibrary(refresh = true)
        viewModelScope.launch {
            styleRepository.load()
            styleRepository.styles.collect { _userStyles.value = StyleApply.usable(it) }
        }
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
        skinGuard = null
        guardedAnalysis = null
        working = null
        fullSize = null
        committed = null
        aiPrefix = null
        cancelFullAi()
        pixelBase = null
        analysis = null
        autoWork = null
        compareAnalysis = null
        compareKey = null
        compareRunning = null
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
                // Faces are found once on every pixel; their landmarks stay in full-size pixels.
                originalFaces = editor.findFacesOnLarge(bitmap)
                fullWidth = bitmap.width
                fullHeight = bitmap.height
                val longSide = WorkingSize.longSide(bitmap.width, bitmap.height, screenLongSide(), PREVIEW_LONG_SIDE)
                val small = withContext(Dispatchers.Default) { editor.downscale(bitmap, longSide) }
                if (small !== bitmap) bitmap.recycle()
                working = small
                val document = edits.load(uri) ?: PhotoDocument()
                _look.value = lookChoiceOf(document)
                _saved.value = null
                savedFor = null
                _state.update {
                    it.copy(
                        loading = false, faces = originalFaces.size, originalWidth = fullWidth, originalHeight = fullHeight,
                        document = document, settings = document.current.settings, wideGamut = editor.isWideGamut(uri),
                    )
                }
                rerender(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Could not open the photo: ${e.message}")
                _state.update { it.copy(loading = false, source = null, message = "Could not open this photo: ${FailureText.cause(e)}") }
            }
        }
    }

    fun selectTab(tab: EditorTab) {
        if (_state.value.tab == tab) return
        _state.update { it.copy(tab = tab, picking = null, focusParam = null) }
        refreshCompare()
    }

    fun showModels(show: Boolean) {
        _state.update { it.copy(showModels = show, allowPersonalModels = store.allowPersonalLicences) }
        if (show && _state.value.library !is Library.Ready) refreshLibrary(refresh = true)
    }

    /** Turns personal-use model licences on or off and re-reads the model list. */
    fun setAllowPersonalModels(allow: Boolean) {
        store.allowPersonalLicences = allow
        _state.update { it.copy(allowPersonalModels = allow) }
        refreshLibrary(refresh = false)
    }

    // --- Develop sliders ---------------------------------------------------------------

    /** A finger went down on [param]'s slider. */
    fun startSlider(param: DevelopParam) {
        detailJob?.cancel()
        _state.update { it.copy(dragging = param, detail = null, focusParam = param) }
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
        _state.update { it.copy(focusParam = param) }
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

    // --- Several sliders at once: wheels, Auto, presets, the eyedropper --------------------

    /** A finger went down on a control that moves several settings, led by [lead] (a wheel's hue). */
    fun startGesture(lead: DevelopParam) = startSlider(lead)

    /** The control moved: every setting in [changes] follows live. */
    fun moveGesture(lead: DevelopParam, changes: Map<DevelopParam, Float>) {
        val s = _state.value
        val next = s.settings.with(changes)
        if (next == s.settings && s.dragging == lead) return
        _state.update { it.copy(settings = next, dragging = lead) }
        developRequests.trySend(Unit)
    }

    /** The finger lifted: the gesture becomes one history step called [label]. */
    fun endGesture(label: String) {
        val s = _state.value
        _state.update { it.copy(dragging = null) }
        commitDocument(s.document.commit(label, s.document.current.copy(settings = s.settings), now()))
    }

    /** Sets several settings in one step called [label]. */
    fun applySettings(label: String, changes: Map<DevelopParam, Float>) {
        val s = _state.value
        commitDocument(s.document.commit(label, s.document.current.copy(settings = s.settings.with(changes)), now()))
    }

    /** Every setting of [section] back to its default, as one step. */
    fun resetSection(section: DevelopSection) {
        val s = _state.value
        if (s.settings.isDefault(section)) return
        commitDocument(s.document.commit("Reset ${section.label}", s.document.current.copy(settings = s.settings.reset(section)), now()))
    }

    fun selectColourSection(section: DevelopSection) {
        _state.update { it.copy(colourSection = section, picking = null) }
        refreshCompare()
    }

    fun selectLightSection(section: DevelopSection) {
        _state.update { it.copy(lightSection = section, picking = null) }
        refreshCompare()
    }

    /** The section open in [group]'s panel. */
    fun sectionOf(group: DevelopGroup): DevelopSection = when (group) {
        DevelopGroup.COLOR -> _state.value.colourSection
        DevelopGroup.LIGHT -> _state.value.lightSection
        else -> DevelopSection.BASIC
    }

    fun selectSection(group: DevelopGroup, section: DevelopSection) = when (group) {
        DevelopGroup.LIGHT -> selectLightSection(section)
        else -> selectColourSection(section)
    }

    // --- Tone curve and profile ----------------------------------------------------------

    fun selectCurveChannel(channel: CurveChannel?) = _state.update { it.copy(curveChannel = channel) }

    /** A point of [channel]'s curve is moving: the photo follows live. */
    fun moveCurve(channel: CurveChannel, points: List<CurvePoint>) {
        detailJob?.cancel()
        val s = _state.value
        val next = s.settings.with(s.settings.curve.with(channel, points))
        if (next == s.settings && s.curveDragging) return
        _state.update { it.copy(settings = next, curveDragging = true, detail = null) }
        developRequests.trySend(Unit)
    }

    /** The finger lifted from the curve: the change becomes one history step. */
    fun endCurve() {
        val s = _state.value
        _state.update { it.copy(curveDragging = false) }
        if (s.settings == s.document.current.settings) return
        commitDocument(s.document.commit(s.settings.describeChange(s.document.current.settings), s.document.current.copy(settings = s.settings), now()))
    }

    /** [channel]'s curve back to a straight line. */
    fun resetCurve(channel: CurveChannel) {
        val s = _state.value
        if (s.settings.curve.isDefault(channel)) return
        val next = s.settings.with(s.settings.curve.with(channel, emptyList()))
        commitDocument(s.document.commit("Reset ${channel.label.lowercase()} curve", s.document.current.copy(settings = next), now()))
    }

    fun setProfile(profile: Profile) {
        val s = _state.value
        if (s.settings.profile == profile) return
        commitDocument(s.document.commit("Profile ${profile.label}", s.document.current.copy(settings = s.settings.with(profile)), now()))
    }

    /** Copies this photo's global edits (not its crop, retouching or masks) to paste on other photos. */
    fun copyEdits() {
        val document = _state.value.document
        val settings = document.current.settings
        val look = document.look?.takeIf { it != Look.NONE }
        if (settings.isDefault && look == null && document.lut == null) {
            _state.update { it.copy(message = "Nothing to copy yet: move a slider first") }
            return
        }
        // R-036: the look comes along with the sliders.
        val copied = EditPaste.copy(settings, look, document.lookStrength, now(), lut = document.lut)
        clipboard.put(copied)
        _state.update { it.copy(message = "Copied ${copied.label}. Paste it here on another photo, or on several from the gallery.") }
    }

    /** Puts the copied edits onto this photo as one history step, keeping its crop, retouching and masks. */
    fun pasteEdits() {
        val copied = clipboard.copied.value ?: return
        val s = _state.value
        val next = EditPaste.apply(s.document.current, copied)
        if (next == s.document.current) {
            _state.update { it.copy(message = "This photo already has those edits") }
            return
        }
        commitDocument(s.document.commit("Paste edits", next, now()))
    }

    /** Puts an imported style on this photo as one history step: the groups it sets, nothing else (R-028). */
    fun applyStyle(style: UserStyle) {
        if (StyleApply.isLut(style)) {
            applyLutStyle(style)
            return
        }
        val s = _state.value
        val next = StyleApply.onto(s.document.current.settings, style)
        if (next == s.document.current.settings) {
            _state.update { it.copy(message = "This photo already has ${style.name}") }
            return
        }
        commitDocument(s.document.commit(StyleApply.label(style), s.document.current.copy(settings = next), now()))
    }

    /**
     * Puts an imported .cube style in the look's place as one history step (R-053), at the
     * strength picked on import; tapping the one already shown keeps it as it is.
     */
    private fun applyLutStyle(style: UserStyle) {
        if (_look.value.lutId == style.id) {
            _state.update { it.copy(message = "This photo already has ${style.name}") }
            return
        }
        viewModelScope.launch {
            val table = lutFor(style)
            if (table == null) {
                _state.update { it.copy(message = "${style.name} could not be read. Import it again to use it.") }
                return@launch
            }
            commitLook(LookChoice(Look.NONE, style.amount, lutId = style.id, lutName = style.name, lut = table))
        }
    }

    /** The table of [style], read once and kept (R-053); null when it could not be read. */
    private suspend fun lutFor(style: UserStyle): CubeLut? {
        synchronized(lutCache) { lutCache[style.id] }?.let { return it }
        val table = withContext(Dispatchers.IO) { runCatching { styleRepository.lut(style) }.getOrNull() } ?: return null
        synchronized(lutCache) { lutCache[style.id] = table }
        return table
    }

    /**
     * The look to show for [document]: its look, or its imported .cube style with the table once
     * read. A table not read yet is read now, and shown when it arrives (R-053).
     */
    private fun lookChoiceOf(document: PhotoDocument): LookChoice {
        val id = document.lut ?: return LookChoice(document.look ?: Look.NONE, document.lookStrength).clamped()
        val cached = synchronized(lutCache) { lutCache[id] }
        val name = _userStyles.value.firstOrNull { it.id == id }?.name ?: IMPORTED_STYLE
        if (cached == null) {
            viewModelScope.launch {
                val loaded = withLutLoaded(LookChoice(Look.NONE, document.lookStrength, lutId = id, lutName = name))
                if (loaded.lut != null && _look.value.lutId == id && _look.value.lut == null) {
                    _look.value = _look.value.copy(lut = loaded.lut, lutName = loaded.lutName)
                    developRequests.trySend(Unit)
                }
            }
        }
        return LookChoice(Look.NONE, document.lookStrength, lutId = id, lutName = name, lut = cached).clamped()
    }

    /** [choice] with its imported .cube table read, when it has one that isn't read yet. */
    private suspend fun withLutLoaded(choice: LookChoice): LookChoice {
        val id = choice.lutId
        if (id == null || choice.lut != null) return choice
        val style = _userStyles.value.firstOrNull { it.id == id }
            ?: runCatching { styleRepository.load() }.getOrNull()?.firstOrNull { it.id == id }
            ?: return choice
        val table = lutFor(style) ?: return choice
        return choice.copy(lut = table, lutName = style.name)
    }

    /** Small previews of each style on this photo as it is now, for the Looks tab. */
    fun refreshStyleThumbs() {
        val bitmap = pixelBase?.second?.bitmap ?: return
        val styles = _userStyles.value
        if (styles.isEmpty()) return
        val settings = _state.value.document.current.settings
        styleThumbJob?.cancel()
        styleThumbJob = viewModelScope.launch(Dispatchers.Default) {
            val small = EditorLookRender.thumbnailBase(bitmap, STYLE_THUMB_LONG_SIDE) ?: return@launch
            val w = small.width
            val h = small.height
            val px = IntArray(w * h)
            small.getPixels(px, 0, w, 0, 0, w, h)
            val work = DevelopAuto.Work(px, w, h)
            _styleThumbs.value = styles.associate { style ->
                val developed = work.develop(StyleApply.onto(settings, style))
                // A .cube style is drawn over the photo as it is, in the look's place (R-053).
                val shown = if (StyleApply.isLut(style)) lutFor(style)?.applyTo(developed) ?: developed else developed
                style.id to com.presetcam.processing.WorkingGamut.labelForScreen(
                    Bitmap.createBitmap(shown, w, h, Bitmap.Config.ARGB_8888), _state.value.wideGamut,
                )
            }
        }
    }

    fun selectMixColour(colour: MixColour) = _state.update { it.copy(mixColour = colour) }

    fun selectGradeZone(zone: GradeZone) = _state.update { it.copy(gradeZone = zone) }

    /** Works out Auto or Enhance for the photo as it is now and applies it at full strength. */
    fun runAuto(kind: AutoKind) {
        val s = _state.value
        if (s.autoBusy) return
        // Running it again from an Auto result starts from what was there before it.
        val base = s.auto?.base ?: s.settings
        // The same for Smart retouch's steps: a second run replaces the first one's, never adds to them.
        val stepsBase = s.auto?.stepsBase ?: s.document.current.steps
        withWork { work ->
            val faces = autoFaces()
            val amount = if (kind == AutoKind.RETOUCH) {
                smartRetouch(work, base, faces, stepsBase)
            } else {
                val full = withContext(Dispatchers.Default) {
                    if (kind == AutoKind.AUTO) DevelopAuto.auto(work, base, faces) else DevelopAuto.enhance(work, base, faces)
                }
                AutoAmount(kind, base, full)
            }
            val now = _state.value
            // Auto changes many adjustments at once, so compare shows the whole edit again.
            _state.update { it.copy(auto = amount, focusParam = null) }
            val settings = DevelopAuto.scaled(base, amount.full, amount.amount)
            val steps = amount.stepsBase?.let { it + amount.scaledSteps() } ?: now.document.current.steps
            commitDocument(now.document.commit(kind.label, now.document.current.copy(settings = settings, steps = steps), now()), keepAuto = true)
        }
    }

    /**
     * Smart retouch's plan for this photo. Noise is measured on the full-size original: heavy
     * noise goes to the AI denoise model when it is downloaded, lighter noise to the develop
     * sliders. Faces get the portrait Retouch at a gentle strength, which reads each face and
     * applies only the fixes it needs (spots, under-eye shadows, uneven tone) and never reshapes.
     */
    private suspend fun smartRetouch(work: DevelopAuto.Work, base: DevelopSettings, faces: List<DevelopAuto.FaceArea>, stepsBase: List<EditStep>): AutoAmount {
        val reading = try {
            editor.measureNoise(fullSize())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            diagnostics.warn(TAG, "Smart retouch could not measure noise: ${e.message}")
            null
        } finally {
            releaseFullSizeIfUnused()
        }
        val level = reading?.level
        val denoiseModel = _state.value.installed[ModelTask.DENOISE]
        // The AI model only where it can run on this photo on this phone; otherwise the sliders clean it.
        val aiDenoise = reading != null && denoiseModel != null && (level == NoiseLevel.MEDIUM || level == NoiseLevel.HIGH) &&
            gateFor(EditTool.AI_DENOISE) == null
        val full = withContext(Dispatchers.Default) { DevelopAuto.retouch(work, base, faces, level, aiDenoise) }
        val steps = buildList {
            if (aiDenoise) add(EditStep.of(EditTool.AI_DENOISE).copy(intensity = reading!!.suggestedDenoise))
            if (originalFaces.any { it.contours != null }) add(EditStep.of(EditTool.RETOUCH).copy(intensity = SMART_RETOUCH_FACE))
        }
        diagnostics.event(TAG, "Smart retouch: noise ${level?.label ?: "unknown"}, AI denoise $aiDenoise, faces ${originalFaces.size}")
        return AutoAmount(AutoKind.RETOUCH, base, full, amount = SMART_RETOUCH_START, steps = steps, stepsBase = stepsBase)
    }

    /** The photo's faces as fractions of its size, for Auto's face-aware exposure. */
    private fun autoFaces(): List<DevelopAuto.FaceArea> {
        if (fullWidth <= 0 || fullHeight <= 0) return emptyList()
        val w = fullWidth.toFloat()
        val h = fullHeight.toFloat()
        return originalFaces.map { DevelopAuto.FaceArea(it.bounds.left / w, it.bounds.top / h, it.bounds.right / w, it.bounds.bottom / h) }
    }

    /** Auto or Enhance's Strength slider moved to [amount] percent (0..150); live while dragging. */
    fun moveAutoAmount(amount: Float) {
        val a = _state.value.auto ?: return
        val next = a.copy(amount = amount.coerceIn(0f, AUTO_MAX))
        _state.update { it.copy(auto = next, settings = DevelopAuto.scaled(next.base, next.full, next.amount), dragging = DevelopParam.EXPOSURE) }
        developRequests.trySend(Unit)
    }

    /** The Strength slider was let go: the scaled result becomes one step. */
    fun endAutoAmount() {
        val s = _state.value
        val a = s.auto ?: return
        _state.update { it.copy(dragging = null) }
        val label = "${a.kind.label} ${a.amount.roundToInt()}%"
        val steps = a.stepsBase?.let { it + a.scaledSteps() } ?: s.document.current.steps
        commitDocument(s.document.commit(label, s.document.current.copy(settings = s.settings, steps = steps), now()), keepAuto = true)
    }

    /** Applies a white balance preset; Auto works out the scene's light first. */
    fun applyWhiteBalance(preset: WhiteBalancePreset) {
        if (preset != WhiteBalancePreset.AUTO) {
            applySettings("White balance: ${preset.label}", mapOf(DevelopParam.TEMPERATURE to preset.temp, DevelopParam.TINT to preset.tint))
            return
        }
        val known = _state.value.autoWhiteBalance
        if (known != null) {
            applySettings("White balance: Auto", mapOf(DevelopParam.TEMPERATURE to known.first, DevelopParam.TINT to known.second))
            return
        }
        withWork { work ->
            val (t, n) = withContext(Dispatchers.Default) { DevelopAuto.whiteBalance(work) }
            _state.update { it.copy(autoWhiteBalance = t to n) }
            applySettings("White balance: Auto", mapOf(DevelopParam.TEMPERATURE to t, DevelopParam.TINT to n))
        }
    }

    /** Turns black and white on with a mix worked out for this photo, so colours keep apart. */
    fun autoMono() {
        withWork { work ->
            val mix = withContext(Dispatchers.Default) { DevelopAuto.monoMix(work) }
            applySettings("Black & white: Auto", mix + (DevelopParam.BW to 1f))
        }
    }

    /** Black and white with a classic film filter's mix. */
    fun applyMonoFilter(filter: MonoFilter) {
        applySettings("Black & white: ${filter.label} filter", filter.settings() + (DevelopParam.BW to 1f))
    }

    /** The next tap on the photo picks for [target]; null stops picking. */
    fun startPick(target: PickTarget?) = _state.update { it.copy(picking = target) }

    /**
     * A tap on the photo while picking, at ([fx], [fy]) as fractions of its width and height.
     * White balance makes that spot grey (from the photo before any develop setting, as the
     * engine applies white balance first); a mixer pick selects the colour seen there.
     */
    fun pickAt(fx: Float, fy: Float) {
        val s = _state.value
        val target = s.picking ?: return
        _state.update { it.copy(picking = null) }
        if (fx !in 0f..1f || fy !in 0f..1f) return
        when (target) {
            PickTarget.WHITE_BALANCE -> {
                val bitmap = pixelBase?.second?.bitmap ?: return
                viewModelScope.launch {
                    val neutral = withContext(Dispatchers.Default) {
                        val w = bitmap.width
                        val h = bitmap.height
                        val px = IntArray(w * h)
                        bitmap.getPixels(px, 0, w, 0, 0, w, h)
                        val radius = max(1, (max(w, h) * PICK_RADIUS).roundToInt())
                        val c = WhiteBalance.sample(px, w, h, (fx * (w - 1)).roundToInt(), (fy * (h - 1)).roundToInt(), radius)
                        if (ColorMath.luminance(c[0], c[1], c[2]) < PICK_DARKEST) null else WhiteBalance.neutralise(c)
                    }
                    if (neutral == null) {
                        _state.update { it.copy(message = "That spot is too dark to judge. Tap something white or light grey.") }
                        return@launch
                    }
                    applySettings("White balance picker", mapOf(DevelopParam.TEMPERATURE to neutral.temp, DevelopParam.TINT to neutral.tint))
                    if (neutral.outOfRange) {
                        _state.update { it.copy(message = "That spot is quite colourful, so it may not be grey in real life. Tap something white or grey for the best result.") }
                    }
                }
            }
            PickTarget.MIX_COLOUR -> {
                val bitmap = s.preview ?: return
                val x = (fx * (bitmap.width - 1)).roundToInt()
                val y = (fy * (bitmap.height - 1)).roundToInt()
                val c = bitmap.getPixel(x, y)
                val lab = FloatArray(3)
                ColorMath.linearToOklab(
                    ColorMath.srgbToLinearExact(((c shr 16) and 0xFF) / 255f),
                    ColorMath.srgbToLinearExact(((c shr 8) and 0xFF) / 255f),
                    ColorMath.srgbToLinearExact((c and 0xFF) / 255f),
                    lab,
                )
                val chroma = kotlin.math.sqrt(lab[1] * lab[1] + lab[2] * lab[2])
                if (chroma < PICK_GREY) {
                    _state.update { it.copy(message = "That spot is nearly grey. Tap a colour to adjust it.") }
                    return
                }
                val hue = (Math.toDegrees(kotlin.math.atan2(lab[2], lab[1]).toDouble()).toFloat() + 360f) % 360f
                val colour = MixColour.entries.minBy { m -> kotlin.math.abs(((m.hue - hue + 540f) % 360f) - 180f) }
                _state.update { it.copy(mixColour = colour, message = "${colour.label} selected") }
            }
        }
    }

    /** Runs [block] with the photo as it is now, made small for Auto, keeping the result while it is the same photo. */
    private fun withWork(block: suspend (DevelopAuto.Work) -> Unit) {
        val bitmap = pixelBase?.second?.bitmap ?: return
        viewModelScope.launch {
            _state.update { it.copy(autoBusy = true) }
            try {
                val work = autoWork?.takeIf { it.first === bitmap }?.second ?: withContext(Dispatchers.Default) {
                    val w = bitmap.width
                    val h = bitmap.height
                    val px = IntArray(w * h)
                    bitmap.getPixels(px, 0, w, 0, 0, w, h)
                    DevelopAuto.work(px, w, h)
                }.also { autoWork = bitmap to it }
                block(work)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Auto failed: ${e.message}")
                _state.update { it.copy(message = "Could not work out the settings: ${FailureText.cause(e)}") }
            } finally {
                _state.update { it.copy(autoBusy = false) }
            }
        }
    }

    private fun commitSettings(param: DevelopParam, settings: DevelopSettings) {
        val s = _state.value
        val state = s.document.current.copy(settings = settings)
        commitDocument(s.document.commitSlider(param, state, now()))
    }

    /** Makes [document] current, keeps it, and draws what changed. */
    private fun commitDocument(document: PhotoDocument, keepAuto: Boolean = false) {
        val before = _state.value.document.current
        val beforeDoc = _state.value.document
        if (document.look != beforeDoc.look || document.lookStrength != beforeDoc.lookStrength || document.lut != beforeDoc.lut) {
            // Undo, redo, the history list or a version brought another look back (R-031).
            _look.value = lookChoiceOf(document)
            _saved.value = null
        }
        _state.update {
            it.copy(document = document, settings = document.current.settings, dragging = null, auto = if (keepAuto) it.auto else null)
        }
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
        if (working == null) return
        val name = s.compareWith
        val toOriginal = name == COMPARE_ORIGINAL
        val version = name?.takeIf { !toOriginal }?.let { n -> s.document.versions.firstOrNull { it.name == n } }
        if (name != null && !toOriginal && version == null) _state.update { it.copy(compareWith = null) }
        val session = s.session
        val current = s.document.current
        // A slider panel is open and its section changes the photo: compare shows the photo with
        // every other edit and without this section. The "before" settings stay the same while a
        // slider of the section moves, so the image is drawn once and is ready when held.
        val group = s.tab.developGroup?.takeIf { session == null && version == null && !toOriginal }
        val section = group?.let { sectionOf(it) }
        val scoped = if (group != null && section != null && CompareScope.changes(current.settings, group, section)) {
            CompareScope.without(current.settings, group, section)
        } else {
            null
        }
        val developed = pixelBase
        // While a tool's or a section's slider moves, what it is compared with stays the same: don't redraw it.
        val key = listOf(
            toOriginal, version, session?.step?.tool, group, section, scoped,
            if (session != null) current else current.geometry,
            developed?.second?.bitmap?.takeIf { session == null }, base.bitmap,
        )
        // A run that was cancelled never drew its image, so only a finished or running one counts.
        if (key == compareKey || (key == compareRunning && compareJob?.isActive == true)) return
        compareJob?.cancel()
        compareRunning = key
        compareJob = viewModelScope.launch {
            try {
                val (title, image) = when {
                    toOriginal -> "Original" to base.bitmap
                    version != null -> {
                        val steps = version.state.steps
                        val pixels = if (steps.isEmpty()) base else editor.render(base.bitmap, base.frame, base.faces, steps, s.installed, checkIdentity = false, upscaleLongSide = PREVIEW_LONG_SIDE)
                        val k = EditHistory(steps).scale
                        val a = withSkinGuard(engine.analyse(pixels.bitmap), version.state.settings, steps)
                        version.name to engine.develop(pixels.bitmap, version.state.settings, a, fullWidth * k, fullHeight * k, geometry = version.state.geometry)
                    }
                    // A tool is open: the photo with everything else, just without this tool.
                    session != null -> {
                        val steps = s.document.current.steps
                        // Quietly: the compare image must never leave a progress note on screen that only the main render clears.
                        val pixels = committedRender(base, steps) { _, _ -> }
                        val k = EditHistory(steps).scale
                        val a = withSkinGuard(compareAnalysisOf(pixels.bitmap), s.document.current.settings, steps)
                        "Before ${session.step.tool.label}" to engine.develop(pixels.bitmap, s.document.current.settings, a, fullWidth * k, fullHeight * k, geometry = s.document.current.geometry)
                    }
                    // A slider section open: the photo with every other change, without this section.
                    scoped != null && group != null && section != null && developed != null -> {
                        val (steps, pixels) = developed
                        val k = EditHistory(steps).scale
                        val a = withSkinGuard(analysisOf(pixels.bitmap), scoped, steps)
                        CompareScope.title(group, section) to engine.develop(pixels.bitmap, scoped, a, fullWidth * k, fullHeight * k, geometry = s.document.current.geometry)
                    }
                    else -> "Original" to base.bitmap
                }
                // The screen shows the crop while no tool is open, so the compare shows it too:
                // otherwise the uncropped photo would be squeezed into the cropped frame.
                val shown = if (session == null && !GeometryBitmap.isIdentity(current.geometry)) {
                    withContext(Dispatchers.Default) { GeometryBitmap.apply(image, current.geometry) }
                } else {
                    image
                }
                compareKey = key
                // Only the open section (or tool) is taken away, so the look stays on the "before" image.
                val looked = session != null || scoped != null
                _state.update { it.copy(compareImage = shown, compareTitle = title, compareLooked = looked) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Compare render failed: ${e.message}")
                compareKey = null
                compareRunning = null
                _state.update { it.copy(compareImage = base.bitmap, compareTitle = "Original", compareLooked = false) }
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
        if (working == null) {
            rerender(0)
            return
        }
        viewModelScope.launch {
            val reading = try {
                editor.measureNoise(fullSize())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                null
            } finally {
                releaseFullSizeIfUnused()
            }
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

    fun setDetail(value: Int) = updateSession(SLIDER_DEBOUNCE_MS) { it.withDetail(value) }

    fun setMode(mode: ToolMode) {
        _state.update { it.copy(eraser = false) }
        updateSession(0) { it.withMode(mode) }
    }

    fun setMask(mask: MaskTarget) = updateSession(0) { it.withMask(mask) }

    /** Where a Light, Colour or Detail tool works (spec B-49). */
    fun setArea(area: com.presetcam.domain.edit.EditArea) {
        if (!area.isAi) {
            updateSession(0) { it.withArea(area) }
            return
        }
        // AI areas: the model comes down the first time (2 to 16 MB), then the mask is found on
        // the photo; the preview re-renders with the tool limited to it.
        viewModelScope.launch {
            _state.update { it.copy(busy = "Finding ${area.label.lowercase()}", progress = null) }
            val problem = editor.prepareArea(area) { f -> _state.update { it.copy(busy = "Getting the ${area.label.lowercase()} mask", progress = f) } }
            _state.update { it.copy(busy = null, progress = null, message = problem ?: it.message) }
            if (problem == null) updateSession(0) { it.withArea(area) }
        }
    }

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

    /**
     * The last developed preview before the crop, for the crop screen (which shows the whole
     * picture with the crop box on it). Null until the photo has been drawn once.
     */
    var cropSource: android.graphics.Bitmap? = null
        private set

    /** The crop screen's result: one history step (undo and redo cover it), then the preview redrawn. */
    fun setGeometry(g: GeometrySettings) {
        val s = _state.value
        commitDocument(s.document.commit("Crop & rotate", s.document.current.copy(geometry = g), now()))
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
            releaseFullSizeIfUnused()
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
        if (working == null) return null
        val scale = _state.value.history.scale
        // A save past Android's one-photo limit writes the upscale straight to the file, so only the side limit and memory apply.
        return when (val d = DeviceGate.decide(model, profiler.profile(), fullWidth * scale, fullHeight * scale, streamToFile = true)) {
            is GateDecision.Blocked -> d.reason
            is GateDecision.Allowed -> null
        }
    }

    // --- Rendering ---------------------------------------------------------------------

    /** Runs the pixel steps (committed and open tool) on the preview, then develops it. */
    private fun rerender(delayMs: Long) {
        val photo = working ?: return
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
                // The models run one at a time: the preview goes first, the full size after it.
                val previewNeedsAi = pending?.tool?.kind == ToolKind.AI ||
                    (fullAiStepsOf(committedSteps).isNotEmpty() && aiPrefix?.first != fullAiStepsOf(committedSteps))
                if (pixelBase?.first != steps && previewNeedsAi) cancelFullAi()
                if (pixelBase?.first != steps) {
                    _state.update { it.copy(busy = "Rendering", progress = null) }
                    val done = committedRender(base, committedSteps)
                    var note: String? = null
                    var failed = false
                    val pixels = if (pending == null) {
                        done
                    } else {
                        val r = editor.render(done.bitmap, done.frame, done.faces, listOf(pending), s.installed, checkIdentity = false, progress = ::onProgress, upscaleLongSide = PREVIEW_LONG_SIDE)
                        val report = r.reports.firstOrNull()
                        failed = report != null && !report.applied
                        note = report?.takeIf { !it.applied }?.note ?: report?.let { fullPhotoNote(pending, it, committedSteps) }
                        r
                    }
                    pixelBase = steps to pixels
                    _state.update { it.copy(toolNote = note ?: toolInfo, toolFailed = failed) }
                }
                _state.update { it.copy(before = base.bitmap, busy = null, progress = null) }
                developRequests.trySend(Unit)
                refreshCompare()
                if (detailArea != null) renderDetail(0) else prepareFullAi(committedSteps)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Render failed: ${e.message}")
                _state.update { it.copy(busy = null, progress = null, message = "Could not render: ${FailureText.cause(e)}") }
            }
        }
    }

    /** Develops the pixel base with the settings on screen; one runs at a time, the newest wins. */
    private suspend fun runDevelop() {
        val (steps, pixels) = pixelBase ?: return
        if (working == null) return
        val s = _state.value
        try {
            // The analysis is in photo units, so the full one serves the smaller live copy too.
            val a = withSkinGuard(analysisOf(pixels.bitmap), s.settings, steps)
            val clipping = s.showClipping || s.dragging in CLIPPING_WHILE_DRAGGING
            val k = EditHistory(steps).scale
            // While a finger moves a slider the photo is drawn at about screen size, so it follows
            // the finger at once; the full preview is drawn the moment the finger lifts. Detail
            // sliders, Texture and grain keep the full preview, since fine detail is what they change (R-035).
            val live = com.presetcam.domain.develop.DraftPolicy.usesDraft(s.dragging, s.curveDragging)
            val source = if (live) draftOf(pixels.bitmap) else pixels.bitmap
            val target = outputFor(source.width, source.height)
            val developed = engine.develop(source, s.settings, a, fullWidth * k, fullHeight * k, clipping, target = target, geometry = s.document.current.geometry)
            if (source === pixels.bitmap) cropSource = developed
            // The crop shows on the preview except while a tool is open: tools take taps in the
            // photo's own coordinates, so they work on the whole, uncropped picture.
            val geometry = s.document.current.geometry
            val out = if (s.session == null && !GeometryBitmap.isIdentity(geometry)) {
                withContext(Dispatchers.Default) { GeometryBitmap.apply(developed, geometry) }
            } else {
                developed
            }
            val histogram = if (clipping) null else histogramOf(out, _look.value)
            _state.update { it.copy(preview = out, histogram = histogram ?: it.histogram, engine = engine.mode) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            diagnostics.warn(TAG, "Develop failed: ${e.message}")
            _state.update { it.copy(message = "Could not draw the photo: ${FailureText.cause(e)}") }
        }
    }

    /**
     * The histogram of [out] as the screen shows it: through the look when one is on (R-036), on a
     * small copy, since the look is drawn over the preview and was missing from the graph.
     */
    private suspend fun histogramOf(out: Bitmap, look: LookChoice): Histogram = withContext(Dispatchers.Default) {
        val c = look.clamped()
        val looked = if (c.active) {
            val small = EditorLookRender.thumbnailBase(out, HISTOGRAM_LOOK_LONG_SIDE)
            val graded = small?.let { EditorLookRender.apply(it, c) }
            if (small != null && graded !== small && small !== out) small.recycle()
            graded
        } else {
            null
        }
        val src = looked ?: out
        val px = IntArray(src.width * src.height)
        src.getPixels(px, 0, src.width, 0, 0, src.width, src.height)
        if (looked != null && looked !== out) looked.recycle()
        Histogram.of(px, if (looked != null) 1 else HISTOGRAM_STEP)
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

    /** A screen-size copy of [bitmap] for drawing while a slider moves; made once per pixel base. */
    private suspend fun draftOf(bitmap: Bitmap): Bitmap {
        draft?.takeIf { it.first === bitmap }?.let { return it.second }
        val long = max(bitmap.width, bitmap.height)
        if (long <= DRAFT_LONG_SIDE) return bitmap
        val small = withContext(Dispatchers.Default) { editor.downscale(bitmap, DRAFT_LONG_SIDE) }
        draft = bitmap to small
        return small
    }

    private suspend fun analysisOf(bitmap: Bitmap): DevelopAnalysis {
        analysis?.takeIf { it.first === bitmap }?.let { return it.second }
        return engine.analyse(bitmap).also { analysis = bitmap to it }
    }

    /**
     * [a] with Dehaze's skin guard when [settings] clear haze (Dehaze above 0): the skin model's
     * face and body skin of the photo, so Dehaze holds its change to people's skin (1.23.28 review).
     * The mask is read once per photo on the unedited preview, in photo units, so the live copy,
     * the compare images and the full-size save all use the same one; when [steps] moved or filled
     * pixels (Slim, a reshape, Body slim, eraser, Heal, Remove) it is read on the photo as those
     * steps left it instead. The guarded analysis is kept, so the GPU uploads it once. Without a
     * face, or when the model can't run, [a] is returned and Dehaze tells skin by colour.
     */
    private suspend fun withSkinGuard(a: DevelopAnalysis, settings: DevelopSettings, steps: List<EditStep>): DevelopAnalysis {
        if (settings[DevelopParam.DEHAZE] <= 0f) return a
        val source = if (steps.any { it.tool.changesWhereSkinIs && !it.isNoOp }) {
            pixelBase?.takeIf { it.first == steps }?.second
        } else {
            previewBase
        } ?: return a
        val held = skinGuard
        val guard = if (held != null && held.first === source.bitmap) {
            held.second
        } else {
            val read = try {
                editor.dehazeSkinGuard(source.bitmap, source.faces)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Dehaze skin guard unavailable: ${e.message.orEmpty()}")
                null
            }
            skinGuard = source.bitmap to read
            read
        }
        if (guard == null) return a
        guardedAnalysis?.takeIf { it.first === a && it.second === guard }?.let { return it.third }
        return a.withSkinGuard(guard).also { guardedAnalysis = Triple(a, guard, it) }
    }

    private fun onProgress(label: String, f: Float) =
        _state.update { it.copy(busy = progressClock.label(label, f, SystemClock.elapsedRealtime()), progress = f) }

    /** The committed steps on the preview, cached; AI results are cached by recipe prefix too. */
    private suspend fun committedRender(
        base: RenderResult,
        steps: List<EditStep>,
        progress: (String, Float) -> Unit = ::onProgress,
    ): RenderResult {
        if (steps.isEmpty()) return base
        committed?.takeIf { it.first == steps }?.let { return it.second }
        val installed = _state.value.installed
        val lastAi = steps.indexOfLast { it.tool.kind == ToolKind.AI }
        val result = if (lastAi < 0) {
            editor.render(base.bitmap, base.frame, base.faces, steps, installed, checkIdentity = false, progress = progress, upscaleLongSide = PREVIEW_LONG_SIDE)
        } else {
            val prefix = steps.take(lastAi + 1)
            val ai = aiPrefix?.takeIf { it.first == prefix }?.second
                ?: editor.render(base.bitmap, base.frame, base.faces, prefix, installed, checkIdentity = true, progress = progress, upscaleLongSide = PREVIEW_LONG_SIDE)
                    .also { aiPrefix = prefix to it }
            editor.render(ai.bitmap, ai.frame, ai.faces, steps.drop(lastAi + 1), installed, checkIdentity = false, progress = progress, upscaleLongSide = PREVIEW_LONG_SIDE)
        }
        committed = steps to result
        return result
    }

    private fun previewBaseOf(photo: Bitmap): RenderResult = previewBase ?: run {
        val small = editor.downscale(photo, PREVIEW_LONG_SIDE)
        // Faces are in full-size pixels, so the preview's scale is against the full photo.
        val k = small.width.toFloat() / fullWidth
        RenderResult(small, originalFaces.map { FaceFinder.scaled(it, k) }, Frame(0f, 0f, k), emptyList()).also { previewBase = it }
    }

    /**
     * Renders the zoomed-in area from the full-resolution original, at about screen size, with
     * the same steps and settings as the save, so fine detail can be judged at 100% and beyond.
     */
    private fun renderDetail(delayMs: Long) {
        if (working == null) return
        val area = detailArea ?: return
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            val s = _state.value
            if (s.dragging != null || s.curveDragging) return@launch
            // Below 1.3x the preview already shows the detail: no patch needed, and no full-size decode.
            val longest = max(area.right - area.left, area.bottom - area.top).coerceAtLeast(1f)
            val previewScale = previewBase?.frame?.scale ?: 1f
            if (min(1f, DETAIL_LONG_SIDE / longest) < previewScale * 1.3f) {
                _state.update { it.copy(detail = null) }
                return@launch
            }
            val photo = try {
                fullSize()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                diagnostics.warn(TAG, "Detail render could not decode the full photo: ${e.message}")
                return@launch
            }
            if (detailArea !== area) return@launch
            val left = area.left.roundToInt().coerceIn(0, photo.width - 1)
            val top = area.top.roundToInt().coerceIn(0, photo.height - 1)
            val right = area.right.roundToInt().coerceIn(left + 1, photo.width)
            val bottom = area.bottom.roundToInt().coerceIn(top + 1, photo.height)
            val w = right - left
            val h = bottom - top
            val k = min(1f, DETAIL_LONG_SIDE.toFloat() / max(w, h))
            try {
                val committed = s.document.current.steps
                val open = s.session?.step?.takeIf { !it.isNoOp }
                // The zoomed area at full detail for a list of steps: what the screen shows at 100%.
                suspend fun patchOf(steps: List<EditStep>): Bitmap {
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
                    val frame = engine.frameFor(f / scale, photo.width * scale.toFloat(), photo.height * scale.toFloat(), s.document.current.geometry)
                    val a = withSkinGuard(pixelBase?.second?.bitmap?.let { analysisOf(it) } ?: engine.analyse(r.bitmap), s.settings, steps)
                    val developed = engine.developRegion(r.bitmap, (el * f).roundToInt(), (et * f).roundToInt(), frame, s.settings, a)
                    val cx = ((left - el) * f).roundToInt().coerceIn(0, developed.width - 1)
                    val cy = ((top - et) * f).roundToInt().coerceIn(0, developed.height - 1)
                    val cw = (w * f).roundToInt().coerceIn(1, developed.width - cx)
                    val ch = (h * f).roundToInt().coerceIn(1, developed.height - cy)
                    return Bitmap.createBitmap(developed, cx, cy, cw, ch)
                }
                if ((committed + listOfNotNull(open)).any { it.tool.kind == ToolKind.AI }) cancelFullAi()
                val core = patchOf(committed + listOfNotNull(open))
                // An AI tool is open: its own before, at the same full detail, so compare shows
                // exactly what the model added (a preview-sized before would look softer than it is).
                val beforeCore = if (open?.tool?.modelTask != null) patchOf(committed) else null
                _state.update { it.copy(detail = DetailPatch(core, Box(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()), beforeCore)) }
                prepareFullAi(committed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Detail render failed: ${e.message}")
            }
        }
    }

    /** Renders the full photo, saves it as a new picture and writes the edit report. */
    fun save() {
        if (working == null) return
        val uri = _state.value.source ?: return
        if (_state.value.session != null) applyTool()
        val current = _state.value.document.current
        val history = EditHistory(current.steps)
        val settings = current.settings
        val tapped = _look.value
        if (current.isOriginal && !tapped.active && tapped.lutId == null) {
            pendingShare = null
            _state.update { it.copy(message = "Nothing to save yet") }
            return
        }
        renderJob?.cancel()
        _state.update { it.copy(saving = true, busy = "Saving", progress = null) }
        // Not the screen's scope: leaving the editor mid-save used to cancel the save without a word (R-066).
        saveJob = outlives.launch(Dispatchers.Main.immediate) {
            val started = SystemClock.elapsedRealtime()
            try {
                // An imported .cube style whose table is still loading is waited for, not left out (R-053).
                val look = withLutLoaded(tapped)
                _state.update { it.copy(busy = "Full size: opening") }
                val full = fullSize()
                val opened = SystemClock.elapsedRealtime()
                val last = history.steps.lastOrNull()
                val lastScale = last?.tool?.modelTask?.scale ?: 1
                val lastModel = last?.tool?.modelTask?.let { _state.value.installed[it] }
                if (last != null && lastModel != null && lastScale > 1 &&
                    full.width.toLong() * full.height * lastScale * lastScale > DeviceGate.MAX_OUTPUT_PIXELS
                ) {
                    saveStreamed(full, uri, history, last, lastModel, look)
                    return@launch
                }
                val prepared = fullAiFor(history.steps)?.let { awaitFullAi(it) }
                val result = if (history.steps.isEmpty()) {
                    RenderResult(full, originalFaces, Frame.IDENTITY, emptyList())
                } else if (prepared != null) {
                    val rest = history.steps.drop(prepared.steps.size)
                    val r = editor.render(prepared.result.bitmap, prepared.result.frame, prepared.result.faces, rest, _state.value.installed, checkIdentity = false) { label, f ->
                        _state.update { it.copy(busy = progressClock.label("Full size: $label", f, SystemClock.elapsedRealtime()), progress = f) }
                    }
                    RenderResult(r.bitmap, r.faces, r.frame, prepared.result.reports + r.reports)
                } else {
                    editor.render(full, Frame.IDENTITY, originalFaces, history.steps, _state.value.installed, checkIdentity = true) { label, f ->
                        _state.update { it.copy(busy = progressClock.label("Full size: $label", f, SystemClock.elapsedRealtime()), progress = f) }
                    }
                }
                val rendered = SystemClock.elapsedRealtime()
                val applied = result.reports.filter { it.applied }
                if (applied.isEmpty() && settings.isDefault && !look.active && GeometryBitmap.isIdentity(current.geometry)) {
                    pendingShare = null
                    _state.update { it.copy(saving = false, busy = null, progress = null, message = "Nothing was applied, so nothing was saved") }
                    return@launch
                }
                _state.update { it.copy(busy = "Full size: developing", progress = null) }
                // The guides come from the preview, as on screen, so the save matches it.
                val a = withSkinGuard(
                    pixelBase?.takeIf { it.first == history.steps }?.second?.bitmap?.let { analysisOf(it) }
                        ?: run {
                            val small = editor.downscale(result.bitmap, PREVIEW_LONG_SIDE)
                            engine.analyse(small).also { small.recycle() }
                        },
                    settings,
                    history.steps,
                )
                val developed = if (settings.isDefault) {
                    result.bitmap
                } else {
                    engine.develop(result.bitmap, settings, a, result.bitmap.width, result.bitmap.height, tile = SAVE_TILE, geometry = current.geometry)
                }
                val developedAt = SystemClock.elapsedRealtime()
                // Each stage frees the one before as soon as it is done, so a big upscale needs
                // memory for two copies at a time, not four.
                if (developed !== result.bitmap && result.bitmap !== full) result.bitmap.recycle()
                // Crop and rotate, then the look last, over the developed photo, as the screen draws it.
                val framed = withContext(Dispatchers.Default) { GeometryBitmap.apply(developed, current.geometry) }
                if (framed !== developed && developed !== full) developed.recycle()
                val finalBitmap = EditorLookRender.apply(framed, look)
                if (framed !== finalBitmap && framed !== full) framed.recycle()
                val lookPart = look.takeIf { it.active }?.let { "Look ${EditorLookMath.label(it)}" }
                val parts = applied.map { "${EditTool.valueOf(it.tool).label} ${it.intensity}" } +
                    listOfNotNull(settings.summary().takeIf { it.isNotEmpty() }, "Crop & rotate".takeIf { !GeometryBitmap.isIdentity(current.geometry) }, lookPart)
                val summary = "Lumora edits: " + parts.joinToString(", ")
                // Spec B-28: the copy says in XMP when it holds generated, reconstructed or reshaped content.
                val provenance = EditProvenance.of(applied.mapNotNull { runCatching { EditTool.valueOf(it.tool) }.getOrNull() })
                val geometry = current.geometry
                val reframe: (suspend (android.graphics.Bitmap) -> android.graphics.Bitmap)? =
                    if (GeometryBitmap.isIdentity(geometry)) null else { map -> GeometryBitmap.apply(map, geometry) }
                val framedAt = SystemClock.elapsedRealtime()
                val saved = editor.saveCopy(finalBitmap, uri, summary, provenance.xmp(), reframe)
                val written = SystemClock.elapsedRealtime()
                // Where a save's time goes on this phone, for the shared diagnostics report (R-066).
                diagnostics.event(
                    TAG,
                    "Saved ${finalBitmap.width}x${finalBitmap.height} in ${written - started} ms: open ${opened - started}, " +
                        "edits ${rendered - opened}, develop ${developedAt - rendered} (${engine.mode}), " +
                        "crop and look ${framedAt - developedAt}, write ${written - framedAt}",
                )
                writeReport(uri, saved, full, finalBitmap, history, result.reports, settings)
                if (finalBitmap !== full) finalBitmap.recycle()
                _saved.value = saved
                savedFor = current to look
                // A share asked for from a screen that has since closed has nowhere to open.
                if (cleared) pendingShare = null
                pendingShare?.let { share ->
                    pendingShare = null
                    withContext(Dispatchers.Main) { share(saved) }
                }
                val skipped = result.reports.filter { !it.applied }
                val note = if (skipped.isEmpty()) "" else " Skipped: " + skipped.joinToString("; ") { "${EditTool.valueOf(it.tool).label} (${it.note})" }
                val done = "Saved a copy in Pictures/Lumora. Your original is unchanged.$note"
                _state.update { it.copy(saving = false, busy = null, progress = null, message = done) }
                toastIfClosed(done)
            } catch (e: CancellationException) {
                pendingShare = null
                _state.update { it.copy(saving = false, busy = null, progress = null) }
                throw e
            } catch (e: Exception) {
                pendingShare = null
                diagnostics.warn(TAG, "Save failed: ${e.message}")
                val failed = "Could not save: ${FailureText.cause(e)}"
                _state.update { it.copy(saving = false, busy = null, progress = null, message = failed) }
                toastIfClosed(failed)
            } catch (e: OutOfMemoryError) {
                pendingShare = null
                diagnostics.warn(TAG, "Save ran out of memory")
                val failed = "Could not save: not enough memory for the full-size photo"
                _state.update { it.copy(saving = false, busy = null, progress = null, message = failed) }
                toastIfClosed(failed)
            } finally {
                releaseFullSizeIfUnused()
            }
        }
    }

    /**
     * The full-size photo, decoded from the source the first time something needs it and held
     * until [releaseFullSizeIfUnused]. Throws when the photo can't be read.
     */
    private suspend fun fullSize(): Bitmap = fullSizeLock.withLock {
        val uri = _state.value.source ?: throw IllegalStateException("No photo is open")
        val kept = fullSize?.takeIf { it.first == uri && !it.second.isRecycled }?.second
        if (kept != null) return@withLock kept
        val bitmap = editor.load(uri)
        if (bitmap.width != fullWidth || bitmap.height != fullHeight) {
            diagnostics.warn(TAG, "Full photo decoded at ${bitmap.width}x${bitmap.height}, expected ${fullWidth}x$fullHeight")
        }
        // Another photo may have been opened while this one decoded: then it isn't kept.
        if (_state.value.source == uri) fullSize = uri to bitmap
        bitmap
    }

    /** Lets the full-size photo go unless the zoomed-in detail or a save still needs it. */
    private fun releaseFullSizeIfUnused() {
        if (detailArea == null && !_state.value.saving) fullSize = null
    }

    private fun screenLongSide(): Int = context.resources.displayMetrics.let { max(it.widthPixels, it.heightPixels) }

    private fun now(): Long = System.currentTimeMillis()

    /**
     * A save whose AI upscale would be larger than Android holds as one photo: every other edit,
     * the adjustments, crop and look are applied at the photo's own size, then the upscale, the
     * last step, is written straight to the file a band at a time.
     */
    private suspend fun saveStreamed(full: Bitmap, uri: Uri, history: EditHistory, last: EditStep, model: AcceptedModel, look: LookChoice) {
        val current = _state.value.document.current
        val settings = current.settings
        val before = history.steps.dropLast(1)
        val result = if (before.isEmpty()) {
            RenderResult(full, originalFaces, Frame.IDENTITY, emptyList())
        } else {
            editor.render(full, Frame.IDENTITY, originalFaces, before, _state.value.installed, checkIdentity = true) { label, f ->
                _state.update { it.copy(busy = progressClock.label("Full size: $label", f, SystemClock.elapsedRealtime()), progress = f) }
            }
        }
        _state.update { it.copy(busy = "Full size: developing", progress = null) }
        val developed = if (settings.isDefault) {
            result.bitmap
        } else {
            val small = editor.downscale(result.bitmap, PREVIEW_LONG_SIDE)
            val a = withSkinGuard(engine.analyse(small).also { small.recycle() }, settings, before)
            engine.develop(result.bitmap, settings, a, result.bitmap.width, result.bitmap.height, tile = SAVE_TILE, geometry = current.geometry)
        }
        if (developed !== result.bitmap && result.bitmap !== full) result.bitmap.recycle()
        val cropped = !GeometryBitmap.isIdentity(current.geometry)
        val framed = withContext(Dispatchers.Default) { GeometryBitmap.apply(developed, current.geometry) }
        if (framed !== developed && developed !== full) developed.recycle()
        val finalBitmap = EditorLookRender.apply(framed, look)
        if (framed !== finalBitmap && framed !== full) framed.recycle()
        // Face areas are in the uncropped photo's coordinates, so after a crop the upscale covers the whole photo.
        val step = if (cropped) last.copy(mask = MaskTarget.WHOLE_PHOTO) else last
        val faces = if (cropped) emptyList() else result.faces
        val applied = result.reports.filter { it.applied } + StepReport(last.tool.name, last.intensity, true)
        val lookPart = look.takeIf { it.active }?.let { "Look ${EditorLookMath.label(it)}" }
        val parts = applied.map { "${EditTool.valueOf(it.tool).label} ${it.intensity}" } +
            listOfNotNull(settings.summary().takeIf { it.isNotEmpty() }, "Crop & rotate".takeIf { cropped }, lookPart)
        val summary = "Lumora edits: " + parts.joinToString(", ")
        val provenance = EditProvenance.of(applied.mapNotNull { runCatching { EditTool.valueOf(it.tool) }.getOrNull() })
        val writing = "Full size: ${last.tool.label}, writing to file"
        _state.update { it.copy(busy = writing, progress = 0f) }
        val saved = editor.saveUpscaleStreamed(finalBitmap, faces, step, model, uri, summary, provenance.xmp()) { f ->
            _state.update { it.copy(busy = progressClock.label(writing, f, SystemClock.elapsedRealtime()), progress = f) }
        }
        val reports = result.reports + saved.report
        val savedUri = saved.uri
        if (savedUri == null) {
            if (finalBitmap !== full) finalBitmap.recycle()
            pendingShare = null
            val failed = "Could not save: ${last.tool.label} (${saved.report.note})"
            _state.update { it.copy(saving = false, busy = null, progress = null, message = failed) }
            toastIfClosed(failed)
            return
        }
        writeReport(uri, savedUri, full, finalBitmap, history, reports, settings)
        if (finalBitmap !== full) finalBitmap.recycle()
        _saved.value = savedUri
        savedFor = current to look
        if (cleared) pendingShare = null
        pendingShare?.let { share ->
            pendingShare = null
            withContext(Dispatchers.Main) { share(savedUri) }
        }
        val skipped = reports.filter { !it.applied }
        val note = if (skipped.isEmpty()) "" else " Skipped: " + skipped.joinToString("; ") { "${EditTool.valueOf(it.tool).label} (${it.note})" }
        val mp = saved.width.toLong() * saved.height / 1_000_000
        val done = "Saved a $mp MP copy in Pictures/Lumora. Your original is unchanged.$note"
        _state.update { it.copy(saving = false, busy = null, progress = null, message = done) }
        toastIfClosed(done)
    }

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

    /**
     * For an AI tool just drawn on the preview: how long the whole photo will take, at the pace
     * the preview ran on this phone (R-069), with what came before ([toolInfo]). Null for the
     * eraser, which works on its strokes only, and when the preview gave no pace.
     */
    private fun fullPhotoNote(step: EditStep, report: StepReport, before: List<EditStep>): String? {
        val task = step.tool.modelTask ?: return null
        if (task == ModelTask.INPAINT || !report.applied || report.tiles <= 0) return null
        val model = _state.value.installed[task] ?: return null
        val k = EditHistory(before).scale
        val fullTiles = DeviceGate.tileCount(model, fullWidth * k, fullHeight * k)
        val ms = AiTimeEstimate.fullPhotoMs(report.millis, report.tiles, fullTiles) ?: return null
        diagnostics.event(TAG, "${model.spec.id} preview ${report.tiles} tiles in ${report.millis} ms; whole photo $fullTiles tiles, about ${ms / 1000} s")
        val line = AiTimeEstimate.note(ms, background = model.scale == 1)
        return listOfNotNull(toolInfo, line).joinToString(". ")
    }

    /** The steps up to and including the last AI step, which [prepareFullAi] runs at full size. */
    private fun fullAiStepsOf(steps: List<EditStep>): List<EditStep> = steps.take(steps.indexOfLast { it.tool.kind == ToolKind.AI } + 1)

    /**
     * Starts the AI steps of [steps] at full size in the background, unless they are already
     * running or done.
     */
    private fun prepareFullAi(steps: List<EditStep>) {
        if (cleared || _state.value.session != null || _state.value.saving) return
        val prefix = fullAiStepsOf(steps)
        val kept = fullAi
        if (kept != null && kept.steps == prefix && !kept.job.isCancelled) return
        cancelFullAi()
        if (prefix.isEmpty() || fullWidth == 0) return
        // An upscale's full-size result is 4 to 16 times the photo's memory: it is not held while
        // editing goes on, so its save still runs it then.
        if (EditHistory(prefix).scale > 1) return
        val installed = _state.value.installed
        val faces = originalFaces
        val started = SystemClock.elapsedRealtime()
        lateinit var holder: FullAi
        val job = outlives.async(Dispatchers.Default, start = kotlinx.coroutines.CoroutineStart.LAZY) {
            val full = fullSize()
            editor.render(full, Frame.IDENTITY, faces, prefix, installed, checkIdentity = true) { label, f ->
                holder.label = label
                holder.fraction = f
            }.also { r ->
                val ms = SystemClock.elapsedRealtime() - started
                diagnostics.event(TAG, "Full-size AI ready in $ms ms: ${r.reports.joinToString { "${it.tool} ${if (it.applied) "applied" else it.note}" }}")
            }
        }
        holder = FullAi(prefix, job, started)
        fullAi = holder
        job.start()
    }

    private fun cancelFullAi() {
        val kept = fullAi ?: return
        fullAi = null
        if (kept.job.isActive) kept.job.cancel()
    }

    /** The background run that covers the first AI steps of [steps], if one is going or done. */
    private fun fullAiFor(steps: List<EditStep>): FullAi? {
        val prefix = fullAiStepsOf(steps)
        return fullAi?.takeIf { prefix.isNotEmpty() && it.steps == prefix && !it.job.isCancelled }
    }

    private class Prepared(val steps: List<EditStep>, val result: RenderResult)

    /** Waits for [run], showing its progress as the save's, or null when it did not finish. */
    private suspend fun awaitFullAi(run: FullAi): Prepared? = coroutineScope {
        val ticker = launch {
            while (true) {
                if (run.label.isNotEmpty()) {
                    val text = progressClock.label("Full size: ${run.label}", run.fraction, SystemClock.elapsedRealtime())
                    _state.update { it.copy(busy = text, progress = run.fraction) }
                }
                delay(250)
            }
        }
        try {
            val r = run.job.await()
            if (r.bitmap.isRecycled) null else Prepared(run.steps, r).also {
                val waited = SystemClock.elapsedRealtime() - run.started
                diagnostics.event(TAG, "Save used the full-size AI result started ${waited / 1000} s before")
            }
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            null
        } catch (e: Exception) {
            diagnostics.warn(TAG, "Full-size AI in the background failed: ${e.message}")
            null
        } finally {
            ticker.cancel()
        }
    }

    override fun onCleared() {
        cleared = true
        val job = saveJob
        if (job?.isActive != true) cancelFullAi()
        if (job?.isActive == true) {
            // The save goes on in the background; the models and the GPU are let go once it ends.
            Toast.makeText(context, "Still saving your copy. It will be in Pictures/Lumora", Toast.LENGTH_LONG).show()
            outlives.launch(Dispatchers.Main.immediate) {
                job.join()
                editor.close()
                engine.close()
            }
        } else {
            editor.close()
            engine.close()
        }
    }

    /** The save's outcome as a toast when the editor closed while it ran, since nothing else would show it. */
    private fun toastIfClosed(text: String) {
        if (cleared) Toast.makeText(context, text, Toast.LENGTH_LONG).show()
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
        private const val STYLE_THUMB_LONG_SIDE = 160
        /** The name shown for an imported .cube style that is no longer in the list. */
        private const val IMPORTED_STYLE = "Imported style"
        /** Long side of the live copy drawn during a slider drag: about a phone screen's width. */
        private const val DRAFT_LONG_SIDE = 1280
        private const val DETAIL_LONG_SIDE = 1600
        private const val DETAIL_DELAY_MS = 350L
        private const val SLIDER_DEBOUNCE_MS = 220L
        /** [EditorState.compareWith] value that compares with the photo as taken. */
        const val COMPARE_ORIGINAL: String = "\u0001original"
        private const val OUTPUT_BUFFERS = 3
        private const val HISTOGRAM_STEP = 3
        private const val HISTOGRAM_LOOK_LONG_SIDE = 512
        private const val SAVE_TILE = 1024
        /** Sliders that show clipping on the photo while they are dragged, as in Lightroom. */
        private val CLIPPING_WHILE_DRAGGING = setOf(DevelopParam.WHITES, DevelopParam.BLACKS)

        /** Auto and Enhance's Strength slider goes this far past 100%. */
        const val AUTO_MAX: Float = 150f
        /** Smart retouch runs the portrait Retouch gently, so faces look rested, not edited. */
        const val SMART_RETOUCH_FACE: Int = 35

        /** Smart retouch opens at a natural strength; the slider still goes past 100 for more. */
        const val SMART_RETOUCH_START: Float = 80f

        /** The eyedropper averages a spot this wide (share of the photo's long side), so grain doesn't decide. */
        const val PICK_RADIUS = 0.006f
        private const val PICK_DARKEST = 0.01f
        private const val PICK_GREY = 0.02f
        private const val MAX_REPORTS = 50
        private val JSON = Json { prettyPrint = true; encodeDefaults = true }

        fun factory(context: Context, diagnostics: DiagnosticsLog): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
                val store = ModelStore(app, diagnostics)
                val profiler = DeviceProfiler(app)
                EditorViewModel(
                    app, store, PhotoEditor(app, store, profiler, diagnostics), profiler, diagnostics, EditStore(app), DevelopEngine(diagnostics),
                    (app as PresetCamApp).container.appScope,
                )
            }
        }
    }
}

/**
 * How large the editor's working copy of a photo is: no larger than the preview the edits are
 * drawn on, nor than 1.5 times the screen's long side (all a photo filling the screen can show),
 * and never larger than the photo itself. Zooming in further draws the detail from the full-size
 * photo, decoded for as long as the zoom lasts.
 */
internal object WorkingSize {
    const val SCREEN_FACTOR: Float = 1.5f

    fun longSide(sourceWidth: Int, sourceHeight: Int, screenLongSide: Int, previewLongSide: Int): Int {
        val source = max(sourceWidth, sourceHeight).coerceAtLeast(1)
        val screen = ceil(screenLongSide.coerceAtLeast(1) * SCREEN_FACTOR).toInt()
        return minOf(source, screen, previewLongSide.coerceAtLeast(1))
    }

    /** Width and height for [longSide], in the photo's proportions, never larger than the photo. */
    fun size(sourceWidth: Int, sourceHeight: Int, longSide: Int): Pair<Int, Int> {
        val source = max(sourceWidth, sourceHeight).coerceAtLeast(1)
        if (longSide >= source) return sourceWidth to sourceHeight
        val k = longSide.toFloat() / source
        return (sourceWidth * k).roundToInt().coerceAtLeast(1) to (sourceHeight * k).roundToInt().coerceAtLeast(1)
    }

    /** Bytes an ARGB_8888 bitmap of this size takes. */
    fun bytes(width: Int, height: Int): Long = width.toLong() * height * 4
}
