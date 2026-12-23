package com.presetcam.ui

import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.presetcam.ui.halo.Ambience
import com.presetcam.ui.halo.AmbientLight
import com.presetcam.ui.halo.CameraControls
import com.presetcam.ui.halo.CaptureFlight
import com.presetcam.ui.halo.ControlsActions
import com.presetcam.ui.halo.ControlsSheet
import com.presetcam.ui.halo.ControlsState
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.FlashChoice
import com.presetcam.ui.halo.FocusLight
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.halo.HaloName
import com.presetcam.ui.halo.HaloRing
import com.presetcam.ui.halo.LightSlide
import com.presetcam.ui.halo.ModeDock
import com.presetcam.ui.halo.PhotoActions
import com.presetcam.ui.halo.PresetHalo
import com.presetcam.ui.halo.PresetSamples
import com.presetcam.ui.halo.PresetStyles
import com.presetcam.ui.halo.SHUTTER
import com.presetcam.ui.halo.ShutterGlyph
import com.presetcam.ui.halo.SceneLight
import com.presetcam.ui.halo.rememberHaloState
import com.presetcam.ui.halo.viewfinderGestures
import com.presetcam.ui.theme.Accents
import com.presetcam.ui.theme.LocalAccent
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
import androidx.compose.material3.Snackbar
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
import com.presetcam.ui.theme.CamShapes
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
import com.presetcam.ui.presets.PresetsActions
import com.presetcam.ui.presets.PresetsScreen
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
    // The Controls sheet over the lower part of the camera, closed until asked for.
    var showControls by rememberSaveable { mutableStateOf(false) }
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
    // Pro's dials show when Pro itself was chosen, not when a preset on the ring happens to fix a value.
    var proChosen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.mode) { if (!state.mode.isPro) proChosen = false }
    val screenMode = HaloRing.screenMode(state.mode, proChosen)
    val chooseMode: (ShootingMode) -> Unit = { mode ->
        proChosen = mode.isPro
        // Photo is already on screen when it only stands in for a preset's fixed values: keep them.
        if (mode != screenMode) viewModel.setShootingMode(mode)
    }
    val arranged = remember(state.availableModes, extras, screenMode) { arrangedModes(state.availableModes, extras, screenMode) }
    // MORE: the modes off the strip, as a grid over the panel above the shutter.
    val moreModes = remember(state.availableModes, extras) { com.presetcam.domain.extras.ModeOrder.more(state.availableModes, extras) }
    var showMore by rememberSaveable { mutableStateOf(false) }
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
    androidx.activity.compose.BackHandler(enabled = showLooks) { showLooks = false }
    androidx.activity.compose.BackHandler(enabled = showControls) { showControls = false }
    val currentModes by rememberUpdatedState(arranged)
    val currentMode by rememberUpdatedState(screenMode)
    val panoramaBusyNow by rememberUpdatedState(panoramaBusy)
    // The Halo: the presets on the shelf that fit this mode, on an arc around the shutter.
    val haloPresets = remember(state.visiblePresets, extras, state.selectedPresetId) {
        HaloRing.presets(shelfPresets(state.visiblePresets, extras, state.selectedPresetId), state.selectedPresetId)
    }
    val haloState = rememberHaloState(haloPresets, state.selectedPresetId)
    val shutterHold = remember { ShutterHoldState() }
    val haloShown = HaloRing.shows(screenMode) && !showLooks && !showMore
    val haloActive = haloShown && !isRecording && !panoramaBusy && !shutterHold.holding && state.burstCount == 0 && state.countdown == null
    val accent = when {
        screenMode.isPro -> Accents.Violet
        else -> PresetStyles.of(state.presets.firstOrNull { it.id == state.selectedPresetId } ?: preset).accent
    }

    // The ring's pictures: a photo of what each preset is for, through its own look.
    var orbPictures by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(haloPresets) {
        haloPresets.forEach { orbPictures = orbPictures + (it.id to PresetSamples.picture(context, it, PresetSamples.ORB_WIDTH)) }
    }
    // A small copy of the viewfinder feeds the light around the photo and behind the pages.
    LaunchedEffect(streaming, isRecording, powerPlan.frameSampleScale) {
        // Nothing extra runs while a video records: every bit of speed goes to the recording.
        if (!streaming || isRecording) return@LaunchedEffect
        while (true) {
            // The first frames after a rebind are often dark while the exposure settles.
            delay(HALO_FIRST_MS)
            copier.copy(HALO_FRAME_WIDTH)?.let { frame -> SceneLight.last = AmbientLight.of(frame) }
            delay(HALO_EVERY_MS * powerPlan.frameSampleScale)
        }
    }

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
    val proVideoMode = screenMode == ShootingMode.PRO_VIDEO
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
        pro = screenMode.isPro,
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

    var photoRect by remember { mutableStateOf(Rect.Zero) }
    var panelTop by remember { mutableFloatStateOf(0f) }
    var rootHeight by remember { mutableIntStateOf(0) }
    var galleryRect by remember { mutableStateOf(Rect.Zero) }
    // The focus ring's light slider: on until it fades, and what the light was before it was touched.
    var lightShown by remember { mutableStateOf(false) }
    var lightBefore by remember(state.selectedPresetId) { mutableStateOf<Int?>(null) }
    val canSlideLight = !preset.exposure.isManual && plan?.slowMotion != true && state.mode != ShootingMode.AUTO && !viewLocks.exposure
    val lockFocusLight: () -> Unit = {
        focusPoint?.let { at ->
            tick()
            smart.noteManualFocus()
            viewModel.lockAt(previewView.meteringPointFactory.createPoint(at.x, at.y))
        }
    }
    val swipePx = with(LocalDensity.current) { 72.dp.toPx() }
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val photoActions = remember(viewModel) { PhotoActions() }.apply {
        lightReady = lightShown && canSlideLight
        onTap = { tap ->
            // A new point starts from the preset's own light, not from the last slide.
            lightBefore?.let { before -> viewModel.updateWorking { it.copy(exposure = it.exposure.copy(evThirds = before)) } }
            lightBefore = null
            val plainFocus = {
                focusPoint = tap
                focusKey = System.nanoTime()
                lightShown = true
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
        onHold = { on ->
            if (!isRecording) {
                if (on) tick()
                viewModel.setCompare(if (on) com.presetcam.domain.CameraCompare.NORMAL else com.presetcam.domain.CameraCompare.NONE)
            }
        }
        onPinch = { factor ->
            val next = currentZoom * factor
            // R-047: a tick as the pinch passes each lens stop.
            if (hapticsOn && com.presetcam.domain.gesture.ZoomTick.crossed(currentZoom, next, lensStopsNow) != null) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            viewModel.setZoom(next)
        }
        onPinching = viewModel::zoomGesture
        onTurnStart = { modeTravel = 0f; if (haloActive) haloState.begin() }
        onTurn = { dx -> if (haloState.dragging) haloState.dragBy(dx) else modeTravel += dx }
        onTurnEnd = { velocity ->
            if (haloState.dragging) {
                haloPresets.getOrNull(haloState.release(velocity))?.let { if (it.id != state.selectedPresetId) viewModel.selectPreset(it.id) }
            } else if (!haloShown && abs(modeTravel) > swipePx && !isRecording && !panoramaBusyNow) {
                // Without the ring (Pro, Panorama) a sideways swipe changes the mode. The mode row
                // runs right to left in Arabic, so the next mode sits to the left there.
                val index = currentModes.indexOf(currentMode)
                val forward = (modeTravel < 0) != rtl
                currentModes.getOrNull(if (forward) index + 1 else index - 1)?.let { tick(); chooseMode(it) }
            }
        }
        onLightStart = {
            lightFrom = preset.exposure.evThirds
            if (lightBefore == null) lightBefore = lightFrom
        }
        onLight = { upPx ->
            val thirds = LightSlide.thirds(lightFrom, upPx / context.resources.displayMetrics.density)
            if (thirds != state.working.exposure.evThirds) {
                if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                viewModel.updateWorking { it.copy(exposure = it.exposure.copy(evThirds = thirds)) }
            }
        }
        onSwipeUp = { if (!isRecording && !panoramaBusyNow) { tick(); showPresetBrowser = true } }
    }
    // Test tags double as resource ids, so UiAutomator finds "shutter", "thumbnail", "modes"... by id.
    // R-046: the controls over the viewfinder follow the phone's text size up to 1.3x, so they don't clip.
    CompositionLocalProvider(LocalIconRotation provides iconTurn, LocalDensity provides com.presetcam.ui.components.cappedTextDensity(), LocalAccent provides accent) {
    Box(Modifier.fillMaxSize().onSizeChanged { rootHeight = it.height }.background(CamColors.Ink).semantics { testTagsAsResourceId = true }) {
        // Layer 1: viewfinder. 3:4 sits under the quick bar like the stock camera; 9:16 is centred full-bleed.
        Box(
            modifier = Modifier
                .then(
                    if (tall) {
                        Modifier.align(Alignment.Center)
                    } else {
                        // Shorter shapes (1:1) sit in the middle of the space 3:4 takes, so nothing below moves.
                        val slot = LocalConfiguration.current.screenWidthDp.dp * (4f / 3f - 1f / viewfinderRatio) / 2f
                        Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = QUICK_BAR_HEIGHT + maxOf(slot, 0.dp))
                    },
                )
                .fillMaxWidth()
                .aspectRatio(if (tall) 9f / 16f else viewfinderRatio)
                .onGloballyPositioned { photoRect = it.boundsInRoot() }
                .viewfinderGestures(photoActions),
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
                                add(CustomAccessibilityAction("Next mode: ${next.label}") { chooseMode(next); true })
                            }
                            currentModes.getOrNull(index - 1)?.let { previous ->
                                add(CustomAccessibilityAction("Previous mode: ${previous.label}") { chooseMode(previous); true })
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
                active = screenMode.isPro && streaming,
                video = proVideoMode,
                sample = { copier.copy(MONITOR_FRAME_WIDTH) },
                levels = proLevels,
                audioInput = proInput,
                status = if (proSaving) "Mixing pro audio" else null,
            )
            GridOverlay(assistant.grid)
            if (preset.options.socialGuides && isVideo) SafeZoneGuides()
            if (showLevel) LevelIndicator(roll)
            FocusLight(
                position = focusPoint,
                key = focusKey,
                evThirds = if (canSlideLight) state.working.exposure.evThirds else null,
                onLock = lockFocusLight,
                onGone = { lightShown = false },
            )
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

        // The light around the photo, with an opening for it (and its rounded corners).
        Ambience(SceneLight.last, opening = { photoRect }, corner = PHOTO_CORNER)

        // Layer 2: controls.
        Column(Modifier.fillMaxSize()) {
            val noticeLines = BoundSession.warnings(
                planned = plan?.warnings.orEmpty(),
                plannedFps = plan?.preset?.takeIf { it.mode == CaptureMode.VIDEO }?.video?.fps,
                boundFps = state.active?.let { it.measuredFps ?: it.fps },
                timeLapse = state.active?.timeLapse == true,
                plannedQuality = plan?.preset?.takeIf { it.mode == CaptureMode.VIDEO }?.video?.quality,
                boundQuality = state.active?.videoSize?.let { BoundSession.qualityOf(it.width, it.height) },
            ).filterNot { it.isResultRisk }.map { it.describe() }
            val flash = FlashChoice.of(preset.options, assistant, hasFlash = caps?.hasFlash == true, front = state.facing == LensFacing.FRONT, video = isVideo)
            // The top row: only small status marks on the right, as on the stock camera. It keeps
            // its height, so the 3:4 viewfinder under it never moves.
            Box(Modifier.fillMaxWidth().statusBarsPadding().height(QUICK_BAR_HEIGHT)) {
                val sizes = caps?.photoSizes?.let { PhotoResolutions.choices(it, assistant.photoAspect) }.orEmpty()
                TopStatusRow(
                    tags = sessionTags(state),
                    megapixels = if (!isVideo && sizes.isNotEmpty()) PhotoSizes.saved(sizes, assistant.photoMegapixels, state.active?.photoSize, assistant.photoAspect).megapixels else null,
                    timerSeconds = if (isVideo) 0 else preset.options.timerSeconds,
                    lookOn = looksUsable && (preset.look != Look.NONE || !preset.filter.isIdentity),
                    // With the ring on screen the preset is named under the photo instead.
                    presetName = if (haloShown) null else state.presets.firstOrNull { it.id == state.selectedPresetId }?.name,
                    notices = noticeLines.size,
                    looksOpen = showLooks,
                    onLooks = { tick(); showLooks = !showLooks },
                    onPresets = { tick(); if (!isRecording) showPresetBrowser = true },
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
                zoomStops = if (caps != null && caps.zoomStops.size > 1 && !screenMode.isPro) caps.zoomStops else emptyList(),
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
                slots = if (screenMode == ShootingMode.PRO && !isRecording) {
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
                start = if (flash != null && !screenMode.isPro) {
                    {
                        GlassButton(
                            icon = if (flash.on) Duo.Lightning else Duo.LightningSlash,
                            label = "${flash.label} for this preset",
                            modifier = Modifier.testTag("flash"),
                            tint = if (flash.on) accent else Color.White,
                        ) { tick(); viewModel.updateWorking { it.copy(options = it.options.copy(flash = flash.next).normalized()) } }
                    }
                } else {
                    null
                },
                end = if (!screenMode.isPro) {
                    { GlassButton(Duo.SlidersHorizontal, "Show controls", Modifier.testTag("quick_unfold"), enabled = !isRecording) { tick(); showControls = true } }
                } else {
                    null
                },
                // At rest it lies on the photo's lower edge; an open panel pushes it up.
                modifier = Modifier.padding(bottom = with(LocalDensity.current) { (panelTop - photoRect.bottom).coerceAtLeast(0f).toDp() }),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { panelTop = it.positionInRoot().y }
                    // Over a 9:16 picture the controls need their own shade; beside 3:4 the ambient light has it.
                    .then(if (tall) Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, CamColors.Ink.copy(alpha = 0.7f)))) else Modifier)
                    .navigationBarsPadding(),
            ) {
                if (showMore) {
                    MoreModesPanel(
                        modes = moreModes,
                        current = screenMode,
                        onSelect = { mode -> tick(); showMore = false; chooseMode(mode) },
                        onAddToStrip = { mode -> tick(); extrasCtl.update { com.presetcam.domain.extras.ModeOrder.toggle(it, mode) } },
                        onEdit = { showModeOrder = true },
                    )
                } else {
                if (screenMode.isPro && caps != null) {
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
                        GlassButton(
                            Duo.SlidersHorizontal,
                            "Show controls",
                            Modifier.align(Alignment.CenterStart).padding(start = 18.dp).testTag("quick_unfold"),
                            enabled = !isRecording,
                        ) { tick(); showControls = true }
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
                if (showLooks && (applied || state.compareReference != null) && !isRecording) {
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
                }
                }
                // QuickTake, as on the iPhone: hold the shutter in photo mode to record, slide up to
                // zoom (down to zoom out); the take ends when the finger lifts.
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
                if (haloShown) {
                    HaloName(
                        haloPresets, haloState, compact = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP,
                        onOpen = { if (haloActive) { tick(); showPresetBrowser = true } },
                        modifier = Modifier.graphicsLayer { alpha = sideAlpha },
                    )
                }
                PresetHalo(
                    presets = haloPresets,
                    state = haloState,
                    pictures = orbPictures,
                    enabled = haloActive,
                    shown = haloShown && !isRecording && !shutterHold.holding,
                    onSelect = { if (it.id != state.selectedPresetId) { tick(); viewModel.selectPreset(it.id) } },
                    onTick = tick,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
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
                        size = SHUTTER,
                        ring = accent,
                        core = SHUTTER_CORE,
                        glyph = if (haloShown) {
                            { ShutterGlyph(haloPresets, haloState) }
                        } else {
                            null
                        },
                    )
                }
                // Gallery, modes and flip, always in the same place.
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                    Box(Modifier.onGloballyPositioned { galleryRect = it.boundsInRoot() }.graphicsLayer { alpha = sideAlpha }) {
                        GalleryThumbnail(
                            uri = last,
                            onLongClick = if (last != null) openInGallery else null,
                            showEditBadge = false,
                            finishing = finishing,
                            preview = mergePreview,
                        ) { onOpenGallery(last) }
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ModeDock(
                            modes = arranged,
                            current = screenMode,
                            enabled = !isRecording && !panoramaBusy,
                            moreOpen = showMore,
                            onSelect = { tick(); showMore = false; chooseMode(it) },
                            onMore = { tick(); showLooks = false; showMore = !showMore },
                            onArrange = { showModeOrder = true },
                            modifier = Modifier.graphicsLayer { alpha = sideAlpha },
                        )
                    }
                    // The flip turns half a circle each time it is used, like the stock camera's.
                    var flips by remember { mutableIntStateOf(0) }
                    val spin by animateFloatAsState(flips * 180f, motionTween(Motion.MEDIUM_MS), label = "flip")
                    GlassButton(
                        icon = Duo.CameraRotate,
                        label = if (state.facing == LensFacing.BACK) "Switch to front camera" else "Switch to back camera",
                        modifier = Modifier.graphicsLayer { alpha = sideAlpha; rotationZ = spin }.testTag("switch_camera"),
                        enabled = state.hasFrontCamera && !isRecording,
                    ) { tick(); flips++; viewModel.switchFacing() }
                }
            }
        }

        CaptureFlight(state.captureFlash, grab = { copier.copy(FLIGHT_WIDTH) }, from = { photoRect }, to = { galleryRect })

        if (showControls) {
            // A tap on the photo above the sheet closes it.
            Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "Close controls") { showControls = false })
        }
        AnimatedVisibility(
            visible = showControls,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(motionTween(Motion.MEDIUM_MS, Motion.EmphasizedDecelerate)) { it } + fadeIn(motionTween(Motion.SHORT_MS)),
            exit = slideOutVertically(motionTween(Motion.SHORT_MS)) { it } + fadeOut(motionTween(Motion.SHORT_MS)),
        ) {
            val controls = ControlsState(
                assistant = assistant,
                preset = preset,
                flash = FlashChoice.of(preset.options, assistant, hasFlash = caps?.hasFlash == true, front = state.facing == LensFacing.FRONT, video = isVideo),
                video = isVideo,
                ultraHdrAvailable = caps?.supportsUltraHdr == true && preset.photoFormat == PhotoFormat.JPEG && state.mode == ShootingMode.PHOTO,
                rawAvailable = caps?.supportsRaw == true && caps.supportsRawPlusJpeg && (state.mode == ShootingMode.PHOTO || state.mode == ShootingMode.PRO),
                photoChoices = caps?.photoSizes?.let { PhotoResolutions.choices(it, assistant.photoAspect) }.orEmpty(),
                boundPhotoSize = state.active?.photoSize,
                looksOpen = showLooks,
                looksUsable = looksUsable,
                lookActive = looksUsable && (preset.look != Look.NONE || !preset.filter.isIdentity || preset.filter.intensity < 1f),
                multiFrame = MultiFrameChoice.of(state.mode, preset.multiFrame),
                videoKind = if (extrasContext.videoKinds) extras.videoKind else null,
                slowRates = if (state.mode == ShootingMode.SLOW_MOTION) SlowRates.of(caps?.highSpeedFps, preset.video.quality) else emptyList(),
                sensorInfo = showOverlay,
                soundForcedReason = remember { SoundPolicy.forcedBySystem(viewModel.systemPlaysShutterSound()) },
            )
            val controlActions = object : ControlsActions {
                override fun assistant(change: (AssistantSettings) -> AssistantSettings) { tick(); viewModel.updateAssistant(change) }
                override fun options(change: (PresetOptions) -> PresetOptions) { tick(); viewModel.updateWorking { it.copy(options = change(it.options).normalized()) } }
                override fun format(format: PhotoFormat) { tick(); viewModel.updateWorking { it.copy(photoFormat = format) } }
                override fun multiFrame(value: MultiFrame) { tick(); viewModel.setMultiFrame(value) }
                override fun videoKind(kind: VideoKind) { tick(); extrasCtl.update { it.copy(videoKind = kind) } }
                override fun slowRate(fps: Int) { tick(); viewModel.setSlowMotionRate(fps) }
                override fun looks() { tick(); showControls = false; showMore = false; showLooks = !showLooks }
                override fun presets() { tick(); showControls = false; showPresetBrowser = true }
                override fun sensorInfo() { tick(); showOverlay = !showOverlay }
                override fun editPreset() { showControls = false; viewModel.openEditor() }
                override fun sounds(on: Boolean) { tick(); viewModel.setAllSounds(on) }
                override fun message(text: String) = viewModel.showMessage(text)
            }
            ControlsSheet(
                segments = CameraControls.segments(controls, controlActions),
                items = CameraControls.items(controls, controlActions),
                onAllSettings = { showControls = false; onOpenSettings() },
                onClose = { showControls = false },
            )
        }

        AnimatedVisibility(
            visible = showPresetBrowser && !isRecording,
            enter = slideInVertically(motionTween(Motion.LONG_MS, Motion.EmphasizedDecelerate)) { it },
            exit = slideOutVertically(motionTween(Motion.MEDIUM_MS, Motion.EmphasizedAccelerate)) { it },
        ) {
            val planCtx = remember(assistant) { assistant.planContext() }
            val fitsScene = remember(suggestion, smartScene, state.presets) {
                val id = smartScene?.presetId ?: suggestion?.presetId
                state.presets.firstOrNull { it.id == id }
            }
            PresetsScreen(
                presets = state.presets,
                selectedId = state.selectedPresetId,
                fitsScene = fitsScene,
                capabilities = caps,
                capabilitiesFacing = if (state.facing == LensFacing.FRONT) CameraFacing.FRONT else CameraFacing.BACK,
                planContext = planCtx,
                actions = PresetsActions(
                    onSelect = { tick(); viewModel.selectPreset(it.id); showPresetBrowser = false },
                    onToggleFavourite = { p -> tick(); extrasCtl.update { PresetShelf.favouriteChanged(it, p, !p.favourite) }; viewModel.toggleFavourite(p.id) },
                    onNew = { tick(); viewModel.openEditor() },
                    onEdit = { tick(); viewModel.openEditor() },
                    onClose = { showPresetBrowser = false },
                ),
            )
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
        // Messages sit on the photo, above the zoom row, so they hide neither the controls nor the preset's name.
        val messageLift = with(LocalDensity.current) { (rootHeight - minOf(photoRect.bottom, panelTop)).coerceAtLeast(0f).toDp() } + MESSAGE_LIFT
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = messageLift)) { data ->
            Snackbar(data, shape = CamShapes.Card, containerColor = CamColors.Card, contentColor = Color.White, actionColor = accent)
        }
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

