package com.presetcam.ui

import android.annotation.SuppressLint
import android.graphics.PointF
import com.presetcam.PresetCamApp
import com.presetcam.camera.ProVideoContext
import com.presetcam.camera.ExtrasContext
import com.presetcam.domain.extras.HoldShutter
import com.presetcam.ui.components.ShutterHoldState
import com.presetcam.ui.components.formatZoom
import com.presetcam.domain.gesture.QuickTakeZoom
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import com.presetcam.ui.components.ModeOrderDialog
import com.presetcam.ui.components.MultiExposureBar
import com.presetcam.ui.components.MultiExposureGhost
import com.presetcam.ui.components.SnapshotButton
import com.presetcam.ui.components.arrangedModes
import com.presetcam.domain.extras.PresetShelf
import com.presetcam.ui.components.shelfPresets
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.camera.view.ScreenFlashView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.presetcam.ui.components.rememberIconRotation
import com.presetcam.ui.components.rotateWithPhone
import com.presetcam.ui.components.LocalIconRotation
import com.presetcam.ui.components.ZoomRuler
import com.presetcam.ui.components.LensPills
import com.presetcam.ui.components.MoreModesPanel
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.fingerSpring
import com.presetcam.ui.theme.rememberReduceMotion
import com.presetcam.ui.theme.motionTween
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import com.presetcam.domain.capture.SoundPolicy
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.HdrAuto
import androidx.compose.material.icons.outlined.HdrOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Timer10
import androidx.compose.material.icons.outlined.Timer3
import androidx.compose.material.icons.outlined.TimerOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import com.presetcam.domain.extras.VideoKind
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.CameraFront
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.PhotoFilter
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.scale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.camera.LensFacing
import com.presetcam.camera.SmartContext
import com.presetcam.camera.PanoramaPhase
import com.presetcam.camera.Live3AState
import com.presetcam.camera.RecordingState
import com.presetcam.camera.ThermalLevel
import com.presetcam.domain.BoundSession
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.ExposureFormat
import com.presetcam.domain.ExposurePlan
import com.presetcam.domain.ExtensionKind
import com.presetcam.domain.FocusSetting
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.Histogram
import com.presetcam.domain.LensMap
import com.presetcam.domain.Look
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.PhotoResolutions
import com.presetcam.domain.PhotoSize
import com.presetcam.domain.PlanWarning
import com.presetcam.domain.PresetCaveats
import com.presetcam.domain.PresetOptions
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.VideoQuality
import com.presetcam.domain.ZoomStop
import com.presetcam.domain.isResultRisk
import com.presetcam.domain.auto.AutoDecision
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.FlashSetting
import com.presetcam.domain.settings.PhotoAspect
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.ui.components.AutoChip
import com.presetcam.ui.components.CaptureBlink
import com.presetcam.ui.components.CaptureExtrasChips
import com.presetcam.ui.components.PanoramaGuide
import com.presetcam.ui.components.CountdownBadge
import com.presetcam.ui.components.FilterPanel
import com.presetcam.ui.components.FloatingShutter
import com.presetcam.ui.components.FocusReticle
import com.presetcam.ui.components.GalleryThumbnail
import com.presetcam.ui.components.ExposureMonitorLayer
import com.presetcam.ui.components.GridOverlay
import com.presetcam.ui.components.GroupChip
import com.presetcam.ui.components.SceneChip
import com.presetcam.ui.components.TrackingOverlay
import com.presetcam.ui.components.HighSpeedViewfinder
import com.presetcam.ui.components.PeakingOverlay
import com.presetcam.ui.components.HistogramView
import com.presetcam.ui.components.InfoTag
import com.presetcam.ui.components.LevelIndicator
import com.presetcam.ui.components.Live3AOverlay
import com.presetcam.ui.components.ModeCarousel
import com.presetcam.ui.components.CustomSlots
import com.presetcam.ui.components.CustomSlotsState
import com.presetcam.ui.components.MultiFrameChoice
import com.presetcam.ui.components.PostviewBadge
import com.presetcam.ui.components.ProPanel
import com.presetcam.ui.components.RetouchBar
import com.presetcam.ui.components.SafeZoneGuides
import com.presetcam.ui.components.ShutterButton
import com.presetcam.ui.components.StackBadge
import com.presetcam.ui.components.StatusLine
import com.presetcam.ui.components.ProMonitorToggles
import com.presetcam.ui.components.ProVideoSheet
import com.presetcam.ui.components.ZoomPills
import com.presetcam.ui.components.rememberRollDegrees
import com.presetcam.ui.components.Notices
import com.presetcam.ui.components.RecordingClock
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.motionSpring
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.PhoneLimits
import com.presetcam.domain.planContext
import com.presetcam.ui.presets.LookBrowser
import com.presetcam.ui.presets.PresetBrowserSheet
import com.presetcam.ui.presets.PresetFavouritesStrip
import androidx.compose.runtime.produceState

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    audioGranted: Boolean,
    onOpenSettings: () -> Unit,
    onOpenGallery: (Uri?) -> Unit,
    onRequestAudio: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPresetBrowser by rememberSaveable { mutableStateOf(false) }
    // Live 3A (about 30 times a second) and the recording time (every second) are kept as State
    // and read only inside the small composables that show them, so their updates don't recompose
    // the whole screen; TalkBack lost its place on every recomposition.
    val live3AState = viewModel.live3A.collectAsStateWithLifecycle()
    val recordingState = viewModel.recording.collectAsStateWithLifecycle()
    val isRecording by remember { derivedStateOf { recordingState.value is RecordingState.Recording } }
    val suggestion by viewModel.suggestion.collectAsStateWithLifecycle()
    val thermal by viewModel.thermal.collectAsStateWithLifecycle()
    val viewLocks by viewModel.locks.collectAsStateWithLifecycle()
    val powerPlan by viewModel.powerPlan.collectAsStateWithLifecycle()
    val storage by viewModel.storage.collectAsStateWithLifecycle()
    val progress by viewModel.captureProgress.collectAsStateWithLifecycle()
    val postview by viewModel.postview.collectAsStateWithLifecycle()
    val stackProgress by viewModel.stackProgress.collectAsStateWithLifecycle()
    val finishing by viewModel.finishing.collectAsStateWithLifecycle()
    val mergePreview by viewModel.mergePreview.collectAsStateWithLifecycle()
    val panorama by viewModel.panorama.collectAsStateWithLifecycle()
    val gestures by viewModel.gestures.collectAsStateWithLifecycle()
    val motionLive by viewModel.motionLive.collectAsStateWithLifecycle()
    LaunchedEffect(audioGranted) { viewModel.audioGranted = audioGranted }
    DisposableEffect(Unit) {
        viewModel.cameraOnScreen = true
        onDispose { viewModel.cameraOnScreen = false }
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.currentStateFlow.collect { viewModel.onScreenResumed(it.isAtLeast(Lifecycle.State.RESUMED)) }
    }
    val haptics = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    var showOverlay by rememberSaveable { mutableStateOf(false) }
    var showLooks by rememberSaveable { mutableStateOf(false) }
    // The quick-settings pill is open (over the bottom of the viewfinder) or folded into the top row.
    var quickOpen by rememberSaveable { mutableStateOf(true) }
    // The screen stays portrait; icons turn with the phone and captures are saved the right way up.
    val iconTurn = rememberIconRotation(viewModel::setDeviceRotation)
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusKey by remember { mutableLongStateOf(0L) }

    val highSpeedPreview by viewModel.highSpeedPreview.collectAsStateWithLifecycle()
    val highSpeedStreaming by viewModel.highSpeedStreaming.collectAsStateWithLifecycle()

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    // R-043: small viewfinder copies made off the main thread (getBitmap held it for about 118 ms each).
    val copier = remember(previewView) { com.presetcam.camera.ViewfinderCopier(previewView) }

    // Last frame shown (blurred) while the camera rebinds, so switching presets does not flash black.
    var frozenFrame by remember { mutableStateOf<ImageBitmap?>(null) }
    var streaming by remember { mutableStateOf(false) }
    DisposableEffect(previewView, lifecycleOwner) {
        val observer = Observer<PreviewView.StreamState> { stream ->
            streaming = stream == PreviewView.StreamState.STREAMING
            if (streaming) frozenFrame = null
        }
        previewView.previewStreamState.observe(lifecycleOwner, observer)
        onDispose { previewView.previewStreamState.removeObserver(observer) }
    }

    LaunchedEffect(previewView, lifecycleOwner) {
        viewModel.runSession(lifecycleOwner, previewView.surfaceProvider) {
            if (streaming) frozenFrame = previewView.bitmap?.asImageBitmap()
        }
    }

    // Watchdog: if the viewfinder stays dark while the screen is in front, rebind the camera.
    LaunchedEffect(highSpeedStreaming) {
        if (highSpeedStreaming) frozenFrame = null
    }
    LaunchedEffect(streaming, highSpeedPreview, lifecycleOwner) {
        // The slow-motion viewfinder is not a PreviewView, so it has its own error path.
        if (streaming || highSpeedPreview != null) return@LaunchedEffect
        val started = android.os.SystemClock.elapsedRealtime()
        while (true) {
            delay(STALL_CHECK_MS)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                viewModel.recoverPreview(android.os.SystemClock.elapsedRealtime() - started)
            }
        }
    }
    LaunchedEffect(frozenFrame) {
        if (frozenFrame != null) {
            delay(FREEZE_MAX_MS)
            frozenFrame = null
        }
    }
    val cameraIssue by viewModel.cameraIssue.collectAsStateWithLifecycle()

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        viewModel.dismissMessage()
    }

    val plan = state.plan
    val preset = plan?.preset ?: state.working
    // Looks are ISP tone curves plus the GPU filter; vendor extensions and slow motion run neither.
    val looksUsable = preset.extension == ExtensionKind.NONE && plan?.slowMotion != true
    val assistant = state.assistant
    val isVideo = preset.mode == CaptureMode.VIDEO
    val panoramaBusy = panorama.phase is PanoramaPhase.Sweeping || panorama.phase is PanoramaPhase.Stitching
    val caps = state.capabilities
    val tick: () -> Unit = { if (assistant.haptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    val currentZoom by rememberUpdatedState(preset.zoomRatio)
    // Read inside the viewfinder gesture, which outlives a recomposition (R-047).
    val lensStopsNow by rememberUpdatedState(state.capabilities?.zoomStops?.map { it.zoom }.orEmpty())
    val hapticsOn by rememberUpdatedState(assistant.haptics)
    // Camera extras: preset shelf, mode order, hold to record, time-lapse, dual, multiple exposure.
    val extrasCtl = remember(context) { (context.applicationContext as PresetCamApp).container.cameraExtras }
    val extras by extrasCtl.extras.collectAsStateWithLifecycle()
    val quickTake by extrasCtl.quickTake.collectAsStateWithLifecycle()
    val multi by extrasCtl.multi.collectAsStateWithLifecycle()
    val extrasWorking by extrasCtl.processing.collectAsStateWithLifecycle()
    var showModeOrder by rememberSaveable { mutableStateOf(false) }
    val arranged = remember(state.availableModes, extras, state.mode) { arrangedModes(state.availableModes, extras, state.mode) }
    // MORE: the modes off the strip, as a grid over the panel above the shutter.
    val moreModes = remember(state.availableModes, extras) { com.presetcam.domain.extras.ModeOrder.more(state.availableModes, extras) }
    var showMore by rememberSaveable { mutableStateOf(false) }
    // The presets strip, closed by default: opened from the pill or the preset mark at the top.
    var showPresets by rememberSaveable { mutableStateOf(false) }
    var showNotices by remember { mutableStateOf(false) }
    var noticesNow by remember { mutableStateOf(emptyList<String>()) }
    var showProTools by rememberSaveable { mutableStateOf(false) }
    // The looks filmstrip pictures each look on a small copy of what the camera sees, refreshed
    // every few seconds while it is open (and dropped when it closes).
    var lookFrame by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(showLooks, streaming) {
        if (!showLooks || !streaming) {
            lookFrame = null
            return@LaunchedEffect
        }
        while (true) {
            copier.copy(LOOK_FRAME_WIDTH)?.let { small -> lookFrame = small }
            delay(LOOK_FRAME_EVERY_MS)
        }
    }
    androidx.activity.compose.BackHandler(enabled = showMore) { showMore = false }
    androidx.activity.compose.BackHandler(enabled = showPresets || showLooks) { showPresets = false; showLooks = false }
    val currentModes by rememberUpdatedState(arranged)
    val currentMode by rememberUpdatedState(state.mode)
    val panoramaBusyNow by rememberUpdatedState(panoramaBusy)
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val tapSlopPx = with(LocalDensity.current) { 12.dp.toPx() }

    val tall = isVideo || assistant.photoAspect == PhotoAspect.RATIO_16_9
    val viewfinderRatio = if (isVideo) 9f / 16f else assistant.photoAspect.width.toFloat() / assistant.photoAspect.height
    val showLevel = assistant.showLevel || preset.options.showLevel
    val roll = rememberRollDegrees(showLevel)

    // Live histogram from the viewfinder bitmap, about twice a second, only while it is on.
    var histogram by remember { mutableStateOf<Histogram?>(null) }
    LaunchedEffect(assistant.showHistogram, streaming) {
        histogram = null
        if (!assistant.showHistogram || !streaming) return@LaunchedEffect
        while (true) {
            val frame = copier.copy(HISTOGRAM_SAMPLE_W)
            if (frame != null) {
                histogram = withContext(Dispatchers.Default) {
                    val small = frame.scale(HISTOGRAM_SAMPLE_W, HISTOGRAM_SAMPLE_H, filter = false)
                    val pixels = IntArray(HISTOGRAM_SAMPLE_W * HISTOGRAM_SAMPLE_H)
                    small.getPixels(pixels, 0, HISTOGRAM_SAMPLE_W, 0, 0, HISTOGRAM_SAMPLE_W, HISTOGRAM_SAMPLE_H)
                    if (small !== frame) small.recycle()
                    frame.recycle()
                    Histogram.fromArgb(pixels)
                }
                histogram?.let(viewModel::onViewfinderHistogram)
            }
            delay(HISTOGRAM_INTERVAL_MS * powerPlan.frameSampleScale)
        }
    }

    // Pro video and exposure monitoring (zebras, false colour, scopes, frame lines, pro audio).
    val proVideo = remember(context) { (context.applicationContext as PresetCamApp).container.proVideo }
    val proSettings by proVideo.settings.collectAsStateWithLifecycle()
    val proPlan by proVideo.plan.collectAsStateWithLifecycle()
    val proLevels by proVideo.levels.collectAsStateWithLifecycle()
    val proInput by proVideo.input.collectAsStateWithLifecycle()
    val proSaving by proVideo.saving.collectAsStateWithLifecycle()
    val proMics by proVideo.microphones.collectAsStateWithLifecycle()
    var showProSheet by rememberSaveable { mutableStateOf(false) }
    val proVideoMode = state.mode == ShootingMode.PRO_VIDEO
    val proContext = ProVideoContext(
        onScreen = true,
        video = proVideoMode && isVideo,
        quality = preset.video.quality,
        fps = preset.video.fps,
        hlg = plan?.hdrVideo == true,
        slowMotion = plan?.slowMotion == true,
        audioGranted = audioGranted,
        recordAudio = preset.video.audio,
        plainVideo = state.mode == ShootingMode.VIDEO && isVideo,
    )
    LaunchedEffect(proContext) { proVideo.setContext(proContext) }
    val extrasContext = ExtrasContext(
        videoKinds = state.mode == ShootingMode.VIDEO && isVideo && plan?.slowMotion != true,
        photo = !isVideo,
    )
    LaunchedEffect(extrasContext) { extrasCtl.setContext(extrasContext) }
    DisposableEffect(extrasCtl) { onDispose { extrasCtl.setContext(ExtrasContext()) } }
    LaunchedEffect(extrasCtl) { extrasCtl.messages.collect { viewModel.showMessage(it) } }
    LaunchedEffect(extrasCtl) { extrasCtl.savedUris.collect { viewModel.noteSaved(it) } }
    LaunchedEffect(multi != null) { if (multi != null) extrasCtl.armMultiExposure(state.lastCapture) }
    LaunchedEffect(state.lastCapture) { state.lastCapture?.let { if (multi != null) extrasCtl.offerExposure(it) } }
    DisposableEffect(proVideo) { onDispose { proVideo.setContext(ProVideoContext()) } }

    // Smart Auto samples the viewfinder (histogram, subject motion, scene label) about three times a second.
    val autoActive by viewModel.autoActive.collectAsStateWithLifecycle()
    LaunchedEffect(autoActive, streaming) {
        if (!autoActive || !streaming) return@LaunchedEffect
        while (true) {
            copier.copy(AUTO_FRAME_WIDTH)?.let { frame -> viewModel.onViewfinderFrame(frame) }
            delay(AUTO_SAMPLE_INTERVAL_MS * powerPlan.frameSampleScale)
        }
    }

    // Smart camera: tap to track, scene suggestions and group portraits (SmartCameraController).
    val smart = remember(context) { (context.applicationContext as PresetCamApp).container.smartCamera }
    val smartSettings by smart.settings.collectAsStateWithLifecycle()
    val smartTracking by smart.tracking.collectAsStateWithLifecycle()
    val smartGroup by smart.group.collectAsStateWithLifecycle()
    val smartScene by smart.scene.collectAsStateWithLifecycle()
    val smartScope = rememberCoroutineScope()
    val smartContext = SmartContext(
        onScreen = streaming && highSpeedPreview == null,
        photo = !isVideo,
        video = isVideo,
        recording = isRecording,
        pro = state.mode.isPro,
        smartAuto = autoActive,
        backCamera = state.facing == LensFacing.BACK,
        presetId = state.selectedPresetId,
        focusAuto = preset.focus == FocusSetting.Auto,
        restrictedSession = preset.extension != ExtensionKind.NONE || plan?.slowMotion == true,
        busy = state.busy || state.countdown != null,
        presetIds = remember(state.presets) { state.presets.map { it.id }.toSet() },
    )
    LaunchedEffect(smartContext) { smart.setContext(smartContext) }
    DisposableEffect(smart) { onDispose { smart.setContext(SmartContext()) } }
    // PreviewView's metering point factory maps view pixels to the preview buffer (main thread only).
    val toBuffer: (Float, Float) -> PointF? = { x, y -> previewView.toBufferPoint(x, y) }
    // While a subject is tracked, follow it about ten times a second.
    LaunchedEffect(smartTracking != null, streaming) {
        if (smartTracking == null || !streaming) return@LaunchedEffect
        while (true) {
            val frame = copier.copy(SMART_FRAME_WIDTH)
            if (frame != null) smart.onTrackingFrame(frame, previewView.width, previewView.height, toBuffer)
            delay(SMART_TRACK_INTERVAL_MS)
        }
    }
    // Scene recognition runs about once a second, only where a suggestion could be shown.
    val sceneSampling = smartSettings.sceneSuggestions && smart.canSuggest(smartContext)
    LaunchedEffect(sceneSampling) {
        if (!sceneSampling) return@LaunchedEffect
        while (true) {
            delay(SMART_SCENE_INTERVAL_MS)
            copier.copy(SMART_FRAME_WIDTH)?.let { frame -> smart.onSceneFrame(frame) }
        }
    }

    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    // Test tags double as resource ids, so UiAutomator finds "shutter", "thumbnail", "modes"... by id.
    // R-046: the controls over the viewfinder follow the phone's text size up to 1.3x, so they don't clip.
    CompositionLocalProvider(LocalIconRotation provides iconTurn, LocalDensity provides com.presetcam.ui.components.cappedTextDensity()) {
    Box(Modifier.fillMaxSize().background(Color.Black).semantics { testTagsAsResourceId = true }) {
        // Layer 1: viewfinder. 3:4 sits under the quick bar like the stock camera; 9:16 is centred full-bleed.
        Box(
            modifier = Modifier
                .then(if (tall) Modifier.align(Alignment.Center) else Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = QUICK_BAR_HEIGHT))
                .fillMaxWidth()
                .aspectRatio(if (tall) 9f / 16f else viewfinderRatio)
                .pointerInput(isRecording, rtl) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var pinched = false
                        var drag = Offset.Zero
                        var locked = false
                        // R-044: the lock lands while the finger is still down, as on an iPhone.
                        val lockHere = {
                            locked = true
                            focusPoint = down.position
                            focusKey = System.nanoTime()
                            smart.noteManualFocus()
                            viewModel.lockAt(previewView.meteringPointFactory.createPoint(down.position.x, down.position.y))
                        }
                        // A cancelled gesture must still end the zoom hold, or the lens lock would stay frozen.
                        try {
                            do {
                                val wait = com.presetcam.domain.PressLock.waitMs(
                                    android.os.SystemClock.uptimeMillis() - down.uptimeMillis, LOCK_PRESS_MS,
                                    drag.getDistance(), tapSlopPx, pinched, isRecording, locked,
                                )
                                if (wait == 0L) lockHere()
                                var timed = if (wait != null && wait > 0L) withTimeoutOrNull(wait) { awaitPointerEvent() } else null
                                if (wait != null && wait > 0L && timed == null) lockHere()
                                if (timed == null) timed = awaitPointerEvent()
                                val event = timed
                                if (event.changes.count { it.pressed } >= 2) {
                                    val zoom = event.calculateZoom()
                                    if (zoom != 1f) {
                                        if (!pinched) viewModel.zoomGesture(true)
                                        pinched = true
                                        val next = currentZoom * zoom
                                        // R-047: a tick as the pinch passes each lens stop.
                                        if (hapticsOn && com.presetcam.domain.gesture.ZoomTick.crossed(currentZoom, next, lensStopsNow) != null) {
                                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        }
                                        viewModel.setZoom(next)
                                    }
                                    event.changes.forEach { it.consume() }
                                } else {
                                    event.changes.firstOrNull { it.id == down.id }?.let { drag += it.positionChange() }
                                }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            if (pinched) viewModel.zoomGesture(false)
                        }
                        if (!pinched && !locked) {
                            val horizontal = abs(drag.x) > swipeThresholdPx && abs(drag.x) > abs(drag.y) * 1.5f
                            if (horizontal && !isRecording && !panoramaBusyNow) {
                                val index = currentModes.indexOf(currentMode)
                                // The mode row runs right to left in Arabic, so the next mode sits to the left.
                                val forward = (drag.x < 0) != rtl
                                val next = currentModes.getOrNull(if (forward) index + 1 else index - 1)
                                if (next != null) {
                                    if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setShootingMode(next)
                                }
                            } else if (drag.getDistance() < tapSlopPx) {
                                val tap = down.position
                                val plainFocus = {
                                    focusPoint = tap
                                    focusKey = System.nanoTime()
                                    viewModel.focusAt(previewView.meteringPointFactory.createPoint(tap.x, tap.y))
                                }
                                if (smart.wantsTaps) {
                                    // Tap to track: follow what was tapped; a flat area falls back to tap focus.
                                    smartScope.launch {
                                        val handled = smart.onTap(copier.copy(SMART_FRAME_WIDTH), tap.x, tap.y, previewView.width, previewView.height, toBuffer)
                                        if (!handled) plainFocus()
                                    }
                                } else {
                                    smart.noteManualFocus()
                                    plainFocus()
                                }
                            }
                        }
                    }
                },
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize().testTag("viewfinder").semantics {
                    contentDescription = "Camera viewfinder"
                    // The tap, pinch and swipe gestures, as actions TalkBack and switch access can reach.
                    customActions = buildList {
                        add(CustomAccessibilityAction("Focus on the centre") {
                            val x = previewView.width / 2f
                            val y = previewView.height / 2f
                            focusPoint = Offset(x, y)
                            focusKey = System.nanoTime()
                            viewModel.focusAt(previewView.meteringPointFactory.createPoint(x, y))
                            true
                        })
                        add(CustomAccessibilityAction("Zoom in") { viewModel.setZoom(currentZoom * ZOOM_STEP); true })
                        add(CustomAccessibilityAction("Zoom out") { viewModel.setZoom(currentZoom / ZOOM_STEP); true })
                        if (!isRecording && !panoramaBusyNow) {
                            val index = currentModes.indexOf(currentMode)
                            currentModes.getOrNull(index + 1)?.let { next ->
                                add(CustomAccessibilityAction("Next mode: ${next.label}") { viewModel.setShootingMode(next); true })
                            }
                            currentModes.getOrNull(index - 1)?.let { previous ->
                                add(CustomAccessibilityAction("Previous mode: ${previous.label}") { viewModel.setShootingMode(previous); true })
                            }
                        }
                    }
                },
            )
            // Slow motion at 120/240 fps runs on its own Camera2 session, so it gets its own surface.
            if (highSpeedPreview != null) {
                HighSpeedViewfinder(onTexture = viewModel::attachHighSpeedTexture)
            }
            frozenFrame?.let { frame ->
                Image(
                    bitmap = frame,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(FREEZE_BLUR),
                )
            }
            val issue = cameraIssue
            if (issue != null && !streaming && !highSpeedStreaming) {
                Text(
                    issue,
                    color = Color.White,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
            }
            // Peaking is drawn by the GPU look stage when it runs; otherwise from sampled viewfinder frames.
            PeakingOverlay(
                active = preset.options.focusPeaking && streaming && highSpeedPreview == null && plan?.gpuGrade != true,
                frame = { copier.copy(previewView.width / 2) },
            )
            ExposureMonitorLayer(
                settings = proSettings,
                active = state.mode.isPro && streaming,
                video = proVideoMode,
                sample = { copier.copy(MONITOR_FRAME_WIDTH) },
                levels = proLevels,
                audioInput = proInput,
                status = if (proSaving) "Mixing pro audio" else null,
            )
            GridOverlay(assistant.grid)
            if (preset.options.socialGuides && isVideo) SafeZoneGuides()
            if (showLevel) LevelIndicator(roll)
            FocusReticle(focusPoint, focusKey)
            if (viewLocks.any) {
                // The lock badge: tap it to let go, as tapping the frame does.
                Text(
                    viewLocks.label.uppercase(Locale.ROOT),
                    color = Color.Black,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFFFC83D))
                        .clickable { viewModel.setLocks(exposure = false, focus = false) }
                        .semantics { contentDescription = "${viewLocks.label} on. Tap to release" }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("viewLocks"),
                )
            }
            TrackingOverlay(smartTracking)
            CaptureBlink(state.captureFlash)
            CountdownBadge(state.countdown)
            PanoramaGuide(panorama)
            CaptureExtrasChips(motionLive, gestures, Modifier.align(Alignment.BottomStart).padding(10.dp))

            Column(Modifier.align(Alignment.TopStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showOverlay) LiveSensorInfo(live3AState)
                if (assistant.showHistogram) HistogramView(histogram)
                // Battery and heat care speaks first (it forecasts throttling); else the system's own heat note.
                (powerPlan.warning ?: thermal.warning)?.let { InfoTag(it, highlight = powerPlan.urgent || thermal >= ThermalLevel.SEVERE) }
                storage?.let { free ->
                    com.presetcam.domain.storage.StorageNote.text(free.freeBytes, free.shotsRemaining, free.low, isVideo, showOverlay)
                        ?.let { InfoTag(it, highlight = free.low) }
                }
            }
            PostviewBadge(postview, progress, Modifier.align(Alignment.TopEnd).padding(10.dp))
            StackBadge(stackProgress, Modifier.align(Alignment.Center))
            if (assistant.floatingShutter && !isVideo) {
                FloatingShutter(
                    enabled = state.cameraReady && plan != null && !state.busy,
                    onClick = { viewModel.shutter(withAudio = audioGranted, source = com.presetcam.camera.ShutterSource.FLOATING_BUTTON) },
                )
            }
            if (!isVideo) MultiExposureGhost(multi?.preview, Modifier.fillMaxSize())
            if (isRecording) {
                RecordingTimer(recordingState, Modifier.align(Alignment.TopCenter).padding(top = 10.dp))
            }
            extrasWorking?.let { InfoTag(it, Modifier.align(Alignment.Center), highlight = true) }
            multi?.let { m ->
                if (!isVideo) {
                    MultiExposureBar(
                        state = m,
                        onSave = extrasCtl::finishMultiExposure,
                        onDiscard = extrasCtl::discardMultiExposure,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                    )
                }
            }
            if (isRecording && state.active?.videoSnapshots == true && !quickTake) {
                SnapshotButton(
                    onClick = { tick(); extrasCtl.takeSnapshot(assistant.locationTags, assistant.shutterSound) },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp),
                )
            }
            if (isVideo && !audioGranted) {
                InfoTag(
                    "Mic off · tap to allow",
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clickable(onClickLabel = "Allow the microphone", onClick = onRequestAudio)
                        .testTag("micOff"),
                )
            }
        }

        // Layer 2: controls.
        Column(Modifier.fillMaxSize()) {
            val multiFrameChoice = when (state.mode) {
                // Pro adds the brackets and stacks a photographer sets up on purpose.
                ShootingMode.PRO -> MultiFrameChoice(
                    listOf(MultiFrame.OFF, MultiFrame.SMART, MultiFrame.HDR).map { it to it.label } +
                        MultiFrame.entries.filter { it.proOnly }.map { it to it.label },
                    preset.multiFrame,
                )
                ShootingMode.PHOTO, ShootingMode.BEAUTY -> MultiFrameChoice(
                    listOf(MultiFrame.OFF to "Single", MultiFrame.SMART to "Smart", MultiFrame.HDR to "HDR merge"),
                    preset.multiFrame,
                )
                ShootingMode.NIGHT -> MultiFrameChoice(
                    listOf(MultiFrame.OFF to "Phone Night", MultiFrame.NIGHT to "Night stack"),
                    preset.multiFrame,
                )
                else -> null
            }
            val noticeLines = BoundSession.warnings(
                planned = plan?.warnings.orEmpty(),
                plannedFps = plan?.preset?.takeIf { it.mode == CaptureMode.VIDEO }?.video?.fps,
                boundFps = state.active?.let { it.measuredFps ?: it.fps },
                timeLapse = state.active?.timeLapse == true,
                plannedQuality = plan?.preset?.takeIf { it.mode == CaptureMode.VIDEO }?.video?.quality,
                boundQuality = state.active?.videoSize?.let { BoundSession.qualityOf(it.width, it.height) },
            ).filterNot { it.isResultRisk }.map { it.describe() }
            // The pill and the zoom numbers share one place, as on the stock camera.
            val pillShown = quickOpen && !showLooks && !showPresets && !showMore
            val quickBar: @Composable (Modifier) -> Unit = { placement -> QuickBar(
                assistant = assistant,
                options = preset.options,
                isFront = state.facing == LensFacing.FRONT,
                isVideo = isVideo,
                ultraHdrAvailable = caps?.supportsUltraHdr == true && preset.photoFormat == PhotoFormat.JPEG && state.mode == ShootingMode.PHOTO,
                hasFlash = caps?.hasFlash == true,
                showOverlay = showOverlay,
                enabled = !isRecording,
                onSettings = onOpenSettings,
                onToggleOverlay = { showOverlay = !showOverlay },
                onEdit = viewModel::openEditor,
                onAssistant = viewModel::updateAssistant,
                onOptions = { change -> viewModel.updateWorking { it.copy(options = change(it.options).normalized()) } },
                photoChoices = caps?.photoSizes?.let { PhotoResolutions.choices(it, assistant.photoAspect) }.orEmpty(),
                boundPhotoSize = state.active?.photoSize,
                looksOpen = showLooks,
                looksUsable = looksUsable,
                lookActive = looksUsable && (preset.look != Look.NONE || !preset.filter.isIdentity || preset.filter.intensity < 1f),
                onToggleLooks = { showLooks = !showLooks },
                soundForcedReason = remember { SoundPolicy.forcedBySystem(viewModel.systemPlaysShutterSound()) },
                onSoundsOn = { on -> tick(); viewModel.setAllSounds(on) },
                onMessage = viewModel::showMessage,
                extra = QuickExtras(
                    presetsOpen = showPresets,
                    onTogglePresets = { tick(); showLooks = false; showPresets = !showPresets },
                    multiFrame = multiFrameChoice,
                    onMultiFrame = { tick(); viewModel.setMultiFrame(it) },
                    videoKind = if (extrasContext.videoKinds) extras.videoKind else null,
                    dualAvailable = true,
                    onVideoKind = { kind -> tick(); extrasCtl.update { it.copy(videoKind = kind) } },
                    slowRates = if (state.mode == ShootingMode.SLOW_MOTION) SlowRates.of(caps?.highSpeedFps, preset.video.quality) else emptyList(),
                    slowRate = preset.video.fps,
                    onSlowRate = { fps -> tick(); viewModel.setSlowMotionRate(fps) },
                ),
                expanded = quickOpen,
                onExpanded = { quickOpen = it },
                modifier = placement,
            ) }
            // The top row: only small status marks on the right, as on the stock camera. It keeps
            // its height, so the 3:4 viewfinder under it never moves.
            Box(Modifier.fillMaxWidth().statusBarsPadding().height(QUICK_BAR_HEIGHT)) {
                val front = state.facing == LensFacing.FRONT
                val flash = (preset.options.flash ?: assistant.flash).let { if (front && it == FlashSetting.AUTO) FlashSetting.OFF else it }
                val sizes = caps?.photoSizes?.let { PhotoResolutions.choices(it, assistant.photoAspect) }.orEmpty()
                TopStatusRow(
                    tags = sessionTags(state),
                    flashIcon = if (caps?.hasFlash == true || (front && !isVideo)) {
                        when (flash) {
                            FlashSetting.OFF -> Icons.Outlined.FlashOff
                            FlashSetting.AUTO -> Icons.Outlined.FlashAuto
                            FlashSetting.ON -> Icons.Outlined.FlashOn
                        }
                    } else {
                        null
                    },
                    flashOn = flash != FlashSetting.OFF,
                    megapixels = if (!isVideo && sizes.isNotEmpty()) savedSize(sizes, assistant.photoMegapixels, state.active?.photoSize, assistant.photoAspect).megapixels else null,
                    timerSeconds = if (isVideo) 0 else preset.options.timerSeconds,
                    lookOn = looksUsable && (preset.look != Look.NONE || !preset.filter.isIdentity),
                    presetName = state.presets.firstOrNull { it.id == state.selectedPresetId }?.name,
                    notices = noticeLines.size,
                    looksOpen = showLooks,
                    presetsOpen = showPresets,
                    onLooks = { tick(); showPresets = false; showLooks = !showLooks },
                    onPresets = { tick(); showLooks = false; showPresets = !showPresets },
                    onNotices = { noticesNow = noticeLines; showNotices = true },
                )
            }
            Spacer(Modifier.weight(1f))
            // Chips, status line and zoom sit directly above the control panel, so they move up
            // when the looks or pro panel opens instead of being covered by it.
            ViewfinderCluster(
                suggestion = suggestion,
                warnings = BoundSession.warnings(
                    planned = plan?.warnings.orEmpty(),
                    plannedFps = plan?.preset?.takeIf { it.mode == CaptureMode.VIDEO }?.video?.fps,
                    boundFps = state.active?.let { it.measuredFps ?: it.fps },
                    timeLapse = state.active?.timeLapse == true,
                    plannedQuality = plan?.preset?.takeIf { it.mode == CaptureMode.VIDEO }?.video?.quality,
                    boundQuality = state.active?.videoSize?.let { BoundSession.qualityOf(it.width, it.height) },
                ),
                caveats = remember(preset, caps) { PresetCaveats.of(preset, caps) },
                limitsKey = preset.id,
                // The lens / ISO / shutter line is part of the live sensor info, off unless asked for.
                status = if (showOverlay && caps != null && plan != null && streaming) {
                    { statusLine(plan, live3AState.value, caps) }
                } else {
                    null
                },
                showFocusEnhancer = caps != null && !isVideo && caps.lenses.isNotEmpty() && preset.extension == ExtensionKind.NONE,
                focusEnhancer = when {
                    state.closeUpForced -> FocusEnhancerState.FORCED
                    !assistant.focusEnhancer -> FocusEnhancerState.OFF
                    state.closeUp -> FocusEnhancerState.AUTO_ACTIVE
                    else -> FocusEnhancerState.AUTO
                },
                zoomStops = if (caps != null && caps.zoomStops.size > 1 && !state.mode.isPro) caps.zoomStops else emptyList(),
                zoom = preset.zoomRatio,
                strength = if (preset.extension != ExtensionKind.NONE && state.active?.extensionStrength == true) {
                    ExtensionStrength(
                        label = when (preset.extension) {
                            ExtensionKind.FACE_RETOUCH -> "Beauty"
                            ExtensionKind.BOKEH -> "Blur"
                            ExtensionKind.NIGHT -> "Night"
                            else -> "Effect"
                        },
                        value = preset.options.extensionStrength,
                    )
                } else {
                    null
                },
                onStrength = viewModel::setExtensionStrength,
                retouch = preset.retouch.takeIf { state.mode == ShootingMode.BEAUTY && !isRecording },
                onRetouch = viewModel::setRetouch,
                slots = if (state.mode == ShootingMode.PRO && !isRecording) {
                    CustomSlotsState(
                        filled = (1..CameraViewModel.CUSTOM_SLOTS).map { n -> state.presets.any { it.id == CameraViewModel.customSlotId(n) } },
                        active = (1..CameraViewModel.CUSTOM_SLOTS).firstOrNull { CameraViewModel.customSlotId(it) == state.selectedPresetId } ?: 0,
                    )
                } else {
                    null
                },
                onSlotRecall = { tick(); viewModel.recallCustomSlot(it) },
                onSlotSave = { tick(); viewModel.saveCustomSlot(it) },
                auto = state.autoDecision.takeIf { state.mode == ShootingMode.AUTO && !isRecording },
                onAutoKeep = { tick(); viewModel.lockAutoChoices() },
                onSuggestion = { id -> tick(); viewModel.selectPreset(id) },
                smartChip = {
                    val scene = smartScene
                    val name = scene?.let { s -> state.presets.firstOrNull { it.id == s.presetId }?.name }
                    if (scene != null && name != null) {
                        SceneChip(
                            scene = scene,
                            presetName = name,
                            onUse = {
                                tick()
                                smart.acceptScene()
                                viewModel.selectPreset(scene.presetId)
                            },
                            onDismiss = smart::dismissScene,
                        )
                    } else {
                        smartGroup?.let { GroupChip(it) }
                    }
                },
                onFocusEnhancer = { tick(); viewModel.cycleFocusEnhancer() },
                onZoom = { tick(); viewModel.setZoom(it) },
                minZoom = caps?.minZoom ?: 1f,
                maxZoom = caps?.maxZoom ?: 1f,
                onFineZoom = { viewModel.setZoom(it) },
                onZoomGesture = viewModel::zoomGesture,
                showZoom = !pillShown,
                onUnfold = if (!quickOpen && !showLooks && !showPresets && !showMore && !state.mode.isPro) {
                    { tick(); quickOpen = true }
                } else {
                    null
                },
            )
            AnimatedVisibility(
                visible = pillShown,
                enter = fadeIn(motionTween(Motion.MEDIUM_MS)) + scaleIn(motionTween(Motion.MEDIUM_MS), initialScale = 0.92f),
                exit = fadeOut(motionTween(Motion.SHORT_MS)) + scaleOut(motionTween(Motion.SHORT_MS), targetScale = 0.92f),
            ) {
                Box(Modifier.fillMaxWidth().heightIn(min = ZOOM_ROW_HEIGHT).padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                    quickBar(Modifier)
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (tall) 0.75f else 1f), Color.Black)))
                    .navigationBarsPadding(),
            ) {
                if (showMore) {
                    MoreModesPanel(
                        modes = moreModes,
                        current = state.mode,
                        onSelect = { mode -> tick(); showMore = false; viewModel.setShootingMode(mode) },
                        onAddToStrip = { mode -> tick(); extrasCtl.update { com.presetcam.domain.extras.ModeOrder.toggle(it, mode) } },
                        onEdit = { showModeOrder = true },
                    )
                } else {
                if (state.mode.isPro && caps != null) {
                    ProPanel(
                        preset = preset,
                        plan = plan,
                        caps = caps,
                        enabled = true,
                        onChange = { change -> tick(); viewModel.updateWorking(change) },
                        locks = viewLocks,
                        onLocks = { ae, af -> tick(); viewModel.setLocks(exposure = ae, focus = af) },
                    )
                    // The monitoring tools (zebra, peaking, levels...) sit behind the grid button, as in Expert RAW.
                    AnimatedVisibility(visible = showProTools) {
                        ProMonitorToggles(
                            settings = proSettings,
                            video = proVideoMode,
                            plan = proPlan,
                            onChange = { change -> tick(); proVideo.update(change) },
                            onOpenSettings = { showProSheet = true },
                        )
                    }
                    if (showProSheet) {
                        ProVideoSheet(
                            settings = proSettings,
                            plan = proPlan,
                            video = proVideoMode,
                            hlg = plan?.hdrVideo == true,
                            microphones = proMics,
                            audioGranted = audioGranted,
                            onChange = { change -> proVideo.update(change) },
                            onDismiss = { showProSheet = false },
                        )
                    }
                    // Expert RAW's row: quick settings on the left, the lenses in the middle, tools on the right.
                    Box(Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = ZOOM_ROW_HEIGHT), contentAlignment = Alignment.Center) {
                        RoundIconButton(
                            if (quickOpen) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                            if (quickOpen) "Fold quick settings" else "Show quick settings",
                            Modifier.align(Alignment.CenterStart).padding(start = 18.dp).testTag("quick_unfold"),
                        ) { tick(); quickOpen = !quickOpen }
                        if (caps.zoomStops.size > 1) {
                            LensPills(stops = caps.zoomStops, current = preset.zoomRatio, onSelect = { tick(); viewModel.setZoom(it) })
                        }
                        RoundIconButton(
                            Icons.Outlined.Apps,
                            if (showProTools) "Hide pro tools" else "Pro tools",
                            Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).testTag("pro_tools"),
                        ) { tick(); showProTools = !showProTools }
                    }
                }
                // Hold-to-compare sits over the filmstrip's top right, as on the stock camera's filters:
                // the normal camera, the preset without your changes, and on release your settings.
                val applied = preset.look != Look.NONE || !preset.filter.isIdentity || !preset.retouch.isNoOp ||
                    preset.exposure.evThirds != 0 || preset.whiteBalance != com.presetcam.domain.WhiteBalance.Auto
                if ((showLooks || showPresets) && (applied || state.compareReference != null) && !isRecording) {
                    com.presetcam.ui.components.CompareChips(
                        current = state.compare,
                        presetAvailable = state.compareReference != null,
                        onCompare = viewModel::setCompare,
                        modifier = Modifier.align(Alignment.End).padding(end = 16.dp, top = 4.dp),
                    )
                }
                if (showLooks) {
                    if (looksUsable) {
                        LookBrowser(
                            selected = preset.look,
                            onSelect = { tick(); viewModel.setLook(it) },
                            modifier = Modifier.padding(vertical = 6.dp),
                            frame = lookFrame,
                        )
                    }
                    val hlg = plan?.hdrVideo == true
                    val blocked = if (plan?.slowMotion == true) {
                        "Looks and filters are off in slow motion: high-speed sessions only run automatic exposure, colour and focus"
                    } else {
                        FilterSupport.blockReason(preset, hlg, gradeVendorPhotos = assistant.gradeVendorPhotos)
                    }
                    val graded = !FilterSupport.grade(preset, protectSkin = true).isIdentity
                    val afterCapture = plan?.afterCaptureGrade != null
                    val fellBack = blocked == null && graded && !afterCapture && state.active?.gpuFilter == false
                    FilterPanel(
                        filter = preset.filter,
                        gradeActive = graded,
                        note = if (afterCapture) {
                            "Applied to the saved photo; the viewfinder shows the camera's own colours"
                        } else {
                            FilterSupport.ultraHdrOffReason(
                                preset,
                                ultraHdrWanted = assistant.autoHdr && caps?.supportsUltraHdr == true && preset.photoFormat == PhotoFormat.JPEG,
                                protectSkin = assistant.protectSkinTones,
                                looksKeepUltraHdr = assistant.looksKeepUltraHdr,
                            )
                        },
                        blockReason = blocked ?: if (fellBack) "This camera setup could not run the GPU filter, so it is off" else null,
                        toggleLocked = isRecording,
                        onChange = viewModel::setFilter,
                    )
                } else if (showPresets || showPresetBrowser) {
                    // Opened from the pill or the status mark. Favourites (no limit) plus the preset in use; "All N" opens the grouped,
                    // searchable browser. Badges come from the same check run after choosing.
                    val shelf = remember(state.visiblePresets, extras, state.selectedPresetId) {
                        shelfPresets(state.visiblePresets, extras, state.selectedPresetId)
                    }
                    val capsFacing = if (state.facing == LensFacing.FRONT) CameraFacing.FRONT else CameraFacing.BACK
                    val planCtx = remember(assistant) { assistant.planContext() }
                    val stripLimits by produceState(emptyMap<String, PhoneLimits>(), shelf, caps, planCtx, capsFacing) {
                        value = withContext(Dispatchers.Default) { PhoneLimits.forAll(shelf, caps, planCtx, capsFacing) }
                    }
                    PresetFavouritesStrip(
                        visible = shelf,
                        selectedId = state.selectedPresetId,
                        allCount = state.presets.size,
                        onSelect = { if (!isRecording && it.id != state.selectedPresetId) { tick(); viewModel.selectPreset(it.id) } },
                        onOpenAll = { if (!isRecording) showPresetBrowser = true },
                        limits = stripLimits,
                        onLongPress = { p -> tick(); extrasCtl.update { PresetShelf.favouriteChanged(it, p, !p.favourite) }; viewModel.toggleFavourite(p.id) },
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                    if (showPresetBrowser) {
                        PresetBrowserSheet(
                            presets = state.presets,
                            selectedId = state.selectedPresetId,
                            capabilities = caps,
                            capabilitiesFacing = capsFacing,
                            planContext = planCtx,
                            onSelect = { tick(); viewModel.selectPreset(it.id); showPresetBrowser = false },
                            onToggleFavourite = { p -> tick(); extrasCtl.update { PresetShelf.favouriteChanged(it, p, !p.favourite) }; viewModel.toggleFavourite(p.id) },
                            onDismiss = { showPresetBrowser = false },
                        )
                    }
                }
                }
                // QuickTake, as on the iPhone: hold the shutter in photo mode to record, slide up to
                // zoom (down to zoom out); the take ends when the finger lifts.
                val shutterHold = remember { ShutterHoldState() }
                val holdDensity = LocalDensity.current
                val holdScreenPx = with(holdDensity) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
                var holdZoom by remember { mutableStateOf<QuickTakeZoom?>(null) }
                var holdZoomTarget by remember { mutableStateOf<Float?>(null) }
                var holdZoomShown by remember { mutableStateOf(false) }
                var holdZoomBefore by remember { mutableStateOf<Float?>(null) }
                val holdZoomAnim = remember { Animatable(1f) }
                val reduceMotion = rememberReduceMotion()
                LaunchedEffect(holdZoom) {
                    val z = holdZoom ?: return@LaunchedEffect
                    holdZoomAnim.snapTo(z.start)
                    // A critically damped spring behind the finger: no wobble, no stair-steps from
                    // touch events, and a new target keeps the zoom's speed instead of restarting it.
                    snapshotFlow { holdZoomTarget }.filterNotNull().collectLatest { target ->
                        holdZoomAnim.animateTo(target, fingerSpring(reduceMotion, Motion.FINGER_ZOOM_STIFFNESS)) {
                            viewModel.setZoom(value)
                        }
                    }
                }
                LaunchedEffect(shutterHold.holding) {
                    if (!shutterHold.holding) {
                        holdZoom = null
                        holdZoomTarget = null
                        holdZoomShown = false
                    }
                }
                // The take is over (lifted or stopped after the lock): back to the framing the photo had.
                LaunchedEffect(quickTake) {
                    if (!quickTake) holdZoomBefore?.let {
                        holdZoomBefore = null
                        viewModel.setZoom(it)
                    }
                }
                val sideAlpha by animateFloatAsState(if (shutterHold.holding) 0f else 1f, motionTween(Motion.SHORT_MS), label = "quickTakeSides")
                // Thumbnail, shutter and flip, with the mode names underneath (as on the stock camera).
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 36.dp, end = 36.dp, top = 12.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val last = state.lastCapture
                    val openInGallery = {
                        if (last != null) {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, last).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                            } catch (e: ActivityNotFoundException) {
                                viewModel.showMessage("No app can open this file")
                            }
                        }
                    }
                    // A tap opens PresetCam's gallery on the last capture (the grid when there is
                    // none yet); a long press opens the phone's own gallery.
                    Box(Modifier.graphicsLayer { alpha = sideAlpha }) {
                        GalleryThumbnail(
                            uri = last,
                            onLongClick = if (last != null) openInGallery else null,
                            showEditBadge = false,
                            finishing = finishing,
                            preview = mergePreview,
                        ) { onOpenGallery(last) }
                    }
                    val holdRecords = !isVideo && state.mode != ShootingMode.PANORAMA && extras.holdShutter == HoldShutter.RECORD_VIDEO && preset.options.timerSeconds == 0
                    val holdBursts = !isVideo && state.mode != ShootingMode.PANORAMA && extras.holdShutter == HoldShutter.BURST && assistant.burstOnHold && preset.options.timerSeconds == 0
                    ShutterButton(
                        isVideo = isVideo || quickTake,
                        isRecording = isRecording,
                        busy = state.busy || panorama.phase is PanoramaPhase.Stitching,
                        enabled = state.cameraReady && plan != null && (!state.busy || state.countdown != null),
                        progress = progress,
                        onClick = {
                            if (assistant.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (quickTake) {
                                extrasCtl.stopQuickTake(assistant.recordingSounds)
                            } else {
                                viewModel.shutter(withAudio = audioGranted)
                            }
                        },
                        onHoldStart = when {
                            holdRecords -> {
                                {
                                    if (assistant.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val px = { dp: Float -> dp * holdDensity.density }
                                    holdZoomBefore = currentZoom
                                    holdZoom = QuickTakeZoom(
                                        startZoom = currentZoom,
                                        minZoom = caps?.minZoom ?: 1f,
                                        maxZoom = caps?.maxZoom ?: 1f,
                                        // Up to about the top of the viewfinder covers the whole range, as on the iPhone.
                                        upRangePx = holdScreenPx * QUICK_TAKE_UP_RANGE,
                                        downRangePx = px(QUICK_TAKE_DOWN_RANGE_DP),
                                        deadZonePx = px(QUICK_TAKE_DEAD_ZONE_DP),
                                        stops = caps?.zoomStops?.map { it.zoom }.orEmpty(),
                                    )
                                    extrasCtl.startQuickTake(audioGranted, assistant.locationTags, assistant.recordingSounds)
                                }
                            }
                            holdBursts -> {
                                { viewModel.startBurst() }
                            }
                            else -> null
                        },
                        onHoldEnd = if (holdRecords) {
                            { extrasCtl.stopQuickTake(assistant.recordingSounds, com.presetcam.camera.ShutterSource.HOLD_RELEASE) }
                        } else {
                            viewModel::stopBurst
                        },
                        holdHint = if (holdRecords) "Hold to record a video, slide up to zoom" else "Hold for burst",
                        onHoldDrag = if (holdRecords) {
                            { travelUp ->
                                holdZoom?.let { z ->
                                    val target = z.zoomFor(travelUp)
                                    val previous = holdZoomTarget ?: z.start
                                    if (z.stopReached(previous, target) != null && assistant.haptics) {
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    }
                                    if (target != z.start) holdZoomShown = true
                                    if (target != previous || holdZoomTarget == null) holdZoomTarget = target
                                }
                            }
                        } else {
                            null
                        },
                        holdState = shutterHold,
                        zoomReadout = if (holdZoomShown && shutterHold.holding) formatZoom(preset.zoomRatio) else null,
                        fireOnPress = !isVideo && !holdRecords && assistant.quickShutter && preset.options.timerSeconds == 0 && state.countdown == null,
                    )
                    // The flip turns half a circle each time it is used, like the stock camera's.
                    var flips by remember { mutableIntStateOf(0) }
                    val spin by animateFloatAsState(flips * 180f, motionTween(Motion.MEDIUM_MS), label = "flip")
                    IconButton(
                        onClick = { tick(); flips++; viewModel.switchFacing() },
                        enabled = state.hasFrontCamera && !isRecording,
                        modifier = Modifier.graphicsLayer { alpha = sideAlpha }.size(52.dp).clip(CircleShape).background(CamColors.RoundButton).testTag("switch_camera"),
                    ) {
                        Icon(
                            Icons.Outlined.Cached,
                            contentDescription = if (state.facing == LensFacing.BACK) "Switch to front camera" else "Switch to back camera",
                            tint = if (state.hasFrontCamera && !isRecording) Color.White else Color.White.copy(alpha = DIMMED_ALPHA),
                            modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = spin + iconTurn.value },
                        )
                    }
                }
                ModeCarousel(
                    modes = arranged,
                    current = state.mode,
                    enabled = !isRecording && !panoramaBusy,
                    onSelect = { tick(); showMore = false; viewModel.setShootingMode(it) },
                    onArrange = { showModeOrder = true },
                    onMore = { tick(); showMore = !showMore },
                    moreOpen = showMore,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }

        if (state.burstCount > 0) {
            InfoTag("Burst ${state.burstCount}", Modifier.align(Alignment.Center), highlight = true)
        }
        // Front-camera flash: the screen lights up white at full brightness during the capture.
        // The full-screen flash view sits on top of every control, so it exists only while screen
        // flash is on, and it is kept out of accessibility: with it always present the front camera
        // showed TalkBack and UI automation an empty screen (R10, C14).
        val screenFlashOn = state.facing == LensFacing.FRONT && !isVideo && (preset.options.flash ?: assistant.flash) == FlashSetting.ON
        if (screenFlashOn) {
            val activity = context.findActivity()
            if (activity != null) {
                AndroidView(
                    factory = { ctx ->
                        ScreenFlashView(ctx).apply {
                            setScreenFlashWindow(activity.window)
                            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                            isFocusable = false
                            isClickable = false
                        }
                    },
                    modifier = Modifier.fillMaxSize().clearAndSetSemantics { },
                    update = { view -> viewModel.setScreenFlash(view.screenFlash) },
                )
                DisposableEffect(Unit) { onDispose { viewModel.setScreenFlash(null) } }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 210.dp))
    }
    }

    if (state.editorOpen) {
        PresetEditorSheet(state = state, viewModel = viewModel, isRecording = isRecording)
    }
    if (showNotices) {
        NoticesDialog(lines = noticesNow, onEditPreset = viewModel::openEditor, onDismiss = { showNotices = false })
    }
    if (showModeOrder) {
        ModeOrderDialog(extras = extras, onChange = extrasCtl::update, onDismiss = { showModeOrder = false })
    }
}

