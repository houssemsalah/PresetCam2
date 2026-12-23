package com.presetcam.ui.halo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.CamShapes
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent

/** One choice of a [ControlTile] that opens a list. */
internal class ControlOption(val label: String, val selected: Boolean, val note: String? = null, val tag: String? = null, val onPick: () -> Unit)

/** One labelled round control of the sheet. With [options] a tap opens them; otherwise it runs [onClick]. */
internal class ControlItem(
    val icon: Duo,
    val title: String,
    val value: String,
    /** Spoken name; says what a tap does. */
    val description: String,
    val on: Boolean = false,
    val enabled: Boolean = true,
    /** Greyed but still tappable: the tap says why. */
    val dimmed: Boolean = false,
    val tag: String? = null,
    val options: List<ControlOption> = emptyList(),
    val footnote: String? = null,
    val onClick: () -> Unit = {},
)

/** A row where exactly one of a few choices is on (flash, timer, frame). */
internal class ControlSegments(val icon: Duo, val title: String, val note: String?, val options: List<ControlOption>, val enabled: Boolean = true)

/**
 * Controls: every quick setting with its name and value written out, over the lower part of the
 * camera. The photo stays live above it, so a change is seen as it is made.
 */
@Composable
internal fun ControlsSheet(
    segments: List<ControlSegments>,
    items: List<ControlItem>,
    onAllSettings: (() -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CamShapes.Sheet)
            .background(SHEET)
            .border(1.dp, CamColors.GlassLow, CamShapes.Sheet)
            // Taps between the controls stay on the sheet instead of focusing the camera behind it.
            .clickable(interactionSource = null, indication = null, onClick = {})
            .navigationBarsPadding()
            .testTag("controls_sheet"),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp).size(36.dp, 4.dp).clip(CircleShape).background(CamColors.TextSoft))
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Controls", style = HaloType.Title, color = Color.White, modifier = Modifier.weight(1f).semantics { heading() })
            GlassButton(Duo.X, "Close controls", Modifier.testTag("controls_close"), turnWithPhone = false, onClick = onClose)
        }
        Column(
            Modifier
                .heightIn(max = MAX_BODY)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The design: the first choice (flash) across the sheet with its note, the next two
            // (timer, frame) side by side, then the round controls four to a row.
            // Without a flash (a front camera, an emulator) timer and frame still sit side by side.
            val flash = segments.firstOrNull()?.takeIf { it.title == "Flash" }
            flash?.let { SegmentTile(it, wide = true) }
            segments.filter { it !== flash }.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { Box(Modifier.weight(1f).fillMaxHeight()) { SegmentTile(it, wide = false) } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            items.chunked(COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Top) {
                    row.forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { ControlTile(it) } }
                    repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (onAllSettings != null) {
                Row(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .height(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Settings", onClick = onAllSettings)
                        .padding(horizontal = 12.dp)
                        .semantics(mergeDescendants = true) { contentDescription = "Settings" },
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DuoIcon(Duo.GearSix, size = 22.dp)
                    Text("All camera settings", style = HaloType.Label, color = Color.White)
                    DuoIcon(Duo.CaretRight, tint = CamColors.TextSoft, size = 16.dp)
                }
            }
        }
    }
}