/** The status marks' row above the photo. */
private val QUICK_BAR_HEIGHT = 40.dp
private val PHOTO_CORNER = 36.dp
private val SHUTTER_CORE = 64.dp

/** Room for the zoom row under a message. */
private val MESSAGE_LIFT = 64.dp

/** Below this screen height the preset's second line makes room for the photo. */
private const val COMPACT_HEIGHT_DP = 740

/** The ambient light: one small copy of the viewfinder, refreshed this often. */
private const val HALO_FRAME_WIDTH = 96
private const val HALO_FIRST_MS = 350L
private const val HALO_EVERY_MS = 1_500L
private const val FLIGHT_WIDTH = 360

/** The zoom numbers' row; the pill takes the same place when it is open. */
private val ZOOM_ROW_HEIGHT = 52.dp
private const val DIMMED_ALPHA: Float = 0.4f
/** The looks filmstrip's source frame: small (each look is rendered from it), refreshed this often. */
private const val LOOK_FRAME_WIDTH = 120
private const val LOOK_FRAME_EVERY_MS = 2_500L
/** One accessibility "Zoom in" / "Zoom out" step: about a third of a stop, like one pinch notch. */
private const val ZOOM_STEP = 1.25f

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

/** Which photo size is picked and which one is really saved. */
internal object PhotoSizes {
    /** The size picked in the photo size menu ([PhotoResolutions.LARGEST] = the first). */
    fun requested(choices: List<PhotoSize>, targetMp: Int): PhotoSize =
        if (targetMp == PhotoResolutions.LARGEST) choices.first() else choices.firstOrNull { it.megapixels <= targetMp } ?: choices.last()

