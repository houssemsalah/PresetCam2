package com.presetcam.ui.editor

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.saveable.rememberSaveable
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.develop.DevelopGroup
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSection
import com.presetcam.domain.develop.DevelopUniforms
import com.presetcam.domain.develop.GradeZone
import com.presetcam.domain.develop.MixColour
import com.presetcam.domain.develop.MonoFilter
import com.presetcam.domain.develop.WhiteBalancePreset
import com.presetcam.domain.edit.ColorMath
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// --- The Colour panel's screens --------------------------------------------------------------

/**
 * The Colour panel's "More" row, under its basic sliders (UX analysis §F10): Colour mix, Grading
 * and Black & white, each a screen of its own, collapsed until asked for so the basics come first.
 * It opens by itself when one of them already has changes, and a dot marks which.
 */
@Composable
internal fun MoreSectionsRow(group: DevelopGroup, state: EditorState, viewModel: EditorViewModel) {
    val more = DevelopSection.of(group).filter { it != DevelopSection.BASIC }
    if (more.isEmpty()) return
    val anyChanged = more.any { !state.settings.isDefault(it) }
    var open by rememberSaveable { mutableStateOf(false) }
    val shown = open || anyChanged
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !anyChanged, onClickLabel = if (shown) "Show fewer ${group.label.lowercase()} tools" else "Show more ${group.label.lowercase()} tools") { open = !open }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("More", fontSize = 13.sp, color = EditorColors.Ink, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Text(
                more.joinToString(" · ") { it.label },
                fontSize = 12.sp,
                color = EditorColors.Muted,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (!anyChanged) Text(if (shown) "▴" else "▾", fontSize = 13.sp, color = EditorColors.Muted)
        }
        AnimatedVisibility(
            visible = shown,
            enter = expandVertically(animationSpec = motionTween(Motion.MEDIUM_MS, Motion.EmphasizedDecelerate)) + fadeIn(animationSpec = motionTween()),
            exit = shrinkVertically(animationSpec = motionTween(Motion.SHORT_MS, Motion.EmphasizedAccelerate)) + fadeOut(animationSpec = motionTween(Motion.SHORT_MS)),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                more.forEach { section ->
                    PanelChip(
                        text = SECTION_TABS.getValue(section),
                        marked = !state.settings.isDefault(section),
                        enabled = !state.saving,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.selectSection(group, section) },
                    )
                }
            }
        }
    }
}

private val SECTION_TABS = mapOf(
    DevelopSection.CURVE to "Tone curve",
    DevelopSection.PROFILE to "Profile",
    DevelopSection.MIX to "Colour mix",
    DevelopSection.GRADING to "Grading",
    DevelopSection.MONO to "B&W",
)

/**
 * Auto, Enhance and Smart retouch, and once one ran, its Strength slider (0 to 150%). Smart
 * retouch also adds face retouch and AI denoise where the photo needs them, as steps in the list.
 */
@Composable
internal fun AutoRow(state: EditorState, viewModel: EditorViewModel) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AutoKind.entries.forEach { kind ->
            PanelChip(
                text = kind.label,
                icon = when (kind) {
                    AutoKind.AUTO -> Icons.Outlined.AutoFixHigh
                    AutoKind.ENHANCE -> Icons.Outlined.AutoAwesome
                    AutoKind.RETOUCH -> Icons.Outlined.Face
                },
                selected = state.auto?.kind == kind,
                enabled = !state.autoBusy && !state.saving && state.preview != null,
                onClick = { viewModel.runAuto(kind) },
            )
        }
        if (state.autoBusy) {
            Text("Working it out…", fontSize = 12.sp, color = EditorColors.Muted, modifier = Modifier.align(Alignment.CenterVertically))
        }
    }
    val auto = state.auto ?: return
    ValueSlider(
        label = "${auto.kind.label} strength",
        valueText = "${auto.amount.roundToInt()}%",
        value = auto.amount,
        low = 0f,
        high = EditorViewModel.AUTO_MAX,
        default = 100f,
        snap = { it.roundToInt().toFloat() },
        active = auto.amount != 100f,
        enabled = !state.saving,
        onStart = {},
        onMove = viewModel::moveAutoAmount,
        onEnd = viewModel::endAutoAmount,
        onReset = {
            viewModel.moveAutoAmount(100f)
            viewModel.endAutoAmount()
        },
        onType = null,
    )
}

