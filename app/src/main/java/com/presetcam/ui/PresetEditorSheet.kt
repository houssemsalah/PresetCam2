package com.presetcam.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.presetcam.domain.PresetCompatibility
import com.presetcam.domain.PresetCaveats
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ExposureFormat
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.ExtensionKind
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.FocusSetting
import com.presetcam.domain.LensChoice
import com.presetcam.domain.Look
import com.presetcam.domain.ManualWhiteBalance
import com.presetcam.domain.MeteringMode
import com.presetcam.domain.MeteringZones
import com.presetcam.domain.MonoFilter
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.PresetOptions
import com.presetcam.domain.SubjectHint
import com.presetcam.domain.VideoQuality
import com.presetcam.domain.WhiteBalance
import com.presetcam.domain.retouch.RetouchStyle
import com.presetcam.domain.settings.CapturePriority
import com.presetcam.domain.settings.FlashSetting
import com.presetcam.domain.settings.UltraHdrPriority
import com.presetcam.domain.settings.VideoStabilization
import com.presetcam.ui.components.formatZoom
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextOverflow
import com.presetcam.ui.halo.AccentButton
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.GlassTag
import com.presetcam.ui.halo.rememberPresetPicture
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.soft
import java.util.Locale
import kotlin.math.roundToInt
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.halo.PresetStyles

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetEditorSheet(state: CameraUiState, viewModel: CameraViewModel, isRecording: Boolean, title: String = "Edit preset") {
    val preset = state.working
    val caps = state.capabilities
    val update: ((CameraPreset) -> CameraPreset) -> Unit = viewModel::updateWorking
    var askName by rememberSaveable { mutableStateOf(false) }
    val isBuiltIn = DefaultPresets.ALL.any { it.id == state.selectedPresetId }

    val startsFrom = state.presets.firstOrNull { it.id == state.selectedPresetId }?.name

    // The design (13): a page of its own, not a sheet. Close at the upper left, the preset on its
    // photo, its looks, the four sliders most presets need, then every other setting below, and
    // Save across the bottom.
    BackHandler(onBack = viewModel::closeEditor)
    Column(
        Modifier
            .fillMaxSize()
            .background(GROUND)
            // Taps between the controls stay on this page instead of reaching the camera behind it.
            .clickable(interactionSource = null, indication = null, onClick = {})
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("preset_editor"),
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp)) {
            GlassButton(Duo.X, "Close", Modifier.align(Alignment.CenterStart).testTag("preset_editor_close"), turnWithPhone = false, onClick = viewModel::closeEditor)
            Text(title, style = HaloType.Label, color = Color.White, modifier = Modifier.align(Alignment.Center).semantics { heading() })
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PresetPreview(preset, startsFrom.takeIf { it != preset.name })

            val conflicts = PresetCompatibility.conflicts(preset)
            val caveats = PresetCaveats.of(preset, state.capabilities)
            if (conflicts.isNotEmpty() || caveats.isNotEmpty()) {
                NoteCard(
                    title = if (conflicts.isNotEmpty()) "These settings can't work together" else "Limits of this preset",
                    lines = conflicts.map { it.text } + caveats,
                    warn = conflicts.isNotEmpty(),
                )
            }

            state.plan?.warnings?.takeIf { it.isNotEmpty() }?.let { warnings ->
                NoteCard(title = "What the camera will actually do", lines = warnings.map { it.describe() }, warn = false)
            }

            QuickLookCard(preset, state, update)
            NameRow(preset.name) { name -> update { it.copy(name = name) } }

            Text("Camera and capture", style = HaloType.Head, color = Color.White, modifier = Modifier.padding(top = 8.dp).semantics { heading() })

            Section("Mode") {
                ChoiceRow(
                    options = CaptureMode.entries.toList(),
                    selected = preset.mode,
                    label = { if (it == CaptureMode.PHOTO) "Photo" else "Video" },
                    enabled = !isRecording,
                ) { mode -> update { it.copy(mode = mode) } }
            }

            Section("Camera") {
                ChoiceRow(
                    options = CameraFacing.entries.toList(),
                    selected = preset.facing,
                    label = { if (it == CameraFacing.BACK) "Rear" else "Selfie" },
                    enabled = !isRecording,
                ) { facing -> update { it.copy(facing = facing) } }
            }

            Section("Colour") {
                val blocked = FilterSupport.blockReason(preset, hlgVideo = false, gradeVendorPhotos = state.assistant.gradeVendorPhotos)
                if (blocked != null) {
                    Text(blocked, style = MaterialTheme.typography.bodySmall)
                } else {
                    ChoiceRow(
                        options = listOf(false, true),
                        selected = preset.filter.monochrome,
                        label = { if (it) "Black & white" else "Colour" },
                    ) { mono -> update { it.copy(filter = it.filter.copy(monochrome = mono)) } }
                    if (preset.filter.monochrome) {
                        Text("Colour filter (as on a black-and-white film camera)", style = MaterialTheme.typography.bodySmall)
                        ChoiceRow(
                            options = MonoFilter.entries.toList(),
                            selected = preset.filter.monoFilter,
                            label = { it.label },
                        ) { f -> update { it.copy(filter = it.filter.copy(monoFilter = f)) } }
                    }
                    EditorSlider("Tint", signedText(preset.filter.tint), preset.filter.tint, -1f..1f) { v ->
                        update { it.copy(filter = it.filter.copy(tint = v).normalized()) }
                    }
                    EditorSlider(
                        "Saturation",
                        "${(preset.filter.saturation * 100f).roundToInt()}%",
                        preset.filter.saturation,
                        FilterSettings.MIN_SATURATION..FilterSettings.MAX_SATURATION,
                        enabled = !preset.filter.monochrome,
                    ) { v -> update { it.copy(filter = it.filter.copy(saturation = v).normalized()) } }
                    EditorSlider(
                        "Vibrance",
                        signedText(preset.filter.vibrance),
                        preset.filter.vibrance,
                        -1f..1f,
                        enabled = !preset.filter.monochrome,
                    ) { v -> update { it.copy(filter = it.filter.copy(vibrance = v).normalized()) } }
                }
            }

            if (preset.mode == CaptureMode.PHOTO) {
                PhotoSection(preset, caps, update)
            } else {
                VideoSection(preset, caps, update, enabled = !isRecording)
            }

            ExposureSection(preset, caps, update)
            WhiteBalanceSection(preset, caps, update)
            FocusSection(preset, caps, update)

            Section("Zoom ${formatZoom(preset.zoomRatio)}") {
                val min = caps?.minZoom ?: 1f
                val max = (caps?.maxZoom ?: 10f).coerceAtMost(MAX_SLIDER_ZOOM)
                Slider(
                    value = preset.zoomRatio.coerceIn(min, max),
                    onValueChange = { z -> update { it.copy(zoomRatio = (z * 10f).roundToInt() / 10f) } },
                    valueRange = min..max,
                    modifier = Modifier.semantics { contentDescription = "Zoom" },
                )
            }

            OptionsSection(state, preset, isRecording, update)

            Section("Shooting") {
                ChoiceRow(
                    options = SubjectHint.entries.toList(),
                    selected = preset.subject,
                    label = { it.name.lowercase(Locale.ROOT).replaceFirstChar { c -> c.titlecase(Locale.ROOT) } },
                ) { subject -> update { it.copy(subject = subject) } }
                LabeledSwitch("On a tripod (allow slow shutter)", preset.onTripod) { on -> update { it.copy(onTripod = on) } }
            }

            HorizontalDivider(color = CamColors.Divider)
            LabeledSwitch("Favourite (shown first in the preset row)", preset.favourite) { on -> update { it.copy(favourite = on) } }
            preset.createdAt?.let { created ->
                Text(
                    "Created " + java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(created)),
                    style = HaloType.Small,
                    color = CamColors.TextSoft,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SheetButton("Save as new", Duo.Plus, Modifier.weight(1f)) { askName = true }
                SheetButton("Revert changes", Duo.ArrowUUpLeft, Modifier.weight(1f), enabled = state.isModified, onClick = viewModel::resetWorking)
            }
            val shareTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                if (uri != null) viewModel.exportPreset(uri, preset)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SheetButton("Share as a file", Duo.Export, Modifier.weight(1f)) { shareTarget.launch(fileNameFor(preset.name)) }
                SheetButton(
                    if (isBuiltIn) "Reset to default" else "Delete",
                    if (isBuiltIn) Duo.ArrowsClockwise else Duo.Trash,
                    Modifier.weight(1f),
                    tint = if (isBuiltIn) Color.White else CamColors.Record,
                    onClick = viewModel::deleteSelected,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        AccentButton(
            "Save preset",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("preset_save"),
            height = 56.dp,
            enabled = state.isModified,
            onClick = viewModel::saveWorking,
        )
    }

    if (askName) {
        NameDialog(
            initial = "${preset.name} copy",
            onDismiss = { askName = false },
            onConfirm = { name ->
                askName = false
                viewModel.saveWorkingAsNew(name)
            },
        )
    }
}