    /** The photo saved: the picked size (a larger bound stream is scaled down to it), cropped to the aspect. */
    fun saved(choices: List<PhotoSize>, targetMp: Int, bound: PhotoSize?, aspect: PhotoAspect): PhotoSize {
        val requested = requested(choices, targetMp)
        val streamed = if (bound != null && bound.pixels < requested.pixels) bound else requested
        return PhotoResolutions.saved(streamed, aspect)
    }
}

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
 * The top row: small status marks in the middle (what the session really runs, photo size, timer,
 * look, and the preset when the ring is hidden) and a warning mark when
 * there are notices, which opens them. Each mark is read once as one line.
 */
@Composable
private fun TopStatusRow(
    tags: List<String>,
    megapixels: Int?,
    timerSeconds: Int,
    lookOn: Boolean,
    presetName: String?,
    notices: Int,
    looksOpen: Boolean,
    onLooks: () -> Unit,
    onPresets: () -> Unit,
    onNotices: () -> Unit,
) {
    val turn = LocalIconRotation.current
    val spoken = listOfNotNull(
        tags.joinToString(", ").ifEmpty { null },
        megapixels?.let { "$it megapixels" },
        if (timerSeconds > 0) "timer $timerSeconds seconds" else null,
        if (lookOn) "look on" else null,
        presetName?.let { "preset $it" },
    ).joinToString(", ")
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.clearAndSetSemantics { contentDescription = "Status: $spoken" },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tags.forEach { StatusText(it, turn) }
            megapixels?.let { StatusText("${it}M", turn) }
            if (timerSeconds > 0) StatusText("${timerSeconds}s", turn, accent = true)
        }
        // While the looks or presets panel is open its mark stays here, lit, as the way to close it
        // (the stock camera closes its filter panel from the same icon). Each mark has a full touch area.
        if (lookOn || looksOpen) {
            StatusMark(Icons.Outlined.AutoAwesome, if (looksOpen) "Hide looks" else "Show looks", turn, open = looksOpen, onClick = onLooks)
        }
        if (presetName != null) {
            StatusMark(
                Icons.Outlined.PhotoFilter,
                "Preset $presetName. Show presets",
                turn,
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
    /** Controls at the two ends of the zoom row; null leaves the end empty. */
    start: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // Holding a zoom stop opens the fine ruler in its place; × or a stop below it closes it.
    var fine by remember { mutableStateOf(false) }
    Column(
        modifier.fillMaxWidth().padding(bottom = 10.dp),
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
        if (zoomStops.isNotEmpty() || start != null || end != null) Box(Modifier.fillMaxWidth().heightIn(min = ZOOM_ROW_HEIGHT), contentAlignment = Alignment.Center) {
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
            if (!(fine && maxZoom > minZoom)) {
                start?.let { Box(Modifier.align(Alignment.CenterStart).padding(start = 16.dp)) { it() } }
                end?.let { Box(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)) { it() } }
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
