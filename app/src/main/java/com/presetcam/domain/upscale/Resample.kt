package com.presetcam.domain.upscale

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Classic resampling used beside the AI models: as the base an AI result is faded towards when
 * its strength is below 100, and as the fallback "Classic" upscale when no model can run.
 */
object Resample {
    /** Catmull-Rom bicubic sample at a fractional position, edge-clamped. */
    fun bicubic(p: Plane, x: Float, y: Float): Float {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        var sum = 0f
        for (j in -1..2) {
            val wy = catmullRom(j - fy)
            val yy = (iy + j).coerceIn(0, p.height - 1)
            var row = 0f
            for (i in -1..2) {
                val xx = (ix + i).coerceIn(0, p.width - 1)
                row += catmullRom(i - fx) * p.values[yy * p.width + xx]
            }
            sum += wy * row
        }
        return sum
    }

    private fun catmullRom(d: Float): Float {
        val x = abs(d)
        return when {
            x < 1f -> 1.5f * x * x * x - 2.5f * x * x + 1f
            x < 2f -> -0.5f * x * x * x + 2.5f * x * x - 4f * x + 2f
            else -> 0f
        }
    }

    /**
     * Lanczos-3 resize of one plane, separable, with anti-ringing: each output is kept within the
     * range of the source pixels nearest to it when enlarging, so edges stay sharp without bright or dark halos.
     */
    fun lanczos(src: Plane, outWidth: Int, outHeight: Int): Plane {
        require(outWidth > 0 && outHeight > 0) { "Output must not be empty" }
        val horizontal = pass(src.values, src.width, src.height, outWidth, horizontal = true)
        val vertical = pass(horizontal, outWidth, src.height, outHeight, horizontal = false)
        val out = Plane(outWidth, outHeight, vertical)
        if (outWidth >= src.width && outHeight >= src.height) deRing(src, out)
        return out
    }

    fun lanczos(src: RgbImage, outWidth: Int, outHeight: Int): RgbImage =
        RgbImage(lanczos(src.r, outWidth, outHeight), lanczos(src.g, outWidth, outHeight), lanczos(src.b, outWidth, outHeight))

    private const val A = 3

    private fun kernel(x: Double): Double = when {
        x == 0.0 -> 1.0
        abs(x) >= A -> 0.0
        else -> {
            val px = PI * x
            A * sin(px) * sin(px / A) / (px * px)
        }
    }

    private fun pass(values: FloatArray, w: Int, h: Int, outLength: Int, horizontal: Boolean): FloatArray {
        val inLength = if (horizontal) w else h
        val scale = outLength.toDouble() / inLength
        val support = if (scale < 1) A / scale else A.toDouble()
        val stretch = if (scale < 1) scale else 1.0
        val outW = if (horizontal) outLength else w
        val outH = if (horizontal) h else outLength
        val out = FloatArray(outW * outH)
        for (o in 0 until outLength) {
            val centre = (o + 0.5) / scale - 0.5
            val first = ceil(centre - support).toInt()
            val last = floor(centre + support).toInt()
            val taps = last - first + 1
            val weights = DoubleArray(taps) { kernel((first + it - centre) * stretch) }
            val total = weights.sum()
            for (t in 0 until taps) weights[t] /= total
            val lines = if (horizontal) h else w
            for (line in 0 until lines) {
                var acc = 0.0
                for (t in 0 until taps) {
                    val s = (first + t).coerceIn(0, inLength - 1)
                    acc += weights[t] * (if (horizontal) values[line * w + s] else values[s * w + line])
                }
                if (horizontal) out[line * outW + o] = acc.toFloat() else out[o * outW + line] = acc.toFloat()
            }
        }
        return out
    }

    private fun deRing(src: Plane, out: Plane) {
        val sx = src.width.toFloat() / out.width
        val sy = src.height.toFloat() / out.height
        for (y in 0 until out.height) {
            val cy = (y + 0.5f) * sy - 0.5f
            val y0 = floor(cy).toInt().coerceIn(0, src.height - 1)
            val y1 = min(y0 + 1, src.height - 1)
            for (x in 0 until out.width) {
                val cx = (x + 0.5f) * sx - 0.5f
                val x0 = floor(cx).toInt().coerceIn(0, src.width - 1)
                val x1 = min(x0 + 1, src.width - 1)
                val a = src.values[y0 * src.width + x0]
                val b = src.values[y0 * src.width + x1]
                val c = src.values[y1 * src.width + x0]
                val d = src.values[y1 * src.width + x1]
                val lo = min(min(a, b), min(c, d))
                val hi = max(max(a, b), max(c, d))
                val i = y * out.width + x
                out.values[i] = out.values[i].coerceIn(lo, hi)
            }
        }
    }
}