/** A file name from a preset name: letters, digits and dashes only. */
private fun fileNameFor(name: String): String =
    "presetcam-" + name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "preset" } + ".json"

/**
 * Options this preset keeps for itself. "Default" follows the Camera Assistant setting; any
 * other value applies only while this preset is in use.
 */
@Composable
private fun OptionsSection(
    state: CameraUiState,
    preset: CameraPreset,
    isRecording: Boolean,
    update: ((CameraPreset) -> CameraPreset) -> Unit,
) {
    val caps = state.capabilities
    val options = preset.options
    val setOptions: ((PresetOptions) -> PresetOptions) -> Unit = { change -> update { it.copy(options = change(it.options).normalized()) } }
    val isPhoto = preset.mode == CaptureMode.PHOTO
    Section("This preset's options") {
        if (isPhoto) {
            Text("Self-timer", style = MaterialTheme.typography.bodySmall)
            ChoiceRow(
                options = PresetOptions.TIMER_CHOICES,
                selected = options.timerSeconds,
                label = { if (it == 0) "Off" else "$it s" },
            ) { t -> setOptions { it.copy(timerSeconds = t) } }
            Text("Capture priority", style = MaterialTheme.typography.bodySmall)
            ChoiceRow(
                options = listOf<CapturePriority?>(null) + CapturePriority.entries,
                selected = options.capturePriority,
                label = { it?.let { p -> if (p == CapturePriority.QUALITY) "Quality" else "Speed" } ?: "Default" },
                enabled = !isRecording,
            ) { p -> setOptions { it.copy(capturePriority = p) } }
            if (preset.photoFormat == PhotoFormat.JPEG && preset.extension == ExtensionKind.NONE) {
                Text("Ultra HDR priority (when the lens can't save it)", style = MaterialTheme.typography.bodySmall)
                ChoiceRow(
                    options = listOf<UltraHdrPriority?>(null) + UltraHdrPriority.entries,
                    selected = options.ultraHdrPriority,
                    label = { it?.let { p -> if (p == UltraHdrPriority.LENS) "Lens" else "Ultra HDR" } ?: "Default" },
                    enabled = !isRecording,
                ) { p -> setOptions { it.copy(ultraHdrPriority = p) } }
            }
        }
        Text(if (isPhoto) "Flash" else "Torch", style = MaterialTheme.typography.bodySmall)
        ChoiceRow(
            options = listOf<FlashSetting?>(null) + FlashSetting.entries,
            selected = options.flash,
            label = { it?.name?.lowercase(Locale.ROOT)?.replaceFirstChar { c -> c.titlecase(Locale.ROOT) } ?: "Default" },
            isAvailable = { f ->
                when {
                    f == null || f == FlashSetting.OFF -> true
                    preset.facing == CameraFacing.FRONT -> isPhoto && f == FlashSetting.ON
                    else -> caps?.hasFlash ?: true
                }
            },
        ) { f -> setOptions { it.copy(flash = f) } }
        if (preset.facing == CameraFacing.FRONT && isPhoto) {
            Text("Selfie flash lights the screen white during the photo.", style = MaterialTheme.typography.bodySmall)
        }
        if (!isPhoto) {
            Text("Stabilisation", style = MaterialTheme.typography.bodySmall)
            ChoiceRow(
                options = listOf<VideoStabilization?>(null) + VideoStabilization.entries,
                selected = options.stabilization,
                label = { it?.label() ?: "Default" },
                enabled = !isRecording,
                isAvailable = { st ->
                    when (st) {
                        null, VideoStabilization.OFF -> true
                        VideoStabilization.STANDARD -> caps?.supportsVideoStabilization ?: true
                        VideoStabilization.SUPER_STEADY -> caps?.supportsPreviewStabilization ?: true
                    }
                },
            ) { st -> setOptions { it.copy(stabilization = st) } }
            Text("HDR video (10-bit HLG)", style = MaterialTheme.typography.bodySmall)
            ChoiceRow(
                options = listOf<Boolean?>(null, true, false),
                selected = options.hdrVideo,
                label = { when (it) { null -> "Default"; true -> "On"; false -> "Off" } },
                enabled = !isRecording,
                isAvailable = { it != true || caps?.supportsHlgVideo != false },
            ) { h -> setOptions { it.copy(hdrVideo = h) } }
            LabeledSwitch("9:16 safe-zone guides (Reels, Shorts, TikTok)", options.socialGuides) { on -> setOptions { it.copy(socialGuides = on) } }
        }
        LabeledSwitch("Horizon level", options.showLevel) { on -> setOptions { it.copy(showLevel = on) } }
        if (isPhoto) {
            LabeledSwitch("Focus peaking (in-focus edges glow; viewfinder only)", options.focusPeaking) { on ->
                setOptions { it.copy(focusPeaking = on) }
            }
        }
        if (isPhoto && preset.extension == ExtensionKind.NONE) {
            val retouch = preset.retouch
            LabeledSwitch("Retouch Studio (face-aware retouch on the saved photo)", retouch.enabled, enabled = !isRecording) { on ->
                update { it.copy(retouch = it.retouch.copy(enabled = on)) }
            }
            if (retouch.enabled) {
                ChoiceRow(
                    options = RetouchStyle.entries.filter { it != RetouchStyle.CUSTOM || retouch.style == RetouchStyle.CUSTOM },
                    selected = retouch.style,
                    label = { it.label },
                ) { style -> update { it.copy(retouch = it.retouch.withStyle(style)) } }
                Text(
                    "${retouch.style.description}. Fine-tune each part from the Beauty mode controls.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (isPhoto && preset.extension != ExtensionKind.NONE) {
            val strengthAvailable = state.active?.extensionStrength == true
            val strength = options.extensionStrength
            Text(
                if (strengthAvailable) {
                    "${preset.extension.label()} strength: ${strength?.let { "$it" } ?: "phone default"}"
                } else {
                    "${preset.extension.label()} strength: this phone's extension does not accept a strength value"
                },
                style = MaterialTheme.typography.bodySmall,
            )
            if (strengthAvailable) {
                Slider(
                    value = (strength ?: PresetOptions.MAX_EXTENSION_STRENGTH).toFloat(),
                    onValueChange = { v -> setOptions { it.copy(extensionStrength = v.roundToInt()) } },
                    valueRange = 0f..PresetOptions.MAX_EXTENSION_STRENGTH.toFloat(),
                    modifier = Modifier.semantics { contentDescription = "${preset.extension.label()} strength" },
                )
            }
        }
        if (isPhoto && preset.facing == CameraFacing.BACK && (caps?.lenses?.isNotEmpty() ?: true)) {
            Text("Lens", style = MaterialTheme.typography.bodySmall)
            ChoiceRow(
                options = LensChoice.entries.toList(),
                selected = preset.lens,
                label = {
                    when (it) {
                        LensChoice.FOLLOW_SETTING -> "Default"
                        LensChoice.LOCK -> "Lock this lens"
                        LensChoice.AUTO -> "Camera picks"
                    }
                },
                enabled = !isRecording,
            ) { choice -> update { it.copy(lens = choice) } }
            Text(
                when (preset.lens) {
                    LensChoice.FOLLOW_SETTING -> "Locks the lens of this zoom unless Auto lens switching is on. Gives up the lock when the lens can't save Ultra HDR."
                    LensChoice.LOCK -> "Always this lens, with its own ISO, shutter and aperture limits. Ultra HDR is off on lenses that can't save it."
                    LensChoice.AUTO -> "The camera switches lenses itself, e.g. for a subject closer than this lens can focus."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PhotoSection(preset: CameraPreset, caps: CameraCapabilities?, update: ((CameraPreset) -> CameraPreset) -> Unit) {
    Section("Format") {
        ChoiceRow(
            options = PhotoFormat.entries.toList(),
            selected = preset.photoFormat,
            label = {
                when (it) {
                    PhotoFormat.JPEG -> "JPEG"
                    PhotoFormat.RAW -> "RAW (DNG)"
                    PhotoFormat.RAW_JPEG -> "RAW + JPEG"
                }
            },
            isAvailable = {
                when (it) {
                    PhotoFormat.JPEG -> true
                    PhotoFormat.RAW -> caps?.supportsRaw ?: false
                    PhotoFormat.RAW_JPEG -> caps?.supportsRawPlusJpeg ?: false
                }
            },
        ) { format -> update { it.copy(photoFormat = format) } }
    }
    Section("Samsung processing (CameraX extension)") {
        ChoiceRow(
            options = ExtensionKind.entries.toList(),
            selected = preset.extension,
            label = { it.label() },
            isAvailable = { it == ExtensionKind.NONE || caps?.extensions?.contains(it) == true },
        ) { kind -> update { it.copy(extension = kind) } }
        if (caps != null && caps.extensions.isEmpty()) {
            Text(
                "No vendor extensions are exposed to apps on this lens.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VideoSection(
    preset: CameraPreset,
    caps: CameraCapabilities?,
    update: ((CameraPreset) -> CameraPreset) -> Unit,
    enabled: Boolean,
) {
    Section("Resolution") {
        ChoiceRow(
            options = VideoQuality.entries.toList(),
            selected = preset.video.quality,
            label = { it.label() },
            enabled = enabled,
            isAvailable = { caps?.videoFps?.containsKey(it) ?: true },
        ) { q -> update { it.copy(video = it.video.copy(quality = q)) } }
    }
    Section("Frame rate") {
        ChoiceRow(
            options = listOf(24, 30, 60, 120, 240),
            selected = preset.video.fps,
            label = { if (it > ExposurePlanner.MAX_NORMAL_FPS) "$it slow-mo" else "$it fps" },
            enabled = enabled,
            isAvailable = { fps ->
                val rates = if (fps > ExposurePlanner.MAX_NORMAL_FPS) caps?.highSpeedFps else caps?.videoFps
                rates?.get(preset.video.quality)?.contains(fps) ?: (fps <= ExposurePlanner.MAX_NORMAL_FPS)
            },
        ) { fps -> update { it.copy(video = it.video.copy(fps = fps)) } }
    }
    LabeledSwitch("Record audio", preset.video.audio, enabled) { on -> update { it.copy(video = it.video.copy(audio = on)) } }
}

@Composable
private fun ExposureSection(preset: CameraPreset, caps: CameraCapabilities?, update: ((CameraPreset) -> CameraPreset) -> Unit) {
    val manualAllowed = (caps?.supportsManualSensor ?: false) && preset.extension == ExtensionKind.NONE
    val isoRange = caps?.isoRange
    val shutterRange = caps?.exposureTimeRangeNs
    val isoStops = ExposureFormat.ISO_STOPS.filter { isoRange == null || it in isoRange }
    val shutterStops = ExposureFormat.SHUTTER_STOPS_NANOS.filter { shutterRange == null || it in shutterRange }

    Section("ISO ${preset.exposure.iso?.toString() ?: "Auto"}") {
        LabeledSwitch("Manual ISO", preset.exposure.iso != null, manualAllowed) { on ->
            update { it.copy(exposure = it.exposure.copy(iso = if (on) ExposureFormatDefaults.ISO else null)) }
        }
        val iso = preset.exposure.iso
        if (iso != null && isoStops.isNotEmpty()) {
            StopSlider(isoStops, iso, "ISO") { v -> update { it.copy(exposure = it.exposure.copy(iso = v)) } }
        }
    }
    val shutterLabel = preset.exposure.shutterNanos?.let { ExposureFormat.shutter(it) } ?: "Auto"
    Section("Shutter $shutterLabel") {
        LabeledSwitch("Manual shutter", preset.exposure.shutterNanos != null, manualAllowed) { on ->
            update { it.copy(exposure = it.exposure.copy(shutterNanos = if (on) ExposureFormatDefaults.SHUTTER_NANOS else null)) }
        }
        val shutter = preset.exposure.shutterNanos
        if (shutter != null && shutterStops.isNotEmpty()) {
            StopSlider(shutterStops, shutter, "Shutter") { v -> update { it.copy(exposure = it.exposure.copy(shutterNanos = v)) } }
        }
    }
    if (!manualAllowed && caps != null) {
        Text(
            if (preset.extension != ExtensionKind.NONE) {
                "Extensions control exposure; manual ISO/shutter is off."
            } else {
                "This camera does not expose manual sensor control."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Section("Metering ${MeteringZones.label(preset.exposure.metering)}") {
        ChoiceRow(
            options = MeteringMode.entries.toList(),
            selected = preset.exposure.metering,
            label = { MeteringZones.label(it) },
        ) { mode -> update { it.copy(exposure = it.exposure.copy(metering = mode)) } }
    }
}

@Composable
private fun WhiteBalanceSection(preset: CameraPreset, caps: CameraCapabilities?, update: ((CameraPreset) -> CameraPreset) -> Unit) {
    // Only the presets this camera lists; a saved preset keeps its choice on screen even if this camera lacks it.
    val listed = ExposurePlanner.whiteBalanceChoices(caps).map { WhiteBalance.Preset(it) }
    val current = (preset.whiteBalance as? WhiteBalance.Preset)?.takeIf { it !in listed }
    // One Kelvin choice: it keeps the dialled temperature when it is the current one.
    val kelvin = preset.whiteBalance as? WhiteBalance.Kelvin ?: WhiteBalance.Kelvin(ManualWhiteBalance.DEFAULT_KELVIN)
    val options: List<WhiteBalance> = listOf(WhiteBalance.Auto, WhiteBalance.Locked, kelvin) + listed + listOfNotNull(current)
    Section("White balance") {
        ChoiceRow(
            options = options,
            selected = preset.whiteBalance,
            label = {
                when (it) {
                    WhiteBalance.Auto -> "Auto"
                    WhiteBalance.Locked -> "Auto, then lock"
                    is WhiteBalance.Preset -> it.illuminant.name.lowercase(Locale.ROOT).replace('_', ' ')
                        .replaceFirstChar { c -> c.titlecase(Locale.ROOT) }
                    is WhiteBalance.Kelvin -> "Kelvin"
                }
            },
        ) { wb -> update { it.copy(whiteBalance = wb) } }
        val dialled = preset.whiteBalance as? WhiteBalance.Kelvin
        if (dialled != null) {
            EditorSlider(
                "Temperature",
                "${dialled.kelvin} K",
                dialled.kelvin.toFloat(),
                ManualWhiteBalance.MIN_KELVIN.toFloat()..ManualWhiteBalance.MAX_KELVIN.toFloat(),
            ) { v -> update { it.copy(whiteBalance = dialled.copy(kelvin = ManualWhiteBalance.snap(v))) } }
            EditorSlider(
                "Tint",
                when {
                    dialled.tint > 0 -> "Magenta ${dialled.tint}"
                    dialled.tint < 0 -> "Green ${-dialled.tint}"
                    else -> "0"
                },
                dialled.tint.toFloat(),
                -ManualWhiteBalance.MAX_TINT.toFloat()..ManualWhiteBalance.MAX_TINT.toFloat(),
            ) { v -> update { it.copy(whiteBalance = dialled.copy(tint = v.roundToInt())) } }
        }
        Text(
            "Only the white balance presets this camera offers are listed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FocusSection(preset: CameraPreset, caps: CameraCapabilities?, update: ((CameraPreset) -> CameraPreset) -> Unit) {
    val manualFocus = caps?.supportsManualFocus ?: false
    val minFocus = caps?.minFocusDistanceDiopters ?: 0f
    Section("Focus") {
        ChoiceRow(
            options = listOf("Auto", "Infinity", "Hyperfocal", "Manual"),
            selected = when (preset.focus) {
                FocusSetting.Auto -> "Auto"
                FocusSetting.Infinity -> "Infinity"
                FocusSetting.Hyperfocal -> "Hyperfocal"
                is FocusSetting.Manual -> "Manual"
            },
            label = { it },
            isAvailable = { it == "Auto" || manualFocus },
        ) { choice ->
            update {
                it.copy(
                    focus = when (choice) {
                        "Infinity" -> FocusSetting.Infinity
                        "Hyperfocal" -> FocusSetting.Hyperfocal
                        "Manual" -> FocusSetting.Manual(minFocus / 2f)
                        else -> FocusSetting.Auto
                    },
                )
            }
        }
        if (preset.focus == FocusSetting.Hyperfocal) {
            Text(
                "Focus is set from the lens's focal length, aperture and sensor size so everything from half that distance to infinity is sharp.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val focus = preset.focus
        if (focus is FocusSetting.Manual && minFocus > 0f) {
            val distance = if (focus.diopters <= 0f) "∞" else String.format(Locale.US, "%.2f m", 1f / focus.diopters)
            Text("Distance $distance", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = focus.diopters.coerceIn(0f, minFocus),
                onValueChange = { d -> update { it.copy(focus = FocusSetting.Manual(d)) } },
                valueRange = 0f..minFocus,
                modifier = Modifier.semantics {
                    contentDescription = "Manual focus distance"
                    stateDescription = distance
                },
            )
        }
    }
}

@Composable
private fun <T : Comparable<T>> StopSlider(stops: List<T>, value: T, name: String, onChange: (T) -> Unit) {
    val index = stops.indexOfFirst { it >= value }.let { if (it < 0) stops.lastIndex else it }
    Slider(
        value = index.toFloat(),
        onValueChange = { onChange(stops[it.roundToInt().coerceIn(0, stops.lastIndex)]) },
        valueRange = 0f..stops.lastIndex.coerceAtLeast(1).toFloat(),
        steps = (stops.size - 2).coerceAtLeast(0),
        modifier = Modifier.semantics { contentDescription = name },
    )
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: Boolean = true,
    isAvailable: (T) -> Boolean = { true },
    onSelect: (T) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val available = isAvailable(option)
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                enabled = enabled && available,
                label = { Text(if (available) label(option) else "${label(option)} (n/a)") },
            )
        }
    }
}

@Composable
private fun LabeledSwitch(text: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun NameDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New preset") },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Name") }) },
        confirmButton = { TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private object ExposureFormatDefaults {
    const val ISO: Int = 100
    const val SHUTTER_NANOS: Long = 8_000_000L // 1/125 s
}

private const val EV_LIMIT_THIRDS: Int = 9
private const val MAX_SLIDER_ZOOM: Float = 30f

@Composable
private fun EditorSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    onValue: (Float) -> Unit,
) {
    Text("$label $valueText", style = MaterialTheme.typography.bodySmall)
    com.presetcam.ui.components.ThinSlider(
        value = value,
        onValueChange = onValue,
        valueRange = range,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = label },
    )
}

private fun signedText(value: Float): String {
    val v = (value * 100f).roundToInt()
    return if (v > 0) "+$v" else "$v"
}

/** The sheet itself: solid, a step above the camera's ink, so the sections read as cards on it. */
private val GROUND = Color(0xFF0A0A0B)
private val TILE = Color(0xFF1E1B22)
private val CARD_SHAPE = RoundedCornerShape(28.dp)

/** The preset on a sample photo; it follows every change to the look, strength, warmth and grain. */
@Composable
private fun PresetPreview(preset: CameraPreset, startsFrom: String?) {
    val picture = rememberPresetPicture(preset, width = PREVIEW_WIDTH)
    val style = PresetStyles.of(preset)
    Box(
        Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(CARD_SHAPE)
            .background(TILE)
            .semantics { contentDescription = "Preview of ${preset.name} on a sample photo" },
    ) {
        picture?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()) }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to CamColors.Ink.copy(alpha = 0.75f))))
        GlassTag("Live", Modifier.align(Alignment.TopStart).padding(12.dp), dot = Color.White)
        Row(
            Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Style A: the preset's icon in thin white, with no disc behind it.
            DuoIcon(style.icon, size = 28.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(preset.name.ifBlank { "My look" }, style = HaloType.Title.copy(fontSize = 26.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(startsFrom?.let { "Starts from $it" } ?: style.line, style = HaloType.Small, color = CamColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun NameRow(name: String, onName: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = onName,
        label = { Text("Preset name") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.White,
            focusedLabelColor = Color.White,
            cursorColor = Color.White,
            unfocusedBorderColor = CamColors.GlassLine,
            unfocusedLabelColor = CamColors.TextSoft,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun NoteCard(title: String, lines: List<String>, warn: Boolean) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(TILE).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            DuoIcon(if (warn) Duo.Warning else Duo.Info, tint = if (warn) CamColors.Record else LocalAccent.current, size = 20.dp)
            Text(title, style = HaloType.Label, color = Color.White)
        }
        lines.forEach { Text("• $it", style = HaloType.Small, color = if (warn) CamColors.Record else CamColors.TextSoft) }
    }
}

/** The look strip and the four sliders most presets need: strength, light, warmth and grain. */
@Composable
private fun QuickLookCard(preset: CameraPreset, state: CameraUiState, update: ((CameraPreset) -> CameraPreset) -> Unit) {
    val blocked = FilterSupport.blockReason(preset, hlgVideo = false, gradeVendorPhotos = state.assistant.gradeVendorPhotos)
    // The looks as small photos across the page; the one in use has a white border.
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = "Looks" },
    ) {
        items(Look.entries, key = { it.name }) { look ->
            LookTile(preset, look, selected = look == preset.look) { update { it.copy(look = look) } }
        }
    }
    if (preset.extension != ExtensionKind.NONE) {
        Text("Night and Portrait processing ignore looks: the vendor pipeline controls tone.", style = HaloType.Small, color = CamColors.TextSoft)
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(TILE).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (blocked != null) {
            Text(blocked, style = HaloType.Small, color = CamColors.TextSoft, modifier = Modifier.padding(vertical = 8.dp))
        } else {
            RowSlider("Strength", "${(preset.filter.intensity * 100f).roundToInt()}", preset.filter.intensity, 0f..FilterSettings.MAX_INTENSITY) { v ->
                update { it.copy(filter = it.filter.copy(intensity = v).normalized()) }
            }
        }
        val ev = ExposureFormat.ev(preset.exposure.evThirds)
        RowSlider(
            "Light", ev, preset.exposure.evThirds.toFloat(), -EV_LIMIT_THIRDS.toFloat()..EV_LIMIT_THIRDS.toFloat(),
            steps = EV_LIMIT_THIRDS * 2 - 1, spoken = "Exposure compensation", spokenValue = "$ev EV",
        ) { v -> update { it.copy(exposure = it.exposure.copy(evThirds = v.roundToInt())) } }
        if (blocked == null) {
            RowSlider("Warmth", signedText(preset.filter.warmth), preset.filter.warmth, -1f..1f) { v ->
                update { it.copy(filter = it.filter.copy(warmth = v).normalized()) }
            }
            RowSlider("Grain", "${(preset.filter.grain * 100f).roundToInt()}", preset.filter.grain, 0f..FilterSettings.MAX_GRAIN) { v ->
                update { it.copy(filter = it.filter.copy(grain = v).normalized()) }
            }
        }
    }
}

/** One slider on a line: its name, the slider, its value (the design's four sliders). */
@Composable
private fun RowSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    spoken: String = label,
    spokenValue: String = valueText,
    onValue: (Float) -> Unit,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = HaloType.Body, color = Color.White, modifier = Modifier.width(88.dp))
        com.presetcam.ui.components.ThinSlider(
            value = value,
            onValueChange = onValue,
            valueRange = range,
            steps = steps,
            modifier = Modifier.weight(1f).semantics {
                contentDescription = spoken
                stateDescription = spokenValue
            },
        )
        Text(valueText, style = HaloType.Body, color = Color.White, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
    }
}

@Composable
private fun LookTile(preset: CameraPreset, look: Look, selected: Boolean, onClick: () -> Unit) {
    val picture = rememberPresetPicture(preset.copy(look = look), width = LOOK_TILE_WIDTH)
    Column(
        Modifier
            .width(64.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = look.label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(width = 64.dp, height = 72.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CamColors.Card)
                .then(if (selected) Modifier.border(2.dp, Color.White, RoundedCornerShape(16.dp)) else Modifier),
        ) {
            picture?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()) }
        }
    }
}

@Composable
private fun SheetButton(
    label: String,
    icon: Duo,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoIcon(icon, tint = tint, size = 18.dp)
        Text(label, style = HaloType.Label, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val PREVIEW_WIDTH = 640
private const val LOOK_TILE_WIDTH = 160
