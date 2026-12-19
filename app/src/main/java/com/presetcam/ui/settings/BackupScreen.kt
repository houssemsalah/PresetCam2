package com.presetcam.ui.settings

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.presetcam.camera.PowerReading
import com.presetcam.data.backup.BackupArchive
import com.presetcam.data.backup.BackupContents
import com.presetcam.data.backup.RestoreOptions
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.sharing.QrCodes
import com.presetcam.ui.theme.CamColors
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Backup, sharing and battery, opened from Camera settings: full backups (presets, settings,
 * photo edits) to any place the system file picker offers, Google Drive included; restore with
 * undo; a backup file kept up to date; presets shared as QR codes or files; battery and heat care.
 */
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val viewModel: BackupViewModel = viewModel(factory = BackupViewModel.factory(app))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val care by viewModel.care.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val power by viewModel.power.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var picking by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { viewModel.onClosed() } }
    BackHandler {
        if (state.scanning) viewModel.stopScan() else onBack()
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupArchive.MIME_TYPE)) { uri ->
        if (uri != null) viewModel.backUp(uri)
    }
    val keepLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupArchive.MIME_TYPE)) { uri ->
        if (uri != null) viewModel.keepUpToDate(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.inspect(uri)
    }
    val pictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PICTURES)) { uris ->
        viewModel.scanPictures(uris)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.startScan()
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val offerUndo = state.offerUndo
        val result = snackbar.showSnackbar(
            message,
            actionLabel = if (offerUndo) "Undo" else null,
            duration = if (offerUndo) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        val undo = offerUndo && result == SnackbarResult.ActionPerformed
        viewModel.dismissMessage()
        if (undo) viewModel.undoRestore()
    }

    if (state.scanning) {
        QrScanner(progress = state.scanProgress, onCode = viewModel::onCodeRead, onClose = viewModel::stopScan)
        return
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 16.dp).height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White) }
                Text("Backup, sharing and battery", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
            state.busy?.let { busy ->
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = CamColors.Accent)
                Text("$busy…", color = CamColors.Secondary, fontSize = 13.sp, modifier = Modifier.padding(start = 20.dp, top = 6.dp))
            }
            LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {
                item { BackUpGroup(care.lastBackupMs, onBackUp = { backupLauncher.launch(backupName()) }) }
                item {
                    KeepGroup(
                        on = care.autoBackupUri != null,
                        name = care.autoBackupName,
                        lastMs = care.lastAutoBackupMs,
                        error = care.lastAutoError,
                        onChange = { on -> if (on) keepLauncher.launch(KEPT_NAME) else viewModel.keepUpToDate(null) },
                    )
                }
                item {
                    SettingsGroup("Restore") {
                        ActionRow(
                            "Restore from a backup",
                            "Pick a .${BackupArchive.FILE_EXTENSION} file from this phone or Google Drive. You choose what comes back.",
                            enabled = state.busy == null,
                        ) { restoreLauncher.launch(arrayOf(BackupArchive.MIME_TYPE, "application/octet-stream", "application/x-zip-compressed")) }
                        if (state.canUndo) {
                            SettingsDivider()
                            ActionRow("Undo the last restore", "Puts presets, settings and edits back as they were just before it", enabled = state.busy == null) {
                                viewModel.undoRestore()
                            }
                        }
                    }
                }
                item {
                    SettingsGroup("Share presets") {
                        ActionRow("Share presets", "As a QR code another phone scans, or as a file for any chat app") { picking = true }
                        SettingsDivider()
                        ActionRow("Scan a code", "Adds presets someone shows you on their screen") {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) viewModel.startScan() else cameraPermission.launch(Manifest.permission.CAMERA)
                        }
                        SettingsDivider()
                        ActionRow("Read a code from a picture", "A screenshot or photo of a code someone sent you") {
                            pictureLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                }
                item {
                    SettingsGroup("Battery and heat") {
                        SwitchRow(
                            "Battery and heat care",
                            "When the phone warms up or the battery runs low, the viewfinder runs slower and Smart Auto checks the scene less often. " +
                                "Photos and video keep full quality, and you get a warning before Android slows the camera.",
                            checked = care.powerCare,
                            onChange = viewModel::setPowerCare,
                        )
                        power?.let { reading ->
                            SettingsDivider()
                            Text(powerStatus(reading), color = CamColors.Secondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
                        }
                    }
                }
                item {
                    Text(
                        "Backups hold presets, settings and photo edits, never the photos themselves, your location or account details. " +
                            "Photo edits come back on the phone they were made on; a new phone gives photos new addresses.",
                        color = CamColors.Secondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    state.restore?.let { contents -> RestoreDialog(contents, onRestore = viewModel::restore, onDismiss = viewModel::cancelRestore) }
    if (picking) {
        PresetPicker(
            presets = presets,
            onCode = { picking = false; viewModel.share(it) },
            onFile = { picking = false; viewModel.sendFile(it) },
            onDismiss = { picking = false },
        )
    }
    state.share?.let { share ->
        ShareCodesDialog(
            share = share,
            onSendFile = { viewModel.sendFile(share.presets) },
            onSendPicture = { part, label -> viewModel.sendCodePicture(part, label) },
            onDismiss = viewModel::closeShare,
        )
    }
    state.scanned?.let { scanned ->
        AlertDialog(
            onDismissRequest = viewModel::cancelScanned,
            title = { Text(if (scanned.names.size == 1) "Add this preset?" else "Add ${scanned.names.size} presets?") },
            text = { Text(scanned.names.joinToString("\n")) },
            confirmButton = { TextButton(onClick = viewModel::importScanned) { Text("Add") } },
            dismissButton = { TextButton(onClick = viewModel::cancelScanned) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BackUpGroup(lastBackupMs: Long, onBackUp: () -> Unit) {
    SettingsGroup("Back up") {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Presets, camera and pro video settings, battery care and your saved photo edits in one file. " +
                    "To keep it in Google Drive, pick Drive in the file picker.",
                color = CamColors.Secondary,
                fontSize = 14.sp,
            )
            Button(
                onClick = onBackUp,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CamColors.Switch, contentColor = Color.White),
            ) {
                Icon(Icons.Outlined.Backup, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Back up now")
            }
            Text(
                if (lastBackupMs > 0) "Last backup: ${formatTime(lastBackupMs)}" else "No backup yet",
                color = CamColors.Secondary,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun KeepGroup(on: Boolean, name: String?, lastMs: Long, error: String?, onChange: (Boolean) -> Unit) {
    SettingsGroup(null) {
        val summary = when {
            !on -> "Pick a file once (Google Drive works); PresetCam rewrites it when you open the app after a change"
            error != null -> "Not updated: $error"
            lastMs > 0 -> "Updated ${formatTime(lastMs)}" + (name?.let { " in $it" } ?: "")
            else -> "Waiting for the first copy"
        }
        SwitchRow("Keep a backup up to date", summary, checked = on, onChange = onChange)
    }
}

@Composable
private fun RestoreDialog(contents: BackupContents, onRestore: (RestoreOptions) -> Unit, onDismiss: () -> Unit) {
    val m = contents.manifest
    var presets by remember { mutableStateOf(contents.config != null) }
    var replace by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(contents.config != null && m.settings) }
    var video by remember { mutableStateOf(contents.proVideo != null) }
    var edits by remember { mutableStateOf(contents.edits.isNotEmpty()) }
    var care by remember { mutableStateOf(contents.care != null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore this backup?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Made ${formatTime(m.createdAtEpochMs)} with PresetCam ${m.appVersion}.", color = CamColors.Secondary, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                if (contents.config != null) {
                    CheckRow(if (m.presets == 1) "1 preset" else "${m.presets} presets", presets) { presets = it }
                    if (presets) CheckRow("Replace my presets instead of adding to them", replace, indent = true) { replace = it }
                    if (m.settings) CheckRow("Camera settings", settings) { settings = it }
                }
                if (contents.proVideo != null) CheckRow("Pro video settings", video) { video = it }
                if (contents.edits.isNotEmpty()) CheckRow(if (contents.edits.size == 1) "1 photo edit" else "${contents.edits.size} photo edits", edits) { edits = it }
                if (contents.care != null) CheckRow("Battery care setting", care) { care = it }
                Spacer(Modifier.height(8.dp))
                Text("A safety copy is made first, so you can undo this.", color = CamColors.Secondary, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(
                enabled = presets || settings || video || edits || care,
                onClick = { onRestore(RestoreOptions(presets, replace && presets, settings, video, edits, care)) },
            ) { Text("Restore") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, indent: Boolean = false, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(start = if (indent) 32.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange, colors = CheckboxDefaults.colors(checkedColor = CamColors.Switch))
        Text(label, fontSize = 15.sp)
    }
}

@Composable
private fun PresetPicker(presets: List<CameraPreset>, onCode: (List<CameraPreset>) -> Unit, onFile: (List<CameraPreset>) -> Unit, onDismiss: () -> Unit) {
    // The user's own and edited presets first: those are the ones worth sharing.
    val ordered = remember(presets) { presets.sortedBy { if (it.builtIn) 1 else 0 } }
    var chosen by remember { mutableStateOf(setOf<String>()) }
    val selected = ordered.filter { it.id in chosen }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share presets") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(ordered, key = { it.id }) { preset ->
                    CheckRow(preset.name + if (preset.builtIn) "" else "  (yours)", preset.id in chosen) { on ->
                        chosen = if (on) chosen + preset.id else chosen - preset.id
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = selected.isNotEmpty(), onClick = { onCode(selected) }) { Text("Show code") } },
        dismissButton = { TextButton(enabled = selected.isNotEmpty(), onClick = { onFile(selected) }) { Text("Send file") } },
    )
}

@Composable
private fun ShareCodesDialog(share: SharedCodes, onSendFile: () -> Unit, onSendPicture: (String, String) -> Unit, onDismiss: () -> Unit) {
    var index by remember(share) { mutableIntStateOf(0) }
    val part = share.parts[index]
    val image = remember(part) { QrCodes.encode(part)?.let { BackupViewModel.renderQr(it, QR_PREVIEW_PX).asImageBitmap() } }
    val label = if (share.parts.size == 1) share.title else "${share.title} ${index + 1} of ${share.parts.size}"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(share.title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (share.parts.size == 1) {
                        "On the other phone: PresetCam, Camera settings, Backup, sharing and battery, Scan a code."
                    } else {
                        "This share is ${share.parts.size} codes; scan them all, in any order."
                    },
                    color = CamColors.Secondary,
                    fontSize = 13.sp,
                )
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = "QR code for $label",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(Color.White, RoundedCornerShape(12.dp)).padding(6.dp),
                    )
                }
                if (share.parts.size > 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = index > 0, onClick = { index-- }) { Text("Previous") }
                        Text("${index + 1} of ${share.parts.size}", modifier = Modifier.padding(horizontal = 8.dp))
                        TextButton(enabled = index < share.parts.lastIndex, onClick = { index++ }) { Text("Next") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onSendPicture(part, label) }) { Text("Send this code") }
                    TextButton(onClick = onSendFile) { Text("Send as file") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private fun powerStatus(reading: PowerReading): String {
    val heat = when {
        reading.thermalStatus >= THERMAL_SEVERE -> "too hot"
        reading.thermalStatus >= THERMAL_MODERATE -> "warm"
        reading.headroom != null && reading.headroom >= HEADROOM_NEAR -> "near its heat limit"
        reading.headroom != null && reading.headroom >= HEADROOM_WARMING -> "warming up"
        else -> "normal"
    }
    val battery = reading.batteryPercent?.let { "Battery $it%" + if (reading.charging) " (charging)" else "" } ?: "Battery level unknown"
    val saver = if (reading.batterySaver) ", battery saver on" else ""
    return "Now: $battery$saver, phone temperature $heat."
}

private fun formatTime(ms: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

private fun backupName(): String = "PresetCam backup ${SimpleDateFormat("yyyy-MM-dd HHmm", Locale.US).format(Date())}.${BackupArchive.FILE_EXTENSION}"

private const val KEPT_NAME = "PresetCam backup (kept up to date).${BackupArchive.FILE_EXTENSION}"
private const val MAX_PICTURES = 8
private const val QR_PREVIEW_PX = 900
private const val THERMAL_MODERATE = 2
private const val THERMAL_SEVERE = 3
private const val HEADROOM_WARMING = 0.7f
private const val HEADROOM_NEAR = 0.85f
