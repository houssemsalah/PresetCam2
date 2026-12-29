package com.presetcam.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.ui.components.CameraExtrasShootingRows
import com.presetcam.ui.components.CameraExtrasVideoRows
import com.presetcam.BuildConfig
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.extras.HoldShutter
import com.presetcam.domain.settings.FlashSetting
import com.presetcam.domain.settings.AntiBanding
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.CapturePriority
import com.presetcam.domain.settings.GridStyle
import com.presetcam.domain.settings.NoiseReduction
import com.presetcam.domain.settings.SettingsCatalog
import com.presetcam.domain.settings.Sharpening
import com.presetcam.domain.settings.UltraHdrPriority
import com.presetcam.domain.settings.VideoStabilization
import com.presetcam.domain.settings.PhotoAspect
import com.presetcam.domain.settings.VolumeKeyAction
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.presetcam.PresetCamApp
import com.presetcam.ui.CameraViewModel
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.Accents
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.halo.HaloMessages
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One UI-style settings: a large title that collapses into the toolbar as the list scrolls,
 * and grouped rounded cards. Every option maps to a real control (see [AssistantSettings]).
 */
@Composable
fun SettingsScreen(viewModel: CameraViewModel, onBack: () -> Unit, onOpenLab: () -> Unit, onOpenEditor: () -> Unit, onOpenImport: () -> Unit = {}, onOpenFullTest: () -> Unit = {}) {
    // Backup, sharing and battery opens over the settings (its own task's screen).
    var showBackup by rememberSaveable { mutableStateOf(false) }
    var showPresets by rememberSaveable { mutableStateOf(false) }
    if (showBackup) {
        BackupScreen(onBack = { showBackup = false })
        return
    }
    BackHandler(onBack = onBack)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val settings = state.assistant
    val caps = state.capabilities
    val update = viewModel::updateAssistant
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val counts by viewModel.diagnosticsCounts.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val smartCamera = remember(context) { (context.applicationContext as PresetCamApp).container.smartCamera }
    val smartSettings by smartCamera.settings.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    var exportingDiagnostics by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var confirmResetPresets by remember { mutableStateOf(false) }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val granted = result.values.any { it }
        update { it.copy(locationTags = granted) }
        if (!granted) viewModel.showMessage("Location tags need location permission")
    }
    var exportTarget by remember { mutableStateOf<CameraPreset?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) pendingImport = uris
    }
    val exportAllLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON_MIME)) { uri ->
        if (uri != null) viewModel.exportAll(uri)
    }
    val exportPresetLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON_MIME)) { uri ->
        val preset = exportTarget
        if (uri != null && preset != null) viewModel.exportPreset(uri, preset)
        exportTarget = null
    }
    // The preset list opens as its own screen over the settings; Back returns here.
    if (showPresets) {
        PresetManagerScreen(
            presets = presets,
            onBack = { showPresets = false },
            onExport = { preset ->
                exportTarget = preset
                exportPresetLauncher.launch("preset-${preset.name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-")}.json")
            },
            onDelete = { preset -> viewModel.deletePreset(preset.id) },
            onToggleFavourite = { preset -> viewModel.toggleFavourite(preset.id) },
        )
        return
    }
    val extractLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON_MIME)) { uri ->
        if (uri != null) viewModel.exportExtract(uri)
    }
    val extracting by viewModel.extracting.collectAsStateWithLifecycle()
    val diagnosticsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.exportDiagnostics(uri)
    }
    // Spec B-26: the inverse of the Flat look as a .cube LUT for grading in other editors.
    val cubeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            scope.launch {
                val written = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        val text = com.presetcam.domain.look.CubeLut.flatToStandard()
                        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.encodeToByteArray()) } != null
                    } catch (e: java.io.IOException) {
                        false
                    } catch (e: SecurityException) {
                        false
                    }
                }
                viewModel.showMessage(if (written) "Flat to standard LUT saved" else "Could not save the LUT")
            }
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        viewModel.dismissMessage()
    }

    // Search at the top (R 1.23.8): every row whose title, summary, group or choices hold all the words shows.
    var query by rememberSaveable { mutableStateOf("") }
    val hits = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(query) { hits.clear() }
    val search = remember(query) { SettingsSearch(query, hits) }

    CompositionLocalProvider(LocalAccent provides Color.White, LocalSettingsSearch provides search) {
    Column(Modifier.fillMaxSize().background(CamColors.Ink)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 16.dp).height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassButton(Duo.ArrowLeft, "Back", turnWithPhone = false, onClick = onBack)
            SettingsSearchField(query, onQuery = { query = it }, modifier = Modifier.weight(1f))
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).navigationBarsPadding()) {
            if (search.active && search.nothingFound) {
                item {
                    Text(
                        "No settings match \"${query.trim()}\"",
                        color = CamColors.TextSoft,
                        style = HaloType.Body,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
                    )
                }
            }
            if (!search.active) item {
                Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 20.dp)) {
                    Text("Your camera", color = Color.White, style = HaloType.Display, modifier = Modifier.semantics { heading() })
                    Text("Camera settings, presets and backup", color = CamColors.TextSoft, style = HaloType.Body)
                }
            }
            if (!search.active) item {
                // The places people go most, as tiles; every setting is still in the list below.
                YourCameraTiles(
                    presets = presets,
                    photoLine = listOf(
                        if (settings.photoMegapixels == 0) "Full size" else "${settings.photoMegapixels} MP",
                        if (settings.autoHdr) "HDR auto" else "HDR off",
                    ).joinToString(", "),
                    onPresets = { showPresets = true },
                    onPhoto = { scope.launch { listState.animateScrollToItem(SHOOTING_HEAD) } },
                    onVideo = { scope.launch { listState.animateScrollToItem(VIDEO_HEAD) } },
                    onGestures = { scope.launch { listState.animateScrollToItem(VIEWFINDER_HEAD) } },
                    onBackup = { showBackup = true },
                )
            }
            settingsGroup("Camera Assistant", key = "camera-assistant", rows = ASSISTANT_ROWS) { index ->
                when (index) {
                    0 -> {
                        ChoiceRow(
                            title = "Sharpening",
                            options = Sharpening.entries,
                            selected = settings.sharpening,
                            label = ::sharpeningLabel,
                            description = {
                                when (it) {
                                    Sharpening.OFF -> "No edge enhancement — most natural, best for editing"
                                    Sharpening.LIGHT -> "Fast edge mode — lighter than the stock camera"
                                    Sharpening.FULL -> "High-quality edge mode — crispest"
                                }
                            },
                        ) { v -> update { it.copy(sharpening = v) } }
                    }
                    1 -> {
                        ChoiceRow(
                            title = "Noise reduction",
                            options = NoiseReduction.entries,
                            selected = settings.noiseReduction,
                            label = ::noiseLabel,
                            description = {
                                when (it) {
                                    NoiseReduction.ADAPTIVE -> "Recommended. Follows ISO: keeps texture in good light, cleans high ISO, softer sharpening on faces"
                                    NoiseReduction.MINIMAL -> "Fixed: keeps fine detail and grain on every shot. Turns off the ISO and face rules of Adaptive"
                                    NoiseReduction.FAST -> "Fixed: light smoothing on every shot. Turns off the ISO and face rules of Adaptive"
                                    NoiseReduction.HIGH_QUALITY ->
                                        "Fixed: strongest smoothing on every shot, daylight too, where it can soften fine texture. Turns off the ISO and face rules of Adaptive"
                                }
                            },
                        ) { v -> update { it.copy(noiseReduction = v) } }
                    }
                    2 -> {
                        SwitchRow(
                            "Auto lens switching",
                            capabilityNote(
                                supported = caps?.let { it.lenses.isNotEmpty() },
                                normal = if (settings.autoLensSwitching) {
                                    "The camera may use another lens in low light or close up"
                                } else {
                                    "Off: at 0.6x, 1x, 3x and 5x the lens you chose is locked"
                                },
                                reason = NO_SEPARATE_LENSES,
                            ),
                            settings.autoLensSwitching,
                            enabled = caps?.lenses?.isNotEmpty() == true,
                        ) { v -> update { it.copy(autoLensSwitching = v) } }
                    }
                    3 -> {
                        // This used to be titled "Shutter speed priority", but it never touched the shutter speed:
                        // it picks CameraX's capture mode (MAXIMIZE_QUALITY or MINIMIZE_LATENCY).
                        ChoiceRow(
                            title = "Capture priority",
                            options = CapturePriority.entries,
                            selected = settings.capturePriority,
                            label = ::capturePriorityLabel,
                            summary = {
                                if (it == CapturePriority.QUALITY) {
                                    "Best quality: the camera takes the time to process each photo fully. Presets can set their own"
                                } else {
                                    "Fastest shot: less waiting between photos, a little less processing. Presets can set their own"
                                }
                            },
                            description = {
                                if (it == CapturePriority.QUALITY) {
                                    "Full processing on every photo; a short wait after each shot"
                                } else {
                                    "Shorter delay from tap to photo and between photos, for action and street shots"
                                }
                            },
                        ) { v -> update { it.copy(capturePriority = v) } }
                    }
                    4 -> {
                        SwitchRow(
                            "Auto HDR (Ultra HDR photos)",
                            capabilityNote(caps?.supportsUltraHdr, "JPEG with an HDR gain map; looks normal on SDR screens", NO_ULTRA_HDR),
                            settings.autoHdr,
                            enabled = caps?.supportsUltraHdr == true,
                        ) { v -> update { it.copy(autoHdr = v) } }
                    }
                    5 -> {
                        ChoiceRow(
                            title = "Ultra HDR priority",
                            options = UltraHdrPriority.entries,
                            selected = settings.ultraHdrPriority,
                            label = ::ultraHdrPriorityLabel,
                            description = {
                                if (it == UltraHdrPriority.LENS) {
                                    "When the chosen lens can't save Ultra HDR, keep that lens and save a standard JPEG. Presets can set their own"
                                } else {
                                    "When the chosen lens can't save Ultra HDR, the camera may use another sensor at the same zoom. Presets can set their own"
                                }
                            },
                            enabled = settings.autoHdr && caps?.supportsUltraHdr == true,
                            summary = { ultraHdrDependentNote(caps?.supportsUltraHdr, settings.autoHdr, ultraHdrPriorityLabel(it)) },
                        ) { v -> update { it.copy(ultraHdrPriority = v) } }
                    }
                    6 -> {
                        SwitchRow(
                            "Keep Ultra HDR with looks",
                            ultraHdrDependentNote(
                                caps?.supportsUltraHdr,
                                settings.autoHdr,
                                "With a look on, photos stay Ultra HDR: the look is applied to the saved photo and its HDR gain map is kept. " +
                                    "The viewfinder then shows the camera's own colours",
                            ),
                            settings.looksKeepUltraHdr,
                            enabled = settings.autoHdr && caps?.supportsUltraHdr == true,
                        ) { v -> update { it.copy(looksKeepUltraHdr = v) } }
                    }
                    7 -> {
                        SwitchRow(
                            "Looks on Night and Portrait photos",
                            "The phone makes the Night or Portrait photo, then Lumora applies the look's colours to it. " +
                                "Background blur, faces and the night merge stay as the phone made them. The viewfinder shows the phone's colours",
                            settings.gradeVendorPhotos,
                        ) { v -> update { it.copy(gradeVendorPhotos = v) } }
                    }
                    8 -> {
                        SwitchRow(
                            "Protect skin tones",
                            "Warmth, tint and split-toning adjustments keep faces the colour the camera saw. Looks always protect skin tones, whatever this is set to",
                            settings.protectSkinTones,
                        ) { v -> update { it.copy(protectSkinTones = v) } }
                    }
                    9 -> {
                        ChoiceRow(
                            title = "Anti-flicker",
                            options = AntiBanding.entries,
                            selected = settings.antiBanding,
                            label = {
                                when (it) {
                                    AntiBanding.AUTO -> "Auto"
                                    AntiBanding.HZ_50 -> "50 Hz"
                                    AntiBanding.HZ_60 -> "60 Hz"
                                    AntiBanding.OFF -> "Off"
                                }
                            },
                            description = {
                                when (it) {
                                    AntiBanding.AUTO -> "The camera detects flickering lights and avoids the dark bands they cause"
                                    AntiBanding.HZ_50 -> "For 50 Hz mains (Tunisia, Europe, Africa, most of Asia): auto exposure keeps to 1/50, 1/100 and other safe speeds"
                                    AntiBanding.HZ_60 -> "For 60 Hz mains (the Americas, parts of Japan): auto exposure keeps to 1/60, 1/120 and other safe speeds"
                                    AntiBanding.OFF -> "Auto exposure may use any shutter speed; LED and fluorescent lights can band"
                                }
                            },
                        ) { v -> update { it.copy(antiBanding = v) } }
                    }
                    10 -> {
                        SwitchRow(
                            "Focus enhancer",
                            capabilityNote(
                                supported = caps?.let { it.lenses.isNotEmpty() },
                                normal = "When the subject is closer than the locked lens can focus, the lock is released so the camera can use a lens that " +
                                    "focuses closer. The Close-up chip does it by hand",
                                reason = NO_SEPARATE_LENSES,
                                unknownIsSupported = true,
                            ),
                            settings.focusEnhancer,
                            enabled = caps?.lenses?.isNotEmpty() != false,
                        ) { v -> update { it.copy(focusEnhancer = v) } }
                    }
                }
            }
            settingsGroup("Shooting", key = "shooting", rows = SHOOTING_ROWS) { index ->
                val flashOverrides = presets.count { it.options.flash != null }
                when (index) {
                    0 -> {
                        ChoiceRow(
                            title = "Flash",
                            options = FlashSetting.entries,
                            selected = settings.flash,
                            label = ::flashLabel,
                            summary = { flash ->
                                when {
                                    caps?.hasFlash == false -> "${flashLabel(flash)}. $NO_FLASH"
                                    flashOverrides == 1 -> "${flashLabel(flash)}. 1 preset sets its own flash and overrides this"
                                    flashOverrides > 1 -> "${flashLabel(flash)}. $flashOverrides presets set their own flash and override this"
                                    else -> flashLabel(flash)
                                }
                            },
                            description = {
                                when (it) {
                                    FlashSetting.OFF -> "Never fires"
                                    FlashSetting.AUTO -> "Fires when the scene is too dark"
                                    FlashSetting.ON -> "Fires on every photo"
                                }
                            },
                        ) { v -> update { it.copy(flash = v) } }
                    }
                    1 -> {
                        ChoiceRow(
                            title = "Photo aspect ratio",
                            options = PhotoAspect.entries,
                            selected = settings.photoAspect,
                            label = { it.label },
                            description = {
                                if (it.isSensorRatio) "The sensor's own stream" else "An exact crop of the 3:4 photo; preview shows the same crop"
                            },
                        ) { v -> update { it.copy(photoAspect = v) } }
                    }
                    2 -> {
                        ChoiceRow(
                            title = "Volume keys",
                            options = VolumeKeyAction.entries,
                            selected = settings.volumeKeys,
                            label = {
                                when (it) {
                                    VolumeKeyAction.SHUTTER -> "Take photo / record"
                                    VolumeKeyAction.ZOOM -> "Zoom"
                                    VolumeKeyAction.SYSTEM_VOLUME -> "Volume"
                                }
                            },
                        ) { v -> update { it.copy(volumeKeys = v) } }
                    }
                    3 -> {
                        CameraExtrasShootingRows(presets, settings.burstOnHold) { v -> update { it.copy(burstOnHold = v) } }
                    }
                    4 -> {
                        QuickShutterRow(settings.quickShutter) { v -> update { it.copy(quickShutter = v) } }
                    }
                    5 -> {
                        SwitchRow("Focus before each photo", "Waits up to a second for focus to lock on the centre. Slower, but fewer soft photos", settings.focusFirst) { v ->
                            update { it.copy(focusFirst = v) }
                        }
                    }
                    6 -> {
                        ChoiceRow(
                            title = "Auto ISO limit",
                            options = SettingsCatalog.AUTO_ISO_MAX_OPTIONS,
                            selected = settings.autoIsoMax,
                            label = { if (it == 0) "Camera decides" else "Up to ISO $it" },
                            enabled = caps?.supportsManualSensor == true,
                            summary = { capabilityNote(caps?.supportsManualSensor, if (it == 0) "Camera decides" else "Up to ISO $it", NO_MANUAL_SENSOR) },
                            description = {
                                if (it == 0) {
                                    "Auto exposure picks the ISO"
                                } else {
                                    "Single photos stay at ISO $it or below; the shutter slows down to make up, and past the slowest shutter the photo is darker rather than noisier"
                                }
                            },
                        ) { v -> update { it.copy(autoIsoMax = v) } }
                    }
                    7 -> {
                        ChoiceRow(
                            title = "Slowest auto shutter",
                            options = SettingsCatalog.AUTO_SLOWEST_SHUTTER_OPTIONS,
                            selected = settings.autoSlowestShutter,
                            label = { if (it == 0) "Camera decides" else "1/$it s" },
                            enabled = caps?.supportsManualSensor == true,
                            summary = { capabilityNote(caps?.supportsManualSensor, if (it == 0) "Camera decides" else "1/$it s", NO_MANUAL_SENSOR) },
                            description = {
                                if (it == 0) {
                                    "Auto exposure picks the shutter"
                                } else {
                                    "Single photos are never slower than 1/$it s: ISO rises instead, up to the Auto ISO limit. Faster keeps moving people and pets sharp"
                                }
                            },
                        ) { v -> update { it.copy(autoSlowestShutter = v) } }
                    }
                    8 -> {
                        CameraSoundRows(settings, update)
                    }
                    9 -> {
                        SwitchRow("Save selfies as previewed", "Front camera photos and videos are mirrored like the viewfinder", settings.mirrorSelfies) { v ->
                            update { it.copy(mirrorSelfies = v) }
                        }
                    }
                    10 -> {
                        SwitchRow(
                            "Keep original of retouched photos",
                            "Retouch saves the untouched photo too, as …_original",
                            settings.keepRetouchOriginal,
                        ) { v -> update { it.copy(keepRetouchOriginal = v) } }
                    }
                    11 -> {
                        SwitchRow(
                            "Location tags",
                            "Adds where a photo or video was taken, from the phone's last known location. Asks for permission when turned on",
                            settings.locationTags,
                        ) { v ->
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (v && !granted) {
                                locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            } else {
                                update { it.copy(locationTags = v) }
                            }
                        }
                    }
                    12 -> {
                        SwitchRow(
                            "Keep location when sharing",
                            "Off: photos you share go without where they were taken. The saved photo keeps it",
                            settings.shareLocation,
                        ) { v -> update { it.copy(shareLocation = v) } }
                    }
                }
            }
            settingsGroup("Video", key = "video", rows = VIDEO_ROWS) { index ->
                when (index) {
                    0 -> {
                        ChoiceRow(
                            title = "Video stabilisation",
                            options = VideoStabilization.entries,
                            selected = settings.videoStabilization,
                            label = ::stabilizationLabel,
                            optionEnabled = {
                                when (it) {
                                    VideoStabilization.OFF -> true
                                    VideoStabilization.STANDARD -> caps?.supportsVideoStabilization != false
                                    VideoStabilization.SUPER_STEADY -> caps?.supportsPreviewStabilization != false
                                }
                            },
                            disabledReason = {
                                if (it == VideoStabilization.SUPER_STEADY) {
                                    "This phone's camera can't stabilise the preview and recording together"
                                } else {
                                    "This phone's camera can't stabilise video"
                                }
                            },
                            description = {
                                when (it) {
                                    VideoStabilization.OFF -> "Widest field of view"
                                    VideoStabilization.STANDARD -> "Electronic stabilisation of the recording"
                                    VideoStabilization.SUPER_STEADY -> "Preview and recording stabilised together; stronger crop"
                                }
                            },
                        ) { v -> update { it.copy(videoStabilization = v) } }
                    }
                    1 -> {
                        SwitchRow(
                            "HDR10-bit video (HLG)",
                            capabilityNote(caps?.supportsHlgVideo, "10-bit HLG recording for HDR screens and grading", NO_HLG),
                            settings.hdrVideo,
                            enabled = caps?.supportsHlgVideo == true,
                        ) { v -> update { it.copy(hdrVideo = v) } }
                        CameraExtrasVideoRows()
                    }
                }
            }
            settingsGroup("Viewfinder", key = "viewfinder", rows = 8) { index ->
                when (index) {
                    0 -> {
                        ChoiceRow(
                            title = "Grid lines",
                            options = GridStyle.entries,
                            selected = settings.grid,
                            label = {
                                when (it) {
                                    GridStyle.OFF -> "Off"
                                    GridStyle.THIRDS -> "3 × 3"
                                    GridStyle.SQUARE -> "Square"
                                    GridStyle.GOLDEN -> "Golden ratio"
                                }
                            },
                        ) { v -> update { it.copy(grid = v) } }
                    }
                    1 -> {
                        SwitchRow("Horizon level", "A line that turns yellow when the phone is level. Presets can also turn it on", settings.showLevel) { v ->
                            update { it.copy(showLevel = v) }
                        }
                    }
                    2 -> {
                        SwitchRow("Histogram", "Brightness spread of the viewfinder, with warnings when highlights or shadows clip", settings.showHistogram) { v ->
                            update { it.copy(showHistogram = v) }
                        }
                    }
                    3 -> {
                        SwitchRow("Floating shutter", "A second shutter you can drag anywhere over the viewfinder", settings.floatingShutter) { v ->
                            update { it.copy(floatingShutter = v) }
                        }
                    }
                    4 -> {
                        SwitchRow("Motion photos", "Saves 1.5 seconds of video before and after each photo, played in Samsung Gallery and Google Photos. If someone blinked, a best-moment copy is saved too", settings.motionPhoto) { v ->
                            update { it.copy(motionPhoto = v) }
                        }
                    }
                    5 -> {
                        SwitchRow("Palm shutter", "Hold an open palm up beside your head to start a 2-second timer", settings.palmShutter) { v ->
                            update { it.copy(palmShutter = v) }
                        }
                    }
                    6 -> {
                        SwitchRow("Voice shutter", "Say \"cheese\", \"smile\", \"capture\" or \"shoot\" to take the photo, or \"record\" in video. Uses the microphone while the camera is open", settings.voiceShutter) { v ->
                            update { it.copy(voiceShutter = v) }
                        }
                    }
                    7 -> {
                        SwitchRow("Haptic feedback", "Ticks on zoom stops, dials and the shutter", settings.haptics) { v ->
                            update { it.copy(haptics = v) }
                        }
                    }
                }
            }
            settingsGroup("Smart camera", key = "smart-camera", rows = 3) { index ->
                when (index) {
                    0 -> {
                        SwitchRow("Tap to track", "Tap a person, pet or object and focus and exposure follow it as it moves. Tap the box to stop", smartSettings.tapToTrack) { v ->
                            smartCamera.updateSettings { it.copy(tapToTrack = v) }
                        }
                    }
                    1 -> {
                        SwitchRow("Scene suggestions", "Recognises food, sunsets, pets, stages and more on the phone, and offers a matching preset. It never switches by itself", smartSettings.sceneSuggestions) { v ->
                            smartCamera.updateSettings { it.copy(sceneSuggestions = v) }
                        }
                    }
                    2 -> {
                        SwitchRow("Group portraits", "With several faces in the frame, focus and exposure cover all of them, not just the nearest", smartSettings.groupPortrait) { v ->
                            smartCamera.updateSettings { it.copy(groupPortrait = v) }
                        }
                    }
                }
            }
            settingsGroup("Reset", key = "reset", rows = 2) { index ->
                when (index) {
                    0 -> {
                        ActionRow("Reset settings", "Camera Assistant and viewfinder options back to defaults") {
                            update { AssistantSettings() }
                        }
                    }
                    1 -> {
                        ActionRow("Reset built-in presets", "Undo every change to the built-in presets. Your own presets stay") {
                            confirmResetPresets = true
                        }
                    }
                }
            }
            item {
                SearchableItem("backup", "Backup and sharing", "Export all presets and settings, import, extract a preset", "Presets") {
                BackupCard(
                    presetCount = presets.size,
                    extracting = extracting,
                    onExtract = { extractLauncher.launch("lumora-extract-${dateStamp()}.json") },
                    onExportAll = { exportAllLauncher.launch("lumora-config-${dateStamp()}.json") },
                    onImportAll = { importLauncher.launch(arrayOf(JSON_MIME, "text/plain", "application/octet-stream")) },
                )
                }
            }
            settingsGroup("Presets", key = "presets", rows = 2) { index ->
                val custom = presets.count { !it.builtIn }
                val favourites = presets.count { it.favourite }
                when (index) {
                    0 -> {
                        ActionRow(
                            "Presets (${presets.size})",
                            "$custom of your own, $favourites favourites. Search, export, favourite or delete",
                        ) { showPresets = true }
                    }
                    1 -> {
                        ActionRow(
                            "Import presets",
                            "Lightroom presets (.xmp, .lrtemplate, DNG), .cube LUTs, Lumora files, a .zip or a whole folder",
                            onClick = onOpenImport,
                        )
                    }
                }
            }
            settingsGroup("Editing", key = "editing", rows = 1) { index ->
                when (index) {
                    0 -> {
                        ActionRow(
                            "Photo editor",
                            "AI denoise and 2x detail, skin, eyes, teeth, face light. Saves a new copy; the original is never changed",
                            onClick = onOpenEditor,
                        )
                    }
                }
            }
            settingsGroup("Diagnostics", key = "diagnostics", rows = 11) { index ->
                val lab = remember(context) { com.presetcam.data.LabFlags(context) }
                // Row 0 is the full self-test, row 1 the photo self-test and row 2 Export diagnostics;
                // the rows after them keep their old numbers.
                val row = when {
                    index < 2 -> index - 2
                    index == 2 -> EXPORT_DIAGNOSTICS_ROW
                    else -> index - 3
                }
                when (row) {
                    EXPORT_DIAGNOSTICS_ROW -> {
                        ActionRow(
                            "Export diagnostics",
                            "Every self-test run, crash, freeze and log in one zip, filed by version. Stays on the phone until you share it",
                        ) { exportingDiagnostics = true }
                    }
                    -2 -> {
                        ActionRow(
                            "Full self-test",
                            "Tests every mode, zoom, preset, look, editor tool, saving and every screen on its own after one tap. " +
                                "Pause, resume or export the report at any time",
                            onClick = onOpenFullTest,
                        )
                    }
                    -1 -> {
                        ActionRow(
                            "Photo self-test",
                            "Point the phone at a scene and hold still for about a minute: shoots Photo and RAW HDR at 1x, 3x and 5x, " +
                                "then Share sends the photos and their timings in one message",
                        ) {
                            viewModel.startSelfTest()
                            onBack()
                        }
                    }
                    0 -> {
                        // "Send device profile" used to be a second row here; it only opened Camera Lab too,
                        // so its one useful hint (how to share the profile) now lives in this summary.
                        ActionRow(
                            "Camera Lab",
                            "What this phone exposes to third-party apps. Run the probe, then Share sends the camera profile (no photos or personal data)",
                            onClick = onOpenLab,
                        )
                    }
                    1 -> {
                        ActionRow(
                            "Share error report with AI",
                            "${counts.errors} errors, ${counts.crashes} crashes saved. Sends the report as text to any app (ChatGPT, Claude, Gemini, email)",
                        ) {
                            scope.launch {
                                val report = viewModel.diagnosticsReport(SHARE_MAX_CHARS)
                                val send = Intent(Intent.ACTION_SEND)
                                    .setType("text/plain")
                                    .putExtra(Intent.EXTRA_SUBJECT, "Lumora diagnostics report")
                                    .putExtra(Intent.EXTRA_TEXT, report)
                                try {
                                    context.startActivity(Intent.createChooser(send, "Share error report"))
                                } catch (e: ActivityNotFoundException) {
                                    viewModel.showMessage("No app can receive text")
                                }
                            }
                        }
                    }
                    2 -> {
                        ActionRow("Save error report as file", "Everything: errors with stack traces, crashes, the full event timeline and current settings") {
                            diagnosticsLauncher.launch("lumora-diagnostics-${dateStamp()}.txt")
                        }
                    }
                    3 -> {
                        ActionRow(
                            "Save Flat to standard LUT (.cube)",
                            "For video shot with the Flat look: this LUT gives back the normal picture in any editor (Resolve, Premiere, LumaFusion, CapCut) as a start for your grade",
                        ) {
                            cubeLauncher.launch("lumora-flat-to-standard.cube")
                        }
                    }
                    4 -> {
                        var ownRaw by remember { mutableStateOf(lab.ownRawDeveloper) }
                        SwitchRow(
                            "Lumora RAW developer",
                            "Opens DNGs in the editor with Lumora's own developer (camera colour matrices, demosaic, highlight roll-off), as Lightroom does. " +
                                "Off: the phone's decoder. If a DNG can't be developed, the phone's decoder opens it anyway",
                            ownRaw,
                        ) { on ->
                            ownRaw = on
                            lab.ownRawDeveloper = on
                        }
                    }
                    5 -> {
                        var superRes by remember { mutableStateOf(lab.superResolution) }
                        SwitchRow(
                            "Smart photo super-resolution (lab)",
                            "Only on a lens where super-resolution passed its test chart (finer edges, a finer star, readable text): Smart photo " +
                                "merges its frames onto a finer grid using the hand's own movement. Every other lens saves at its own size, " +
                                "because an enlarged photo adds no detail. Slower to save; hold steady but not on a tripod",
                            superRes,
                        ) { on ->
                            superRes = on
                            lab.superResolution = on
                        }
                    }
                    6 -> {
                        var keepBursts by remember { mutableStateOf(lab.keepRawBursts) }
                        SwitchRow(
                            "Keep RAW bursts (lab)",
                            "Night RAW stacks also save every frame's DNG in Pictures/Lumora/Bursts, to merge again later. About 24 MB per frame",
                            keepBursts,
                        ) { on ->
                            keepBursts = on
                            lab.keepRawBursts = on
                        }
                    }
                    7 -> {
                        ActionRow("Clear diagnostics log", "Start a fresh log, e.g. before reproducing a bug") {
                            confirmClear = true
                        }
                    }
                }
            }
            settingsGroup("About", key = "about", rows = 1) { index ->
                when (index) {
                    0 -> {
                        ActionRow("Lumora ${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE})", "Uses only what Android exposes; Samsung's own processing is reached only through the Night, Portrait and Retouch extensions") {}
                    }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
        HaloMessages(snackbar)
    }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear diagnostics log?") },
            text = { Text("Saved errors, crashes and events are deleted. Export first if you still need them.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clearDiagnostics()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }

    if (exportingDiagnostics) {
        val recorder = remember(context) { (context.applicationContext as PresetCamApp).container.crashRecorder }
        com.presetcam.ui.diagnostics.ExportDiagnosticsDialog(recorder) { exportingDiagnostics = false }
    }

    if (pendingImport.isNotEmpty()) {
        val uris = pendingImport
        AlertDialog(
            onDismissRequest = { pendingImport = emptyList() },
            title = { Text(if (uris.size == 1) "Import config" else "Import ${uris.size} files") },
            text = {
                Text(
                    "Presets in the files are added; changes to built-in presets are applied on top of today's defaults. " +
                        "Values out of range are corrected. Also apply the Camera Assistant settings saved in them, if any?",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.importConfigs(uris, applySettings = true)
                    pendingImport = emptyList()
                }) { Text("Presets and settings") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.importConfigs(uris, applySettings = false)
                    pendingImport = emptyList()
                }) { Text("Presets only") }
            },
            containerColor = CamColors.Card,
        )
    }

    if (confirmResetPresets) {
        AlertDialog(
            onDismissRequest = { confirmResetPresets = false },
            title = { Text("Reset built-in presets?") },
            text = { Text("Every built-in preset goes back to this version's defaults. Presets you created are kept.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmResetPresets = false
                    viewModel.resetBuiltIns()
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmResetPresets = false }) { Text("Cancel") } },
            containerColor = CamColors.Card,
        )
    }
}