/**
 * White balance in one chip, "White balance: As shot ▾", that opens the presets, with the
 * eyedropper beside it (UX analysis §F10); Temp and Tint follow as sliders.
 */
@Composable
internal fun WhiteBalanceRow(state: EditorState, viewModel: EditorViewModel) {
    val selected = WhiteBalancePreset.matching(state.settings, state.autoWhiteBalance)
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            PanelChip(
                text = "White balance: ${selected?.label ?: "Custom"} ▾",
                selected = menu,
                enabled = !state.saving,
                onClick = { menu = true },
            )
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                WhiteBalancePreset.entries.forEach { preset ->
                    DropdownMenuItem(
                        text = { Text(preset.label, fontWeight = if (preset == selected) FontWeight.SemiBold else FontWeight.Normal) },
                        enabled = !(preset == WhiteBalancePreset.AUTO && state.autoBusy),
                        trailingIcon = if (preset == selected) {
                            { Icon(Icons.Outlined.Check, contentDescription = "Selected", tint = EditorColors.Accent) }
                        } else {
                            null
                        },
                        onClick = {
                            menu = false
                            viewModel.applyWhiteBalance(preset)
                        },
                    )
                }
            }
        }
        IconChip(
            icon = Icons.Outlined.Colorize,
            description = if (state.picking == PickTarget.WHITE_BALANCE) "Stop picking white balance" else "Pick white balance on the photo",
            selected = state.picking == PickTarget.WHITE_BALANCE,
            enabled = !state.saving && state.preview != null,
            onClick = { viewModel.startPick(if (state.picking == PickTarget.WHITE_BALANCE) null else PickTarget.WHITE_BALANCE) },
        )
        if (state.autoBusy) {
            Text("Working it out…", fontSize = 12.sp, color = EditorColors.Muted)
        }
    }
}

/** Lightroom's colour mixer: pick one of eight colours (or tap it on the photo), then move its hue, saturation and luminance. */
@Composable
internal fun ColourMixPanel(state: EditorState, viewModel: EditorViewModel, onType: (DevelopParam) -> Unit) {
    val colour = state.mixColour
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MixColour.entries.forEach { c ->
            val changed = listOf(c.hueParam, c.saturationParam, c.luminanceParam).any { state.settings[it] != 0f }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                // The whole 48 dp cell takes the tap, and TalkBack reads the colour and whether it is edited (R-042).
                Box(
                    Modifier
                        .size(48.dp)
                        .clickable { viewModel.selectMixColour(c) }
                        .semantics {
                            contentDescription = c.label
                            selected = c == colour
                            stateDescription = if (changed) "Edited" else "Not edited"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(if (c == colour) 30.dp else 24.dp)
                            .clip(CircleShape)
                            .background(Color(c.argb))
                            .border(2.dp, if (c == colour) Color.White else Color.Transparent, CircleShape),
                    )
                }
                Spacer(Modifier.height(3.dp))
                Box(Modifier.size(4.dp).clip(CircleShape).background(if (changed) EditorColors.Ink else Color.Transparent))
            }
        }
        IconChip(
            Icons.Outlined.Colorize,
            "Pick a colour on the photo",
            selected = state.picking == PickTarget.MIX_COLOUR,
            enabled = !state.saving && state.preview != null,
        ) { viewModel.startPick(if (state.picking == PickTarget.MIX_COLOUR) null else PickTarget.MIX_COLOUR) }
    }
    val i = colour.ordinal
    val prev = MixColour.entries[(i + 7) % 8].hue
    val next = MixColour.entries[(i + 1) % 8].hue
    val span = DevelopUniforms.MIX_HUE_SPAN
    val down = colour.hue - span * hueGap(prev, colour.hue)
    val up = colour.hue + span * hueGap(colour.hue, next)
    ParamSlider(colour.hueParam, state, viewModel, onType, label = "Hue", track = (0..6).map { hueColor(down + (up - down) * it / 6f) })
    ParamSlider(colour.saturationParam, state, viewModel, onType, label = "Saturation", track = listOf(hueColor(colour.hue, chroma = 0.005f), hueColor(colour.hue, chroma = 0.16f)))
    ParamSlider(colour.luminanceParam, state, viewModel, onType, label = "Luminance", track = listOf(hueColor(colour.hue, 0.3f, 0.08f), hueColor(colour.hue, 0.92f, 0.06f)))
}

