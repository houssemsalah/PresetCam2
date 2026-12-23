package com.presetcam.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.PresetCamApp
import com.presetcam.camera.MultiExposureState
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.extras.CameraExtras
import com.presetcam.domain.extras.DualLayout
import com.presetcam.domain.extras.ExposureBlend
import com.presetcam.domain.extras.HoldShutter
import com.presetcam.domain.extras.ModeOrder
import com.presetcam.domain.extras.PresetShelf
import com.presetcam.domain.extras.TimeLapsePlan
import com.presetcam.domain.extras.VideoKind
import com.presetcam.ui.settings.ActionRow
import com.presetcam.ui.settings.ChoiceRow
import com.presetcam.ui.settings.SettingsDivider
import com.presetcam.ui.settings.SwitchRow
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType

/**
 * Settings rows for the "Shooting" group: what holding the shutter does, the preset shelf and the
 * mode order, and multiple exposure. [burstOnHold] is the existing burst setting, kept in step so
 * the burst code keeps working as it is.
 */
@Composable
fun CameraExtrasShootingRows(presets: List<CameraPreset>, burstOnHold: Boolean, onBurstOnHold: (Boolean) -> Unit) {
    val controller = rememberExtrasController()
    val extras by controller.extras.collectAsStateWithLifecycle()
    val hold = when {
        extras.holdShutter == HoldShutter.RECORD_VIDEO -> HoldShutter.RECORD_VIDEO
        extras.holdShutter == HoldShutter.BURST && burstOnHold -> HoldShutter.BURST
        else -> HoldShutter.NOTHING
    }
    ChoiceRow(
        title = "Hold the shutter",
        options = HoldShutter.entries,
        selected = hold,
        label = { it.label },
        description = {
            when (it) {
                HoldShutter.RECORD_VIDEO -> "Records while you hold it in photo mode; slide up to zoom"
                HoldShutter.BURST -> "Photos keep coming while you hold it (up to 50)"
                HoldShutter.NOTHING -> "Holding works like a tap"
            }
        },
    ) { choice ->
        controller.update { it.copy(holdShutter = choice) }
        onBurstOnHold(choice == HoldShutter.BURST)
    }
    SettingsDivider()
    var shelfOpen by rememberSaveable { mutableStateOf(false) }
    val hidden = PresetShelf.hiddenCount(presets, extras)
    ActionRow(
        "Presets on the strip",
        "${presets.size - hidden} shown, $hidden hidden. Hidden presets stay in the editor and come back any time",
    ) { shelfOpen = true }
    if (shelfOpen) PresetShelfDialog(presets, extras, onChange = controller::update) { shelfOpen = false }
    SettingsDivider()
    var modesOpen by rememberSaveable { mutableStateOf(false) }
    ActionRow("Arrange modes", "Order the mode strip and hide modes you don't use. Also a long press on the strip") { modesOpen = true }
    if (modesOpen) ModeOrderDialog(extras, onChange = controller::update) { modesOpen = false }
    SettingsDivider()
    SwitchRow(
        "Multiple exposure",
        "Photo modes blend the next ${extras.multiExposureShots} photos into one, like a film double exposure. The single shots are kept too",
        extras.multiExposure,
    ) { v -> controller.update { it.copy(multiExposure = v) } }
    if (extras.multiExposure) {
        SettingsDivider()
        ChoiceRow(
            title = "Shots per multiple exposure",
            options = (CameraExtras.MIN_EXPOSURES..CameraExtras.MAX_EXPOSURES).toList(),
            selected = extras.multiExposureShots,
            label = { "$it shots" },
        ) { v -> controller.update { it.copy(multiExposureShots = v) } }
        SettingsDivider()
        ChoiceRow(
            title = "Blend",
            options = ExposureBlend.entries,
            selected = extras.multiExposureBlend,
            label = { it.label },
            description = { it.description },
        ) { v -> controller.update { it.copy(multiExposureBlend = v) } }
    }
}

