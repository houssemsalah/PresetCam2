package com.presetcam.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.PointF
import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.camera.view.ScreenFlashView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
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
import com.presetcam.PresetCamApp
import com.presetcam.camera.ExtrasContext
import com.presetcam.camera.LensFacing
import com.presetcam.camera.Live3AState
import com.presetcam.camera.PanoramaPhase
import com.presetcam.camera.ProVideoContext
import com.presetcam.camera.RecordingState
import com.presetcam.camera.SmartContext
import com.presetcam.camera.ThermalLevel
import com.presetcam.domain.BoundSession
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.ExposureFormat
import com.presetcam.domain.ExposurePlan
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.ExtensionKind
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.FocusSetting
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
import com.presetcam.domain.VideoQuality
import com.presetcam.domain.ZoomStop
import com.presetcam.domain.auto.AutoDecision
import com.presetcam.domain.capture.SoundPolicy
import com.presetcam.domain.extras.HoldShutter
import com.presetcam.domain.extras.PresetShelf
import com.presetcam.domain.extras.VideoKind
import com.presetcam.domain.gesture.QuickTakeZoom
import com.presetcam.domain.isResultRisk
import com.presetcam.domain.planContext
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.FlashSetting
import com.presetcam.domain.settings.PhotoAspect
import com.presetcam.domain.settings.VideoStabilization
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.ui.components.AutoChip
import com.presetcam.ui.components.CaptureBlink
import com.presetcam.ui.components.CaptureExtrasChips
import com.presetcam.ui.components.CountdownBadge
import com.presetcam.ui.components.CustomSlots
import com.presetcam.ui.components.CustomSlotsState
import com.presetcam.ui.components.ExposureMonitorLayer
import com.presetcam.ui.components.FilterPanel
import com.presetcam.ui.components.FloatingShutter
import com.presetcam.ui.components.GalleryThumbnail
import com.presetcam.ui.components.GridOverlay
import com.presetcam.ui.components.GroupChip
import com.presetcam.ui.components.HighSpeedViewfinder
import com.presetcam.ui.components.HistogramView
import com.presetcam.ui.components.InfoTag
import com.presetcam.ui.components.LevelIndicator
import com.presetcam.ui.components.Live3AOverlay
import com.presetcam.ui.components.LocalIconRotation
import com.presetcam.ui.components.ModeOrderDialog
import com.presetcam.ui.components.MoreModesPanel
import com.presetcam.ui.components.MultiExposureBar
import com.presetcam.ui.components.MultiExposureGhost
import com.presetcam.ui.components.MultiFrameChoice
import com.presetcam.ui.components.Notices
import com.presetcam.ui.components.PanoramaGuide
import com.presetcam.ui.components.PeakingOverlay
import com.presetcam.ui.components.PostviewBadge
import com.presetcam.ui.components.ProMonitorToggles
import com.presetcam.ui.components.ProVideoSheet
import com.presetcam.ui.components.SafeZoneGuides
import com.presetcam.ui.components.SceneChip
import com.presetcam.ui.components.ShutterButton
import com.presetcam.ui.components.ShutterHoldState
import com.presetcam.ui.components.SnapshotButton
import com.presetcam.ui.components.StackBadge
import com.presetcam.ui.components.StartedEffect
import com.presetcam.ui.components.StatusLine
import com.presetcam.ui.components.TrackingOverlay
import com.presetcam.ui.components.ZoomPills
import com.presetcam.ui.components.ZoomRuler
import com.presetcam.ui.components.arrangedModes
import com.presetcam.ui.components.formatZoom
import com.presetcam.ui.components.rememberIconRotation
import com.presetcam.ui.components.rememberRollDegrees
import com.presetcam.ui.components.rotateWithPhone
import com.presetcam.ui.components.shelfPresets
import com.presetcam.ui.halo.Ambience
import com.presetcam.ui.halo.AmbientLight
import com.presetcam.ui.halo.CameraControls
import com.presetcam.ui.halo.CaptureFlight
import com.presetcam.ui.halo.CaptureInfo
import com.presetcam.ui.halo.ControlsActions
import com.presetcam.ui.halo.ControlsSheet
import com.presetcam.ui.halo.ControlsState
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.FaceFrames
import com.presetcam.ui.halo.FlashChoice
import com.presetcam.ui.halo.FocusLight
import com.presetcam.ui.halo.FormatPill
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.halo.GlassTag
import com.presetcam.ui.halo.HaloName
import com.presetcam.ui.halo.LiveStrength
import com.presetcam.ui.halo.LiveStrengthBar
import com.presetcam.ui.halo.HaloRing
import com.presetcam.ui.halo.HoldProgress
import com.presetcam.ui.halo.HoldStill
import com.presetcam.ui.halo.InfoFact
import com.presetcam.ui.halo.LightSlide
import com.presetcam.ui.halo.LightSources
import com.presetcam.ui.halo.ModeDock
import com.presetcam.ui.halo.OverPhotoChip
import com.presetcam.ui.halo.PhotoActions
import com.presetcam.ui.halo.PlainIconButton
import com.presetcam.ui.halo.PortraitKnob
import com.presetcam.ui.halo.PortraitKnobs
import com.presetcam.ui.halo.PresetHalo
import com.presetcam.ui.halo.PresetSamples
import com.presetcam.ui.halo.PresetStyles
import com.presetcam.ui.halo.ProDial
import com.presetcam.ui.halo.ProParam
import com.presetcam.ui.halo.ProScales
import com.presetcam.ui.halo.ProSides
import com.presetcam.ui.halo.ProValues
import com.presetcam.ui.halo.RecordingPill
import com.presetcam.ui.halo.RetouchFine
import com.presetcam.ui.halo.RetouchStyles
import com.presetcam.ui.halo.SHUTTER
import com.presetcam.ui.halo.SceneLight
import com.presetcam.ui.halo.ShutterGlyph
import com.presetcam.ui.halo.SoundPill
import com.presetcam.ui.halo.StrengthFine
import com.presetcam.ui.halo.SuggestionPill
import com.presetcam.ui.halo.putAway
import com.presetcam.ui.halo.rememberHaloState
import com.presetcam.ui.halo.viewfinderGestures
import com.presetcam.ui.presets.LookBrowser
import com.presetcam.ui.presets.PresetsActions
import com.presetcam.ui.presets.PresetsScreen
import com.presetcam.ui.theme.Accents
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.CamShapes
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.fingerSpring
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.rememberReduceMotion
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var strengthOpen by rememberSaveable { mutableStateOf(false) }
    // A new preset starts with its name showing again.
    LaunchedEffect(state.selectedPresetId) { strengthOpen = false }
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

    // Made on the application context, not the screen's. CameraX adds an observer holding the
    // PreviewView to the camera's state for each viewfinder request and takes it off only when
    // that request's surface is released, which can come after the screen is gone or not at all,
    // and the camera outlives every screen. On the screen's context such an observer kept the
    // closed screen in memory (LeakCanary on all three test phones, Dec 29: CameraStateAdapter ->
    // PreviewStreamStateObserver -> PreviewView.mContext -> destroyed MainActivity). PreviewView
    // takes its display and rotation from the window it is attached to, not from its context.
    val previewView = remember {
        PreviewView(context.applicationContext).apply {
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    // R-043: small viewfinder copies made off the main thread (getBitmap held it for about 118 ms each).
    // L10: they come from the GPU filter's shared analysis frame when it runs, else from one window
    // copy shared by every reader. The loops that read them run only while the screen is started
    // (StartedEffect), so none is still copying when the screen stops.
    val copier = remember(previewView) {
        com.presetcam.camera.ViewfinderCopier(previewView, (context.applicationContext as PresetCamApp).container.cameraEngine.viewfinderFrames)
    }
    DisposableEffect(copier) { onDispose { copier.close() } }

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
    // The mode asked for by name. Pro's dials and Portrait's knobs show only then, not when a preset
    // on the ring happens to fix a value or blur the background.
    var chosenMode by rememberSaveable { mutableStateOf<ShootingMode?>(null) }
    LaunchedEffect(state.mode) {
        if (chosenMode != state.mode && !(chosenMode?.isPro == true && state.mode.isPro)) chosenMode = null
    }
    val screenMode = HaloRing.screenMode(state.mode, proChosen = chosenMode?.isPro == true)
    val portraitControls = HaloRing.showsKnobs(screenMode, chosenMode)
    var portraitKnob by rememberSaveable { mutableStateOf<PortraitKnob?>(null) }
    var proParam by rememberSaveable { mutableStateOf(ProParam.SPEED) }
    var lightSources by rememberSaveable { mutableStateOf(false) }
    val chooseMode: (ShootingMode) -> Unit = { mode ->
        chosenMode = mode
        // Photo is already on screen when it only stands in for a preset's fixed values: keep them.
        if (mode != screenMode) viewModel.setShootingMode(mode)
    }
    val arranged = remember(state.availableModes, extras, screenMode) { arrangedModes(state.availableModes, extras, screenMode) }
    // MORE: the modes off the strip, as a grid over the panel above the shutter.
    val moreModes = remember(state.availableModes, extras) { com.presetcam.domain.extras.ModeOrder.more(state.availableModes, extras) }
    var showMore by rememberSaveable { mutableStateOf(false) }
    // Whether the preset page was opened with + (titled "New preset") or with Edit.
    var newPreset by rememberSaveable { mutableStateOf(false) }
    var showNotices by remember { mutableStateOf(false) }
    var noticesNow by remember { mutableStateOf(emptyList<String>()) }
    var showProTools by rememberSaveable { mutableStateOf(false) }
    // The looks filmstrip pictures each look on a small copy of what the camera sees, refreshed
    // every few seconds while it is open (and dropped when it closes).
    var lookFrame by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    StartedEffect(showLooks, streaming) {
        if (!showLooks || !streaming) {
            lookFrame = null
            return@StartedEffect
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
    // Light being gathered: the photo says how long to hold still and everything else steps aside.
    val hold = HoldProgress.parse(stackProgress)?.takeIf { screenMode == ShootingMode.NIGHT || it.frames >= HoldProgress.LONG_BURST }
    val phoneNight = preset.extension == ExtensionKind.NIGHT && state.busy && state.countdown == null &&
        state.active?.captureProgress == true && progress == null
    val gathering = hold != null || phoneNight
    val gathered by animateFloatAsState(hold?.gathered ?: 0f, motionTween(Motion.LONG_MS), label = "gathered")
    val haloShown = HaloRing.shows(screenMode) && !portraitControls && !showLooks && !showMore && !gathering
    val haloActive = haloShown && !isRecording && !panoramaBusy && !shutterHold.holding && state.burstCount == 0 && state.countdown == null
    // Style A ("Clean line", docs/v2-plus/STYLE-A.md): controls are white; colour comes only from the photos.
    val accent = Color.White

    // The ring's pictures: a photo of what each preset is for, through its own look.
    var orbPictures by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(haloPresets) {
        haloPresets.forEach { orbPictures = orbPictures + (it.id to PresetSamples.picture(context, it, PresetSamples.ORB_WIDTH)) }
    }
    // A small copy of the viewfinder feeds the light around the photo and behind the pages.
    StartedEffect(streaming, isRecording, powerPlan.frameSampleScale) {
        // Nothing extra runs while a video records: every bit of speed goes to the recording.
        if (!streaming || isRecording) return@StartedEffect
        while (true) {
            // The first frames after a rebind are often dark while the exposure settles.
            delay(HALO_FIRST_MS)
            copier.copy(HALO_FRAME_WIDTH)?.let { frame -> SceneLight.last = AmbientLight.of(frame) }
            delay(HALO_EVERY_MS * powerPlan.frameSampleScale)
        }
    }

    val tall = isVideo
    val viewfinderRatio = if (isVideo) 9f / 16f else assistant.photoAspect.width.toFloat() / assistant.photoAspect.height
    val showLevel = assistant.showLevel || preset.options.showLevel
    val roll = rememberRollDegrees(showLevel)

    // Live histogram from the viewfinder bitmap, about twice a second, only while it is on.
    var histogram by remember { mutableStateOf<Histogram?>(null) }
    // Pro always shows it: its dials are set by it.
    val wantHistogram = assistant.showHistogram || screenMode.isPro
    StartedEffect(wantHistogram, streaming) {
        histogram = null
        if (!wantHistogram || !streaming) return@StartedEffect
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
    StartedEffect(autoActive, streaming) {
        if (!autoActive || !streaming) return@StartedEffect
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
    // While a subject is tracked, follow it at the preview's pace (R 1.23.9): about 30 times a second,
    // each copy only as wide as the tracker reads (160 px), and no fixed sleep on top of the work. It
    // used to copy 320 px and then sleep 100 ms, so the box moved 6 to 8 times a second and lagged.
    StartedEffect(smartTracking != null, streaming) {
        if (smartTracking == null || !streaming) return@StartedEffect
        while (true) {
            val started = android.os.SystemClock.elapsedRealtime()
            val frame = copier.copy(SMART_TRACK_WIDTH)
            if (frame != null) smart.onTrackingFrame(frame, previewView.width, previewView.height, toBuffer)
            val budget = (SMART_TRACK_FRAME_MS * powerPlan.frameSampleScale).toLong()
            val spent = android.os.SystemClock.elapsedRealtime() - started
            delay((budget - spent).coerceAtLeast(SMART_TRACK_MIN_GAP_MS))
        }
    }
    // Scene recognition runs about once a second, only where a suggestion could be shown.
    val sceneSampling = smartSettings.sceneSuggestions && smart.canSuggest(smartContext)
    StartedEffect(sceneSampling) {
        if (!sceneSampling) return@StartedEffect
        while (true) {
            delay(SMART_SCENE_INTERVAL_MS)
            copier.copy(SMART_FRAME_WIDTH)?.let { frame -> smart.onSceneFrame(frame) }
        }
    }

    var photoRect by remember { mutableStateOf(Rect.Zero) }
    var panelTop by remember { mutableFloatStateOf(0f) }
    // The preset's name stays wholly under the photo: when the panel would reach the photo, its
    // second line goes; it comes back only once there is room for it again (no flicker between the two).
    var nameCompact by remember { mutableStateOf(false) }
    var rootHeight by remember { mutableIntStateOf(0) }
    var galleryRect by remember { mutableStateOf(Rect.Zero) }
    // The focus ring's light slider: on until it fades, and what the light was before it was touched.
    var lightShown by remember { mutableStateOf(false) }
    var lightBefore by remember(state.selectedPresetId) { mutableStateOf<Int?>(null) }
    var lightLive by remember(state.selectedPresetId) { mutableStateOf<Float?>(null) }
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
            lightLive = null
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
            val upDp = upPx / context.resources.displayMetrics.density
            lightLive = (lightFrom + upDp / LightSlide.DP_PER_EV * 3f).coerceIn(-LightSlide.MAX_EV_THIRDS.toFloat(), LightSlide.MAX_EV_THIRDS.toFloat())
            val thirds = LightSlide.thirds(lightFrom, upDp)
            if (thirds != state.working.exposure.evThirds) {
                if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                viewModel.updateWorking { it.copy(exposure = it.exposure.copy(evThirds = thirds)) }
            }
        }
        onSwipeUp = { if (!isRecording && !panoramaBusyNow) { tick(); showPresetBrowser = true } }
    }
    // Test tags double as resource ids, so UiAutomator finds "shutter", "thumbnail", "modes"... by id.
    // R-046: the controls over the viewfinder keep the design's text size, so they never clip or crowd.
    CompositionLocalProvider(LocalIconRotation provides iconTurn, LocalDensity provides com.presetcam.ui.components.cappedTextDensity(), LocalAccent provides accent) {
    val nameGapPx = with(LocalDensity.current) { NAME_GAP.toPx() }
    val nameLinePx = with(LocalDensity.current) { NAME_SECOND_LINE.toPx() }
    val tallNow by rememberUpdatedState(tall)
    LaunchedEffect(nameGapPx, nameLinePx) {
        snapshotFlow { panelTop - photoRect.bottom }.collect { gap ->
            if (tallNow || panelTop <= 0f || photoRect.height <= 0f) {
                nameCompact = false
            } else if (!nameCompact && gap < nameGapPx) {
                nameCompact = true
            } else if (nameCompact && gap >= nameGapPx + nameLinePx) {
                nameCompact = false
            }
        }
    }
    Box(Modifier.fillMaxSize().onSizeChanged { rootHeight = it.height }.background(CamColors.Ink).semantics { testTagsAsResourceId = true }) {
        // Layer 1: viewfinder. 3:4 sits under the quick bar like the stock camera; video is full-bleed.
        Box(
            modifier = Modifier
                .then(
                    if (tall) {
                        // The video fills the screen from its top edge, behind the time and the format.
                        Modifier.align(Alignment.TopCenter)
                    } else {
                        // Shorter shapes (1:1) sit in the middle of the space 3:4 takes, so nothing below moves.
                        val slot = LocalConfiguration.current.screenWidthDp.dp * (1f / SLOT_RATIO - 1f / viewfinderRatio) / 2f
                        Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = PHOTO_TOP + maxOf(slot, 0.dp))
                    },
                )
                .then(
                    if (!tall && viewfinderRatio < SLOT_RATIO) {
                        // Taller shapes keep the height 3:4 takes and get narrower.
                        Modifier.height(LocalConfiguration.current.screenWidthDp.dp / SLOT_RATIO).aspectRatio(viewfinderRatio, matchHeightConstraintsFirst = true)
                    } else {
                        Modifier.fillMaxWidth().aspectRatio(if (tall) 9f / 16f else viewfinderRatio)
                    },
                )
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
            // Style A: no discs behind the controls on the photo; its lower edge darkens softly so the
            // white zoom numbers and icons read over a white sky (ZoomPillContrastTest).
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(EDGE_SHADE_HEIGHT)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, CamColors.Ink.copy(alpha = com.presetcam.ui.components.VIEWFINDER_EDGE_SHADE)))),
            )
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
            if (showLevel) LevelIndicator(roll, levelColor = Color.White)
            FocusLight(
                position = focusPoint,
                key = focusKey,
                evThirds = if (canSlideLight) state.working.exposure.evThirds else null,
                onLock = lockFocusLight,
                onGone = { lightShown = false },
                liveThirds = lightLive,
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
            FaceFrames(
                active = portraitControls && streaming && !isRecording,
                everyMs = FACE_FRAME_INTERVAL_MS * powerPlan.frameSampleScale,
                frame = { copier.copy(SMART_FRAME_WIDTH) },
            )
            TrackingOverlay(smartTracking)
            CaptureBlink(state.captureFlash)
            CountdownBadge(state.countdown)
            PanoramaGuide(panorama)
            CaptureExtrasChips(motionLive, gestures, Modifier.align(Alignment.BottomStart).padding(10.dp))

            Column(
                // Under the recording time and the format while the picture fills the screen.
                Modifier.align(Alignment.TopStart).then(if (tall) Modifier.statusBarsPadding() else Modifier).putAway(gathering, if (gathering) 0f else 1f)
                    .padding(start = 16.dp, top = if (isVideo) VIDEO_TOP else 20.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showOverlay) LiveSensorInfo(live3AState)
                // In Pro the scope stack at the top right shows the RGB histogram and waveform; one histogram is enough.
                val scopesShown = screenMode.isPro && (proSettings.rgbHistogram || proSettings.waveform != com.presetcam.domain.video.WaveformMode.OFF)
                if (wantHistogram && !scopesShown) HistogramView(histogram)
                // Battery and heat care speaks first (it forecasts throttling); else the system's own heat note.
                (powerPlan.warning ?: thermal.warning)?.let { InfoTag(it, highlight = powerPlan.urgent || thermal >= ThermalLevel.SEVERE) }
                storage?.let { free ->
                    com.presetcam.domain.storage.StorageNote.text(free.freeBytes, free.shotsRemaining, free.low, isVideo, showOverlay)
                        ?.let { InfoTag(it, highlight = free.low) }
                }
            }
            PostviewBadge(postview, progress, Modifier.align(Alignment.TopEnd).padding(10.dp))
            if (!gathering) StackBadge(stackProgress, Modifier.align(Alignment.Center))
            if (assistant.floatingShutter && !isVideo) {
                FloatingShutter(
                    enabled = state.cameraReady && plan != null && !state.busy,
                    onClick = { viewModel.shutter(withAudio = audioGranted, source = com.presetcam.camera.ShutterSource.FLOATING_BUTTON) },
                )
            }
            if (!isVideo) MultiExposureGhost(multi?.preview, Modifier.fillMaxSize())
            if (quickTake && !isVideo) RecordingPill(recordingState, Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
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
            if (isVideo && !audioGranted) {
                InfoTag(
                    "Mic off · tap to allow",
                    Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(end = 16.dp, top = VIDEO_TOP)
                        .clickable(onClickLabel = "Allow the microphone", onClick = onRequestAudio)
                        .testTag("micOff"),
                )
            }
            if (screenMode == ShootingMode.PRO && caps?.supportsRaw == true && caps.supportsRawPlusJpeg) {
                val raw = preset.photoFormat.includesRaw
                OverPhotoChip("RAW", raw, Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 12.dp).testTag("pro_raw"), role = Role.Switch) {
                    tick()
                    viewModel.updateWorking { it.copy(photoFormat = if (raw) PhotoFormat.JPEG else PhotoFormat.RAW_JPEG) }
                }
            }
            AnimatedVisibility(gathering, enter = fadeIn(motionTween(Motion.SHORT_MS)), exit = fadeOut(motionTween(Motion.MEDIUM_MS))) { HoldStill(hold) }
        }

        // The light around the photo, with an opening for it (and its rounded corners).
        // A video starts at the screen's own edge, so its upper corners are not rounded.
        val roundedOff = with(LocalDensity.current) { if (tall) PHOTO_CORNER.toPx() else 0f }
        Ambience(SceneLight.last, opening = { photoRect.copy(top = photoRect.top - roundedOff) }, corner = PHOTO_CORNER)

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
            val presetName = state.presets.firstOrNull { it.id == state.selectedPresetId }?.name
            if (isVideo) {
                // The picture fills the screen, so the time and the format lie on it.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(CamColors.Ink.copy(alpha = 0.6f), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(top = 12.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        RecordingPill(recordingState)
                        if (!isRecording) {
                            PlainIconButton(
                                Duo.GearSix, "Camera settings",
                                Modifier.align(Alignment.CenterStart).padding(start = 4.dp).testTag("camera_settings"),
                                size = 48.dp, iconSize = 22.dp, onClick = { tick(); onOpenSettings() },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val facts = videoFacts(state)
                        if (facts.isNotEmpty()) FormatPill(facts)
                        if (noticeLines.isNotEmpty()) NoticesMark(noticeLines.size) { noticesNow = noticeLines; showNotices = true }
                    }
                }
            } else {
                // It keeps its height, so the 3:4 viewfinder under it never moves.
                // The design's photo starts 28 dp under the status bar; the row's 36 dp buttons may reach past it.
                Box(Modifier.fillMaxWidth().statusBarsPadding().height(PHOTO_TOP), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().requiredHeight(QUICK_BAR_HEIGHT)) {
                    val sizes = caps?.photoSizes?.let { PhotoResolutions.choices(it, assistant.photoAspect) }.orEmpty()
                    val aperture by remember { derivedStateOf { live3AState.value.aperture } }
                    val facts = when {
                        gathering -> listOfNotNull(presetName?.let { InfoFact(it, lit = true, spoken = "preset $it") }, hold?.let { InfoFact("${it.frames} frames") })
                        screenMode == ShootingMode.PRO -> proFacts(state, aperture)
                        portraitControls -> listOfNotNull(
                            InfoFact("Real skin texture kept").takeIf { preset.retouch.isNoOp || preset.retouch.texture >= KEPT_TEXTURE },
                        ) + lensFacts(state)
                        else -> photoFacts(
                            state,
                            ratio = assistant.photoAspect.label,
                            megapixels = if (sizes.isEmpty()) null else PhotoSizes.saved(sizes, assistant.photoMegapixels, state.active?.photoSize, assistant.photoAspect).megapixels,
                        )
                    }
                    TopStatusRow(
                        facts = facts,
                        // With the ring on screen the preset is named under the photo instead.
                        presetName = presetName.takeIf { !haloShown && !gathering && screenMode != ShootingMode.PRO },
                        lookOn = looksUsable && (preset.look != Look.NONE || !preset.filter.isIdentity),
                        notices = noticeLines.size,
                        looksOpen = showLooks,
                        onLooks = { tick(); showLooks = !showLooks },
                        onPresets = { tick(); if (!isRecording) showPresetBrowser = true },
                        onNotices = { noticesNow = noticeLines; showNotices = true },
                        onSettings = { tick(); onOpenSettings() }.takeIf { !gathering },
                    )
                }
                }
            }
            Spacer(Modifier.weight(1f))
            // Chips, status line and zoom sit directly above the control panel, so they move up
            // when the looks or pro panel opens instead of being covered by it.
            ViewfinderCluster(
                suggestion = suggestion?.let { hint ->
                    state.presets.firstOrNull { it.id == hint.presetId }?.let { offered ->
                        {
                            val style = PresetStyles.of(offered)
                            SuggestionPill(style.icon, hint.found, "Try ${offered.name}", Color.White, onUse = { tick(); viewModel.selectPreset(offered.id) })
                        }
                    }
                },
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
                zoomStops = if (caps != null && caps.zoomStops.size > 1) caps.zoomStops else emptyList(),
                zoom = preset.zoomRatio,
                strength = if (!portraitControls && preset.extension != ExtensionKind.NONE && state.active?.extensionStrength == true) {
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
                // Over the zoom row: what the open knob or the chosen value offers.
                above = when {
                    isRecording && !screenMode.isPro -> null
                    portraitKnob == PortraitKnob.SKIN && portraitControls -> {
                        { RetouchFine(preset.retouch, viewModel::setRetouch) }
                    }
                    portraitKnob == PortraitKnob.BLUR && portraitControls && state.active?.extensionStrength == true -> {
                        { StrengthFine(if (screenMode == ShootingMode.BEAUTY) "Beauty" else "Blur", preset.options.extensionStrength, viewModel::setExtensionStrength) }
                    }
                    screenMode.isPro && caps != null && lightSources && (proParam == ProParam.WB || proParam == ProParam.TINT) -> {
                        {
                            LightSources(proParam, preset, caps, onParam = { proParam = it }, onChange = { change -> tick(); viewModel.updateWorking(change) })
                        }
                    }
                    screenMode.isPro && proParam == ProParam.EV && plan?.manual != null -> {
                        { GlassTag("Set ISO or shutter to Auto to use EV") }
                    }
                    else -> null
                },
                middle = if (portraitControls) {
                    { RetouchStyles(preset.retouch, onChange = { tick(); viewModel.setRetouch(it) }) }
                } else {
                    null
                },
                below = if (screenMode.isPro && caps != null) {
                    {
                        ProValues(ProScales.values(preset, plan, caps, viewLocks), if (proParam == ProParam.TINT) ProParam.WB else proParam, onChoose = { tick(); proParam = it; lightSources = false })
                    }
                } else {
                    null
                },
                slots = if (screenMode == ShootingMode.PRO && showProTools && !isRecording) {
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
                smartChip = {
                    val scene = smartScene
                    val offered = scene?.let { s -> state.presets.firstOrNull { it.id == s.presetId } }
                    if (scene != null && offered != null) {
                        SceneChip(
                            scene = scene,
                            preset = offered,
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
                } else if (screenMode.isPro) {
                    {
                        GlassButton(
                            Duo.ChartBar,
                            if (showProTools) "Hide pro tools" else "Pro tools",
                            Modifier.testTag("pro_tools"),
                            tint = if (showProTools) accent else Color.White,
                        ) { tick(); showProTools = !showProTools }
                    }
                } else {
                    null
                },
                end = {
                    GlassButton(Duo.SlidersHorizontal, "Show controls", Modifier.testTag("quick_unfold"), enabled = !isRecording) { tick(); showControls = true }
                },
                // At rest it lies on the photo's lower edge; an open panel pushes it up.
                modifier = Modifier
                    .padding(bottom = with(LocalDensity.current) { (panelTop - photoRect.bottom).coerceAtLeast(0f).toDp() })
                    .putAway(gathering, if (gathering) 0f else 1f),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { panelTop = it.positionInRoot().y }
                    // Over a 9:16 picture the controls need their own shade; beside 3:4 the ambient light has it.
                    .then(if (tall) Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, CamColors.Ink.copy(alpha = 0.85f)))) else Modifier)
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
                if (haloShown && isRecording && !quickTake && isVideo) {
                    // While a video records, the sound going into it takes the preset name's place.
                    if (audioGranted && preset.video.audio) SoundPill(proVideo.levels.collectAsStateWithLifecycle(), Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp))
                } else if (haloShown) {
                    // The chosen preset's strength: a tap on its value swaps the name for a slider.
                    val strengthUsable = looksUsable && (state.working.look != Look.NONE || !state.working.filter.isIdentity)
                    val strength = LiveStrength.clamp(state.working.filter.intensity)
                    if (strengthOpen && strengthUsable) {
                        LiveStrengthBar(
                            value = strength,
                            onChange = viewModel::setLiveStrength,
                            onDone = { strengthOpen = false },
                            modifier = Modifier.graphicsLayer { alpha = sideAlpha },
                        )
                    } else {
                        HaloName(
                            haloPresets, haloState, compact = nameCompact,
                            onOpen = { if (haloActive) { tick(); showPresetBrowser = true } },
                            modifier = Modifier.graphicsLayer { alpha = sideAlpha },
                            strength = strength.takeIf { strengthUsable && haloActive },
                            onStrength = { tick(); strengthOpen = true },
                        )
                    }
                }
                val shutterButton: @Composable BoxScope.() -> Unit = {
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
                        size = if (isRecording && !quickTake) SHUTTER_RECORDING else if (screenMode.isPro) SHUTTER_PRO else SHUTTER,
                        ring = Color.White,
                        gathering = if (gathering) gathered else null,
                        core = SHUTTER_CORE,
                        glyph = {
                            val still = HaloRing.glyph(screenMode, gathering, portraitControls)
                            if (still == null && haloShown) {
                                ShutterGlyph(haloPresets, haloState)
                            } else {
                                DuoIcon(still ?: Duo.Camera, Modifier.rotateWithPhone(iconTurn), tint = CamColors.OnAccent, accent = accent, size = if (gathering) 36.dp else 30.dp)
                            }
                        },
                    )
                }
                if (screenMode.isPro && caps != null && !showLooks && !showMore) {
                    val live = remember(proParam, preset) { live3AState.value.let { ProScales.LiveNow(it.iso, it.exposureNanos) } }
                    val param = proParam.takeIf { it == ProParam.TINT || it in ProScales.params(caps) } ?: ProParam.EV
                    ProScales.of(param, preset, plan, caps, live)?.let { scale ->
                        ProDial(
                            scale,
                            onStop = { stop -> if (stop != scale.index) { tick(); viewModel.updateWorking(scale.apply(stop)) } },
                            sides = {
                                ProSides(
                                    param, preset, manualExposure = plan?.manual != null, locks = viewLocks, sourcesOpen = lightSources,
                                    onSources = { tick(); lightSources = !lightSources },
                                    onLocks = { ae, af -> tick(); viewModel.setLocks(exposure = ae, focus = af) },
                                    onParam = { proParam = it },
                                    onChange = { change -> tick(); viewModel.updateWorking(change) },
                                )
                            },
                            shutter = shutterButton,
                        )
                    }
                } else {
                    Box(Modifier.fillMaxWidth()) {
                        PresetHalo(
                            presets = haloPresets,
                            state = haloState,
                            pictures = orbPictures,
                            enabled = haloActive,
                            shown = haloShown && !isRecording && !shutterHold.holding,
                            onSelect = { if (it.id != state.selectedPresetId) { tick(); viewModel.selectPreset(it.id) } },
                            onTick = tick,
                            modifier = Modifier.padding(top = 8.dp),
                        ) { shutterButton() }
                        if (portraitControls && !isRecording && !gathering) {
                            PortraitKnobs(
                                retouch = preset.retouch,
                                strength = preset.options.extensionStrength,
                                strengthLabel = if (screenMode == ShootingMode.BEAUTY) "Beauty" else "Blur",
                                strengthWorks = state.active?.extensionStrength == true,
                                open = portraitKnob,
                                onOpen = { tick(); portraitKnob = if (portraitKnob == it) null else it },
                                onRetouch = viewModel::setRetouch,
                                onStrength = viewModel::setExtensionStrength,
                            )
                        }
                        if (isRecording && state.active?.videoSnapshots == true && !quickTake) {
                            SnapshotButton(
                                onClick = { tick(); extrasCtl.takeSnapshot(assistant.locationTags, assistant.shutterSound) },
                                modifier = Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 44.dp),
                            )
                        }
                    }
                }
                // Gallery, modes and flip, always in the same place.
                val dockAway = gathering || (isRecording && !quickTake)
                val dockAlpha by animateFloatAsState(if (dockAway) 0f else 1f, motionTween(Motion.SHORT_MS), label = "dock")
                Box(contentAlignment = Alignment.Center) {
                // Shown only once the dock has faded, so the two never draw over each other.
                if (dockAlpha < 0.5f) hold?.let { Text("Frame ${it.frame} of ${it.frames}", style = HaloType.Small, color = Color.White) }
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 10.dp).putAway(dockAway, dockAlpha),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
        }

        CaptureFlight(state.captureFlash, grab = { copier.copy(FLIGHT_WIDTH) }, from = { photoRect }, to = { galleryRect })

        if (showControls) {
            // A tap on the photo above the sheet closes it.
            // Hidden from screen readers: the sheet's own Close button and Back do this for them, and a
            // nameless full-screen button was what ControlLabelsTest found (R 1.23.17).
            Box(Modifier.fillMaxSize().clearAndSetSemantics { }.clickable(interactionSource = null, indication = null) { showControls = false })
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
                hiRes = com.presetcam.domain.stack.HiResPolicy.decide(
                    state.facing == LensFacing.FRONT,
                    preset.zoomRatio,
                    caps?.let { LensMap.servingLens(preset.zoomRatio, it.lenses) },
                    raw = caps?.supportsRaw == true && caps.supportsRawPlusJpeg,
                ),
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
                override fun editPreset() { showControls = false; newPreset = false; viewModel.openEditor() }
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
                    // The preset page takes the whole screen, so the presets page steps aside for it.
                    onNew = { tick(); newPreset = true; showPresetBrowser = false; viewModel.openEditor() },
                    onEdit = { tick(); newPreset = false; showPresetBrowser = false; viewModel.openEditor() },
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
        // Make or edit a preset: a page of its own over the camera (design 13).
        if (state.editorOpen) {
            PresetEditorSheet(state = state, viewModel = viewModel, isRecording = isRecording, title = if (newPreset) "New preset" else "Edit preset")
        }
        // Messages sit on the photo, above the zoom row, so they hide neither the controls nor the preset's name.
        val messageLift = with(LocalDensity.current) { (rootHeight - minOf(photoRect.bottom, panelTop)).coerceAtLeast(0f).toDp() } + MESSAGE_LIFT
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = messageLift)) { data ->
            Snackbar(data, shape = CamShapes.Card, containerColor = CamColors.Card, contentColor = Color.White, actionColor = accent)
        }
    }
    }

    if (showNotices) {
        NoticesDialog(lines = noticesNow, onEditPreset = { newPreset = false; viewModel.openEditor() }, onDismiss = { showNotices = false })
    }
    if (showModeOrder) {
        ModeOrderDialog(extras = extras, onChange = extrasCtl::update, onDismiss = { showModeOrder = false })
    }
    SelfTestOverlay(viewModel)
}