/** Colour grading: a wheel and a luminance slider for each tonal range, then Blending and Balance. */
@Composable
internal fun GradingPanel(state: EditorState, viewModel: EditorViewModel, onType: (DevelopParam) -> Unit) {
    val zone = state.gradeZone
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GradeZone.entries.forEach { z ->
            val sat = state.settings[z.saturationParam]
            PanelChip(
                text = z.label,
                selected = z == zone,
                marked = sat > 0f || state.settings[z.luminanceParam] != 0f,
                dot = if (sat > 0f) hueColor(state.settings[z.hueParam], chroma = 0.04f + 0.1f * sat / 100f) else null,
                modifier = Modifier.weight(1f),
                onClick = { viewModel.selectGradeZone(z) },
            )
        }
    }
    val hue = state.settings[zone.hueParam]
    val sat = state.settings[zone.saturationParam]
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        ColourWheel(
            hue = hue,
            saturation = sat,
            enabled = !state.saving,
            onStart = { viewModel.startGesture(zone.hueParam) },
            onMove = { h, s -> viewModel.moveGesture(zone.hueParam, mapOf(zone.hueParam to h, zone.saturationParam to s)) },
            onEnd = { viewModel.endGesture("Grading: ${zone.label}") },
            modifier = Modifier.size(132.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(zone.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("Hue ${hue.roundToInt()}°", fontSize = 13.sp, color = if (sat > 0f) EditorColors.Ink else EditorColors.Muted)
            Text("Saturation ${sat.roundToInt()}", fontSize = 13.sp, color = if (sat > 0f) EditorColors.Ink else EditorColors.Muted)
            Spacer(Modifier.height(4.dp))
            Text("Drag in the wheel: around for the colour, out for more of it.", fontSize = 11.sp, color = EditorColors.Muted)
            TextButton(
                onClick = { viewModel.applySettings("Reset ${zone.label} grading", mapOf(zone.hueParam to 0f, zone.saturationParam to 0f, zone.luminanceParam to 0f)) },
                enabled = !state.saving && (sat > 0f || hue != 0f || state.settings[zone.luminanceParam] != 0f),
            ) { Text("Reset ${zone.label.lowercase()}", fontSize = 12.sp) }
        }
    }
    ParamSlider(zone.luminanceParam, state, viewModel, onType, label = "Luminance", track = listOf(Color(0xFF1C1C1C), Color(0xFFEDEDED)))
    ParamSlider(DevelopParam.GRADE_BLENDING, state, viewModel, onType)
    ParamSlider(DevelopParam.GRADE_BALANCE, state, viewModel, onType, track = listOf(Color(0xFF2A2A2A), Color(0xFFDADADA)))
}

