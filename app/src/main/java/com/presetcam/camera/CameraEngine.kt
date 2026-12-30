package com.presetcam.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.ColorSpaceTransform
import android.hardware.camera2.params.MeteringRectangle
import android.hardware.camera2.params.RggbChannelVector
import android.hardware.camera2.params.StreamConfigurationMap
import android.location.Location
import android.media.AudioManager
import android.media.MediaActionSound
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Range
import android.util.Rational
import android.util.Size
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.CompositionSettings
import androidx.camera.core.ConcurrentCamera
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.MeteringPoint
import androidx.camera.core.MirrorMode
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.HighSpeedVideoSessionConfig
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.concurrent.futures.await
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.diagnostics.recorder.ended
import com.presetcam.domain.ActualCapture
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.CaptureReadback
import com.presetcam.domain.PlannedCapture
import com.presetcam.domain.VideoBindPlan
import com.presetcam.domain.edit.JpegXmp
import com.presetcam.domain.CloseUpDetector
import com.presetcam.domain.DetailModes
import com.presetcam.domain.DetailTuner
import com.presetcam.domain.ExposurePlan
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.ExtensionKind
import com.presetcam.domain.FaceTools
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.FocusCalibration
import com.presetcam.domain.FocusSetting
import com.presetcam.domain.GradeParams
import com.presetcam.domain.LensMap
import com.presetcam.domain.Look
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.PhotoResolutions
import com.presetcam.domain.BoundSession
import com.presetcam.domain.PhotoSize
import com.presetcam.domain.PhysicalLens
import com.presetcam.domain.SceneMetering
import com.presetcam.domain.ManualExposure
import com.presetcam.domain.capture.BracketPlanner
import com.presetcam.domain.capture.CameraSound
import com.presetcam.domain.capture.Ringer
import com.presetcam.domain.capture.SoundPolicy
import com.presetcam.domain.capture.ExposureLimits
import com.presetcam.domain.capture.RawJpegPair
import com.presetcam.domain.capture.stopsFrom
import com.presetcam.domain.quality.FinishSettings
import com.presetcam.domain.raw.RawMerge
import com.presetcam.domain.raw.RawNightRender
import com.presetcam.domain.image.MemoryBudget
import com.presetcam.domain.raw.DngColour
import com.presetcam.domain.ManualWhiteBalance
import com.presetcam.domain.MeteringMode
import com.presetcam.domain.MeteringZones
import com.presetcam.domain.ViewLocks
import com.presetcam.domain.stack.FocusSweep
import com.presetcam.domain.SessionKey
import com.presetcam.domain.SubjectHint
import com.presetcam.domain.VideoQuality
import com.presetcam.domain.WbIlluminant
import com.presetcam.domain.WhiteBalance
import com.presetcam.domain.ZoomStop
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.scene.LensGeometry
import com.presetcam.domain.scene.SensorRect
import com.presetcam.domain.sessionKey
import com.presetcam.domain.settings.AntiBanding
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.CapturePriority
import com.presetcam.domain.settings.FlashSetting
import com.presetcam.domain.settings.NoiseReduction
import com.presetcam.domain.settings.PhotoAspect
import com.presetcam.domain.settings.Sharpening
import com.presetcam.domain.settings.VideoStabilization
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.processing.FilterSurfaceProcessor
import com.presetcam.processing.PhotoFilter
import com.presetcam.processing.StackProcessor
import com.presetcam.processing.UltraHdr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.lang.ref.WeakReference
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

enum class LensFacing { BACK, FRONT }

/** Live 3A / sensor state read from Camera2 capture results (the "3A overlay"). */
data class Live3AState(
    val iso: Int? = null,
    val exposureNanos: Long? = null,
    val focusDistanceDiopters: Float? = null,
    val focalLengthMm: Float? = null,
    val aperture: Float? = null,
    val aeState: Int? = null,
    val afState: Int? = null,
    val awbState: Int? = null,
    /** The physical lens producing the frame (LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID or the locked lens). */
    val activeLensId: String? = null,
    /** Frame duration in nanoseconds, for the shutter-angle readout in video. */
    val frameDurationNanos: Long? = null,
    /** Faces the camera's own face detector reports (STATISTICS_FACES), for Smart Auto. */
    val faces: Int = 0,
)

/** Measured timings, so performance targets are numbers rather than impressions. */
data class PerfStats(
    /** takePicture() to the sensor starting the exposure (onCaptureStarted). */
    val shutterLagMs: Long? = null,
    /** takePicture() to the file being saved. */
    val captureToSavedMs: Long? = null,
    /** Start of one capture to the start of the next, when shots follow each other. */
    val shotToShotMs: Long? = null,
    /** bindToLifecycle() to the first capture result of the session. */
    val bindToFirstFrameMs: Long? = null,
    /** Preview frames per second over the last second of capture results. */
    val previewFps: Float? = null,
    /** Shutter press to every frame of the last photo being in hand (the shutter is free again). */
    val framesCapturedMs: Long? = null,
    /** Merge, look, retouch and tags of the last photo, done in the background. */
    val processingMs: Long? = null,
    /** Which capture the timings here describe ("SMART 4 frames", "JPEG"). */
    val lastCaptureKind: String? = null,
    /** Frames taken for the last photo (1 for a single frame), so its time limit can follow it. */
    val lastFrames: Int? = null,
    /** Multi-frame only: decoding, aligning and merging the frames. */
    val mergeMs: Long? = null,
    /** Multi-frame only: encoding the merged photo (with its gain map) and writing it. */
    val saveMs: Long? = null,
    /** Look and retouch after capture (GPU grade, face retouch, re-encode); null when none ran. */
    val lookMs: Long? = null,
    /** Focus-first only: how long the photo waited for autofocus. */
    val focusWaitMs: Long? = null,
)

sealed interface RecordingState {
    data object Idle : RecordingState
    data class Recording(val elapsedNanos: Long) : RecordingState
}

sealed interface CaptureOutcome {
    data class Saved(val uris: List<android.net.Uri>, val note: String? = null) : CaptureOutcome
    data class Failed(val message: String) : CaptureOutcome
}

/** Size and rate of the Camera2 slow-motion viewfinder (landscape sensor size, e.g. 1920x1080). */
data class HighSpeedPreview(val width: Int, val height: Int, val fps: Int)

/** What the engine really bound, so the UI can show it rather than what was asked for. */
data class ActiveSession(
    val facing: LensFacing,
    val lockedLensId: String?,
    val ultraHdr: Boolean,
    val hlgVideo: Boolean,
    val stabilization: VideoStabilization,
    val fps: Int?,
    val gpuFilter: Boolean,
    val mirrored: Boolean = false,
    /** The vendor extension shows a preview of the photo while it processes. */
    val postview: Boolean = false,
    /** The vendor extension reports processing progress (shown as a ring). */
    val captureProgress: Boolean = false,
    /** The vendor extension accepts a strength value (0..100). */
    val extensionStrength: Boolean = false,
    /** The vendor extension accepts the look's tone curve. */
    val extensionToneCurve: Boolean = false,
    /** Size of the photo stream CameraX really bound (ImageCapture.resolutionInfo); null in video. */
    val photoSize: PhotoSize? = null,
    /** The viewfinder frame stream bound beside the photo stream (panorama, motion photos); null when none. */
    val frameTap: FrameTap? = null,
    /** A photo stream runs beside the video stream, so photos can be taken while recording. */
    val videoSnapshots: Boolean = false,
    /** Back and front cameras are composed into one video. */
    val dualVideo: Boolean = false,
    /** The session records for a time-lapse. */
    val timeLapse: Boolean = false,
    /** Size of the video stream CameraX really bound (VideoCapture.resolutionInfo); null in photo mode. */
    val videoSize: PhotoSize? = null,
    /** Frame rate the camera runs, from the capture results' AE target range; null until the first frame. */
    val measuredFps: Int? = null,
)

sealed interface ApplyResult {
    data object Applied : ApplyResult
    data object BusyRecording : ApplyResult
    data class Rejected(val reason: String) : ApplyResult
}

/**
 * Everything that forces a CameraX rebind when it changes. Live values (zoom, ISO, shutter,
 * WB, focus, EV, flash, sharpening, noise reduction, tone) are applied without one.
 */
private data class BindKey(
    val session: SessionKey,
    val facing: LensFacing,
    val lockedLensId: String?,
    val ultraHdr: Boolean,
    val capturePriority: CapturePriority,
    val stabilization: VideoStabilization,
    val hlgVideo: Boolean,
    /** Constrained high-speed (slow-motion) session at session.fps. */
    val slowMotion: Boolean,
    val aspect: PhotoAspect,
    val gpuFilter: Boolean,
    val mirror: Boolean,
    /** Photo size picked from the camera's list; null = CameraX's default (the largest normal size). */
    val photoSize: PhotoSize?,
    /** Pro video recorder settings (bitrate, Rec.709 monitoring of HLG); default outside video. */
    val recorder: RecorderSpec = RecorderSpec.DEFAULT,
    /** Viewfinder rate cap from battery and heat care (photo sessions without extensions); null = the camera's choice. */
    val previewFpsCap: Int? = null,
    /** Viewfinder frames for panorama or motion photos; only in plain photo sessions. */
    val frameTap: FrameTap? = null,
    /**
     * Photos with manual exposure: the still is taken without CameraX's auto-exposure precapture,
     * which waits for AE to converge and never does with AE off (R4a: a manual still hung 54 s).
     */
    val manualStill: Boolean = false,
    /**
     * Photos taken as frames for PresetCam's own merge (Smart, Night, HDR, stacks): saved at JPEG
     * quality 100, so the merge starts from frames without compression blocks.
     */
    val mergeFrames: Boolean = false,
)

/** The fields that differ from [old], for the rebind log: which settings cost a camera restart. */
private fun BindKey.changedFrom(old: BindKey): String = listOfNotNull(
    "session".takeIf { session != old.session },
    "lens".takeIf { facing != old.facing || lockedLensId != old.lockedLensId },
    "ultraHdr".takeIf { ultraHdr != old.ultraHdr },
    "capturePriority".takeIf { capturePriority != old.capturePriority },
    "stabilization".takeIf { stabilization != old.stabilization },
    "hlg".takeIf { hlgVideo != old.hlgVideo },
    "slowMotion".takeIf { slowMotion != old.slowMotion },
    "aspect".takeIf { aspect != old.aspect },
    "gpuFilter".takeIf { gpuFilter != old.gpuFilter },
    "mirror".takeIf { mirror != old.mirror },
    "photoSize".takeIf { photoSize != old.photoSize },
    "recorder".takeIf { recorder != old.recorder },
    "previewFpsCap".takeIf { previewFpsCap != old.previewFpsCap },
    "frameTap".takeIf { frameTap != old.frameTap },
    "manualStill".takeIf { manualStill != old.manualStill },
    "mergeFrames".takeIf { mergeFrames != old.mergeFrames },
).joinToString(", ").ifEmpty { "same key" }

/**
 * Owns the CameraX session. CameraX handles session building, logical-camera zoom switching,
 * extensions and recording; per-frame manual sensor values, AWB presets/lock, manual focus,
 * edge/noise modes, tone curves, physical-lens lock and capture-result readout are not in
 * CameraX's public API, so they go through Camera2 interop on top of the CameraX session.
 *
 * Rules carried over from v1:
 *  - rebind only when the [BindKey] changes;
 *  - clear Camera2 overrides whenever a new session is bound;
 *  - 60 -> 30 fps fallback when a 60 fps video session cannot be configured;
 *  - extensions are photo-only.
 *
 * Every public suspend entry point is serialised by [sessionLock], and cancellation is always
 * rethrown so a superseded update can never keep running against the next session.
 */
@androidx.annotation.OptIn(markerClass = [ExperimentalCamera2Interop::class])
class CameraEngine(private val appContext: Context, private val diagnostics: DiagnosticsLog) {

    private val mainExecutor: Executor = ContextCompat.getMainExecutor(appContext)
    private val sessionLock = Mutex()

    /** Photos finish (merge, look, tags) one at a time while the camera is already free. */
    private val processingLock = Mutex()
    private var provider: ProcessCameraProvider? = null
    private var extensionsManager: ExtensionsManager? = null

    private var camera: Camera? = null
    // Each new capture use case starts out facing the way the phone is held (see setDeviceRotation).
    private var imageCapture: ImageCapture? = null
        set(value) {
            field = value
            value?.targetRotation = deviceRotation
        }

    /** Viewfinder frames for panorama and motion photos (see FrameTap). */
    val frameHub = FrameHub()
    private var videoCapture: VideoCapture<Recorder>? = null
        set(value) {
            field = value
            value?.targetRotation = deviceRotation
        }
    private var activeRecording: Recording? = null
    private var boundKey: BindKey? = null
    /** What the caller last asked for; differs from [boundKey] when a fallback was bound. */
    private var requestedKey: BindKey? = null
    /** The rate the running video session was bound at (null outside video): manual exposure keeps it. */
    private var boundVideoFps: Int? = null
    /**
     * The small copy of the viewfinder the GPU filter makes for the camera screen's readers (histogram,
     * tracking, Smart Auto...), while the filter runs; [ViewfinderCopier] reads it.
     */
    val viewfinderFrames: com.presetcam.processing.ViewfinderFrames = com.presetcam.processing.ViewfinderFrames()
    private val filterProcessor: FilterSurfaceProcessor by lazy { FilterSurfaceProcessor(diagnostics, viewfinderFrames) }
    private val horizonSensor: HorizonSensor by lazy { HorizonSensor(appContext) { roll -> filterProcessor.setHorizonRoll(roll) } }
    private val photoFilter: PhotoFilter by lazy { PhotoFilter(appContext, diagnostics) }
    @Volatile
    private var activeGrade: GradeParams = GradeParams.IDENTITY
    /** The plan grades photos after capture (Night/Portrait, or Ultra HDR kept with a look). */
    private var gradeAfterCapture: Boolean = false
    /** Capture finishing (detail, natural skin, highlight roll-off) for the bound look and settings. */
    @Volatile
    private var activeFinish: FinishSettings = FinishSettings.NONE

    /** Adaptive noise reduction state; touched only on the camera callback thread after setup. */
    private class AdaptiveDetail(
        val camera: Camera,
        val sharpening: Sharpening,
        val nrModes: Set<Int>,
        val edgeModes: Set<Int>,
        val tuner: DetailTuner,
    ) {
        var applied: DetailModes? = null
        var framesSinceFace: Int = Int.MAX_VALUE
        /** The lens [isoScale] was worked out for. */
        var scaledLens: String? = null
        var isoScale: Float = 1f
    }

    @Volatile
    private var adaptiveDetail: AdaptiveDetail? = null

    /**
     * Viewfinder rate cap asked by battery and heat care; applied at the next bind, in photo mode
     * only (video keeps its frame rate, and the phone's own extension modes pick theirs).
     */
    @Volatile
    var previewFpsCap: Int? = null

    /** Bumps when the GPU filter failed at runtime; the session then rebinds without it. */
    private val _gpuFailures = MutableStateFlow(0)
    val gpuFailures: StateFlow<Int> = _gpuFailures.asStateFlow()
    private var boundSurfaceProvider: Preview.SurfaceProvider? = null
    private var lastAppliedWb: WhiteBalance? = null

    private val _locks = MutableStateFlow(ViewLocks())

    /** The exposure and focus locks the user set (long press on the viewfinder, or the Pro panel). */
    val locks: StateFlow<ViewLocks> = _locks.asStateFlow()

    /** Focus distance held by the focus lock; null when focus is free. */
    @Volatile private var afLockDiopters: Float? = null
    private val lensCache: MutableMap<LensFacing, List<PhysicalLens>> = mutableMapOf()

    private val _live3A = MutableStateFlow(Live3AState())
    val live3A: StateFlow<Live3AState> = _live3A.asStateFlow()

    // Smart camera (ledger 7.13): metering regions steered by SmartCameraController.
    @Volatile private var meteringOverride: MeteringOverride? = null
    /** The Camera2 options applyLive last set; restored when an override ends. */
    private var liveOptions: CaptureRequestOptions? = null
    @Volatile private var meteringAllowed: Boolean = false
    private var previewUseCase: Preview? = null