private val QUICK_BAR_HEIGHT = 56.dp
/** Quick controls: 38 dp each in the pill (it scrolls when they do not fit), 34 dp folded along the top. */
private val QUICK_ICON_SIZE = 38.dp
private val QUICK_ICON_SIZE_COMPACT = 34.dp
private val QUICK_PILL_HEIGHT = 50.dp
/** The zoom numbers' row; the pill takes the same place when it is open. */
private val ZOOM_ROW_HEIGHT = 52.dp
private const val DIMMED_ALPHA: Float = 0.4f
/** The looks filmstrip's source frame: small (each look is rendered from it), refreshed this often. */
/** How far the quick bar fades at an edge with more icons past it. */
private val QUICK_EDGE_FADE = 28.dp
private const val LOOK_FRAME_WIDTH = 120
private const val LOOK_FRAME_EVERY_MS = 2_500L
/** One accessibility "Zoom in" / "Zoom out" step: about a third of a stop, like one pinch notch. */
private const val ZOOM_STEP = 1.25f

/** A press held this long on the viewfinder locks exposure and focus there. */
private const val LOCK_PRESS_MS = 550L
private val STRENGTH_LABEL_WIDTH = 72.dp
private const val HISTOGRAM_SAMPLE_W = 72
private const val HISTOGRAM_SAMPLE_H = 96
private const val HISTOGRAM_INTERVAL_MS = 500L

