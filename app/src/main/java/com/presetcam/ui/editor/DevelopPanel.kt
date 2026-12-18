package com.presetcam.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.develop.DevelopGroup
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.Histogram
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign

/**
 * The sliders of one develop group, Lightroom style: the value is shown as you drag, a slow
 * drag moves in fine steps, a double tap resets the slider and a tap on the value lets you
 * type it. Sliders under a parent (vignette midpoint, sharpening radius ...) appear once the
 * parent is used.
 */
@Composable
internal fun DevelopPanel(state: EditorState, group: DevelopGroup, viewModel: EditorViewModel) {
    var typing by remember { mutableStateOf<DevelopParam?>(null) }
    Column(Modifier.fillMaxWidth().background(EditorColors.Panel)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(EditorColors.Track))
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(group.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = { viewModel.resetGroup(group) }, enabled = !state.settings.isDefault(group) && !state.saving) {
                Text("Reset", fontSize = 13.sp)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 250.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 4.dp),
        ) {
            DevelopParam.inGroup(group).forEach { p ->
                val parent = p.parent
                if (parent != null && state.settings[parent] == parent.default && state.dragging != parent) return@forEach
                DevelopSlider(
                    param = p,
                    value = state.settings[p],
                    active = state.dragging == p,
                    enabled = !state.saving,
                    onStart = { viewModel.startSlider(p) },
                    onMove = { viewModel.moveSlider(p, it) },
                    onEnd = { viewModel.endSlider(p) },
                    onReset = { viewModel.setSlider(p, p.default) },
                    onType = { typing = p },
                )
            }
        }
    }
    typing?.let { p ->
        TypeValueDialog(p, state.settings, onDismiss = { typing = null }) { v ->
            typing = null
            viewModel.setSlider(p, v)
        }
    }
}

/** Below this speed (dp per second) a drag moves the value in fine steps. */
private const val SLOW_DRAG_DP_S = 120f
private const val FINE_FACTOR = 0.2f
private const val DOUBLE_TAP_MS = 300L

@Composable
private fun DevelopSlider(
    param: DevelopParam,
    value: Float,
    active: Boolean,
    enabled: Boolean,
    onStart: () -> Unit,
    onMove: (Float) -> Unit,
    onEnd: () -> Unit,
    onReset: () -> Unit,
    onType: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(value)
    val move by rememberUpdatedState(onMove)
    val start by rememberUpdatedState(onStart)
    val end by rememberUpdatedState(onEnd)
    val reset by rememberUpdatedState(onReset)
    var lastTap by remember { mutableLongStateOf(0L) }
    var fine by remember { mutableStateOf(false) }
    val changed = value != param.default
    val child = param.parent != null

    Column(Modifier.fillMaxWidth().padding(start = if (child) 32.dp else 16.dp, end = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(22.dp)) {
            Text(
                param.label,
                fontSize = if (child) 12.sp else 13.sp,
                color = if (changed || active) EditorColors.Ink else EditorColors.Muted,
                modifier = Modifier.weight(1f),
            )
            if (active && fine) {
                Text("Fine", fontSize = 10.sp, color = EditorColors.Accent, modifier = Modifier.padding(end = 8.dp))
            }
            Text(
                param.format(value) + param.unit,
                fontSize = 13.sp,
                fontWeight = if (changed) FontWeight.SemiBold else FontWeight.Normal,
                color = if (changed || active) EditorColors.Accent else EditorColors.Muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = enabled, onClick = onType)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .pointerInput(param, enabled) {
                    if (!enabled) return@pointerInput
                    val slop = viewConfiguration.touchSlop
                    val slowPx = SLOW_DRAG_DP_S * density
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dragging = false
                        var travelled = 0f
                        var v = current
                        var lastSide = sign(v - param.default)
                        val range = param.max - param.min
                        val width = max(1f, size.width.toFloat())
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (change.isConsumed && !dragging) break
                            val dx = change.positionChange().x
                            if (!dragging) {
                                travelled += dx
                                if (abs(travelled) > slop) {
                                    dragging = true
                                    start()
                                }
                            }
                            if (dragging) {
                                val dt = max(1L, change.uptimeMillis - change.previousUptimeMillis)
                                val speed = abs(dx) / dt * 1000f
                                fine = speed < slowPx
                                val factor = if (fine) FINE_FACTOR else 1f
                                v = (v + dx / width * range * factor).coerceIn(param.min, param.max)
                                val side = sign(param.snap(v) - param.default)
                                if (side != lastSide) {
                                    // A tick when the slider passes its default.
                                    if (lastSide != 0f || side == 0f) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    lastSide = side
                                }
                                move(v)
                                change.consume()
                            }
                        }
                        if (dragging) {
                            fine = false
                            end()
                        } else {
                            val now = down.uptimeMillis
                            if (now - lastTap < DOUBLE_TAP_MS) {
                                lastTap = 0L
                                reset()
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else {
                                lastTap = now
                            }
                        }
                    }
                },
        ) {
            drawTrack(param, value, active)
        }
    }
}