    /**
     * The lifecycle of the screen whose viewfinder is bound. The engine lives as long as the app,
     * so without this the Preview it keeps (and [boundSurfaceProvider]) would hold the closed
     * screen's PreviewView, and through it the destroyed activity, until the next bind
     * (LeakCanary: AppContainer.cameraEngine -> previewUseCase -> Preview.mSurfaceProvider ->
     * PreviewView). Main thread.
     */
    private var screenLifecycle: Lifecycle? = null
    private val screenGone = object : LifecycleEventObserver {
        override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
            if (event != Lifecycle.Event.ON_DESTROY) return
            source.lifecycle.removeObserver(this)
            if (screenLifecycle !== source.lifecycle) return
            screenLifecycle = null
            forgetScreen()
        }
    }
    private val _meteringEpoch = MutableStateFlow(0)
    /** Bumps whenever a session change dropped the metering override. */
    val meteringEpoch: StateFlow<Int> = _meteringEpoch.asStateFlow()
    private val _sensorFrame = MutableStateFlow<SensorFrame?>(null)
    /** Crop, zoom, faces and focus from the capture results, a few times a second. */
    val sensorFrame: StateFlow<SensorFrame?> = _sensorFrame.asStateFlow()

    private val _recording = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val recording: StateFlow<RecordingState> = _recording.asStateFlow()

    /** Camera2 slow motion, used when CameraX can't run the camera's high-speed session. */
    private val highSpeed: HighSpeedRecorder by lazy { HighSpeedRecorder(appContext, diagnostics) }
    private var highSpeedConfig: HighSpeedRecorder.Config? = null
    private val _highSpeedPreview = MutableStateFlow<HighSpeedPreview?>(null)
    /**
     * Non-null while slow motion runs through Camera2: the viewfinder must then show a
     * TextureView of this size and hand its texture to [attachHighSpeedTexture].
     */
    val highSpeedPreview: StateFlow<HighSpeedPreview?> = _highSpeedPreview.asStateFlow()
    private val _highSpeedStreaming = MutableStateFlow(false)
    val highSpeedStreaming: StateFlow<Boolean> = _highSpeedStreaming.asStateFlow()

    /** Why the camera is not streaming (in use elsewhere, disabled…); null while it is fine. */
    private val _cameraIssue = MutableStateFlow<String?>(null)
    val cameraIssue: StateFlow<String?> = _cameraIssue.asStateFlow()
    /**
     * Configurations the camera opened but refused to stream (CameraState ERROR_STREAM_CONFIG). A
     * refusal is retried once before the configuration is given up, and given-up configurations
     * expire once another one streams, unless they keep failing ([BindRefusals], R20). On the S25
     * Ultra, Ultra HDR JPEG with the main lens locked by physical id is always refused (diagnostics
     * 2026-12-18 10:02): that one becomes permanent for the run.
     */
    private val refusals = BindRefusals<BindKey>()
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /** When the last bind started (elapsed realtime): a CAMERA_IN_USE soon after it is our own rebind race. */
    private var lastBindAt: Long = 0L

    /** [lastBindAt] of the bind whose refusal was already counted. */
    private var refusalHandledForBind: Long = -1L
    private val _recorderSpec = MutableStateFlow(RecorderSpec.DEFAULT)
    /** Pro video's recorder settings; a change rebinds a video session that isn't recording. */
    val recorderSpec: StateFlow<RecorderSpec> = _recorderSpec.asStateFlow()

    fun setRecorderSpec(spec: RecorderSpec) {
        // Pro video owns bitrate and monitoring; the camera extras keep their own part.
        _recorderSpec.update { spec.copy(extras = it.extras) }
    }

    /** The camera extras' part of the recorder (CameraExtrasController); rebinds a video session that isn't recording. */
    fun setVideoExtras(extras: VideoExtrasSpec) {
        _recorderSpec.update { it.copy(extras = extras) }
    }

    /** The camera extras' part in each recording (time-lapse); see CameraExtrasController. */
    @Volatile var extrasHook: VideoExtrasHook? = null

    /** The photo stream bound beside the video stream, for photos while recording. */
    private var snapshotCapture: ImageCapture? = null
        set(value) {
            field = value
            value?.targetRotation = deviceRotation
        }

    /** The last [apply] call, so hold-to-record can rebind the same session around its recording. */
    private class LastApply(
        val owner: WeakReference<LifecycleOwner>,
        val plan: ExposurePlan,
        val assistant: AssistantSettings,
        val caps: CameraCapabilities,
    )
    private var lastApply: LastApply? = null
    private var recordingFinished: CompletableDeferred<Unit>? = null
    private val _quickTake = MutableStateFlow(false)
    /** True while a hold-the-shutter video is recording from photo mode. */
    val quickTake: StateFlow<Boolean> = _quickTake.asStateFlow()

    /** Pro video's part in each recording (pro audio takes, live level); see ProVideoController. */
    @Volatile var recordingHook: RecordingHook? = null

    private val _configFailures = MutableStateFlow(0)
    val configFailures: StateFlow<Int> = _configFailures.asStateFlow()

    /** True while another app or a policy holds the camera; rebinding cannot help then. */
    @Volatile
    var cameraHeldElsewhere: Boolean = false
        private set
    private var stateSource: androidx.lifecycle.LiveData<CameraState>? = null
    private var lastStateLog: String? = null
    /**
     * Waits up to [OPEN_WAIT_MS] for the bound camera to report OPEN; returns at once if it already is
     * or if no CameraX camera is bound (the slow-motion path drives Camera2 itself). Right after the
     * app comes back (screen on, unlock) the camera is still reopening, and a capture sent then fails
     * with "Camera is closed" and loses a whole burst (R9).
     */
    private suspend fun awaitCameraOpen(log: Boolean = true): Boolean {
        val started = SystemClock.elapsedRealtime()
        while (true) {
            val bound = camera
            val open = bound?.cameraInfo?.cameraState?.value?.type == CameraState.Type.OPEN
            when (openWait.step(bound != null, open, SystemClock.elapsedRealtime() - started)) {
                com.presetcam.domain.capture.CameraOpenWait.Step.NO_CAMERA -> return true
                com.presetcam.domain.capture.CameraOpenWait.Step.OPEN -> break
                com.presetcam.domain.capture.CameraOpenWait.Step.GIVE_UP -> {
                    if (log) diagnostics.warn(TAG, "Camera still not open after ${com.presetcam.domain.capture.CameraOpenWait.TIMEOUT_MS} ms")
                    return false
                }
                com.presetcam.domain.capture.CameraOpenWait.Step.WAIT -> kotlinx.coroutines.delay(com.presetcam.domain.capture.CameraOpenWait.POLL_MS)
            }
        }
        val waited = SystemClock.elapsedRealtime() - started
        if (log && openWait.worthLogging(waited)) diagnostics.event(TAG, "Capture waited $waited ms for the camera to open")
        return true
    }

    /** Whether the bound camera reports an error, such as a configuration it refused to stream. */
    private fun cameraReportsError(): Boolean = camera?.cameraInfo?.cameraState?.value?.error != null

    /** The R9 wait for the camera to open before a capture (pure, unit-tested). */
    private val openWait = com.presetcam.domain.capture.CameraOpenWait()

    private val stateObserver = androidx.lifecycle.Observer<CameraState> { state ->
        val error = state.error
        val line = "Camera state ${state.type}" + (error?.let { " error=${it.code} ${cameraErrorName(it.code)}" } ?: "")
        if (line != lastStateLog) {
            lastStateLog = line
            if (error != null) diagnostics.warn(TAG, line) else diagnostics.event(TAG, line)
        }
        cameraHeldElsewhere = error?.code in HELD_ELSEWHERE_ERRORS
        val refused = boundKey
        if (error != null && refused != null) onRefusal(refused, error.code)
        _cameraIssue.value = when {
            error != null -> cameraErrorText(error.code)
            state.type == CameraState.Type.OPEN -> null
            else -> _cameraIssue.value
        }
    }

    /**
     * A bound configuration was refused. STREAM_CONFIG is a strike against the configuration: retried
     * once after [REFUSAL_RETRY_MS], given up after a second refusal in a row. CAMERA_IN_USE within
     * [REBIND_RACE_MS] of our own bind is the previous session still closing: retried, never counted.
     */
    private fun onRefusal(key: BindKey, code: Int) {
        if (code != CameraState.ERROR_STREAM_CONFIG && code != CameraState.ERROR_CAMERA_IN_USE) return
        // CameraX may report the same error state more than once: one refusal per bind.
        if (refusalHandledForBind == lastBindAt) return
        refusalHandledForBind = lastBindAt
        val describe = "lens=${key.lockedLensId ?: "auto"} uhdr=${key.ultraHdr} gpu=${key.gpuFilter} fmt=${key.session.photoFormat}"
        when {
            code == CameraState.ERROR_STREAM_CONFIG -> when (refusals.refused(key)) {
                BindRefusals.Verdict.RETRY -> {
                    diagnostics.warn(TAG, "Camera refused to stream $describe; retrying the same configuration in $REFUSAL_RETRY_MS ms")
                    retrySameKey(key)
                }
                BindRefusals.Verdict.GIVE_UP -> {
                    diagnostics.warn(
                        TAG,
                        "Camera refused $describe twice in a row; gave up on it" +
                            (if (refusals.isPermanent(key)) " for this run" else " until another configuration streams") +
                            ", switching to one it accepts",
                    )
                    _configFailures.update { it + 1 }
                }
            }
            code == CameraState.ERROR_CAMERA_IN_USE && SystemClock.elapsedRealtime() - lastBindAt < REBIND_RACE_MS -> {
                diagnostics.warn(TAG, "Camera in use right after our rebind ($describe): the previous session is still closing; retrying")
                retrySameKey(key)
            }
        }
    }

    /** Rebinds [key] after [REFUSAL_RETRY_MS] if it is still the bound configuration. */
    private fun retrySameKey(key: BindKey) {
        mainHandler.postDelayed({
            if (boundKey == key && activeRecording == null) {
                requestedKey = null
                _configFailures.update { it + 1 }
            }
        }, REFUSAL_RETRY_MS)
    }

    /**
     * After unbinding, waits up to [CLOSE_WAIT_MS] for [previous] to close, so the next configuration
     * is not opened while the old session still holds the camera (both 5x refusals of R20 happened then).
     */
    private suspend fun awaitClosed(previous: Camera?) {
        previous ?: return
        val started = SystemClock.elapsedRealtime()
        while (true) {
            val type = previous.cameraInfo.cameraState.value?.type
            if (type == null || type == CameraState.Type.CLOSED || type == CameraState.Type.PENDING_OPEN) break
            if (SystemClock.elapsedRealtime() - started > CLOSE_WAIT_MS) {
                diagnostics.warn(TAG, "Previous camera still $type after $CLOSE_WAIT_MS ms; binding anyway")
                return
            }
            kotlinx.coroutines.delay(OPEN_POLL_MS)
        }
        val waited = SystemClock.elapsedRealtime() - started
        if (waited > 0) diagnostics.event(TAG, "Waited $waited ms for the previous camera to close")
    }

    private val _active = MutableStateFlow<ActiveSession?>(null)
    val active: StateFlow<ActiveSession?> = _active.asStateFlow()

    @Volatile
    private var lastAutoMetering: SceneMetering? = null
    @Volatile
    private var aeIsAuto: Boolean = true

    /** ISO and shutter of the newest frame, whoever set them (brackets and stacks start from it). */
    @Volatile private var lastFrameExposure: ManualExposure? = null

    /** Focus distance of the newest frame in diopters. */
    @Volatile private var lastFocusDiopters: Float? = null
    @Volatile private var lastFrameAeOn: Boolean = true

    /** ISO and exposure-time range of the bound camera, or of its locked lens; null without manual sensor control. */
    @Volatile private var sensorLimits: Pair<IntRange, LongRange>? = null

    /** Closest focus of the bound camera or locked lens in diopters; 0 when focus is fixed. */
    @Volatile private var minFocusDiopters: Float = 0f
    /** Autofocus runs (no manual or infinity focus): focus-first can wait for it before a photo. */
    @Volatile
    private var afIsAuto: Boolean = true
    /** Until when a tap-to-focus lock holds (elapsedRealtime); focus-first leaves it alone. */
    @Volatile
    private var tapFocusUntil: Long = 0L
    private var frameCounter: Int = 0

    val autoMetering: SceneMetering? get() = lastAutoMetering

    /** Physical lenses whose capture results report optical stabilisation ON (feeds the handheld rule). */
    private val _oisActive = MutableStateFlow<Set<String>>(emptySet())
    val oisActiveLensIds: StateFlow<Set<String>> = _oisActive.asStateFlow()

    /**
     * Focus enhancer: true while the subject is closer than the requested lens can focus. The
     * view model replans with it, which releases the lens lock so the logical camera can serve
     * the shot from a lens (or crop) that focuses closer; false again when the subject is far.
     */
    private val _closeUp = MutableStateFlow(false)
    val closeUp: StateFlow<Boolean> = _closeUp.asStateFlow()

    private class FocusWatch(
        val lenses: List<PhysicalLens>,
        val requested: PhysicalLens,
        val closeUpActive: Boolean,
        val detector: CloseUpDetector,
    )

    @Volatile
    private var focusWatch: FocusWatch? = null

    /** Vendor extension processing progress 0..100 while a photo processes; null otherwise. */
    private val _captureProgress = MutableStateFlow<Int?>(null)
    val captureProgress: StateFlow<Int?> = _captureProgress.asStateFlow()

    /** The extension's quick preview of the photo being processed; null when none. */
    private val _postview = MutableStateFlow<Bitmap?>(null)
    val postview: StateFlow<Bitmap?> = _postview.asStateFlow()

    private val _perf = MutableStateFlow(PerfStats())
    val perf: StateFlow<PerfStats> = _perf.asStateFlow()
    @Volatile
    private var bindStartedAt: Long = 0L
    private var lastCaptureStartedAt: Long = 0L
    private var fpsWindowStart: Long = 0L
    private var fpsWindowFrames: Int = 0

    /**
     * How the phone is held, as a Surface.ROTATION_* value. The screen is locked to portrait, so
     * the display never says this: without it a photo or video shot sideways is saved upright
     * in portrait. A recording keeps the rotation it started with (CameraX reads it at start).
     */
    @Volatile
    private var deviceRotation: Int = android.view.Surface.ROTATION_0

    /**
     * Captures whose frames are still being taken. While one runs the phone's turn is held back,
     * so every frame of a burst (Smart merge, Night, HDR) carries the rotation of the shutter
     * press, as Samsung's camera does; the held turn applies once the frames are in.
     */
    private val rotationHolds = java.util.concurrent.atomic.AtomicInteger(0)

    /**
     * Burst frames the camera was asked for and has not answered yet. A rebind waits for them
     * ([awaitFramesInFlight]): unbinding aborts every queued request, and the Dec 25 phone run lost
     * bursts that way ("Burst frame failed (code 3) Camera is closed", from bind's unbindAll).
     */
    private val framesInFlight = com.presetcam.domain.InFlightFrames()

    /** Unbinds every use case; burst frames still asked for will not be answered, so they are forgotten. */
    private fun unbindEverything(cameraProvider: ProcessCameraProvider) {
        com.presetcam.diagnostics.recorder.CrashRecorder.current?.previewClosed()
        cameraProvider.unbindAll()
        val dropped = framesInFlight.reset()
        if (dropped > 0) diagnostics.warn(TAG, "Unbind dropped $dropped burst frame(s) still in flight; counter reset")
    }

    @Volatile
    private var heldRotation: Int? = null

    /** Called by the UI from an orientation listener; applies to the next photo or recording. */
    fun setDeviceRotation(rotation: Int) {
        if (rotationHolds.get() > 0) {
            heldRotation = rotation
            return
        }
        applyDeviceRotation(rotation)
    }

    private fun applyDeviceRotation(rotation: Int) {
        if (rotation == deviceRotation) return
        deviceRotation = rotation
        imageCapture?.targetRotation = rotation
        snapshotCapture?.targetRotation = rotation
        if (activeRecording == null) videoCapture?.targetRotation = rotation
    }

    /** Ends one hold taken at a shutter press; the last one out applies a turn made meanwhile. */
    private fun releaseRotationHold() {
        if (rotationHolds.decrementAndGet() <= 0) {
            rotationHolds.set(0)
            heldRotation?.let { heldRotation = null; applyDeviceRotation(it) }
        }
    }

    /** The rotation the next photo is saved with (Surface.ROTATION_*), for the self-test. */
    val photoRotation: Int get() = deviceRotation

    /** Set by the UI (ScreenFlashView); used for FLASH_MODE_SCREEN on the front camera. */
    @Volatile
    var screenFlash: ImageCapture.ScreenFlash? = null
        set(value) {
            field = value
            // The flash view appears only once screen flash is turned on, after the session applied
            // the setting without it: apply it again now that the screen can light up.
            lastFlash?.let { (flash, caps) -> applyFlash(flash, caps) }
        }

    /** The flash setting last applied, so a late screen-flash view can take effect at once. */
    private var lastFlash: Pair<FlashSetting, CameraCapabilities>? = null

    private val shutterSound: MediaActionSound by lazy {
        MediaActionSound().apply {
            load(MediaActionSound.SHUTTER_CLICK)
            load(MediaActionSound.START_VIDEO_RECORDING)
            load(MediaActionSound.STOP_VIDEO_RECORDING)
        }
    }

    /**
     * "Follow silent mode" from the settings: no app sounds while the phone is on vibrate or
     * silent. Set by the view model.
     */
    @Volatile var followSilentMode: Boolean = true

    /** Whether Android plays the shutter sound itself here, whatever the app asks (the law in some countries). */
    fun systemPlaysShutterSound(): Boolean = CameraInfo.mustPlayShutterSound()

    /** Plays [kind] when [wanted] and [SoundPolicy] allow it; true when it played. */
    private fun playSound(kind: CameraSound, wanted: Boolean): Boolean {
        val ringer = when (appContext.getSystemService(AudioManager::class.java)?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> Ringer.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> Ringer.VIBRATE
            else -> Ringer.NORMAL
        }
        if (!SoundPolicy.shouldPlay(wanted, followSilentMode, ringer, systemPlaysShutterSound())) return false
        shutterSound.play(
            when (kind) {
                CameraSound.PHOTO -> MediaActionSound.SHUTTER_CLICK
                CameraSound.RECORD_START -> MediaActionSound.START_VIDEO_RECORDING
                CameraSound.RECORD_STOP -> MediaActionSound.STOP_VIDEO_RECORDING
            },
        )
        return true
    }

    suspend fun initialize() {
        if (provider != null) return
        val cameraProvider = ProcessCameraProvider.getInstance(appContext).await()
        provider = cameraProvider
        extensionsManager = try {
            // getInstanceAsync loads the vendor's extension library and reads every camera's
            // extension list on the calling thread before it returns: 435 ms of the main thread in
            // the emulator's start-up profile (R-049). On a worker, the screen keeps drawing.
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                ExtensionsManager.getInstanceAsync(appContext, cameraProvider)
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            diagnostics.event(TAG, "Extensions unavailable", e)
            null
        }
        diagnostics.event(TAG, "Camera provider ready; ${cameraProvider.availableCameraInfos.size} cameras")
    }

    fun hasCamera(facing: LensFacing): Boolean {
        val cameraProvider = provider ?: return false
        return try {
            cameraProvider.hasCamera(selectorFor(facing))
        } catch (e: Exception) {
            false
        }
    }

    private fun cameraInfoFor(facing: LensFacing): CameraInfo? {
        val cameraProvider = provider ?: return null
        val selector = selectorFor(facing)
        return cameraProvider.availableCameraInfos.firstOrNull { selector.filter(listOf(it)).isNotEmpty() }
    }

    private val extensionCache = java.util.concurrent.ConcurrentHashMap<Pair<String, LensFacing>, Set<ExtensionKind>>()
    private val highSpeedCache = java.util.concurrent.ConcurrentHashMap<String, Map<VideoQuality, Set<Int>>>()

    fun capabilities(facing: LensFacing): CameraCapabilities? {
        val info = cameraInfoFor(facing) ?: return null
        val selector = selectorFor(facing)
        val c2 = Camera2CameraInfo.from(info)

        val capabilities = c2.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
        val manualSensor = capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)
        val isoRange = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val expRange = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val minFocus = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
        val focalLength = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
        val sensorSize = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val equivalent = equivalentFocal(focalLength, sensorSize) ?: DEFAULT_EQUIVALENT_FOCAL_MM
        val aperture = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.firstOrNull() ?: 0f

        val imageCaps = ImageCapture.getImageCaptureCapabilities(info)
        val formats = imageCaps.supportedOutputFormats
        val zoomState = info.zoomState.value
        val minZoom = zoomState?.minZoomRatio ?: 1f
        val maxZoom = zoomState?.maxZoomRatio ?: 1f

        val lenses = lensesFor(facing, info, equivalent)
        // Only measured lenses become stops; a camera without physical lenses has its 1x view only.
        val stops = LensMap.stops(lenses, minZoom, maxZoom).ifEmpty { listOf(ZoomStop(1f, ZoomStop.Kind.LENS, 1f)) }

        // What the hardware offers does not change while the app runs: each extension query
        // loads vendor code and took part of every rebind's half second (50 times in the Dec 25 run).
        val extensions = extensionsManager?.let { manager ->
            extensionCache.getOrPut(c2.cameraId to facing) {
                ExtensionKind.entries
                    .filter { it != ExtensionKind.NONE }
                    .filter { manager.isExtensionAvailable(selector, it.toExtensionMode()) }
                    .toSet()
            }
        }.orEmpty()
        val zoomableExtensions = zoomableExtensionsOf(c2.cameraId, extensions)

        // CameraX reports frame-rate ranges per camera, not per quality, so each quality is
        // capped with the Camera2 stream configuration map: the fastest MediaRecorder-compatible
        // size of that quality's height. On the S25 Ultra this makes UHD 30-only and FHD 60.
        val fixedRates = info.supportedFrameRateRanges
            .filter { it.lower == it.upper && it.upper in SUPPORTED_FIXED_FPS }
            .map { it.upper }
            .toSet()
            .ifEmpty { setOf(FALLBACK_FPS) }
        val streamMap = c2.getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val videoCaps = Recorder.getVideoCapabilities(info)
        val qualities = videoCaps.getSupportedQualities(DynamicRange.SDR)
        val videoFps: Map<VideoQuality, Set<Int>> = qualities.mapNotNull { it.toDomain() }.associateWith { quality ->
            val maxFps = streamMap?.let { maxRecorderFps(it, quality) }
            if (maxFps == null) {
                fixedRates
            } else {
                fixedRates.filter { it <= maxFps }.toSet().ifEmpty { setOf(minOf(FALLBACK_FPS, maxFps)) }
            }
        }

        val highSpeedFps = highSpeedCache.getOrPut(c2.cameraId) { highSpeedFpsOf(info, streamMap) }

        return CameraCapabilities(
            isoRange = if (manualSensor && isoRange != null) isoRange.lower..isoRange.upper else null,
            exposureTimeRangeNs = if (manualSensor && expRange != null) expRange.lower..expRange.upper else null,
            minFocusDistanceDiopters = minFocus,
            // A camera that listed RAW but failed to write a DNG this session is planned as JPEG.
            supportsRaw = formats.contains(ImageCapture.OUTPUT_FORMAT_RAW) && c2.cameraId !in rawWriteBroken,
            supportsRawPlusJpeg = formats.contains(ImageCapture.OUTPUT_FORMAT_RAW_JPEG) && c2.cameraId !in rawWriteBroken,
            minZoom = minZoom,
            maxZoom = maxZoom,
            equivalentFocalMmAt1x = equivalent,
            zoomStops = stops,
            extensions = extensions,
            zoomableExtensions = zoomableExtensions,
            videoFps = videoFps,
            highSpeedFps = highSpeedFps,
            lenses = lenses,
            supportsUltraHdr = formats.contains(ImageCapture.OUTPUT_FORMAT_JPEG_ULTRA_HDR),
            supportsHlgVideo = videoCaps.supportedDynamicRanges.any { it.encoding == DynamicRange.ENCODING_HLG },
            supportsVideoStabilization = videoCaps.isStabilizationSupported,
            supportsPreviewStabilization = Preview.getPreviewCapabilities(info).isStabilizationSupported,
            hasFlash = info.hasFlashUnit(),
            awbPresets = awbPresetsOf(info),
            wbCalibration = wbCalibrationOf(info),
            aperture = aperture,
            focalLengthMm = focalLength ?: 0f,
            sensorDiagonalMm = sensorSize?.let { sqrt(it.width * it.width + it.height * it.height) } ?: 0f,
            isFront = facing == LensFacing.FRONT,
            photoSizes = streamMap?.let { photoSizesOf(it) }.orEmpty(),
            rawSizes = streamMap?.getOutputSizes(ImageFormat.RAW_SENSOR).orEmpty().map { PhotoSize(it.width, it.height) },
            focusCalibration = when (c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION)) {
                CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_CALIBRATED -> FocusCalibration.CALIBRATED
                CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_APPROXIMATE -> FocusCalibration.APPROXIMATE
                CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED -> FocusCalibration.UNCALIBRATED
                else -> FocusCalibration.UNKNOWN
            },
        )
    }

    /**
     * The extensions among [available] that accept a zoom ratio on camera [cameraId]: Camera2 lists
     * CONTROL_ZOOM_RATIO among each extension's capture request keys (Android 13+). Empty below
     * Android 13 or when the query fails, so zoomed extension presets fall back to the optical lens.
     */
    private fun zoomableExtensionsOf(cameraId: String, available: Set<ExtensionKind>): Set<ExtensionKind> {
        if (available.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return emptySet()
        return try {
            val manager = appContext.getSystemService(CameraManager::class.java) ?: return emptySet()
            val chars = manager.getCameraExtensionCharacteristics(cameraId)
            val supported = chars.supportedExtensions.toSet()
            available.filter { kind ->
                val mode = kind.toCamera2Extension() ?: return@filter false
                mode in supported && android.hardware.camera2.CaptureRequest.CONTROL_ZOOM_RATIO in chars.getAvailableCaptureRequestKeys(mode)
            }.toSet().also { diagnostics.event(TAG, "Extensions that zoom on camera $cameraId: ${it.ifEmpty { "none" }}") }
        } catch (e: android.hardware.camera2.CameraAccessException) {
            diagnostics.warn(TAG, "Extension zoom support unknown: ${e.message.orEmpty()}")
            emptySet()
        } catch (e: IllegalArgumentException) {
            diagnostics.warn(TAG, "Extension zoom support unknown: ${e.message.orEmpty()}")
            emptySet()
        }
    }

    private fun ExtensionKind.toCamera2Extension(): Int? = when (this) {
        ExtensionKind.AUTO -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_AUTOMATIC
        ExtensionKind.FACE_RETOUCH -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_FACE_RETOUCH
        ExtensionKind.BOKEH -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_BOKEH
        ExtensionKind.HDR -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_HDR
        ExtensionKind.NIGHT -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_NIGHT
        ExtensionKind.NONE -> null
    }

    /** JPEG sizes from the stream map: the normal list, then the slower high-resolution list. */
    private fun photoSizesOf(map: android.hardware.camera2.params.StreamConfigurationMap): List<PhotoSize> {
        val normal = map.getOutputSizes(ImageFormat.JPEG).orEmpty().map { PhotoSize(it.width, it.height) }
        val high = map.getHighResolutionOutputSizes(ImageFormat.JPEG).orEmpty()
            .map { PhotoSize(it.width, it.height, highResolution = true) }
            .filter { h -> normal.none { it.width == h.width && it.height == h.height } }
        return normal + high
    }

    /**
     * Physical lenses of a logical camera, with the logical zoom ratio of each lens's full field
     * of view. Read straight from CameraManager: CameraX's physicalCameraInfos came back empty on
     * the S25 Ultra (diagnostics of 2026-12-18), while Camera2 lists ids 2/5/6/7. Only a
     * non-empty result is cached, so a transient failure is retried on the next query.
     */
    private fun lensesFor(facing: LensFacing, info: CameraInfo, logicalEquivalent: Float): List<PhysicalLens> {
        lensCache[facing]?.let { return it }
        val logicalId = Camera2CameraInfo.from(info).cameraId
        val lenses = try {
            val manager = appContext.getSystemService(CameraManager::class.java)
            manager.getCameraCharacteristics(logicalId).physicalCameraIds.mapNotNull { id ->
                lensOf(id, manager.getCameraCharacteristics(id), logicalEquivalent)
            }.sortedBy { it.zoomBase }
        } catch (e: CameraAccessException) {
            diagnostics.event(TAG, "Physical lenses unreadable for camera $logicalId", e)
            emptyList()
        } catch (e: IllegalArgumentException) {
            diagnostics.event(TAG, "Physical lenses unreadable for camera $logicalId", e)
            emptyList()
        }
        diagnostics.event(
            TAG,
            "Lenses for $facing (logical $logicalId): " +
                lenses.joinToString {
                    String.format(
                        Locale.US,
                        "%s=%.3fx/%.0fmm f/%.1f min=%.0fcm iso=%s exp=%s ois=%b uhdr=%b raw=%b",
                        it.id, it.zoomBase, it.equivalentFocalMm, it.aperture,
                        if (it.minFocusDiopters > 0f) 100f / it.minFocusDiopters else 0f,
                        it.isoRange?.let { r -> "${r.first}-${r.last}" } ?: "-",
                        it.exposureTimeRangeNs?.let { r -> "${r.last / 1_000_000}ms" } ?: "-",
                        it.hasOis, it.supportsUltraHdr, it.supportsRaw,
                    )
                }.ifEmpty { "none" },
        )
        if (lenses.isNotEmpty()) lensCache[facing] = lenses
        return lenses
    }

    /**
     * The physical lenses of [facing], read now when the cache is still empty: a locked bind must
     * never ask for the logical camera's size only because the lens list was not loaded yet (R3).
     */
    private fun lensesNow(facing: LensFacing): List<PhysicalLens> = lensCache[facing] ?: run {
        val info = cameraInfoFor(facing) ?: return emptyList()
        val c2 = Camera2CameraInfo.from(info)
        val equivalent = equivalentFocal(
            c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull(),
            c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE),
        ) ?: DEFAULT_EQUIVALENT_FOCAL_MM
        lensesFor(facing, info, equivalent)
    }

    /** One physical lens with its own limits; null when it does not report a focal length and sensor size. */
    private fun lensOf(id: String, chars: CameraCharacteristics, logicalEquivalent: Float): PhysicalLens? {
        val focal = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
        val sensor = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val eq = equivalentFocal(focal, sensor) ?: return null
        val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
        val manual = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in capabilities
        val iso = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val exposure = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val ois = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION) ?: IntArray(0)
        val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        // JPEG_R (Ultra HDR) must be in this lens's own map: on the S25 Ultra the 1x, 3x and 5x
        // lenses lack it, which is why a locked lens with Ultra HDR failed to stream.
        val jpegR = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            map?.outputFormats?.contains(ImageFormat.JPEG_R) == true
        return PhysicalLens(
            id = id,
            zoomBase = eq / logicalEquivalent,
            equivalentFocalMm = eq,
            minFocusDiopters = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f,
            aperture = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.firstOrNull() ?: 0f,
            focalLengthMm = focal ?: 0f,
            sensorDiagonalMm = sensor?.let { sqrt(it.width * it.width + it.height * it.height) } ?: 0f,
            isoRange = if (manual && iso != null) iso.lower..iso.upper else null,
            exposureTimeRangeNs = if (manual && exposure != null) exposure.lower..exposure.upper else null,
            hasOis = CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON in ois,
            supportsUltraHdr = jpegR,
            // The capability flag alone misses lenses that list RAW_SENSOR in their stream map (the
            // probe found RAW on all four S25 Ultra lenses, but the 3x and 5x were never locked, so
            // their DNGs came from a crop of the main sensor). The Camera Lab probe uses the map.
            supportsRaw = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW in capabilities ||
                map?.getOutputSizes(ImageFormat.RAW_SENSOR)?.isNotEmpty() == true,
            maxPhotoSize = map?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull { it.width.toLong() * it.height }
                ?.let { PhotoSize(it.width, it.height) },
            maxRawSize = map?.getOutputSizes(ImageFormat.RAW_SENSOR)?.maxByOrNull { it.width.toLong() * it.height }
                ?.let { PhotoSize(it.width, it.height) },
        )
    }

    private fun equivalentFocal(focal: Float?, sensor: android.util.SizeF?): Float? {
        if (focal == null || sensor == null) return null
        val diagonal = sqrt(sensor.width * sensor.width + sensor.height * sensor.height)
        return if (diagonal > 0f) focal * FULL_FRAME_DIAGONAL_MM / diagonal else null
    }

    /** Highest fps any MediaRecorder output size with [quality]'s height can stream at, or null if none is listed. */
    /**
     * Slow-motion rates per quality: fixed high-speed ranges (lower == upper, above 60 fps) of the
     * quality's 16:9 size in the Camera2 high-speed list. CameraX runs it when its Recorder
     * lists the quality; otherwise HighSpeedRecorder runs it through Camera2.
     */
    private fun highSpeedFpsOf(info: CameraInfo, map: StreamConfigurationMap?): Map<VideoQuality, Set<Int>> {
        if (map == null) return emptyMap()
        val recorderQualities = try {
            Recorder.getHighSpeedVideoCapabilities(info)?.getSupportedQualities(DynamicRange.SDR).orEmpty()
                .mapNotNull { it.toDomain() }.toSet()
        } catch (e: IllegalArgumentException) {
            diagnostics.event(TAG, "High-speed video capabilities unavailable", e)
            emptySet()
        }
        // CameraX's recorder lists nothing on the S25 Ultra (no high-speed recording profiles), but
        // the camera's own constrained high-speed list is what matters: HighSpeedRecorder runs it
        // through Camera2 when CameraX can't.
        if (recorderQualities.isEmpty()) diagnostics.event(TAG, "CameraX lists no high-speed qualities; slow motion uses Camera2")
        return listOf(VideoQuality.FHD to FHD_HEIGHT, VideoQuality.HD to HD_HEIGHT)
            .mapNotNull { (quality, height) ->
                val size = map.highSpeedVideoSizes.orEmpty().firstOrNull { it.height == height && it.width * 9 == it.height * 16 }
                    ?: return@mapNotNull null
                val rates = map.getHighSpeedVideoFpsRangesFor(size)
                    .filter { it.lower == it.upper && it.upper > ExposurePlanner.MAX_NORMAL_FPS }
                    .map { it.upper }
                    .toSet()
                if (rates.isEmpty()) null else quality to rates
            }
            .toMap()
    }

    private fun maxRecorderFps(map: StreamConfigurationMap, quality: VideoQuality): Int? {
        val height = when (quality) {
            VideoQuality.UHD -> UHD_HEIGHT
            VideoQuality.FHD -> FHD_HEIGHT
            VideoQuality.HD -> HD_HEIGHT
            VideoQuality.SD -> SD_HEIGHT
        }
        val sizes = map.getOutputSizes(MediaRecorder::class.java).orEmpty().filter { it.height == height && it.width > it.height }
        return sizes.mapNotNull { size ->
            val minFrameNs = map.getOutputMinFrameDuration(MediaRecorder::class.java, size)
            if (minFrameNs > 0L) (NANOS_PER_SECOND / minFrameNs).toInt() else null
        }.maxOrNull()
    }

    /**
     * Applies [plan] and [assistant] to the session, rebinding only when the [BindKey] or the
     * viewfinder surface changed. Must be called on the main thread.
     */
    suspend fun apply(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        facing: LensFacing,
        plan: ExposurePlan,
        assistant: AssistantSettings,
        caps: CameraCapabilities,
        viewPreset: CameraPreset? = null,
        frameTap: FrameTap? = null,
        beforeRebind: () -> Unit = {},
    ): ApplyResult = sessionLock.withLock {
        lastApply = LastApply(WeakReference(lifecycleOwner), plan, assistant, caps)
        val key = bindKeyFor(plan, assistant, facing, caps, frameTap)
        val highSpeedRunning = highSpeedConfig != null && key == requestedKey
        val needsRebind = (camera == null && !highSpeedRunning) || key != requestedKey || surfaceProvider !== boundSurfaceProvider ||
            refusals.isFailed(boundKey)
        if (needsRebind) {
            // A hold-to-record take runs its own video session: never rebind under it (even in the
            // moment between its bind and the recording start), but keep zoom live, so sliding the
            // finger up zooms the video even when the zoom crosses to another lens.
            if (_quickTake.value) {
                applyQuickTakeZoom(plan, caps)
                return@withLock ApplyResult.BusyRecording
            }
            if (activeRecording != null) return@withLock ApplyResult.BusyRecording
            diagnostics.event(
                TAG,
                "Rebind: " + when {
                    camera == null -> "no session"
                    key != requestedKey -> "settings changed (${requestedKey?.let { key.changedFrom(it) } ?: "first bind"})"
                    else -> "new viewfinder surface"
                },
            )
            beforeRebind()
            // Try what was asked, then drop Ultra HDR (keeping the lens lock), then the lens lock,
            // then the GPU filter; skip anything the camera refused to stream. The lens comes from
            // the zoom pill or the preset, and the optical lens matters more than the HDR container:
            // dropping the lock first saved 5x + Ultra HDR photos from the 3x lens (R7).
            // Motion photos give way first (they are an extra); a panorama needs its frames and keeps them longest.
            // The order itself is BindFallback's, unit-tested (R3: RAW becomes JPEG on the same lens before
            // the lock goes; R7: Ultra HDR goes before the lock).
            val all = com.presetcam.domain.BindFallback.order(
                motionFrames = key.frameTap == FrameTap.MOTION,
                rawOnLockedLens = key.lockedLensId != null && key.session.photoFormat.includesRaw,
            ).map { f ->
                var k = key
                if (f.safeRecorder) k = k.copy(recorder = k.recorder.safe())
                if (f.dropFrameTap) k = k.copy(frameTap = null)
                if (f.dropUltraHdr) k = k.copy(ultraHdr = false)
                if (f.jpegOnly) k = k.copy(session = k.session.copy(photoFormat = PhotoFormat.JPEG))
                if (f.dropLensLock) k = k.copy(lockedLensId = null)
                if (f.dropGpuFilter) k = k.copy(gpuFilter = false)
                k
            }.distinct()
            val candidates = all.filter { !refusals.isFailed(it) }.ifEmpty { listOf(all.last()) }
            val bound = candidates.firstOrNull { candidate ->
                if (candidate != key) {
                    diagnostics.warn(
                        TAG,
                        "Using fallback without" +
                            (if (candidate.lockedLensId == null && key.lockedLensId != null) " lens lock ${key.lockedLensId}" else "") +
                            (if (!candidate.ultraHdr && key.ultraHdr) " Ultra HDR" else "") +
                            (if (!candidate.gpuFilter && key.gpuFilter) " GPU filter" else "") +
                            (if (!candidate.session.photoFormat.includesRaw && key.session.photoFormat.includesRaw) " RAW" else "") +
                            (if (candidate.frameTap == null && key.frameTap != null) " ${key.frameTap} frames" else ""),
                    )
                }
                bind(lifecycleOwner, surfaceProvider, plan, candidate)
            }
            if (bound != null && !bound.session.photoFormat.includesRaw && key.session.photoFormat.includesRaw && bound.lockedLensId != null) {
                // Never a silent 1x DNG for a RAW preset on a locked lens: say the lens gives JPEG only (R3).
                _notices.tryEmit("This lens can't stream RAW here: photos are JPEG only, still from this lens")
            }
            if (bound == null && key.slowMotion && startHighSpeed(key, plan, caps, assistant)) {
                requestedKey = key
                boundSurfaceProvider = surfaceProvider
                watchScreen(lifecycleOwner)
                return@withLock ApplyResult.Applied
            }
            if (bound == null) {
                diagnostics.error(TAG, "No configuration could be bound: $key")
                requestedKey = null
                return@withLock ApplyResult.Rejected("This camera cannot run that configuration")
            }
            requestedKey = key
        }
        if (highSpeedConfig != null) {
            val (zoom, ev, torch) = highSpeedControls(plan, assistant, caps)
            highSpeedConfig = highSpeedConfig?.copy(zoomRatio = zoom, evThirds = ev, torch = torch)
            highSpeed.updateControls(zoom, ev, torch)
            return@withLock ApplyResult.Applied
        }
        applyLive(plan, assistant, caps, viewPreset)
        ApplyResult.Applied
    }

    /**
     * The session the plan asks for. Lens lock, Ultra HDR, GPU stage, HDR video and stabilisation
     * were all decided by the planner (see ExposurePlanner), so the engine never re-derives them.
     */
    /**
     * The photo stream's resolution selector: the aspect strategy, plus the chosen size when the
     * user picked one. High-resolution sizes are only reachable with
     * PREFER_HIGHER_RESOLUTION_OVER_CAPTURE_RATE; the fallback rule keeps the bind working on a
     * locked lens whose own list lacks that exact size.
     */
    /**
     * The photo size the selector asks for: the user's pick, else on a locked lens that lens's own
     * largest size (RAW size for RAW and RAW+JPEG), since a locked lens streams only sizes of its own map.
     */
    private fun selectorSize(key: BindKey): PhotoSize? = key.photoSize ?: key.lockedLensId?.let { id ->
        lensesNow(key.facing).firstOrNull { it.id == id }?.let { lens ->
            if (key.session.photoFormat == PhotoFormat.JPEG) lens.maxPhotoSize else lens.maxRawSize ?: lens.maxPhotoSize
        }
    }

    private fun captureSelector(key: BindKey): ResolutionSelector {
        val builder = ResolutionSelector.Builder().setAspectRatioStrategy(
            if (key.aspect == PhotoAspect.RATIO_16_9) {
                AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
            } else {
                AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
            },
        )
        selectorSize(key)?.let { size ->
            // A size the user picked falls back upward (and the photo is scaled down to it afterwards):
            // falling back downward turned 10 MP and 3 MP into 1920x1440 (R8). A locked lens's own
            // size falls back downward, since the lens refuses anything larger than its own map.
            val rule = if (key.photoSize != null && key.lockedLensId == null) {
                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
            } else {
                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
            }
            builder.setResolutionStrategy(ResolutionStrategy(Size(size.width, size.height), rule))
            if (size.highResolution) builder.setAllowedResolutionMode(ResolutionSelector.PREFER_HIGHER_RESOLUTION_OVER_CAPTURE_RATE)
        }
        return builder.build()
    }

    private fun bindKeyFor(
        plan: ExposurePlan,
        assistant: AssistantSettings,
        facing: LensFacing,
        caps: CameraCapabilities,
        frameTap: FrameTap? = null,
    ): BindKey {
        val preset = plan.preset
        val isPhoto = preset.mode == CaptureMode.PHOTO
        val extras = if (isPhoto || plan.slowMotion) {
            VideoExtrasSpec()
        } else {
            _recorderSpec.value.extras.let { e ->
                e.copy(
                    steadySelfie = e.steadySelfie && facing == LensFacing.FRONT,
                    // Only under auto exposure, and never for 24 fps, whose cadence is the point.
                    autoFrameRate = e.autoFrameRate && !e.timeLapse && plan.manual == null && preset.video.fps in AUTO_FPS_RATES,
                    // The GPU stage turns the picture; it runs in 8-bit, so not with HLG, and not on two cameras.
                    horizonLock = e.horizonLock && facing == LensFacing.BACK && !plan.hdrVideo && e.dual == null,
                )
            }
        }
        // Dual cameras compose two streams on the GPU in SDR; a time-lapse is re-encoded in SDR.
        val plainVideo = extras.dual != null || extras.timeLapse
        val gpu = _gpuFailures.value == 0 && (plan.gpuGrade || extras.horizonLock) && extras.dual == null
        val hlg = plan.hdrVideo && !plainVideo
        return BindKey(
            session = preset.sessionKey(),
            facing = facing,
            lockedLensId = if (extras.dual != null) null else plan.lens?.id,
            ultraHdr = plan.ultraHdr,
            capturePriority = if (isPhoto) preset.options.capturePriority ?: assistant.capturePriority else CapturePriority.QUALITY,
            stabilization = plan.stabilization,
            hlgVideo = hlg,
            slowMotion = plan.slowMotion,
            aspect = if (isPhoto) assistant.photoAspect else PhotoAspect.RATIO_16_9,
            gpuFilter = gpu,
            mirror = facing == LensFacing.FRONT && assistant.mirrorSelfies,
            previewFpsCap = previewFpsCap.takeIf { isPhoto && preset.sessionKey().extension == ExtensionKind.NONE },
            photoSize = if (isPhoto && assistant.photoMegapixels != PhotoResolutions.LARGEST) {
                PhotoResolutions.pick(caps.photoSizes, assistant.photoAspect, assistant.photoMegapixels)
            } else {
                null
            },
            recorder = if (isPhoto || plan.slowMotion) {
                RecorderSpec.DEFAULT
            } else {
                // The Rec.709 monitor view only applies to HLG, and not beside a GPU filter that feeds both streams.
                _recorderSpec.value.copy(extras = extras).let { if (hlg && !gpu) it else it.copy(sdrMonitor = false) }
            },
            frameTap = frameTap.takeIf { isPhoto && preset.extension == ExtensionKind.NONE },
            manualStill = isPhoto && plan.manual != null && preset.extension == ExtensionKind.NONE,
            mergeFrames = isPhoto && preset.extension == ExtensionKind.NONE &&
                ((preset.multiFrame != MultiFrame.OFF && !preset.multiFrame.savesEachFrame) || assistant.hiRes),
        )
    }

    /** Forgets the viewfinder when [owner] is destroyed, so the engine never outlives the screen's views. Main thread. */
    private fun watchScreen(owner: LifecycleOwner) {
        val lifecycle = owner.lifecycle
        if (screenLifecycle === lifecycle) return
        screenLifecycle?.removeObserver(screenGone)
        screenLifecycle = lifecycle
        lifecycle.addObserver(screenGone)
    }

    /**
     * Drops every reference to the destroyed screen's viewfinder: the Preview's surface provider,
     * the Preview itself and the provider kept for rebinds. The next [apply] rebinds from scratch
     * with the new screen's PreviewView. CameraX unbinds the use cases itself on the same event.
     */
    private fun forgetScreen() {
        previewUseCase?.surfaceProvider = null
        previewUseCase = null
        boundSurfaceProvider = null
        requestedKey = null
        diagnostics.event(TAG, "Viewfinder released with its screen")
    }

    private fun watchState(owner: LifecycleOwner, target: Camera) {
        stateSource?.removeObserver(stateObserver)
        val source = target.cameraInfo.cameraState
        stateSource = source
        source.observe(owner, stateObserver)
    }

    /**
     * Forces the next [apply] to rebind even if nothing changed: used when the viewfinder stopped
     * streaming (camera closed under us). Main thread.
     */
    fun invalidate() {
        requestedKey = null
    }

    /** The fastest supported viewfinder range at or under [cap], letting exposure slow it further in the dark. */
    private fun previewRangeAtMost(provider: ProcessCameraProvider, selector: CameraSelector, cap: Int): Range<Int>? = try {
        provider.getCameraInfo(selector).supportedFrameRateRanges
            .filter { it.upper <= cap }
            .maxWithOrNull(compareBy<Range<Int>>({ it.upper }, { -it.lower }))
    } catch (e: IllegalArgumentException) {
        null
    }

    /** Lets burst frames already asked for arrive before the camera is unbound, for at most [FRAMES_IN_FLIGHT_WAIT_MS]. */
    private suspend fun awaitFramesInFlight() {
        if (framesInFlight.inFlight <= 0) return
        val started = SystemClock.elapsedRealtime()
        val drained = withTimeoutOrNull(FRAMES_IN_FLIGHT_WAIT_MS) {
            while (framesInFlight.inFlight > 0) delay(SETTLE_POLL_MS)
            true
        } ?: false
        val waited = SystemClock.elapsedRealtime() - started
        if (drained) {
            diagnostics.event(TAG, "Rebind waited $waited ms for burst frames in flight")
        } else {
            // A frame the camera will never answer must not make every later restart wait too.
            val dropped = framesInFlight.reset()
            diagnostics.warn(TAG, "Rebind after $waited ms with $dropped burst frame(s) still in flight; counter reset")
        }
    }

    private suspend fun bind(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        plan: ExposurePlan,
        key: BindKey,
    ): Boolean {
        val cameraProvider = provider ?: return false
        stopHighSpeed()
        awaitFramesInFlight()
        val previous = camera
        previous?.let { clearOverrides(it) }
        unbindEverything(cameraProvider)
        camera = null
        awaitClosed(previous)
        lastBindAt = SystemClock.elapsedRealtime()
        dropMetering(newSession = true)
        afLockDiopters = null
        _locks.value = ViewLocks()
        _sensorFrame.value = null
        adaptiveDetail = null
        imageCapture = null
        videoCapture = null
        snapshotCapture = null
        lastAppliedWb = null
        _active.value = null
        // Values from the previous session must not be shown for the new one (extension and
        // slow-motion sessions never report any).
        _live3A.value = Live3AState()

        val baseSelector = selectorFor(key.facing)
        val extension = key.session.extension
        val selector = if (extension != ExtensionKind.NONE) {
            extensionsManager?.getExtensionEnabledCameraSelector(baseSelector, extension.toExtensionMode()) ?: baseSelector
        } else {
            baseSelector
        }

        val ratio = ResolutionSelector.Builder()
            .setAspectRatioStrategy(
                // 1:1 and 3:2 are exact crops of the 4:3 stream (see the ViewPort below).
                if (key.aspect == PhotoAspect.RATIO_16_9) {
                    AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                } else {
                    AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
                },
            )
            .build()
        val previewBuilder = Preview.Builder().setResolutionSelector(ratio)
        if (extension == ExtensionKind.NONE) {
            val interop = Camera2Interop.Extender(previewBuilder).setSessionCaptureCallback(captureCallback)
            key.lockedLensId?.let { interop.setPhysicalCameraId(it) }
        }
        key.previewFpsCap?.let { cap -> previewRangeAtMost(cameraProvider, baseSelector, cap)?.let(previewBuilder::setTargetFrameRate) }
        // Steadier selfie video: the front camera gets the stronger preview stabilisation when it has it.
        val superSteady = key.stabilization == VideoStabilization.SUPER_STEADY ||
            (key.recorder.extras.steadySelfie && key.stabilization == VideoStabilization.STANDARD && previewStabilizes(cameraProvider, baseSelector))
        if (superSteady) previewBuilder.setPreviewStabilizationEnabled(true)
        if (key.hlgVideo) previewBuilder.setDynamicRange(if (key.recorder.sdrMonitor) DynamicRange.SDR else DynamicRange.HLG_10_BIT)
        val preview = previewBuilder.build().also { it.surfaceProvider = surfaceProvider }
        previewUseCase = preview
        val effect: CameraEffect? = if (key.gpuFilter) {
            val targets = if (key.session.mode == CaptureMode.VIDEO) {
                CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE
            } else {
                CameraEffect.PREVIEW
            }
            FilterEffect(targets, filterProcessor) { error ->
                diagnostics.error(TAG, "GPU filter failed; rebinding without it", error)
                _gpuFailures.update { it + 1 }
            }
        } else {
            null
        }

        // 1:1 and 3:2 photos: CameraX crops preview and capture to the same rectangle.
        val viewPort: ViewPort? = if (key.session.mode == CaptureMode.PHOTO && !key.aspect.isSensorRatio) {
            ViewPort.Builder(Rational(key.aspect.width, key.aspect.height), Surface.ROTATION_0).build()
        } else {
            null
        }
        var postview = false
        var progress = false
        var boundFps: Int? = null
        bindStartedAt = SystemClock.elapsedRealtime()
        com.presetcam.diagnostics.recorder.CrashRecorder.current?.previewOpened()
        rejectedCombinations.clear()
        val boundCamera: Camera? = when (key.session.mode) {
            CaptureMode.PHOTO -> {
                val captureBuilder = ImageCapture.Builder()
                    .setCaptureMode(captureModeFor(key, extension))
                    .setResolutionSelector(captureSelector(key))
                    .setOutputFormat(if (key.ultraHdr) ImageCapture.OUTPUT_FORMAT_JPEG_ULTRA_HDR else key.session.photoFormat.toOutputFormat())
                // Merge frames at full quality; single photos keep CameraX's own choice for the capture mode.
                if (key.mergeFrames) captureBuilder.setJpegQuality(MERGE_JPEG_QUALITY)
                key.lockedLensId?.let { Camera2Interop.Extender(captureBuilder).setPhysicalCameraId(it) }
                if (extension != ExtensionKind.NONE) {
                    // Night / Portrait: show the extension's quick preview and progress while it processes.
                    val extCaps = try {
                        ImageCapture.getImageCaptureCapabilities(cameraProvider.getCameraInfo(selector))
                    } catch (e: IllegalArgumentException) {
                        diagnostics.event(TAG, "Extension capture capabilities unavailable", e)
                        null
                    }
                    postview = extCaps?.isPostviewSupported == true
                    progress = extCaps?.isCaptureProcessProgressSupported == true
                    if (postview) captureBuilder.setPostviewEnabled(true)
                }
                val capture = captureBuilder.build()
                val analysis = key.frameTap?.let { frameAnalysis(it, key.lockedLensId) }
                val result = tryBind(cameraProvider, lifecycleOwner, selector, listOfNotNull(preview, capture, analysis), effect, viewPort)
                if (result != null) imageCapture = capture
                result
            }
            CaptureMode.VIDEO if key.slowMotion -> bindSlowMotion(cameraProvider, lifecycleOwner, selector, surfaceProvider, key)?.also {
                boundFps = key.session.fps
            }
            CaptureMode.VIDEO if key.recorder.extras.dual != null ->
                bindDual(cameraProvider, lifecycleOwner, surfaceProvider, key, key.recorder.extras.dual)?.also { (_, fps) ->
                    boundFps = fps
                }?.first
            CaptureMode.VIDEO -> bindVideo(cameraProvider, lifecycleOwner, selector, preview, key, effect, superSteady)?.also { (_, fps) ->
                boundFps = fps
            }?.first
        }
        reportRejections(bound = boundCamera != null)
        if (boundCamera == null) {
            boundKey = null
            levelHorizon(false)
            return false
        }
        camera = boundCamera
        watchState(lifecycleOwner, boundCamera)
        watchScreen(lifecycleOwner)
        boundKey = key
        boundVideoFps = boundFps.takeIf { key.session.mode == CaptureMode.VIDEO }
        levelHorizon(key.gpuFilter && key.session.mode == CaptureMode.VIDEO && key.recorder.extras.horizonLock)
        boundSurfaceProvider = surfaceProvider
        clearOverrides(boundCamera)
        val extensionInfo = if (extension != ExtensionKind.NONE) extensionsManager?.getCameraExtensionsInfo(boundCamera.cameraInfo) else null
        _active.value = ActiveSession(
            facing = key.facing,
            lockedLensId = key.lockedLensId,
            ultraHdr = key.ultraHdr,
            hlgVideo = key.hlgVideo,
            stabilization = if (superSteady && key.session.mode == CaptureMode.VIDEO && key.recorder.extras.dual == null) {
                VideoStabilization.SUPER_STEADY
            } else {
                key.stabilization
            },
            fps = boundFps,
            gpuFilter = key.gpuFilter,
            mirrored = key.mirror,
            postview = postview,
            captureProgress = progress,
            extensionStrength = extensionInfo?.isExtensionStrengthAvailable == true,
            extensionToneCurve = extension != ExtensionKind.NONE && extensionAcceptsToneCurve(key.facing, extension),
            photoSize = imageCapture?.resolutionInfo?.resolution?.let { PhotoSize(it.width, it.height, key.photoSize?.highResolution == true) },
            frameTap = key.frameTap,
            videoSnapshots = snapshotCapture != null,
            dualVideo = key.recorder.extras.dual != null && key.session.mode == CaptureMode.VIDEO,
            timeLapse = key.recorder.extras.timeLapse && key.session.mode == CaptureMode.VIDEO,
            videoSize = videoCapture?.resolutionInfo?.resolution?.let { PhotoSize(it.width, it.height) },
        )
        diagnostics.event(
            TAG,
            "Bound ${key.session.mode} ext=${key.session.extension} fmt=${key.session.photoFormat} " +
                "q=${key.session.videoQuality}@${boundFps ?: "-"} lens=${key.lockedLensId ?: "auto"} uhdr=${key.ultraHdr} " +
                "hlg=${key.hlgVideo} stab=${key.stabilization} gpu=${key.gpuFilter} zoom=${plan.preset.zoomRatio} " +
                "photo=${_active.value?.photoSize?.let { "${it.width}x${it.height}" } ?: "-"} asked=${selectorSize(key)?.let { "${it.width}x${it.height}" } ?: "largest"} lensCache=${lensCache[key.facing]?.size ?: 0}" +
                (_active.value?.videoSize?.let { " video=${it.width}x${it.height}" } ?: ""),
        )
        return true
    }

    /**
     * Speed priority takes the photo from the camera's ring of recent frames (zero shutter lag)
     * when it can: no vendor extension, no Ultra HDR and a plain JPEG. CameraX itself falls back to
     * minimum latency where the camera can't (or the flash fires), so asking costs nothing.
     */
    @SuppressLint("UnsafeOptInUsageError")
    private fun captureModeFor(key: BindKey, extension: ExtensionKind): Int = when {
        // Manual exposure: no AE precapture to wait for (the sensor values are already set).
        key.manualStill -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        key.capturePriority == CapturePriority.QUALITY -> ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
        extension == ExtensionKind.NONE && !key.ultraHdr && key.session.photoFormat == PhotoFormat.JPEG ->
            ImageCapture.CAPTURE_MODE_ZERO_SHUTTER_LAG
        else -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
    }

    private fun bindVideo(
        cameraProvider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        selector: CameraSelector,
        preview: Preview,
        key: BindKey,
        effect: CameraEffect?,
        superSteady: Boolean,
    ): Pair<Camera, Int>? {
        val quality = key.session.videoQuality.toCameraXQuality()
        val extras = key.recorder.extras
        val requested = key.session.fps
        val candidates = when {
            // Every kept time-lapse frame is at least two capture frames apart, so 15 fps loses
            // nothing and halves the temporary file.
            extras.timeLapse -> listOf(TIME_LAPSE_FPS, requested.coerceAtMost(FALLBACK_FPS)).distinct()
            requested > FALLBACK_FPS -> listOf(requested, FALLBACK_FPS)
            else -> listOf(requested)
        }
        // Photos while recording: try with a photo stream first, then without it. A photo stream
        // that shrinks the video (4K bound as 1440p) is dropped for the size asked for (R-020);
        // only if the video can't bind without it is the smaller video with photos kept.
        for (fps in candidates) {
            val attempts = ArrayDeque(if (extras.snapshots) listOf(true, false) else listOf(false))
            var acceptSmaller = !extras.snapshots
            while (attempts.isNotEmpty()) {
                val stills = attempts.removeFirst()
                unbindEverything(cameraProvider)
                val recorderBuilder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(quality, FallbackStrategy.lowerQualityOrHigherThan(quality)))
                if (key.recorder.videoBitrate > 0) recorderBuilder.setTargetVideoEncodingBitRate(key.recorder.videoBitrate)
                // H.264 or HEVC chosen in Pro video (checked against the phone's encoders); null keeps CameraX's choice.
                key.recorder.videoMime?.let { recorderBuilder.setVideoMimeType(it) }
                val recorder = recorderBuilder.build()
                // Auto frame rate: auto exposure may stretch frames down to half the rate in low light.
                val range = if (extras.autoFrameRate) Range(fps / 2, fps) else Range(fps, fps)
                val builder = VideoCapture.Builder(recorder).setTargetFrameRate(range)
                builder.setMirrorMode(if (key.mirror) MirrorMode.MIRROR_MODE_ON_FRONT_ONLY else MirrorMode.MIRROR_MODE_OFF)
                // Preview stabilisation (super steady) already stabilises the recording too.
                if (key.stabilization == VideoStabilization.STANDARD && !superSteady) builder.setVideoStabilizationEnabled(true)
                if (key.hlgVideo) builder.setDynamicRange(DynamicRange.HLG_10_BIT)
                val capture = builder.build()
                val still = if (stills) {
                    ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setResolutionSelector(
                            ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY).build(),
                        )
                        .build()
                } else {
                    null
                }
                val useCases = listOfNotNull(preview, capture, still)
                val result = tryBind(cameraProvider, lifecycleOwner, selector, useCases, effect, null)
                if (result != null && still != null && !acceptSmaller) {
                    val size = capture.resolutionInfo?.resolution
                    if (!VideoBindPlan.deliversQuality(key.session.videoQuality, size?.width, size?.height)) {
                        diagnostics.event(TAG, "Photos while recording would bind ${size?.width}x${size?.height}: trying the video without them")
                        // If the video can't bind without the photo stream, come back to this one.
                        attempts.addLast(true)
                        acceptSmaller = true
                        continue
                    }
                }
                if (result != null) {
                    if (fps != requested && !extras.timeLapse) diagnostics.warn(TAG, "Video fell back from $requested to $fps fps")
                    if (extras.snapshots && still == null) diagnostics.event(TAG, "Photos while recording unavailable with this video setup")
                    videoCapture = capture
                    snapshotCapture = still
                    return result to fps
                }
            }
        }
        return null
    }

    private fun previewStabilizes(cameraProvider: ProcessCameraProvider, selector: CameraSelector): Boolean = try {
        Preview.getPreviewCapabilities(cameraProvider.getCameraInfo(selector)).isStabilizationSupported
    } catch (e: IllegalArgumentException) {
        false
    }

    /**
     * Dual recording: the back and front cameras run together and CameraX composes them into one
     * stream (CompositionSettings), so the viewfinder and the file show the same picture. The
     * second camera sits as an inset in a corner. Concurrent cameras run at up to 1080p, in SDR,
     * without GPU looks or lens locks.
     */
    private fun bindDual(
        cameraProvider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        key: BindKey,
        dual: DualSpec,
    ): Pair<Camera, Int>? {
        val pair = cameraProvider.availableConcurrentCameraInfos.firstNotNullOfOrNull { infos ->
            val back = infos.firstOrNull { it.lensFacing == CameraSelector.LENS_FACING_BACK }
            val front = infos.firstOrNull { it.lensFacing == CameraSelector.LENS_FACING_FRONT }
            if (back != null && front != null) back to front else null
        }
        if (pair == null) {
            diagnostics.warn(TAG, "Dual recording: this phone lists no back and front cameras that run together")
            return null
        }
        val (back, front) = pair
        val (mainInfo, insetInfo) = if (dual.frontMain) front to back else back to front
        val fps = key.session.fps.coerceAtMost(FALLBACK_FPS)
        val quality = if (key.session.videoQuality == VideoQuality.UHD) Quality.FHD else key.session.videoQuality.toCameraXQuality()
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(quality, FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)))
            .build()
        val capture = VideoCapture.Builder(recorder).setTargetFrameRate(Range(fps, fps)).build()
        val preview = Preview.Builder()
            .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY).build())
            .build()
            .also { it.surfaceProvider = surfaceProvider }
        val group = UseCaseGroup.Builder().addUseCase(preview).addUseCase(capture).build()
        val scale = dual.layout.scale
        // Offsets are in the output's normalised coordinates (-1..1); keep a small margin from the edges.
        val inset = 1f - scale - DUAL_MARGIN
        val main = ConcurrentCamera.SingleCameraConfig(
            mainInfo.cameraSelector,
            group,
            CompositionSettings.Builder().setAlpha(1f).setOffset(0f, 0f).setScale(1f, 1f).build(),
            lifecycleOwner,
        )
        val second = ConcurrentCamera.SingleCameraConfig(
            insetInfo.cameraSelector,
            group,
            CompositionSettings.Builder().setAlpha(1f).setOffset(inset, inset).setScale(scale, scale).build(),
            lifecycleOwner,
        )
        return try {
            unbindEverything(cameraProvider)
            val concurrent = cameraProvider.bindToLifecycle(listOf(main, second))
            val primary = concurrent.cameras.firstOrNull() ?: return null
            videoCapture = capture
            diagnostics.event(TAG, "Dual recording bound: main ${if (dual.frontMain) "front" else "back"}, inset ${dual.layout}")
            primary to fps
        } catch (e: IllegalArgumentException) {
            diagnostics.event(TAG, "Dual recording rejected", e)
            null
        } catch (e: IllegalStateException) {
            diagnostics.event(TAG, "Dual recording bind failed", e)
            null
        } catch (e: UnsupportedOperationException) {
            diagnostics.event(TAG, "Dual recording unsupported", e)
            null
        }
    }

    /**
     * Slow motion through CameraX's constrained high-speed session: preview and recording at the
     * high-speed size, the sensor at [BindKey.session] fps, and the file written for normal-speed
     * playback (setSlowMotionEnabled), so 240 fps plays back 8x slower at 30 fps. Effects, HDR,
     * stabilisation and lens locks are not allowed in such a session (the planner dropped them).
     */
    private fun bindSlowMotion(
        cameraProvider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        selector: CameraSelector,
        surfaceProvider: Preview.SurfaceProvider,
        key: BindKey,
    ): Camera? {
        val fps = key.session.fps
        val quality = key.session.videoQuality.toCameraXQuality()
        val recorder = Recorder.Builder().setQualitySelector(QualitySelector.from(quality)).build()
        val capture = VideoCapture.withOutput(recorder)
        val preview = Preview.Builder().build().also { it.surfaceProvider = surfaceProvider }
        val config = HighSpeedVideoSessionConfig.Builder(capture)
            .setPreview(preview)
            .setFrameRateRange(Range(fps, fps))
            .setSlowMotionEnabled(true)
            .build()
        return try {
            cameraProvider.bindToLifecycle(lifecycleOwner, selector, config).also { videoCapture = capture }
        } catch (e: IllegalArgumentException) {
            diagnostics.warn(TAG, "Slow-motion session rejected at $fps fps: ${e.message.orEmpty()}")
            null
        } catch (e: IllegalStateException) {
            diagnostics.event(TAG, "Slow-motion bind failed", e)
            null
        } catch (e: UnsupportedOperationException) {
            diagnostics.event(TAG, "Slow motion unsupported", e)
            null
        }
    }

    /** The YUV viewfinder stream for [tap], on the same lens as the photo stream. */
    private fun frameAnalysis(tap: FrameTap, lockedLensId: String?): ImageAnalysis {
        val selector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(tap.width, tap.height), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
            .build()
        val builder = ImageAnalysis.Builder()
            .setResolutionSelector(selector)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
        lockedLensId?.let { Camera2Interop.Extender(builder).setPhysicalCameraId(it) }
        return builder.build().also { analysis ->
            analysis.setAnalyzer(frameHub.executor) { image ->
                frameHub.dispatch(image) { e -> diagnostics.error(TAG, "Frame consumer failed", e) }
            }
        }
    }

    /** Use case combinations CameraX rejected during the current bind, reported once it ends (N26). */
    private val rejectedCombinations = mutableListOf<String>()

    /**
     * Logs the combinations rejected while binding: events when a later one [bound] (the fallback did
     * its job), warnings when nothing bound.
     */
    private fun reportRejections(bound: Boolean) {
        for (message in rejectedCombinations) {
            val line = "Use case combination rejected: $message" + if (bound) " (a fallback bound)" else ""
            if (bound) diagnostics.event(TAG, line) else diagnostics.warn(TAG, line)
        }
        rejectedCombinations.clear()
    }

    private fun tryBind(
        cameraProvider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        selector: CameraSelector,
        useCases: List<UseCase>,
        effect: CameraEffect?,
        viewPort: ViewPort?,
    ): Camera? = try {
        val group = UseCaseGroup.Builder().apply {
            useCases.forEach { addUseCase(it) }
            effect?.let { addEffect(it) }
            viewPort?.let { setViewPort(it) }
        }.build()
        cameraProvider.bindToLifecycle(lifecycleOwner, selector, group)
    } catch (e: IllegalArgumentException) {
        // The caller tries the next configuration. Logged as an event once a later one binds, as a
        // warning only when none does (N26: a handled fallback is not a problem).
        rejectedCombinations += e.message.orEmpty()
        null
    } catch (e: IllegalStateException) {
        diagnostics.warn(TAG, "Bind failed: ${e.message.orEmpty()}")
        null
    } catch (e: UnsupportedOperationException) {
        diagnostics.warn(TAG, "Bind unsupported: ${e.message.orEmpty()}")
        null
    }

    /**
     * Hold-to-compare at once: the viewfinder's look, filter and retouch switch to [viewPreset]
     * (back to the plan's when null) on the next frame, without waiting for the session to apply.
     * The camera's own exposure compensation and white balance follow through [apply].
     */
    fun showCompareNow(viewPreset: CameraPreset?) {
        val last = lastApply ?: return
        val shown = viewPreset ?: last.plan.preset
        filterProcessor.setGrade(FilterSupport.viewGrade(shown, last.assistant.protectSkinTones, last.assistant.gradeVendorPhotos))
        filterProcessor.peaking = last.plan.preset.options.focusPeaking && viewPreset == null
    }

    /**
     * A look, filter or retouch change on the viewfinder's next frame (R 1.23.12): the grade goes
     * straight to the GPU stage, ahead of the full apply, which queues behind the session lock and
     * the camera's own control calls. Portrait's Skin knob sent a value every few pixels of a drag
     * and each one waited its turn there, so the skin caught up a second or more behind the finger.
     * Does nothing when the GPU stage isn't running (the full apply then binds it).
     */
    fun showLightNow(thirds: Int) {
        val boundCamera = camera ?: return
        val last = lastApply ?: return
        if (last.plan.manual != null) return
        val state = boundCamera.cameraInfo.exposureState
        if (!state.isExposureCompensationSupported) return
        presetEvThirds = thirds
        val index = evIndex(state, thirds + highlightBiasThirds)
        if (index != state.exposureCompensationIndex) boundCamera.cameraControl.setExposureCompensationIndex(index)
    }

    /**
     * Light slider (R 1.23.12, "Luminosity slider is slow to move"): each step used to wait for
     * the whole apply under the session lock, behind zoom and the other controls, so the picture
     * lagged the finger. This sends the compensation straight away; a newer step cancels an older
     * one in CameraX, and the full apply that follows finds it already set and skips it.
     */
    fun showGradeNow(preset: CameraPreset) {
        val last = lastApply ?: return
        if (boundKey?.gpuFilter != true) return
        activeGrade = FilterSupport.viewGrade(preset, last.assistant.protectSkinTones, last.assistant.gradeVendorPhotos)
        filterProcessor.setGrade(activeGrade)
    }

    /**
     * [viewPreset]: while a compare chip is held, the viewfinder shows this preset's look,
     * filter, exposure compensation and white balance (the normal camera, or the preset
     * without the user's changes) in place of the plan's. Everything else stays the plan's.
     */
    private suspend fun applyLive(plan: ExposurePlan, assistant: AssistantSettings, caps: CameraCapabilities, viewPreset: CameraPreset?) {
        val boundCamera = camera ?: return
        val preset = plan.preset
        val shown = viewPreset ?: preset
        val beforeView = viewPreset != null
        val key = boundKey
        activeGrade = FilterSupport.viewGrade(shown, assistant.protectSkinTones, assistant.gradeVendorPhotos)
        gradeAfterCapture = plan.afterCaptureGrade != null
        activeFinish = FinishSettings.forCapture(
            original = shown.look == Look.NONE,
            mono = activeGrade.monochrome,
            sharpening = assistant.sharpening,
            protectSkinTones = assistant.protectSkinTones,
            // Locked holds what auto white balance chose, so it is still the camera's colour.
            autoWhiteBalance = preset.whiteBalance == WhiteBalance.Auto || preset.whiteBalance == WhiteBalance.Locked,
            vendorMode = key?.session?.extension?.let { it != ExtensionKind.NONE } ?: false,
            // An illuminant preset or a bare colour temperature fixes warm-cool only; a tint the user dialled is theirs.
            fixedWhiteBalance = preset.whiteBalance.let { it is WhiteBalance.Preset || (it is WhiteBalance.Kelvin && it.tint == 0) },
        )
        filterProcessor.setGrade(activeGrade)
        filterProcessor.peaking = preset.options.focusPeaking && !beforeView
        watchFocus(plan, assistant, caps)
        val isoRange = plan.lens?.isoRange ?: caps.isoRange
        val timeRange = plan.lens?.exposureTimeRangeNs ?: caps.exposureTimeRangeNs
        sensorLimits = if (caps.supportsManualSensor && isoRange != null && timeRange != null) isoRange to timeRange else null
        minFocusDiopters = plan.lens?.minFocusDiopters?.takeIf { it > 0f } ?: caps.minFocusDistanceDiopters

        // The planner snapped nominal zooms to the lens ("3x" is 2.74x), so a locked lens runs at its own base.
        val zoom = (plan.lens?.zoomBase ?: preset.zoomRatio).coerceIn(caps.minZoom, caps.maxZoom)
        val zoomToSet = zoomWithinRange(boundCamera, zoom)
        // Pro dials (R 1.23.8): each of these calls waits for the camera to report it, two or three
        // frames, and longer at slow shutters. Sending them again unchanged held every ISO or shutter
        // turn back by those waits, and a quick turn cancelled them before the new values went out.
        // CameraX updates these states as soon as a value is set, so unchanged ones are skipped.
        val zoomNow = boundCamera.cameraInfo.zoomState.value?.zoomRatio
        if (zoomNow == null || kotlin.math.abs(zoomNow - zoomToSet) > ZOOM_SAME) {
            guarded("Zoom") { boundCamera.cameraControl.setZoomRatio(zoomToSet).await() }
        }

        val exposureState = boundCamera.cameraInfo.exposureState
        presetEvThirds = shown.exposure.evThirds
        if (exposureState.isExposureCompensationSupported && plan.manual == null) {
            // The normal camera has no highlight bias either: it shows what the phone alone would meter.
            val bias = if (beforeView && shown.exposure.evThirds == 0 && shown.look == Look.NONE) 0 else highlightBiasThirds
            val index = evIndex(exposureState, presetEvThirds + bias)
            if (index != exposureState.exposureCompensationIndex) {
                guarded("EV") { boundCamera.cameraControl.setExposureCompensationIndex(index).await() }
            }
        }

        // A flash needs an auto-exposure precapture, which never converges with manual exposure.
        val wantedFlash = preset.options.flash ?: assistant.flash
        val flash = if (plan.manual != null && preset.mode == CaptureMode.PHOTO && wantedFlash != FlashSetting.OFF) {
            diagnostics.event(TAG, "Flash $wantedFlash is off for a photo with manual exposure")
            FlashSetting.OFF
        } else {
            wantedFlash
        }
        applyFlash(flash, caps)
        if (caps.hasFlash) {
            val torch = preset.mode == CaptureMode.VIDEO && flash == FlashSetting.ON
            val torchOn = boundCamera.cameraInfo.torchState.value == androidx.camera.core.TorchState.ON
            if (torch != torchOn) guarded("Torch") { boundCamera.cameraControl.enableTorch(torch).await() }
        }

        // Extension sessions run vendor processing: only the strength and, when the extension
        // lists them, the tone curve keys reach it.
        afIsAuto = preset.focus == FocusSetting.Auto || preset.focus == FocusSetting.Hyperfocal
        if (preset.extension != ExtensionKind.NONE) {
            aeIsAuto = true
            adaptiveDetail = null
            dropMetering()
            applyExtensionControls(boundCamera, preset, beforeView)
            return
        }
        // Constrained high-speed sessions only take zoom, EV and torch, applied above.
        if (key?.slowMotion == true) {
            aeIsAuto = true
            adaptiveDetail = null
            dropMetering()
            return
        }

        val builder = CaptureRequestOptions.Builder()
        val manual = plan.manual
        if (manual != null) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, manual.iso)
            builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, manual.shutterNanos)
            builder.setCaptureRequestOption(
                CaptureRequest.SENSOR_FRAME_DURATION,
                com.presetcam.domain.AeFrameRate.manualFrameDurationNs(manual.shutterNanos, boundVideoFps),
            )
        }
        aeIsAuto = manual == null

        val wb = shown.whiteBalance
        // Already locked: the lock goes in the same request. Unlocking for a moment on every Pro dial
        // turn let the colour drift, and the second request waited another few frames.
        val keepLock = wb == WhiteBalance.Locked && lastAppliedWb == WhiteBalance.Locked
        when (wb) {
            WhiteBalance.Auto, WhiteBalance.Locked -> {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                if (keepLock) builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
            }
            is WhiteBalance.Preset -> builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, wb.illuminant.toAwbMode())
            is WhiteBalance.Kelvin -> applyKelvin(builder, wb, caps)
        }
        applyAntiBanding(builder, boundCamera, assistant.antiBanding)
        // Slowest shutter in auto exposure (R4 item 4): a frame-rate floor holds every frame to it.
        if (manual == null && preset.mode == CaptureMode.PHOTO) applySlowestShutter(builder, boundCamera, assistant.autoSlowestShutter, key?.previewFpsCap)

        when (val focus = preset.focus) {
            FocusSetting.Auto -> Unit
            // The planner turns Hyperfocal into a Manual distance; if it could not, autofocus runs.
            FocusSetting.Hyperfocal -> Unit
            FocusSetting.Infinity -> {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, 0f)
            }
            is FocusSetting.Manual -> {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, focus.diopters)
            }
        }

        applyProcessing(builder, boundCamera, assistant, preset, plan.hdrVideo, beforeView)
        applyOptics(builder, boundCamera, preset, manual == null)
        if (key?.session?.photoFormat?.includesRaw == true) applyLensShadingMap(builder, boundCamera)
        // Smart camera: the camera's own face detector feeds group portraits and scene suggestions.
        faceDetectMode(boundCamera)?.let { builder.setCaptureRequestOption(CaptureRequest.STATISTICS_FACE_DETECT_MODE, it) }
        if (manual == null) applyMeteringMode(builder, boundCamera, preset.exposure.metering, zoomToSet)
        applyViewLocks(builder, manual == null)

        val control = Camera2CameraControl.from(boundCamera.cameraControl)
        // The single source of truth for what the session should run is recorded *before* the
        // request goes out: any restore (metering override released, a burst finishing) that runs
        // while this request is in flight puts back these options, never the previous (auto) set (R4).
        liveOptions = builder.build()
        guarded("Camera2 options") {
            control.setCaptureRequestOptions(builder.build()).await()
            if (wb == WhiteBalance.Locked && !keepLock) {
                // Let AWB converge on the scene before freezing it.
                delay(AWB_CONVERGE_MS)
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
                liveOptions = builder.build()
                control.setCaptureRequestOptions(builder.build()).await()
            }
            lastAppliedWb = wb
        }
        meteringAllowed = (preset.focus == FocusSetting.Auto || preset.focus == FocusSetting.Hyperfocal) && afLockDiopters == null
        // The options above replaced everything: put the smart camera's regions back on top.
        val override = meteringOverride
        if (override != null) {
            if (meteringAllowed) guarded("Smart metering") { control.addCaptureRequestOptions(meteringOptions(override)).await() } else dropMetering()
        }
    }

    /**
     * Slow motion through Camera2 when CameraX refused it: frees CameraX, finds the camera with
     * the high-speed size, and asks the viewfinder for a TextureView ([highSpeedPreview]). The
     * camera opens once [attachHighSpeedTexture] hands over the texture.
     */
    private fun startHighSpeed(key: BindKey, plan: ExposurePlan, caps: CameraCapabilities, assistant: AssistantSettings): Boolean {
        val manager = appContext.getSystemService(android.hardware.camera2.CameraManager::class.java) ?: return false
        val height = if (key.session.videoQuality == VideoQuality.HD) HD_HEIGHT else FHD_HEIGHT
        val fps = key.session.fps
        val (cameraId, size) = HighSpeedRecorder.find(manager, key.facing, height, fps) ?: run {
            diagnostics.warn(TAG, "No camera lists ${height}p at $fps fps for slow motion")
            return false
        }
        provider?.let { unbindEverything(it) }
        levelHorizon(false)
        camera = null
        imageCapture = null
        videoCapture = null
        boundKey = key
        val (zoom, ev, torch) = highSpeedControls(plan, assistant, caps)
        highSpeedConfig = HighSpeedRecorder.Config(
            cameraId = cameraId,
            size = android.util.Size(size.width, size.height),
            fps = fps,
            orientationHint = HighSpeedRecorder.orientationHint(manager, cameraId),
            zoomRatio = zoom,
            evThirds = ev,
            torch = torch,
        )
        _live3A.value = Live3AState()
        _active.value = ActiveSession(
            facing = key.facing,
            lockedLensId = null,
            ultraHdr = false,
            hlgVideo = false,
            stabilization = VideoStabilization.OFF,
            fps = fps,
            gpuFilter = false,
            mirrored = false,
        )
        _highSpeedPreview.value = HighSpeedPreview(size.width, size.height, fps)
        diagnostics.event(TAG, "Slow motion through Camera2: camera $cameraId ${size.width}x${size.height}@$fps")
        // Going from one slow-motion rate to another keeps the same viewfinder (its TextureView is not
        // recreated, so it never reports a new texture): reopen on the texture it already gave.
        highSpeedTexture?.let { attachHighSpeedTexture(it) }
        return true
    }

    /** The slow-motion viewfinder's texture while it is on screen. */
    @Volatile
    private var highSpeedTexture: android.graphics.SurfaceTexture? = null

    /** Zoom, EV (in thirds) and torch for the Camera2 slow-motion session. */
    private fun highSpeedControls(plan: ExposurePlan, assistant: AssistantSettings, caps: CameraCapabilities): Triple<Float, Int, Boolean> {
        val preset = plan.preset
        val zoom = preset.zoomRatio.coerceIn(caps.minZoom, caps.maxZoom)
        val ev = preset.exposure.evThirds
        val torch = caps.hasFlash && (preset.options.flash ?: assistant.flash) == FlashSetting.ON
        return Triple(zoom, ev, torch)
    }

    /**
     * The viewfinder's TextureView is ready (or gone, when null). Opens the Camera2 slow-motion
     * session on it.
     */
    fun attachHighSpeedTexture(texture: android.graphics.SurfaceTexture?) {
        highSpeedTexture = texture
        val config = highSpeedConfig ?: return
        if (texture == null) {
            highSpeed.close()
            return
        }
        highSpeed.open(
            config,
            texture,
            object : HighSpeedRecorder.Listener {
                override fun onStreaming(streaming: Boolean) {
                    _highSpeedStreaming.value = streaming
                }

                override fun onRecording(durationNanos: Long?) {
                    _recording.value = durationNanos?.let { RecordingState.Recording(it) } ?: RecordingState.Idle
                }

                override fun onSaved(uri: android.net.Uri?) {
                    if (uri == null) diagnostics.warn(TAG, "Slow motion clip was not saved") else diagnostics.event(TAG, "Slow motion saved $uri")
                }

                override fun onError(message: String, error: Throwable?) {
                    diagnostics.error(TAG, message, error)
                    _cameraIssue.value = message
                }

                override fun onNote(message: String) {
                    diagnostics.warn(TAG, message)
                    _notices.tryEmit(message)
                }
            },
        )
    }

    private fun stopHighSpeed() {
        if (highSpeedConfig == null) return
        highSpeed.close()
        highSpeedConfig = null
        _highSpeedPreview.value = null
        _highSpeedStreaming.value = false
        if (_recording.value != RecordingState.Idle && activeRecording == null) _recording.value = RecordingState.Idle
    }

    /** CONTROL_AE_ANTIBANDING_MODE from the Anti-flicker setting, only when the camera lists that mode. */
    /**
     * Sets the auto-exposure frame-rate range that keeps exposures at or faster than 1/[slowestPerSecond] s
     * ([AeFrameRate]); nothing when there is no limit or the camera lists no fitting range.
     */
    private fun applySlowestShutter(builder: CaptureRequestOptions.Builder, target: Camera, slowestPerSecond: Int, fpsCap: Int?) {
        if (slowestPerSecond <= 0) return
        val ranges = Camera2CameraInfo.from(target.cameraInfo)
            .getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES) ?: return
        val (lower, upper) = com.presetcam.domain.AeFrameRate.forSlowestShutter(slowestPerSecond, ranges.map { it.lower to it.upper }, fpsCap) ?: return
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, android.util.Range(lower, upper))
        diagnostics.event(TAG, "Slowest shutter 1/$slowestPerSecond s: auto exposure frame rate $lower-$upper fps")
    }

    private fun applyAntiBanding(builder: CaptureRequestOptions.Builder, target: Camera, setting: AntiBanding) {
        val modes = Camera2CameraInfo.from(target.cameraInfo)
            .getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES) ?: return
        val mode = when (setting) {
            AntiBanding.AUTO -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_AUTO
            AntiBanding.HZ_50 -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_50HZ
            AntiBanding.HZ_60 -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_60HZ
            AntiBanding.OFF -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_OFF
        }
        if (mode in modes) builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_ANTIBANDING_MODE, mode)
    }

    /**
     * RAW sessions ask the HAL for its lens shading map, so DngCreator writes it into the DNG as an
     * OpcodeList2 GainMap. RAW_SENSOR pixels are not shading corrected: without the map the corners
     * develop up to about 1.5 stops dark and colour-shifted in PresetCam's developer, Lightroom and
     * the gallery alike. The map is a small statistics buffer, so it is only asked for with RAW.
     */
    private fun applyLensShadingMap(builder: CaptureRequestOptions.Builder, target: Camera) {
        val modes = Camera2CameraInfo.from(target.cameraInfo)
            .getCameraCharacteristic(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_LENS_SHADING_MAP_MODES) ?: return
        if (CaptureRequest.STATISTICS_LENS_SHADING_MAP_MODE_ON in modes) {
            builder.setCaptureRequestOption(CaptureRequest.STATISTICS_LENS_SHADING_MAP_MODE, CaptureRequest.STATISTICS_LENS_SHADING_MAP_MODE_ON)
        }
    }

    /** Camera Assistant processing controls, each only when the HAL lists the mode. */
    private fun applyProcessing(
        builder: CaptureRequestOptions.Builder,
        target: Camera,
        assistant: AssistantSettings,
        preset: CameraPreset,
        hlgVideo: Boolean,
        beforeView: Boolean,
    ) {
        val c2 = Camera2CameraInfo.from(target.cameraInfo)
        val edgeModes = c2.getCameraCharacteristic(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES) ?: IntArray(0)
        val edge = when (assistant.sharpening) {
            Sharpening.OFF -> CaptureRequest.EDGE_MODE_OFF
            Sharpening.LIGHT -> CaptureRequest.EDGE_MODE_FAST
            Sharpening.FULL -> CaptureRequest.EDGE_MODE_HIGH_QUALITY
        }
        if (edge in edgeModes) builder.setCaptureRequestOption(CaptureRequest.EDGE_MODE, edge)

        val nrModes = c2.getCameraCharacteristic(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES) ?: IntArray(0)
        val nr = when (assistant.noiseReduction) {
            NoiseReduction.ADAPTIVE -> null
            NoiseReduction.MINIMAL -> CaptureRequest.NOISE_REDUCTION_MODE_MINIMAL
            NoiseReduction.FAST -> CaptureRequest.NOISE_REDUCTION_MODE_FAST
            NoiseReduction.HIGH_QUALITY -> CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY
        }
        if (nr != null) {
            adaptiveDetail = null
            if (nr in nrModes) builder.setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, nr)
        } else {
            // ADAPTIVE: start from the current band; the capture callback moves it with the live ISO.
            val previous = adaptiveDetail
            val tuner = previous?.takeIf { it.camera === target }?.tuner ?: DetailTuner()
            val state = AdaptiveDetail(target, assistant.sharpening, nrModes.toSet(), edgeModes.toSet(), tuner)
            val modes = DetailTuner.modesFor(tuner.band, facesInFrame = false, assistant.sharpening, state.nrModes, state.edgeModes)
            modes.noiseReduction?.let { builder.setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, it) }
            modes.edge?.let { builder.setCaptureRequestOption(CaptureRequest.EDGE_MODE, it) }
            state.applied = modes
            adaptiveDetail = state
        }
        // Face statistics feed adaptive detail and Smart Auto; SIMPLE mode costs nothing extra in the ISP.
        val faceModes = c2.getCameraCharacteristic(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES) ?: IntArray(0)
        if (CaptureRequest.STATISTICS_FACE_DETECT_MODE_SIMPLE in faceModes) {
            builder.setCaptureRequestOption(CaptureRequest.STATISTICS_FACE_DETECT_MODE, CaptureRequest.STATISTICS_FACE_DETECT_MODE_SIMPLE)
        }

        applyTone(builder, c2, preset, hlgVideo || beforeView)
    }

    /**
     * The phone's own high-quality tone map stays on for every look: it carries Samsung's local
     * contrast, face exposure and highlight handling. A look's tone runs on the GPU on top of it
     * (see LookCurves.relative). Replacing it with a fixed curve flattened faces and blew whites.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun applyTone(builder: CaptureRequestOptions.Builder, c2: Camera2CameraInfo, preset: CameraPreset, vendorCurve: Boolean) {
        val toneModes = c2.getCameraCharacteristic(CameraCharacteristics.TONEMAP_AVAILABLE_TONE_MAP_MODES) ?: IntArray(0)
        if (CaptureRequest.TONEMAP_MODE_HIGH_QUALITY in toneModes) {
            builder.setCaptureRequestOption(CaptureRequest.TONEMAP_MODE, CaptureRequest.TONEMAP_MODE_HIGH_QUALITY)
        }
    }

    /**
     * Face-priority 3A for people presets and the HAL's high-quality distortion correction, each
     * only when the camera lists it. Face priority needs auto exposure.
     */
    private fun applyOptics(builder: CaptureRequestOptions.Builder, target: Camera, preset: CameraPreset, autoExposure: Boolean) {
        val c2 = Camera2CameraInfo.from(target.cameraInfo)
        val sceneModes = c2.getCameraCharacteristic(CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES) ?: IntArray(0)
        if (autoExposure && preset.subject == SubjectHint.PEOPLE && CaptureRequest.CONTROL_SCENE_MODE_FACE_PRIORITY in sceneModes) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_USE_SCENE_MODE)
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_SCENE_MODE, CaptureRequest.CONTROL_SCENE_MODE_FACE_PRIORITY)
        }
        val distortion = c2.getCameraCharacteristic(CameraCharacteristics.DISTORTION_CORRECTION_AVAILABLE_MODES) ?: IntArray(0)
        if (CaptureRequest.DISTORTION_CORRECTION_MODE_HIGH_QUALITY in distortion) {
            builder.setCaptureRequestOption(CaptureRequest.DISTORTION_CORRECTION_MODE, CaptureRequest.DISTORTION_CORRECTION_MODE_HIGH_QUALITY)
        }
    }

    /**
     * Rear: the ISP flash. Front: the screen lights up (FLASH_MODE_SCREEN) when flash is ON and
     * the UI has provided its screen-flash view; AUTO cannot meter for a screen, so it stays off.
     */
    private fun applyFlash(flash: FlashSetting, caps: CameraCapabilities) {
        lastFlash = flash to caps
        val capture = imageCapture ?: return
        if (caps.isFront) {
            val screen = screenFlash
            if (flash == FlashSetting.ON && screen != null) {
                capture.screenFlash = screen
                capture.flashMode = ImageCapture.FLASH_MODE_SCREEN
            } else {
                capture.flashMode = ImageCapture.FLASH_MODE_OFF
            }
            return
        }
        capture.flashMode = when (flash) {
            FlashSetting.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashSetting.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashSetting.ON -> ImageCapture.FLASH_MODE_ON
        }
    }

    /** Extension strength. The vendor's own tone stays: Night and Portrait keep Samsung's processing. */
    private suspend fun applyExtensionControls(target: Camera, preset: CameraPreset, beforeView: Boolean) {
        val session = _active.value ?: return
        val strength = preset.options.extensionStrength
        if (strength != null && session.extensionStrength) {
            guarded("Extension strength") {
                extensionsManager?.getCameraExtensionsControl(target.cameraControl)?.setExtensionStrength(strength)
            }
        }
    }

    /** True when the vendor extension lists TONEMAP_CURVE among its capture request keys (Android 13+). */
    private fun extensionAcceptsToneCurve(facing: LensFacing, extension: ExtensionKind): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val mode = extension.toCamera2Extension() ?: return false
        val info = cameraInfoFor(facing) ?: return false
        return try {
            val manager = appContext.getSystemService(CameraManager::class.java)
            val keys = manager.getCameraExtensionCharacteristics(Camera2CameraInfo.from(info).cameraId).getAvailableCaptureRequestKeys(mode)
            CaptureRequest.TONEMAP_CURVE in keys && CaptureRequest.TONEMAP_MODE in keys
        } catch (e: CameraAccessException) {
            diagnostics.event(TAG, "Extension request keys unreadable", e)
            false
        } catch (e: IllegalArgumentException) {
            diagnostics.event(TAG, "Extension request keys unreadable", e)
            false
        }
    }

    /**
     * Arms the focus enhancer for photo sessions that ask for a specific lens with autofocus.
     * The detector survives re-applies of the same lens so its frame count is not lost.
     */
    private fun watchFocus(plan: ExposurePlan, assistant: AssistantSettings, caps: CameraCapabilities) {
        val preset = plan.preset
        val requested = if (assistant.focusEnhancer && preset.mode == CaptureMode.PHOTO && preset.extension == ExtensionKind.NONE &&
            preset.focus is FocusSetting.Auto && (plan.lens != null || plan.closeUp)
        ) {
            LensMap.lensAt(preset.zoomRatio, caps.lenses)?.takeIf { it.minFocusDiopters > 0f }
        } else {
            null
        }
        if (requested == null) {
            focusWatch = null
            if (_closeUp.value) _closeUp.value = false
            return
        }
        val previous = focusWatch
        val detector = previous?.takeIf { it.requested.id == requested.id && it.closeUpActive == plan.closeUp }?.detector ?: CloseUpDetector()
        focusWatch = FocusWatch(caps.lenses, requested, plan.closeUp, detector)
    }

    /**
     * Sets the exposure lock (AE-L) and the focus lock (AF-L) on their own, like a pro body's
     * buttons. The focus lock holds the distance the lens is at now. Exposure locks only while
     * exposure is automatic, focus only while focus is automatic. Returns what holds afterwards.
     */
    suspend fun setLocks(exposure: Boolean, focus: Boolean): ViewLocks = sessionLock.withLock {
        val heldFocus = _locks.value.focus
        val distance = if (heldFocus) afLockDiopters else lastFocusDiopters
        val wantFocus = focus && afIsAuto && distance != null
        afLockDiopters = if (wantFocus) distance else null
        _locks.value = ViewLocks(exposure = exposure && aeIsAuto, focus = wantFocus)
        val last = lastApply
        if (last != null && camera != null) applyLive(last.plan, last.assistant, last.caps, viewPreset = null)
        diagnostics.event(TAG, "Locks: AE ${_locks.value.exposure}, AF ${_locks.value.focus}${afLockDiopters?.let { " at %.2f D".format(Locale.US, it) }.orEmpty()}")
        _locks.value
    }

    /** Kelvin white balance as manual gains and a colour matrix, or the nearest preset when the camera can't. */
    /**
     * Each sensor has its own colour calibration, so manual Kelvin uses the lens that is streaming
     * (the locked lens, else the one the logical camera reports), and the camera's own otherwise.
     */
    private fun kelvinCalibration(caps: CameraCapabilities): DngColour? {
        val lens = boundKey?.lockedLensId ?: _live3A.value.activeLensId ?: return caps.wbCalibration
        val cached = synchronized(lensCalibrations) { lensCalibrations[lens] }
        val calibration = cached ?: run {
            val read = try {
                appContext.getSystemService(CameraManager::class.java)?.getCameraCharacteristics(lens)?.let { wbCalibrationOf(it) }
            } catch (e: IllegalArgumentException) {
                diagnostics.event(TAG, "No colour calibration for lens $lens", e)
                null
            } catch (e: android.hardware.camera2.CameraAccessException) {
                diagnostics.event(TAG, "No colour calibration for lens $lens", e)
                null
            }
            LensCalibration(read).also { synchronized(lensCalibrations) { lensCalibrations[lens] = it } }
        }
        return calibration.colour ?: caps.wbCalibration
    }

    /**
     * The physical sensor a capture comes from: the locked lens, else the one the logical camera
     * reports streaming. CameraX describes every DNG with the logical camera's sensor, so a DNG from
     * another lens gets that lens's own layout and calibration written in ([DngLensFix], IQ1).
     */
    private fun streamingLensId(): String? = boundKey?.lockedLensId ?: _live3A.value.activeLensId

    private val dngLensFix by lazy { DngLensFix(appContext, diagnostics) }

    /** What [dngLensFix] found on each DNG saved since the last [takeDngChecks] (the self-test reads it). */
    private val dngChecks = java.util.concurrent.ConcurrentLinkedQueue<com.presetcam.domain.selftest.DngCheck>()

    /** The DNG checks since the last call, oldest first; the queue is emptied. */
    fun takeDngChecks(): List<com.presetcam.domain.selftest.DngCheck> = generateSequence { dngChecks.poll() }.toList()

    /** One lens's colour calibration, read once; [colour] null = the lens has none. */
    private class LensCalibration(val colour: DngColour?)

    /** Colour calibration per physical lens id. */
    private val lensCalibrations = HashMap<String, LensCalibration>()

    private fun applyKelvin(builder: CaptureRequestOptions.Builder, wb: WhiteBalance.Kelvin, caps: CameraCapabilities) {
        val solution = kelvinCalibration(caps)?.let { ManualWhiteBalance.solve(it, wb.kelvin, wb.tint) }
        if (solution == null) {
            val near = ManualWhiteBalance.nearestPreset(wb.kelvin, caps.awbPresets)
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, near?.toAwbMode() ?: CaptureRequest.CONTROL_AWB_MODE_AUTO)
            return
        }
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_OFF)
        builder.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_MODE, CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX)
        builder.setCaptureRequestOption(
            CaptureRequest.COLOR_CORRECTION_GAINS,
            RggbChannelVector(solution.red, solution.green, solution.green, solution.blue),
        )
        builder.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_TRANSFORM, solution.transform.toColorSpaceTransform())
        if (lastAppliedWb != wb) diagnostics.event(TAG, "White balance ${ManualWhiteBalance.label(wb)}: $solution")
    }

    /**
     * Centre-weighted or spot metering: one auto-exposure region in the middle of the frame being
     * shown, worked out from the zoom so Spot stays a small patch at any zoom. Matrix leaves the
     * camera's own metering alone. The smart camera's tracked region still wins when it is active.
     */
    private fun applyMeteringMode(builder: CaptureRequestOptions.Builder, boundCamera: Camera, mode: MeteringMode, zoom: Float) {
        if (mode == MeteringMode.MATRIX) return
        val c2 = Camera2CameraInfo.from(boundCamera.cameraInfo)
        val maxRegions = c2.getCameraCharacteristic(CameraCharacteristics.CONTROL_MAX_REGIONS_AE) ?: 0
        val array = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: return
        if (maxRegions < 1) return
        val z = zoom.coerceAtLeast(1f)
        val w = (array.width() / z).roundToInt()
        val h = (array.height() / z).roundToInt()
        val left = (array.width() - w) / 2
        val top = (array.height() - h) / 2
        val region = MeteringZones.regionFor(mode, SensorRect(left, top, left + w, top + h)) ?: return
        builder.setCaptureRequestOption(
            CaptureRequest.CONTROL_AE_REGIONS,
            arrayOf(MeteringRectangle(region.left, region.top, region.width, region.height, MeteringRectangle.METERING_WEIGHT_MAX)),
        )
    }

    /** The user's exposure and focus locks, put back into every request the session sends. */
    private fun applyViewLocks(builder: CaptureRequestOptions.Builder, autoExposure: Boolean) {
        if (_locks.value.exposure && autoExposure) builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
        val distance = afLockDiopters
        if (distance != null && afIsAuto) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, distance)
        }
    }

    /** Forgets the close-up state, e.g. when another preset is chosen. */
    fun resetFocusEnhancer() {
        focusWatch?.detector?.reset()
        _closeUp.value = false
    }

    /**
     * Tap to focus and meter. Ignored while focus is manual (the lens is driven directly then).
     * With [hold] the point is kept until the user lets go (the long-press exposure and focus lock).
     * A Centre or Spot metering preset keeps its own exposure zone, so the tap only focuses.
     */
    suspend fun focusAt(point: MeteringPoint, hold: Boolean = false): Boolean = sessionLock.withLock {
        val target = camera ?: return@withLock false
        val ownZone = lastApply?.plan?.preset?.exposure?.metering?.let { it != MeteringMode.MATRIX } == true
        val flags = if (ownZone && !hold) FocusMeteringAction.FLAG_AF else FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        val action = FocusMeteringAction.Builder(point, flags)
            .apply { if (hold) disableAutoCancel() else setAutoCancelDuration(FOCUS_HOLD_SECONDS, TimeUnit.SECONDS) }
            .build()
        if (!target.cameraInfo.isFocusMeteringSupported(action)) return@withLock false
        var focused = false
        guarded("Focus") { focused = target.cameraControl.startFocusAndMetering(action).await().isFocusSuccessful }
        if (focused) tapFocusUntil = SystemClock.elapsedRealtime() + TimeUnit.SECONDS.toMillis(FOCUS_HOLD_SECONDS)
        focused
    }

    /**
     * Focus-first: runs one autofocus scan on the centre of the frame and waits (up to
     * [FOCUS_FIRST_TIMEOUT_MS]) for the lens to settle before the photo. Skipped when focus is
     * manual, a tap-to-focus lock still holds, or the camera can't meter.
     */
    private suspend fun focusBeforeShot(target: Camera) {
        if (!afIsAuto || afLockDiopters != null || SystemClock.elapsedRealtime() < tapFocusUntil) return
        val point = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(0.5f, 0.5f)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
            .setAutoCancelDuration(FOCUS_HOLD_SECONDS, TimeUnit.SECONDS)
            .build()
        if (!target.cameraInfo.isFocusMeteringSupported(action)) return
        val started = SystemClock.elapsedRealtime()
        var locked: Boolean? = null
        guarded("Focus first") {
            locked = withTimeoutOrNull(FOCUS_FIRST_TIMEOUT_MS) {
                target.cameraControl.startFocusAndMetering(action).await().isFocusSuccessful
            }
        }
        val waited = SystemClock.elapsedRealtime() - started
        _perf.update { it.copy(focusWaitMs = waited) }
        diagnostics.event(TAG, "Focus first: ${when (locked) { true -> "locked"; false -> "not locked"; null -> "timed out" }} in $waited ms")
    }

    /**
     * Forgets the smart camera's override (the session it was set on is gone or can't take it).
     * A [newSession] always bumps the epoch, so the smart camera also re-reads the camera's facts.
     */
    private fun dropMetering(newSession: Boolean = false) {
        meteringAllowed = false
        liveOptions = null
        if (meteringOverride != null || newSession) {
            meteringOverride = null
            _meteringEpoch.update { it + 1 }
        }
    }

    /** Aspect ratio (long side over short) of the preview buffer, for mapping viewfinder points. */
    fun previewBufferAspect(): Float? {
        val size = previewUseCase?.resolutionInfo?.resolution ?: return null
        if (size.width <= 0 || size.height <= 0) return null
        return maxOf(size.width, size.height).toFloat() / minOf(size.width, size.height)
    }

    /** Metering limits and lens geometry of the bound camera, or null when none is bound. */
    /** The cheapest face detection mode the camera offers (SIMPLE gives boxes and scores), or null. */
    private fun faceDetectMode(target: Camera): Int? {
        val modes = Camera2CameraInfo.from(target.cameraInfo)
            .getCameraCharacteristic(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES) ?: return null
        return when {
            CaptureRequest.STATISTICS_FACE_DETECT_MODE_SIMPLE in modes -> CaptureRequest.STATISTICS_FACE_DETECT_MODE_SIMPLE
            CaptureRequest.STATISTICS_FACE_DETECT_MODE_FULL in modes -> CaptureRequest.STATISTICS_FACE_DETECT_MODE_FULL
            else -> null
        }
    }

    fun smartMeteringCaps(): SmartMeteringCaps? {
        val info = camera?.cameraInfo ?: return null
        val c2 = Camera2CameraInfo.from(info)
        val array = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: return null
        val sensor = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val focal = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 0f
        val calibration = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION)
        val sceneModes = c2.getCameraCharacteristic(CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES) ?: IntArray(0)
        val sensorWidth = sensor?.width ?: 0f
        return SmartMeteringCaps(
            activeArray = SensorRect(0, 0, array.width(), array.height()),
            maxAfRegions = c2.getCameraCharacteristic(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0,
            maxAeRegions = c2.getCameraCharacteristic(CameraCharacteristics.CONTROL_MAX_REGIONS_AE) ?: 0,
            facePriority = CaptureRequest.CONTROL_SCENE_MODE_FACE_PRIORITY in sceneModes,
            lens = LensGeometry(
                activeWidth = array.width(),
                sensorWidthMm = sensorWidth,
                focalMm = focal,
                equivalentFocalMm = (if (sensor != null && focal > 0f) equivalentFocal(focal, sensor) else null) ?: DEFAULT_EQUIVALENT_FOCAL_MM,
                focusCalibrated = calibration != null &&
                    calibration != CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED,
                minFocusDiopters = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f,
            ),
        )
    }

    /**
     * Steers focus and exposure to [override] (null hands them back to the camera). [epoch] must
     * still be [meteringEpoch]'s value, so an update computed for a session that has since
     * changed is refused. With [waitForLock] false the call gives up at once when another camera
     * call is running (tracking just tries again with the next frame). Returns true when applied.
     */
    suspend fun setMeteringOverride(override: MeteringOverride?, epoch: Int, waitForLock: Boolean): Boolean {
        if (waitForLock) sessionLock.lock() else if (!sessionLock.tryLock()) return false
        try {
            if (epoch != _meteringEpoch.value) return false
            val target = camera ?: return false
            if (override != null && !meteringAllowed) return false
            val control = Camera2CameraControl.from(target.cameraControl)
            var applied = false
            guarded("Smart metering") {
                if (override == null) {
                    val base = liveOptions
                    if (base != null) control.setCaptureRequestOptions(base).await() else control.clearCaptureRequestOptions().await()
                } else {
                    // A tap focus still holding its lock would fight the regions.
                    if (meteringOverride == null) target.cameraControl.cancelFocusAndMetering().await()
                    control.addCaptureRequestOptions(meteringOptions(override)).await()
                }
                applied = true
            }
            if (applied) meteringOverride = override
            return applied
        } finally {
            sessionLock.unlock()
        }
    }

    /**
     * Camera2 options for [override]. Every override sets the same keys (mode, AF mode, regions),
     * so adding one over another never leaves a stale value behind.
     */
    private fun meteringOptions(override: MeteringOverride): CaptureRequestOptions {
        val builder = CaptureRequestOptions.Builder()
        val continuous = if (boundKey?.session?.mode == CaptureMode.VIDEO) {
            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
        } else {
            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        }
        fun regions(rects: List<SensorRect>) = rects.map {
            android.hardware.camera2.params.MeteringRectangle(it.left, it.top, it.width, it.height, android.hardware.camera2.params.MeteringRectangle.METERING_WEIGHT_MAX)
        }.toTypedArray()
        when (override) {
            is MeteringOverride.Track -> {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, continuous)
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_REGIONS, regions(listOf(override.region)))
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_REGIONS, regions(listOf(override.region)))
            }
            is MeteringOverride.Group -> {
                if (override.facePriority) {
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_USE_SCENE_MODE)
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_SCENE_MODE, CaptureRequest.CONTROL_SCENE_MODE_FACE_PRIORITY)
                } else {
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                }
                val pin = override.pinDiopters
                if (pin != null) {
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                    builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, pin)
                } else {
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, continuous)
                }
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_REGIONS, regions(listOf(override.afRegion)))
                if (override.aeRegions.isNotEmpty()) {
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_REGIONS, regions(override.aeRegions))
                }
            }
        }
        return builder.build()
    }

    private fun clearOverrides(target: Camera) {
        try {
            Camera2CameraControl.from(target.cameraControl).clearCaptureRequestOptions()
        } catch (e: IllegalStateException) {
            diagnostics.event(TAG, "Could not clear Camera2 overrides", e)
        }
    }

    /** Runs a CameraX call whose failure must not break the session; cancellation always propagates. */
    /** The preset's own exposure compensation, in thirds, as last applied. */
    @Volatile private var presetEvThirds: Int = 0

    /** Extra compensation from highlight-priority metering (spec B-14), in thirds; 0 or negative. */
    @Volatile private var highlightBiasThirds: Int = 0

    private fun evIndex(state: androidx.camera.core.ExposureState, thirds: Int): Int {
        val step = state.exposureCompensationStep.toFloat()
        return ((thirds / 3f) / step).roundToInt().coerceIn(state.exposureCompensationRange.lower, state.exposureCompensationRange.upper)
    }

    /**
     * Sets the highlight-priority bias (spec B-14) on top of the preset's own compensation.
     * Only meaningful while auto exposure runs; the caller decides when it applies.
     */
    suspend fun setHighlightBias(thirds: Int) {
        if (thirds == highlightBiasThirds) return
        highlightBiasThirds = thirds
        val boundCamera = camera ?: return
        val state = boundCamera.cameraInfo.exposureState
        if (!state.isExposureCompensationSupported) return
        diagnostics.event(TAG, "Highlight priority: ${String.format(Locale.US, "%+.1f", thirds / 3f)} EV")
        guarded("Highlight priority") { boundCamera.cameraControl.setExposureCompensationIndex(evIndex(state, presetEvThirds + thirds)).await() }
    }

    /** The zoom the bound camera reports now, for the self-test's zoom timing. */
    fun boundZoomRatio(): Float? = camera?.cameraInfo?.zoomState?.value?.zoomRatio

    /** The ISO and exposure time of the newest viewfinder frame, read from every frame. */
    fun frameExposure(): ManualExposure? = lastFrameExposure

    /** The lens focus distance (diopters) of the newest viewfinder frame. */
    fun frameFocus(): Float? = lastFocusDiopters

    /** Whether the newest viewfinder frame ran under auto exposure. */
    fun isAutoExposureRunning(): Boolean = aeIsAuto && lastFrameAeOn


    /** Zoom alone on the hold-to-record session (the logical camera), clamped to its range. */
    private suspend fun applyQuickTakeZoom(plan: ExposurePlan, caps: CameraCapabilities) {
        val bound = camera ?: return
        val zoom = (plan.lens?.zoomBase ?: plan.preset.zoomRatio).coerceIn(caps.minZoom, caps.maxZoom)
        val range = bound.cameraInfo.zoomState.value
        val toSet = range?.let { zoom.coerceIn(it.minZoomRatio, it.maxZoomRatio) } ?: zoom
        guarded("Zoom") { bound.cameraControl.setZoomRatio(toSet).await() }
    }

    /**
     * [zoom] once the bound camera's own zoom range allows it. Right after a bind the new camera's
     * zoom state can still hold a default range ([1.0, 8.0] while the ultra-wide's 0.6 was asked: N26),
     * so this waits up to [ZOOM_RANGE_WAIT_MS] for the real range, then clamps to whatever it is.
     */
    private suspend fun zoomWithinRange(target: Camera, zoom: Float): Float {
        val started = SystemClock.elapsedRealtime()
        while (true) {
            val state = target.cameraInfo.zoomState.value
            if (state != null && zoom in state.minZoomRatio..state.maxZoomRatio) return zoom
            if (SystemClock.elapsedRealtime() - started > ZOOM_RANGE_WAIT_MS) {
                val clamped = state?.let { zoom.coerceIn(it.minZoomRatio, it.maxZoomRatio) } ?: zoom
                diagnostics.warn(TAG, "Zoom $zoom outside the camera's range ${state?.minZoomRatio}..${state?.maxZoomRatio} after $ZOOM_RANGE_WAIT_MS ms; using $clamped")
                return clamped
            }
            delay(OPEN_POLL_MS)
        }
    }

    private suspend fun guarded(what: String, block: suspend () -> Unit) {
        runCameraCall(block) { end, e ->
            when (end) {
                CameraCallEnd.DONE -> Unit
                // Superseded by a newer request or the camera closed; the next apply redoes it.
                CameraCallEnd.SUPERSEDED -> diagnostics.event(TAG, "$what superseded: ${e?.message.orEmpty()}")
                CameraCallEnd.DROPPED -> diagnostics.event(TAG, "$what dropped by the camera: ${e?.javaClass?.simpleName}")
                CameraCallEnd.FAILED -> diagnostics.event(TAG, "$what not applied", e)
            }
        }
    }

    /** What a photo carries besides its pixels. */
    data class PhotoTags(
        val presetName: String,
        val location: Location?,
        val mirror: Boolean,
        val shutterSound: Boolean,
        /** Retouch Studio settings for this shot; null = no retouch. */
        val retouch: RetouchSettings? = null,
        /** Save the untouched photo as "<name>_original" before retouching. */
        val keepOriginal: Boolean = true,
        /** PresetCam's own multi-frame merge for this shot (from the plan). */
        val multiFrame: MultiFrame = MultiFrame.OFF,
        /** A tripod allows a longer night stack. */
        val onTripod: Boolean = false,
        /**
         * Ultra HDR is switched on: photos the camera can't save as Ultra HDR itself (merges,
         * telephoto, Smart Auto) get PresetCam's highlight gain map.
         */
        val ultraHdr: Boolean = false,
        /** Wait for autofocus to lock on the centre before the photo (setting "Focus before each photo"). */
        val focusFirst: Boolean = false,
        /** Auto ISO limit for a single photo in auto exposure; 0 = none. */
        val autoIsoMax: Int = 0,
        /** Slowest shutter auto exposure may use for a single photo, in ns; 0 = none. */
        val autoSlowestNanos: Long = 0L,
        /** What the plan promised, compared with the camera's report after the shot (spec B-11). */
        val planned: PlannedCapture? = null,
        /** Hi-Res: the Smart burst is merged by super-resolution onto a finer grid. */
        val hiRes: Boolean = false,
    )

    /**
     * Takes a photo. [onCaptured] runs as soon as the camera has delivered every frame (the moment
     * the next photo can be taken); merging, the look, retouching and tags follow, one photo at a
     * time, and the returned outcome is the finished photo.
     */
    suspend fun takePhoto(format: PhotoFormat, requested: PhotoTags, onCaptured: () -> Unit = {}): CaptureOutcome {
        // The turn at the shutter press holds until the frames are in (see rotationHolds).
        rotationHolds.incrementAndGet()
        val released = java.util.concurrent.atomic.AtomicBoolean(false)
        val release = { if (released.compareAndSet(false, true)) releaseRotationHold() }
        val timed = com.presetcam.diagnostics.recorder.CrashRecorder.current?.captureStarted()
        var outcome: CaptureOutcome? = null
        return try {
            takePhotoHeld(format, requested) { release(); timed?.framesIn(); onCaptured() }.also { outcome = it }
        } finally {
            release()
            timed?.ended(_perf.value, format.name, requested.planned?.manual?.shutterNanos, lastFrameExposure?.shutterNanos, outcome)
        }
    }

    private suspend fun takePhotoHeld(format: PhotoFormat, requested: PhotoTags, onCaptured: () -> Unit): CaptureOutcome {
        val pressedAt = SystemClock.elapsedRealtime()
        // RAW HDR needs the RAW+JPEG session; a session that bound without RAW takes a Smart merge instead.
        val tags = if (requested.multiFrame == MultiFrame.RAW_FUSION && format != PhotoFormat.RAW_JPEG) {
            requested.copy(multiFrame = MultiFrame.SMART)
        } else {
            requested
        }
        // 35 mm-equivalent focal length of the 1x lens, for the read-back's zoom check.
        var oneXEquivalentMm: Float? = null
        if (!tags.focusFirst) _perf.update { it.copy(focusWaitMs = null) }
        var filter: GradeParams? = null
        var finishing = FinishSettings.NONE
        // A picked photo size the session could only bind larger: the photo is scaled down to it (R8).
        var downscale: Float? = null
        var burst: List<StackProcessor.Shot>? = null
        var fusion: RawFusionBurst? = null
        var keptRaw: android.net.Uri? = null
        var hold: Pair<Int?, Boolean>? = null
        var rawFrames: List<java.io.File> = emptyList()
        val stamp = timestamp()
        // Wait for the camera before taking the session lock too, so a configuration the camera
        // refused can be replaced by one it accepts while the shutter waits (R-073).
        awaitCameraOpen(log = false)
        val captured = sessionLock.withLock {
            val capture = imageCapture ?: return@withLock CaptureOutcome.Failed("Camera is not ready")
            // Right after the app comes back (screen on, unlock) the camera is still reopening; a
            // capture sent then fails with "Camera is closed" and loses a whole night burst.
            val open = awaitCameraOpen()
            // A request sent to a camera that refused its configuration is never answered, and it
            // would hold the session lock, so the rebind that fixes the camera could never run (R-073).
            if (!openWait.sendAfterGiveUp(open, cameraReportsError())) {
                diagnostics.warn(TAG, "Capture not sent: the camera reports an error and is not open")
                return@withLock CaptureOutcome.Failed(CAMERA_RESTARTING)
            }
            if (tags.focusFirst) camera?.let { focusBeforeShot(it) }
            oneXEquivalentMm = lensCache[boundKey?.facing ?: LensFacing.BACK]?.minByOrNull { kotlin.math.abs(it.zoomBase - 1f) }?.equivalentFocalMm
            downscale = PhotoResolutions.downscale(boundKey?.photoSize, _active.value?.photoSize)
            val ultraHdr = boundKey?.ultraHdr == true
            // Photos get the filter when the viewfinder showed it, or when the plan moved the look
            // to the saved photo (Night/Portrait, or Ultra HDR kept with a look).
            // The shader's skin smoothing and face tools only preview the retouch; photos get the real one below.
            filter = activeGrade.copy(skinSmooth = 0f, face = FaceTools.OFF).takeIf { (boundKey?.gpuFilter == true || gradeAfterCapture) && !it.isIdentity }
            // The skin step looks for faces only when the camera saw some at the shutter press.
            finishing = activeFinish.let { it.copy(skinTone = it.skinTone && _live3A.value.faces > 0) }
            val metadata = ImageCapture.Metadata().apply {
                isReversedHorizontal = tags.mirror && boundKey?.facing == LensFacing.FRONT
                tags.location?.let { location = it }
            }
            diagnostics.event(TAG, "Capture $format uhdr=$ultraHdr gpu=${filter != null} mirror=${metadata.isReversedHorizontal}")
            hold = uprightContext()
            shoot(capture, format, tags, metadata, stamp, { burst = it }, { fusion = it }) { uri, frames ->
                keptRaw = uri
                rawFrames = frames
            }
        }
        if (captured !is CaptureOutcome.Saved) return captured
        // The camera's own report at the shutter press: the lens in use and the sensor values.
        val actual = ActualCapture(_live3A.value.activeLensId, lastFrameExposure?.iso, lastFrameExposure?.shutterNanos)
        val capturedAt = SystemClock.elapsedRealtime()
        val kind = fusion?.let { "RAW HDR ${it.dngs.size} frames" } ?: burst?.let { "${tags.multiFrame} ${it.size} frames" } ?: format.name
        _perf.update {
            it.copy(framesCapturedMs = capturedAt - pressedAt, lastCaptureKind = kind, lastFrames = fusion?.dngs?.size ?: burst?.size ?: 1)
        }
        onCaptured()
        // An earlier photo is still finishing: clear "Hold still" until this one's merge starts.
        if ((burst != null || fusion != null) && processingLock.isLocked) _stackProgress.value = null
        // Finishing runs outside the session lock, one photo at a time so two merges never share memory.
        // The stage timings are cleared and read under the lock, so each photo's line has its own numbers.
        return processingLock.withLock {
            _perf.update { it.copy(processingMs = null, mergeMs = null, saveMs = null, lookMs = null) }
            // RAW HDR develops its burst into the photo first; the look and tags then follow as for any photo.
            // The developer sharpened it already, and its size is the RAW's, so no detail pass or downscale.
            val developed = fusion?.let { developRawFusion(it, tags, stamp) } ?: captured
            if (developed !is CaptureOutcome.Saved) return@withLock developed
            val finished = if (fusion != null) {
                finish(developed, null, null, emptyList(), filter, finishing.copy(detail = 0f), tags, stamp, null)
            } else {
                finish(captured, burst, keptRaw, rawFrames, filter, finishing, tags, stamp, downscale.takeIf { burst == null }, hold)
            }
            val processing = SystemClock.elapsedRealtime() - capturedAt
            val stats = _perf.updateAndGet { it.copy(processingMs = processing) }
            val stages = listOfNotNull(
                stats.focusWaitMs?.takeIf { tags.focusFirst }?.let { "focus wait $it ms" },
                stats.mergeMs?.let { "merge $it ms" },
                stats.saveMs?.let { "save $it ms" },
                stats.lookMs?.let { "look $it ms" },
            )
            val detail = if (stages.isEmpty()) "" else " (${stages.joinToString(", ")})"
            diagnostics.event(TAG, "Photo $kind: frames in ${capturedAt - pressedAt} ms, finished in $processing ms$detail")
            val warning = tags.planned?.let { recordReadback(it, actual, finished, oneXEquivalentMm) }
            if (warning != null && finished is CaptureOutcome.Saved) {
                finished.copy(note = listOfNotNull(finished.note, warning).joinToString(". "))
            } else {
                finished
            }
        }
    }

    /**
     * Spec B-11: logs where the camera did not do what the plan said, and writes the plan, the
     * reported values and the differences into each plain JPEG as XMP. Files that already carry
     * XMP (Ultra HDR, motion photos) are left untouched; their read-back is in the log only.
     */
    /**
     * Also measures the saved photo itself: its framing (35 mm-equivalent focal length against the 1x
     * lens's [oneXEquivalentMm], R24) and whether it carries a gain map (R7). Returns the difference to
     * show on screen, or null when the photo is as planned.
     */
    private suspend fun recordReadback(planned: PlannedCapture, atShutter: ActualCapture, outcome: CaptureOutcome, oneXEquivalentMm: Float?): String? {
        val saved = outcome as? CaptureOutcome.Saved ?: return null
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val resolver = appContext.contentResolver
            val jpegs = saved.uris.filter { resolver.getType(it) == MIME_JPEG }
            val contents = jpegs.associateWith { uri -> readOrNull(uri) }
            // The last JPEG is the photo itself (a merge's result follows any kept frames).
            val photo = jpegs.lastOrNull()?.let { contents[it] }
            val actual = atShutter.copy(
                effectiveZoom = photo?.let { effectiveZoom(it, oneXEquivalentMm) },
                gainMap = photo?.let { com.presetcam.domain.hdr.GainMapDetector.present(it) },
            )
            val differences = CaptureReadback.differences(planned, actual)
            diagnostics.event(
                TAG,
                "Read-back ${planned.presetName}: ${differences.joinToString("; ").ifEmpty { "as planned" }}" +
                    " (zoom ${actual.effectiveZoom?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "?"}x of ${planned.zoom}x, " +
                    "gain map ${actual.gainMap ?: "?"} uhdr planned ${planned.ultraHdr})",
            )
            val xmp = CaptureReadback.xmp(planned, actual, differences)
            jpegs.forEach { uri ->
                try {
                    val bytes = contents[uri] ?: return@forEach
                    // Merged into the XMP an Ultra HDR or motion photo already has, so its gain
                    // map or video stays found and the capture record is still written.
                    val tagged = JpegXmp.merge(bytes, xmp)
                    if (tagged.contentEquals(bytes)) return@forEach
                    com.presetcam.processing.SafeRewrite.write(appContext, uri, tagged)
                } catch (e: java.io.IOException) {
                    diagnostics.warn(TAG, "Read-back not written to $uri: ${e.message.orEmpty()}")
                } catch (e: SecurityException) {
                    diagnostics.warn(TAG, "Read-back not written to $uri: ${e.message.orEmpty()}")
                } catch (e: IllegalArgumentException) {
                    diagnostics.warn(TAG, "Read-back not written to $uri: ${e.message.orEmpty()}")
                }
            }
            CaptureReadback.visibleWarning(planned, actual)
        }
    }

    private fun readOrNull(uri: android.net.Uri): ByteArray? = try {
        appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } catch (e: java.io.IOException) {
        diagnostics.warn(TAG, "Read-back could not read $uri: ${e.message.orEmpty()}")
        null
    } catch (e: SecurityException) {
        diagnostics.warn(TAG, "Read-back could not read $uri: ${e.message.orEmpty()}")
        null
    }

    /**
     * The saved JPEG's zoom against the 1x lens: EXIF 35 mm-equivalent focal length (times any digital
     * zoom). Null (unknown) when either focal length is not one a phone camera can have: a camera
     * that reports a wrong sensor size (the emulator gives a 1x lens of 0.01 mm) must not turn into
     * a "framed at 2000x" warning on screen.
     */
    private fun effectiveZoom(jpeg: ByteArray, oneXEquivalentMm: Float?): Float? {
        val base = oneXEquivalentMm?.takeIf { it in PLAUSIBLE_ONE_X_MM } ?: return null
        return try {
            val exif = ExifInterface(java.io.ByteArrayInputStream(jpeg))
            val equivalent = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0)
            if (equivalent.toFloat() !in PLAUSIBLE_EQUIVALENT_MM) return null
            val digital = exif.getAttributeDouble(ExifInterface.TAG_DIGITAL_ZOOM_RATIO, 1.0).takeIf { it in 1.0..MAX_DIGITAL_ZOOM } ?: 1.0
            (equivalent * digital / base).toFloat()
        } catch (e: java.io.IOException) {
            null
        }
    }

    /** The capture itself, inside the session lock; burst frames and a kept DNG go to [onBurst] / [onRaw]. */
    private suspend fun shoot(
        capture: ImageCapture,
        format: PhotoFormat,
        tags: PhotoTags,
        metadata: ImageCapture.Metadata,
        stamp: String,
        onBurst: (List<StackProcessor.Shot>) -> Unit,
        onFusion: (RawFusionBurst) -> Unit,
        onRaw: (android.net.Uri?, List<java.io.File>) -> Unit,
    ): CaptureOutcome {
        // CameraX plays the sound itself where the law requires it; otherwise it follows the setting.
        playSound(CameraSound.PHOTO, tags.shutterSound)
        if (tags.multiFrame.savesEachFrame) return captureAeb(capture, tags.multiFrame, format, metadata, stamp)
        if (tags.multiFrame != MultiFrame.OFF && format == PhotoFormat.JPEG) {
            val shots = captureBurst(capture, tags.multiFrame, tags.onTripod)
            if (shots.isEmpty()) return CaptureOutcome.Failed("The burst could not be captured")
            onBurst(shots)
            return CaptureOutcome.Saved(emptyList())
        }
        if (tags.multiFrame == MultiFrame.RAW_FUSION && format == PhotoFormat.RAW_JPEG) {
            val raw = captureRawFusion(capture, tags.multiFrame.frames(tags.onTripod), metadata)
                ?: return CaptureOutcome.Failed("The RAW burst could not be captured")
            onFusion(raw)
            return CaptureOutcome.Saved(emptyList())
        }
        if (tags.multiFrame != MultiFrame.OFF && ExposurePlanner.rawStackAllowed(tags.multiFrame, format)) {
            val raw = captureRawBurst(capture, tags.multiFrame, tags.onTripod, photoOptions("PC_$stamp", MIME_DNG, metadata))
                ?: return CaptureOutcome.Failed("The burst could not be captured")
            onBurst(raw.shots)
            onRaw(raw.dng, raw.extraDngs)
            return CaptureOutcome.Saved(emptyList())
        }
        val limited = if (tags.multiFrame == MultiFrame.OFF) autoIsoLimited(tags) else null
        if (limited != null) {
            val (exposure, darker) = limited
            var outcome: CaptureOutcome = CaptureOutcome.Failed("The photo could not be captured")
            withRequestOverrides { control ->
                setExposure(control, exposure)
                // The exposure is set by hand for this shot: guard against a capture stuck waiting for 3A.
                outcome = saveFormat(capture, format, metadata, stamp, stillWatchdogMs(exposure.shutterNanos))
            }
            val saved = outcome
            return if (saved is CaptureOutcome.Saved && darker >= AUTO_ISO_NOTE_STOPS) {
                saved.copy(note = saved.note ?: "Auto ISO limit: ${String.format(Locale.US, "%.1f", darker)} stops darker than metered")
            } else {
                saved
            }
        }
        return saveFormat(capture, format, metadata, stamp, tags.planned?.manual?.let { stillWatchdogMs(it.shutterNanos) })
    }

    /**
     * How long a still with auto exposure off may take before it is abandoned: [STILL_WATCHDOG_MS]
     * on top of twice the exposure. Long enough for any real exposure, short enough that a capture
     * stuck waiting for 3A does not finish a minute later with other settings (R4a).
     */
    private fun stillWatchdogMs(shutterNanos: Long): Long = STILL_WATCHDOG_MS + 2 * shutterNanos / 1_000_000L

    /**
     * The exposure for a single photo under the Auto ISO limits, with how many stops darker than
     * metered it comes out; null when auto exposure's choice already fits (or exposure is manual).
     */
    private fun autoIsoLimited(tags: PhotoTags): Pair<ManualExposure, Float>? {
        if (!aeIsAuto || (tags.autoIsoMax <= 0 && tags.autoSlowestNanos <= 0L)) return null
        val metered = meteredExposure() ?: return null
        val slowest = if (tags.autoSlowestNanos > 0L) tags.autoSlowestNanos else maxOf(metered.shutterNanos, BracketPlanner.HANDHELD_SLOWEST_NANOS)
        val limits = exposureLimits(slowest) ?: return null
        val exposure = BracketPlanner.limitAutoIso(metered, tags.autoIsoMax.takeIf { it > 0 }, limits) ?: return null
        val darker = -exposure.stopsFrom(metered)
        diagnostics.event(TAG, "Auto ISO limit: $metered -> $exposure (${String.format(Locale.US, "%+.2f", -darker)} EV)")
        return exposure to darker
    }

    /** [watchdogMs], when set, abandons a capture that has not finished in time ([withStillWatchdog]). */
    private suspend fun saveFormat(
        capture: ImageCapture,
        format: PhotoFormat,
        metadata: ImageCapture.Metadata,
        stamp: String,
        watchdogMs: Long? = null,
    ): CaptureOutcome = withStillWatchdog(watchdogMs) { late ->
        when (format) {
            PhotoFormat.JPEG -> saveSingle(capture, photoOptions("PC_$stamp", MIME_JPEG, metadata), late)
            PhotoFormat.RAW -> saveSingle(capture, photoOptions("PC_$stamp", MIME_DNG, metadata), late)
            PhotoFormat.RAW_JPEG -> saveRawPlusJpeg(
                capture,
                photoOptions("PC_$stamp", MIME_DNG, metadata),
                photoOptions("PC_$stamp", MIME_JPEG, metadata),
                late,
            )
        }
    }

    /**
     * Runs a still capture with a watchdog: when it has not finished after [watchdogMs], it is logged
     * and abandoned, the user is told, and a file the camera still saves afterwards (with whatever
     * settings it ended up with) is deleted instead of being kept as if it were the planned photo.
     */
    private suspend fun withStillWatchdog(
        watchdogMs: Long?,
        capture: suspend (onLate: (List<android.net.Uri>) -> Unit) -> CaptureOutcome,
    ): CaptureOutcome {
        if (watchdogMs == null) return capture { }
        val late: (List<android.net.Uri>) -> Unit = { uris ->
            diagnostics.warn(TAG, "Abandoned capture finished late; deleting ${uris.size} file(s) saved with other settings")
            uris.forEach { uri ->
                try {
                    appContext.contentResolver.delete(uri, null, null)
                } catch (e: SecurityException) {
                    diagnostics.warn(TAG, "Late capture $uri not deleted: ${e.message.orEmpty()}")
                }
            }
        }
        return kotlinx.coroutines.withTimeoutOrNull(watchdogMs) { capture(late) } ?: run {
            diagnostics.error(TAG, "Still capture stuck for $watchdogMs ms (auto exposure off, waiting for 3A); abandoned")
            CaptureOutcome.Failed("The camera did not take the photo with these exposure settings. Try again")
        }
    }

    /** Merge, look, retouch and tags of a captured photo. */
    private suspend fun finish(
        captured: CaptureOutcome.Saved,
        burst: List<StackProcessor.Shot>?,
        keptRaw: android.net.Uri?,
        rawFrames: List<java.io.File>,
        filter: GradeParams?,
        finishing: FinishSettings,
        tags: PhotoTags,
        stamp: String,
        downscale: Float? = null,
        hold: Pair<Int?, Boolean>? = null,
    ): CaptureOutcome {
        // A RAW night stack merges its DNGs into the kept one first, so the gallery's DNG is the clean one.
        val raw = if (keptRaw != null) {
            mergeRawFrames(keptRaw, rawFrames)
        } else {
            discardRawFrames(rawFrames)
            null
        }
        val rawNote = raw?.note
        // A RAW night stack's JPEG is that merged RAW developed at full size (IQ4); the JPEG frames
        // are merged only when it can't be.
        val developedNight = raw?.takeMerged()?.let { rawMerge ->
            if (burst != null && RawNightRender.fromMergedRaw(tags.multiFrame, merged = true)) developRawNight(rawMerge, burst, tags, stamp) else null
        }
        // The merge runs outside the session lock: the viewfinder keeps running while frames merge.
        val merged = developedNight ?: burst?.let { shots ->
            mergeBurst(shots, tags, stamp) ?: return keptRaw?.let { CaptureOutcome.Saved(listOf(it), "The merge failed, so only the RAW was saved") }
                ?: CaptureOutcome.Failed("The merged photo could not be saved")
        }
        // A RAW night stack keeps its merged DNG next to the merged JPEG.
        val outcome = merged?.let { saved ->
            keptRaw?.let { saved.copy(uris = listOf(it) + saved.uris, note = saved.note ?: rawNote) } ?: saved
        } ?: captured
        val jpegs = outcome.uris.filter { appContext.contentResolver.getType(it) == MIME_JPEG }
        // Single photos the camera saved without Ultra HDR (telephoto, Smart Auto) get the gain map
        // here, from the photo as captured, so the look keeps it. Vendor modes (Night, Portrait)
        // stay as the phone made them.
        val addGainmap = tags.ultraHdr && burst == null && boundKey?.ultraHdr != true && boundKey?.session?.extension == ExtensionKind.NONE
        val applied = filter
        val retouch = tags.retouch?.takeIf { !it.isNoOp }
        // A merge already sharpened to its frame count, so merged photos only get the colour steps.
        val finish = if (burst != null) finishing.copy(detail = 0f) else finishing
        // Gain map, look, retouch and preset name happen in one read, decode, encode and write per
        // photo, outside the session lock so the viewfinder keeps responding.
        val lookStarted = SystemClock.elapsedRealtime()
        val notes = jpegs.mapNotNull { uri ->
            // Merged photos are written upright already; single ones are checked against the hold.
            val upright = if (burst == null && hold != null) uprightFix(uri, hold) else null
            if (applied == null && retouch == null && !addGainmap && !finish.worthAPass && downscale == null && upright == null) {
                tagPreset(uri, tags.presetName)
                return@mapNotNull null
            }
            val save: (suspend (ByteArray) -> Unit)? = if (retouch != null && tags.keepOriginal) {
                { bytes -> saveOriginalCopy(uri, bytes) }
            } else {
                null
            }
            val filterStarted = SystemClock.elapsedRealtime()
            when (val result = photoFilter.apply(uri, applied, retouch, save, addGainmap = addGainmap, presetName = tags.presetName, finish = finish, downscale = downscale, upright = upright)) {
                is PhotoFilter.Result.Processed -> {
                    diagnostics.event(
                        TAG,
                        "Photo processed $uri retouch=${retouch != null} gpu=${applied != null} gainmap=$addGainmap finish=$finish " +
                            "in ${SystemClock.elapsedRealtime() - filterStarted} ms",
                    )
                    if (!result.rewritten) tagPreset(uri, tags.presetName)
                    result.note
                }
                is PhotoFilter.Result.Skipped -> {
                    diagnostics.warn(TAG, "Photo processing skipped for $uri: ${result.reason}")
                    if (addGainmap && UltraHdr.addIfMissing(appContext, uri, diagnostics)) diagnostics.event(TAG, "Ultra HDR gain map added to $uri")
                    tagPreset(uri, tags.presetName)
                    if (applied == null && retouch == null) null else "Saved unprocessed: ${result.reason}"
                }
            }
        }
        if (applied != null || retouch != null || addGainmap || finish.worthAPass || downscale != null) _perf.update { it.copy(lookMs = SystemClock.elapsedRealtime() - lookStarted) }
        // The capture's own note (a merge that fell back to one frame for lack of memory, heavy
        // movement) must stay visible next to a processing note such as "no face found".
        val note = listOfNotNull(outcome.note, notes.firstOrNull()).distinct().joinToString(". ").ifEmpty { null }
        return outcome.copy(note = note)
    }

    /** Writes the preset name into the JPEG's EXIF (image description and user comment). */
    /**
     * The EXIF orientation a single photo's pixels really need when its own tag is wrong for how the
     * phone was held ([hold], from [uprightContext]); null when the tag is right. Mirrored front
     * photos keep their flip tags.
     */
    private suspend fun uprightFix(uri: android.net.Uri, hold: Pair<Int?, Boolean>): Int? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val resolver = appContext.contentResolver
            val orientation = resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: return@withContext null
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_NORMAL, ExifInterface.ORIENTATION_UNDEFINED -> 0
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> return@withContext null
            }
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
            val trusted = trustedRotation(degrees, bounds.outWidth, bounds.outHeight, hold.first, hold.second)
            if (trusted == degrees) null else com.presetcam.processing.Upright.orientationOf(trusted)
        } catch (e: java.io.IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    private suspend fun tagPreset(uri: android.net.Uri, presetName: String) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                appContext.contentResolver.openFileDescriptor(uri, "rw")?.use { fd ->
                    val exif = ExifInterface(fd.fileDescriptor)
                    exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, "Lumora preset: $presetName")
                    exif.setAttribute(ExifInterface.TAG_USER_COMMENT, "Lumora preset: $presetName")
                    exif.setAttribute(ExifInterface.TAG_SOFTWARE, "Lumora")
                    exif.saveAttributes()
                }
            } catch (e: java.io.IOException) {
                diagnostics.warn(TAG, "Preset name not written to $uri: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                diagnostics.warn(TAG, "Preset name not written to $uri: ${e.message.orEmpty()}")
            } catch (e: IllegalArgumentException) {
                diagnostics.warn(TAG, "Preset name not written to $uri: ${e.message.orEmpty()}")
            }
        }
    }

    private val stackProcessor: StackProcessor by lazy { StackProcessor(appContext, diagnostics) }
    private val burstExecutor: Executor by lazy { java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "PresetCamBurst") } }
    private val _stackProgress = MutableStateFlow<String?>(null)

    /** What the multi-frame capture is doing ("Hold still 3/8", "Merging 5/8"), or null. */
    val stackProgress: StateFlow<String?> = _stackProgress.asStateFlow()

    private val _mergePreview = MutableStateFlow<Bitmap?>(null)

    /**
     * A small picture of the first frame of the merge now running, for the gallery thumbnail, so a
     * Night or Smart photo shows at once (as the stock camera does) instead of a spinner over the
     * last photo. Null when no merge runs.
     */
    val mergePreview: StateFlow<Bitmap?> = _mergePreview.asStateFlow()

    /** Decodes [shot] at about [MERGE_PREVIEW_PX] on its long side, turned upright. */
    private fun previewOf(shot: StackProcessor.Shot): Bitmap? = try {
        val bytes = shot.jpeg
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MERGE_PREVIEW_PX) sample *= 2
        val small = android.graphics.BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
        )
        if (small == null || shot.rotationDegrees % 360 == 0) {
            small
        } else {
            val turn = android.graphics.Matrix().apply { postRotate(shot.rotationDegrees.toFloat()) }
            Bitmap.createBitmap(small, 0, 0, small.width, small.height, turn, true).also { if (it !== small) small.recycle() }
        }
    } catch (e: OutOfMemoryError) {
        null
    } catch (e: java.io.IOException) {
        null
    }

    /**
     * Captures the frames of [mode]. HDR sets each exposure of the bracket by hand from the
     * metered one (no waiting for auto exposure to settle); focus stacks step the lens from near
     * to far; time stacks queue every frame at once and keep them in cache files, so a long
     * stack does not fill the memory. The session's own settings come back afterwards.
     */
    private suspend fun captureBurst(capture: ImageCapture, mode: MultiFrame, onTripod: Boolean): List<StackProcessor.Shot> {
        val shots = mutableListOf<StackProcessor.Shot>()
        try {
            when {
                mode == MultiFrame.HDR -> captureHdrBracket(capture, shots)
                mode == MultiFrame.FOCUS_STACK -> captureFocusSweep(capture, mode.frames(onTripod), shots)
                mode.isTimeStack -> captureTimeStack(capture, mode, onTripod, shots)
                else -> {
                    // Every request is queued at once: the camera starts the next frame as soon as the
                    // sensor is free instead of waiting for each JPEG to come back first. The frames
                    // go to cache files, not the heap: a few queued Night bursts of 12-50 MB JPEGs
                    // each would otherwise crowd out the merge's own buffers.
                    shots += takeQueued(capture, mode.frames(onTripod), 0f, spillDir = stackDir(BURST_CACHE))
                }
            }
            diagnostics.event(TAG, "Burst $mode: ${shots.size} frames")
            return shots
        } finally {
            if (shots.isEmpty()) _stackProgress.value = null
        }
    }

    /** Takes [frames] frames queued at once; frames after the first the camera failed are dropped. */
    private suspend fun takeQueued(capture: ImageCapture, frames: Int, ev: Float, spillDir: java.io.File?): List<StackProcessor.Shot> {
        _stackProgress.value = "Hold still 1/$frames"
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        val results = kotlinx.coroutines.coroutineScope {
            (0 until frames).map { n ->
                async {
                    takeInMemory(capture, ev, measureLag = n == 0, spillTo = spillDir?.let { java.io.File(it, "frame_$n.jpg") }).also {
                        val received = done.incrementAndGet()
                        if (received < frames) _stackProgress.value = "Hold still ${received + 1}/$frames"
                    }
                }
            }.awaitAll()
        }
        val kept = mutableListOf<StackProcessor.Shot>()
        for (shot in results) kept += shot ?: break
        results.drop(kept.size).forEach { it?.discard() }
        return kept
    }

    /** HDR bracket: each exposure set by hand when the sensor allows it, else by exposure compensation. */
    private suspend fun captureHdrBracket(capture: ImageCapture, shots: MutableList<StackProcessor.Shot>) {
        val metered = meteredExposure()
        val limits = exposureLimits(BracketPlanner.HANDHELD_SLOWEST_NANOS)
        if (metered != null && limits != null) {
            val plan = BracketPlanner.plan(metered, MultiFrame.HDR_BRACKET_EV, limits)
            val started = SystemClock.elapsedRealtime()
            withRequestOverrides { control ->
                plan.forEachIndexed { n, frame ->
                    setExposure(control, frame.exposure)
                    _stackProgress.value = "Hold still ${n + 1}/${plan.size}"
                    shots += takeInMemory(capture, frame.ev) ?: return@withRequestOverrides
                }
            }
            diagnostics.event(TAG, "HDR bracket set by hand ${plan.map { it.ev }} from $metered in ${SystemClock.elapsedRealtime() - started} ms")
            return
        }
        val target = camera ?: return
        val exposure = target.cameraInfo.exposureState
        if (!exposure.isExposureCompensationSupported) {
            _stackProgress.value = "Hold still"
            takeInMemory(capture, 0f)?.let { shots += it }
            diagnostics.warn(TAG, "HDR bracket: exposure compensation unsupported, one frame")
            return
        }
        val base = exposure.exposureCompensationIndex
        val step = exposure.exposureCompensationStep.toFloat()
        val range = exposure.exposureCompensationRange
        try {
            MultiFrame.HDR_BRACKET_EV.forEachIndexed { n, ev ->
                val index = (base + (ev / step).roundToInt()).coerceIn(range.lower, range.upper)
                guarded("EV bracket") { target.cameraControl.setExposureCompensationIndex(index).await() }
                _stackProgress.value = "Hold still ${n + 1}/${MultiFrame.HDR_BRACKET_EV.size}"
                shots += takeInMemory(capture, (index - base) * step) ?: return
            }
        } finally {
            guarded("EV restore") { target.cameraControl.setExposureCompensationIndex(base).await() }
        }
    }

    /**
     * Focus stack: the lens steps from the closest useful distance to infinity with exposure and
     * white balance held, so every frame matches but for what is sharp.
     */
    private suspend fun captureFocusSweep(capture: ImageCapture, frames: Int, shots: MutableList<StackProcessor.Shot>) {
        val distances = FocusSweep.distances(lastFocusDiopters, minFocusDiopters, frames)
        if (distances.size < 2) {
            diagnostics.warn(TAG, "Focus stack: the lens has fixed focus, one frame")
            _stackProgress.value = "Hold still"
            takeInMemory(capture, 0f)?.let { shots += it }
            return
        }
        withRequestOverrides { control ->
            val hold = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
                .build()
            guarded("Focus stack hold") { control.addCaptureRequestOptions(hold).await() }
            distances.forEachIndexed { n, diopters ->
                _stackProgress.value = "Hold still ${n + 1}/${distances.size}"
                setFocus(control, diopters)
                shots += takeInMemory(capture, 0f, measureLag = n == 0) ?: return@withRequestOverrides
            }
        }
        diagnostics.event(TAG, "Focus stack swept ${distances.joinToString { "%.2f".format(Locale.US, it) }} D")
    }

    /**
     * Long exposure, light trails and astro. Each frame is made as long as the mode allows
     * without changing the brightness (the ISO drops instead), so moving lights leave unbroken
     * streaks and the stack averages fewer, cleaner frames. Exposure the user set by hand stays.
     */
    private suspend fun captureTimeStack(capture: ImageCapture, mode: MultiFrame, onTripod: Boolean, shots: MutableList<StackProcessor.Shot>) {
        val frames = mode.frames(onTripod)
        val dir = timeStackDir()
        val metered = meteredExposure()
        val longest = if (onTripod) BracketPlanner.TRIPOD_SLOWEST_NANOS else BracketPlanner.LONG_HANDHELD_NANOS
        val limits = exposureLimits(longest)
        val frame = when {
            !aeIsAuto || metered == null || limits == null -> null
            mode == MultiFrame.ASTRO -> BracketPlanner.astro(
                metered,
                limits.copy(exposureNanosRange = limits.exposureNanosRange.first..minOf(limits.exposureNanosRange.last, longest)),
            )
            else -> BracketPlanner.stretch(metered, longest, limits)
        }
        if (frame == null || metered == null) {
            shots += takeQueued(capture, frames, 0f, dir)
            diagnostics.event(TAG, "$mode with the session's exposure (manual=${!aeIsAuto})")
            return
        }
        val ev = frame.stopsFrom(metered)
        withRequestOverrides { control ->
            setExposure(control, frame)
            shots += takeQueued(capture, frames, ev, dir)
        }
        diagnostics.event(TAG, "$mode frames $frame (metered $metered, ${"%+.2f".format(Locale.US, ev)} EV)")
    }

    /** A fresh cache folder for one time stack. */
    private fun timeStackDir(): java.io.File = stackDir(TIME_STACK_CACHE)

    /**
     * A fresh cache folder under [root] for one burst's frames; its files go when the merge ends.
     * Folders an earlier run left (a crash mid-merge) are removed once per run, never while this
     * run may still be merging an earlier burst from them.
     */
    private fun stackDir(root: String): java.io.File {
        val parent = java.io.File(appContext.cacheDir, root)
        if (staleStackRoots.add(root)) parent.listFiles()?.forEach { it.deleteRecursively() }
        return java.io.File(parent, SystemClock.elapsedRealtimeNanos().toString()).apply { mkdirs() }
    }

    private val staleStackRoots = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * AEB: the bracket's frames each saved as their own photo in the preset's format (named with
     * their exposure, like PC_20261219_101500_000_-1.0EV), for merging later in Lightroom or
     * another editor.
     */
    private suspend fun captureAeb(
        capture: ImageCapture,
        mode: MultiFrame,
        format: PhotoFormat,
        metadata: ImageCapture.Metadata,
        stamp: String,
    ): CaptureOutcome {
        val stops = BracketPlanner.aebStops(mode.frames(false))
        val metered = meteredExposure()
        val limits = exposureLimits(BracketPlanner.HANDHELD_SLOWEST_NANOS)
        if (metered == null || limits == null) {
            return CaptureOutcome.Failed("Exposure bracketing needs manual exposure control on this lens")
        }
        val plan = BracketPlanner.plan(metered, stops, limits)
        val uris = mutableListOf<android.net.Uri>()
        var savedFrames = 0
        var failure: String? = null
        try {
            withRequestOverrides { control ->
                plan.forEachIndexed { n, frame ->
                    setExposure(control, frame.exposure)
                    _stackProgress.value = "Hold still ${n + 1}/${plan.size}"
                    val name = "PC_${stamp}_${String.format(Locale.US, "%+.1fEV", frame.ev)}"
                    val outcome = when (format) {
                        PhotoFormat.JPEG -> saveSingle(capture, photoOptions(name, MIME_JPEG, metadata))
                        PhotoFormat.RAW -> saveSingle(capture, photoOptions(name, MIME_DNG, metadata))
                        PhotoFormat.RAW_JPEG -> saveRawPlusJpeg(capture, photoOptions(name, MIME_DNG, metadata), photoOptions(name, MIME_JPEG, metadata))
                    }
                    when (val saved = outcome) {
                        is CaptureOutcome.Saved -> {
                            uris += saved.uris
                            savedFrames += 1
                        }
                        is CaptureOutcome.Failed -> {
                            failure = saved.message
                            return@withRequestOverrides
                        }
                    }
                }
            }
        } finally {
            _stackProgress.value = null
        }
        diagnostics.event(TAG, "AEB ${plan.map { it.ev }} from $metered: $savedFrames frames, ${uris.size} files")
        return when {
            uris.isEmpty() -> CaptureOutcome.Failed(failure ?: "The bracket could not be captured")
            savedFrames < plan.size -> CaptureOutcome.Saved(uris, "$savedFrames of ${plan.size} bracket frames were saved")
            plan.zip(stops).any { (frame, wanted) -> kotlin.math.abs(frame.ev - wanted) > AEB_TOLERANCE_EV } ->
                CaptureOutcome.Saved(uris, "The sensor's limits narrowed the bracket to ${String.format(Locale.US, "%+.1f", plan.minOf { it.ev })} to ${String.format(Locale.US, "%+.1f", plan.maxOf { it.ev })} EV")
            else -> CaptureOutcome.Saved(uris)
        }
    }

    /** The exposure brackets and stacks start from: the auto metering, or the user's manual exposure. */
    private fun meteredExposure(): ManualExposure? =
        if (aeIsAuto) lastAutoMetering?.let { ManualExposure(it.iso, it.shutterNanos) } else lastFrameExposure

    private fun exposureLimits(slowestNanos: Long): ExposureLimits? =
        sensorLimits?.let { (iso, time) -> ExposureLimits(iso, time, slowestNanos) }

    /**
     * Runs [block] with Camera2 options it adds on top of the session's, then puts the session's
     * options back, also when the capture fails or is cancelled.
     */
    private suspend fun withRequestOverrides(block: suspend (Camera2CameraControl) -> Unit) {
        val target = camera ?: return
        val control = Camera2CameraControl.from(target.cameraControl)
        // CameraX 1.7 no longer reads the options back, so restore the ones this engine last set.
        val saved = liveOptions
        try {
            block(control)
        } finally {
            kotlinx.coroutines.withContext(NonCancellable) {
                guarded("Restore session options") {
                    if (saved != null) control.setCaptureRequestOptions(saved).await() else control.clearCaptureRequestOptions().await()
                }
            }
            // Adaptive detail added its noise and edge modes to the options; it adds them again.
            adaptiveDetail?.applied = null
        }
    }

    /**
     * Sets a manual exposure and waits until the preview frames show it (so a captured frame has it).
     * White balance is held too (R-008): with exposure off auto, AWB re-estimates on each darker or
     * brighter frame, so a bracket's frames came out in slightly different colours and the merge
     * blended them into colour shifts at the seams. It is held at the converged preview value.
     */
    private suspend fun setExposure(control: Camera2CameraControl, exposure: ManualExposure) {
        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
            .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, exposure.iso)
            .setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposure.shutterNanos)
            .setCaptureRequestOption(CaptureRequest.SENSOR_FRAME_DURATION, maxOf(exposure.shutterNanos, MIN_FRAME_DURATION_NANOS))
            .build()
        guarded("Manual exposure") { control.addCaptureRequestOptions(options).await() }
        val timeout = SETTLE_BASE_MS + SETTLE_FRAMES * maxOf(exposure.shutterNanos, MIN_FRAME_DURATION_NANOS) / NANOS_PER_MS
        val reached = awaitFrame(timeout) {
            val now = lastFrameExposure
            now != null && near(now.iso.toFloat(), exposure.iso.toFloat()) && near(now.shutterNanos.toFloat(), exposure.shutterNanos.toFloat())
        }
        if (!reached) diagnostics.warn(TAG, "Exposure $exposure not seen within $timeout ms (now $lastFrameExposure)")
    }

    /** Moves the lens to [diopters] and waits until the frames report it there. */
    private suspend fun setFocus(control: Camera2CameraControl, diopters: Float) {
        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            .setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, diopters)
            .build()
        guarded("Focus step") { control.addCaptureRequestOptions(options).await() }
        val reached = awaitFrame(FOCUS_SETTLE_MS) {
            val now = lastFocusDiopters
            now != null && kotlin.math.abs(now - diopters) <= FOCUS_TOLERANCE_DIOPTERS + diopters * SETTLE_TOLERANCE
        }
        if (!reached) diagnostics.warn(TAG, "Focus $diopters D not seen within $FOCUS_SETTLE_MS ms (now $lastFocusDiopters)")
    }

    private suspend fun awaitFrame(timeoutMs: Long, reached: () -> Boolean): Boolean =
        withTimeoutOrNull(timeoutMs) {
            while (!reached()) delay(SETTLE_POLL_MS)
            true
        } ?: false

    private fun near(actual: Float, wanted: Float): Boolean = kotlin.math.abs(actual - wanted) <= wanted * SETTLE_TOLERANCE

    /** A RAW+JPEG burst: the DNG kept from the first frame and every frame's JPEG for the merge. */
    private class RawBurst(val dng: android.net.Uri?, val shots: List<StackProcessor.Shot>, val extraDngs: List<java.io.File>)

    /**
     * Captures a night stack while the camera is set up for RAW+JPEG. The first frame's DNG goes
     * to [rawOptions] (the gallery); every frame's JPEG stays in a cache file (a file-backed shot,
     * read only if the JPEG stack is needed: 16 JPEGs held in the heap took the room a full-size
     * merge needs, IQ4), and the other frames' DNGs stay in the cache for [mergeRawFrames]. Null
     * when no frame was captured.
     */
    private suspend fun captureRawBurst(
        capture: ImageCapture,
        mode: MultiFrame,
        onTripod: Boolean,
        rawOptions: ImageCapture.OutputFileOptions,
    ): RawBurst? {
        val frames = mode.frames(onTripod)
        val dir = java.io.File(java.io.File(appContext.cacheDir, "raw_stack"), SystemClock.elapsedRealtimeNanos().toString()).apply { mkdirs() }
        val shots = mutableListOf<StackProcessor.Shot>()
        val keptJpegs = mutableSetOf<java.io.File>()
        val extraDngs = mutableListOf<java.io.File>()
        var dng: android.net.Uri? = null
        var handedOver = false
        try {
            for (n in 0 until frames) {
                _stackProgress.value = "Hold still ${n + 1}/$frames"
                val jpegFile = java.io.File(dir, "frame_$n.jpg")
                val rawFile = java.io.File(dir, "frame_$n.dng")
                val raw = if (n == 0) rawOptions else ImageCapture.OutputFileOptions.Builder(rawFile).build()
                val saved = saveRawJpegFrame(capture, raw, ImageCapture.OutputFileOptions.Builder(jpegFile).build()) ?: break
                if (n == 0) dng = saved.takeIf { it != android.net.Uri.EMPTY }
                if (n > 0 && rawFile.length() > 0L) extraDngs += rawFile
                shots += readFrame(jpegFile) ?: break
                keptJpegs += jpegFile
            }
            diagnostics.event(TAG, "RAW burst $mode: ${shots.size} frames, dng=${dng != null}, ${extraDngs.size} DNGs to merge")
            handedOver = shots.isNotEmpty()
            return if (shots.isEmpty()) null else RawBurst(dng, shots, if (dng != null) extraDngs.toList() else emptyList())
        } finally {
            // The kept frames' JPEGs belong to their shots once handed over (deleted by Shot.discard);
            // any other goes, and all of them when the capture was cancelled or failed midway.
            if (!handedOver) shots.forEach { it.discard() }
            dir.listFiles()?.filter { it.extension == "jpg" && (!handedOver || it !in keptJpegs) }?.forEach { it.delete() }
            if (!handedOver || dng == null) discardRawFrames(dir.listFiles()?.filter { it.extension == "dng" }.orEmpty())
            if (shots.isEmpty()) _stackProgress.value = null
        }
    }

    /**
     * The gallery DNG of a RAW burst after [mergeRawFrames]: [merged] is the merge written into it
     * (null when it stayed a single frame), [note] says why it did.
     */
    private class RawMergeOutcome(val note: String?, private var merged: RawMerge.Result?) {
        /** The merge, handed over once: its 25 MB file is not held past its use. */
        fun takeMerged(): RawMerge.Result? = merged.also { merged = null }
    }

    /**
     * Merges a night burst's other DNGs into the gallery's DNG at [uri] (see [RawMerge]) and
     * deletes them. The merge stays in memory for the night RAW's JPEG ([developRawNight]).
     */
    private suspend fun mergeRawFrames(uri: android.net.Uri, frames: List<java.io.File>): RawMergeOutcome {
        if (frames.isEmpty()) return RawMergeOutcome(null, null)
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val started = SystemClock.elapsedRealtime()
            try {
                _stackProgress.value = "Merging RAW"
                val resolver = appContext.contentResolver
                val reference = resolver.openInputStream(uri)?.use { it.readBytes() }
                val result = reference?.let { bytes -> RawMerge.merge(bytes, frames.map { file -> { file.takeIf { it.exists() }?.readBytes() } }) }
                if (result == null) {
                    diagnostics.warn(TAG, "RAW merge skipped: the DNGs were not plain Bayer files")
                    return@withContext RawMergeOutcome(RAW_MERGE_FAILED_NOTE, null)
                }
                val written = com.presetcam.processing.SafeRewrite.write(appContext, uri, result.bytes)
                diagnostics.event(
                    TAG,
                    "RAW merge: ${result.frames} frames, weight ${String.format(Locale.US, "%.2f", result.meanWeight)}, x${result.scale} " +
                        "in ${SystemClock.elapsedRealtime() - started} ms, written=$written",
                )
                if (written) RawMergeOutcome(null, result) else RawMergeOutcome(RAW_MERGE_FAILED_NOTE, null)
            } catch (e: java.io.IOException) {
                diagnostics.warn(TAG, "RAW merge failed: ${e.message.orEmpty()}")
                RawMergeOutcome(RAW_MERGE_FAILED_NOTE, null)
            } catch (e: SecurityException) {
                diagnostics.warn(TAG, "RAW merge not allowed: ${e.message.orEmpty()}")
                RawMergeOutcome(RAW_MERGE_FAILED_NOTE, null)
            } catch (e: OutOfMemoryError) {
                // A full-size Bayer frame is large; when memory runs out the single-frame DNG stays.
                diagnostics.warn(TAG, "RAW merge ran out of memory")
                RawMergeOutcome(RAW_MERGE_FAILED_NOTE, null)
            } finally {
                keepBurstIfAsked(frames)
                discardRawFrames(frames)
            }
        }
    }

    /**
     * IQ4: the JPEG of a RAW night stack (Tripod night RAW) developed from the burst's merged DNG
     * ([merge], the file now in the gallery) at the sensor's full size, with the developer RAW HDR
     * uses, as Expert RAW and ProRAW render their photo from the merged RAW. The JPEG frames'
     * merge needed seven full planes (333 MB at 12.5 MP) and fell to half size with 317 MB free
     * (3.1 MP, run 20261225_202200); this needs about four. Null when it can't be done (out of
     * memory, unreadable): the caller merges the JPEG frames instead. [shots] gives the EXIF and
     * the preview; they are discarded when the photo is saved.
     */
    private suspend fun developRawNight(
        merge: RawMerge.Result,
        shots: List<StackProcessor.Shot>,
        tags: PhotoTags,
        stamp: String,
    ): CaptureOutcome.Saved? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        val started = SystemClock.elapsedRealtime()
        try {
            if (!sessionLock.isLocked) _stackProgress.value = "Developing"
            shots.firstOrNull()?.let { first -> previewOf(first)?.let { _mergePreview.value = it } }
            val dng = com.presetcam.domain.raw.RawDng.parse(merge.bytes) ?: return@withContext null
            val heap = MemoryBudget.Heap.runtime()
            diagnostics.event(
                TAG,
                "NIGHT RAW develop: ${dng.width}x${dng.height}, needs about ${MemoryBudget.mb(RawNightRender.developBytes(dng.width, dng.height))} MB, " +
                    "free ${MemoryBudget.mb(heap.free)} MB",
            )
            val settings = com.presetcam.domain.raw.RawDevelop.Settings(effectiveFrames = merge.effectiveFrames)
            val developed = com.presetcam.domain.raw.RawDevelop.develop(dng, settings) ?: return@withContext null
            val developedAt = SystemClock.elapsedRealtime()
            if (tags.mirror && boundKey?.facing == LensFacing.FRONT) mirrorRows(developed.argb, developed.width, developed.height)
            val encoded = java.io.ByteArrayOutputStream().use { out ->
                val bitmap = Bitmap.createBitmap(developed.argb, developed.width, developed.height, Bitmap.Config.ARGB_8888)
                bitmap.compress(Bitmap.CompressFormat.JPEG, RAW_FUSION_JPEG_QUALITY, out)
                bitmap.recycle()
                out.toByteArray()
            }
            val exif = shots.firstOrNull()?.jpeg?.let { com.presetcam.processing.JpegExif.extract(it) }
            val bytes = exif?.let { com.presetcam.processing.JpegExif.insert(encoded, it) } ?: encoded
            val uri = writeGalleryJpeg("PC_$stamp", bytes, developed.width, developed.height) ?: return@withContext null
            val savedAt = SystemClock.elapsedRealtime()
            _perf.update { it.copy(mergeMs = developedAt - started, saveMs = savedAt - developedAt) }
            diagnostics.event(
                TAG,
                "NIGHT RAW: ${merge.frames} frames (${String.format(Locale.US, "%.1f", merge.effectiveFrames)} effective) developed " +
                    "${developed.width}x${developed.height} in ${developedAt - started} ms, saved in ${savedAt - developedAt} ms",
            )
            shots.forEach { it.discard() }
            CaptureOutcome.Saved(listOf(uri))
        } catch (e: java.io.IOException) {
            diagnostics.warn(TAG, "NIGHT RAW develop failed, merging the JPEG frames: ${e.message.orEmpty()}")
            null
        } catch (e: SecurityException) {
            diagnostics.warn(TAG, "NIGHT RAW not saved, merging the JPEG frames: ${e.message.orEmpty()}")
            null
        } catch (e: OutOfMemoryError) {
            diagnostics.warn(TAG, "NIGHT RAW develop ran out of memory, merging the JPEG frames")
            null
        } finally {
            _mergePreview.value = null
            if (!sessionLock.isLocked) _stackProgress.value = null
        }
    }

    /** A RAW HDR burst in the cache: every frame's DNG and the first frame's camera JPEG (EXIF, fallback). */
    private class RawFusionBurst(val dngs: List<java.io.File>, val cameraJpeg: java.io.File?)

    /**
     * Captures a RAW HDR burst of [frames] RAW+JPEG frames into the cache. Only the first JPEG is
     * kept: its EXIF goes to the developed photo, and it is the photo when developing fails. Null
     * when no frame was captured.
     */
    private suspend fun captureRawFusion(capture: ImageCapture, frames: Int, metadata: ImageCapture.Metadata): RawFusionBurst? {
        val dir = java.io.File(java.io.File(appContext.cacheDir, "raw_stack"), SystemClock.elapsedRealtimeNanos().toString()).apply { mkdirs() }
        val dngs = mutableListOf<java.io.File>()
        var cameraJpeg: java.io.File? = null
        for (n in 0 until frames) {
            _stackProgress.value = "Hold still ${n + 1}/$frames"
            val jpegFile = java.io.File(dir, "frame_$n.jpg")
            val rawFile = java.io.File(dir, "frame_$n.dng")
            val raw = ImageCapture.OutputFileOptions.Builder(rawFile).setMetadata(metadata).build()
            val jpeg = ImageCapture.OutputFileOptions.Builder(jpegFile).setMetadata(metadata).build()
            saveRawJpegFrame(capture, raw, jpeg) ?: break
            if (rawFile.length() > 0L) dngs += rawFile
            if (n == 0 && jpegFile.length() > 0L) cameraJpeg = jpegFile else jpegFile.delete()
        }
        diagnostics.event(TAG, "RAW HDR burst: ${dngs.size} of $frames DNGs, camera JPEG ${cameraJpeg != null}")
        if (dngs.isEmpty() && cameraJpeg == null) {
            discardRawFrames(dir.listFiles()?.toList().orEmpty())
            _stackProgress.value = null
            return null
        }
        return RawFusionBurst(dngs.toList(), cameraJpeg)
    }

    /**
     * RAW HDR: merges the burst's DNGs ([RawMerge]), develops the result with PresetCam's own
     * developer ([com.presetcam.domain.raw.RawDevelop]) and saves it as the gallery JPEG, with the
     * camera's EXIF. When the DNGs can't be developed (not plain Bayer, out of memory), the camera's
     * own JPEG of the first frame is saved instead, with a note. The cache files are always removed.
     */
    private suspend fun developRawFusion(burst: RawFusionBurst, tags: PhotoTags, stamp: String): CaptureOutcome =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val started = SystemClock.elapsedRealtime()
            fun progress(text: String) {
                // A newer photo being captured owns the badge ("Hold still").
                if (!sessionLock.isLocked) _stackProgress.value = text
            }
            try {
                progress("Merging RAW")
                val reference = burst.dngs.firstOrNull()?.readBytes()
                val merge = reference?.takeIf { burst.dngs.size > 1 }?.let { bytes ->
                    RawMerge.merge(bytes, burst.dngs.drop(1).map { file -> { file.takeIf { it.exists() }?.readBytes() } })
                }
                val mergedAt = SystemClock.elapsedRealtime()
                progress("Developing")
                val dng = (merge?.bytes ?: reference)?.let { com.presetcam.domain.raw.RawDng.parse(it) }
                // The noise ceiling follows how many frames' worth of light the merge averaged (1 = one frame).
                val settings = com.presetcam.domain.raw.RawDevelop.Settings(effectiveFrames = merge?.effectiveFrames ?: 1.0)
                val developed = dng?.let { com.presetcam.domain.raw.RawDevelop.develop(it, settings) }
                    ?: return@withContext saveCameraJpeg(burst, stamp, RAW_FUSION_FAILED_NOTE)
                val developedAt = SystemClock.elapsedRealtime()
                if (tags.mirror && boundKey?.facing == LensFacing.FRONT) mirrorRows(developed.argb, developed.width, developed.height)
                val encoded = java.io.ByteArrayOutputStream().use { out ->
                    val bitmap = Bitmap.createBitmap(developed.argb, developed.width, developed.height, Bitmap.Config.ARGB_8888)
                    bitmap.compress(Bitmap.CompressFormat.JPEG, RAW_FUSION_JPEG_QUALITY, out)
                    bitmap.recycle()
                    out.toByteArray()
                }
                val exif = burst.cameraJpeg?.takeIf { it.exists() }?.readBytes()?.let { com.presetcam.processing.JpegExif.extract(it) }
                val bytes = exif?.let { com.presetcam.processing.JpegExif.insert(encoded, it) } ?: encoded
                val uri = writeGalleryJpeg("PC_$stamp", bytes, developed.width, developed.height)
                    ?: return@withContext saveCameraJpeg(burst, stamp, RAW_FUSION_FAILED_NOTE)
                val savedAt = SystemClock.elapsedRealtime()
                _perf.update { it.copy(mergeMs = developedAt - started, saveMs = savedAt - developedAt) }
                diagnostics.event(
                    TAG,
                    "RAW HDR: ${merge?.frames ?: 1} frames merged in ${mergedAt - started} ms, developed ${developed.width}x${developed.height} " +
                        "in ${developedAt - mergedAt} ms, saved in ${savedAt - developedAt} ms",
                )
                val note = if (burst.dngs.size > 1 && merge == null) RAW_FUSION_SINGLE_NOTE else null
                CaptureOutcome.Saved(listOf(uri), note)
            } catch (e: java.io.IOException) {
                diagnostics.warn(TAG, "RAW HDR failed: ${e.message.orEmpty()}")
                saveCameraJpeg(burst, stamp, RAW_FUSION_FAILED_NOTE)
            } catch (e: SecurityException) {
                diagnostics.warn(TAG, "RAW HDR not saved: ${e.message.orEmpty()}")
                saveCameraJpeg(burst, stamp, RAW_FUSION_FAILED_NOTE)
            } catch (e: OutOfMemoryError) {
                diagnostics.warn(TAG, "RAW HDR ran out of memory")
                saveCameraJpeg(burst, stamp, RAW_FUSION_FAILED_NOTE)
            } finally {
                copyForSelfTest(burst)
                keepBurstIfAsked(burst.dngs)
                discardRawFrames(burst.dngs + listOfNotNull(burst.cameraJpeg))
                if (!sessionLock.isLocked) _stackProgress.value = null
            }
        }

    /** The camera's own JPEG of a RAW HDR burst's first frame, saved to the gallery with [note]. */
    private fun saveCameraJpeg(burst: RawFusionBurst, stamp: String, note: String): CaptureOutcome {
        val bytes = try {
            burst.cameraJpeg?.takeIf { it.exists() }?.readBytes()
        } catch (e: java.io.IOException) {
            diagnostics.warn(TAG, "RAW HDR camera JPEG unreadable: ${e.message.orEmpty()}")
            null
        } ?: return CaptureOutcome.Failed("The RAW HDR photo could not be saved")
        val uri = try {
            writeGalleryJpeg("PC_$stamp", bytes, 0, 0, keepOrientation = true)
        } catch (e: java.io.IOException) {
            diagnostics.warn(TAG, "RAW HDR camera JPEG not saved: ${e.message.orEmpty()}")
            null
        } catch (e: SecurityException) {
            diagnostics.warn(TAG, "RAW HDR camera JPEG not saved: ${e.message.orEmpty()}")
            null
        } ?: return CaptureOutcome.Failed("The RAW HDR photo could not be saved")
        return CaptureOutcome.Saved(listOf(uri), note)
    }

    /**
     * Writes [bytes] to Pictures/PresetCam as [name].jpg. The developed photo is upright, so its
     * orientation is set to normal and its size to [width] x [height]; [keepOrientation] leaves the
     * camera's own tags as they are.
     */
    private fun writeGalleryJpeg(name: String, bytes: ByteArray, width: Int, height: Int, keepOrientation: Boolean = false): android.net.Uri? {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME_JPEG)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Lumora")
            // Hidden until the last byte and tag are in, so a kill mid-write leaves no broken photo in view.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        var complete = false
        try {
            val written = resolver.openOutputStream(uri)?.use { it.write(bytes) } != null
            if (!written) return null
            if (!keepOrientation) {
                resolver.openFileDescriptor(uri, "rw")?.use { fd ->
                    val exif = ExifInterface(fd.fileDescriptor)
                    exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
                    exif.setAttribute(ExifInterface.TAG_PIXEL_X_DIMENSION, width.toString())
                    exif.setAttribute(ExifInterface.TAG_PIXEL_Y_DIMENSION, height.toString())
                    exif.saveAttributes()
                }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            complete = true
        } finally {
            if (!complete) resolver.delete(uri, null, null)
        }
        return uri
    }

    /** Flips [argb] left to right in place, as a mirrored selfie is saved. */
    private fun mirrorRows(argb: IntArray, width: Int, height: Int) {
        for (y in 0 until height) {
            var left = y * width
            var right = left + width - 1
            while (left < right) {
                val t = argb[left]
                argb[left] = argb[right]
                argb[right] = t
                left++
                right--
            }
        }
    }

    /**
     * Spec B-36 (lab): with "Keep RAW bursts" on, every other frame's DNG of a night RAW burst is
     * copied to Pictures/PresetCam/Bursts/<time>/ before the cache is cleared, so the burst can be
     * merged again later with heavier processing. The gallery DNG stays the merged one.
     */
    private fun keepBurstIfAsked(frames: List<java.io.File>) {
        if (frames.isEmpty() || !com.presetcam.data.LabFlags(appContext).keepRawBursts) return
        val folder = "Pictures/Lumora/Bursts/" + java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(java.util.Date())
        val resolver = appContext.contentResolver
        var kept = 0
        frames.filter { it.exists() && it.length() > 0L }.forEachIndexed { n, file ->
            try {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "frame_${n + 2}.dng")
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, MIME_DNG)
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, folder)
                    put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@forEachIndexed
                val written = resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } != null
                if (written) {
                    resolver.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                    kept++
                } else {
                    resolver.delete(uri, null, null)
                }
            } catch (e: java.io.IOException) {
                diagnostics.warn(TAG, "Burst frame not kept: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                diagnostics.warn(TAG, "Burst frame not kept: ${e.message.orEmpty()}")
            }
        }
        diagnostics.event(TAG, "Kept $kept burst frames in $folder")
    }

    private fun discardRawFrames(frames: List<java.io.File>) {
        frames.forEach { it.delete() }
        frames.mapNotNull { it.parentFile }.distinct().forEach { dir -> if (dir.list().isNullOrEmpty()) dir.delete() }
    }

    /**
     * Takes one RAW+JPEG frame. Returns the DNG's gallery uri when the RAW went to MediaStore, or
     * [android.net.Uri.EMPTY] when it went to a file; null when the camera failed the frame.
     */
    private suspend fun saveRawJpegFrame(
        capture: ImageCapture,
        raw: ImageCapture.OutputFileOptions,
        jpeg: ImageCapture.OutputFileOptions,
    ): android.net.Uri? = suspendCancellableCoroutine { cont ->
        val uris = mutableListOf<android.net.Uri>()
        var callbacks = 0
        val frame = framesInFlight.begin()
        fun answer() = frame.answer()
        capture.takePicture(
            raw,
            jpeg,
            mainExecutor,
            TimedCallback(
                SystemClock.elapsedRealtime(),
                onSaved = { results ->
                    callbacks += 1
                    results.savedUri?.takeIf { it.scheme == android.content.ContentResolver.SCHEME_CONTENT }?.let { uris += it }
                    if (callbacks >= 2) answer()
                    if (callbacks >= 2 && cont.isActive) cont.resume(uris.firstOrNull() ?: android.net.Uri.EMPTY)
                },
                onFailed = { exception ->
                    answer()
                    diagnostics.event(TAG, "RAW burst frame failed (code ${exception.imageCaptureError})", exception)
                    if (cont.isActive) cont.resume(null)
                },
            ),
        )
    }

    /** A burst frame's JPEG in [file], read when needed, with its rotation from EXIF. */
    private suspend fun readFrame(file: java.io.File): StackProcessor.Shot? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                if (file.length() <= 0L) return@withContext null
                val rotation = ExifInterface(file).rotationDegrees
                StackProcessor.Shot.inFile(file, rotation, 0f)
            } catch (e: java.io.IOException) {
                diagnostics.warn(TAG, "RAW burst frame not readable: ${e.message.orEmpty()}")
                null
            }
        }

    /**
     * One frame as JPEG bytes in memory, or in [spillTo] when given (long stacks), or null when the
     * camera failed it.
     */
    private suspend fun takeInMemory(
        capture: ImageCapture,
        ev: Float,
        measureLag: Boolean = true,
        spillTo: java.io.File? = null,
    ): StackProcessor.Shot? = suspendCancellableCoroutine { cont ->
        val (expectedRotation, heldUpright) = uprightContext()
        val frame = framesInFlight.begin()
        fun answer() = frame.answer()
        capture.takePicture(
            burstExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                private val requestedAt = SystemClock.elapsedRealtime()

                override fun onCaptureStarted() {
                    // Burst frames report shutter lag and frame-to-frame time like single photos.
                    val now = SystemClock.elapsedRealtime()
                    val previous = lastCaptureStartedAt
                    lastCaptureStartedAt = now
                    _perf.update {
                        it.copy(
                            // Queued burst frames wait for the one before, so only the first counts as lag.
                            shutterLagMs = if (measureLag) now - requestedAt else it.shutterLagMs,
                            shotToShotMs = if (previous != 0L && now - previous < SHOT_TO_SHOT_WINDOW_MS) now - previous else it.shotToShotMs,
                        )
                    }
                }

                override fun onCaptureSuccess(image: ImageProxy) {
                    val shot = try {
                        if (image.planes.size == 1) {
                            val buffer = image.planes[0].buffer
                            val rotation = trustedRotation(image.imageInfo.rotationDegrees, image.width, image.height, expectedRotation, heldUpright)
                            if (spillTo == null) {
                                val bytes = ByteArray(buffer.remaining())
                                buffer.get(bytes)
                                StackProcessor.Shot(bytes, rotation, ev)
                            } else {
                                // Straight from the camera's buffer to the file, with no heap copy.
                                spill(buffer, spillTo, rotation, ev)
                            }
                        } else {
                            diagnostics.warn(TAG, "Burst frame in format ${image.format} is not JPEG; skipped")
                            null
                        }
                    } catch (e: OutOfMemoryError) {
                        // The frame is dropped (the burst keeps the frames before it) instead of the
                        // camera thread dying and taking the app with it.
                        diagnostics.warn(TAG, "Burst frame dropped: out of memory")
                        null
                    } finally {
                        image.close()
                        answer()
                    }
                    if (cont.isActive) cont.resume(shot)
                }

                override fun onError(exception: ImageCaptureException) {
                    answer()
                    diagnostics.event(TAG, "Burst frame failed (code ${exception.imageCaptureError})", exception)
                    if (cont.isActive) cont.resume(null)
                }
            },
        )
    }

    /** Writes a stack frame to [file]; null (frame dropped) when the cache is full. */
    /**
     * The rotation CameraX would compute for the phone's current hold, and whether the phone is
     * held upright: the truth a photo's reported rotation is checked against ([UprightCheck]).
     */
    private fun uprightContext(): Pair<Int?, Boolean> {
        val rotation = deviceRotation
        val expected = try {
            camera?.cameraInfo?.getSensorRotationDegrees(rotation)
        } catch (e: IllegalStateException) {
            null
        }
        return expected to (rotation == android.view.Surface.ROTATION_0 || rotation == android.view.Surface.ROTATION_180)
    }

    /** [reported] unless it would leave a [width] x [height] photo lying the wrong way (seen on the S25 Ultra). */
    private fun trustedRotation(reported: Int, width: Int, height: Int, expected: Int?, heldUpright: Boolean): Int {
        val trusted = com.presetcam.domain.capture.UprightCheck.rotation(reported, width, height, expected, heldUpright)
        if (trusted != com.presetcam.domain.capture.UprightCheck.normal(reported)) {
            diagnostics.warn(TAG, "Camera reported rotation $reported for ${width}x$height; using $trusted so the photo stands upright")
        }
        return trusted
    }

    private fun spill(buffer: java.nio.ByteBuffer, file: java.io.File, rotation: Int, ev: Float): StackProcessor.Shot? =
        try {
            java.io.FileOutputStream(file).channel.use { channel -> while (buffer.hasRemaining()) channel.write(buffer) }
            StackProcessor.Shot.inFile(file, rotation, ev)
        } catch (e: java.io.IOException) {
            diagnostics.warn(TAG, "Stack frame not written to the cache: ${e.message.orEmpty()}")
            null
        }

    /** Merges [shots] and saves the photo; null when it could not be saved. */
    private suspend fun mergeBurst(shots: List<StackProcessor.Shot>, tags: PhotoTags, stamp: String): CaptureOutcome.Saved? {
        try {
            shots.firstOrNull()?.let { first -> previewOf(first)?.let { _mergePreview.value = it } }
            val target = StackProcessor.Target(
                displayName = "PC_$stamp",
                mirror = tags.mirror && boundKey?.facing == LensFacing.FRONT,
                location = tags.location,
                ultraHdr = tags.ultraHdr,
            )
            // A newer photo being captured owns the badge ("Hold still"); merge progress waits for it.
            return when (val result = stackProcessor.process(tags.multiFrame, shots, target, tags.hiRes) { if (!sessionLock.isLocked) _stackProgress.value = it }) {
                is StackProcessor.Result.Saved -> {
                    _perf.update { it.copy(mergeMs = result.mergeMs, saveMs = result.saveMs) }
                    diagnostics.event(TAG, "${tags.multiFrame} saved ${result.uri} from ${result.frames} frames")
                    CaptureOutcome.Saved(listOf(result.uri), result.note)
                }
                is StackProcessor.Result.Failed -> {
                    diagnostics.warn(TAG, "${tags.multiFrame} failed: ${result.reason}")
                    null
                }
            }
        } finally {
            if (!sessionLock.isLocked) _stackProgress.value = null
            _mergePreview.value = null
            // Cache-file frames are no longer needed once the merge has saved (or given up).
            shots.forEach { it.discard() }
        }
    }

    /** Stores [bytes] (the photo before retouch) next to [uri] as "<name>_original.jpg". */
    private suspend fun saveOriginalCopy(uri: android.net.Uri, bytes: ByteArray) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val resolver = appContext.contentResolver
            try {
                val name = resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }?.substringBeforeLast('.') ?: "PC_${timestamp()}"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "${name}_original")
                    put(MediaStore.MediaColumns.MIME_TYPE, MIME_JPEG)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Lumora")
                    // Hidden until every byte is in, so a kill mid-write never leaves a broken photo
                    // in the gallery; MediaStore removes a pending row that is left over.
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val copy = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (copy == null) {
                    diagnostics.warn(TAG, "Original before retouch not saved: MediaStore refused the entry")
                } else {
                    val written = try {
                        resolver.openOutputStream(copy)?.use { it.write(bytes) } != null
                    } catch (e: java.io.IOException) {
                        resolver.delete(copy, null, null)
                        throw e
                    }
                    if (written) {
                        resolver.update(copy, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                        diagnostics.event(TAG, "Original before retouch saved as $copy")
                    } else {
                        resolver.delete(copy, null, null)
                        diagnostics.warn(TAG, "Original before retouch not saved: the file could not be opened")
                    }
                }
            } catch (e: java.io.IOException) {
                diagnostics.warn(TAG, "Original before retouch not saved: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                diagnostics.warn(TAG, "Original before retouch not saved: ${e.message.orEmpty()}")
            }
        }
    }

    /** Callback that also measures shutter lag and forwards extension progress and postview. */
    private inner class TimedCallback(
        private val startedAt: Long,
        private val onSaved: (ImageCapture.OutputFileResults) -> Unit,
        private val onFailed: (ImageCaptureException) -> Unit,
        /** The sensor streaming at the shutter press: a DNG saved by this capture is from it (IQ1). */
        private val lensId: String? = streamingLensId(),
    ) : ImageCapture.OnImageSavedCallback {
        override fun onCaptureStarted() {
            val now = SystemClock.elapsedRealtime()
            val previous = lastCaptureStartedAt
            lastCaptureStartedAt = now
            _perf.update {
                it.copy(
                    shutterLagMs = now - startedAt,
                    shotToShotMs = if (previous != 0L && now - previous < SHOT_TO_SHOT_WINDOW_MS) now - previous else it.shotToShotMs,
                )
            }
        }

        override fun onCaptureProcessProgressed(progress: Int) {
            _captureProgress.value = progress
        }

        override fun onPostviewBitmapAvailable(bitmap: Bitmap) {
            _postview.value = bitmap
        }

        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            _perf.update { it.copy(captureToSavedMs = elapsed) }
            _captureProgress.value = null
            _postview.value = null
            diagnostics.event(TAG, "Saved ${outputFileResults.savedUri ?: "(no uri)"} in $elapsed ms (lag ${_perf.value.shutterLagMs} ms)")
            // Before anyone reads it: a DNG says which sensor's layout and colours its pixels have.
            outputFileResults.savedUri?.let { uri ->
                dngLensFix.fix(uri, lensId)?.let { check ->
                    // Bounded: nothing but the self-test empties it.
                    if (dngChecks.size >= MAX_DNG_CHECKS) dngChecks.poll()
                    dngChecks.add(check)
                }
            }
            onSaved(outputFileResults)
        }

        override fun onError(exception: ImageCaptureException) {
            _captureProgress.value = null
            _postview.value = null
            onFailed(exception)
        }
    }

    /** [onLate] gets the files of a capture that finished after its caller stopped waiting (see [withStillWatchdog]). */
    private suspend fun saveSingle(
        capture: ImageCapture,
        options: ImageCapture.OutputFileOptions,
        onLate: (List<android.net.Uri>) -> Unit = {},
    ): CaptureOutcome =
        suspendCancellableCoroutine { cont ->
            capture.takePicture(
                options,
                mainExecutor,
                TimedCallback(
                    SystemClock.elapsedRealtime(),
                    onSaved = { results ->
                        if (cont.isActive) {
                            cont.resume(CaptureOutcome.Saved(listOfNotNull(results.savedUri)))
                        } else {
                            onLate(listOfNotNull(results.savedUri))
                        }
                    },
                    onFailed = { exception ->
                        diagnostics.event(TAG, "Capture failed (code ${exception.imageCaptureError})", exception)
                        if (cont.isActive) cont.resume(CaptureOutcome.Failed(exception.message ?: "Capture failed"))
                    },
                ),
            )
        }

    private suspend fun saveRawPlusJpeg(
        capture: ImageCapture,
        raw: ImageCapture.OutputFileOptions,
        jpeg: ImageCapture.OutputFileOptions,
        onLate: (List<android.net.Uri>) -> Unit = {},
    ): CaptureOutcome = suspendCancellableCoroutine { cont ->
        // One report per file, saved or failed, in either order (RawJpegPair). A camera that lists
        // RAW but cannot write the DNG reports an error and a saved JPEG: the JPEG is kept and
        // finished like any photo, instead of the shot failing with an unfinished JPEG in the gallery.
        // All callbacks and the grace timer run on the main thread.
        val pair = RawJpegPair<android.net.Uri>()
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        var settled = false
        var failure: ImageCaptureException? = null
        lateinit var grace: Runnable
        fun settle() {
            if (settled) return
            settled = true
            handler.removeCallbacks(grace)
            val outcome = when (val result = pair.result()) {
                is RawJpegPair.Result.Saved -> CaptureOutcome.Saved(result.uris)
                is RawJpegPair.Result.Failed -> {
                    diagnostics.error(TAG, "RAW+JPEG capture failed (code ${failure?.imageCaptureError})", failure)
                    CaptureOutcome.Failed(result.message)
                }
                is RawJpegPair.Result.Partial -> {
                    val keptDng = result.uris.any { appContext.contentResolver.getType(it) == MIME_DNG }
                    diagnostics.warn(
                        TAG,
                        "RAW+JPEG: kept ${result.uris.size} file(s); the ${if (keptDng) "JPEG" else "DNG"} " +
                            (failure?.let { "failed (code ${it.imageCaptureError}): ${it.message.orEmpty()} | ${it.cause?.javaClass?.simpleName}: ${it.cause?.message.orEmpty()}" } ?: "never reported"),
                    )
                    if (!keptDng) markRawWriteBroken()
                    CaptureOutcome.Saved(result.uris, if (keptDng) RAW_ONLY_NOTE else RAW_LOST_NOTE)
                }
            }
            // Abandoned by the watchdog in the meantime: what was saved goes to onLate.
            if (cont.isActive) cont.resume(outcome) else if (outcome is CaptureOutcome.Saved) onLate(outcome.uris)
        }
        grace = Runnable {
            if (!settled) diagnostics.warn(TAG, "RAW+JPEG: second file not reported within $RAW_PAIR_GRACE_MS ms")
            settle()
        }
        fun report() {
            if (settled) return
            if (pair.complete) settle() else if (pair.reports == 1) handler.postDelayed(grace, RAW_PAIR_GRACE_MS)
        }
        capture.takePicture(
            raw,
            jpeg,
            mainExecutor,
            TimedCallback(
                SystemClock.elapsedRealtime(),
                onSaved = { results ->
                    if (settled) {
                        // Arrived after the grace period: part of this photo, kept.
                        diagnostics.warn(TAG, "RAW+JPEG: ${results.savedUri ?: "a file"} saved after the photo was reported")
                    } else {
                        pair.saved(results.savedUri)
                        report()
                    }
                },
                onFailed = { exception ->
                    // Logged when the outcome is known: an error if nothing was saved, a warning if the other file was.
                    if (failure == null) failure = exception
                    if (settled) diagnostics.warn(TAG, "RAW+JPEG: a file failed after the photo was reported: ${exception.message.orEmpty()}")
                    if (!settled) {
                        pair.failed(exception.message ?: "Capture failed")
                        report()
                    }
                },
            ),
        )
        cont.invokeOnCancellation { handler.removeCallbacks(grace) }
    }

    /**
     * Cameras (by id) that list RAW but failed to write a DNG this session. [capabilities] stops
     * offering RAW for them, so the planner saves JPEG with its "no RAW" warning from the next
     * plan on. Until then a RAW + JPEG shot keeps its JPEG with a note ([saveRawPlusJpeg]); the
     * shot itself stays in the format the session was bound with, which CameraX requires.
     */
    private val rawWriteBroken: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    private fun boundCameraId(): String? = camera?.cameraInfo?.let { Camera2CameraInfo.from(it).cameraId }

    /** The photo format of the bound photo session; null while unbound or in video. */
    fun boundPhotoFormat(): PhotoFormat? = boundKey?.session?.takeIf { it.mode == CaptureMode.PHOTO }?.photoFormat

    /**
     * Photo self-test: when set, RAW HDR copies its DNGs and the camera's own JPEG of the first
     * frame into [SelfTestSink.dir] before the cache is cleared. Null outside the test.
     */
    @Volatile var selfTestSink: SelfTestSink? = null

    /** Where the self-test wants a RAW HDR burst copied, and whether every frame or only the first. */
    data class SelfTestSink(val dir: java.io.File, val prefix: String, val allFrames: Boolean)

    /** Files the last RAW HDR shot copied for the self-test (names inside the sink's folder). */
    @Volatile var selfTestCopied: List<String> = emptyList()
        private set

    fun clearSelfTestCopied() {
        selfTestCopied = emptyList()
    }

    private fun copyForSelfTest(burst: RawFusionBurst) {
        val sink = selfTestSink ?: return
        val names = mutableListOf<String>()
        try {
            sink.dir.mkdirs()
            val frames = if (sink.allFrames) burst.dngs else burst.dngs.take(1)
            frames.filter { it.exists() }.forEachIndexed { n, file ->
                val name = "${sink.prefix}_frame$n.dng"
                file.copyTo(java.io.File(sink.dir, name), overwrite = true)
                names += name
            }
            burst.cameraJpeg?.takeIf { it.exists() }?.let { file ->
                val name = "${sink.prefix}_camera.jpg"
                file.copyTo(java.io.File(sink.dir, name), overwrite = true)
                names += name
            }
        } catch (e: java.io.IOException) {
            diagnostics.warn(TAG, "Self-test copy failed: ${e.message.orEmpty()}")
        }
        selfTestCopied = names
    }

    /** The bound camera listed RAW but could not write a DNG this session ([rawWriteBroken]). */
    fun rawWriteFailedOnBoundCamera(): Boolean = boundCameraId()?.let { it in rawWriteBroken } == true

    private fun markRawWriteBroken() {
        val id = boundCameraId() ?: return
        if (rawWriteBroken.add(id)) diagnostics.warn(TAG, "Camera $id lists RAW but could not write a DNG: RAW is no longer offered on it this session")
    }

    /** Background work that outlives a call (measuring a finished video file). */
    private val ioScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    /** Whether the last recording that ended left a file (the self-test's interrupt cases read it). */
    @Volatile var lastRecordingKept: Boolean? = null

    private val _notices = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Messages for the user about something that already happened (a video saved differently from its label). */
    val notices: kotlinx.coroutines.flow.SharedFlow<String> = _notices

    /** What started the current recording, for the stop policy and the log (R18). */
    private var recordingStartedBy: ShutterSource? = null

    /** When the current recording started (elapsed realtime), for the stop log line. */
    private var recordingStartedAt: Long = 0L

    /** What asked the current recording to stop, or null while nothing has. */
    private var recordingStopSource: ShutterSource? = null

    private fun recordingSeconds(): String =
        String.format(java.util.Locale.US, "%.1f s", (SystemClock.elapsedRealtime() - recordingStartedAt) / 1000.0)

    /**
     * Starts a video. Waits (up to a few seconds) for the camera to finish reopening first: right
     * after the app comes back the camera is still opening, and a recording started then fails (R9).
     * [source] is what asked for it, for the log and the stop policy.
     */
    @SuppressLint("MissingPermission") // RECORD_AUDIO is checked right before withAudioEnabled().
    suspend fun startRecording(withAudio: Boolean, location: Location?, sound: Boolean, source: ShutterSource = ShutterSource.BUTTON): Boolean {
        if (highSpeedConfig != null) {
            if (!_highSpeedStreaming.value || _recording.value != RecordingState.Idle) return false
            playSound(CameraSound.RECORD_START, sound)
            recordingStartedBy = source
            recordingStartedAt = SystemClock.elapsedRealtime()
            recordingStopSource = null
            diagnostics.event(TAG, "Slow motion recording started by ${source.label}")
            _recording.value = RecordingState.Recording(0L)
            highSpeed.start { started ->
                if (!started) {
                    _recording.value = RecordingState.Idle
                    diagnostics.warn(TAG, "Slow motion recording did not start")
                }
            }
            return true
        }
        if (videoCapture == null || activeRecording != null) return false
        if (!openWait.sendAfterGiveUp(awaitCameraOpen(), cameraReportsError())) {
            diagnostics.warn(TAG, "Recording not started: the camera reports an error and is not open")
            return false
        }
        // The beep finishes before the recorder opens the microphone, so it isn't in the video.
        if (playSound(CameraSound.RECORD_START, sound)) delay(SoundPolicy.START_BEEP_MS)
        // Checked again after the waits: the session may have changed, or a second press started one.
        val capture = videoCapture ?: return false
        if (activeRecording != null) return false
        val displayName = "PC_${timestamp()}"
        val audioGranted = ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        // A time-lapse records silently to a cache file at full speed; CameraExtrasController
        // speeds it up into the gallery after it stops.
        val timeLapseFile = if (boundKey?.recorder?.extras?.timeLapse == true && boundKey?.session?.mode == CaptureMode.VIDEO) {
            java.io.File(appContext.cacheDir, "timelapse_${System.currentTimeMillis()}.mp4")
        } else {
            null
        }
        val hook = if (timeLapseFile != null) null else recordingHook
        // Pro audio: the video goes to a cache file with the camera's audio as a sync reference,
        // and the pro take is mixed in after it stops (ProVideoController / VideoRemuxer).
        val proFile = hook?.beginProTake(appContext.cacheDir, withAudio && audioGranted)
        val pendingBase = if (timeLapseFile != null) {
            capture.output.prepareRecording(appContext, FileOutputOptions.Builder(timeLapseFile).build())
        } else if (proFile != null) {
            capture.output.prepareRecording(appContext, FileOutputOptions.Builder(proFile).build())
        } else {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/Lumora")
            }
            val output = MediaStoreOutputOptions.Builder(appContext.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                .setContentValues(values)
                .apply { location?.let { setLocation(it) } }
                .build()
            capture.output.prepareRecording(appContext, output)
        }
        var pending = pendingBase
        if (withAudio && audioGranted && timeLapseFile == null) pending = pending.withAudioEnabled()
        val finished = CompletableDeferred<Unit>()
        recordingFinished = finished
        // What the viewfinder label promised, for the read-back of the finished file.
        val plannedQuality = boundKey?.session?.videoQuality
        val plannedFps = boundKey?.session?.fps
        recordingStartedBy = source
        recordingStartedAt = SystemClock.elapsedRealtime()
        recordingStopSource = null
        activeRecording = pending.start(mainExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> hook?.onStarted()
                is VideoRecordEvent.Status -> {
                    _recording.value = RecordingState.Recording(event.recordingStats.recordedDurationNanos)
                    hook?.onAudioAmplitude(event.recordingStats.audioStats.audioAmplitude)
                }
                is VideoRecordEvent.Finalize -> {
                    // Only the number goes through format(): the URI and the cause are free text.
                    val duration = String.format(java.util.Locale.US, "%.1f s", event.recordingStats.recordedDurationNanos / 1_000_000_000.0)
                    val stoppedBy = recordingStopSource
                    val reason = RecordingStopPolicy.finalizeErrorName(event.error)
                    // A recording the app did not ask to stop ended by itself: say why, so an early
                    // end (R18: two ten-minute takes ended at 305 s) is never silent again.
                    val cause = stoppedBy?.let { "stopped by ${it.label}" } ?: "ended by the recorder ($reason)"
                    if (event.hasError()) {
                        diagnostics.error(TAG, "Recording finalized with error ${event.error} ($reason) after $duration, $cause", event.cause)
                        // A stop the person did not ask for is never silent (R-060). The heat stop and
                        // the camera's release say why themselves.
                        val saved = event.outputResults.outputUri != android.net.Uri.EMPTY
                        if (stoppedBy == null) RecordingStopPolicy.finalizeMessage(event.error, saved)?.let { _notices.tryEmit(it) }
                    } else {
                        diagnostics.event(TAG, "Recording saved ${event.outputResults.outputUri} after $duration, $cause")
                    }
                    if (stoppedBy == null && !event.hasError()) {
                        diagnostics.warn(TAG, "Recording ended without a stop request after $duration")
                    }
                    val output = event.outputResults.outputUri
                    lastRecordingKept = output != android.net.Uri.EMPTY
                    // Gallery recordings only: a pro-audio take's cache file is remuxed and deleted right away.
                    if (timeLapseFile == null && proFile == null && plannedQuality != null && plannedFps != null && output != android.net.Uri.EMPTY) {
                        ioScope.launch { readBackVideo(output, plannedQuality, plannedFps) }
                    }
                    recordingStartedBy = null
                    recordingStopSource = null
                    activeRecording = null
                    _recording.value = RecordingState.Idle
                    if (timeLapseFile != null) {
                        val extras = extrasHook
                        if (!event.hasError() || timeLapseFile.length() > 0L) {
                            extras?.finishTimeLapse(timeLapseFile, displayName, location) ?: timeLapseFile.delete()
                        } else {
                            timeLapseFile.delete()
                        }
                    } else {
                        hook?.finishProTake(proFile, displayName, location)
                    }
                    finished.complete(Unit)
                }
                else -> Unit
            }
        }
        _recording.value = RecordingState.Recording(0L)
        diagnostics.event(
            TAG,
            "Recording started by ${source.label} audio=${withAudio && audioGranted && timeLapseFile == null} proAudio=${proFile != null} " +
                "timeLapse=${timeLapseFile != null} quickTake=${_quickTake.value}",
        )
        return true
    }

    /**
     * Hold the shutter in photo mode: switches the session to a 1080p video (same lens side, look
     * and aspect family, stabilised when the camera can) and starts recording. [stopQuickTake]
     * goes back to the photo session. Main thread.
     */
    suspend fun startQuickTake(withAudio: Boolean, location: Location?, sound: Boolean): Boolean {
        val started = sessionLock.withLock {
            val last = lastApply ?: return@withLock false
            val owner = last.owner.get() ?: return@withLock false
            val surface = boundSurfaceProvider ?: return@withLock false
            val key = boundKey ?: return@withLock false
            val cameraProvider = provider ?: return@withLock false
            if (activeRecording != null || key.session.mode != CaptureMode.PHOTO) return@withLock false
            camera?.let { clearOverrides(it) }
            unbindEverything(cameraProvider)
            imageCapture = null
            val ratio = ResolutionSelector.Builder()
                .setAspectRatioStrategy(
                    if (key.aspect == PhotoAspect.RATIO_16_9) {
                        AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                    } else {
                        AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
                    },
                )
                .build()
            val preview = Preview.Builder().setResolutionSelector(ratio).build().also { it.surfaceProvider = surface }
            val recorder = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.FHD, FallbackStrategy.lowerQualityOrHigherThan(Quality.FHD)))
                .setAspectRatio(if (key.aspect == PhotoAspect.RATIO_16_9) androidx.camera.core.AspectRatio.RATIO_16_9 else androidx.camera.core.AspectRatio.RATIO_4_3)
                .build()
            val selector = selectorFor(key.facing)
            val stabilize = try {
                Recorder.getVideoCapabilities(cameraProvider.getCameraInfo(selector)).isStabilizationSupported
            } catch (e: IllegalArgumentException) {
                false
            }
            val builder = VideoCapture.Builder(recorder)
                .setTargetFrameRate(Range(FALLBACK_FPS, FALLBACK_FPS))
                .setMirrorMode(if (key.mirror) MirrorMode.MIRROR_MODE_ON_FRONT_ONLY else MirrorMode.MIRROR_MODE_OFF)
            if (stabilize) builder.setVideoStabilizationEnabled(true)
            val capture = builder.build()
            val effect: CameraEffect? = if (key.gpuFilter) {
                FilterEffect(CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE, filterProcessor) { error ->
                    diagnostics.error(TAG, "GPU filter failed in a hold-to-record video", error)
                }
            } else {
                null
            }
            rejectedCombinations.clear()
            val bound = tryBind(cameraProvider, owner, selector, listOf(preview, capture), effect, null)
                ?: tryBind(cameraProvider, owner, selector, listOf(preview, capture), null, null)
            reportRejections(bound = bound != null)
            if (bound == null) {
                diagnostics.warn(TAG, "Hold-to-record: the video session could not be bound; back to photos")
                rebindPhotoLocked(owner, surface, last)
                return@withLock false
            }
            camera = bound
            videoCapture = capture
            _quickTake.value = true
            guarded("Zoom") { bound.cameraControl.setZoomRatio(last.plan.preset.zoomRatio.coerceIn(last.caps.minZoom, last.caps.maxZoom)).await() }
            true
        }
        if (!started) return false
        if (!startRecording(withAudio, location, sound, ShutterSource.HOLD)) {
            stopQuickTake(sound = false, source = ShutterSource.HOLD)
            return false
        }
        return true
    }

    /**
     * Ends a hold-to-record video and goes back to the photo session once the file is saved. A finger
     * lifted ([ShutterSource.HOLD_RELEASE]) is ignored when the take was locked or not started by a hold.
     */
    suspend fun stopQuickTake(sound: Boolean, source: ShutterSource = ShutterSource.BUTTON) {
        if (!_quickTake.value) return
        if (activeRecording != null && !stopRecording(sound, source)) return
        withTimeoutOrNull(QUICK_TAKE_FINISH_MS) { recordingFinished?.await() }
        sessionLock.withLock {
            if (!_quickTake.value) return@withLock
            val last = lastApply
            val owner = last?.owner?.get()
            val surface = boundSurfaceProvider
            if (last != null && owner != null && surface != null) {
                rebindPhotoLocked(owner, surface, last)
            } else {
                requestedKey = null
            }
            _quickTake.value = false
        }
    }

    /** Rebinds the photo session after a hold-to-record video. Caller holds [sessionLock]. */
    private suspend fun rebindPhotoLocked(owner: LifecycleOwner, surface: Preview.SurfaceProvider, last: LastApply) {
        val key = boundKey
        videoCapture = null
        if (key == null || !bind(owner, surface, last.plan, key)) {
            requestedKey = null
            diagnostics.warn(TAG, "Photo session not restored after hold-to-record; the next update rebinds it")
            return
        }
        applyLive(last.plan, last.assistant, last.caps, viewPreset = null)
    }

    /**
     * A photo while recording, from the photo stream bound beside the video stream. Saved as a
     * plain JPEG named after the video's time, with the location when given.
     */
    suspend fun takeVideoSnapshot(location: Location?, sound: Boolean): CaptureOutcome {
        val still = snapshotCapture ?: return CaptureOutcome.Failed("Photos while recording aren't available with this video setup")
        val metadata = ImageCapture.Metadata().apply {
            this.location = location
            isReversedHorizontal = boundKey?.mirror == true
        }
        playSound(CameraSound.PHOTO, sound)
        return suspendCancellableCoroutine { cont ->
            still.takePicture(
                photoOptions("PC_${timestamp()}_still", MIME_JPEG, metadata),
                mainExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        diagnostics.event(TAG, "Photo while recording saved ${output.savedUri}")
                        if (cont.isActive) cont.resume(CaptureOutcome.Saved(listOfNotNull(output.savedUri)))
                    }

                    override fun onError(exception: ImageCaptureException) {
                        diagnostics.event(TAG, "Photo while recording failed (code ${exception.imageCaptureError})", exception)
                        if (cont.isActive) cont.resume(CaptureOutcome.Failed(exception.message ?: "Photo failed"))
                    }
                },
            )
        }
    }

    /**
     * Stops the recording when [source] may stop it ([RecordingStopPolicy]); logs who asked and after
     * how long. False when there was nothing to stop or the request was ignored.
     */
    fun stopRecording(sound: Boolean, source: ShutterSource = ShutterSource.BUTTON): Boolean {
        val recordingNow = if (highSpeedConfig != null) _recording.value != RecordingState.Idle else activeRecording != null
        if (!recordingNow) return false
        if (!RecordingStopPolicy.accepts(recordingStartedBy, source)) {
            diagnostics.event(TAG, "Recording stop from ${source.label} ignored after ${recordingSeconds()}: it was started by ${recordingStartedBy?.label}")
            return false
        }
        recordingStopSource = source
        diagnostics.event(TAG, "Recording stop requested by ${source.label} after ${recordingSeconds()}")
        if (highSpeedConfig != null) {
            highSpeed.stop()
        } else {
            activeRecording?.stop()
        }
        playSound(CameraSound.RECORD_STOP, sound)
        return true
    }

    /**
     * Measures a finished recording from its file (size, video samples over duration) and compares it
     * with what the viewfinder label promised; a difference is logged and shown (R5: Smooth 60 saved
     * 30 fps and Cinematic 4K24 saved 1080p at 30, each without a word).
     */
    private fun readBackVideo(uri: android.net.Uri, plannedQuality: VideoQuality, plannedFps: Int) {
        val retriever = android.media.MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, uri)
            fun int(key: Int): Int? = retriever.extractMetadata(key)?.toIntOrNull()
            val rotation = int(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0
            val w = int(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) ?: return
            val h = int(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) ?: return
            val frames = int(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
            val durationMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val (width, height) = if (rotation % 180 != 0) h to w else w to h
            val fps = BoundSession.measuredFps(frames, durationMs)
            val differences = BoundSession.recordedDifferences(plannedQuality, plannedFps, width, height, frames, durationMs)
            diagnostics.event(
                TAG,
                "Video read-back: ${width}x$height, ${frames ?: "?"} frames in ${durationMs ?: "?"} ms " +
                    "(${fps?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "?"} fps), planned ${plannedQuality.name}@$plannedFps: " +
                    differences.joinToString("; ").ifEmpty { "as planned" },
            )
            if (differences.isNotEmpty()) _notices.tryEmit("Video ${differences.joinToString(" and ")}")
        } catch (e: IllegalArgumentException) {
            diagnostics.warn(TAG, "Video read-back failed for $uri: ${e.message.orEmpty()}")
        } catch (e: RuntimeException) {
            diagnostics.warn(TAG, "Video read-back failed for $uri: ${e.message.orEmpty()}")
        } finally {
            retriever.release()
        }
    }

    /** Starts or stops horizon lock: the roll sensor and the GPU stage's turn go together. */
    private fun levelHorizon(on: Boolean) {
        filterProcessor.setHorizonLock(on)
        if (on) horizonSensor.start() else horizonSensor.stop()
    }

    /** Stops recording and frees the camera, e.g. when the viewfinder leaves the screen. */
    fun release() {
        levelHorizon(false)
        if (activeRecording != null) {
            recordingStopSource = ShutterSource.LIFECYCLE
            diagnostics.event(TAG, "Recording stopped because the camera was released after ${recordingSeconds()}")
        }
        stopHighSpeed()
        activeRecording?.stop()
        activeRecording = null
        camera?.let { clearOverrides(it) }
        provider?.let { unbindEverything(it) }
        camera = null
        adaptiveDetail = null
        imageCapture = null
        videoCapture = null
        snapshotCapture = null
        _quickTake.value = false
        boundKey = null
        requestedKey = null
        boundSurfaceProvider = null
        _active.value = null
        stateSource?.removeObserver(stateObserver)
        stateSource = null
        _cameraIssue.value = null
        cameraHeldElsewhere = false
    }

    private val captureCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
            val now = SystemClock.elapsedRealtime()
            val started = bindStartedAt
            if (started != 0L) {
                bindStartedAt = 0L
                val elapsed = now - started
                _perf.update { it.copy(bindToFirstFrameMs = elapsed) }
                diagnostics.event(TAG, "First frame ${elapsed} ms after bind")
                // Frames are flowing: this configuration works (its strikes go, passing failures expire).
                val streaming = boundKey
                if (streaming != null) mainExecutor.execute { if (boundKey == streaming) refusals.streamed(streaming) }
                // Video: the rate the camera really runs, so the label and warnings say what is recorded (R5).
                val fpsRange = result.get(CaptureResult.CONTROL_AE_TARGET_FPS_RANGE)
                if (streaming != null && streaming.session.mode == CaptureMode.VIDEO && fpsRange != null) {
                    mainExecutor.execute {
                        if (boundKey != streaming) return@execute
                        val session = _active.value ?: return@execute
                        _active.value = session.copy(measuredFps = fpsRange.upper)
                        diagnostics.event(
                            TAG,
                            "Video session got=${session.videoSize?.let { "${it.width}x${it.height}" } ?: "?"}@${fpsRange.lower}-${fpsRange.upper} " +
                                "(asked ${streaming.session.videoQuality}@${streaming.session.fps})",
                        )
                    }
                }
            }
            countFrame(now)
            val iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
            val exposure = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
            val aperture = result.get(CaptureResult.LENS_APERTURE)
            if (iso != null && exposure != null && exposure > 0) lastFrameExposure = ManualExposure(iso, exposure)
            // A bracket or stack sets the exposure by hand for a moment: those frames are not metering.
            val aeRan = result.get(CaptureResult.CONTROL_AE_MODE) != CaptureResult.CONTROL_AE_MODE_OFF
            lastFrameAeOn = aeRan
            if (aeIsAuto && aeRan && iso != null && exposure != null && exposure > 0) {
                lastAutoMetering = SceneMetering(iso, exposure, aperture ?: 0f)
            }
            val faceCount = result.get(CaptureResult.STATISTICS_FACES)?.size ?: 0
            val activeLens = boundKey?.lockedLensId ?: result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)
            if (iso != null) adaptDetail(iso, faceCount > 0, activeLens)
            val afState = result.get(CaptureResult.CONTROL_AF_STATE)
            val focus = result.get(CaptureResult.LENS_FOCUS_DISTANCE)
            lastFocusDiopters = focus
            watchCloseUp(activeLens, afState, focus)
            frameCounter = (frameCounter + 1) % LIVE_STATE_EVERY_N_FRAMES
            if (frameCounter != 0) return
            trackOis(result, activeLens)
            _sensorFrame.value = SensorFrame.from(result)
            _live3A.value = Live3AState(
                iso = iso,
                exposureNanos = exposure,
                focusDistanceDiopters = focus,
                focalLengthMm = result.get(CaptureResult.LENS_FOCAL_LENGTH),
                aperture = aperture,
                aeState = result.get(CaptureResult.CONTROL_AE_STATE),
                afState = afState,
                awbState = result.get(CaptureResult.CONTROL_AWB_STATE),
                activeLensId = activeLens,
                frameDurationNanos = result.get(CaptureResult.SENSOR_FRAME_DURATION),
                faces = faceCount,
            )
        }
    }

    private fun countFrame(now: Long) {
        com.presetcam.diagnostics.recorder.CrashRecorder.current?.cameraFrame()
        if (fpsWindowStart == 0L) fpsWindowStart = now
        fpsWindowFrames++
        val window = now - fpsWindowStart
        if (window >= FPS_WINDOW_MS) {
            val fps = fpsWindowFrames * MS_PER_SECOND / window.toFloat()
            _perf.update { it.copy(previewFps = fps) }
            fpsWindowStart = now
            fpsWindowFrames = 0
        }
    }

    /** Feeds the focus enhancer; flips [closeUp] when the detector decides. */
    private fun watchCloseUp(activeLensId: String?, afState: Int?, focus: Float?) {
        val watch = focusWatch ?: return
        val active = watch.lenses.firstOrNull { it.id == activeLensId } ?: watch.requested
        val decision = watch.detector.update(
            afState = afState,
            focusDiopters = focus,
            activeMinFocus = active.minFocusDiopters,
            normalMinFocus = watch.requested.minFocusDiopters,
            closeUpActive = watch.closeUpActive,
        )
        // What the trigger sees while the evidence builds (C18: it never switched at 6 cm), at most every few seconds.
        val now = SystemClock.elapsedRealtime()
        if (decision == null && watch.detector.score > 0 && now - lastEnhancerLogAt > ENHANCER_LOG_MS) {
            lastEnhancerLogAt = now
            diagnostics.event(
                TAG,
                "Focus enhancer check: lens ${active.id} focus $focus D of closest ${active.minFocusDiopters} D, af=$afState, score ${watch.detector.score}",
            )
        }
        decision ?: return
        if (decision != _closeUp.value) {
            diagnostics.event(TAG, "Focus enhancer: close-up ${if (decision) "on" else "off"} (lens ${active.id}, focus $focus D)")
            _closeUp.value = decision
        }
    }

    /** When the focus enhancer's inputs were last logged (elapsed realtime). */
    @Volatile private var lastEnhancerLogAt: Long = 0L

    /**
     * Which physical lenses report optical stabilisation ON, from the logical result (for the
     * active lens) and the per-lens results of a locked stream. Published only when it changes.
     */
    private fun trackOis(result: TotalCaptureResult, activeLensId: String?) {
        val ids = mutableSetOf<String>()
        if (activeLensId != null && result.get(CaptureResult.LENS_OPTICAL_STABILIZATION_MODE) == CaptureResult.LENS_OPTICAL_STABILIZATION_MODE_ON) {
            ids += activeLensId
        }
        val physical: Map<String, CaptureResult> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            result.physicalCameraTotalResults
        } else {
            @Suppress("DEPRECATION")
            result.physicalCameraResults
        }
        physical.forEach { (id, r) ->
            if (r.get(CaptureResult.LENS_OPTICAL_STABILIZATION_MODE) == CaptureResult.LENS_OPTICAL_STABILIZATION_MODE_ON) ids += id
        }
        if (ids != _oisActive.value) _oisActive.value = ids
    }

    /** Moves NR / edge modes with the live ISO and faces; called for every preview frame. */
    private fun adaptDetail(iso: Int, faces: Boolean, lensId: String?) {
        val state = adaptiveDetail ?: return
        state.framesSinceFace = if (faces) 0 else minOf(state.framesSinceFace, FACE_HOLD_FRAMES) + 1
        // Smaller sensors are noisier at the same ISO: the bands follow the main lens's noise.
        if (lensId != state.scaledLens) {
            val lenses = lastApply?.caps?.lenses.orEmpty()
            state.isoScale = DetailTuner.isoScale(lenses.firstOrNull { it.id == lensId }, lenses)
            state.scaledLens = lensId
        }
        state.tuner.update((iso * state.isoScale).roundToInt())
        val modes = DetailTuner.modesFor(
            state.tuner.band,
            facesInFrame = state.framesSinceFace <= FACE_HOLD_FRAMES,
            state.sharpening,
            state.nrModes,
            state.edgeModes,
        )
        if (modes == state.applied) return
        state.applied = modes
        val options = CaptureRequestOptions.Builder().apply {
            modes.noiseReduction?.let { setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, it) }
            modes.edge?.let { setCaptureRequestOption(CaptureRequest.EDGE_MODE, it) }
        }.build()
        try {
            val future = Camera2CameraControl.from(state.camera.cameraControl).addCaptureRequestOptions(options)
            future.addListener({
                try {
                    future.get()
                } catch (e: java.util.concurrent.ExecutionException) {
                    // A newer request replacing this one is normal while ISO moves: not an error. The
                    // cancel can sit deeper in the cause chain (D12: all 63 "not applied" were this).
                    if (generateSequence<Throwable>(e) { it.cause }.any { it is CameraControl.OperationCanceledException }) {
                        diagnostics.event(TAG, "Adaptive detail superseded by a newer request")
                    } else {
                        diagnostics.event(TAG, "Adaptive detail not applied", e)
                    }
                } catch (e: java.util.concurrent.CancellationException) {
                    diagnostics.event(TAG, "Adaptive detail superseded")
                }
            }, mainExecutor)
            diagnostics.event(TAG, "Adaptive detail band=${state.tuner.band} iso=$iso faces=$faces nr=${modes.noiseReduction} edge=${modes.edge}")
        } catch (e: IllegalStateException) {
            diagnostics.event(TAG, "Adaptive detail skipped", e)
        }
    }

    private fun photoOptions(name: String, mime: String, metadata: ImageCapture.Metadata): ImageCapture.OutputFileOptions {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Lumora")
        }
        return ImageCapture.OutputFileOptions.Builder(
            appContext.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values,
        ).setMetadata(metadata).build()
    }

    private fun selectorFor(facing: LensFacing): CameraSelector = when (facing) {
        LensFacing.BACK -> CameraSelector.DEFAULT_BACK_CAMERA
        LensFacing.FRONT -> CameraSelector.DEFAULT_FRONT_CAMERA
    }

    private fun timestamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())

    companion object {
        /** DNG checks kept for the self-test at most (a 16-frame night burst plus its merge fits). */
        private const val MAX_DNG_CHECKS = 64
        private const val BURST_CACHE = "burst"
        private const val TIME_STACK_CACHE = "time_stack"
        /** Long side in pixels of the thumbnail picture shown while a merge runs. */
        private const val MERGE_PREVIEW_PX = 192
        /** 35 mm-equivalent focal lengths a phone's 1x (main) lens has, wide to short tele. */
        private val PLAUSIBLE_ONE_X_MM = 10f..60f
        /** Any phone lens, ultra-wide to the longest periscope at its digital limit. */
        private val PLAUSIBLE_EQUIVALENT_MM = 8f..3000f
        private const val MAX_DIGITAL_ZOOM = 100.0
        private const val TAG = "CameraEngine"
        private const val OPEN_WAIT_MS = 4000L
        private const val OPEN_POLL_MS = 50L
        private const val STILL_WATCHDOG_MS = 3000L
        private const val ENHANCER_LOG_MS = 3000L
        private const val ZOOM_RANGE_WAIT_MS = 1500L
        private const val CLOSE_WAIT_MS = 1500L
        private const val REFUSAL_RETRY_MS = 300L
        private const val REBIND_RACE_MS = 3000L
        private const val MIME_JPEG = "image/jpeg"
        private const val MIME_DNG = "image/x-adobe-dng"

        /** How long a RAW + JPEG capture waits for its second file after the first is reported. */
        private const val RAW_PAIR_GRACE_MS = 15_000L
        private const val RAW_LOST_NOTE = "This camera could not save the RAW (DNG) file, so the photo is JPEG only"
        private const val RAW_ONLY_NOTE = "The JPEG could not be saved; the RAW (DNG) file was kept"
        private const val FULL_FRAME_DIAGONAL_MM = 43.27f
        private const val DEFAULT_EQUIVALENT_FOCAL_MM = 24f
        private const val FPS_WINDOW_MS = 1_000L
        private const val MS_PER_SECOND = 1_000f
        /** Captures further apart than this are separate shots, not a sequence. */
        private const val SHOT_TO_SHOT_WINDOW_MS = 3_000L
        private const val FALLBACK_FPS = 30
        /** Capture rate of a time-lapse recording (see bindVideo). */
        private const val TIME_LAPSE_FPS = 15
        /** Frame rates auto frame rate may halve in low light. */
        private val AUTO_FPS_RATES = setOf(30, 60)
        /** Gap between a dual recording's inset and the frame edges, in normalised units. */
        private const val DUAL_MARGIN = 0.04f
        /** Hold-to-record videos: how long to wait for the file to finish before going back to photos. */
        private const val QUICK_TAKE_FINISH_MS = 4_000L
        private const val AWB_CONVERGE_MS = 600L
        /** Zoom ratios closer than this are the same zoom (no new request). */
        private const val ZOOM_SAME = 0.001f
        private const val LIVE_STATE_EVERY_N_FRAMES = 6
        private const val MIN_FRAME_DURATION_NANOS = 33_333_333L
        private const val FOCUS_HOLD_SECONDS = 5L

        /** Merge frames are kept lossless enough that eight of them averaged show no JPEG blocks. */
        /** Said when a capture finds the camera stopped on a refused configuration (R-073). */
        const val CAMERA_RESTARTING = "The camera is restarting. Take the photo again in a moment"
        private const val MERGE_JPEG_QUALITY = 100
        /** A manual exposure counts as reached within this share of the wanted value. */
        private const val SETTLE_TOLERANCE = 0.03f
        private const val SETTLE_POLL_MS = 8L

        /** Longest a rebind waits for queued burst frames: a 12-frame Night burst at 1/4 s is about 3 s. */
        private const val FRAMES_IN_FLIGHT_WAIT_MS = 4_000L
        private const val SETTLE_BASE_MS = 250L
        private const val SETTLE_FRAMES = 4L
        private const val NANOS_PER_MS = 1_000_000L
        private const val FOCUS_SETTLE_MS = 700L
        private const val AEB_TOLERANCE_EV = 0.15f
        /** Photos the Auto ISO limit leaves darker than this (stops) say so. */
        private const val AUTO_ISO_NOTE_STOPS = 0.3f
        private const val RAW_MERGE_FAILED_NOTE = "The RAW is a single frame: its burst could not be merged"
        private const val RAW_FUSION_FAILED_NOTE = "RAW HDR could not develop this shot, so the camera's own photo was saved"
        private const val RAW_FUSION_SINGLE_NOTE = "RAW HDR used one frame: the burst could not be merged"
        private const val RAW_FUSION_JPEG_QUALITY = 95
        private const val FOCUS_TOLERANCE_DIOPTERS = 0.05f
        /** Longest focus-first wait before the photo is taken anyway. */
        private const val FOCUS_FIRST_TIMEOUT_MS = 1_200L
        private const val CURVE_POINTS = 64
        private val HELD_ELSEWHERE_ERRORS: Set<Int> = setOf(
            CameraState.ERROR_MAX_CAMERAS_IN_USE,
            CameraState.ERROR_CAMERA_IN_USE,
            CameraState.ERROR_CAMERA_DISABLED,
            CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED,
        )
        /** Faces count as present for this many frames after the last detection (~1 s). */
        private const val FACE_HOLD_FRAMES = 30
        private const val MIN_CURVE_POINTS = 16
        private val SUPPORTED_FIXED_FPS = setOf(24, 30, 60)
        private const val NANOS_PER_SECOND = 1_000_000_000L
        private const val UHD_HEIGHT = 2160
        private const val FHD_HEIGHT = 1080
        private const val HD_HEIGHT = 720
        private const val SD_HEIGHT = 480
    }
}