/**
 * Quick shutter (fire on press). The camera screen turns it off while "Hold the shutter" records
 * a video, because a press can't both take a photo and start holding. Instead of the switch
 * silently doing nothing, the summary says so and a row under it opens the fix. The switch row
 * itself still toggles, so it behaves like every other switch (and for TalkBack).
 */
@Composable
private fun QuickShutterRow(quickShutter: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val controller = remember(context) { (context.applicationContext as PresetCamApp).container.cameraExtras }
    val extras by controller.extras.collectAsStateWithLifecycle()
    val blocked = quickShutter && extras.holdShutter == HoldShutter.RECORD_VIDEO
    SwitchRow(
        "Quick shutter",
        if (blocked) {
            "Not working now: holding the shutter records a video, so the photo waits until you lift your finger"
        } else {
            "The photo is taken the moment you touch the shutter, not when you lift your finger"
        },
        quickShutter,
        onChange = onChange,
    )
    if (!blocked) return
    var fixOpen by rememberSaveable { mutableStateOf(false) }
    SettingsDivider()
    ActionRow("Make Quick shutter work", "Change what holding the shutter does") { fixOpen = true }
    if (fixOpen) {
        AlertDialog(
            onDismissRequest = { fixOpen = false },
            title = { Text("Hold the shutter") },
            text = { Text("Quick shutter takes the photo the moment you touch the shutter, so holding it can't also start a video. Choose which one to keep. " +
                    "\"Hold the shutter\" above can also take a burst instead.") },
            confirmButton = {
                TextButton(onClick = {
                    fixOpen = false
                    controller.update { it.copy(holdShutter = HoldShutter.NOTHING) }
                }) { Text("Holding does nothing") }
            },
            dismissButton = {
                TextButton(onClick = {
                    fixOpen = false
                    onChange(false)
                }) { Text("Turn off Quick shutter") }
            },
            containerColor = CamColors.Card,
        )
    }
}

