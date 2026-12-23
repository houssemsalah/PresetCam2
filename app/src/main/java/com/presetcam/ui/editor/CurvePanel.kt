package com.presetcam.ui.editor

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.develop.CurveChannel
import com.presetcam.domain.develop.CurvePoint
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSection
import com.presetcam.domain.develop.Histogram
import com.presetcam.domain.develop.Profile
import com.presetcam.domain.develop.ToneCurves
import kotlin.math.hypot

/**
 * The tone curve, Lightroom style: Parametric (four range sliders over three split points) or a
 * point curve for all channels or one of red, green and blue. Tap the curve to add a point,
 * drag a point to move it, drag it off the top or bottom to remove it. The photo's histogram
 * sits behind the curve so you can see which tones a point moves.
 */
@Composable
internal fun CurvePanel(state: EditorState, viewModel: EditorViewModel, onType: (DevelopParam) -> Unit) {
    val channel = state.curveChannel
    val curves = state.settings.curve
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val parametricChanged = DevelopParam.inSection(DevelopSection.CURVE).any { state.settings[it] != it.default }
        PanelChip("Parametric", selected = channel == null, marked = parametricChanged, onClick = { viewModel.selectCurveChannel(null) })
        CurveChannel.entries.forEach { ch ->
            PanelChip(
                text = ch.label,
                selected = channel == ch,
                dot = channelColour(ch).takeIf { ch != CurveChannel.MASTER },
                marked = !curves.isDefault(ch),
                onClick = { viewModel.selectCurveChannel(ch) },
            )
        }
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        CurveEditor(state, viewModel, Modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1f))
    }
    if (channel == null) {
        ParamSliders(DevelopParam.inSection(DevelopSection.CURVE), state, viewModel, onType)
    } else {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Tap to add a point. Drag a point off the curve to remove it.",
                fontSize = 12.sp,
                color = EditorColors.Muted,
                modifier = Modifier.weight(1f),
            )
            PanelChip("Reset", enabled = !curves.isDefault(channel) && !state.saving, onClick = { viewModel.resetCurve(channel) })
        }
    }
}

private fun channelColour(ch: CurveChannel): Color = when (ch) {
    CurveChannel.MASTER -> Color.White
    CurveChannel.RED -> Color(0xFFFF5A5A)
    CurveChannel.GREEN -> Color(0xFF5ADB72)
    CurveChannel.BLUE -> Color(0xFF5A8CFF)
}

@Composable
private fun CurveEditor(state: EditorState, viewModel: EditorViewModel, modifier: Modifier) {
    val density = LocalDensity.current
    val grab = with(density) { 22.dp.toPx() }
    val removeBeyond = with(density) { 36.dp.toPx() }
    val channel = state.curveChannel
    val current by rememberUpdatedState(state.settings)
    val histogram = state.histogram
    val lut = remember(state.settings) { ToneCurves.lut(state.settings) }
    Canvas(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, EditorColors.Track, RoundedCornerShape(10.dp))
            .pointerInput(channel, state.saving) {
                if (channel == null || state.saving) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    fun toCurve(p: Offset) = CurvePoint((p.x / w).coerceIn(0f, 1f), (1f - p.y / h).coerceIn(0f, 1f))
                    var points = ToneCurves.tidy(current.curve[channel]).ifEmpty { listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f)) }.toMutableList()
                    // The nearest point under the finger, or a new point on the curve.
                    var index = points.indices.minByOrNull { i -> hypot(points[i].x * w - down.position.x, (1f - points[i].y) * h - down.position.y) } ?: -1
                    if (index < 0 || hypot(points[index].x * w - down.position.x, (1f - points[index].y) * h - down.position.y) > grab) {
                        if (points.size >= ToneCurves.MAX_POINTS) return@awaitEachGesture
                        val x = (down.position.x / w).coerceIn(0.01f, 0.99f)
                        val y = ToneCurves.evaluate(points, x)
                        points.add(CurvePoint(x, y))
                        points.sortBy { it.x }
                        index = points.indexOfFirst { it.x == x }
                        viewModel.moveCurve(channel, points)
                    }
                    val isEnd = index == 0 || index == points.size - 1
                    down.consume()
                    var removed = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        val p = change.position
                        val outside = p.y < -removeBeyond || p.y > h + removeBeyond
                        val next = points.toMutableList()
                        if (outside && !isEnd) {
                            removed = true
                            next.removeAt(index)
                        } else {
                            removed = false
                            val c = toCurve(p)
                            val x = when (index) {
                                0 -> 0f
                                points.size - 1 -> 1f
                                // A point stays between its neighbours, so the curve never folds back.
                                else -> c.x.coerceIn(points[index - 1].x + ToneCurves.MIN_GAP, points[index + 1].x - ToneCurves.MIN_GAP)
                            }
                            next[index] = CurvePoint(x, c.y)
                            points = next
                        }
                        viewModel.moveCurve(channel, next)
                    }
                    if (removed) points.removeAt(index)
                    viewModel.endCurve()
                }
            },
    ) {
        drawGrid()
        if (histogram != null) drawCurveHistogram(histogram, channel)
        // The straight line, for reference.
        drawLine(Color.White.copy(alpha = 0.18f), Offset(0f, size.height), Offset(size.width, 0f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        if (channel == null) {
            // The parametric curve as the engine applies it, without the profile.
            val s = state.settings
            drawCurve(Color.White) { x ->
                ToneCurves.parametric(
                    s[DevelopParam.CURVE_HIGHLIGHTS] / 100f, s[DevelopParam.CURVE_LIGHTS] / 100f,
                    s[DevelopParam.CURVE_DARKS] / 100f, s[DevelopParam.CURVE_SHADOWS] / 100f,
                    s[DevelopParam.CURVE_SPLIT_SHADOWS] / 100f, s[DevelopParam.CURVE_SPLIT_MIDTONES] / 100f, s[DevelopParam.CURVE_SPLIT_HIGHLIGHTS] / 100f, x,
                )
            }
            listOf(DevelopParam.CURVE_SPLIT_SHADOWS, DevelopParam.CURVE_SPLIT_MIDTONES, DevelopParam.CURVE_SPLIT_HIGHLIGHTS).forEach { p ->
                val x = s[p] / 100f * size.width
                drawLine(EditorColors.Accent.copy(alpha = 0.5f), Offset(x, size.height - 8.dp.toPx()), Offset(x, size.height), 2.dp.toPx())
            }
        } else {
            // Other channels faintly, then the active one with its points.
            val curves = state.settings.curve
            CurveChannel.entries.filter { it != channel && !curves.isDefault(it) }.forEach { other ->
                val pts = curves[other]
                drawCurve(channelColour(other).copy(alpha = 0.35f)) { ToneCurves.evaluate(pts, it) }
            }
            val pts = curves[channel]
            drawCurve(channelColour(channel)) { ToneCurves.evaluate(pts, it) }
            val shown = pts.ifEmpty { listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f)) }
            shown.forEach { p ->
                val c = Offset(p.x * size.width, (1f - p.y) * size.height)
                drawCircle(Color.Black, 7.dp.toPx(), c)
                drawCircle(channelColour(channel), 5.dp.toPx(), c)
            }
        }
        if (lut != null && state.settings.profile != Profile.COLOUR && channel == CurveChannel.MASTER) {
            // What the photo actually gets, profile included, as a thin accent line.
            drawCurve(EditorColors.Accent.copy(alpha = 0.6f), 1.dp.toPx()) { ToneCurves.sample(lut, 1, it) }
        }
    }
}