/** Black and white: on or off, a mix worked out for the photo, film filters, and how light each colour turns. */
@Composable
internal fun MonoPanel(state: EditorState, viewModel: EditorViewModel, onType: (DevelopParam) -> Unit) {
    val on = state.settings[DevelopParam.BW] >= 0.5f
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Black & white", fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = on,
            enabled = !state.saving,
            onCheckedChange = { viewModel.applySettings(if (it) "Black & white on" else "Black & white off", mapOf(DevelopParam.BW to if (it) 1f else 0f)) },
        )
    }
    val filter = MonoFilter.matching(state.settings)
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PanelChip(
            text = "Auto",
            icon = Icons.Outlined.AutoFixHigh,
            enabled = !state.saving && !state.autoBusy && state.preview != null,
            onClick = viewModel::autoMono,
        )
        MonoFilter.entries.forEach { f ->
            PanelChip(
                text = if (f == MonoFilter.NONE) "No filter" else f.label,
                selected = on && filter == f,
                enabled = !state.saving,
                dot = if (f == MonoFilter.NONE) null else Color(FILTER_COLOURS.getValue(f)),
                onClick = { viewModel.applyMonoFilter(f) },
            )
        }
    }
    if (!on) {
        Text(
            "Turn black and white on, or tap Auto, to choose how light each colour turns.",
            fontSize = 12.sp,
            color = EditorColors.Muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        return
    }
    MixColour.entries.forEach { c ->
        ParamSlider(c.monoParam, state, viewModel, onType, label = c.label, track = listOf(Color(0xFF202020), Color(c.argb), Color(0xFFF0F0F0)), indent = false)
    }
}

private val FILTER_COLOURS = mapOf(
    MonoFilter.YELLOW to 0xFFF2D13AL,
    MonoFilter.ORANGE to 0xFFF08A3CL,
    MonoFilter.RED to 0xFFE5484DL,
    MonoFilter.GREEN to 0xFF4CB862L,
    MonoFilter.BLUE to 0xFF3B6FE0L,
)

// --- Controls ----------------------------------------------------------------------------------

/**
 * A colour wheel: the angle is the hue (in OKLab, like the engine, so the colour under the
 * finger is the colour added) and the distance from the middle is the saturation, 0..100.
 */
@Composable
internal fun ColourWheel(
    hue: Float,
    saturation: Float,
    enabled: Boolean,
    onStart: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val start by rememberUpdatedState(onStart)
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    Canvas(
        modifier.pointerInput(enabled) {
            if (!enabled) return@pointerInput
            fun place(p: Offset) {
                val r = min(size.width, size.height) / 2f
                val dx = p.x - size.width / 2f
                val dy = p.y - size.height / 2f
                val s = (hypot(dx, dy) / r).coerceIn(0f, 1f) * 100f
                val h = ((Math.toDegrees(atan2(-dy, dx).toDouble()).toFloat() + 360f) % 360f)
                move(h.roundToInt().toFloat() % 360f, s.roundToInt().toFloat())
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                start()
                place(down.position)
                down.consume()
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    place(change.position)
                    change.consume()
                }
                end()
            }
        },
    ) {
        val r = min(size.width, size.height) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        // Sweep gradients run clockwise on screen; the wheel's hue runs anticlockwise, as in OKLab's a/b plane.
        val stops = (0..24).map { hueColor((360f - it * 15f) % 360f) }
        drawCircle(Brush.sweepGradient(stops, c), radius = r, center = c)
        drawCircle(Brush.radialGradient(listOf(Color(0xFF8A8A8A), Color(0x008A8A8A)), c, r), radius = r, center = c)
        drawCircle(Color.White.copy(alpha = 0.25f), radius = r, center = c, style = Stroke(1.dp.toPx()))
        val a = Math.toRadians(hue.toDouble())
        val d = r * saturation / 100f
        val knob = Offset(c.x + d * cos(a).toFloat(), c.y - d * sin(a).toFloat())
        drawCircle(Color.Black.copy(alpha = 0.35f), radius = 9.dp.toPx(), center = knob + Offset(0f, 1f))
        drawCircle(if (saturation > 0f) hueColor(hue, chroma = 0.04f + 0.1f * saturation / 100f) else Color(0xFF8A8A8A), radius = 8.dp.toPx(), center = knob)
        drawCircle(Color.White, radius = 8.dp.toPx(), center = knob, style = Stroke(2.dp.toPx()))
    }
}