/** Copy widths: each at least what its user scales down to (Auto labels at 320, tracking and scenes at 160 and 320, monitors at 270). */
private const val AUTO_FRAME_WIDTH = 320
private const val SMART_FRAME_WIDTH = 320
private const val MONITOR_FRAME_WIDTH = 270
private const val AUTO_SAMPLE_INTERVAL_MS = 330L

/**
 * A viewfinder pixel as a point normalised to the preview buffer (sensor orientation, with
 * PreviewView's crop, rotation and selfie mirror already applied), for the smart camera's metering
 * regions. MeteringPoint's coordinates are library-group API in CameraX, but they have been the
 * same since 1.0 and reading them avoids redoing PreviewView's transform by hand.
 */
@SuppressLint("RestrictedApi")
private fun PreviewView.toBufferPoint(x: Float, y: Float): PointF =
    meteringPointFactory.createPoint(x, y).let { PointF(it.x, it.y) }
private const val SMART_TRACK_INTERVAL_MS = 100L
private const val SMART_SCENE_INTERVAL_MS = 1200L
private const val FULL_CIRCLE_DEGREES = 360f

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * The status line: the lens really producing the frame, live ISO, shutter (and shutter angle in
 * video) and aperture; plus the first exposure limit the plan hit, in a word or two.
 */