private fun ExtensionKind.toExtensionMode(): Int = when (this) {
    ExtensionKind.NONE -> ExtensionMode.NONE
    ExtensionKind.AUTO -> ExtensionMode.AUTO
    ExtensionKind.HDR -> ExtensionMode.HDR
    ExtensionKind.NIGHT -> ExtensionMode.NIGHT
    ExtensionKind.BOKEH -> ExtensionMode.BOKEH
    ExtensionKind.FACE_RETOUCH -> ExtensionMode.FACE_RETOUCH
}

/** The Camera2 extension constant for the same vendor mode, for its request-key query (Android 13+ only). */
@androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun ExtensionKind.toCamera2Extension(): Int? = when (this) {
    ExtensionKind.NONE -> null
    ExtensionKind.AUTO -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_AUTOMATIC
    ExtensionKind.HDR -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_HDR
    ExtensionKind.NIGHT -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_NIGHT
    ExtensionKind.BOKEH -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_BOKEH
    ExtensionKind.FACE_RETOUCH -> android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_FACE_RETOUCH
}

private fun PhotoFormat.toOutputFormat(): Int = when (this) {
    PhotoFormat.JPEG -> ImageCapture.OUTPUT_FORMAT_JPEG
    PhotoFormat.RAW -> ImageCapture.OUTPUT_FORMAT_RAW
    PhotoFormat.RAW_JPEG -> ImageCapture.OUTPUT_FORMAT_RAW_JPEG
}

