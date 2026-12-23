package com.presetcam.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.soft
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.ContentScale
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.Look
import com.presetcam.ui.halo.PresetSamples
import com.presetcam.ui.halo.rememberPresetPicture

/** A One UI settings group: optional small header, then rows inside one rounded card. */
@Composable
fun SettingsGroup(title: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        if (title != null) {
            Text(
                title,
                color = LocalAccent.current,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 12.dp, bottom = 6.dp, top = 10.dp).semantics { heading() },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(CamColors.Card),
        ) { content() }
    }
}

/**
 * A One UI settings group laid out as lazy items: the small header is one item and every row is its
 * own item, drawn as a slice of the rounded card (top corners on the first row, bottom corners on the
 * last, a hairline between). Rows scroll in and out one by one, so a long group never sits in the list
 * as one tall item that TalkBack and UI tests lose track of while it scrolls.
 */
fun LazyListScope.settingsGroup(title: String?, key: String, rows: Int, row: @Composable (index: Int) -> Unit) {
    item(key = "$key:head") {
        if (title != null) {
            Text(
                title,
                color = LocalAccent.current,
                fontSize = 13.sp,
                modifier = Modifier
                    .padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 6.dp)
                    .semantics { heading() },
            )
        } else {
            Spacer(Modifier.height(6.dp))
        }
    }
    items(count = rows, key = { "$key:$it" }) { index ->
        val first = index == 0
        val last = index == rows - 1
        val shape = RoundedCornerShape(
            topStart = if (first) GROUP_CORNER else 0.dp,
            topEnd = if (first) GROUP_CORNER else 0.dp,
            bottomStart = if (last) GROUP_CORNER else 0.dp,
            bottomEnd = if (last) GROUP_CORNER else 0.dp,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = if (last) 6.dp else 0.dp)
                .clip(shape)
                .background(CamColors.Card),
        ) {
            if (!first) SettingsDivider()
            row(index)
        }
    }
}

private val GROUP_CORNER = 26.dp

/**
 * Title colour of a disabled row: dimmed but still readable (WCAG contrast on the card), because a
 * disabled row now carries its reason in the summary and has to be read, not just seen as grey.
 */
internal val DisabledTitle = Color.White.copy(alpha = 0.62f)

@Composable
fun SettingsDivider() = HorizontalDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp, color = CamColors.Divider)

@Composable
fun ActionRow(title: String, summary: String? = null, enabled: Boolean = true, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (enabled) Color.White else DisabledTitle, style = MaterialTheme.typography.bodyLarge)
            if (summary != null) {
                Text(summary, color = if (enabled) CamColors.Switch else CamColors.Secondary, fontSize = 13.sp)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SwitchRow(title: String, summary: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (enabled) Color.White else DisabledTitle, style = MaterialTheme.typography.bodyLarge)
            if (summary != null) Text(summary, color = CamColors.Secondary, fontSize = 13.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = CamColors.Switch, checkedThumbColor = CamColors.OnAccent, checkedIconColor = CamColors.Switch),
        )
    }
}

/**
 * A row showing the current choice; tapping opens a single-choice dialog. Unsupported options are
 * listed but disabled, with [disabledReason] under them so the user knows why. [summary] replaces
 * the plain label under the title, e.g. to say why the row is disabled or what overrides it; it
 * should still start with the label so the current value reads first.
 */
@Composable
fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: Boolean = true,
    optionEnabled: (T) -> Boolean = { true },
    description: (T) -> String? = { null },
    disabledReason: (T) -> String = { "This phone's camera doesn't offer it" },
    summary: ((T) -> String)? = null,
    onSelect: (T) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    ActionRow(title = title, summary = summary?.invoke(selected) ?: label(selected), enabled = enabled) { open = true }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    options.forEach { option ->
                        val on = optionEnabled(option)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(selected = option == selected, enabled = on, role = Role.RadioButton) {
                                    onSelect(option)
                                    open = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = option == selected,
                                onClick = null,
                                enabled = on,
                                colors = RadioButtonDefaults.colors(selectedColor = CamColors.Switch),
                            )
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(label(option), color = if (on) Color.White else DisabledTitle)
                                (if (on) description(option) else disabledReason(option))?.let {
                                    Text(it, color = CamColors.Secondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
            containerColor = CamColors.Card,
        )
    }
}

/**
 * Backup & restore: one file holds every preset (built-in edits and your own) plus all Camera
 * Assistant, video and viewfinder settings. Import accepts that file, a preset bundle or a single preset.
 */