internal fun statusLine(plan: ExposurePlan, live: Live3AState, caps: CameraCapabilities): Pair<String, String?> {
    // These sessions run without our capture callback, so there are no sensor values to show:
    // say what runs instead of showing numbers from an earlier session.
    when {
        plan.slowMotion -> return "Slow motion ${plan.preset.video.fps} fps  auto exposure" to null
        plan.preset.extension == ExtensionKind.NIGHT -> return "Night processing  sensor values not reported" to null
        plan.preset.extension == ExtensionKind.BOKEH -> return "Portrait processing  sensor values not reported" to null
        plan.preset.extension != ExtensionKind.NONE -> return "Phone processing  sensor values not reported" to null
        else -> Unit
    }
    val lens = live.activeLensId?.let { id -> caps.lenses.firstOrNull { it.id == id } }
    val parts = buildList {
        add(lens?.let { "${LensMap.label(it.zoomBase)}x lens" } ?: if (caps.isFront) "Front" else "Auto lens")
        live.iso?.let { add("ISO $it") }
        live.exposureNanos?.let { exposure ->
            add(ExposureFormat.shutter(exposure))
            val frame = live.frameDurationNanos
            if (plan.preset.mode == CaptureMode.VIDEO && frame != null && frame > 0L) {
                add(String.format(Locale.US, "%.0f°", FULL_CIRCLE_DEGREES * exposure / frame))
            }
        }
        live.aperture?.takeIf { it > 0f }?.let { add(String.format(Locale.US, "f/%.1f", it)) }
    }
    val limit = plan.warnings.firstNotNullOfOrNull { warning ->
        when (warning) {
            is PlanWarning.Underexposed -> String.format(Locale.US, "%.1f stops dark", warning.stops)
            is PlanWarning.Overexposed -> "needs ND"
            is PlanWarning.ShutterTooSlowHandheld -> "handheld limit"
            is PlanWarning.ShutterTooSlowForPeople -> "slow for people"
            is PlanWarning.IsoAdapted -> "ISO raised"
            is PlanWarning.ShutterAdapted -> "shutter adapted"
            is PlanWarning.IsoAboveMainSensorLimit -> "high ISO"
            else -> null
        }
    }
    return parts.joinToString("  ") to limit
}
private val FREEZE_BLUR = 18.dp
private const val FREEZE_MAX_MS = 2_500L
/** How long the viewfinder may stay dark before the camera is rebound. */
private const val STALL_CHECK_MS = 3_500L