/** A rounded chip for the editor's panels, with an optional icon, colour dot and a mark for "changed". */
@Composable
internal fun PanelChip(
    text: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    dot: Color? = null,
    marked: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            // 32 dp to look at, 48 dp to touch.
            .minimumInteractiveComponentSize()
            .height(32.dp)
            .clip(shape)
            .background(if (selected) EditorColors.AccentSoft else EditorColors.Chip)
            .border(1.dp, if (selected) EditorColors.Accent else Color.Transparent, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                this.selected = selected
                if (marked) stateDescription = "Changed"
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (enabled) EditorColors.Ink else EditorColors.Muted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
        }
        if (dot != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text,
            fontSize = 12.sp,
            maxLines = 1,
            color = when {
                !enabled -> EditorColors.Muted
                selected -> EditorColors.Accent
                else -> EditorColors.Ink
            },
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (marked) {
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(4.dp).clip(CircleShape).background(EditorColors.Accent))
        }
    }
}

@Composable
private fun IconChip(icon: ImageVector, description: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            // 34 dp to look at, 48 dp to touch.
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(CircleShape)
            .background(if (selected) EditorColors.AccentSoft else EditorColors.Chip)
            .border(1.dp, if (selected) EditorColors.Accent else Color.Transparent, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (selected) EditorColors.Accent else EditorColors.Ink, modifier = Modifier.size(18.dp))
    }
}

// --- Picking a colour on the photo ------------------------------------------------------------

/**
 * Covers the photo while the white balance or colour mix eyedropper is on: a magnifier follows
 * the finger so the exact pixels are visible, and lifting the finger on the photo picks there.
 * [photo] is where the photo is drawn; [image] is the preview shown in the magnifier.
 */