@Composable
fun BackupCard(
    presetCount: Int,
    extracting: Boolean,
    onExportAll: () -> Unit,
    onImportAll: () -> Unit,
    onExtract: () -> Unit,
) {
    SettingsGroup("Backup & restore") {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "All $presetCount presets and every setting in one .json file. Import restores them on this or another phone; you can pick several files at once.",
                color = CamColors.Secondary,
                fontSize = 14.sp,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onExportAll,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CamColors.Switch, contentColor = CamColors.OnAccent),
                ) {
                    DuoIcon(Duo.UploadSimple, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Export all")
                }
                OutlinedButton(
                    onClick = onImportAll,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) {
                    DuoIcon(Duo.DownloadSimple, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Import all")
                }
            }
            Text(
                "Privacy: these files hold settings, presets and this phone's camera capabilities. " +
                    "No photos, location, contacts or account details are ever written to them.",
                color = CamColors.Secondary,
                fontSize = 12.sp,
            )
            OutlinedButton(
                onClick = onExtract,
                enabled = !extracting,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            ) {
                if (extracting) {
                    CircularProgressIndicator(Modifier.height(20.dp).width(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    DuoIcon(Duo.ClipboardText, size = 18.dp)
                }
                Spacer(Modifier.width(8.dp))
                Text(if (extracting) "Extracting…" else "Extract everything")
            }
            Text(
                "Extract: every feature, setting (value, default, options), preset (as stored and as resolved on this phone), " +
                    "look and filter parameter, adaptive rule and camera capability, plus the full hardware probe, in one .json file.",
                color = CamColors.Secondary,
                fontSize = 12.sp,
            )
        }
    }
}

/**
 * The top of the settings, "Your camera": a wide Presets tile, then Photo, Video, Gestures and
 * Backup as four tiles. Photo, Video and Gestures scroll to their groups; Presets and Backup open
 * their screens.
 */
@Composable
internal fun YourCameraTiles(
    presets: List<CameraPreset>,
    photoLine: String,
    onPresets: () -> Unit,
    onPhoto: () -> Unit,
    onVideo: () -> Unit,
    onGestures: () -> Unit,
    onBackup: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PresetsTile(presets, onPresets)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CameraTile(Duo.Camera, "Photo", photoLine, Modifier.weight(1f), onClick = onPhoto)
            CameraTile(Duo.VideoCamera, "Video", "Steady, sound and quality", Modifier.weight(1f), onClick = onVideo)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CameraTile(Duo.HandTap, "Gestures", "Hold, volume, palm", Modifier.weight(1f), onClick = onGestures)
            CameraTile(Duo.CloudArrowUp, "Backup", "Files or Drive", Modifier.weight(1f), onClick = onBackup)
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** The design's wide tile: how many presets and looks there are, with four of their photos. */
@Composable
private fun PresetsTile(presets: List<CameraPreset>, onClick: () -> Unit) {
    val shown = remember(presets) { presets.filter { it.id in PresetSamples.named }.distinctBy { PresetSamples.of(it) }.take(PHOTOS) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(CamColors.Card)
            .clickable(role = Role.Button, onClickLabel = "Open presets", onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${presets.size} presets", style = HaloType.Title, color = Color.White, maxLines = 1)
            Text("${Look.entries.size - 1} looks, import your own", style = HaloType.Small, color = CamColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
            shown.forEach { preset ->
                val picture = rememberPresetPicture(preset, PresetSamples.ORB_WIDTH)
                Box(Modifier.size(52.dp).clip(CircleShape).background(CamColors.Ink).border(2.dp, CamColors.Ink, CircleShape)) {
                    picture?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().clip(CircleShape)) }
                }
            }
        }
    }
}

private const val PHOTOS = 4

@Composable
private fun CameraTile(icon: Duo, title: String, line: String, modifier: Modifier = Modifier, wide: Boolean = false, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val disc = @Composable {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            DuoIcon(icon, tint = Color.White, size = 28.dp)
        }
    }
    val words = @Composable { m: Modifier ->
        Column(m) {
            Text(title, style = HaloType.Head, color = Color.White, maxLines = 1)
            Text(line, style = HaloType.Small, color = CamColors.TextSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    val tile = modifier
        .fillMaxWidth()
        .heightIn(min = if (wide) 88.dp else 124.dp)
        .clip(RoundedCornerShape(28.dp))
        .background(CamColors.Card)
        .clickable(role = Role.Button, onClickLabel = "Open $title", onClick = onClick)
        .padding(16.dp)
    if (wide) {
        Row(tile, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            disc()
            words(Modifier.weight(1f))
            DuoIcon(Duo.CaretRight, tint = CamColors.TextSoft, size = 20.dp)
        }
    } else {
        Column(tile, verticalArrangement = Arrangement.SpaceBetween) {
            disc()
            Spacer(Modifier.height(12.dp))
            words(Modifier)
        }
    }
}