private fun VideoQuality.toCameraXQuality(): Quality = when (this) {
    VideoQuality.SD -> Quality.SD
    VideoQuality.HD -> Quality.HD
    VideoQuality.FHD -> Quality.FHD
    VideoQuality.UHD -> Quality.UHD
}

private fun Quality.toDomain(): VideoQuality? = when (this) {
    Quality.SD -> VideoQuality.SD
    Quality.HD -> VideoQuality.HD
    Quality.FHD -> VideoQuality.FHD
    Quality.UHD -> VideoQuality.UHD
    else -> null
}

/**
 * The sensor's colour calibration for Kelvin white balance: only when the camera takes manual
 * colour gains and a matrix (MANUAL_POST_PROCESSING, AWB off) and lists its ColorMatrix.
 */
@androidx.annotation.OptIn(markerClass = [ExperimentalCamera2Interop::class])
private fun wbCalibrationOf(info: CameraInfo): DngColour? {
    val c2 = Camera2CameraInfo.from(info)
    return wbCalibrationOf { key -> c2.getCameraCharacteristic(key) }
}

/** The same calibration read straight from one (physical) lens's characteristics. */
private fun wbCalibrationOf(characteristics: CameraCharacteristics): DngColour? = wbCalibrationOf { key -> characteristics.get(key) }