@Composable
private fun QuickBar(
    assistant: AssistantSettings,
    options: PresetOptions,
    isFront: Boolean,
    isVideo: Boolean,
    ultraHdrAvailable: Boolean,
    hasFlash: Boolean,
    showOverlay: Boolean,
    enabled: Boolean,
    onSettings: () -> Unit,
    onToggleOverlay: () -> Unit,
    onEdit: () -> Unit,
    onAssistant: ((AssistantSettings) -> AssistantSettings) -> Unit,
    onOptions: ((PresetOptions) -> PresetOptions) -> Unit,
    photoChoices: List<PhotoSize>,
    boundPhotoSize: PhotoSize?,
    looksOpen: Boolean,
    looksUsable: Boolean,
    lookActive: Boolean,
    onToggleLooks: () -> Unit,
    /** Why the sounds cannot be muted here (the law makes the phone play them), or null. */
    soundForcedReason: String?,
    onSoundsOn: (Boolean) -> Unit,
    onMessage: (String) -> Unit,
    extra: QuickExtras,
    /** True: the floating pill over the bottom of the viewfinder; false: small icons along the top. */
    expanded: Boolean,
    onExpanded: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items: @Composable () -> Unit = {
        QuickBarItems(
            assistant, options, isFront, isVideo, ultraHdrAvailable, hasFlash, showOverlay, enabled,
            onSettings, onToggleOverlay, onEdit, onAssistant, onOptions, photoChoices, boundPhotoSize,
            looksOpen, looksUsable, lookActive, onToggleLooks, soundForcedReason, onSoundsOn, onMessage,
            extra,
        )
    }
    if (expanded) {
        // The pill: a dark translucent capsule with a hairline edge, the controls spread across it and × at the end, which
        // folds it into the top row. Too narrow for all of them, it scrolls instead of squeezing.
        BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            // At least the pill's width (so the controls spread evenly), more when they need it (it scrolls).
            val inner = maxWidth - 8.dp - 34.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(QUICK_PILL_HEIGHT)
                    .shadow(12.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(CircleShape)
                    .background(CamColors.Pill)
                    .border(0.5.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                    .padding(horizontal = 4.dp)
                    .testTag("quick_bar"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Icons past either edge fade out there, so a bar that scrolls shows it has more.
                val scroll = rememberScrollState()
                val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
                Box(
                    Modifier
                        .weight(1f)
                        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val fade = QUICK_EDGE_FADE.toPx().coerceAtMost(size.width / 4f)
                            val moreBefore = scroll.value > 0
                            val moreAfter = scroll.value < scroll.maxValue
                            val left = if (rtl) moreAfter else moreBefore
                            val right = if (rtl) moreBefore else moreAfter
                            if (left) {
                                drawRect(
                                    Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = 0f, endX = fade),
                                    blendMode = androidx.compose.ui.graphics.BlendMode.DstOut,
                                )
                            }
                            if (right) {
                                drawRect(
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = size.width - fade, endX = size.width),
                                    blendMode = androidx.compose.ui.graphics.BlendMode.DstOut,
                                )
                            }
                        }
                        .horizontalScroll(scroll),
                ) {
                    Row(
                        modifier = Modifier.widthIn(min = inner),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) { items() }
                }
                val turn = LocalIconRotation.current
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(CamColors.PillButton)
                        .clickable(role = Role.Button, onClickLabel = "Fold quick settings") { onExpanded(false) }
                        .semantics { contentDescription = "Fold quick settings" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp).rotateWithPhone(turn))
                }
            }
        }
    }
    // Folded, the zoom numbers take its place and a small round button beside them brings it back.
}