/** The status marks' row above the photo: 48 dp so the preset name is a full-size tap target (it was 40). */
private val QUICK_BAR_HEIGHT = 48.dp

/** Where the 3:4 photo starts under the status bar (design 02: 64 dp from the top, under a 36 dp status bar). */
private val PHOTO_TOP = 28.dp

/** The shape of the space under the quick bar: 3:4 fills it, other shapes sit inside it. */
private const val SLOT_RATIO = 3f / 4f
private val PHOTO_CORNER = 36.dp
private val SHUTTER_CORE = 64.dp
private val SHUTTER_PRO = 80.dp
private val SHUTTER_RECORDING = 96.dp

/** Below the recording time and the format, where the video picture is free. */
private val VIDEO_TOP = 114.dp

/** Retouch that keeps at least this much pore texture still shows real skin. */
private const val KEPT_TEXTURE = 50
private const val FACE_FRAME_INTERVAL_MS = 350L

/** Room for the zoom row under a message. */
private val MESSAGE_LIFT = 64.dp

/** Space kept between the photo's lower edge and the preset's name. */
private val NAME_GAP = 8.dp

/** The preset's second line (13/17 sp), which goes when the name would reach the photo. */
private val NAME_SECOND_LINE = 20.dp

/** The ambient light: one small copy of the viewfinder, refreshed this often. */
private const val HALO_FRAME_WIDTH = 96
private const val HALO_FIRST_MS = 350L
private const val HALO_EVERY_MS = 1_500L
private const val FLIGHT_WIDTH = 360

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
/** One tracking step per preview frame at 30 fps; the overlay glides between steps. */
private const val SMART_TRACK_FRAME_MS = 33L
private const val SMART_TRACK_MIN_GAP_MS = 4L
private const val SMART_TRACK_WIDTH = 320
private const val SMART_SCENE_INTERVAL_MS = 700L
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
 * The line above the photo: what it will be ("3:4 · Ultra HDR · 12 MP"), the preset when the ring
 * does not name it, and marks for the looks and for notices.
 */