private fun wbCalibrationOf(read: (CameraCharacteristics.Key<Any>) -> Any?): DngColour? {
    @Suppress("UNCHECKED_CAST")
    fun <T> get(key: CameraCharacteristics.Key<T>): T? = read(key as CameraCharacteristics.Key<Any>) as T?
    val capabilities = get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: return null
    if (CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING !in capabilities) return null
    val awb = get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES) ?: return null
    if (CaptureRequest.CONTROL_AWB_MODE_OFF !in awb) return null
    val cm1 = get(CameraCharacteristics.SENSOR_COLOR_TRANSFORM1)?.toDoubles() ?: return null
    return DngColour(
        colorMatrix1 = cm1,
        colorMatrix2 = get(CameraCharacteristics.SENSOR_COLOR_TRANSFORM2)?.toDoubles(),
        forwardMatrix1 = get(CameraCharacteristics.SENSOR_FORWARD_MATRIX1)?.toDoubles(),
        forwardMatrix2 = get(CameraCharacteristics.SENSOR_FORWARD_MATRIX2)?.toDoubles(),
        // Camera2's reference illuminants use the EXIF LightSource numbers (17 = A, 21 = D65).
        illuminant1 = get(CameraCharacteristics.SENSOR_REFERENCE_ILLUMINANT1) ?: 0,
        illuminant2 = get(CameraCharacteristics.SENSOR_REFERENCE_ILLUMINANT2)?.toInt() ?: 0,
    )
}

