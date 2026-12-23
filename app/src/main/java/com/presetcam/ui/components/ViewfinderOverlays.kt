package com.presetcam.ui.components

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.scale
import com.presetcam.domain.FocusPeaking
import com.presetcam.domain.settings.GridStyle
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.rememberReduceMotion
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.Motion
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun GridOverlay(style: GridStyle, modifier: Modifier = Modifier) {
    if (style == GridStyle.OFF) return
    Canvas(modifier.fillMaxSize()) {
        val line = Color.White.copy(alpha = 0.35f)
        val stroke = 1.dp.toPx()
        when (style) {
            GridStyle.THIRDS -> for (i in 1..2) {
                val x = size.width * i / 3f
                val y = size.height * i / 3f
                drawLine(line, Offset(x, 0f), Offset(x, size.height), stroke)
                drawLine(line, Offset(0f, y), Offset(size.width, y), stroke)
            }
            GridStyle.SQUARE -> {
                val side = minOf(size.width, size.height)
                val top = (size.height - side) / 2f
                for (i in 1..2) {
                    val x = side * i / 3f + (size.width - side) / 2f
                    drawLine(line, Offset(x, top), Offset(x, top + side), stroke)
                    val y = top + side * i / 3f
                    drawLine(line, Offset(0f, y), Offset(size.width, y), stroke)
                }
                drawLine(line, Offset(0f, top), Offset(size.width, top), stroke)
                drawLine(line, Offset(0f, top + side), Offset(size.width, top + side), stroke)
            }
            GridStyle.GOLDEN -> for (ratio in floatArrayOf(GOLDEN_MINOR, 1f - GOLDEN_MINOR)) {
                val x = size.width * ratio
                val y = size.height * ratio
                drawLine(line, Offset(x, 0f), Offset(x, size.height), stroke)
                drawLine(line, Offset(0f, y), Offset(size.width, y), stroke)
            }
            GridStyle.OFF -> Unit
        }
    }
}

/** 1 - 1/φ: the golden-section lines sit at 38.2% and 61.8%. */
private const val GOLDEN_MINOR: Float = 0.381966f

/** The square focus reticle at the tapped point; it shrinks in, then fades. [key] restarts it. */
@Composable
fun FocusReticle(position: Offset?, key: Long, modifier: Modifier = Modifier) {
    if (position == null) return
    val scale = remember(key) { Animatable(1.4f) }
    val alpha = remember(key) { Animatable(1f) }
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(key) {
        scale.animateTo(1f, motionTween(reduceMotion, Motion.FOCUS_IN_MS, Motion.EmphasizedDecelerate))
        alpha.animateTo(0f, motionTween(reduceMotion, Motion.FOCUS_OUT_MS, delayMillis = Motion.FOCUS_HOLD_MS))
    }
    val sizePx = with(LocalDensity.current) { 72.dp.toPx() }
    // Top left, not top start: the position is in sensor pixels, which RTL must not mirror.
    Box(modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        Canvas(
            Modifier
                .absoluteOffset { IntOffset((position.x - sizePx / 2).roundToInt(), (position.y - sizePx / 2).roundToInt()) }
                .size(72.dp)
                .alpha(alpha.value),
        ) {
            val s = scale.value
            val side = size.width * s
            val inset = (size.width - side) / 2f
            drawRoundRect(
                color = CamColors.Accent,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(side, side),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                style = Stroke(1.5.dp.toPx()),
            )
        }
    }
}

@Composable
fun CountdownBadge(seconds: Int?, modifier: Modifier = Modifier) {
    if (seconds == null) return
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            "$seconds",
            color = Color.White,
            fontSize = 96.sp,
            fontWeight = FontWeight.Light,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            // A dark disc behind the number: white on a bright scene had nothing to stand out against.
            modifier = Modifier
                .size(COUNTDOWN_DISC)
                .clip(CircleShape)
                .background(CamColors.Scrim)
                .wrapContentHeight(Alignment.CenterVertically)
                .testTag("countdown")
                .semantics {
                liveRegion = LiveRegionMode.Assertive
                contentDescription = "$seconds seconds"
            },
        )
    }
}

/** A small rounded tag, e.g. "Lens 6 locked" or "4K 30" — what the session really runs. */
@Composable
fun InfoTag(text: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Text(
        text,
        color = if (highlight) CamColors.OnAccent else Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlight) CamColors.Accent else CamColors.Scrim)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Brief black blink on capture, like the stock shutter animation. [key] changes per photo. */
@Composable
fun CaptureBlink(key: Long, modifier: Modifier = Modifier) {
    if (key == 0L) return
    val alpha = remember(key) { Animatable(0.85f) }
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(key) { alpha.animateTo(0f, motionTween(reduceMotion, Motion.BLINK_MS)) }
    Box(modifier.fillMaxSize().alpha(alpha.value).background(Color.Black).padding(0.dp))
}

/**
 * Focus peaking drawn over the viewfinder from sampled frames, for sessions without the GPU look
 * stage (which draws its own peaking live). [frame] returns the viewfinder as shown, or null; it
 * is sampled about five times a second at half size while [active].
 */
@Composable
fun PeakingOverlay(active: Boolean, frame: () -> Bitmap?, modifier: Modifier = Modifier) {
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(active) {
        image = null
        if (!active) return@LaunchedEffect
        while (true) {
            val source = frame()
            if (source != null) {
                image = withContext(Dispatchers.Default) {
                    val w = (source.width / PEAKING_DOWNSCALE).coerceAtLeast(2)
                    val h = (source.height / PEAKING_DOWNSCALE).coerceAtLeast(2)
                    val small = source.scale(w, h, filter = true)
                    val pixels = IntArray(w * h)
                    small.getPixels(pixels, 0, w, 0, 0, w, h)
                    if (small !== source) small.recycle()
                    source.recycle()
                    val mask = FocusPeaking.overlay(pixels, w, h)
                    Bitmap.createBitmap(mask, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
                }
            }
            delay(PEAKING_INTERVAL_MS)
        }
    }
    val current = image ?: return
    Image(
        bitmap = current,
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = modifier.fillMaxSize(),
    )
}

private const val PEAKING_DOWNSCALE: Int = 2
private const val PEAKING_INTERVAL_MS: Long = 200L

/**
 * Viewfinder for Camera2 slow motion. The camera writes straight into this TextureView; the
 * buffer transform it sets already rotates the landscape sensor image upright, and a 16:9 frame
 * fills the 9:16 video viewfinder.
 */
@Composable
fun HighSpeedViewfinder(onTexture: (SurfaceTexture?) -> Unit, modifier: Modifier = Modifier) {
    val callback by rememberUpdatedState(onTexture)
    AndroidView(
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) = callback(texture)
                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        callback(null)
                        return true
                    }
                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    )
}

/** The countdown number's disc: room for two digits at 96 sp. */
private val COUNTDOWN_DISC = 168.dp