@Composable
private fun TopStatusRow(
    facts: List<InfoFact>,
    presetName: String?,
    lookOn: Boolean,
    notices: Int,
    looksOpen: Boolean,
    onLooks: () -> Unit,
    onPresets: () -> Unit,
    onNotices: () -> Unit,
    onSettings: (() -> Unit)? = null,
) {
    Box(Modifier.fillMaxSize()) {
    // Settings sit one tap away at the top left, where Samsung's camera keeps its gear.
    if (onSettings != null) {
        PlainIconButton(
            Duo.GearSix, "Camera settings",
            Modifier.align(Alignment.CenterStart).padding(start = 4.dp).testTag("camera_settings"),
            size = 48.dp, iconSize = 22.dp, onClick = onSettings,
        )
    }
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = if (onSettings != null) 56.dp else 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (presetName != null) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onPresets)
                    .semantics { contentDescription = "Preset $presetName. Show presets" }
                    .padding(start = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Text(presetName, style = HaloType.Micro, color = LocalAccent.current, maxLines = 1) }
            if (facts.isNotEmpty()) Text("·", style = HaloType.Micro, color = CamColors.TextFaint)
        }
        if (facts.isNotEmpty()) CaptureInfo(facts, Modifier.weight(1f, fill = false))
        // While the looks are open their mark stays here, lit, as the way to close them.
        if (lookOn || looksOpen) {
            PlainIconButton(
                Duo.MagicWand, if (looksOpen) "Hide looks" else "Show looks",
                Modifier.background(if (looksOpen) CamColors.GlassHigh else Color.Transparent, CircleShape),
                accent = LocalAccent.current, size = 48.dp, iconSize = 18.dp, onClick = onLooks,
            )
        }
        if (notices > 0) NoticesMark(notices, onNotices)
    }
    }
}