/** True inside a compact row: smaller icons, closer together. */
private val LocalQuickCompact = staticCompositionLocalOf { false }

@Composable
private fun QuickBarItems(
    assistant: AssistantSettings,
    options: PresetOptions,
    isFront: Boolean,
    isVideo: Boolean,
    ultraHdrAvailable: Boolean,
    hasFlash: Boolean,
    showOverlay: Boolean,
    enabled: Boolean,
    onSettings: () -> Unit,
    onToggleOverlay: () -> Unit,
    onEdit: () -> Unit,
    onAssistant: ((AssistantSettings) -> AssistantSettings) -> Unit,
    onOptions: ((PresetOptions) -> PresetOptions) -> Unit,
    photoChoices: List<PhotoSize>,
    boundPhotoSize: PhotoSize?,
    looksOpen: Boolean,
    looksUsable: Boolean,
    lookActive: Boolean,
    onToggleLooks: () -> Unit,
    soundForcedReason: String?,
    onSoundsOn: (Boolean) -> Unit,
    onMessage: (String) -> Unit,
    extra: QuickExtras,
) {
    run {
        QuickIcon(Icons.Outlined.Settings, "Settings", enabled = enabled, onClick = onSettings)
        // Flash belongs to the preset (it falls back to the global setting until changed here).
        // The front camera has a screen flash: on or off, since a screen cannot meter for auto.
        if (hasFlash || (isFront && !isVideo)) {
            val flash = options.flash ?: assistant.flash
            val shown = if (isFront && flash == FlashSetting.AUTO) FlashSetting.OFF else flash
            val (icon, label) = when (shown) {
                FlashSetting.OFF -> Icons.Outlined.FlashOff to "Flash off"
                FlashSetting.AUTO -> Icons.Outlined.FlashAuto to "Flash auto"
                FlashSetting.ON -> Icons.Outlined.FlashOn to when {
                    isVideo -> "Torch on"
                    isFront -> "Screen flash on"
                    else -> "Flash on"
                }
            }
            QuickIcon(icon, "$label for this preset", active = shown != FlashSetting.OFF) {
                val cycle = if (isFront) listOf(FlashSetting.OFF, FlashSetting.ON) else FlashSetting.entries
                onOptions { it.copy(flash = cycle[(cycle.indexOf(shown) + 1) % cycle.size]) }
            }
        }
        if (!isVideo) {
            val seconds = options.timerSeconds
            val icon = when (seconds) {
                0 -> Icons.Outlined.TimerOff
                3 -> Icons.Outlined.Timer3
                10 -> Icons.Outlined.Timer10
                else -> Icons.Outlined.Timer
            }
            QuickIcon(icon, if (seconds == 0) "Timer off for this preset" else "Timer $seconds seconds for this preset", active = seconds > 0, enabled = enabled) {
                val choices = PresetOptions.TIMER_CHOICES
                onOptions { it.copy(timerSeconds = choices[(choices.indexOf(it.timerSeconds) + 1) % choices.size]) }
            }
            Text(
                assistant.photoAspect.label,
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled, onClickLabel = "Change aspect ratio, now ${assistant.photoAspect.label}") {
                        onAssistant { it.copy(photoAspect = PhotoAspect.entries[(it.photoAspect.ordinal + 1) % PhotoAspect.entries.size]) }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .rotateWithPhone(LocalIconRotation.current),
            )
            if (photoChoices.isNotEmpty()) {
                ResolutionPicker(
                    choices = photoChoices,
                    targetMp = assistant.photoMegapixels,
                    bound = boundPhotoSize,
                    aspect = assistant.photoAspect,
                    enabled = enabled,
                    hiRes = assistant.hiRes,
                    onPick = { mp -> onAssistant { it.copy(photoMegapixels = mp, hiRes = false) } },
                    onHiRes = { onAssistant { it.copy(photoMegapixels = PhotoResolutions.LARGEST, hiRes = true) } },
                )
            }
        }
        if (ultraHdrAvailable) {
            QuickIcon(
                if (assistant.autoHdr) Icons.Outlined.HdrAuto else Icons.Outlined.HdrOff,
                if (assistant.autoHdr) "Ultra HDR on" else "Ultra HDR off",
                active = assistant.autoHdr,
                enabled = enabled,
            ) { onAssistant { it.copy(autoHdr = !it.autoHdr) } }
        }
        QuickIcon(
            Icons.Outlined.AutoAwesome,
            when {
                !looksUsable -> "Looks are off in this mode (tap for why)"
                looksOpen -> "Hide looks"
                else -> "Show looks (filters)"
            },
            active = lookActive,
            dimmed = !looksUsable,
            onClick = onToggleLooks,
        )
        extra.multiFrame?.let { choice -> MultiFrameQuick(choice, enabled, extra.onMultiFrame) }
        extra.videoKind?.let { kind -> VideoKindQuick(kind, enabled, extra.dualAvailable, extra.onVideoKind) }
        if (extra.slowRates.size > 1) SlowRateQuick(extra.slowRates, extra.slowRate, enabled, extra.onSlowRate)
        QuickIcon(
            Icons.Outlined.PhotoFilter,
            if (extra.presetsOpen) "Hide presets" else "Show presets",
            active = extra.presetsOpen,
            enabled = enabled,
            tag = "presets_toggle",
            onClick = extra.onTogglePresets,
        )
        QuickIcon(Icons.Outlined.Info, if (showOverlay) "Hide live sensor info" else "Show live sensor info", active = showOverlay, onClick = onToggleOverlay)
        QuickIcon(Icons.Outlined.Tune, "Edit preset", enabled = enabled, tag = "edit_preset", onClick = onEdit)
        // Speaker: mutes or unmutes every app sound (photo click and record beeps) in one tap. Where
        // the law makes the phone play the click, it stays greyed and a tap says why.
        val soundsOn = soundForcedReason != null || SoundPolicy.anyOn(assistant.shutterSound, assistant.recordingSounds)
        QuickIcon(
            if (soundsOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
            when {
                soundForcedReason != null -> "Camera sounds on, required here (tap for why)"
                soundsOn -> "Camera sounds on. Tap to mute"
                else -> "Camera sounds off. Tap to turn on"
            },
            dimmed = soundForcedReason != null,
            tag = "sounds",
        ) {
            if (soundForcedReason != null) onMessage(soundForcedReason) else onSoundsOn(!soundsOn)
        }
    }
}

/** The size picked in the photo size menu ([PhotoResolutions.LARGEST] = the first). */
private fun requestedSize(choices: List<PhotoSize>, targetMp: Int): PhotoSize =
    if (targetMp == PhotoResolutions.LARGEST) choices.first() else choices.firstOrNull { it.megapixels <= targetMp } ?: choices.last()

/** The photo saved: the picked size (a larger bound stream is scaled down to it), cropped to the aspect. */
private fun savedSize(choices: List<PhotoSize>, targetMp: Int, bound: PhotoSize?, aspect: PhotoAspect): PhotoSize {
    val requested = requestedSize(choices, targetMp)
    val streamed = if (bound != null && bound.pixels < requested.pixels) bound else requested
    return PhotoResolutions.saved(streamed, aspect)
}

/** The pill's extra controls: presets, the capture type (single / smart / HDR...) and the video type. */
internal class QuickExtras(
    val presetsOpen: Boolean,
    val onTogglePresets: () -> Unit,
    val multiFrame: MultiFrameChoice?,
    val onMultiFrame: (MultiFrame) -> Unit,
    val videoKind: VideoKind?,
    val dualAvailable: Boolean,
    val onVideoKind: (VideoKind) -> Unit,
    /** Slow-motion rates this camera records (120, 240...); empty outside Slow motion. */
    val slowRates: List<Int> = emptyList(),
    val slowRate: Int = 0,
    val onSlowRate: (Int) -> Unit = {},
)

/** Slow-motion rates on offer: the high-speed rates of the chosen quality, or of any quality when it has none. */
internal object SlowRates {
    fun of(highSpeed: Map<VideoQuality, Set<Int>>?, quality: VideoQuality): List<Int> {
        val all = highSpeed.orEmpty()
        val rates = all[quality].orEmpty().ifEmpty { all.values.flatten().toSet() }
        return rates.filter { it > ExposurePlanner.MAX_NORMAL_FPS }.sorted()
    }

    /** "240 fps, 8x slower": how much slower the clip plays at 30 fps. */
    fun label(fps: Int): String = "$fps fps, ${fps / PLAYBACK_FPS}x slower"

    private const val PLAYBACK_FPS = 30
}

/** The slow-motion rate as one pill control, as on the stock camera's Slow motion mode. */
@Composable
private fun SlowRateQuick(rates: List<Int>, selected: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            "$selected",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = enabled, onClickLabel = "Change slow-motion speed, now ${SlowRates.label(selected)}") { open = true }
                .testTag("slow_rate")
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .rotateWithPhone(LocalIconRotation.current),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(22.dp), containerColor = CamColors.Card) {
            rates.forEach { fps ->
                DropdownMenuItem(
                    text = { Text(SlowRates.label(fps), color = if (fps == selected) CamColors.Accent else Color.White) },
                    onClick = { open = false; onSelect(fps) },
                )
            }
        }
    }
}