@Composable
private fun SegmentTile(segments: ControlSegments, wide: Boolean) {
    val frame = segments.title == "Frame"
    Column(
        Modifier
            .fillMaxSize()
            .clip(TILE)
            .background(TILE_GROUND)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!frame) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DuoIcon(segments.icon, size = 22.dp)
                Text(segments.title, style = HaloType.Label, color = Color.White)
                if (wide) {
                    // A line on what the choice does, beside its name.
                    segments.note?.let {
                        Text(it, style = HaloType.Small, color = CamColors.TextSoft, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            segments.options.forEach { option ->
                val label = "${segments.title} ${option.label}"
                if (frame) {
                    FrameChoice(option, segments.enabled, label, Modifier.weight(1f))
                } else {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            // Style A: the choice in use is a white pill; the others are plain white words.
                            .background(if (option.selected) Color.White else Color.Transparent)
                            .clickable(enabled = segments.enabled, role = Role.RadioButton, onClickLabel = label, onClick = option.onPick)
                            .then(if (option.tag != null) Modifier.testTag(option.tag) else Modifier)
                            .semantics {
                                contentDescription = label
                                selected = option.selected
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            option.label.removeSuffix("s").takeIf { segments.title == "Timer" } ?: option.label,
                            color = if (option.selected) CamColors.OnAccent else Color.White.copy(alpha = if (segments.enabled) 1f else DISABLED),
                            style = HaloType.SmallStrong,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (frame) Text(segments.title, style = HaloType.Small, color = CamColors.TextSoft, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

/** One photo shape drawn as its outline, with its ratio under it: white when in use. */
@Composable
private fun FrameChoice(option: ControlOption, enabled: Boolean, label: String, modifier: Modifier) {
    val ratio = FrameShapes.ratio(option.label)
    val ink = if (enabled) Color.White else Color.White.copy(alpha = DISABLED)
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.RadioButton, onClickLabel = label, onClick = option.onPick)
            .then(if (option.tag != null) Modifier.testTag(option.tag) else Modifier)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                selected = option.selected
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(FRAME_BOX), contentAlignment = Alignment.BottomCenter) {
            val w = if (ratio >= 1f) FRAME_BOX * 0.62f else FRAME_BOX * 0.62f * ratio
            val h = if (ratio >= 1f) FRAME_BOX * 0.62f / ratio else FRAME_BOX * 0.62f
            Box(
                Modifier
                    .size(w, h)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (option.selected) Color.White else Color.Transparent)
                    .border(1.5.dp, ink, RoundedCornerShape(5.dp)),
            )
        }
        Text(option.label, style = HaloType.Micro, color = ink, maxLines = 1)
    }
}

/** Width over height for a frame label ("3:4", "9:16", "1:1", "Full"). */
internal object FrameShapes {
    private const val FULL = 9f / 19.5f

    fun ratio(label: String): Float {
        val parts = label.split(":")
        val w = parts.getOrNull(0)?.toFloatOrNull()
        val h = parts.getOrNull(1)?.toFloatOrNull()
        return if (w != null && h != null && h > 0f) w / h else FULL
    }
}

@Composable
private fun ControlTile(item: ControlItem) {
    val accent = LocalAccent.current
    var open by remember { mutableStateOf(false) }
    val strong = if (item.enabled && !item.dimmed) 1f else DISABLED
    Box {
        Column(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable(enabled = item.enabled, role = Role.Button, onClickLabel = item.description) {
                    if (item.options.isEmpty()) item.onClick() else open = true
                }
                .then(if (item.tag != null) Modifier.testTag(item.tag) else Modifier)
                .semantics(mergeDescendants = true) {
                    contentDescription = item.description
                    selected = item.on
                }
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Style A: an "on" control is a white disc with a near-black icon; "off" is the bare icon.
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(if (item.on) Color.White else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(
                    item.icon,
                    tint = (if (item.on) CamColors.OnAccent else Color.White).copy(alpha = strong),
                    size = 28.dp,
                )
            }
            Text(
                item.title,
                color = Color.White.copy(alpha = strong),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                item.value,
                color = if (item.on) Color.White else CamColors.TextSoft,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(24.dp), containerColor = CamColors.Card) {
            item.options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(option.label, color = if (option.selected) accent else Color.White)
                            option.note?.let { Text(it, color = CamColors.Secondary, fontSize = 12.sp, lineHeight = 16.sp) }
                        }
                    },
                    onClick = {
                        open = false
                        option.onPick()
                    },
                    modifier = if (option.tag != null) Modifier.testTag(option.tag) else Modifier,
                )
            }
            item.footnote?.let {
                Text(it, color = CamColors.Secondary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.widthIn(max = 280.dp).padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
    }
}

/** Solid, so the ring and the scene behind never show through the controls. */
private val SHEET = Color(0xFF121015)
private val TILE_GROUND = Color(0xFF1E1B22)
private val TILE = RoundedCornerShape(24.dp)
private val MAX_BODY = 560.dp
private val FRAME_BOX = 36.dp
private const val COLUMNS = 4
private const val DISABLED = 0.4f