@Composable
internal fun PickOverlay(
    target: PickTarget,
    image: ImageBitmap?,
    photo: Rect,
    onPick: (Float, Float) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var finger by remember { mutableStateOf<Offset?>(null) }
    val rect by rememberUpdatedState(photo)
    val pick by rememberUpdatedState(onPick)
    Box(modifier.fillMaxSize()) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var last = down.position
                    finger = last
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        last = change.position
                        finger = last
                        change.consume()
                    }
                    finger = null
                    val r = rect
                    if (r.width > 0f && r.height > 0f && r.contains(last)) {
                        pick((last.x - r.left) / r.width, (last.y - r.top) / r.height)
                    }
                }
            },
        ) {
            val f = finger ?: return@Canvas
            val img = image ?: return@Canvas
            val r = rect
            if (r.width <= 0f || img.width <= 0 || img.height <= 0) return@Canvas
            val radius = LOUPE_RADIUS.toPx()
            val centre = Offset(
                f.x.coerceIn(radius, max(radius, size.width - radius)),
                (f.y - LOUPE_LIFT.toPx()).let { if (it < radius) f.y + LOUPE_LIFT.toPx() else it },
            )
            // The magnifier shows the photo LOUPE_ZOOM times larger than it is drawn on screen.
            val screenPerPixel = r.width / img.width
            val side = (2f * radius / (screenPerPixel * LOUPE_ZOOM)).coerceIn(4f, min(img.width, img.height).toFloat())
            val ix = (f.x - r.left) / screenPerPixel
            val iy = (f.y - r.top) / screenPerPixel
            val sx = (ix - side / 2f).coerceIn(0f, img.width - side)
            val sy = (iy - side / 2f).coerceIn(0f, img.height - side)
            val oval = Path().apply { addOval(Rect(centre, radius)) }
            drawCircle(Color.Black.copy(alpha = 0.4f), radius = radius + 2.dp.toPx(), center = centre + Offset(0f, 2.dp.toPx()))
            clipPath(oval) {
                drawRect(EditorColors.PhotoBackground, topLeft = centre - Offset(radius, radius), size = Size(2 * radius, 2 * radius))
                drawImage(
                    img,
                    srcOffset = IntOffset(sx.toInt(), sy.toInt()),
                    srcSize = IntSize(side.toInt(), side.toInt()),
                    dstOffset = IntOffset((centre.x - radius).toInt(), (centre.y - radius).toInt()),
                    dstSize = IntSize((2 * radius).toInt(), (2 * radius).toInt()),
                )
            }
            // The ring in the middle is the area that is averaged (about 1% of the photo across).
            val sample = max(4.dp.toPx(), max(img.width, img.height) * EditorViewModel.PICK_RADIUS * screenPerPixel * LOUPE_ZOOM)
            val dx = (ix - (sx + side / 2f)) * screenPerPixel * LOUPE_ZOOM
            val dy = (iy - (sy + side / 2f)) * screenPerPixel * LOUPE_ZOOM
            val spot = centre + Offset(dx, dy)
            drawCircle(Color.Black.copy(alpha = 0.6f), radius = sample + 1.dp.toPx(), center = spot, style = Stroke(1.dp.toPx()))
            drawCircle(Color.White, radius = sample, center = spot, style = Stroke(1.5.dp.toPx()))
            drawCircle(Color.White, radius = radius, center = centre, style = Stroke(2.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.8f), radius = 3.dp.toPx(), center = f)
        }
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .clip(CircleShape)
                .background(EditorColors.Chip)
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Colorize, contentDescription = null, tint = EditorColors.Accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(target.hint, fontSize = 13.sp, color = EditorColors.Ink)
            Box(
                Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Stop picking", tint = EditorColors.Ink, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private val LOUPE_RADIUS = 52.dp
private val LOUPE_LIFT = 96.dp
private const val LOUPE_ZOOM = 3f

// --- Colours for tracks and wheels ---------------------------------------------------------

/** The coloured track for sliders whose effect is a colour: Temp runs blue to yellow, Tint green to magenta. */
internal fun trackFor(p: DevelopParam): List<Color>? = when (p) {
    DevelopParam.TEMPERATURE -> listOf(Color(0xFF3D7BD9), Color(0xFFBFC4C9), Color(0xFFE6B03C))
    DevelopParam.TINT -> listOf(Color(0xFF45A85C), Color(0xFFBFC4C9), Color(0xFFCB4FB9))
    else -> null
}

/** The degrees from hue [from] forward to hue [to]. */
private fun hueGap(from: Float, to: Float): Float = ((to - from) % 360f + 360f) % 360f

/** The sRGB colour at OKLab hue [hue] (degrees), [lightness] and [chroma], brought into gamut by lowering chroma. */
internal fun hueColor(hue: Float, lightness: Float = 0.72f, chroma: Float = 0.13f): Color {
    val a = Math.toRadians(hue.toDouble())
    val out = FloatArray(3)
    var c = chroma
    repeat(12) {
        ColorMath.oklabToLinear(lightness, c * cos(a).toFloat(), c * sin(a).toFloat(), out)
        if (out.all { it in -0.001f..1.001f }) return@repeat
        c *= 0.85f
    }
    ColorMath.oklabToLinear(lightness, c * cos(a).toFloat(), c * sin(a).toFloat(), out)
    return Color(
        ColorMath.linearToSrgbExact(out[0].coerceIn(0f, 1f)),
        ColorMath.linearToSrgbExact(out[1].coerceIn(0f, 1f)),
        ColorMath.linearToSrgbExact(out[2].coerceIn(0f, 1f)),
    )
}