/** Row-major doubles of a Camera2 colour matrix. */
private fun ColorSpaceTransform.toDoubles(): DoubleArray = DoubleArray(9) { getElement(it % 3, it / 3).toDouble() }

/** A row-major 3×3 matrix as a Camera2 colour transform, in ten-thousandths. */
private fun DoubleArray.toColorSpaceTransform(): ColorSpaceTransform =
    ColorSpaceTransform(IntArray(18) { i -> if (i % 2 == 0) (this[i / 2] * 10_000.0).roundToInt() else 10_000 })

/** White-balance presets the camera lists in CONTROL_AWB_AVAILABLE_MODES; null if unreadable. */
@androidx.annotation.OptIn(markerClass = [ExperimentalCamera2Interop::class])
private fun awbPresetsOf(info: CameraInfo): Set<WbIlluminant>? {
    val modes = Camera2CameraInfo.from(info).getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)
        ?: return null
    return WbIlluminant.entries.filter { it.toAwbMode() in modes }.toSet()
}

private fun cameraErrorName(code: Int): String = when (code) {
    CameraState.ERROR_MAX_CAMERAS_IN_USE -> "MAX_CAMERAS_IN_USE"
    CameraState.ERROR_CAMERA_IN_USE -> "CAMERA_IN_USE"
    CameraState.ERROR_OTHER_RECOVERABLE_ERROR -> "OTHER_RECOVERABLE"
    CameraState.ERROR_STREAM_CONFIG -> "STREAM_CONFIG"
    CameraState.ERROR_CAMERA_DISABLED -> "CAMERA_DISABLED"
    CameraState.ERROR_CAMERA_FATAL_ERROR -> "CAMERA_FATAL"
    CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED -> "DO_NOT_DISTURB"
    else -> "UNKNOWN"
}