/** The capture type as one pill control: a short label that opens a menu of the choices. */
@Composable
private fun MultiFrameQuick(choice: MultiFrameChoice, enabled: Boolean, onSelect: (MultiFrame) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = choice.options.firstOrNull { it.first == choice.selected }?.second ?: choice.selected.label
    Box {
        Text(
            QuickLabels.short(label),
            color = if (choice.selected != MultiFrame.OFF) CamColors.Accent else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = enabled, onClickLabel = "Change capture type, now $label") { open = true }
                .testTag("capture_type")
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .rotateWithPhone(LocalIconRotation.current),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(22.dp), containerColor = CamColors.Card) {
            choice.options.forEach { (frame, name) ->
                DropdownMenuItem(
                    text = { Text(name, color = if (frame == choice.selected) CamColors.Accent else Color.White) },
                    onClick = { open = false; onSelect(frame) },
                )
            }
        }
    }
}

/** Normal / Time-lapse / Dual video as one pill control. */
@Composable
private fun VideoKindQuick(selected: VideoKind, enabled: Boolean, dualAvailable: Boolean, onSelect: (VideoKind) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val icon = when (selected) {
        VideoKind.NORMAL -> Icons.Outlined.Videocam
        VideoKind.TIME_LAPSE -> Icons.Outlined.Timelapse
        VideoKind.DUAL -> Icons.Outlined.CameraFront
    }
    Box {
        QuickIcon(icon, "Video type: ${selected.label}", active = selected != VideoKind.NORMAL, enabled = enabled, tag = "video_kind") { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(22.dp), containerColor = CamColors.Card) {
            VideoKind.entries.filter { it != VideoKind.DUAL || dualAvailable }.forEach { kind ->
                DropdownMenuItem(
                    text = { Text("${kind.label} video", color = if (kind == selected) CamColors.Accent else Color.White) },
                    onClick = { open = false; onSelect(kind) },
                )
            }
        }
    }
}

internal object QuickLabels {
    /** Short pill text for a capture type: "HDR merge" reads "HDR", "Phone Night" reads "Night". */
    fun short(label: String): String = when (label) {
        "HDR merge" -> "HDR"
        "Phone Night" -> "Night"
        "Night stack" -> "Stack"
        else -> label.substringBefore(' ')
    }
}

/**
 * The top row, as on the stock camera: nothing on the left, small status marks on the right
 * (what the session really runs, flash, photo size, timer, look, preset) and a warning mark when
 * there are notices, which opens them. Each mark is read once as one line.
 */
@Composable
private fun TopStatusRow(
    tags: List<String>,
    flashIcon: ImageVector?,
    flashOn: Boolean,
    megapixels: Int?,
    timerSeconds: Int,
    lookOn: Boolean,
    presetName: String?,
    notices: Int,
    looksOpen: Boolean,
    presetsOpen: Boolean,
    onLooks: () -> Unit,
    onPresets: () -> Unit,
    onNotices: () -> Unit,
) {
    val turn = LocalIconRotation.current
    val spoken = listOfNotNull(
        tags.joinToString(", ").ifEmpty { null },
        flashIcon?.let { if (flashOn) "flash on" else "flash off" },
        megapixels?.let { "$it megapixels" },
        if (timerSeconds > 0) "timer $timerSeconds seconds" else null,
        if (lookOn) "look on" else null,
        presetName?.let { "preset $it" },
    ).joinToString(", ")
    Row(
        modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.clearAndSetSemantics { contentDescription = "Status: $spoken" },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tags.forEach { StatusText(it, turn) }
            flashIcon?.let { Icon(it, null, tint = if (flashOn) CamColors.Accent else Color.White, modifier = Modifier.size(19.dp).rotateWithPhone(turn)) }
            megapixels?.let { StatusText("${it}M", turn) }
            if (timerSeconds > 0) StatusText("${timerSeconds}s", turn, accent = true)
        }
        // While the looks or presets panel is open its mark stays here, lit, as the way to close it
        // (the stock camera closes its filter panel from the same icon). Each mark has a full touch area.
        if (lookOn || looksOpen) {
            StatusMark(Icons.Outlined.AutoAwesome, if (looksOpen) "Hide looks" else "Show looks", turn, open = looksOpen, onClick = onLooks)
        }
        if (presetName != null || presetsOpen) {
            StatusMark(
                Icons.Outlined.PhotoFilter,
                if (presetsOpen) "Hide presets" else "Preset $presetName. Show presets",
                turn,
                open = presetsOpen,
                onClick = onPresets,
            )
        }
        if (notices > 0) {
            StatusMark(Icons.Outlined.WarningAmber, "Notices ($notices). Read them", turn, tag = "notices", onClick = onNotices)
        }
    }
}

/** A tappable mark in the top row: a 19 dp icon in a 36 dp round touch area, ringed while its panel is open. */
@Composable
private fun StatusMark(icon: ImageVector, description: String, turn: State<Float>, open: Boolean = false, tag: String? = null, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (open) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClickLabel = description, onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = CamColors.Accent, modifier = Modifier.size(19.dp).rotateWithPhone(turn))
    }
}

@Composable
private fun StatusText(text: String, turn: State<Float>, accent: Boolean = false) {
    Text(
        text,
        color = if (accent) CamColors.Accent else Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
        maxLines = 1,
        modifier = Modifier.rotateWithPhone(turn),
    )
}

/** The session's notices in full, with a way to the preset that causes them. */
@Composable
private fun NoticesDialog(lines: List<String>, onEditPreset: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notices") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { lines.forEach { Text(it, fontSize = 14.sp) } } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        dismissButton = { TextButton(onClick = { onDismiss(); onEditPreset() }) { Text("Edit preset") } },
        containerColor = CamColors.Card,
        shape = RoundedCornerShape(28.dp),
    )
}

/**
 * Photo size menu. Lists only the sizes the camera driver offers apps at the current aspect, and
 * says plainly what the largest one is, so a sensor's bigger native modes are never implied.
 */
@Composable
private fun ResolutionPicker(
    choices: List<PhotoSize>,
    targetMp: Int,
    bound: PhotoSize?,
    aspect: PhotoAspect,
    enabled: Boolean,
    hiRes: Boolean,
    onPick: (Int) -> Unit,
    onHiRes: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val largest = choices.first()
    val requested = requestedSize(choices, targetMp)
    val current = savedSize(choices, targetMp, bound, aspect)
    val largestSaved = PhotoResolutions.saved(largest, aspect)
    val hiResMp = com.presetcam.domain.stack.SuperResolution.scaleFor(largestSaved.width, largestSaved.height).let { scale ->
        (largestSaved.width * scale).toInt().toLong() * (largestSaved.height * scale).toInt() / 1_000_000
    }
    Box {
        Text(
            if (hiRes) "${hiResMp}M HR" else "${current.megapixels}M",
            color = if (hiRes || targetMp != PhotoResolutions.LARGEST) CamColors.Accent else Color.White,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    enabled = enabled,
                    onClickLabel = if (hiRes) "Change photo size, now Hi-Res $hiResMp megapixels" else "Change photo size, now ${current.megapixels} megapixels",
                ) { open = true }
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .rotateWithPhone(LocalIconRotation.current),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Hi-Res ${hiResMp}M  ·  4 frames merged", color = if (hiRes) CamColors.Accent else Color.Unspecified)
                        Text(
                            "Real detail from the hand's small movements, not upscaling. Takes longer to save; hold steady",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            modifier = Modifier.widthIn(max = 260.dp),
                        )
                    }
                },
                onClick = {
                    open = false
                    onHiRes()
                },
                modifier = Modifier.testTag("hiResSize"),
            )
            choices.forEachIndexed { index, size ->
                val value = if (index == 0) PhotoResolutions.LARGEST else size.megapixels
                val selected = !hiRes && size == requested
                val saved = PhotoResolutions.saved(size, aspect)
                DropdownMenuItem(
                    text = {
                        Text(
                            "${PhotoResolutions.label(saved)}  ·  ${saved.width}×${saved.height}" + if (size.highResolution) "  (slower)" else "",
                            color = if (selected) CamColors.Accent else Color.Unspecified,
                        )
                    },
                    onClick = {
                        open = false
                        onPick(value)
                    },
                )
            }
            Text(
                "Largest size this camera offers to apps: ${PhotoResolutions.label(largest)} (${largest.width}×${largest.height}). " +
                    "Larger sensor modes are not exposed to apps by this phone's camera driver.",
                fontSize = 12.sp,
                color = Color.Gray,
                modifier = Modifier.widthIn(max = 280.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Top-bar toggle. [active] (accent) means the feature is really on in the session; [dimmed] means it
 * cannot run in the current mode but stays tappable so the reason can be read.
 */
@Composable
private fun QuickIcon(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    dimmed: Boolean = false,
    tag: String? = null,
    onClick: () -> Unit,
) {
    val compact = LocalQuickCompact.current
    val turn = LocalIconRotation.current
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(if (compact) QUICK_ICON_SIZE_COMPACT else QUICK_ICON_SIZE).then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        val tint = when {
            active -> CamColors.Accent
            !enabled || dimmed -> Color.White.copy(alpha = DIMMED_ALPHA)
            else -> Color.White
        }
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(if (compact) 20.dp else 22.dp).rotateWithPhone(turn))
    }
}

/** What the bound session really runs: locked lens, Ultra HDR, HLG, video size and fps, RAW. */
private fun sessionTags(state: CameraUiState): List<String> {
    val active = state.active ?: return emptyList()
    val preset = state.plan?.preset ?: state.working
    val tags = buildList {
        active.lockedLensId?.let { id ->
            val lens = state.capabilities?.lenses?.firstOrNull { it.id == id }
            add(lens?.let { "${LensMap.label(it.zoomBase)}x lens locked" } ?: "Lens $id locked")
        }
        if (state.closeUp) add("Close-up")
        if (active.mirrored && preset.mode == CaptureMode.VIDEO) add("Mirrored")
        if (active.ultraHdr) add("Ultra HDR")
        if (preset.mode == CaptureMode.PHOTO && preset.photoFormat.includesRaw) add(if (preset.photoFormat == PhotoFormat.RAW) "RAW" else "RAW+JPEG")
        if (preset.mode == CaptureMode.VIDEO) {
            // What the session really runs (stream size and the camera's frame rate), not what the
            // preset asked for: Smooth 60 once said "FHD 60" while recording 30 fps (R5).
            val quality = active.videoSize?.let { BoundSession.sizeLabel(it.width, it.height) } ?: when (preset.video.quality) {
                VideoQuality.UHD -> "4K"
                VideoQuality.FHD -> "FHD"
                VideoQuality.HD -> "HD"
                VideoQuality.SD -> "SD"
            }
            add("$quality ${active.measuredFps ?: active.fps ?: preset.video.fps}")
            if (active.hlgVideo) add("HLG")
        }
    }
    return tags
}

