package com.presetcam.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.camera.core.MeteringPoint
import androidx.camera.core.Preview
import androidx.core.graphics.scale
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.presetcam.AppContainer
import com.presetcam.camera.ActiveSession
import com.presetcam.camera.ApplyResult
import com.presetcam.camera.CameraEngine
import com.presetcam.camera.CameraPowerManager
import com.presetcam.camera.CaptureExtras
import com.presetcam.camera.FrameTap
import com.presetcam.camera.GestureTrigger
import com.presetcam.camera.GestureUiState
import com.presetcam.camera.PanoramaPhase
import com.presetcam.camera.PanoramaUiState
import com.presetcam.camera.ShutterSource
import com.presetcam.camera.CaptureOutcome
import com.presetcam.camera.DeviceStatus
import com.presetcam.camera.HighSpeedPreview
import com.presetcam.camera.LensFacing
import com.presetcam.camera.Live3AState
import com.presetcam.camera.LocationTagger
import com.presetcam.camera.PerfStats
import com.presetcam.camera.PowerPlan
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.capture.CaptureQueue
import com.presetcam.camera.RecorderSpec
import com.presetcam.camera.RecordingState
import com.presetcam.camera.SceneSensors
import com.presetcam.camera.StorageState
import com.presetcam.camera.ThermalLevel
import com.presetcam.data.AppExtractor
import com.presetcam.data.ConfigTransfer
import com.presetcam.data.PresetCodec
import com.presetcam.data.PresetRepository
import com.presetcam.data.SavedSession
import com.presetcam.data.SessionStateRepository
import com.presetcam.data.SettingsRepository
import com.presetcam.data.TransferResult
import com.presetcam.diagnostics.DiagnosticsCounts
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraCompare
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CompareView
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ExposurePlan
import com.presetcam.domain.FocusSetting
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.HeatStop
import com.presetcam.domain.ExtensionKind
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.LensMap
import com.presetcam.domain.Look
import com.presetcam.domain.PlanWarning
import com.presetcam.domain.PresetCompatibility
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.ViewLocks
import com.presetcam.domain.auto.AutoDecision
import com.presetcam.domain.auto.AutoStabilizer
import com.presetcam.domain.auto.DeviceMotion
import com.presetcam.domain.auto.SceneLabel
import com.presetcam.domain.auto.SceneSignals
import com.presetcam.domain.auto.SmartAuto
import com.presetcam.domain.auto.SubjectMotion
import com.presetcam.domain.auto.ViewfinderSample
import com.presetcam.domain.planContext
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.VolumeKeyAction
import com.presetcam.domain.stack.MultiFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Editable state owned by the ViewModel; everything else in [CameraUiState] is derived. */
private data class EditState(
    val selectedPresetId: String,
    val working: CameraPreset,
    val mode: ShootingMode,
    val facing: LensFacing = LensFacing.BACK,
    val busy: Boolean = false,
    val lastCapture: Uri? = null,
    val message: String? = null,
    val editorOpen: Boolean = false,
    val countdown: Int? = null,
    val captureFlash: Long = 0L,
)

/** Live camera facts that change the plan: focus enhancer and optical stabilisation. */
private data class LiveContext(
    val closeUp: Boolean,
    val oisLensIds: Set<String>,
    val compare: CameraCompare,
    /** Non-null while a pinch or the zoom ruler moves the zoom: the lens locked when it began. */
    val zoomHold: ZoomHold? = null,
)

/** A zoom gesture under way, holding the lens that was locked when it began (or none). */
private data class ZoomHold(val lensId: String?)
/** The photo self-test, as the camera screen shows it. */
sealed interface SelfTestState {
    data object Idle : SelfTestState
    /** [step] of [total]; 0 while it counts down. */
    data class Running(val step: Int, val total: Int, val text: String) : SelfTestState
    data class Done(
        val report: com.presetcam.domain.selftest.SelfTestReport,
        val dir: java.io.File,
        val photos: List<java.io.File>,
        val raws: List<java.io.File>,
        val reportFile: java.io.File,
    ) : SelfTestState
    data class Failed(val message: String) : SelfTestState
}

/** A one-tap suggestion from what the camera sees right now. */
/** A preset for what the camera sees now: [found] is what that is ("Low light"). */
data class SceneSuggestion(val presetId: String, val found: String)

private data class DeviceState(
    val capabilities: CameraCapabilities?,
    val ready: Boolean,
    val hasFront: Boolean,
)

data class CameraUiState(
    val presets: List<CameraPreset>,
    /** Presets that fit the current camera (back/front) and photo-vs-video mode, for the strip. */
    val visiblePresets: List<CameraPreset>,
    val selectedPresetId: String,
    val working: CameraPreset,
    val mode: ShootingMode,
    val availableModes: List<ShootingMode>,
    val isModified: Boolean,
    val plan: ExposurePlan?,
    val capabilities: CameraCapabilities?,
    val assistant: AssistantSettings,
    val active: ActiveSession?,
    val facing: LensFacing,
    val hasFrontCamera: Boolean,
    val busy: Boolean,
    val lastCapture: Uri?,
    val message: String?,
    val editorOpen: Boolean,
    val cameraReady: Boolean,
    val countdown: Int?,
    /** Changes on every successful photo, to drive the capture blink. */
    val captureFlash: Long,
    /** True while the focus enhancer (or the close-up chip) released the lens for a close subject. */
    val closeUp: Boolean = false,
    /** The user turned close-up on by hand (the chip); the detector cannot turn it off then. */
    val closeUpForced: Boolean = false,
    /** True while a compare chip is held and the viewfinder shows something other than the photo as it will be taken. */
    val beforeView: Boolean = false,
    /** Which view a held compare chip shows. */
    val compare: CameraCompare = CameraCompare.NONE,
    /** The preset without the user's changes, for "Preset only"; null when they changed nothing that shows. */
    val compareReference: CameraPreset? = null,
    /** Favourite presets of the current camera and mode (no limit), for the top row. */
    val favourites: List<CameraPreset> = emptyList(),
    val burstCount: Int = 0,
    /** Smart Auto's current choice, when the working preset is in Auto. */
    val autoDecision: AutoDecision? = null,
)

/** The inputs of one camera session update; equal values never re-apply. */
private data class SessionRequest(
    val plan: ExposurePlan,
    /** Changes when the GPU filter failed, forcing a rebind without it. */
    val gpuFailures: Int,
    /** Bumped to force a rebind after the viewfinder stopped streaming or a stream was refused. */
    val recovery: Int,
    val facing: LensFacing,
    val assistant: AssistantSettings,
    val capabilities: CameraCapabilities,
    /** What the viewfinder shows while a compare chip is held; null shows the plan's own preset. */
    val view: CameraPreset?,
    /** Pro video's recorder settings; a change rebinds the video session when idle. */
    val recorder: RecorderSpec = RecorderSpec.DEFAULT,
    /** Viewfinder frames for panorama, motion photos or the palm shutter. */
    val frameTap: FrameTap? = null,
)