private fun cameraErrorText(code: Int): String = when (code) {
    CameraState.ERROR_MAX_CAMERAS_IN_USE, CameraState.ERROR_CAMERA_IN_USE ->
        "Another app is using the camera. It comes back when that app lets go"
    CameraState.ERROR_CAMERA_DISABLED -> "The camera is disabled by a device policy"
    CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED -> "Do Not Disturb is blocking the camera"
    CameraState.ERROR_STREAM_CONFIG -> "The camera could not start this configuration; retrying"
    CameraState.ERROR_CAMERA_FATAL_ERROR -> "The camera stopped with an error; reopening"
    else -> "The camera was interrupted; reopening"
}

private fun WbIlluminant.toAwbMode(): Int = when (this) {
    WbIlluminant.INCANDESCENT -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
    WbIlluminant.FLUORESCENT -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
    WbIlluminant.WARM_FLUORESCENT -> CaptureRequest.CONTROL_AWB_MODE_WARM_FLUORESCENT
    WbIlluminant.DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
    WbIlluminant.CLOUDY_DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
    WbIlluminant.TWILIGHT -> CaptureRequest.CONTROL_AWB_MODE_TWILIGHT
    WbIlluminant.SHADE -> CaptureRequest.CONTROL_AWB_MODE_SHADE
}