/** A warning mark that opens the session's notices. */
@Composable
private fun NoticesMark(count: Int, onClick: () -> Unit) {
    PlainIconButton(Duo.Warning, "Notices ($count). Read them", Modifier.testTag("notices"), tint = CamColors.Accent, size = 48.dp, iconSize = 18.dp, onClick = onClick)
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

/** The lens facts that change what the photo or video will be: a locked lens, a close-up. */
private fun lensFacts(state: CameraUiState): List<InfoFact> = buildList {
    state.active?.lockedLensId?.let { id ->
        val lens = state.capabilities?.lenses?.firstOrNull { it.id == id }
        // R 1.23.24 (phone self-test UX-CAM-TEXT): "1x lens locked" didn't fit its box; the short
        // label shows and the full words are spoken.
        val name = lens?.let { "${LensMap.label(it.zoomBase)}x" } ?: "Lens $id"
        add(InfoFact("$name lock", spoken = "$name lens locked"))
    }
    if (state.closeUp) add(InfoFact("Close-up", lit = true))
}

/** What the photo will be, as the bound session really takes it. */
private fun photoFacts(state: CameraUiState, ratio: String, megapixels: Int?): List<InfoFact> {
    val preset = state.plan?.preset ?: state.working
    return buildList {
        val light = preset.exposure.evThirds
        if (light != 0 && !preset.exposure.isManual) add(InfoFact("Light ${ProScales.ev(light)}", lit = true))
        add(InfoFact(ratio, spoken = "shape $ratio"))
        when {
            preset.photoFormat == PhotoFormat.RAW -> add(InfoFact("RAW", lit = true))
            preset.photoFormat.includesRaw -> add(InfoFact("RAW+JPEG", lit = true))
            state.active?.ultraHdr == true -> add(InfoFact("Ultra HDR"))
        }
        megapixels?.let { add(InfoFact("$it MP", spoken = "$it megapixels")) }
        if (preset.options.timerSeconds > 0) add(InfoFact("${preset.options.timerSeconds} s timer", lit = true, spoken = "timer ${preset.options.timerSeconds} seconds"))
        addAll(lensFacts(state))
    }
}

/** Pro's line: the set-up in use, the focal length and the lens's opening. */
private fun proFacts(state: CameraUiState, aperture: Float?): List<InfoFact> = buildList {
    val preset = state.plan?.preset ?: state.working
    (1..CameraViewModel.CUSTOM_SLOTS).firstOrNull { CameraViewModel.customSlotId(it) == state.selectedPresetId }?.let { add(InfoFact("C$it", lit = true, spoken = "set-up C$it")) }
    state.capabilities?.equivalentFocalMmAt1x?.takeIf { it > 0f }?.let {
        val mm = (it * preset.zoomRatio).roundToInt()
        add(InfoFact("$mm mm", spoken = "$mm millimetres"))
    }
    aperture?.takeIf { it > 0f }?.let { add(InfoFact(String.format(Locale.US, "f/%.1f", it))) }
    if (preset.options.timerSeconds > 0) add(InfoFact("${preset.options.timerSeconds} s timer", lit = true))
    addAll(lensFacts(state))
}

/**
 * What the video session really runs (stream size and the camera's frame rate), not what the preset
 * asked for: Smooth 60 once said "FHD 60" while recording 30 fps (R5).
 */
private fun videoFacts(state: CameraUiState): List<InfoFact> {
    val active = state.active ?: return emptyList()
    val preset = state.plan?.preset ?: state.working
    return buildList {
        val quality = active.videoSize?.let { BoundSession.sizeLabel(it.width, it.height) } ?: when (preset.video.quality) {
            VideoQuality.UHD -> "4K"
            VideoQuality.FHD -> "FHD"
            VideoQuality.HD -> "HD"
            VideoQuality.SD -> "SD"
        }
        add(InfoFact("$quality ${active.measuredFps ?: active.fps ?: preset.video.fps}"))
        if (active.hlgVideo) add(InfoFact("HLG", lit = true))
        when (active.stabilization) {
            VideoStabilization.STANDARD -> add(InfoFact("Steady"))
            VideoStabilization.SUPER_STEADY -> add(InfoFact("Super steady"))
            VideoStabilization.OFF -> Unit
        }
        if (active.mirrored) add(InfoFact("Mirrored"))
        addAll(lensFacts(state))
    }
}

internal enum class FocusEnhancerState { AUTO, AUTO_ACTIVE, FORCED, OFF }

@Composable
private fun ViewfinderCluster(
    suggestion: (@Composable () -> Unit)?,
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
    /** Fine settings over the zoom row, as an open knob's sliders. */
    above: (@Composable () -> Unit)?,
    /** Takes the middle of the zoom row, which then moves up a line. */
    middle: (@Composable () -> Unit)?,
    /** Lies on the photo's lower edge, under the zoom row. */
    below: (@Composable () -> Unit)?,
    slots: CustomSlotsState?,
    onSlotRecall: (Int) -> Unit,
    onSlotSave: (Int) -> Unit,
    auto: AutoDecision?,
    onAutoKeep: () -> Unit,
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
        suggestion?.invoke()
        // The smart camera's chip (scene suggestion or group focus) never stacks on a light-based hint.
        if (suggestion == null) smartChip?.invoke()
        strength?.let { StrengthFine(it.label, it.value, onStrength) }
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
        above?.invoke()
        val zoomControl: @Composable () -> Unit = {
            if (fine && maxZoom > minZoom) {
                DisposableEffect(Unit) {
                    onZoomGesture(true)
                    onDispose { onZoomGesture(false) }
                }
                ZoomRuler(stops = zoomStops, current = zoom, minZoom = minZoom, maxZoom = maxZoom, onZoom = onFineZoom, onClose = { fine = false })
            } else if (zoomStops.isNotEmpty()) {
                ZoomPills(stops = zoomStops, current = zoom, onSelect = onZoom, onLongPress = { fine = true })
            }
        }
        if (middle != null) zoomControl()
        Box(Modifier.fillMaxWidth().heightIn(min = ZOOM_ROW_HEIGHT), contentAlignment = Alignment.Center) {
            if (middle != null) middle() else zoomControl()
            if (middle != null || !(fine && maxZoom > minZoom)) {
                start?.let { Box(Modifier.align(Alignment.CenterStart).padding(start = 16.dp)) { it() } }
                end?.let { Box(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)) { it() } }
            }
        }
        below?.invoke()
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
private val EDGE_SHADE_HEIGHT = 120.dp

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

/** QuickTake slide-to-zoom: share of the screen height that sweeps from the start zoom to the top. */
private const val QUICK_TAKE_UP_RANGE = 0.5f

/** Travel down (past the dead zone) to the widest lens: the finger starts near the bottom edge. */
private const val QUICK_TAKE_DOWN_RANGE_DP = 140f

/** Finger wobble ignored before zooming starts. */
private const val QUICK_TAKE_DEAD_ZONE_DP = 14f

/** How tightly the camera zoom follows the finger (critically damped). */
