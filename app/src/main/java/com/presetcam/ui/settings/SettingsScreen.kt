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
import com.presetcam.BuildConfig
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.CapturePriority
import com.presetcam.domain.settings.GridStyle
import com.presetcam.domain.settings.NoiseReduction
import com.presetcam.domain.settings.Sharpening
import com.presetcam.domain.settings.VideoStabilization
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
fun SettingsScreen(viewModel: CameraViewModel, onBack: () -> Unit, onOpenLab: () -> Unit) {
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
    var confirmClear by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<android.net.Uri?>(null) }
    var exportTarget by remember { mutableStateOf<CameraPreset?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImport = uri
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
                                NoiseReduction.ADAPTIVE -> "Follows ISO: keeps texture in good light, cleans high ISO, softer sharpening on faces"
                                NoiseReduction.MINIMAL -> "Keeps fine detail and grain"
                                NoiseReduction.FAST -> "Light smoothing"
                                NoiseReduction.HIGH_QUALITY -> "Cleanest in low light"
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
                    ) { v -> update { it.copy(capturePriority = v) } }
                    SettingsDivider()
                    SwitchRow(
                        "Auto HDR (Ultra HDR photos)",
                        if (caps?.supportsUltraHdr == true) "JPEG with an HDR gain map; looks normal on SDR screens" else "Not supported on this camera",
                        settings.autoHdr,
                        enabled = caps?.supportsUltraHdr == true,
                    ) { v -> update { it.copy(autoHdr = v) } }
                    SettingsDivider()
                    SwitchRow(
                        "Natural tone",
                        "Our own gentle tone curve instead of the vendor's contrast boost",
                        settings.naturalTone,
                    ) { v -> update { it.copy(naturalTone = v) } }
                    SettingsDivider()
                    SwitchRow(
                        "Protect skin tones",
                        "Looks and filters grade the scene but keep faces the colour the camera saw",
                        settings.protectSkinTones,
                    ) { v -> update { it.copy(protectSkinTones = v) } }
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
                            }
                        },
                    ) { v -> update { it.copy(grid = v) } }
                    SettingsDivider()
                    SwitchRow("Haptic feedback", "Ticks on zoom stops, dials and the shutter", settings.haptics) { v ->
                        update { it.copy(haptics = v) }
                    }
                }
            }
            item {
                SettingsGroup("Reset") {
                    ActionRow("Reset settings", "Camera Assistant and viewfinder options back to defaults") {
                        update { AssistantSettings() }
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
                SettingsGroup("Diagnostics") {
                    ActionRow("Camera Lab", "What this phone exposes to third-party apps", onClick = onOpenLab)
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

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Import config") },
            text = { Text("Presets in the file are added (same names replace yours). Also apply the Camera Assistant settings saved in it, if any?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.importConfig(uri, applySettings = true)
                    pendingImport = null
                }) { Text("Presets and settings") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.importConfig(uri, applySettings = false)
                    pendingImport = null
                }) { Text("Presets only") }
            },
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