private fun DrawScope.drawGrid() {
    val line = Color.White.copy(alpha = 0.08f)
    for (i in 1..3) {
        val x = size.width * i / 4f
        val y = size.height * i / 4f
        drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f)
        drawLine(line, Offset(0f, y), Offset(size.width, y), 1f)
    }
}

private fun DrawScope.drawCurveHistogram(histogram: Histogram, channel: CurveChannel?) {
    val bins = when (channel) {
        CurveChannel.RED -> histogram.red
        CurveChannel.GREEN -> histogram.green
        CurveChannel.BLUE -> histogram.blue
        else -> histogram.luma
    }
    val peak = histogram.peak.toFloat().coerceAtLeast(1f)
    val n = Histogram.LEVELS
    val path = Path().apply {
        moveTo(0f, size.height)
        for (i in 0 until n) lineTo(i / (n - 1f) * size.width, size.height - (bins[i] / peak).coerceAtMost(1f) * size.height * 0.85f)
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, (channel?.let { channelColour(it) } ?: Color.White).copy(alpha = 0.12f))
}

private fun DrawScope.drawCurve(color: Color, width: Float = 2.dp.toPx(), f: (Float) -> Float) {
    val steps = 96
    val path = Path()
    for (i in 0..steps) {
        val x = i / steps.toFloat()
        val px = x * size.width
        val py = (1f - f(x).coerceIn(0f, 1f)) * size.height
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    drawPath(path, color, style = Stroke(width = width))
}

/** The profiles as a row of tiles, then Amount once a profile other than Colour is picked. */
@Composable
internal fun ProfilePanel(state: EditorState, viewModel: EditorViewModel, onType: (DevelopParam) -> Unit) {
    val current = state.settings.profile
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Profile.entries.forEach { profile ->
            val selected = profile == current
            Column(
                Modifier
                    .width(104.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) EditorColors.AccentSoft else EditorColors.Chip)
                    .border(1.dp, if (selected) EditorColors.Accent else Color.Transparent, RoundedCornerShape(12.dp))
                    .clickable(enabled = !state.saving) { viewModel.setProfile(profile) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(profile.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (selected) EditorColors.Accent else EditorColors.Ink)
                Text(profile.description, fontSize = 11.sp, color = EditorColors.Muted, lineHeight = 13.sp, maxLines = 2)
            }
        }
    }
    if (current != Profile.COLOUR) {
        ParamSlider(DevelopParam.PROFILE_AMOUNT, state, viewModel, onType, label = "${current.label} amount")
    }
    Text(
        "Your sliders keep working on top of the profile.",
        fontSize = 12.sp,
        color = EditorColors.Muted,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    // Lightroom's Calibration panel, so an imported preset's primaries can be seen and changed.
    Text(
        "Calibration",
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = EditorColors.Ink,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).semantics { heading() },
    )
    ParamSliders(DevelopParam.CALIBRATION, state, viewModel, onType)
}