class CameraViewModel(
    private val presetRepository: PresetRepository,
    private val sessionRepository: SessionStateRepository,
    private val settingsRepository: SettingsRepository,
    private val transfer: ConfigTransfer,
    private val extractor: AppExtractor,
    private val engine: CameraEngine,
    private val diagnostics: DiagnosticsLog,
    private val deviceStatus: DeviceStatus,
    private val locationTagger: LocationTagger,
    private val sceneSensors: SceneSensors,
    private val extras: CaptureExtras,
    /** Battery and heat care (Backup, sharing and battery task); null in tests. */
    private val power: CameraPowerManager? = null,
    /** Photos still finishing; app-wide so leaving the screen doesn't cancel them (null: this screen's own). */
    sharedCaptureQueue: CaptureQueue? = null,
    /** The photo self-test's folder and copies; null in tests. */
    private val selfTestFiles: com.presetcam.processing.SelfTestFiles? = null,
) : ViewModel() {

    private val edit = MutableStateFlow(EditState(DefaultPresets.DAILY.id, DefaultPresets.DAILY, ShootingMode.PHOTO))
    private val device = MutableStateFlow(DeviceState(capabilities = null, ready = false, hasFront = false))
    private var timerJob: Job? = null
    private val pendingPresses = com.presetcam.domain.capture.PendingPresses()

    /**
     * The largest frame a stacked merge fits at full size, from the heap as the camera screen
     * opens (read once, so the plan doesn't change as garbage comes and goes).
     */
    private val mergePixelsMax: Long = com.presetcam.domain.image.MemoryBudget.maxPixels(
        com.presetcam.domain.image.MemoryBudget.Heap.runtime(),
        com.presetcam.domain.stack.StackPipeline.peakPlanes(prefetch = false),
    )

    /** Pixels of the photo the session saves: the picked size, or the largest standard size. */
    private fun savedPhotoPixels(caps: com.presetcam.domain.CameraCapabilities, settings: AssistantSettings): Long {
        val size = if (settings.photoMegapixels == com.presetcam.domain.PhotoResolutions.LARGEST) {
            caps.photoSizes.filter { !it.highResolution }.maxByOrNull { it.width.toLong() * it.height }
        } else {
            com.presetcam.domain.PhotoResolutions.pick(caps.photoSizes, settings.photoAspect, settings.photoMegapixels)
        }
        return size?.let { it.width.toLong() * it.height } ?: 0L
    }

    val presets: StateFlow<List<CameraPreset>> = presetRepository.presets
        .stateIn(viewModelScope, SharingStarted.Eagerly, DefaultPresets.ALL)

    val assistant: StateFlow<AssistantSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AssistantSettings())

    val live3A: StateFlow<Live3AState> = engine.live3A
    val recording: StateFlow<RecordingState> = engine.recording

    /** Set while slow motion runs on the Camera2 high-speed path, which needs its own preview surface. */
    val highSpeedPreview: StateFlow<HighSpeedPreview?> = engine.highSpeedPreview
    val highSpeedStreaming: StateFlow<Boolean> = engine.highSpeedStreaming

    fun attachHighSpeedTexture(texture: android.graphics.SurfaceTexture?) = engine.attachHighSpeedTexture(texture)

    private val forcedCloseUp = MutableStateFlow(false)
    private val compare = MutableStateFlow(CameraCompare.NONE)
    private val burst = MutableStateFlow(0)

    private val zoomHold = MutableStateFlow<ZoomHold?>(null)

    private val liveContext: StateFlow<LiveContext> = combine(engine.closeUp, forcedCloseUp, engine.oisActiveLensIds, compare, zoomHold) { auto, forced, ois, view, hold ->
        LiveContext(closeUp = auto || forced, oisLensIds = ois, compare = view, zoomHold = hold)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LiveContext(closeUp = false, oisLensIds = emptySet(), compare = CameraCompare.NONE))

    /** True while the working preset is in Smart Auto; the gyroscope runs only then. */
    private val autoOn: StateFlow<Boolean> = edit.map { it.working.smartAuto && it.working.mode == CaptureMode.PHOTO }
        .distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val viewfinder = MutableStateFlow(ViewfinderState())

    // IQ5 / C6: the Moon preset's sunlit exposure saved black photos with no moon in view. The
    // gate reads the viewfinder and runs Moon in auto exposure until a moon is seen (MoonGate).
    private val moonGate = com.presetcam.domain.capture.MoonGate()
    private val moonSunlit = MutableStateFlow(true)

    /** True while the working preset is Moon in photo mode; the screen then samples the viewfinder for the gate. */
    val moonWatch: StateFlow<Boolean> = edit.map { com.presetcam.domain.capture.MoonGate.watches(it.working) }
        .distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch {
            moonWatch.collect { on ->
                if (on) {
                    synchronized(moonGate) { moonGate.reset() }
                    moonSunlit.value = true
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val deviceMotion: Flow<DeviceMotion> = autoOn.flatMapLatest { on ->
        if (on) sceneSensors.motion() else flowOf(DeviceMotion(shake = 0f, steadySeconds = 0f))
    }

    private val stabilizer = AutoStabilizer()

    /** What Smart Auto chose for the scene in front of the camera, held steady against flicker. */
    val autoDecision: StateFlow<AutoDecision> = combine(autoOn, engine.live3A, viewfinder, deviceMotion) { on, live, view, motion ->
        if (!on) return@combine AutoDecision.DEFAULT
        val signals = SceneSignals(
            iso = live.iso,
            exposureNanos = live.exposureNanos,
            histogram = view.sample?.histogram,
            faces = live.faces,
            shake = motion.shake,
            steadySeconds = motion.steadySeconds,
            subjectMotion = view.subjectMotion,
            label = view.label,
        )
        synchronized(stabilizer) { stabilizer.update(SmartAuto.decide(signals), android.os.SystemClock.elapsedRealtimeNanos()) }
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, AutoDecision.DEFAULT)

    private val sessionFacts = combine(engine.active, liveContext, forcedCloseUp, burst, combine(autoDecision, moonSunlit, ::Pair)) { active, live, forced, shots, choice ->
        SessionFacts(active, live, forced, shots, choice.first, choice.second)
    }

    private data class SessionFacts(
        val active: ActiveSession?,
        val live: LiveContext,
        val forced: Boolean,
        val burst: Int,
        val auto: AutoDecision,
        /** False while the Moon preset runs auto exposure because no moon is in view ([MoonGate]). */
        val moonSunlit: Boolean = true,
    )

    /** The latest viewfinder sample, its frame-to-frame change, and the last scene label. */
    private data class ViewfinderState(
        val sample: ViewfinderSample? = null,
        val subjectMotion: Float = 0f,
        val label: SceneLabel = SceneLabel.NONE,
        val samples: Int = 0,
    )

    val uiState: StateFlow<CameraUiState> = combine(edit, presets, device, assistant, sessionFacts) { e, list, d, settings, facts ->
        val active = facts.active
        val stored = list.firstOrNull { it.id == e.selectedPresetId }
        val caps = d.capabilities
        val wantVideo = e.mode.isVideo
        val wantFacing = if (e.facing == LensFacing.FRONT) CameraFacing.FRONT else CameraFacing.BACK
        val visible = list.filter { p -> (p.mode == CaptureMode.VIDEO) == wantVideo && p.facing == wantFacing || p.id == e.selectedPresetId }
        // The focus enhancer only acts when enabled; the chip works regardless.
        val closeUp = facts.forced || (facts.live.closeUp && settings.focusEnhancer)
        val context = settings.planContext(closeUp = closeUp, oisActiveLensIds = facts.live.oisLensIds)
            .copy(
                closeUp = closeUp,
                zooming = facts.live.zoomHold != null,
                heldLensId = facts.live.zoomHold?.lensId,
                photoPixels = caps?.let { savedPhotoPixels(it, settings) } ?: 0L,
                mergePixelsMax = mergePixelsMax,
            )
        CameraUiState(
            presets = list,
            visiblePresets = visible,
            selectedPresetId = e.selectedPresetId,
            working = e.working,
            mode = e.mode,
            availableModes = ShootingMode.available(
                caps?.extensions.orEmpty(),
                highSpeed = caps?.highSpeedFps?.isNotEmpty() ?: true,
                rawPlusJpeg = caps?.let { it.supportsRaw && it.supportsRawPlusJpeg } ?: true,
            ),
            isModified = stored != null && stored != e.working,
            plan = caps?.let {
                val shown = com.presetcam.domain.capture.MoonGate.applyTo(e.working.withAuto(facts.auto), facts.moonSunlit)
                ExposurePlanner.plan(shown, it, engine.autoMetering, context)
            },
            capabilities = caps,
            assistant = settings,
            active = active,
            facing = e.facing,
            hasFrontCamera = d.hasFront,
            busy = e.busy,
            lastCapture = e.lastCapture,
            message = e.message,
            editorOpen = e.editorOpen,
            cameraReady = d.ready,
            countdown = e.countdown,
            captureFlash = e.captureFlash,
            closeUp = closeUp,
            closeUpForced = facts.forced,
            beforeView = facts.live.compare != CameraCompare.NONE,
            compare = facts.live.compare,
            compareReference = CompareView.reference(e.working, stored, DefaultPresets.ALL.firstOrNull { it.id == e.working.id }),
            favourites = list.filter { it.favourite && (it.mode == CaptureMode.VIDEO) == wantVideo && it.facing == wantFacing },
            burstCount = facts.burst,
            autoDecision = facts.auto.takeIf { e.working.smartAuto },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialState())

    val perf: StateFlow<PerfStats> = engine.perf
    val captureProgress: StateFlow<Int?> = engine.captureProgress
    val stackProgress: StateFlow<String?> = engine.stackProgress

    /** Multi-frame merge for the working preset (the planner may still switch it off). */
    fun setMultiFrame(value: MultiFrame) {
        // Re-applying the mode lets Night swap between the phone's Night processing and the own stack.
        val mode = uiState.value.mode
        updateWorking { mode.applyTo(it.copy(multiFrame = value)) }
    }
    private fun CameraPreset.withAuto(decision: AutoDecision): CameraPreset =
        if (smartAuto && mode == CaptureMode.PHOTO) decision.applyTo(this) else this

    /**
     * Feeds Smart Auto one viewfinder frame (upright, from the preview). Measures the histogram
     * and subject motion every call and runs the on-device scene labeller every few calls. The
     * bitmap is recycled here.
     */
    suspend fun onViewfinderFrame(frame: Bitmap) {
        if (moonWatch.value) readMoon(frame)
        if (!autoOn.value) {
            frame.recycle()
            return
        }
        val state = viewfinder.value
        // Battery and heat care checks the scene less often, or not at all, when the phone runs hot.
        val labelEvery = powerPlan.value.sceneLabelEvery
        val runLabel = labelEvery > 0 && state.samples % labelEvery == 0
        val (sample, labelInput) = withContext(Dispatchers.Default) {
            val small = frame.scale(ViewfinderSample.WIDTH, ViewfinderSample.HEIGHT, filter = true)
            val pixels = IntArray(ViewfinderSample.WIDTH * ViewfinderSample.HEIGHT)
            small.getPixels(pixels, 0, ViewfinderSample.WIDTH, 0, 0, ViewfinderSample.WIDTH, ViewfinderSample.HEIGHT)
            if (small !== frame) small.recycle()
            val input = if (runLabel) frame.scale(LABEL_SIDE, LABEL_SIDE * frame.height / frame.width.coerceAtLeast(1), filter = true) else null
            frame.recycle()
            ViewfinderSample.fromArgb(pixels) to input
        }
        val label = if (labelInput != null) {
            try {
                sceneSensors.label(labelInput)
            } finally {
                labelInput.recycle()
            }
        } else {
            state.label
        }
        val previous = state.sample
        viewfinder.value = ViewfinderState(
            sample = sample,
            subjectMotion = if (previous != null) SubjectMotion.between(previous.luma, sample.luma) else 0f,
            label = label,
            samples = state.samples + 1,
        )
    }

    /**
     * Feeds the Moon gate one viewfinder frame (not recycled here). A frame counts only once the
     * camera runs the exposure the gate chose (the sunlit ISO and shutter, or auto exposure), so a
     * frame from the previous preset or mid-change never decides.
     */
    private suspend fun readMoon(frame: Bitmap) {
        val sunlit = moonSunlit.value
        val want = uiState.value.plan?.manual
        val live = if (sunlit) {
            val got = engine.frameExposure()
            want != null && got != null &&
                kotlin.math.abs(got.iso - want.iso) <= want.iso * MOON_EXPOSURE_TOLERANCE &&
                kotlin.math.abs(got.shutterNanos - want.shutterNanos) <= want.shutterNanos * MOON_EXPOSURE_TOLERANCE
        } else {
            want == null && engine.isAutoExposureRunning()
        }
        if (!live) return
        val seen = withContext(Dispatchers.Default) {
            val w = com.presetcam.domain.capture.MoonView.SAMPLE_WIDTH
            val h = (w * frame.height / frame.width.coerceAtLeast(1)).coerceAtLeast(1)
            val small = frame.scale(w, h, filter = true)
            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)
            if (small !== frame) small.recycle()
            val luma = FloatArray(pixels.size) { i ->
                val p = pixels[i]
                (0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)) / 255f
            }
            if (sunlit) com.presetcam.domain.capture.MoonView.underSunlit(luma, w, h) else com.presetcam.domain.capture.MoonView.underAuto(luma, w, h)
        }
        val changed = synchronized(moonGate) { if (moonGate.sunlit == sunlit) moonGate.update(seen) else null } ?: return
        if (!moonWatch.value) return
        moonSunlit.value = changed
        showMessage(if (changed) com.presetcam.domain.capture.MoonGate.SUNLIT_MESSAGE else com.presetcam.domain.capture.MoonGate.AUTO_MESSAGE)
        diagnostics.event("CameraViewModel", "Moon gate: ${if (changed) "sunlit exposure" else "auto exposure"} ($seen)")
    }

    /** Keeps what Smart Auto chose and continues in Photo mode, where everything can be changed by hand. */
    fun lockAutoChoices() {
        val decision = autoDecision.value
        if (!edit.value.working.smartAuto) return
        edit.update { it.copy(mode = ShootingMode.PHOTO, working = decision.applyTo(it.working).copy(smartAuto = false)) }
    }

    val autoActive: StateFlow<Boolean> = autoOn

    val postview: StateFlow<android.graphics.Bitmap?> = engine.postview
    val thermal: StateFlow<ThermalLevel> = deviceStatus.thermal

    /** What battery and heat care asks of the viewfinder now (rate, sampling, warning). */
    val powerPlan: StateFlow<PowerPlan> = power?.plan ?: MutableStateFlow(PowerPlan()).asStateFlow()

    private val _storage = MutableStateFlow<StorageState?>(null)
    val storage: StateFlow<StorageState?> = _storage.asStateFlow()

    /** True while the viewfinder screen is shown; volume keys are only taken over then. */
    @Volatile
    var cameraOnScreen: Boolean = false

    /** Whether held volume keys are swallowed (they are, unless they control the system volume). */
    fun volumeKeysCaptured(): Boolean = uiState.value.assistant.volumeKeys != VolumeKeyAction.SYSTEM_VOLUME

    /** Set by the screen: the microphone permission, for the volume-key shutter. */
    @Volatile
    var audioGranted: Boolean = false

    /**
     * A suggestion from the live metering: Night in low light, Close-up for a very close subject.
     * Only presets that exist and fit the current camera are suggested.
     */
    val suggestion: StateFlow<SceneSuggestion?> = combine(uiState, engine.live3A) { state, live ->
        suggest(state, live)
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun suggest(state: CameraUiState, live: Live3AState): SceneSuggestion? {
        val preset = state.working
        // Smart Auto already handles low light itself.
        if (preset.mode != CaptureMode.PHOTO || preset.smartAuto) return null
        val iso = live.iso ?: return null
        val exposure = live.exposureNanos ?: return null
        val wantFacing = preset.facing
        if (iso >= DARK_ISO && exposure >= DARK_EXPOSURE_NANOS && preset.extension != ExtensionKind.NIGHT && !preset.onTripod) {
            val night = state.presets.firstOrNull { it.facing == wantFacing && it.mode == CaptureMode.PHOTO && it.extension == ExtensionKind.NIGHT }
            if (night != null && ExtensionKind.NIGHT in state.capabilities?.extensions.orEmpty()) {
                return SceneSuggestion(night.id, "Low light")
            }
        }
        if (state.closeUp && !state.closeUpForced && preset.id != DefaultPresets.MACRO.id) {
            val closeUp = state.presets.firstOrNull { it.id == DefaultPresets.MACRO.id }
            if (closeUp != null && wantFacing == CameraFacing.BACK) return SceneSuggestion(closeUp.id, "Very close")
        }
        return null
    }

    /** Strengths set on the camera screen, by preset id, for this run of the app. */
    private val liveStrengths = mutableMapOf<String, Float>()

    init {
        // "Follow silent mode" is read by the engine each time it is about to play a sound.
        viewModelScope.launch {
            assistant.collect { engine.followSilentMode = it.followSilentMode }
        }
        // The camera opens on the side the restored preset was made for (R-074), so the restore
        // finishes before the camera's capabilities are read.
        val restored = kotlinx.coroutines.CompletableDeferred<Unit>()
        viewModelScope.launch {
            try {
                val saved = sessionRepository.load()
                if (saved != null) {
                    edit.update { it.copy(selectedPresetId = saved.selectedPresetId, working = saved.working, mode = saved.mode) }
                }
            } finally {
                restored.complete(Unit)
            }
            persistSession()
        }
        viewModelScope.launch {
            try {
                engine.initialize()
                val front = engine.hasCamera(LensFacing.FRONT)
                restored.await()
                when (com.presetcam.domain.capture.RestoredCamera.choose(edit.value.working, front)) {
                    com.presetcam.domain.capture.RestoredCamera.Choice.BACK -> edit.update { it.copy(facing = LensFacing.BACK) }
                    com.presetcam.domain.capture.RestoredCamera.Choice.FRONT -> edit.update { it.copy(facing = LensFacing.FRONT) }
                    com.presetcam.domain.capture.RestoredCamera.Choice.DEFAULT_PRESET -> edit.update {
                        it.copy(selectedPresetId = DefaultPresets.DAILY.id, working = DefaultPresets.DAILY, mode = ShootingMode.of(DefaultPresets.DAILY), facing = LensFacing.BACK)
                    }
                }
                device.value = DeviceState(engine.capabilities(edit.value.facing), ready = true, hasFront = front)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail("Camera", "Camera unavailable: ${e.message.orEmpty()}", e)
            }
        }
    }

    private fun initialState() = CameraUiState(
        presets = DefaultPresets.ALL,
        visiblePresets = DefaultPresets.ALL.filter { it.mode == CaptureMode.PHOTO && it.facing == CameraFacing.BACK },
        selectedPresetId = DefaultPresets.DAILY.id,
        working = DefaultPresets.DAILY,
        mode = ShootingMode.PHOTO,
        availableModes = ShootingMode.available(emptySet()),
        isModified = false,
        plan = null,
        capabilities = null,
        assistant = AssistantSettings(),
        active = null,
        facing = LensFacing.BACK,
        hasFrontCamera = false,
        busy = false,
        lastCapture = null,
        message = null,
        editorOpen = false,
        cameraReady = false,
        countdown = null,
        captureFlash = 0L,
    )

    @OptIn(FlowPreview::class)
    private suspend fun persistSession() {
        edit.map { SavedSession(it.selectedPresetId, it.working, it.mode) }
            .distinctUntilChanged()
            .drop(1)
            .debounce(PERSIST_DEBOUNCE_MS)
            .collect { sessionRepository.save(it) }
    }

    /**
     * Keeps the camera session in sync while the viewfinder is on screen. Launched from the
     * UI's composition scope so the LifecycleOwner is never retained; leaving the screen
     * releases the camera so the next entry always binds a fresh surface.
     */
    /**
     * Keeps the camera session in step with the UI. [beforeRebind] runs on the main thread right
     * before the camera is rebound (the screen freezes the last frame there to hide the gap).
     */
    /** Camera sessions on show: above 0 only while the camera screen is open and can bind. */
    private val liveSessions = MutableStateFlow(0)

    suspend fun runSession(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider, beforeRebind: () -> Unit = {}) {
        liveSessions.update { it + 1 }
        try {
            runSessionOnShow(owner, surfaceProvider, beforeRebind)
        } finally {
            liveSessions.update { it - 1 }
        }
    }

    private suspend fun runSessionOnShow(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider, beforeRebind: () -> Unit) {
        device.first { it.ready }
        deviceStatus.start()
        refreshStorage()
        val careJob = startPowerCare()
        val heatJob = viewModelScope.launch { stopRecordingWhenTooHot() }
        try {
            combine(uiState, engine.gpuFailures, recoveryTick, engine.configFailures, engine.recorderSpec) { state, gpuFailures, recovery, refused, recorder ->
                val plan = state.plan
                val caps = state.capabilities
                if (plan == null || caps == null) {
                    null
                } else {
                    val tap = CaptureExtras.frameTapFor(state.mode, plan.preset.extension, state.assistant, state.facing)
                    val view = CompareView.shown(state.compare, plan.preset, state.compareReference)
                    SessionRequest(plan, gpuFailures, recovery + refused, state.facing, state.assistant, caps, view, recorder, tap)
                }
            }
                .distinctUntilChanged()
                .collectLatest { request ->
                    if (request == null) return@collectLatest
                    recordState(request)
                    val result = engine.apply(
                        owner, surfaceProvider, request.facing, request.plan, request.assistant, request.capabilities,
                        viewPreset = request.view, frameTap = request.frameTap, beforeRebind = beforeRebind,
                    )
                    when (result) {
                        ApplyResult.Applied, ApplyResult.BusyRecording -> Unit
                        is ApplyResult.Rejected -> fail("Camera", result.reason)
                    }
                }
        } finally {
            careJob?.cancel()
            heatJob.cancel()
            power?.stop()
            deviceStatus.stop()
            engine.release()
        }
    }

    /**
     * Battery and heat care for this camera session: tells it when a video records and passes
     * its viewfinder rate cap to the engine, which applies it at the next bind (photo mode only).
     */
    private fun startPowerCare(): Job? {
        val care = power ?: return null
        care.start(viewModelScope)
        return viewModelScope.launch {
            launch { recording.collect { care.recording = it != RecordingState.Idle } }
            care.plan.map { it.previewFpsCap }.distinctUntilChanged().collect { cap ->
                if (engine.previewFpsCap != cap) {
                    engine.previewFpsCap = cap
                    recoveryTick.update { it + 1 }
                }
            }
        }
    }

    /**
     * Ends a recording, saved whole, when the phone gets too hot to go on (R-024), instead of
     * leaving it to Android to close the camera mid-take.
     */
    private suspend fun stopRecordingWhenTooHot() {
        combine(deviceStatus.status, recording.map { it is RecordingState.Recording }.distinctUntilChanged()) { status, rec -> status to rec }
            .distinctUntilChanged()
            .collectLatest { (status, rec) ->
                if (!rec) return@collectLatest
                val wait = HeatStop.waitMs(status) ?: return@collectLatest
                if (wait > 0) delay(wait)
                if (recording.value is RecordingState.Recording && engine.stopRecording(uiState.value.assistant.recordingSounds, ShutterSource.HEAT)) {
                    showMessage(HeatStop.MESSAGE)
                }
            }
    }

    private fun refreshStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            _storage.value = try {
                deviceStatus.storage(edit.value.working.photoFormat)
            } catch (e: IllegalArgumentException) {
                null
            }
        }
    }

    private val recoveryTick = MutableStateFlow(0)
    private var lastRecoveryMs = 0L

    /** Why the camera is not streaming, from CameraX's CameraState; null when it is fine. */
    val cameraIssue: StateFlow<String?> = engine.cameraIssue

    /**
     * The viewfinder stopped streaming while the screen is in front: rebind the camera. Rate
     * limited so a camera held by another app is not hammered.
     */
    fun recoverPreview(stalledMs: Long) {
        if (recording.value != RecordingState.Idle || engine.cameraHeldElsewhere) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastRecoveryMs < RECOVERY_MIN_INTERVAL_MS) return
        lastRecoveryMs = now
        diagnostics.warn("CameraViewModel", "Viewfinder stalled for ${stalledMs} ms; rebinding the camera")
        engine.invalidate()
        recoveryTick.update { it + 1 }
    }

    fun selectPreset(id: String) {
        if (recording.value != RecordingState.Idle) return
        val preset = presets.value.firstOrNull { it.id == id } ?: return
        val facing = if (preset.facing == CameraFacing.FRONT && device.value.hasFront) LensFacing.FRONT else LensFacing.BACK
        if (facing != edit.value.facing) device.update { it.copy(capabilities = engine.capabilities(facing)) }
        val extensions = device.value.capabilities?.extensions.orEmpty()
        val highSpeed = device.value.capabilities?.highSpeedFps?.isNotEmpty() ?: true
        val fallback = if (preset.mode == CaptureMode.VIDEO) ShootingMode.VIDEO else ShootingMode.PHOTO
        val rawPlusJpeg = device.value.capabilities?.let { it.supportsRaw && it.supportsRawPlusJpeg } ?: true
        val mode = ShootingMode.of(preset).takeIf { it in ShootingMode.available(extensions, highSpeed, rawPlusJpeg) } ?: fallback
        cancelTimer()
        forcedCloseUp.value = false
        engine.resetFocusEnhancer()
        val working = mode.applyToIfNeeded(preset).let { w ->
            liveStrengths[id]?.let { w.copy(filter = w.filter.copy(intensity = it).normalized()) } ?: w
        }
        val note = compatibilityNote(working)
        edit.update { it.copy(selectedPresetId = id, working = working, mode = mode, facing = facing, message = note ?: it.message) }
        refreshStorage()
    }

    /**
     * The apply-time compatibility check: a preset that contradicts itself, or that this phone
     * will change (RAW, processing, fps, stabilization, HDR video, merge), is named when it is
     * chosen instead of only after the shot. Ultra HDR and lens trade-offs stay on the warning
     * chip, because the Ultra HDR priority setting already decides them.
     */
    private fun compatibilityNote(preset: CameraPreset): String? {
        val report = PresetCompatibility.check(preset, device.value.capabilities, uiState.value.assistant.planContext())
        val changes = report.adjustments.filterNot { it is PlanWarning.LensUnlockedForUltraHdr || it is PlanWarning.UltraHdrNotOnLens }
        if (report.conflicts.isEmpty() && changes.isEmpty()) return null
        val lines = report.conflicts.map { it.text } + changes.map { it.describe() }
        val head = if (report.blocked) "“${preset.name}” can't work as saved" else "On this phone “${preset.name}” changes"
        return "$head: " + lines.take(MAX_NOTE_LINES).joinToString("; ") + if (lines.size > MAX_NOTE_LINES) " (+${lines.size - MAX_NOTE_LINES})" else ""
    }

    /** Close-up chip: forces the lens lock off for a close subject, or hands control back to the enhancer. */
    /**
     * The viewfinder's Focus enhancer chip cycles Auto (switches by itself when the subject is too
     * close) -> Close-up on (forced) -> Off (never switches) -> Auto.
     */
    fun cycleFocusEnhancer() {
        when {
            forcedCloseUp.value -> {
                forcedCloseUp.value = false
                engine.resetFocusEnhancer()
                updateAssistant { it.copy(focusEnhancer = false) }
            }
            uiState.value.assistant.focusEnhancer -> forcedCloseUp.value = true
            else -> {
                engine.resetFocusEnhancer()
                updateAssistant { it.copy(focusEnhancer = true) }
            }
        }
    }

    /** The front-camera screen flash surface, from the screen's ScreenFlashView; null when it leaves. */
    fun setScreenFlash(flash: androidx.camera.core.ImageCapture.ScreenFlash?) {
        engine.screenFlash = flash
    }

    /** How the phone is held (Surface.ROTATION_*), so photos and videos are saved the right way up. */
    fun setDeviceRotation(rotation: Int) = engine.setDeviceRotation(rotation)

    /** Hold-to-compare: true shows the normal camera, false the photo as it will be taken. */
    fun setBeforeView(on: Boolean) = setCompare(if (on) CameraCompare.NORMAL else CameraCompare.NONE)

    /** Hold-to-compare: the viewfinder shows [view] until it is set back to [CameraCompare.NONE]. */
    fun setCompare(view: CameraCompare) {
        compare.value = view
        // The viewfinder's grade switches on the next frame; the session catches up behind it.
        val state = uiState.value
        val plan = state.plan ?: return
        engine.showCompareNow(CompareView.shown(view, plan.preset, state.compareReference))
    }

    fun toggleFavourite(id: String) {
        val preset = presets.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            presetRepository.save(preset.copy(favourite = !preset.favourite))
            if (edit.value.selectedPresetId == id) edit.update { it.copy(working = it.working.copy(favourite = !preset.favourite)) }
        }
    }

    fun resetBuiltIns() {
        viewModelScope.launch {
            presetRepository.resetBuiltIns()
            val builtIn = DefaultPresets.ALL.firstOrNull { it.id == edit.value.selectedPresetId }
            if (builtIn != null) edit.update { it.copy(working = builtIn, mode = ShootingMode.of(builtIn)) }
            edit.update { it.copy(message = "Built-in presets reset to their defaults") }
        }
    }

    /**
     * Volume keys on the camera screen. Returns true when the key was used (so the system volume
     * does not change). Zoom steps through the zoom pills.
     */
    fun onVolumeKey(up: Boolean): Boolean {
        val state = uiState.value
        return when (state.assistant.volumeKeys) {
            VolumeKeyAction.SYSTEM_VOLUME -> false
            VolumeKeyAction.SHUTTER -> {
                shutter(audioGranted, source = ShutterSource.VOLUME_KEY)
                true
            }
            VolumeKeyAction.ZOOM -> {
                val caps = state.capabilities ?: return false
                val stops = caps.zoomStops.map { it.zoom }
                val current = state.working.zoomRatio
                val next = if (up) stops.firstOrNull { it > current * ZOOM_STEP_MARGIN } else stops.lastOrNull { it < current / ZOOM_STEP_MARGIN }
                next?.let { setZoom(it) }
                true
            }
        }
    }

    fun setLook(look: Look) = updateWorking { it.copy(look = look) }

    /** Retouch Studio values from the Beauty controls; the viewfinder preview follows live. */
    fun setRetouch(value: RetouchSettings) = updateWorking { it.copy(retouch = value.normalized()) }

    /** Beauty / Portrait blur / Night strength (0..100); sent live to the extension session. */
    fun setExtensionStrength(value: Int) = updateWorking { it.copy(options = it.options.copy(extensionStrength = value).normalized()) }

    /**
     * The chosen preset's strength from the camera screen (10–150 %), in the viewfinder at once
     * and in the photo. It is kept per preset while the app runs, so going back to a preset
     * finds the strength it had; the saved preset itself is not changed.
     */
    fun setLiveStrength(value: Float) {
        val strength = com.presetcam.ui.halo.LiveStrength.clamp(value)
        liveStrengths[edit.value.selectedPresetId] = strength
        setFilter { it.copy(intensity = strength) }
    }

    /** GPU filter (saturation, black & white, grain); values apply live without a rebind. */
    fun setFilter(transform: (FilterSettings) -> FilterSettings) = updateWorking { it.copy(filter = transform(it.filter).normalized()) }

    private fun ShootingMode.applyToIfNeeded(preset: CameraPreset): CameraPreset =
        if (ShootingMode.of(preset) == this) preset else applyTo(preset)

    /** Slow motion's rate (120 or 240 fps); a high-speed rate never leaves Slow motion. */
    fun setSlowMotionRate(fps: Int) {
        if (edit.value.mode != ShootingMode.SLOW_MOTION || fps <= ExposurePlanner.MAX_NORMAL_FPS) return
        updateWorking { it.copy(video = it.video.copy(fps = fps)) }
    }

    fun setShootingMode(mode: ShootingMode) {
        if (recording.value != RecordingState.Idle || mode == edit.value.mode || extras.panorama.isBusy) return
        cancelTimer()
        edit.update { it.copy(mode = mode, working = mode.applyTo(it.working)) }
    }

    fun updateWorking(transform: (CameraPreset) -> CameraPreset) {
        if (recording.value != RecordingState.Idle) {
            // Mode/format changes would need a rebind mid-recording; only live values may change.
            edit.update { state ->
                val next = transform(state.working)
                val rebinds = next.mode != state.working.mode || next.video != state.working.video ||
                    gpuGraded(next) != gpuGraded(state.working)
                if (rebinds) state else state.copy(working = next)
            }
            return
        }
        val before = edit.value.working
        edit.update { it.copy(working = transform(it.working)) }
        showGradeAtOnce(before, edit.value.working)
    }

    /**
     * A look, filter or retouch change shows on the next frame when the GPU stage stays as it is;
     * the full apply follows and settles everything else (exposure, lens, session).
     */
    private fun showGradeAtOnce(before: CameraPreset, after: CameraPreset) {
        if (before === after || compare.value != CameraCompare.NONE) return
        val gradeChanged = before.look != after.look || before.filter != after.filter || before.retouch != after.retouch
        if (gradeChanged && gpuGraded(before) == gpuGraded(after)) engine.showGradeNow(after)
        if (before.exposure.evThirds != after.exposure.evThirds && !after.exposure.isManual) engine.showLightNow(after.exposure.evThirds)
    }

    /** Whether [preset] needs the GPU stage; flipping it rebinds the camera. */
    private fun gpuGraded(preset: CameraPreset): Boolean =
        !FilterSupport.grade(preset, protectSkin = true).isIdentity || FilterSupport.previewsRetouch(preset)

    /**
     * A pinch or the zoom ruler starts ([active]) or ends moving the zoom. While it moves, no new
     * lens is locked (see [PlanContext.zooming]); when it ends, the zoom's own lens lock applies.
     */
    fun zoomGesture(active: Boolean) {
        zoomHold.value = if (active) zoomHold.value ?: ZoomHold(engine.active.value?.lockedLensId) else null
    }

    fun setZoom(zoom: Float) {
        val caps = device.value.capabilities
        val clamped = if (caps != null) zoom.coerceIn(caps.minZoom, caps.maxZoom) else zoom
        // Zooming hands lens choice back to the enhancer: a forced close-up belongs to one framing.
        if (forcedCloseUp.value && caps != null && LensMap.lensAt(clamped, caps.lenses) != LensMap.lensAt(edit.value.working.zoomRatio, caps.lenses)) {
            forcedCloseUp.value = false
        }
        updateWorking { it.copy(zoomRatio = clamped) }
    }

    fun resetWorking() {
        val stored = presets.value.firstOrNull { it.id == edit.value.selectedPresetId } ?: return
        edit.update { it.copy(working = stored, mode = ShootingMode.of(stored)) }
    }

    fun switchFacing() {
        if (recording.value != RecordingState.Idle || extras.panorama.isBusy) return
        val next = if (edit.value.facing == LensFacing.BACK) LensFacing.FRONT else LensFacing.BACK
        if (next == LensFacing.FRONT && !device.value.hasFront) return
        val caps = engine.capabilities(next)
        edit.update { state ->
            val zoom = caps?.let { state.working.zoomRatio.coerceIn(it.minZoom, it.maxZoom) } ?: 1f
            state.copy(facing = next, working = state.working.copy(zoomRatio = if (next == LensFacing.FRONT) 1f else zoom))
        }
        device.update { it.copy(capabilities = caps) }
    }

    fun updateAssistant(transform: (AssistantSettings) -> AssistantSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    /** The camera screen's speaker toggle: the photo click and the record beeps together. */
    fun setAllSounds(on: Boolean) = updateAssistant { it.copy(shutterSound = on, recordingSounds = on) }

    /** Whether Android plays the shutter sound itself here, so the app cannot mute it. */
    fun systemPlaysShutterSound(): Boolean = engine.systemPlaysShutterSound()

    /** A plain tap focuses there; it also lets go of any exposure or focus lock, as on an iPhone. */
    fun focusAt(point: MeteringPoint) {
        viewModelScope.launch {
            if (engine.locks.value.any) engine.setLocks(exposure = false, focus = false)
            engine.focusAt(point)
        }
    }

    /** The user's exposure and focus locks. */
    val locks: StateFlow<ViewLocks> = engine.locks

    /** Long press: focus and meter on the point, then lock both until the next tap. */
    fun lockAt(point: MeteringPoint) {
        viewModelScope.launch {
            if (engine.locks.value.any) engine.setLocks(exposure = false, focus = false)
            engine.focusAt(point, hold = true)
            val held = engine.setLocks(exposure = true, focus = true)
            edit.update { it.copy(message = if (held.any) "${held.label}. Tap the frame to let go" else "Exposure and focus can't lock with manual settings") }
        }
    }

    /** The Pro panel's AE-L and AF-L buttons. */
    fun setLocks(exposure: Boolean, focus: Boolean) {
        viewModelScope.launch { engine.setLocks(exposure, focus) }
    }

    fun openEditor() = edit.update { it.copy(editorOpen = true) }

    fun closeEditor() = edit.update { it.copy(editorOpen = false) }

    fun showMessage(text: String) = edit.update { it.copy(message = text) }

    /** A file saved outside the normal capture path (time-lapse, multiple exposure, a still while recording). */
    fun noteSaved(uri: Uri) = edit.update { it.copy(lastCapture = uri) }

    /** Keeps the diagnostics report's "Current state" section in step with the session. */
    private fun recordState(request: SessionRequest) {
        val json = PresetCodec.json
        diagnostics.setState("Current preset (JSON)", json.encodeToString(CameraPreset.serializer(), request.plan.preset))
        diagnostics.setState("Camera Assistant settings (JSON)", json.encodeToString(AssistantSettings.serializer(), request.assistant))
        diagnostics.setState(
            "Session",
            "facing=${request.facing} mode=${edit.value.mode} gpuFailures=${request.gpuFailures}\n" +
                "plan warnings: ${request.plan.warnings.joinToString { it.describe() }.ifEmpty { "none" }}\n" +
                "lenses: ${request.capabilities.lenses.joinToString { "${it.id}=${it.zoomBase}x" }}\n" +
                "zoom ${request.capabilities.minZoom}-${request.capabilities.maxZoom}, extensions ${request.capabilities.extensions}",
        )
    }

    /** Shows [text] and saves it as an error in the diagnostics log. */
    private fun fail(area: String, text: String, error: Throwable? = null) {
        diagnostics.error(area, text, error)
        edit.update { it.copy(message = text) }
    }

    val diagnosticsCounts: StateFlow<DiagnosticsCounts> = diagnostics.counts

    /** Full AI-ready report text (for sharing); runs off the main thread. */
    suspend fun diagnosticsReport(maxChars: Int): String = withContext(Dispatchers.IO) { diagnostics.report(maxChars) }

    fun clearDiagnostics() {
        diagnostics.clear()
        edit.update { it.copy(message = "Diagnostics log cleared") }
    }

    fun dismissMessage() = edit.update { it.copy(message = null) }

    fun saveWorking() {
        viewModelScope.launch {
            presetRepository.save(edit.value.working)
            edit.update { it.copy(message = "Saved “${it.working.name}”") }
        }
    }

    /**
     * Saves the current set-up (everything the preset holds, manual values included) as custom
     * slot C[slot], replacing what was there, and keeps working in it.
     */
    fun saveCustomSlot(slot: Int) {
        if (slot !in 1..CUSTOM_SLOTS) return
        val working = edit.value.working
        val id = customSlotId(slot)
        val name = "C$slot · ${working.name.replace(SLOT_NAME_PREFIX, "")}"
        viewModelScope.launch {
            presetRepository.save(working.copy(id = id, name = name, builtIn = false, createdAt = System.currentTimeMillis()))
            presets.first { list -> list.any { it.id == id } }
            edit.update { it.copy(selectedPresetId = id, working = it.working.copy(id = id, name = name), message = "Saved as C$slot") }
        }
    }

    /** Switches to custom slot C[slot]; a slot with nothing saved does nothing. */
    fun recallCustomSlot(slot: Int) {
        if (slot !in 1..CUSTOM_SLOTS) return
        val id = customSlotId(slot)
        if (presets.value.none { it.id == id }) return
        selectPreset(id)
        // Slots belong to Pro mode: a set-up on auto exposure stays in Pro (with its C1 to C3 row).
        if (edit.value.selectedPresetId == id && edit.value.mode != ShootingMode.PRO && edit.value.working.mode == CaptureMode.PHOTO) {
            edit.update { it.copy(mode = ShootingMode.PRO) }
        }
    }

    fun saveWorkingAsNew(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val created = presetRepository.saveAsNew(edit.value.working, trimmed)
            edit.update { it.copy(selectedPresetId = created.id, working = created, message = "Created “$trimmed”") }
        }
    }

    fun deletePreset(id: String) {
        viewModelScope.launch {
            val name = presets.value.firstOrNull { it.id == id }?.name.orEmpty()
            presetRepository.delete(id)
            val builtIn = DefaultPresets.ALL.firstOrNull { it.id == id }
            val wasSelected = edit.value.selectedPresetId == id
            when {
                builtIn != null && wasSelected ->
                    edit.update { it.copy(working = builtIn, mode = ShootingMode.of(builtIn), message = "Reset “${builtIn.name}” to default") }
                builtIn != null -> edit.update { it.copy(message = "Reset “${builtIn.name}” to default") }
                wasSelected -> edit.update {
                    it.copy(
                        selectedPresetId = DefaultPresets.DAILY.id,
                        working = DefaultPresets.DAILY,
                        mode = ShootingMode.PHOTO,
                        message = "Deleted “$name”",
                        editorOpen = false,
                    )
                }
                else -> edit.update { it.copy(message = "Deleted “$name”") }
            }
        }
    }

    fun deleteSelected() = deletePreset(edit.value.selectedPresetId)

    fun exportAll(target: Uri) {
        viewModelScope.launch { report(transfer.exportAll(target), "Exported") }
    }

    private val _extracting = MutableStateFlow(false)
    val extracting: StateFlow<Boolean> = _extracting.asStateFlow()

    /** Full extract: every setting, preset, look, rule, capability and the hardware probe. */
    fun exportExtract(target: Uri) {
        if (_extracting.value) return
        _extracting.value = true
        viewModelScope.launch {
            try {
                val result = extractor.extract(
                    target = target,
                    presets = presets.value,
                    back = engine.capabilities(LensFacing.BACK),
                    front = engine.capabilities(LensFacing.FRONT),
                    describe = { it.describe() },
                )
                when (result) {
                    is TransferResult.Exported -> edit.update {
                        it.copy(message = "Extracted every feature, setting and ${result.presetCount} presets")
                    }
                    else -> report(result, "Extracted")
                }
            } finally {
                _extracting.value = false
            }
        }
    }

    fun exportPreset(target: Uri, preset: CameraPreset) {
        viewModelScope.launch { report(transfer.exportPreset(target, preset), "Exported “${preset.name}”") }
    }

    fun exportDiagnostics(target: Uri) {
        viewModelScope.launch { report(transfer.exportDiagnostics(target), "Diagnostics saved") }
    }

    fun importConfig(source: Uri, applySettings: Boolean) {
        viewModelScope.launch { report(transfer.import(source, applySettings), "Imported") }
    }

    /** Several files at once (presets shared one by one, or backups). */
    fun importConfigs(sources: List<Uri>, applySettings: Boolean) {
        if (sources.isEmpty()) return
        viewModelScope.launch { report(transfer.importMany(sources, applySettings), "Imported") }
    }

    private fun report(result: TransferResult, verb: String) {
        val text = when (result) {
            is TransferResult.Exported -> if (result.presetCount > 1) "$verb ${result.presetCount} presets and settings" else verb
            is TransferResult.Imported ->
                "$verb ${result.presetCount} preset${if (result.presetCount == 1) "" else "s"}" +
                    (if (result.settingsApplied) " and Camera Assistant settings" else "") +
                    refusedNote(result.refused)
            is TransferResult.Failed -> {
                fail("Files", result.message)
                return
            }
        }
        edit.update { it.copy(message = text) }
    }

    private fun refusedNote(refused: List<PresetCompatibility.Refusal>): String {
        if (refused.isEmpty()) return ""
        val first = refused.first()
        val more = if (refused.size > 1) " and ${refused.size - 1} more" else ""
        return ". Skipped “${first.presetName}”$more: ${first.conflicts.first().text}"
    }

    /**
     * Shutter press: honours the preset's self-timer for photos; a second press cancels a running
     * countdown. [source] is what pressed it (button, volume key, voice...), logged with every
     * recording start and stop.
     */
    fun shutter(withAudio: Boolean, timerSeconds: Int? = null, source: ShutterSource = ShutterSource.BUTTON) {
        val state = uiState.value
        val plan = state.plan ?: return
        if (state.countdown != null) {
            cancelTimer()
            return
        }
        if (state.mode == ShootingMode.PANORAMA) {
            panoramaShutter(state, plan)
            return
        }
        if (state.busy) {
            // A tap while a photo is still being taken is taken right after it (as the stock
            // camera does), not ignored: 10 quick taps gave only 4 photos before.
            val untimed = (timerSeconds ?: plan.preset.options.timerSeconds) == 0
            if (plan.preset.mode == CaptureMode.PHOTO && untimed && timerJob?.isActive == true) pendingPresses.add()
            return
        }
        val settings = state.assistant
        when (plan.preset.mode) {
            CaptureMode.PHOTO -> {
                val seconds = timerSeconds ?: plan.preset.options.timerSeconds
                pendingPresses.clear()
                timerJob = viewModelScope.launch {
                    for (remaining in seconds downTo 1) {
                        edit.update { it.copy(countdown = remaining) }
                        delay(ONE_SECOND_MS)
                    }
                    edit.update { it.copy(countdown = null, busy = true) }
                    // The plan as it stands when the timer ends: the same preset, with what changed
                    // during the countdown (the Moon gate's exposure, Smart Auto's choice).
                    capture(uiState.value.plan?.takeIf { it.preset.id == plan.preset.id } ?: plan, settings)
                    while (pendingPresses.take()) {
                        val next = uiState.value.plan ?: break
                        if (next.preset.mode != CaptureMode.PHOTO) break
                        capture(next, uiState.value.assistant)
                    }
                    pendingPresses.clear()
                    edit.update { it.copy(busy = false) }
                    refreshStorage()
                }
            }
            CaptureMode.VIDEO -> {
                if (recording.value is RecordingState.Recording) {
                    engine.stopRecording(settings.recordingSounds, source)
                } else {
                    val location = if (settings.locationTags) locationTagger.current() else null
                    viewModelScope.launch {
                        if (!engine.startRecording(withAudio && plan.preset.video.audio, location, settings.recordingSounds, source)) {
                            fail("Recording", "Recorder is not ready")
                        }
                    }
                }
            }
        }
    }

    /** Photos whose frames are captured and that still finish (merge, look, tags) behind the shutter. */
    private val captureQueue = sharedCaptureQueue ?: CaptureQueue(viewModelScope)

    // Highlight-priority metering (spec B-14, IQ11): night presets in auto exposure step exposure
    // down while a small bright subject clips on a dark frame, and Portrait (Bokeh) while a bright
    // background behind the face clips; each steps back up once it no longer would.
    private var highlightPriority = com.presetcam.domain.HighlightPriority.Controller()
    private var highlightPresetId: String? = null

    /** The live viewfinder histogram (about twice a second, while it is shown or highlight priority applies). */
    fun onViewfinderHistogram(histogram: com.presetcam.domain.Histogram) {
        val plan = uiState.value.plan
        val profile = plan?.let(com.presetcam.domain.HighlightPriority::profileFor)
        val presetId = plan?.preset?.id
        if (profile == null || presetId != highlightPresetId || profile != highlightPriority.profile) {
            highlightPresetId = presetId
            val hadBias = highlightPriority.biasThirds != 0
            highlightPriority = com.presetcam.domain.HighlightPriority.Controller(profile ?: com.presetcam.domain.HighlightPriority.NIGHT)
            if (hadBias) viewModelScope.launch { engine.setHighlightBias(0) }
            if (profile == null) return
        }
        val bias = highlightPriority.update(histogram) ?: return
        viewModelScope.launch { engine.setHighlightBias(bias) }
    }

    /** How many photos are still finishing; the gallery thumbnail shows a ring while any are. */
    val finishing: StateFlow<Int> = captureQueue.pending

    /** The first frame of the merge now running, shown in the thumbnail until the photo is saved. */
    val mergePreview: StateFlow<android.graphics.Bitmap?> = engine.mergePreview

    /**
     * One photo with the preset's name, location (when on) and mirroring. Returns as soon as the
     * camera has the frames (true) so the next photo can be taken; the photo finishes in the
     * background and updates the thumbnail when saved. False when nothing was captured.
     */
    /**
     * [burstFrame] marks the second and later frames of a hold-burst: they skip the focus-first wait
     * (continuous autofocus already holds focus; the wait took 418 ms per frame, R11).
     */
    private suspend fun capture(plan: ExposurePlan, settings: AssistantSettings, motion: Boolean = true, burstFrame: Boolean = false): Boolean {
        val motionMark = if (motion && settings.motionPhoto) extras.motion.markShutter() else null
        val tags = photoTags(plan, settings, burstFrame)
        val format = plan.preset.photoFormat
        return captureQueue.submit({ captured ->
            engine.takePhoto(format, tags) {
                edit.update { it.copy(captureFlash = System.nanoTime()) }
                captured()
            }
        }) { outcome ->
            when (outcome) {
                is CaptureOutcome.Saved -> {
                    edit.update { it.copy(lastCapture = outcome.uris.lastOrNull() ?: it.lastCapture, message = outcome.note ?: it.message) }
                    if (motionMark != null) attachMotion(motionMark, outcome.uris)
                    if (format.includesRaw && device.value.capabilities?.supportsRaw == true && engine.rawWriteFailedOnBoundCamera()) {
                        // The camera listed RAW but could not write a DNG: plan without RAW from now
                        // on, so the planner's own "no RAW" warning shows and the session binds JPEG.
                        device.update { it.copy(capabilities = engine.capabilities(edit.value.facing) ?: it.capabilities) }
                    }
                }
                is CaptureOutcome.Failed -> {
                    if (burstFrame) diagnostics.warn("CameraViewModel", "Burst frame failed: ${outcome.message}")
                    fail("Capture", outcome.message)
                }
            }
            refreshStorage()
        }
    }


    /** Whether a Hi-Res merge of [plan] adds detail on the lens that serves its zoom. */
    private fun hiResDecision(plan: ExposurePlan): com.presetcam.domain.stack.HiResPolicy.Decision {
        val zoom = plan.preset.zoomRatio
        val serving = plan.lens ?: device.value.capabilities?.let { LensMap.servingLens(zoom, it.lenses) }
        return com.presetcam.domain.stack.HiResPolicy.decide(edit.value.facing == LensFacing.FRONT, zoom, serving)
            .also { if (it != com.presetcam.domain.stack.HiResPolicy.Decision.HI_RES) diagnostics.event("CameraViewModel", "Hi-Res off for this photo: ${it.note}") }
    }

    /** The capture tags of one photo of [plan]; shared by the shutter and the photo self-test. */
    private fun photoTags(plan: ExposurePlan, settings: AssistantSettings, burstFrame: Boolean): CameraEngine.PhotoTags {
        // Hi-Res turns a plain or Smart JPEG into a Smart burst merged onto a finer grid; not a hold-burst frame.
        val hiResAsked = settings.hiRes && !burstFrame && plan.preset.photoFormat == PhotoFormat.JPEG &&
            plan.preset.extension == ExtensionKind.NONE && (plan.multiFrame == MultiFrame.OFF || plan.multiFrame == MultiFrame.SMART)
        // Hi-Res only where super-resolution can add detail: never on a digital crop, the
        // ultra-wide or the front camera, which it only enlarged (garbled text, plastic selfies).
        val hiRes = hiResAsked && hiResDecision(plan) == com.presetcam.domain.stack.HiResPolicy.Decision.HI_RES
        return CameraEngine.PhotoTags(
            presetName = plan.preset.name,
            location = if (settings.locationTags) locationTagger.current() else null,
            mirror = settings.mirrorSelfies,
            shutterSound = settings.shutterSound,
            retouch = plan.preset.retouch.takeIf { !it.isNoOp && plan.preset.photoFormat.includesProcessed },
            keepOriginal = settings.keepRetouchOriginal,
            multiFrame = if (hiRes) MultiFrame.SMART else plan.multiFrame,
            hiRes = hiRes,
            onTripod = plan.preset.onTripod,
            ultraHdr = settings.autoHdr && plan.preset.photoFormat == PhotoFormat.JPEG,
            focusFirst = com.presetcam.domain.capture.BurstPolicy.focusFirst(settings.focusFirst, burstFrame),
            autoIsoMax = settings.autoIsoMax,
            autoSlowestNanos = com.presetcam.domain.TeleShutter.slowestAutoNanos(
                plan.equivalentFocalMm,
                if (settings.autoSlowestShutter > 0) 1_000_000_000L / settings.autoSlowestShutter else 0L,
                plan.preset.onTripod,
            ),
            planned = com.presetcam.domain.PlannedCapture.of(plan),
        )
    }

    private val _selfTest = MutableStateFlow<SelfTestState>(SelfTestState.Idle)

    /** The one-tap photo self-test (Settings > Diagnostics), shown over the viewfinder while it runs. */
    val selfTest: StateFlow<SelfTestState> = _selfTest.asStateFlow()

    private var selfTestJob: Job? = null

    /**
     * Shoots the scene in front of the phone in Photo (Daily) and RAW HDR at 1x, 3x and 5x, keeps
     * the photos, RAW HDR's DNGs and the timings in one folder, and puts the working preset, mode
     * and zoom back afterwards. Waits for the camera screen to open the camera first.
     */
    fun startSelfTest() {
        val files = selfTestFiles ?: return
        if (selfTestJob?.isActive == true) return
        selfTestJob = viewModelScope.launch { runSelfTest(files) }
    }

    fun cancelSelfTest() {
        selfTestJob?.cancel()
        selfTestJob = null
        _selfTest.value = SelfTestState.Idle
    }

    fun dismissSelfTest() {
        if (selfTestJob?.isActive == true) return
        _selfTest.value = SelfTestState.Idle
    }

    /** Reads the finished test's folder again, after the phone camera's photo was added to it. */
    fun refreshSelfTestFiles() {
        val done = _selfTest.value as? SelfTestState.Done ?: return
        viewModelScope.launch {
            val all = withContext(Dispatchers.IO) { done.dir.listFiles()?.sortedBy { it.name }.orEmpty() }
            _selfTest.value = done.copy(photos = all.filter { it.extension == "jpg" }, raws = all.filter { it.extension == "dng" })
        }
    }

    private suspend fun runSelfTest(files: com.presetcam.processing.SelfTestFiles) {
        _selfTest.value = SelfTestState.Running(0, 0, "Opening the camera")
        val ready = kotlinx.coroutines.withTimeoutOrNull(SELF_TEST_OPEN_MS) {
            uiState.first { it.cameraReady && it.plan != null && it.capabilities != null && !it.busy && recording.value == RecordingState.Idle }
        }
        val caps = ready?.capabilities
        if (ready == null || caps == null) {
            _selfTest.value = SelfTestState.Failed("The camera did not open. Open the camera screen and try again.")
            return
        }
        val before = edit.value
        val steps = com.presetcam.domain.selftest.PhotoSelfTest.plan(caps.maxZoom, ready.availableModes)
        val dir = withContext(Dispatchers.IO) { files.newRunDir() }
        val startedAt = files.stamp()
        val shots = mutableListOf<com.presetcam.domain.selftest.SelfTestShot>()
        var stopped: String? = null
        try {
            selectPreset(com.presetcam.domain.selftest.PhotoSelfTest.DAILY_PRESET_ID)
            for (left in com.presetcam.domain.selftest.PhotoSelfTest.COUNTDOWN_SECONDS downTo 1) {
                _selfTest.value = SelfTestState.Running(0, steps.size, "Point at a scene and hold still: $left")
                delay(ONE_SECOND_MS)
            }
            for ((index, step) in steps.withIndex()) {
                val what = "${step.mode.label} at ${com.presetcam.domain.selftest.PhotoSelfTest.zoomTag(step.zoom)}"
                _selfTest.value = SelfTestState.Running(index + 1, steps.size, "$what: hold still")
                shots += shootSelfTestStep(step, dir, files)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            stopped = "cancelled"
            throw e
        } catch (e: IllegalStateException) {
            stopped = e.message.orEmpty()
        } finally {
            engine.selfTestSink = null
            edit.update { it.copy(selectedPresetId = before.selectedPresetId, working = before.working, mode = before.mode, facing = before.facing, busy = false) }
            if (before.facing != LensFacing.BACK) device.update { it.copy(capabilities = engine.capabilities(before.facing)) }
            if (stopped == "cancelled") {
                withContext(kotlinx.coroutines.NonCancellable) { finishSelfTest(files, dir, startedAt, caps, shots, stopped) }
            }
        }
        _selfTest.value = finishSelfTest(files, dir, startedAt, caps, shots, stopped)
    }

    private suspend fun finishSelfTest(
        files: com.presetcam.processing.SelfTestFiles,
        dir: java.io.File,
        startedAt: String,
        caps: CameraCapabilities,
        shots: List<com.presetcam.domain.selftest.SelfTestShot>,
        stopped: String?,
    ): SelfTestState {
        val report = com.presetcam.domain.selftest.SelfTestReport(
            appVersion = files.appVersion,
            device = files.device,
            android = files.android,
            startedAt = startedAt,
            shots = shots,
            lenses = caps.lenses.map { lens ->
                "${lens.id}: ${lens.zoomBase}x, ${"%.0f".format(java.util.Locale.US, lens.equivalentFocalMm)} mm, sensor ${"%.1f".format(java.util.Locale.US, lens.sensorDiagonalMm)} mm"
            },
            stoppedBecause = stopped,
        )
        return withContext(Dispatchers.IO) {
            try {
                files.writeReport(dir, report, diagnostics.report(SELF_TEST_DIAGNOSTICS_CHARS))
                val all = dir.listFiles()?.sortedBy { it.name }.orEmpty()
                SelfTestState.Done(
                    report = report,
                    dir = dir,
                    photos = all.filter { it.extension == "jpg" },
                    raws = all.filter { it.extension == "dng" },
                    reportFile = java.io.File(dir, "report.txt"),
                )
            } catch (e: java.io.IOException) {
                SelfTestState.Failed("The test ran but its report could not be saved: ${e.message.orEmpty()}")
            }
        }
    }

    /** One shot of the self-test: switches mode and zoom, waits for the camera to settle, shoots and copies the files. */
    private suspend fun shootSelfTestStep(
        step: com.presetcam.domain.selftest.PhotoSelfTest.Step,
        dir: java.io.File,
        files: com.presetcam.processing.SelfTestFiles,
    ): com.presetcam.domain.selftest.SelfTestShot {
        val base = com.presetcam.domain.selftest.SelfTestShot(label = step.label, mode = step.mode.label, zoom = step.zoom)
        if (edit.value.mode != step.mode) setShootingMode(step.mode)
        setZoom(step.zoom)
        // A mode change rebinds the camera (RAW HDR binds RAW+JPEG): wait until the bound session matches the plan.
        val plan = kotlinx.coroutines.withTimeoutOrNull(SELF_TEST_BIND_MS) {
            var found: ExposurePlan? = null
            while (found == null) {
                val state = uiState.value
                val current = state.plan
                val bound = current != null && state.mode == step.mode && state.cameraReady && !state.busy &&
                    engine.boundPhotoFormat() == current.preset.photoFormat
                if (bound) found = current else delay(SELF_TEST_POLL_MS)
            }
            found
        } ?: return base.copy(error = "the camera did not switch to ${step.mode.label}")
        // Zoom, exposure and focus settle on the new lens before the shot.
        delay(SELF_TEST_SETTLE_MS)
        val shotPlan = uiState.value.plan ?: plan
        val settings = uiState.value.assistant
        val tags = photoTags(shotPlan, settings, burstFrame = false)
        engine.clearSelfTestCopied()
        engine.selfTestSink = if (step.mode == ShootingMode.RAW_HDR) {
            CameraEngine.SelfTestSink(dir, step.label, com.presetcam.domain.selftest.PhotoSelfTest.keepsFullBurst(step.zoom))
        } else {
            null
        }
        edit.update { it.copy(busy = true) }
        val pressed = android.os.SystemClock.elapsedRealtime()
        var inHand: Long? = null
        val outcome = try {
            engine.takePhoto(shotPlan.preset.photoFormat, tags) {
                inHand = android.os.SystemClock.elapsedRealtime() - pressed
                edit.update { it.copy(captureFlash = System.nanoTime()) }
            }
        } finally {
            edit.update { it.copy(busy = false) }
            engine.selfTestSink = null
        }
        val savedMs = android.os.SystemClock.elapsedRealtime() - pressed
        val perf = engine.perf.value
        val shot = base.copy(
            lensId = engine.live3A.value.activeLensId,
            photoFormat = shotPlan.preset.photoFormat.name,
            framesInHandMs = inHand,
            savedMs = savedMs,
            mergeMs = perf.mergeMs,
            saveMs = perf.saveMs,
            captureKind = perf.lastCaptureKind,
        )
        return when (outcome) {
            is CaptureOutcome.Saved -> {
                edit.update { it.copy(lastCapture = outcome.uris.lastOrNull() ?: it.lastCapture) }
                val copied = withContext(Dispatchers.IO) {
                    outcome.uris.mapIndexedNotNull { n, uri -> files.copy(uri, dir, if (n == 0) step.label else "${step.label}_$n") }
                }
                refreshStorage()
                shot.copy(files = copied + engine.selfTestCopied, note = outcome.note)
            }
            is CaptureOutcome.Failed -> shot.copy(error = outcome.message)
        }
    }

    /** What the person had before the full self-test took over the camera, put back by [FullTestCamera.restore]. */
    private var fullTestBefore: EditState? = null

    /**
     * The camera as the full self-test drives it (Settings > Diagnostics > Full self-test). [copy]
     * turns a saved photo into the report's picture and copy.
     */
    fun fullTestHost(copy: suspend (List<Uri>, String) -> com.presetcam.domain.selftest.PhotoCopy?): com.presetcam.domain.selftest.CameraHost =
        FullTestCamera(copy)

    private inner class FullTestCamera(
        private val copy: suspend (List<Uri>, String) -> com.presetcam.domain.selftest.PhotoCopy?,
    ) : com.presetcam.domain.selftest.CameraHost {
        override val minZoom: Float get() = uiState.value.capabilities?.minZoom ?: 1f
        override val maxZoom: Float get() = uiState.value.capabilities?.maxZoom ?: 1f
        override val modes: List<ShootingMode> get() = uiState.value.availableModes
        override val hasFront: Boolean get() = device.value.hasFront

        override suspend fun awaitReady(timeoutMs: Long): Boolean = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            // cameraReady stays true after the camera screen closes, so the screen itself must be on show.
            liveSessions.first { it > 0 }
            uiState.first { it.cameraReady && it.plan != null && it.capabilities != null && !it.busy && recording.value == RecordingState.Idle }
            if (fullTestBefore == null) fullTestBefore = edit.value
            true
        } ?: false

        /** Why the last [bound] gave up, for the report. */
        var lastBindState: String = ""

        private fun bindState(mode: ShootingMode): String {
            val state = uiState.value
            val want = state.plan?.preset?.photoFormat
            return "wanted ${mode.label}; screen ${if (liveSessions.value > 0) "open" else "closed"}, mode ${state.mode.label}, ready ${state.cameraReady}, busy ${state.busy}, " +
                "format wanted ${want ?: "none"}, bound ${engine.boundPhotoFormat() ?: "none"}"
        }

        private suspend fun bound(mode: ShootingMode): ExposurePlan? = boundWithin(mode).also { if (it == null) lastBindState = bindState(mode) }

        private suspend fun boundWithin(mode: ShootingMode): ExposurePlan? = kotlinx.coroutines.withTimeoutOrNull(SELF_TEST_BIND_MS) {
            var found: ExposurePlan? = null
            while (found == null) {
                val state = uiState.value
                val current = state.plan
                val ok = current != null && state.mode == mode && state.cameraReady && !state.busy &&
                    (current.preset.mode != CaptureMode.PHOTO || engine.boundPhotoFormat() == current.preset.photoFormat)
                if (ok) found = current else delay(SELF_TEST_POLL_MS)
            }
            found
        }

        private suspend fun facing(front: Boolean) {
            val want = if (front) LensFacing.FRONT else LensFacing.BACK
            if (edit.value.facing != want) {
                switchFacing()
                delay(SELF_TEST_POLL_MS)
                kotlinx.coroutines.withTimeoutOrNull(SELF_TEST_BIND_MS) { uiState.first { it.cameraReady && !it.busy } }
            }
        }

        override suspend fun switchTo(mode: ShootingMode): Long? {
            val t = android.os.SystemClock.elapsedRealtime()
            if (edit.value.mode != mode) setShootingMode(mode)
            bound(mode) ?: return null
            return android.os.SystemClock.elapsedRealtime() - t
        }

        override suspend fun photo(request: com.presetcam.domain.selftest.PhotoRequest): com.presetcam.domain.selftest.PhotoShot {
            val timings = linkedMapOf<String, Long>()
            facing(request.front)
            request.presetId?.let { id ->
                if (edit.value.selectedPresetId != id) {
                    selectPreset(id)
                    delay(SELF_TEST_POLL_MS)
                }
            }
            request.mode?.let { if (edit.value.mode != it) setShootingMode(it) }
            val mode = request.mode ?: edit.value.mode
            val bindStart = android.os.SystemClock.elapsedRealtime()
            bound(mode) ?: return com.presetcam.domain.selftest.PhotoShot(saved = false, error = "The camera did not switch to ${mode.label} ($lastBindState)", unbound = true)
            timings["bind"] = android.os.SystemClock.elapsedRealtime() - bindStart
            request.zoom?.let { z ->
                val zs = android.os.SystemClock.elapsedRealtime()
                setZoom(z)
                val asked = uiState.value.working.zoomRatio
                // R 1.23.17: the planner snaps a nominal zoom to its lens ("3x" runs at the tele's own
                // 2.74x), so the camera never reports the asked ratio. Waiting for it ran the full 10 s
                // timeout on every snapped step (USE-05 at 10002 ms). Wait for the snapped ratio, the
                // one ExposurePlanner.resolveZoom hands the engine.
                val caps = device.value.capabilities
                val target = caps?.let { LensMap.snapNominal(asked, it.lenses).coerceIn(it.minZoom, it.maxZoom) } ?: asked
                kotlinx.coroutines.withTimeoutOrNull(SELF_TEST_BIND_MS) {
                    while (true) {
                        val now = engine.boundZoomRatio()
                        if (now != null && kotlin.math.abs(now - target) <= ZOOM_REPORT_TOLERANCE * target) break
                        delay(20)
                    }
                }
                timings["zoom_apply"] = android.os.SystemClock.elapsedRealtime() - zs
            }
            delay(FULL_TEST_SETTLE_MS)
            val plan = uiState.value.plan ?: return com.presetcam.domain.selftest.PhotoShot(saved = false, error = "No camera plan")
            if (plan.preset.mode != CaptureMode.PHOTO) return com.presetcam.domain.selftest.PhotoShot(saved = false, error = "The preset is not a photo preset")
            val tags = photoTags(plan, uiState.value.assistant, burstFrame = false)
            edit.update { it.copy(busy = true) }
            val pressed = android.os.SystemClock.elapsedRealtime()
            val outcome = try {
                kotlinx.coroutines.withTimeoutOrNull(FULL_TEST_SHOT_MS) {
                    engine.takePhoto(plan.preset.photoFormat, tags) {
                        timings["shutter_to_frames"] = android.os.SystemClock.elapsedRealtime() - pressed
                        edit.update { it.copy(captureFlash = System.nanoTime()) }
                    }
                }
            } finally {
                edit.update { it.copy(busy = false) }
            }
            timings["shutter_to_saved"] = android.os.SystemClock.elapsedRealtime() - pressed
            val perf = engine.perf.value
            perf.mergeMs?.let { timings["merge"] = it }
            perf.saveMs?.let { timings["save"] = it }
            val lens = engine.live3A.value.activeLensId
            val zoom = uiState.value.working.zoomRatio
            return when (outcome) {
                null -> com.presetcam.domain.selftest.PhotoShot(saved = false, silent = true, timings = timings, lensId = lens, zoom = zoom)
                is CaptureOutcome.Failed -> com.presetcam.domain.selftest.PhotoShot(saved = false, error = outcome.message, timings = timings, lensId = lens, zoom = zoom)
                is CaptureOutcome.Saved -> {
                    val uri = outcome.uris.firstOrNull()
                    uri?.let { u -> edit.update { it.copy(lastCapture = outcome.uris.lastOrNull() ?: u) } }
                    refreshStorage()
                    val copied = uri?.let { copy(outcome.uris, "${mode.name.lowercase(java.util.Locale.US)}_${zoomName(zoom)}") }
                    com.presetcam.domain.selftest.PhotoShot(
                        saved = uri != null,
                        error = if (uri == null) "Saved with no file" else null,
                        widthPx = copied?.widthPx ?: 0,
                        heightPx = copied?.heightPx ?: 0,
                        picture = copied?.picture,
                        savedImage = copied?.savedImage,
                        crops = copied?.crops.orEmpty(),
                        timings = timings,
                        lensId = lens,
                        format = plan.preset.photoFormat.name,
                        zoom = zoom,
                        note = listOfNotNull(outcome.note, perf.lastCaptureKind?.toString()).joinToString("; ").ifBlank { null },
                        frames = perf.lastFrames ?: 0,
                    )
                }
            }
        }

        override suspend fun video(request: com.presetcam.domain.selftest.VideoRequest): com.presetcam.domain.selftest.VideoShot {
            val timings = linkedMapOf<String, Long>()
            facing(false)
            request.presetId?.let { if (edit.value.selectedPresetId != it) selectPreset(it) }
            if (request.presetId == null && edit.value.mode != request.mode) setShootingMode(request.mode)
            val mode = if (request.presetId == null) request.mode else edit.value.mode
            bound(mode) ?: return com.presetcam.domain.selftest.VideoShot(saved = false, error = "The camera did not switch to ${mode.label} ($lastBindState)", unbound = true)
            delay(FULL_TEST_SETTLE_MS)
            val start = android.os.SystemClock.elapsedRealtime()
            shutter(withAudio = false)
            val started = kotlinx.coroutines.withTimeoutOrNull(FULL_TEST_RECORD_MS) { recording.first { it is RecordingState.Recording } }
            timings["start_recording"] = android.os.SystemClock.elapsedRealtime() - start
            if (started == null) return com.presetcam.domain.selftest.VideoShot(saved = false, silent = true, timings = timings, note = "Recording did not start")
            delay(request.seconds * ONE_SECOND_MS)
            val stop = android.os.SystemClock.elapsedRealtime()
            if (recording.value is RecordingState.Recording) shutter(withAudio = false)
            val ended = kotlinx.coroutines.withTimeoutOrNull(FULL_TEST_RECORD_MS) { recording.first { it == RecordingState.Idle } }
            timings["stop_to_saved"] = android.os.SystemClock.elapsedRealtime() - stop
            if (ended == null) {
                engine.stopRecording(false)
                return com.presetcam.domain.selftest.VideoShot(saved = false, silent = true, timings = timings, note = "Recording did not end")
            }
            refreshStorage()
            return com.presetcam.domain.selftest.VideoShot(saved = true, timings = timings, note = "Recorded ${request.seconds} s; the recorder reported the file finished")
        }

        override suspend fun proChange(change: com.presetcam.domain.selftest.ProChange): com.presetcam.domain.selftest.ProTiming {
            facing(false)
            if (edit.value.mode != ShootingMode.PRO) setShootingMode(ShootingMode.PRO)
            bound(ShootingMode.PRO) ?: return com.presetcam.domain.selftest.ProTiming(error = "The camera did not switch to Pro ($lastBindState)")
            fun turn(p: com.presetcam.domain.selftest.ProSetting) = updateWorking { w ->
                var e = if (p.auto) w.exposure.copy(iso = null, shutterNanos = null, evThirds = 0) else w.exposure
                p.iso?.let { e = e.copy(iso = it) }
                p.shutterNanos?.let { e = e.copy(shutterNanos = it) }
                p.evThirds?.let { e = e.copy(evThirds = it) }
                w.copy(
                    exposure = e,
                    focus = p.focusDiopters?.let { FocusSetting.Manual(it) } ?: if (p.auto) FocusSetting.Auto else w.focus,
                    whiteBalance = com.presetcam.domain.WhiteBalance.Auto,
                )
            }
            turn(change.start)
            delay(FULL_TEST_SETTLE_MS)
            val sent = android.os.SystemClock.elapsedRealtime()
            change.steps.forEachIndexed { i, step ->
                turn(step)
                if (i < change.steps.lastIndex && change.gapMs > 0) delay(change.gapMs)
            }
            val last = android.os.SystemClock.elapsedRealtime()
            val plan = uiState.value.plan ?: return com.presetcam.domain.selftest.ProTiming(error = "No camera plan")
            val want = plan.manual
            val wantFocus = (plan.preset.focus as? FocusSetting.Manual)?.diopters
            fun near(a: Double, b: Double) = kotlin.math.abs(a - b) <= b * PRO_TOLERANCE
            fun shows(): Boolean {
                val got = engine.frameExposure() ?: return false
                val exposureOk = if (want == null) engine.isAutoExposureRunning() else near(got.iso.toDouble(), want.iso.toDouble()) && near(got.shutterNanos.toDouble(), want.shutterNanos.toDouble())
                val focusOk = wantFocus == null || engine.frameFocus()?.let { kotlin.math.abs(it - wantFocus) <= PRO_FOCUS_TOLERANCE } == true
                return exposureOk && focusOk
            }
            val ok = kotlinx.coroutines.withTimeoutOrNull(PRO_WAIT_MS) {
                while (!shows()) delay(PRO_POLL_MS)
                true
            } ?: false
            val got = engine.frameExposure()
            return com.presetcam.domain.selftest.ProTiming(
                ms = if (ok) android.os.SystemClock.elapsedRealtime() - last else null,
                wantedIso = want?.iso,
                wantedShutterNanos = want?.shutterNanos,
                gotIso = got?.iso,
                gotShutterNanos = got?.shutterNanos,
                wantedFocus = wantFocus,
                gotFocus = engine.frameFocus(),
                error = if (ok) null else "Not shown after ${PRO_WAIT_MS / 1000} s (turned ${last - sent} ms after the first stop)",
            )
        }

        override suspend fun restore() {
            val before = fullTestBefore ?: return
            fullTestBefore = null
            if (recording.value is RecordingState.Recording) engine.stopRecording(false)
            edit.update { it.copy(selectedPresetId = before.selectedPresetId, working = before.working, mode = before.mode, facing = before.facing, busy = false) }
            device.update { it.copy(capabilities = engine.capabilities(before.facing)) }
        }

        override suspend fun interrupt(during: com.presetcam.domain.selftest.Interrupt): com.presetcam.domain.selftest.InterruptShot {
            val timings = linkedMapOf<String, Long>()
            facing(false)
            val video = during == com.presetcam.domain.selftest.Interrupt.VIDEO
            val first = if (video) ShootingMode.VIDEO else ShootingMode.PHOTO
            if (edit.value.mode != first) setShootingMode(first)
            bound(first) ?: return com.presetcam.domain.selftest.InterruptShot(error = "The camera did not switch to ${first.label} ($lastBindState)", after = com.presetcam.domain.selftest.PhotoShot(saved = false, unbound = true))
            delay(FULL_TEST_SETTLE_MS)
            val notes = mutableListOf<String>()
            val listen = viewModelScope.launch { engine.notices.collect { notes += it } }
            var kept: Boolean? = null
            try {
                when (during) {
                    com.presetcam.domain.selftest.Interrupt.PREVIEW -> takeAway()
                    com.presetcam.domain.selftest.Interrupt.PHOTO -> kept = photoCutOff(timings)
                    com.presetcam.domain.selftest.Interrupt.VIDEO -> kept = clipCutOff(timings) ?: return com.presetcam.domain.selftest.InterruptShot(error = "Recording did not start", timings = timings)
                }
                delay(INTERRUPT_AWAY_MS)
                if (edit.value.mode != ShootingMode.PHOTO) setShootingMode(ShootingMode.PHOTO)
                val back = android.os.SystemClock.elapsedRealtime()
                giveBack()
                val ready = bound(ShootingMode.PHOTO)
                val backMs = ready?.let { android.os.SystemClock.elapsedRealtime() - back }
                backMs?.let { timings["back"] = it }
                val after = if (ready != null) photo(com.presetcam.domain.selftest.PhotoRequest(mode = ShootingMode.PHOTO, zoom = 1f, light = true)) else null
                return com.presetcam.domain.selftest.InterruptShot(
                    backMs = backMs, keptDuring = kept, duringNote = (notes + listOfNotNull(edit.value.message)).lastOrNull(),
                    after = after, error = if (ready == null) "The camera did not come back ($lastBindState)" else null, timings = timings,
                )
            } finally {
                listen.cancel()
            }
        }

        /** The camera taken away, as a call or another app would: everything unbound. */
        private fun takeAway() = engine.release()

        /** The camera given back: the session binds again, as after a stall. */
        private fun giveBack() {
            engine.invalidate()
            recoveryTick.update { it + 1 }
        }

        /** Presses the shutter and takes the camera away the moment the frames are in; whether the photo was kept. */
        private suspend fun photoCutOff(timings: MutableMap<String, Long>): Boolean {
            val plan = uiState.value.plan ?: return false
            val tags = photoTags(plan, uiState.value.assistant, burstFrame = false)
            val shutterDone = kotlinx.coroutines.CompletableDeferred<Unit>()
            edit.update { it.copy(busy = true) }
            val pressed = android.os.SystemClock.elapsedRealtime()
            try {
                val shot = viewModelScope.async {
                    kotlinx.coroutines.withTimeoutOrNull(FULL_TEST_SHOT_MS) {
                        engine.takePhoto(plan.preset.photoFormat, tags) { shutterDone.complete(Unit) }
                    }
                }
                kotlinx.coroutines.withTimeoutOrNull(FULL_TEST_SHOT_MS) { shutterDone.await() }
                timings["shutter"] = android.os.SystemClock.elapsedRealtime() - pressed
                takeAway()
                val outcome = shot.await()
                timings["photo_ended"] = android.os.SystemClock.elapsedRealtime() - pressed
                if (outcome is CaptureOutcome.Failed) edit.update { it.copy(message = outcome.message) }
                return outcome is CaptureOutcome.Saved && outcome.uris.isNotEmpty()
            } finally {
                edit.update { it.copy(busy = false) }
            }
        }

        /** Records for a moment and takes the camera away mid-take; whether the clip was kept, null when recording never started. */
        private suspend fun clipCutOff(timings: MutableMap<String, Long>): Boolean? {
            engine.lastRecordingKept = null
            shutter(withAudio = false)
            kotlinx.coroutines.withTimeoutOrNull(FULL_TEST_RECORD_MS) { recording.first { it is RecordingState.Recording } } ?: return null
            delay(INTERRUPT_RECORD_MS)
            val cut = android.os.SystemClock.elapsedRealtime()
            takeAway()
            val ended = kotlinx.coroutines.withTimeoutOrNull(FULL_TEST_RECORD_MS) { recording.first { it == RecordingState.Idle } }
            timings["clip_ended"] = android.os.SystemClock.elapsedRealtime() - cut
            if (ended == null) return false
            // The recorder's last event can trail the state by a moment.
            kotlinx.coroutines.withTimeoutOrNull(INTERRUPT_AWAY_MS) { while (engine.lastRecordingKept == null) delay(SELF_TEST_POLL_MS) }
            return engine.lastRecordingKept == true
        }

        private fun zoomName(z: Float): String = String.format(java.util.Locale.US, "%.1fx", z)
    }

    private var burstJob: Job? = null

    /**
     * Set when the finger lifts: the burst stops after the frame being captured instead of being
     * cancelled in the middle of it. Cancelling dropped the frame from the count (R11: "Burst ended
     * after 0 photos" 0.9 s in, while that first photo was still being saved).
     */
    @Volatile private var burstStopRequested = false

    /**
     * Hold the shutter: photos one after another until release (at most [BURST_MAX]). Each
     * frame is a full capture through the same pipeline, so every one has the preset applied.
     */
    fun startBurst() {
        val state = uiState.value
        val plan = state.plan ?: return
        // Quick tap took a photo as the finger landed; the burst follows it rather than being refused.
        val firstShot = timerJob?.takeIf { it.isActive && state.countdown == null }
        if (!state.assistant.burstOnHold || plan.preset.mode != CaptureMode.PHOTO || burstJob != null) return
        // A RAW HDR shot is already an 8-frame RAW burst: holding the shutter takes the one photo.
        if (plan.multiFrame == MultiFrame.RAW_FUSION) return
        if (state.busy && firstShot == null) return
        burstStopRequested = false
        burstJob = viewModelScope.launch {
            firstShot?.join()
            edit.update { it.copy(busy = true) }
            burst.value = com.presetcam.domain.capture.BurstPolicy.startCount(firstShotTaken = firstShot != null)
            try {
                while (com.presetcam.domain.capture.BurstPolicy.takeAnother(burst.value, BURST_MAX, burstStopRequested)) {
                    val current = uiState.value.plan ?: break
                    val frame = com.presetcam.domain.capture.BurstPolicy.isBurstFrame(burst.value)
                    if (!capture(current, uiState.value.assistant, motion = false, burstFrame = frame)) {
                        diagnostics.warn("CameraViewModel", "Burst stopped: frame ${burst.value + 1} was not captured")
                        break
                    }
                    burst.update { it + 1 }
                }
            } finally {
                diagnostics.event("CameraViewModel", "Burst ended after ${burst.value} photos")
                edit.update { it.copy(busy = false, message = if (burst.value > 0) "Burst: ${burst.value} photos" else it.message) }
                burst.value = 0
                burstJob = null
                refreshStorage()
            }
        }
    }

    /** Finger lifted: the frame being captured completes and counts, then the burst ends. */
    fun stopBurst() {
        burstStopRequested = true
    }

    /** Panorama guide state, palm and voice shutter state, and whether motion photos are recording. */
    val panorama: StateFlow<PanoramaUiState> = extras.panorama.state
    val gestures: StateFlow<GestureUiState> = extras.gestures.state
    private val _motionLive = MutableStateFlow(false)
    val motionLive: StateFlow<Boolean> = _motionLive.asStateFlow()

    /** The camera screen is resumed (in front) or not: voice listens and a sweep runs only then. */
    fun onScreenResumed(resumed: Boolean) {
        extras.gestures.setResumed(resumed)
        if (!resumed) extras.panorama.cancel()
    }

    private fun panoramaShutter(state: CameraUiState, plan: ExposurePlan) {
        val caps = state.capabilities ?: return
        val zoom = plan.preset.zoomRatio
        val focal = plan.lens?.let { it.equivalentFocalMm * (zoom / it.zoomBase) } ?: (caps.equivalentFocalMmAt1x * zoom)
        extras.panorama.shutter(focal, frameTapBound = state.active?.frameTap == FrameTap.PANORAMA)?.let(::showMessage)
    }

    private fun attachMotion(shutterUs: Long, uris: List<Uri>) {
        viewModelScope.launch {
            val result = extras.motion.attach(shutterUs, uris, bestMoment = true)
            if (result.bestMoment != null) {
                edit.update { it.copy(message = "Someone blinked, so an open-eyes copy from the motion photo was saved too") }
            }
        }
    }

    private data class ExtrasConfig(
        val mode: ShootingMode,
        val motion: Boolean,
        val palm: Boolean,
        val voice: Boolean,
        val tap: FrameTap?,
        val recording: Boolean,
    )

    private fun watchCaptureExtras() {
        viewModelScope.launch {
            combine(edit, assistant, engine.active, recording) { e, a, active, rec ->
                ExtrasConfig(e.mode, a.motionPhoto, a.palmShutter, a.voiceShutter, active?.frameTap, rec != RecordingState.Idle)
            }.distinctUntilChanged().collect { c ->
                extras.panorama.setArmed(c.mode == ShootingMode.PANORAMA)
                val motionOn = c.motion && c.tap == FrameTap.MOTION && !c.recording
                extras.motion.setActive(motionOn)
                _motionLive.value = motionOn
                extras.gestures.configure(
                    palm = c.palm && c.tap == FrameTap.MOTION,
                    voice = c.voice,
                    videoMode = c.mode.isVideo,
                    recording = c.recording,
                )
            }
        }
        // The engine's after-the-fact notices (a video saved differently from its label, R5).
        viewModelScope.launch { engine.notices.collect { showMessage(it) } }
        viewModelScope.launch {
            extras.gestures.triggers.collect { trigger ->
                val state = uiState.value
                if (state.countdown != null || state.busy || state.editorOpen) return@collect
                val recordingNow = recording.value is RecordingState.Recording
                when (trigger) {
                    GestureTrigger.PALM -> if (!state.mode.isVideo) shutter(withAudio = false, timerSeconds = PALM_TIMER_SECONDS, source = ShutterSource.PALM)
                    GestureTrigger.VOICE_PHOTO -> if (!state.mode.isVideo) shutter(withAudio = false, source = ShutterSource.VOICE)
                    GestureTrigger.VOICE_START_VIDEO -> if (state.mode.isVideo && !recordingNow) shutter(withAudio = true, source = ShutterSource.VOICE)
                    GestureTrigger.VOICE_STOP_VIDEO -> if (recordingNow) shutter(withAudio = true, source = ShutterSource.VOICE)
                }
            }
        }
        viewModelScope.launch {
            extras.panorama.state.collect { pano ->
                when (val phase = pano.phase) {
                    is PanoramaPhase.Saved -> {
                        edit.update { it.copy(lastCapture = phase.uri, message = "Panorama saved", captureFlash = System.nanoTime()) }
                        extras.panorama.acknowledge()
                        refreshStorage()
                    }
                    is PanoramaPhase.Failed -> {
                        fail("Panorama", phase.message)
                        extras.panorama.acknowledge()
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun cancelTimer() {
        pendingPresses.clear()
        timerJob?.cancel()
        timerJob = null
        edit.update { it.copy(countdown = null, busy = false) }
    }

    // Last in the class: the collectors start at once and use the properties above.
    init {
        watchCaptureExtras()
    }

    override fun onCleared() {
        extras.panorama.cancel()
        extras.panorama.setArmed(false)
        extras.motion.setActive(false)
        extras.gestures.configure(palm = false, voice = false, videoMode = false, recording = false)
        engine.release()
        super.onCleared()
    }

    companion object {
        /** Pro mode's custom slots C1 to C3. */
        const val CUSTOM_SLOTS: Int = 3
        private val SLOT_NAME_PREFIX = Regex("^C[1-3] · ")

        /** The preset id a custom slot is saved under (a user preset, so it is listed and exported too). */
        fun customSlotId(slot: Int): String = "${PresetRepository.USER_PREFIX}slot_c$slot"

        private const val PERSIST_DEBOUNCE_MS = 500L
        private const val ONE_SECOND_MS = 1_000L
        private const val RECOVERY_MIN_INTERVAL_MS = 4_000L
        private const val MAX_NOTE_LINES = 2
        private const val BURST_MAX = 50
        /** The palm shutter starts a short timer so the hand can come down before the photo. */
        private const val PALM_TIMER_SECONDS = 2
        private const val SELF_TEST_OPEN_MS = 15_000L
        private const val SELF_TEST_BIND_MS = 10_000L
        /** The camera may round a zoom ratio a little (2.74 reported as 2.7); 3 % is still the same step. */
        private const val ZOOM_REPORT_TOLERANCE = 0.03f
        private const val SELF_TEST_POLL_MS = 100L
        /** A frame within 3 % of the dialled ISO or shutter runs at it (the camera rounds to its own steps). */
        private const val PRO_TOLERANCE = 0.03
        /** The Moon gate reads a frame only within 3 % of its sunlit ISO and shutter (the camera rounds). */
        private const val MOON_EXPOSURE_TOLERANCE = 0.03
        private const val PRO_FOCUS_TOLERANCE = 0.25f
        private const val PRO_WAIT_MS = 5_000L
        private const val PRO_POLL_MS = 5L
        private const val SELF_TEST_SETTLE_MS = 1_500L
        private const val FULL_TEST_SETTLE_MS = 900L
        /** Longest photo the test waits for: a RAW HDR or tripod night merge can take a minute. */
        private const val FULL_TEST_SHOT_MS = 90_000L
        private const val INTERRUPT_AWAY_MS = 800L
        private const val INTERRUPT_RECORD_MS = 1_500L
        private const val FULL_TEST_RECORD_MS = 8_000L
        private const val SELF_TEST_DIAGNOSTICS_CHARS = 200_000
        private const val LABEL_SIDE = 320
        private const val ZOOM_STEP_MARGIN = 1.02f
        private const val DARK_ISO = 1600
        private const val DARK_EXPOSURE_NANOS = 33_000_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CameraViewModel(
                    container.presetRepository,
                    container.sessionStateRepository,
                    container.settingsRepository,
                    container.configTransfer,
                    container.appExtractor,
                    container.cameraEngine,
                    container.diagnostics,
                    container.deviceStatus,
                    container.locationTagger,
                    container.sceneSensors,
                    container.captureExtras,
                    container.powerManager,
                    container.captureQueue,
                    container.selfTestFiles,
                )
            }
        }
    }
}