/** Settings rows for the "Video" group: time-lapse speed, dual layout, selfie stability, frame rate, photos and sound. */
@Composable
fun CameraExtrasVideoRows() {
    val container = (LocalContext.current.applicationContext as PresetCamApp).container
    val controller = container.cameraExtras
    val extras by controller.extras.collectAsStateWithLifecycle()
    val pro by container.proVideo.settings.collectAsStateWithLifecycle()
    SettingsDivider()
    ChoiceRow(
        title = "Video type",
        options = VideoKind.entries,
        selected = extras.videoKind,
        label = { it.label },
        description = {
            when (it) {
                VideoKind.NORMAL -> "A normal recording"
                VideoKind.TIME_LAPSE -> "Records silently and speeds the video up when you stop"
                VideoKind.DUAL -> "Back and front cameras in one video, up to 1080p 30 fps"
            }
        },
    ) { v -> controller.update { it.copy(videoKind = v) } }
    SettingsDivider()
    ChoiceRow(
        title = "Time-lapse speed",
        options = listOf(0) + CameraExtras.TIME_LAPSE_SPEEDS,
        selected = extras.timeLapseSpeed,
        label = TimeLapsePlan::label,
        description = {
            if (it == 0) "Picks the speed from how long you record, for a clip of about 20 seconds" else "Each second of the time-lapse covers $it seconds of real time"
        },
    ) { v -> controller.update { it.copy(timeLapseSpeed = v) } }
    SettingsDivider()
    ChoiceRow(
        title = "Dual recording inset",
        options = DualLayout.entries,
        selected = extras.dualLayout,
        label = { it.label },
    ) { v -> controller.update { it.copy(dualLayout = v) } }
    SettingsDivider()
    SwitchRow("Front camera as the main picture", "In dual recording, the selfie camera fills the frame and the back camera is the inset", extras.dualFrontMain) { v ->
        controller.update { it.copy(dualFrontMain = v) }
    }
    SettingsDivider()
    SwitchRow(
        "Steadier selfie video",
        "The front camera uses its strongest stabilisation when it has one; the picture is cropped a little more",
        extras.steadySelfie,
    ) { v -> controller.update { it.copy(steadySelfie = v) } }
    SettingsDivider()
    SwitchRow(
        "Horizon lock",
        "Back camera video stays level when you tilt the phone, up to 25 degrees either way. The picture is cropped in, so it looks best from 0.6x. Off with HDR video",
        extras.horizonLock,
    ) { v -> controller.update { it.copy(horizonLock = v) } }
    SettingsDivider()
    SwitchRow(
        "Auto frame rate",
        "In low light 30 fps video may drop to 15 fps and 60 to 30 for a brighter, cleaner picture. 24 fps and manual exposure stay as set",
        extras.autoFrameRate,
    ) { v -> controller.update { it.copy(autoFrameRate = v) } }
    SettingsDivider()
    SwitchRow(
        "Photos while recording",
        "A photo button appears while recording, when the camera can run both streams",
        extras.photosWhileRecording,
    ) { v -> controller.update { it.copy(photosWhileRecording = v) } }
    SettingsDivider()
    SwitchRow(
        "Wind filter",
        "Turns down wind rumble as it comes and goes; voices and music stay as they are",
        pro.windFilter,
    ) { v -> container.proVideo.update { it.copy(windFilter = v) } }
    SettingsDivider()
    SwitchRow(
        "Voice isolation",
        "Lowers steady background noise (traffic, air conditioning, crowd hum) so voices stand out",
        pro.voiceIsolation,
    ) { v -> container.proVideo.update { it.copy(voiceIsolation = v) } }
}

@Composable
private fun rememberExtrasController() = (LocalContext.current.applicationContext as PresetCamApp).container.cameraExtras

