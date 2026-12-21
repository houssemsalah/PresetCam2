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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.ui.components.CameraExtrasShootingRows
import com.presetcam.ui.components.CameraExtrasVideoRows
import com.presetcam.BuildConfig
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.DefaultPresets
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One UI-style settings: a large title that collapses into the toolbar as the list scrolls,
 * and grouped rounded cards. Every option maps to a real control (see [AssistantSettings]).
 */
@Composable
fun SettingsScreen(viewModel: CameraViewModel, onBack: () -> Unit, onOpenLab: () -> Unit, onOpenEditor: () -> Unit) {
    // Backup, sharing and battery opens over the settings (its own task's screen).
    var showBackup by rememberSaveable { mutableStateOf(false) }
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
    val collapsed by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 120 } }

    val counts by viewModel.diagnosticsCounts.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val smartCamera = remember(context) { (context.applicationContext as PresetCamApp).container.smartCamera }
    val smartSettings by smartCamera.settings.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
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

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 16.dp).height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White) }
            if (collapsed) Text("Camera settings", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).navigationBarsPadding()) {
            item {
                Text(
                    "Camera settings",
                    color = Color.White,
                    fontSize = 34.sp,
                    modifier = Modifier.fillMaxWidth().padding(start = 28.dp, top = 56.dp, bottom = 40.dp),
                )
            }
            item {
                BackupCard(
                    presetCount = presets.size,
                    extracting = extracting,
                    onExtract = { extractLauncher.launch("presetcam-extract-${dateStamp()}.json") },
                    onExportAll = { exportAllLauncher.launch("presetcam-config-${dateStamp()}.json") },
                    onImportAll = { importLauncher.launch(arrayOf(JSON_MIME, "text/plain", "application/octet-stream")) },
                )
            }
            item {
                SettingsGroup(null) {
                    ActionRow(
                        "Backup, sharing and battery",
                        "Full backup with photo edits, Google Drive, presets as QR codes, battery and heat care",
                    ) { showBackup = true }
                }
            }
            item {
                SettingsGroup("Camera Assistant") {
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
                    SettingsDivider()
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
                    SettingsDivider()
                    SwitchRow(
                        "Auto lens switching",
                        if (settings.autoLensSwitching) {
                            "The camera may use another lens in low light or close up"
                        } else {
                            "Off: at 0.6x, 1x, 3x and 5x the lens you chose is locked"
                        },
                        settings.autoLensSwitching,
                        enabled = caps?.lenses?.isNotEmpty() == true,
                    ) { v -> update { it.copy(autoLensSwitching = v) } }
                    SettingsDivider()
                    ChoiceRow(
                        title = "Shutter speed priority",
                        options = CapturePriority.entries,
                        selected = settings.capturePriority,
                        label = { if (it == CapturePriority.QUALITY) "Prioritise quality" else "Prioritise speed" },
                        description = { "Default for presets that don't set their own" },
                    ) { v -> update { it.copy(capturePriority = v) } }
                    SettingsDivider()
                    SwitchRow(
                        "Auto HDR (Ultra HDR photos)",
                        if (caps?.supportsUltraHdr == true) "JPEG with an HDR gain map; looks normal on SDR screens" else "Not supported on this camera",
                        settings.autoHdr,
                        enabled = caps?.supportsUltraHdr == true,
                    ) { v -> update { it.copy(autoHdr = v) } }
                    SettingsDivider()
                    ChoiceRow(
                        title = "Ultra HDR priority",
                        options = UltraHdrPriority.entries,
                        selected = settings.ultraHdrPriority,
                        label = { if (it == UltraHdrPriority.LENS) "Lens first" else "Ultra HDR first" },
                        description = {
                            if (it == UltraHdrPriority.LENS) {
                                "When the chosen lens can't save Ultra HDR, keep that lens and save a standard JPEG. Presets can set their own"
                            } else {
                                "When the chosen lens can't save Ultra HDR, the camera may use another sensor at the same zoom. Presets can set their own"
                            }
                        },
                        enabled = settings.autoHdr && caps?.supportsUltraHdr == true,
                    ) { v -> update { it.copy(ultraHdrPriority = v) } }
                    SettingsDivider()
                    SwitchRow(
                        "Keep Ultra HDR with looks",
                        if (caps?.supportsUltraHdr == true) {
                            "With a look on, photos stay Ultra HDR: the look is applied to the saved photo and its HDR gain map is kept. " +
                                "The viewfinder then shows the camera's own colours"
                        } else {
                            "Not supported on this camera"
                        },
                        settings.looksKeepUltraHdr,
                        enabled = settings.autoHdr && caps?.supportsUltraHdr == true,
                    ) { v -> update { it.copy(looksKeepUltraHdr = v) } }
                    SettingsDivider()
                    SwitchRow(
                        "Looks on Night and Portrait photos",
                        "The phone makes the Night or Portrait photo, then PresetCam applies the look's colours to it. " +
                            "Background blur, faces and the night merge stay as the phone made them. The viewfinder shows the phone's colours",
                        settings.gradeVendorPhotos,
                    ) { v -> update { it.copy(gradeVendorPhotos = v) } }
                    SettingsDivider()
                    SwitchRow(
                        "Protect skin tones",
                        "Looks that shift colours (warm, cool, teal and orange) keep faces the colour the camera saw. Neutral and black-and-white looks are not affected",
                        settings.protectSkinTones,
                    ) { v -> update { it.copy(protectSkinTones = v) } }
                    SettingsDivider()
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
                    SettingsDivider()
                    SwitchRow(
                        "Focus enhancer",
                        "When the subject is closer than the locked lens can focus, the lock is released so the camera can use a lens that focuses closer. The Close-up chip does it by hand",
                        settings.focusEnhancer,
                        enabled = caps?.lenses?.isNotEmpty() != false,
                    ) { v -> update { it.copy(focusEnhancer = v) } }
                }
            }
            item {
                SettingsGroup("Shooting") {
                    ChoiceRow(
                        title = "Photo aspect ratio",
                        options = PhotoAspect.entries,
                        selected = settings.photoAspect,
                        label = { it.label },
                        description = {
                            if (it.isSensorRatio) "The sensor's own stream" else "An exact crop of the 3:4 photo; preview shows the same crop"
                        },
                    ) { v -> update { it.copy(photoAspect = v) } }
                    SettingsDivider()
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
                    SettingsDivider()
                    CameraExtrasShootingRows(presets, settings.burstOnHold) { v -> update { it.copy(burstOnHold = v) } }
                    SettingsDivider()
                    SwitchRow("Quick shutter", "The photo is taken the moment you touch the shutter, not when you lift your finger", settings.quickShutter) { v ->
                        update { it.copy(quickShutter = v) }
                    }
                    SettingsDivider()
                    SwitchRow("Focus before each photo", "Waits up to a second for focus to lock on the centre. Slower, but fewer soft photos", settings.focusFirst) { v ->
                        update { it.copy(focusFirst = v) }
                    }
                    SettingsDivider()
                    ChoiceRow(
                        title = "Auto ISO limit",
                        options = SettingsCatalog.AUTO_ISO_MAX_OPTIONS,
                        selected = settings.autoIsoMax,
                        label = { if (it == 0) "Camera decides" else "Up to ISO $it" },
                        enabled = caps?.supportsManualSensor == true,
                        description = {
                            if (it == 0) {
                                "Auto exposure picks the ISO"
                            } else {
                                "Single photos stay at ISO $it or below; the shutter slows down to make up, and past the slowest shutter the photo is darker rather than noisier"
                            }
                        },
                    ) { v -> update { it.copy(autoIsoMax = v) } }
                    SettingsDivider()
                    ChoiceRow(
                        title = "Slowest auto shutter",
                        options = SettingsCatalog.AUTO_SLOWEST_SHUTTER_OPTIONS,
                        selected = settings.autoSlowestShutter,
                        label = { if (it == 0) "Camera decides" else "1/$it s" },
                        enabled = caps?.supportsManualSensor == true,
                        description = {
                            if (it == 0) {
                                "Auto exposure picks the shutter"
                            } else {
                                "Single photos are never slower than 1/$it s: ISO rises instead, up to the Auto ISO limit. Faster keeps moving people and pets sharp"
                            }
                        },
                    ) { v -> update { it.copy(autoSlowestShutter = v) } }
                    SettingsDivider()
                    val forcedSound = androidx.camera.core.CameraInfo.mustPlayShutterSound()
                    SwitchRow(
                        "Shutter sound",
                        if (forcedSound) "Required in this region: the camera always plays it" else "Sound on photos and when recording starts and stops",
                        settings.shutterSound || forcedSound,
                        enabled = !forcedSound,
                    ) { v -> update { it.copy(shutterSound = v) } }
                    SettingsDivider()
                    SwitchRow("Save selfies as previewed", "Front camera photos and videos are mirrored like the viewfinder", settings.mirrorSelfies) { v ->
                        update { it.copy(mirrorSelfies = v) }
                    }
                    SettingsDivider()
                    SwitchRow(
                        "Keep original of retouched photos",
                        "Retouch saves the untouched photo too, as …_original",
                        settings.keepRetouchOriginal,
                    ) { v -> update { it.copy(keepRetouchOriginal = v) } }
                    SettingsDivider()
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
            }
            item {
                SettingsGroup("Video") {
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
                        description = {
                            when (it) {
                                VideoStabilization.OFF -> "Widest field of view"
                                VideoStabilization.STANDARD -> "Electronic stabilisation of the recording"
                                VideoStabilization.SUPER_STEADY -> "Preview and recording stabilised together; stronger crop"
                            }
                        },
                    ) { v -> update { it.copy(videoStabilization = v) } }
                    SettingsDivider()
                    SwitchRow(
                        "HDR10-bit video (HLG)",
                        if (caps?.supportsHlgVideo == true) "10-bit HLG recording for HDR screens and grading" else "Not supported on this camera",
                        settings.hdrVideo,
                        enabled = caps?.supportsHlgVideo == true,
                    ) { v -> update { it.copy(hdrVideo = v) } }
                    CameraExtrasVideoRows()
                }
            }
            item {
                SettingsGroup("Viewfinder") {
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
                    SettingsDivider()
                    SwitchRow("Horizon level", "A line that turns yellow when the phone is level. Presets can also turn it on", settings.showLevel) { v ->
                        update { it.copy(showLevel = v) }
                    }
                    SettingsDivider()
                    SwitchRow("Histogram", "Brightness spread of the viewfinder, with warnings when highlights or shadows clip", settings.showHistogram) { v ->
                        update { it.copy(showHistogram = v) }
                    }
                    SettingsDivider()
                    SwitchRow("Floating shutter", "A second shutter you can drag anywhere over the viewfinder", settings.floatingShutter) { v ->
                        update { it.copy(floatingShutter = v) }
                    }
                    SettingsDivider()
                    SwitchRow("Motion photos", "Saves 1.5 seconds of video before and after each photo, played in Samsung Gallery and Google Photos. If someone blinked, a best-moment copy is saved too", settings.motionPhoto) { v ->
                        update { it.copy(motionPhoto = v) }
                    }
                    SettingsDivider()
                    SwitchRow("Palm shutter", "Hold an open palm up beside your head to start a 2-second timer", settings.palmShutter) { v ->
                        update { it.copy(palmShutter = v) }
                    }
                    SettingsDivider()
                    SwitchRow("Voice shutter", "Say \"cheese\", \"smile\", \"capture\" or \"shoot\" to take the photo, or \"record\" in video. Uses the microphone while the camera is open", settings.voiceShutter) { v ->
                        update { it.copy(voiceShutter = v) }
                    }
                    SettingsDivider()
                    SwitchRow("Haptic feedback", "Ticks on zoom stops, dials and the shutter", settings.haptics) { v ->
                        update { it.copy(haptics = v) }
                    }
                }
            }
            item {
                SettingsGroup("Smart camera") {
                    SwitchRow("Tap to track", "Tap a person, pet or object and focus and exposure follow it as it moves. Tap the box to stop", smartSettings.tapToTrack) { v ->
                        smartCamera.updateSettings { it.copy(tapToTrack = v) }
                    }
                    SettingsDivider()
                    SwitchRow("Scene suggestions", "Recognises food, sunsets, pets, stages and more on the phone, and offers a matching preset. It never switches by itself", smartSettings.sceneSuggestions) { v ->
                        smartCamera.updateSettings { it.copy(sceneSuggestions = v) }
                    }
                    SettingsDivider()
                    SwitchRow("Group portraits", "With several faces in the frame, focus and exposure cover all of them, not just the nearest", smartSettings.groupPortrait) { v ->
                        smartCamera.updateSettings { it.copy(groupPortrait = v) }
                    }
                }
            }
            item {
                SettingsGroup("Reset") {
                    ActionRow("Reset settings", "Camera Assistant and viewfinder options back to defaults") {
                        update { AssistantSettings() }
                    }
                    SettingsDivider()
                    ActionRow("Reset built-in presets", "Undo every change to the built-in presets. Your own presets stay") {
                        confirmResetPresets = true
                    }
                }
            }
            item {
                SettingsGroup("Presets") {
                    presets.forEachIndexed { index, preset ->
                        if (index > 0) SettingsDivider()
                        PresetRow(
                            preset = preset,
                            edited = preset.builtIn && DefaultPresets.ALL.firstOrNull { it.id == preset.id } != preset,
                            onExport = {
                                exportTarget = preset
                                exportPresetLauncher.launch("preset-${preset.name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-")}.json")
                            },
                            onDelete = { viewModel.deletePreset(preset.id) },
                        )
                    }
                }
            }
            item {
                SettingsGroup("Editing") {
                    ActionRow(
                        "Photo editor",
                        "AI denoise and 2x detail, skin, eyes, teeth, face light. Saves a new copy; the original is never changed",
                        onClick = onOpenEditor,
                    )
                }
            }
            item {
                SettingsGroup("Diagnostics") {
                    ActionRow("Camera Lab", "What this phone exposes to third-party apps", onClick = onOpenLab)
                    SettingsDivider()
                    ActionRow(
                        "Send device profile",
                        "Opens Camera Lab: run the probe, then Share sends this phone's camera capabilities (no photos or personal data)",
                        onClick = onOpenLab,
                    )
                    SettingsDivider()
                    ActionRow(
                        "Share error report with AI",
                        "${counts.errors} errors, ${counts.crashes} crashes saved. Sends the report as text to any app (ChatGPT, Claude, Gemini, email)",
                    ) {
                        scope.launch {
                            val report = viewModel.diagnosticsReport(SHARE_MAX_CHARS)
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, "PresetCam diagnostics report")
                                .putExtra(Intent.EXTRA_TEXT, report)
                            try {
                                context.startActivity(Intent.createChooser(send, "Share error report"))
                            } catch (e: ActivityNotFoundException) {
                                viewModel.showMessage("No app can receive text")
                            }
                        }
                    }
                    SettingsDivider()
                    ActionRow("Save error report as file", "Everything: errors with stack traces, crashes, the full event timeline and current settings") {
                        diagnosticsLauncher.launch("presetcam-diagnostics-${dateStamp()}.txt")
                    }
                    SettingsDivider()
                    ActionRow(
                        "Save Flat to standard LUT (.cube)",
                        "For video shot with the Flat look: this LUT gives back the normal picture in any editor (Resolve, Premiere, LumaFusion, CapCut) as a start for your grade",
                    ) {
                        cubeLauncher.launch("presetcam-flat-to-standard.cube")
                    }
                    SettingsDivider()
                    val lab = remember(context) { com.presetcam.data.LabFlags(context) }
                    var ownRaw by remember { mutableStateOf(lab.ownRawDeveloper) }
                    SwitchRow(
                        "PresetCam RAW developer (lab)",
                        "Opens DNGs in the editor with PresetCam's own developer (camera colour matrices, demosaic, highlight roll-off) instead of the phone's. Compare both before relying on it",
                        ownRaw,
                    ) { on ->
                        ownRaw = on
                        lab.ownRawDeveloper = on
                    }
                    SettingsDivider()
                    var superRes by remember { mutableStateOf(lab.superResolution) }
                    SwitchRow(
                        "Smart photo super-resolution (lab)",
                        "Smart photo merges its 4 frames onto a finer grid using the hand's own movement: up to 25 MP of measured " +
                            "detail instead of 12. Slower to save; hold steady but not on a tripod. Compare with it off",
                        superRes,
                    ) { on ->
                        superRes = on
                        lab.superResolution = on
                    }
                    SettingsDivider()
                    var keepBursts by remember { mutableStateOf(lab.keepRawBursts) }
                    SwitchRow(
                        "Keep RAW bursts (lab)",
                        "Night RAW stacks also save every frame's DNG in Pictures/PresetCam/Bursts, to merge again later. About 24 MB per frame",
                        keepBursts,
                    ) { on ->
                        keepBursts = on
                        lab.keepRawBursts = on
                    }
                    SettingsDivider()
                    ActionRow("Clear diagnostics log", "Start a fresh log, e.g. before reproducing a bug") {
                        confirmClear = true
                    }
                }
            }
            item {
                SettingsGroup("About") {
                    ActionRow("PresetCam ${BuildConfig.VERSION_NAME}", "Uses only what Android exposes; Samsung's own processing is reached only through the Night, Portrait and Retouch extensions") {}
                }
                Spacer(Modifier.height(32.dp))
            }
        }
        SnackbarHost(snackbar)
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

@Composable
private fun PresetRow(preset: CameraPreset, edited: Boolean, onExport: () -> Unit, onDelete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val builtIn = DefaultPresets.ALL.any { it.id == preset.id }
    ActionRow(
        title = preset.name,
        summary = when {
            builtIn && edited -> "Built-in, edited"
            builtIn -> "Built-in"
            else -> "Custom"
        },
        trailing = {
            IconButton(onClick = onExport) { Icon(Icons.Outlined.FileUpload, contentDescription = "Export ${preset.name}", tint = Color.White) }
            if (!builtIn || edited) {
                IconButton(onClick = { confirm = true }) {
                    Icon(
                        if (builtIn) Icons.Outlined.Restore else Icons.Outlined.Delete,
                        contentDescription = if (builtIn) "Reset ${preset.name}" else "Delete ${preset.name}",
                        tint = Color.White,
                    )
                }
            }
        },
        onClick = onExport,
    )
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(if (builtIn) "Reset “${preset.name}”?" else "Delete “${preset.name}”?") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onDelete()
                }) { Text(if (builtIn) "Reset" else "Delete") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
            containerColor = CamColors.Card,
        )
    }
}

private const val JSON_MIME = "application/json"

private const val SHARE_MAX_CHARS = 90_000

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
