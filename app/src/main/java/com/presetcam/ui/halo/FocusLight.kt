package com.presetcam.ui.halo

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.rememberReduceMotion
import kotlin.math.roundToInt

/**
 * The focus ring at the tapped point with the light slider beside it: drag up for more light, down
 * for less. The lock under the ring holds focus and light there. It fades after a few idle seconds.
 *
 * @param key changes with every tap; [evThirds] moving also keeps it on screen.
 * @param evThirds the light now, or null when exposure is set by hand and can't slide.
 * @param onGone it faded, so a vertical drag means "presets" again.
 * @param liveThirds the light under the finger mid-slide, unrounded, so the sun moves with it.
 */
@Composable
internal fun FocusLight(position: Offset?, key: Long, evThirds: Int?, onLock: () -> Unit, onGone: () -> Unit, modifier: Modifier = Modifier, liveThirds: Float? = null) {
    if (position == null || key == 0L) return
    val calm = rememberReduceMotion()
    val gone by rememberUpdatedState(onGone)
    val scale = remember(key) { Animatable(if (calm) 1f else 1.35f) }
    val fade = remember(key) { Animatable(1f) }
    var present by remember(key) { mutableStateOf(true) }
    LaunchedEffect(key) { scale.animateTo(1f, motionTween(calm, Motion.FOCUS_IN_MS, Motion.EmphasizedDecelerate)) }
    LaunchedEffect(key, evThirds) {
        fade.snapTo(1f)
        fade.animateTo(0f, motionTween(calm, Motion.FOCUS_OUT_MS, delayMillis = Motion.LIGHT_HOLD_MS))
        present = false
        gone()
    }
    if (!present) return
    val accent = LocalAccent.current
    // From the left edge in every language: the position is where the finger was, not a layout side.
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        val density = LocalDensity.current
        val half = with(density) { RING.toPx() } / 2f
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        // The whole control stays on the photo: the ring marks the exact spot, the slider flips sides.
        val sliderRight = position.x + half + with(density) { SIDE.toPx() } < width
        Box(
            Modifier
                .absoluteOffset { IntOffset((position.x - half).roundToInt(), (position.y - half).roundToInt()) }
                .size(RING)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = fade.value
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Color.Black.copy(alpha = 0.25f), style = Stroke(4.dp.toPx()), radius = size.minDimension / 2 - 2.dp.toPx())
                drawCircle(accent, style = Stroke(2.dp.toPx()), radius = size.minDimension / 2 - 2.dp.toPx())
            }
        }
        if (evThirds != null) {
            val x = if (sliderRight) position.x + half + with(density) { GAP.toPx() } else position.x - half - with(density) { (GAP + KNOB).toPx() }
            val top = (position.y - with(density) { TRACK.toPx() } / 2f).coerceIn(0f, (height - with(density) { TRACK.toPx() }).coerceAtLeast(0f))
            Box(
                Modifier
                    .absoluteOffset { IntOffset(x.roundToInt(), top.roundToInt()) }
                    .size(KNOB, TRACK)
                    .graphicsLayer { alpha = fade.value }
                    .semantics { contentDescription = "Light ${LightSlide.label(evThirds)}. Drag up or down on the photo" },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawLine(accent.copy(alpha = 0.6f), Offset(center.x, 0f), Offset(center.x, size.height), 1.5.dp.toPx())
                }
                // While the finger slides, the sun follows it smoothly, not in thirds-of-a-stop jumps.
                val shown = liveThirds?.takeIf { it.roundToInt() == evThirds } ?: evThirds.toFloat()
                val rise = (shown / LightSlide.MAX_EV_THIRDS).coerceIn(-1f, 1f)
                Box(
                    Modifier
                        .graphicsLayer { translationY = -rise * ((TRACK - KNOB) / 2).toPx() }
                        .size(KNOB),
                    contentAlignment = Alignment.Center,
                ) { DuoIcon(Duo.Sun, size = 28.dp) }
            }
        }
        // Lock, under the ring (above it near the bottom edge). 48 dp to press, smaller to look at.
        val lock = with(density) { LOCK.toPx() }
        val lockY = if (position.y + half + lock < height) position.y + half else position.y - half - lock
        Box(
            Modifier
                .absoluteOffset { IntOffset((position.x - lock / 2).roundToInt(), lockY.roundToInt()) }
                .size(LOCK)
                .graphicsLayer { alpha = fade.value }
                .clickable(role = Role.Button, onClickLabel = "Lock focus and light here", onClick = onLock)
                .testTag("focus_lock")
                .semantics { contentDescription = "Lock focus and light here" },
            contentAlignment = Alignment.Center,
        ) {
            DuoIcon(Duo.Lock, size = 22.dp)
        }
        if (evThirds != null && evThirds != 0) {
            Text(
                "Light ${LightSlide.label(evThirds)}",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = PhotoShadow),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
                    .graphicsLayer { alpha = fade.value }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

private val RING = 76.dp
private val KNOB = 34.dp
// Two stops each way at LightSlide.DP_PER_EV, plus the sun itself: finger and sun move together.
private val TRACK = (34f + 2f * LightSlide.DP_PER_EV * LightSlide.MAX_EV_THIRDS / 3f).dp
private val GAP = 8.dp
private val SIDE = 48.dp
private val LOCK = 48.dp