/** Choose which presets the camera's strip shows. */
@Composable
fun PresetShelfDialog(presets: List<CameraPreset>, extras: CameraExtras, onChange: ((CameraExtras) -> CameraExtras) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Presets on the strip") },
        text = {
            Column {
                Text(
                    "About 20 suggested presets are shown; favourites and your own presets always are. Hidden ones stay in the editor.",
                    color = CamColors.Secondary,
                    fontSize = 12.sp,
                )
                LazyColumn(Modifier.heightIn(max = 420.dp).padding(top = 8.dp)) {
                    items(presets, key = { it.id }) { preset ->
                        val shown = PresetShelf.onShelf(preset, extras)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Switch, onClickLabel = if (shown) "Hide ${preset.name}" else "Show ${preset.name}") {
                                    onChange { PresetShelf.toggle(it, preset) }
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text((if (preset.favourite) "★ " else "") + preset.name, color = Color.White)
                                Text(describe(preset), color = CamColors.Secondary, fontSize = 12.sp)
                            }
                            Switch(
                                checked = shown,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(checkedTrackColor = CamColors.Switch, checkedThumbColor = CamColors.OnAccent),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = { TextButton(onClick = { onChange(PresetShelf::reset) }) { Text("Suggested") } },
        containerColor = CamColors.Card,
    )
}

private fun describe(preset: CameraPreset): String {
    val kind = if (preset.mode == CaptureMode.VIDEO) "Video" else "Photo"
    val side = if (preset.facing == CameraFacing.FRONT) "front" else "back"
    val origin = if (PresetShelf.isBuiltIn(preset.id)) "" else " · yours"
    return "$kind · $side$origin"
}

/** Order the mode strip and hide modes; Photo and Video always stay. */
@Composable
fun ModeOrderDialog(extras: CameraExtras, onChange: ((CameraExtras) -> CameraExtras) -> Unit, onDismiss: () -> Unit) {
    val modes = ModeOrder.full(extras)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Arrange modes") },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                itemsIndexed(modes, key = { _, mode -> mode.name }) { index, mode ->
                    val fixed = mode.name in ModeOrder.FIXED
                    val visible = mode.name !in extras.hiddenModes
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            mode.label,
                            color = if (visible) Color.White else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onChange { ModeOrder.move(it, mode, -1) } }, enabled = index > 0) {
                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Move ${mode.label} left", tint = Color.White)
                        }
                        IconButton(onClick = { onChange { ModeOrder.move(it, mode, 1) } }, enabled = index < modes.lastIndex) {
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Move ${mode.label} right", tint = Color.White)
                        }
                        Switch(
                            checked = visible,
                            enabled = !fixed,
                            onCheckedChange = { onChange { e -> ModeOrder.toggle(e, mode) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = CamColors.Switch, checkedThumbColor = CamColors.OnAccent),
                            modifier = Modifier.semantics { contentDescription = if (fixed) "${mode.label} always shown" else "Show ${mode.label}" },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = { TextButton(onClick = { onChange(ModeOrder::reset) }) { Text("Default order") } },
        containerColor = CamColors.Card,
    )
}

/** Normal / Time-lapse / Dual, above the mode strip in video mode. */
@Composable
fun VideoKindChips(selected: VideoKind, enabled: Boolean, dualAvailable: Boolean, onSelect: (VideoKind) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        VideoKind.entries.filter { it != VideoKind.DUAL || dualAvailable }.forEach { kind ->
            val active = kind == selected
            Text(
                kind.label,
                color = if (active) CamColors.OnAccent else Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (active) CamColors.Accent else Color.White.copy(alpha = 0.12f))
                    .clickable(enabled = enabled && !active, role = Role.RadioButton, onClickLabel = "${kind.label} video") { onSelect(kind) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/** Shutter for a photo while recording. */
@Composable
fun SnapshotButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GlassButton(Duo.Camera, "Take a photo while recording", size = 56.dp, onClick = onClick)
        Text("Snapshot", style = HaloType.Micro, color = Color.White, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** The running multiple-exposure blend, faintly over the viewfinder, so the next shot can be lined up. */
@Composable
fun MultiExposureGhost(preview: Bitmap?, modifier: Modifier = Modifier) {
    if (preview == null || preview.isRecycled) return
    val image = remember(preview) { preview.asImageBitmap() }
    Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxSize().alpha(GHOST_ALPHA),
    )
}

/** "Multiple exposure 1 of 3" with Save and Start over. */
@Composable
fun MultiExposureBar(state: MultiExposureState, onSave: () -> Unit, onDiscard: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CamColors.Card)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (state.working) "Blending…" else "Multiple exposure ${state.taken} of ${state.total}",
            color = Color.White,
            fontSize = 12.sp,
        )
        Spacer(Modifier.width(4.dp))
        if (state.taken >= 2) TextButton(onClick = onSave, enabled = !state.working) { Text("Save now", fontSize = 12.sp) }
        if (state.taken >= 1) TextButton(onClick = onDiscard, enabled = !state.working) { Text("Start over", fontSize = 12.sp) }
    }
}

/** The preset strip's presets after the shelf: about 20 suggested, plus favourites, your own and the selected one. */
fun shelfPresets(visible: List<CameraPreset>, extras: CameraExtras, selectedId: String?): List<CameraPreset> =
    PresetShelf.shelf(visible, extras, selectedId)

/** The mode strip after the user's order and hidden modes. */
fun arrangedModes(available: List<ShootingMode>, extras: CameraExtras, current: ShootingMode): List<ShootingMode> =
    ModeOrder.apply(available, extras, current)

private const val GHOST_ALPHA = 0.38f
