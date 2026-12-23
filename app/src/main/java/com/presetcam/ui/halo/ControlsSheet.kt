package com.presetcam.ui.halo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).size(36.dp, 4.dp).clip(CircleShape).background(CamColors.TextSoft))
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Controls", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() })
            GlassButton(Duo.X, "Close controls", Modifier.testTag("controls_close"), size = 44.dp, turnWithPhone = false, onClick = onClose)
        }
        Column(
            Modifier
                .heightIn(max = MAX_BODY)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            segments.forEach { SegmentTile(it) }
            items.chunked(COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Top) {
                    row.forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { ControlTile(it) } }
                    repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (onAllSettings != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(CircleShape)
                        .background(TILE_GROUND)
                        .clickable(role = Role.Button, onClickLabel = "Settings", onClick = onAllSettings)
                        .semantics(mergeDescendants = true) { contentDescription = "Settings" },
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DuoIcon(Duo.GearSix, accent = LocalAccent.current, size = 20.dp)
                    Text("All camera settings", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SegmentTile(segments: ControlSegments) {
    val accent = LocalAccent.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(TILE)
            .background(TILE_GROUND)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(CamColors.GlassHigh), contentAlignment = Alignment.Center) {
                DuoIcon(segments.icon, accent = accent, size = 22.dp)
            }
            Column(Modifier.weight(1f)) {
                Text(segments.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                // A line on what the choice does, under its name.
                segments.note?.let { Text(it, color = CamColors.TextSoft, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
        }
        Row(Modifier.fillMaxWidth().clip(CircleShape).background(CamColors.GlassLow).padding(3.dp).selectableGroup()) {
            segments.options.forEach { option ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(if (option.selected) accent else Color.Transparent)
                        .clickable(enabled = segments.enabled, role = Role.RadioButton, onClickLabel = "${segments.title} ${option.label}", onClick = option.onPick)
                        .then(if (option.tag != null) Modifier.testTag(option.tag) else Modifier)
                        .semantics {
                            contentDescription = "${segments.title} ${option.label}"
                            selected = option.selected
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        option.label,
                        color = if (option.selected) CamColors.OnAccent else Color.White.copy(alpha = if (segments.enabled) 1f else DISABLED),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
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
            Box(
                Modifier.size(60.dp).clip(CircleShape).background(if (item.on) accent else TILE_GROUND),
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(
                    item.icon,
                    tint = (if (item.on) CamColors.OnAccent else Color.White).copy(alpha = strong),
                    accent = (if (item.on) CamColors.OnAccent else accent).copy(alpha = strong),
                    size = 26.dp,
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
                color = if (item.on) accent else CamColors.TextSoft,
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
private val TILE = RoundedCornerShape(28.dp)
private val MAX_BODY = 520.dp
private const val COLUMNS = 4
private const val DISABLED = 0.4f