/**
 * Camera sounds: the photo click, the recording start/stop beeps and silent mode. Where the law
 * requires the shutter sound (CameraInfo.mustPlayShutterSound(), e.g. Japan and Korea) Android
 * plays it whatever the app asks, so the rows are shown on and greyed with that reason.
 */
@Composable
private fun CameraSoundRows(settings: AssistantSettings, update: ((AssistantSettings) -> AssistantSettings) -> Unit) {
    val forced = remember { androidx.camera.core.CameraInfo.mustPlayShutterSound() }
    SwitchRow(
        "Photo sound",
        if (forced) LEGALLY_REQUIRED_SOUND else "A camera click on each photo",
        settings.shutterSound || forced,
        enabled = !forced,
    ) { v -> update { it.copy(shutterSound = v) } }
    SettingsDivider()
    SwitchRow(
        "Recording sounds",
        if (forced) LEGALLY_REQUIRED_SOUND else "A beep when a video starts and stops",
        settings.recordingSounds || forced,
        enabled = !forced,
    ) { v -> update { it.copy(recordingSounds = v) } }
    SettingsDivider()
    SwitchRow(
        "Follow silent mode",
        when {
            forced -> LEGALLY_REQUIRED_SOUND
            settings.followSilentMode -> "No camera sounds while the phone is on silent or vibrate"
            else -> "Camera sounds play even when the phone is on silent or vibrate"
        },
        settings.followSilentMode && !forced,
        enabled = !forced,
    ) { v -> update { it.copy(followSilentMode = v) } }
}