private fun DrawScope.drawTrack(param: DevelopParam, value: Float, active: Boolean) {
    val cy = size.height / 2f
    val h = 3.dp.toPx()
    val range = param.max - param.min
    fun x(v: Float) = (v - param.min) / range * size.width
    drawRoundRect(EditorColors.Track, topLeft = Offset(0f, cy - h / 2f), size = Size(size.width, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(h))
    val from = x(param.default)
    val to = x(value)
    if (abs(to - from) > 0.5f) {
        drawRect(EditorColors.Accent, topLeft = Offset(minOf(from, to), cy - h / 2f), size = Size(abs(to - from), h))
    }
    if (param.bipolar || param.default != param.min) {
        drawLine(EditorColors.Muted, Offset(from, cy - 6.dp.toPx()), Offset(from, cy + 6.dp.toPx()), strokeWidth = 1.dp.toPx())
    }
    val r = (if (active) 10.dp else 8.dp).toPx()
    drawCircle(Color.Black.copy(alpha = 0.3f), radius = r + 1.5f, center = Offset(to, cy + 1f))
    drawCircle(if (value != param.default || active) EditorColors.Accent else EditorColors.Ink, radius = r, center = Offset(to, cy))
}

@Composable
private fun TypeValueDialog(param: DevelopParam, settings: DevelopSettings, onDismiss: () -> Unit, onDone: (Float) -> Unit) {
    var text by remember(param) { mutableStateOf(param.format(settings[param]).removePrefix("+")) }
    val parsed = param.parse(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(DevelopSettings.fullLabel(param)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(8) },
                    singleLine = true,
                    isError = parsed == null,
                    suffix = { if (param.unit.isNotBlank()) Text(param.unit.trim()) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    keyboardActions = KeyboardActions(onDone = { parsed?.let(onDone) }),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "From ${param.format(param.min)} to ${param.format(param.max)}",
                    fontSize = 12.sp,
                    color = if (parsed == null) EditorColors.Danger else EditorColors.Muted,
                )
            }
        },
        confirmButton = { TextButton(onClick = { parsed?.let(onDone) }, enabled = parsed != null) { Text("Set") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * The red, green and blue histogram of the photo on screen, with a triangle at each end that
 * lights up when shadows or highlights are clipped; tapping either shows the clipped pixels.
 */
@Composable
internal fun HistogramView(histogram: Histogram, clipping: Boolean, onToggleClipping: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width = 150.dp, height = 64.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, if (clipping) EditorColors.Accent else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggleClipping),
    ) {
        Canvas(Modifier.matchParentSize().padding(horizontal = 8.dp, vertical = 6.dp)) {
            val peak = histogram.peak.toFloat()
            drawChannel(histogram.red, peak, Color(0xFFFF4D4D))
            drawChannel(histogram.green, peak, Color(0xFF4DFF6A))
            drawChannel(histogram.blue, peak, Color(0xFF4D8BFF))
            val t = 6.dp.toPx()
            val shadowHot = histogram.shadowClip > CLIP_SHOWN
            val highHot = histogram.highlightClip > CLIP_SHOWN
            drawPath(Path().apply { moveTo(0f, 0f); lineTo(t, 0f); lineTo(0f, t); close() }, if (shadowHot) Color(0xFF4D8BFF) else Color.White.copy(alpha = 0.3f))
            drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width - t, 0f); lineTo(size.width, t); close() }, if (highHot) Color(0xFFFF4D4D) else Color.White.copy(alpha = 0.3f))
        }
    }
}

/** A share of clipped pixels the eye would notice. */
private const val CLIP_SHOWN = 0.0005f

private fun DrawScope.drawChannel(bins: IntArray, peak: Float, color: Color) {
    val n = Histogram.LEVELS
    val path = Path()
    path.moveTo(0f, size.height)
    for (i in 0 until n) {
        val x = i / (n - 1f) * size.width
        val y = size.height * (1f - (bins[i] / peak).coerceAtMost(1f))
        path.lineTo(x, y)
    }
    path.lineTo(size.width, size.height)
    path.close()
    drawPath(path, color.copy(alpha = 0.45f), blendMode = androidx.compose.ui.graphics.BlendMode.Screen)
}

/** The compare choices shown in the history sheet, and the photo against which it compares. */
internal fun compareLabel(state: EditorState): String = when (state.compare) {
    CompareMode.OFF -> ""
    else -> state.compareWith ?: "Original"
}