@Composable
private fun SuggestionChip(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = CamColors.OnAccent,
        fontSize = 12.sp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(CamColors.Accent)
            .clickable(role = Role.Button, onClickLabel = text, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

internal enum class FocusEnhancerState { AUTO, AUTO_ACTIVE, FORCED, OFF }

@Composable
private fun ViewfinderCluster(
    suggestion: SceneSuggestion?,
    warnings: List<PlanWarning>,
    caveats: List<String>,
    limitsKey: String,
    /** Read inside [LiveStatusLine] only, so live 3A updates recompose just the status line. */
    status: (() -> Pair<String, String?>)?,
    showFocusEnhancer: Boolean,
    focusEnhancer: FocusEnhancerState,
    zoomStops: List<ZoomStop>,
    zoom: Float,
    strength: ExtensionStrength?,
    onStrength: (Int) -> Unit,
    retouch: RetouchSettings?,
    onRetouch: (RetouchSettings) -> Unit,
    slots: CustomSlotsState?,
    onSlotRecall: (Int) -> Unit,
    onSlotSave: (Int) -> Unit,
    auto: AutoDecision?,
    onAutoKeep: () -> Unit,
    onSuggestion: (String) -> Unit,
    smartChip: (@Composable () -> Unit)? = null,
    onFocusEnhancer: () -> Unit,
    onZoom: (Float) -> Unit,
    minZoom: Float = 1f,
    maxZoom: Float = 1f,
    /** Zoom from the fine ruler (no tick per step). */
    onFineZoom: (Float) -> Unit = onZoom,
    /** True while the zoom ruler is open (a zoom gesture), false when it closes. */
    onZoomGesture: (Boolean) -> Unit = {},
    /** False while the quick-settings pill holds the zoom row's place. */
    showZoom: Boolean = true,
    /** Brings the folded pill back; shown as a round button at the end of the zoom row. */
    onUnfold: (() -> Unit)? = null,
) {
    // Holding a zoom stop opens the fine ruler in its place; × or a stop below it closes it.
    var fine by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        suggestion?.let { hint -> SuggestionChip(hint.text) { onSuggestion(hint.presetId) } }
        // The smart camera's chip (scene suggestion or group focus) never stacks on a light-based hint.
        if (suggestion == null) smartChip?.invoke()
        strength?.let { StrengthSlider(it, onStrength) }
        retouch?.let { RetouchBar(it, onRetouch) }
        slots?.let { CustomSlots(it, onSlotRecall, onSlotSave) }
        auto?.let { AutoChip(it, onAutoKeep) }
        // Limits that change how the photo looks are listed in full, never folded behind "+N".
        val risks = warnings.filter { it.isResultRisk }
        val limits = caveats + risks.map { it.describe() }
        if (limits.isNotEmpty()) LimitsCard(key = limitsKey, lines = limits)
        status?.let { LiveStatusLine(it) }
        // The close-up mark shows only while a close-up is on, like the stock camera's flower.
        val closeUp = showFocusEnhancer && (focusEnhancer == FocusEnhancerState.AUTO_ACTIVE || focusEnhancer == FocusEnhancerState.FORCED)
        if (closeUp) FocusEnhancerChip(focusEnhancer, onFocusEnhancer)
        if (showZoom && (zoomStops.isNotEmpty() || onUnfold != null)) Box(Modifier.fillMaxWidth().heightIn(min = ZOOM_ROW_HEIGHT), contentAlignment = Alignment.Center) {
            if (fine && maxZoom > minZoom) {
                DisposableEffect(Unit) {
                    onZoomGesture(true)
                    onDispose { onZoomGesture(false) }
                }
                ZoomRuler(
                    stops = zoomStops,
                    current = zoom,
                    minZoom = minZoom,
                    maxZoom = maxZoom,
                    onZoom = onFineZoom,
                    onClose = { fine = false },
                )
            } else {
                if (zoomStops.isNotEmpty()) ZoomPills(stops = zoomStops, current = zoom, onSelect = onZoom, onLongPress = { fine = true })
            }
            if (onUnfold != null && !(fine && maxZoom > minZoom)) {
                RoundIconButton(Icons.Outlined.ExpandLess, "Show quick settings", Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).testTag("quick_unfold"), onUnfold)
            }
        }
    }
}

/**
 * Focus enhancer chip: Auto (switches to a closer-focusing lens by itself), lit while that
 * close-up is active, Close-up (forced on) or Off. Tapping cycles Auto -> Close-up -> Off.
 */
@Composable
private fun FocusEnhancerChip(state: FocusEnhancerState, onClick: () -> Unit) {
    val lit = state == FocusEnhancerState.AUTO_ACTIVE || state == FocusEnhancerState.FORCED
    val label = when (state) {
        FocusEnhancerState.AUTO -> "Focus enhancer: Auto"
        FocusEnhancerState.AUTO_ACTIVE -> "Close-up (auto)"
        FocusEnhancerState.FORCED -> "Close-up: On"
        FocusEnhancerState.OFF -> "Focus enhancer: Off"
    }
    val next = when (state) {
        FocusEnhancerState.AUTO, FocusEnhancerState.AUTO_ACTIVE -> "Force close-up on"
        FocusEnhancerState.FORCED -> "Turn the focus enhancer off"
        FocusEnhancerState.OFF -> "Turn the focus enhancer on (automatic)"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (lit) CamColors.Accent else CamColors.Scrim)
            .clickable(onClickLabel = next, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics {
                contentDescription = when (state) {
                    FocusEnhancerState.AUTO -> "Focus enhancer on: switches to a closer-focusing lens when the subject is too close"
                    FocusEnhancerState.AUTO_ACTIVE -> "Close-up active: subject closer than this lens can focus"
                    FocusEnhancerState.FORCED -> "Close-up on. The camera picks the lens that can focus this close"
                    FocusEnhancerState.OFF -> "Focus enhancer off"
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (state == FocusEnhancerState.OFF) Icons.Outlined.CenterFocusWeak else Icons.Outlined.CenterFocusStrong,
            contentDescription = null,
            tint = if (lit) CamColors.OnAccent else Color.White.copy(alpha = if (state == FocusEnhancerState.OFF) 0.6f else 1f),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.size(4.dp))
        Text(label, color = if (lit) CamColors.OnAccent else Color.White, fontSize = 12.sp)
    }
}

/** The vendor extension's strength value (0..100); null means the phone's own default. */
internal data class ExtensionStrength(val label: String, val value: Int?)

/**
 * Live strength for Beauty / Portrait blur / Night. The value goes to the running extension
 * session as android.extension.strength, so the viewfinder shows the change without a rebind.
 */
@Composable
private fun StrengthSlider(strength: ExtensionStrength, onChange: (Int) -> Unit) {
    val value = strength.value ?: PresetOptions.MAX_EXTENSION_STRENGTH
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = 32.dp)
            .background(CamColors.Scrim, RoundedCornerShape(50))
            .padding(horizontal = 14.dp),
    ) {
        Text(
            "${strength.label} ${strength.value?.toString() ?: "auto"}",
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier.width(STRENGTH_LABEL_WIDTH),
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..PresetOptions.MAX_EXTENSION_STRENGTH.toFloat(),
            modifier = Modifier.weight(1f).semantics { contentDescription = "${strength.label} strength" },
        )
    }
}

/**
 * The preset's limits, open when the preset is chosen and folded to one line by a tap, so a
 * preset like Moon never reads as a guaranteed result.
 */
@Composable
private fun LimitsCard(key: String, lines: List<String>) {
    var open by remember(key) { mutableStateOf(true) }
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(CamColors.Scrim)
            .clickable(onClickLabel = if (open) "Fold the limits" else "Show the limits") { open = !open }
            .testTag("limits")
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = CamColors.Accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text(
                if (open) "Limits of this shot" else "Limits of this shot (${lines.size}), tap to read",
                color = CamColors.Accent,
                fontSize = 12.sp,
            )
        }
        if (open) {
            lines.take(MAX_LIMIT_LINES).forEach { line -> Text("• $line", color = Color.White, fontSize = 12.sp) }
        }
    }
}

private const val MAX_LIMIT_LINES = 4

/**
 * Notices about the running session (a fallback, a lower frame rate...). Folded it shows the first
 * notice and how many more; a tap opens the full list with an "Edit preset" action. Left alone it
 * shrinks to an icon and the count after [Notices.COMPACT_AFTER_MS], so it stops covering the
 * frame; a new set of notices shows the text again. Replaces the old "(+1)" chip, whose other
 * notices could not be read anywhere.
 */
@Composable
private fun NoticesChip(lines: List<String>, onEditPreset: () -> Unit) {
    var open by remember(lines) { mutableStateOf(false) }
    var compact by remember(lines) { mutableStateOf(false) }
    LaunchedEffect(lines, open) {
        if (open) return@LaunchedEffect
        delay(Notices.COMPACT_AFTER_MS)
        compact = true
    }
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(CamColors.Scrim)
            .animateContentSize(motionSpring())
            .clickable(onClickLabel = if (open) "Fold the notices" else "Read all notices") {
                open = !open
                compact = false
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("notices")
            .semantics {
                contentDescription = Notices.spoken(lines)
                stateDescription = if (open) "Open" else "Folded"
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = CamColors.Accent, modifier = Modifier.size(16.dp))
            if (!compact || open) {
                Spacer(Modifier.size(6.dp))
                Text(if (open) "Notices (${lines.size})" else Notices.folded(lines).orEmpty(), color = Color.White, fontSize = 12.sp)
            } else if (lines.size > 1) {
                Spacer(Modifier.size(4.dp))
                Text("${lines.size}", color = Color.White, fontSize = 12.sp)
            }
        }
        if (open) {
            lines.forEach { line -> Text("• $line", color = Color.White, fontSize = 12.sp) }
            Text(
                "Edit preset",
                color = CamColors.Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onEditPreset)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * The recording time. Its own accessibility node: the time shown ticks every second, but what
 * TalkBack hears (a polite live region) changes only every ten seconds ([RecordingClock]).
 * Reads the recording state itself, so the tick recomposes only this chip.
 */
@Composable
private fun RecordingTimer(recording: State<RecordingState>, modifier: Modifier) {
    val elapsed = (recording.value as? RecordingState.Recording)?.elapsedNanos ?: return
    val spoken = RecordingClock.spoken(elapsed)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(CamColors.Scrim)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("recording_timer")
            .clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(CamColors.Record))
        Spacer(Modifier.size(6.dp))
        Text(RecordingClock.display(elapsed), color = Color.White, fontSize = 14.sp)
    }
}

/** The 3A debug overlay, reading live 3A in its own scope (it changes about 30 times a second). */
@Composable
private fun LiveSensorInfo(live: State<Live3AState>) {
    Live3AOverlay(live.value)
}

/** The status line (lens, ISO, shutter), computed in its own scope from the live 3A state. */
@Composable
private fun LiveStatusLine(status: () -> Pair<String, String?>) {
    val (line, limit) = status()
    StatusLine(line, limit)
}

/** A round dark button with one icon, as the stock camera's flip and pill buttons. */
@Composable
private fun RoundIconButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val turn = LocalIconRotation.current
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(CamColors.RoundButton)
            .border(0.5.dp, Color.White.copy(alpha = 0.10f), CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp).rotateWithPhone(turn))
    }
}

/** QuickTake slide-to-zoom: share of the screen height that sweeps from the start zoom to the top. */
private const val QUICK_TAKE_UP_RANGE = 0.5f

/** Travel down (past the dead zone) to the widest lens: the finger starts near the bottom edge. */
private const val QUICK_TAKE_DOWN_RANGE_DP = 140f

/** Finger wobble ignored before zooming starts. */
private const val QUICK_TAKE_DEAD_ZONE_DP = 14f

/** How tightly the camera zoom follows the finger (critically damped). */
