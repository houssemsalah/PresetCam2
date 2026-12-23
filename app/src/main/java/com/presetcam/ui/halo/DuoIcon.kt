package com.presetcam.ui.halo

import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Parsed once per icon and kept: the camera screen shows the same handful all the time. */
private object DuoPaths {
    private val lines = HashMap<Duo, Path>()

    fun line(icon: Duo): Path = lines.getOrPut(icon) { parse(icon.line) }

    private fun parse(data: String): Path = PathParser().parsePathString(data).toPath().apply { fillType = PathFillType.NonZero }
}

/**
 * Draws [icon] as one thin line in one colour (style A, "Clean line"). Decorative: the caller names
 * the control. [accent] is ignored: icons have no second colour. A coloured [tint] is drawn white,
 * because colour comes only from the photos; red (recording), white, greys and near-black (an icon
 * on a white pill) are kept.
 */
@Composable
@Suppress("UNUSED_PARAMETER")
internal fun DuoIcon(icon: Duo, modifier: Modifier = Modifier, tint: Color = Color.White, accent: Color = tint, size: Dp = 24.dp) {
    val line = remember(icon) { DuoPaths.line(icon) }
    val colour = remember(tint) { IconColour.of(tint) }
    // Style A: a light icon may sit on a photo (white sky too), so it carries a soft shadow:
    // y 1 dp, blur 5 dp, black 80%. On dark pages the shadow is not seen.
    val shadowed = colour.luminance() > 0.5f
    Canvas(modifier.size(size)) {
        val factor = this.size.minDimension / GRID
        if (shadowed) {
            val scaled = Path().apply {
                addPath(line)
                transform(androidx.compose.ui.graphics.Matrix().apply { scale(factor, factor) })
            }
            drawIntoCanvas { canvas ->
                val paint = Paint().apply { color = SHADOW }
                paint.asFrameworkPaint().maskFilter = android.graphics.BlurMaskFilter(SHADOW_BLUR.toPx(), android.graphics.BlurMaskFilter.Blur.NORMAL)
                canvas.save()
                canvas.translate(0f, SHADOW_Y.toPx())
                canvas.drawPath(scaled, paint)
                canvas.restore()
            }
        }
        scale(factor, pivot = Offset.Zero) {
            drawPath(line, colour)
        }
    }
}

private val SHADOW = Color.Black.copy(alpha = 0.8f)
private val SHADOW_Y = 1.dp
private val SHADOW_BLUR = 2.5.dp

/** Style A keeps icons white: only neutral colours and the recording red pass through. */
internal object IconColour {
    private const val MAX_CHROMA = 0.18f

    fun of(tint: Color): Color {
        val max = maxOf(tint.red, tint.green, tint.blue)
        val min = minOf(tint.red, tint.green, tint.blue)
        val recordRed = tint.red > 0.9f && tint.green < 0.4f && tint.blue < 0.35f
        return if (max - min <= MAX_CHROMA || recordRed) tint else Color.White.copy(alpha = tint.alpha)
    }
}

private const val GRID = 256f