/**
 * Summary for a row that depends on a camera capability: the normal text when supported (or not
 * known yet, if [unknownIsSupported]), otherwise [reason], so a greyed row always says why.
 */
private fun capabilityNote(supported: Boolean?, normal: String, reason: String, unknownIsSupported: Boolean = false): String = when (supported) {
    true -> normal
    false -> reason
    null -> if (unknownIsSupported) normal else "$normal. Open the camera once so Lumora can check this phone"
}

/** Rows under Auto HDR: they need both Ultra HDR support and Auto HDR on. */
private fun ultraHdrDependentNote(supported: Boolean?, autoHdr: Boolean, normal: String): String = when {
    supported == false -> NO_ULTRA_HDR
    !autoHdr -> "$normal. Turn on Auto HDR first"
    else -> capabilityNote(supported, normal, NO_ULTRA_HDR)
}

private fun flashLabel(value: FlashSetting): String = when (value) {
    FlashSetting.OFF -> "Off"
    FlashSetting.AUTO -> "Auto"
    FlashSetting.ON -> "On"
}

private fun capturePriorityLabel(value: CapturePriority): String = if (value == CapturePriority.QUALITY) "Best quality" else "Fastest shot"

private fun ultraHdrPriorityLabel(value: UltraHdrPriority): String = if (value == UltraHdrPriority.LENS) "Lens first" else "Ultra HDR first"

