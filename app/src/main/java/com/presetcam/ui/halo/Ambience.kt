package com.presetcam.ui.halo

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Turns a small frame into soft coloured light. Pure pixel work, so it can be tested. */
internal object AmbientLight {
    const val WIDTH = 36
    const val HEIGHT = 48
    private const val RADIUS = 4
    private const val PASSES = 3
    private const val SATURATION = 1.5f
    private const val LUMA_R = 0.2126f
    private const val LUMA_G = 0.7152f
    private const val LUMA_B = 0.0722f

    /** Blurs [argb] ([width] x [height]) heavily and lifts its colour. Returns new pixels. */
    fun soften(argb: IntArray, width: Int, height: Int): IntArray {
        require(argb.size == width * height) { "Expected ${width * height} pixels, got ${argb.size}" }
        var pixels = argb
        repeat(PASSES) {
            pixels = blurRows(pixels, width, height)
            pixels = transpose(blurRows(transpose(pixels, width, height), height, width), height, width)
        }
        return IntArray(pixels.size) { saturate(pixels[it]) }
    }

    suspend fun of(frame: Bitmap): ImageBitmap = withContext(Dispatchers.Default) {
        val small = frame.scale(WIDTH, HEIGHT)
        val pixels = IntArray(WIDTH * HEIGHT)
        small.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
        createBitmap(WIDTH, HEIGHT).also { it.setPixels(soften(pixels, WIDTH, HEIGHT), 0, WIDTH, 0, 0, WIDTH, HEIGHT) }.asImageBitmap()
    }

    private fun blurRows(px: IntArray, width: Int, height: Int): IntArray {
        val out = IntArray(px.size)
        val span = RADIUS * 2 + 1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                var r = 0
                var g = 0
                var b = 0
                for (k in -RADIUS..RADIUS) {
                    val c = px[row + (x + k).coerceIn(0, width - 1)]
                    r += c shr 16 and 0xFF
                    g += c shr 8 and 0xFF
                    b += c and 0xFF
                }
                out[row + x] = pack(r / span, g / span, b / span)
            }
        }
        return out
    }

    private fun transpose(px: IntArray, width: Int, height: Int): IntArray =
        IntArray(px.size) { i -> px[(i % height) * width + i / height] }

    private fun saturate(c: Int): Int {
        val r = (c shr 16 and 0xFF).toFloat()
        val g = (c shr 8 and 0xFF).toFloat()
        val b = (c and 0xFF).toFloat()
        val grey = r * LUMA_R + g * LUMA_G + b * LUMA_B
        fun lift(v: Float): Int = (grey + (v - grey) * SATURATION).toInt().coerceIn(0, 255)
        return pack(lift(r), lift(g), lift(b))
    }

    private fun pack(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * The light around the viewfinder: the live picture, blurred until only its colours are left,
 * cross-fading as the scene changes. It is drawn over the camera's surface with a rounded opening
 * for the photo, because Android can't round the corners of a camera surface itself.
 *
 * @param light from [AmbientLight.of]; null shows plain ink.
 * @param opening the photo's place on the screen; read while drawing.
 */
@Composable
internal fun Ambience(light: ImageBitmap?, opening: () -> Rect, corner: Dp, modifier: Modifier = Modifier) {
    val calm = rememberReduceMotion()
    var below by remember { mutableStateOf<ImageBitmap?>(null) }
    var above by remember { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(light) {
        below = above
        above = light
        fade.snapTo(0f)
        fade.animateTo(1f, motionTween(calm, Motion.AMBIENT_MS))
    }
    val hole = remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        val rect = opening()
        hole.reset()
        if (!rect.isEmpty) hole.addRoundRect(RoundRect(rect, CornerRadius(corner.toPx())))
        clipPath(hole, ClipOp.Difference) {
            drawRect(CamColors.Ink)
            below?.let { glow(it, 1f) }
            above?.let { glow(it, fade.value) }
            drawRect(SHADE)
        }
    }
}

private fun DrawScope.glow(light: ImageBitmap, alpha: Float) = drawImage(
    light,
    dstSize = IntSize(size.width.toInt() + 1, size.height.toInt() + 1),
    alpha = alpha,
    filterQuality = FilterQuality.High,
)

/** Keeps white and accent text readable over any scene: a veil at the top, darker toward the dock. */
private val SHADE = Brush.verticalGradient(
    0f to Color(0x6609080C),
    0.6f to Color(0x7309080C),
    0.85f to Color(0xB309080C),
    1f to Color(0xD909080C),
)

/** The photo just taken shrinking from the viewfinder into the gallery button. */
@Composable
internal fun CaptureFlight(shot: Long, grab: suspend () -> Bitmap?, from: () -> Rect, to: () -> Rect, modifier: Modifier = Modifier) {
    val calm = rememberReduceMotion()
    // A shot taken before this screen was shown (coming back from the gallery) does not fly again.
    val seen = remember { shot }
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    val travel = remember { Animatable(0f) }
    LaunchedEffect(shot) {
        if (shot == 0L || shot == seen || calm) return@LaunchedEffect
        val image = grab()?.asImageBitmap() ?: return@LaunchedEffect
        try {
            travel.snapTo(0f)
            picture = image
            travel.animateTo(1f, motionTween(calm, Motion.FLIGHT_MS))
        } finally {
            picture = null
        }
    }
    val image = picture ?: return
    val clip = remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        val start = from()
        val end = to()
        if (start.isEmpty || end.isEmpty) return@Canvas
        val t = travel.value
        val rect = androidx.compose.ui.geometry.lerp(start, end, t)
        val corner = FLIGHT_CORNER.toPx() * (1f - t) + minOf(end.width, end.height) / 2f * t
        clip.reset()
        clip.addRoundRect(RoundRect(rect, CornerRadius(corner)))
        clipPath(clip) {
            // Cropped to fill, like the gallery button's own picture.
            val scale = maxOf(rect.width / image.width, rect.height / image.height)
            val width = image.width * scale
            val height = image.height * scale
            val place = Offset(rect.center.x - width / 2f, rect.center.y - height / 2f)
            drawImage(
                image,
                dstOffset = androidx.compose.ui.unit.IntOffset(place.x.toInt(), place.y.toInt()),
                dstSize = IntSize(width.toInt() + 1, height.toInt() + 1),
                alpha = if (t < FLIGHT_FADE_FROM) 1f else (1f - t) / (1f - FLIGHT_FADE_FROM),
            )
        }
    }
}

private const val FLIGHT_FADE_FROM = 0.85f
private val FLIGHT_CORNER = Dp(36f)
