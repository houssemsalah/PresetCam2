package com.presetcam.ui.halo

import android.graphics.Bitmap
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RetouchStyle
import com.presetcam.processing.FaceSpotter
import com.presetcam.ui.components.RetouchControl
import com.presetcam.ui.components.ThinSlider
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.fingerSpring
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Which of the portrait's two dials is open over the photo. */
internal enum class PortraitKnob { SKIN, BLUR }

/** Natural, Soft or Glam skin. The lit one turns off with a second tap, which leaves the face as it is. */
@Composable
internal fun RetouchStyles(settings: RetouchSettings, onChange: (RetouchSettings) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(48.dp)
            // Style A: the segment row has no background; only the lit style is a white pill.
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RetouchStyle.entries.filter { it != RetouchStyle.CUSTOM }.forEach { style ->
            val active = !settings.isNoOp && settings.style == style
            Box(
                Modifier
                    .width(74.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .clickable(role = Role.RadioButton, onClickLabel = if (active) "Turn retouch off" else style.description) {
                        onChange(if (active) settings.copy(enabled = false) else settings.withStyle(style).copy(enabled = true))
                    }
                    .semantics(mergeDescendants = true) {
                        selected = active
                        contentDescription = "Retouch style ${style.label}"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.fillMaxWidth().height(36.dp).background(if (active) LocalAccent.current else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        style.label,
                        style = if (active) HaloType.SmallStrong else HaloType.SmallStrong.copy(shadow = PhotoShadow),
                        color = if (active) CamColors.OnAccent else Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * A value on a ring beside the shutter: drag up or down to turn it, tap for its fine settings.
 *
 * @param value 0..100, or null while the phone chooses.
 */
@Composable
internal fun ValueKnob(
    icon: Duo,
    label: String,
    value: Int?,
    text: String,
    open: Boolean,
    enabled: Boolean,
    onValue: (Int) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    val change by rememberUpdatedState(onValue)
    val now by rememberUpdatedState(value ?: AUTO_START)
    var turned by remember { mutableFloatStateOf(0f) }
    val perStep = with(LocalDensity.current) { DP_PER_STEP.toPx() }
    val fade = if (enabled) 1f else 0.4f
    Column(
        modifier
            .width(84.dp)
            .draggable(
                state = rememberDraggableState { dy ->
                    turned = (turned - dy / perStep).coerceIn(0f, 100f)
                    if (turned.roundToInt() != now) change(turned.roundToInt())
                },
                orientation = Orientation.Vertical,
                enabled = enabled,
                onDragStarted = { turned = now.toFloat() },
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = if (open) "Close" else "Fine settings", onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                stateDescription = text
                progressBarRangeInfo = ProgressBarRangeInfo((value ?: AUTO_START).toFloat(), 0f..100f)
                setProgress { target ->
                    if (enabled) change(target.roundToInt().coerceIn(0, 100))
                    enabled
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            ValueRing(value = (value ?: 0) / 100f, width = 4.dp, color = accent.copy(alpha = fade), modifier = Modifier.fillMaxSize())
            // Style A: no disc behind the icon; a white disc only while its settings are open.
            Box(Modifier.size(50.dp).background(if (open) Color.White else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                DuoIcon(icon, tint = (if (open) CamColors.OnAccent else Color.White).copy(alpha = fade), size = if (open) 24.dp else 28.dp)
            }
        }
        Text(label, style = HaloType.SmallStrong.copy(shadow = PhotoShadow), color = Color.White.copy(alpha = fade), maxLines = 1)
        Text(text, style = HaloType.Micro.copy(shadow = PhotoShadow), color = Color.White, maxLines = 1)
    }
}

/** Skin on the shutter's left, the phone's own blur (or beauty) strength on its right. */
@Composable
internal fun BoxScope.PortraitKnobs(
    retouch: RetouchSettings,
    strength: Int?,
    strengthLabel: String,
    strengthWorks: Boolean,
    open: PortraitKnob?,
    onOpen: (PortraitKnob) -> Unit,
    onRetouch: (RetouchSettings) -> Unit,
    onStrength: (Int) -> Unit,
) {
    val skin = if (retouch.isNoOp) 0 else retouch.smoothing
    ValueKnob(
        Duo.Sparkle, "Skin", skin, if (retouch.isNoOp) "Off" else "$skin", open == PortraitKnob.SKIN, enabled = true,
        onValue = { value ->
            val from = if (retouch.isNoOp) RetouchSettings.of(RetouchStyle.NATURAL) else retouch
            onRetouch(from.copy(smoothing = value, style = RetouchStyle.CUSTOM, enabled = true).normalized())
        },
        onOpen = { onOpen(PortraitKnob.SKIN) },
        modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 6.dp),
    )
    // A knob that can't change anything isn't shown (Beauty runs no phone extension, so its
    // "Beauty Auto" knob never did anything, R 1.23.16).
    if (strengthWorks) {
        ValueKnob(
            Duo.Aperture, strengthLabel, strength, strength?.toString() ?: "Auto", open == PortraitKnob.BLUR, enabled = true,
            onValue = onStrength, onOpen = { onOpen(PortraitKnob.BLUR) },
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 6.dp),
        )
    }
}

/** A thin ring filled clockwise from the top up to [value] (0..1). */
@Composable
internal fun ValueRing(value: Float, width: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = width.toPx()
        val inset = stroke / 2
        val box = Size(size.width - stroke, size.height - stroke)
        drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, Offset(inset, inset), box, style = Stroke(stroke))
        if (value > 0f) drawArc(color, -90f, 360f * value.coerceAtMost(1f), false, Offset(inset, inset), box, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/** Every part of the retouch, one slider at a time, on glass over the photo. */
@Composable
internal fun RetouchFine(settings: RetouchSettings, onChange: (RetouchSettings) -> Unit, modifier: Modifier = Modifier) {
    var control by rememberSaveable { mutableStateOf(RetouchControl.SMOOTHING) }
    GlassCard(modifier) {
        // The chips scroll edge to edge inside the card, so a chip at either end is never cut by its padding.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            RetouchControl.entries.forEach { item -> HaloChip(item.label, item == control) { control = item } }
        }
        val value = if (settings.enabled) control.read(settings) else 0
        SliderLine(control.description, value, "$value", Modifier.padding(horizontal = 14.dp)) { v ->
            // Off, every part starts from nothing, so moving one slider does not bring the others along.
            val from = if (settings.enabled) settings else NOTHING
            onChange(control.write(from, v).copy(style = RetouchStyle.CUSTOM, enabled = true).normalized())
        }
    }
}

/** One strength on glass over the photo. */
@Composable
internal fun StrengthFine(label: String, value: Int?, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    GlassCard(modifier) { SliderLine("$label strength", value ?: 100, value?.toString() ?: "Auto", Modifier.padding(horizontal = 14.dp), onChange) }
}

@Composable
private fun SliderLine(description: String, value: Int, text: String, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ThinSlider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
        )
        Text(text, style = HaloType.Label, color = Color.White, modifier = Modifier.width(38.dp))
    }
}

@Composable
private fun GlassCard(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(CARD)
            .background(CamColors.Glass)
            .padding(vertical = 6.dp),
    ) { content() }
}

/** Four corners around each face the viewfinder shows, following it. */
@Composable
internal fun FaceFrames(active: Boolean, everyMs: Long, frame: suspend () -> Bitmap?, modifier: Modifier = Modifier) {
    var faces by remember { mutableStateOf<List<Rect>>(emptyList()) }
    val sample by rememberUpdatedState(frame)
    LaunchedEffect(active, everyMs) {
        faces = emptyList()
        if (!active) return@LaunchedEffect
        FaceSpotter().use { spotter ->
            while (true) {
                sample()?.let { faces = spotter.find(it) }
                delay(everyMs)
            }
        }
    }
    faces.forEachIndexed { index, face ->
        key(index) {
            val shown by animateRectAsState(face, fingerSpring(FOLLOW_STIFFNESS), label = "face")
            Canvas(modifier.fillMaxSize()) { corners(shown) }
        }
    }
}

private fun DrawScope.corners(face: Rect) {
    val margin = face.width * size.width * 0.14f
    val box = Rect(face.left * size.width - margin, face.top * size.height - margin, face.right * size.width + margin, face.bottom * size.height + margin)
    val round = 16.dp.toPx()
    val arm = 14.dp.toPx()
    val path = Path().apply {
        moveTo(box.left, box.top + round + arm); lineTo(box.left, box.top + round)
        quadraticTo(box.left, box.top, box.left + round, box.top); lineTo(box.left + round + arm, box.top)
        moveTo(box.right - round - arm, box.top); lineTo(box.right - round, box.top)
        quadraticTo(box.right, box.top, box.right, box.top + round); lineTo(box.right, box.top + round + arm)
        moveTo(box.right, box.bottom - round - arm); lineTo(box.right, box.bottom - round)
        quadraticTo(box.right, box.bottom, box.right - round, box.bottom); lineTo(box.right - round - arm, box.bottom)
        moveTo(box.left + round + arm, box.bottom); lineTo(box.left + round, box.bottom)
        quadraticTo(box.left, box.bottom, box.left, box.bottom - round); lineTo(box.left, box.bottom - round - arm)
    }
    drawPath(path, CamColors.Ink.copy(alpha = 0.35f), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    drawPath(path, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
}

private val NOTHING = RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 0, underEye = 0, eyes = 0, teeth = 0)
private val CARD = RoundedCornerShape(24.dp)
private val DP_PER_STEP = 1.6.dp
private const val AUTO_START = 50
private const val FOLLOW_STIFFNESS = 500f