private const val NO_SEPARATE_LENSES = "Needs a camera with separate lenses — not on this phone"
private const val NO_ULTRA_HDR = "This phone's camera can't save Ultra HDR photos"
private const val NO_MANUAL_SENSOR = "This phone's camera doesn't let apps set ISO and shutter speed"
private const val NO_HLG = "This phone's camera can't record 10-bit HLG video"
private const val NO_FLASH = "The camera in use has no flash"
private const val LEGALLY_REQUIRED_SOUND = "Required by law in this region: Android always plays camera sounds here"

private const val JSON_MIME = "application/json"

private const val SHARE_MAX_CHARS = 90_000

/** The Diagnostics group's row for Export diagnostics (the rows after it keep their old numbers). */
private const val EXPORT_DIAGNOSTICS_ROW = -3

/** Rows of the groups above Shooting, Video and Viewfinder, so the tiles can scroll to them. */
private const val ASSISTANT_ROWS = 11
private const val SHOOTING_ROWS = 13
private const val VIDEO_ROWS = 2

/** List positions of the group headers: the title and the tiles come first, then each group is a header and its rows. */
private const val SHOOTING_HEAD = 2 + 1 + ASSISTANT_ROWS
private const val VIDEO_HEAD = SHOOTING_HEAD + 1 + SHOOTING_ROWS
private const val VIEWFINDER_HEAD = VIDEO_HEAD + 1 + VIDEO_ROWS

private fun dateStamp(): String = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())

private fun sharpeningLabel(value: Sharpening): String = when (value) {
    Sharpening.OFF -> "Off"
    Sharpening.LIGHT -> "Light"
    Sharpening.FULL -> "Full"
}

private fun noiseLabel(value: NoiseReduction): String = when (value) {
    NoiseReduction.ADAPTIVE -> "Adaptive"
    NoiseReduction.MINIMAL -> "Minimal"
    NoiseReduction.FAST -> "Light"
    NoiseReduction.HIGH_QUALITY -> "High quality"
}

private fun stabilizationLabel(value: VideoStabilization): String = when (value) {
    VideoStabilization.OFF -> "Off"
    VideoStabilization.STANDARD -> "Standard"
    VideoStabilization.SUPER_STEADY -> "Super steady"
}
