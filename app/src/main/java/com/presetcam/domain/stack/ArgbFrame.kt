package com.presetcam.domain.stack

import com.presetcam.domain.image.Plane
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A decoded 8-bit photo frame, ARGB packed like android.graphics.Bitmap pixels. */
class ArgbFrame(val width: Int, val height: Int, val pixels: IntArray) {
    init {
        require(width > 0 && height > 0 && pixels.size == width * height) { "Frame size mismatch" }
    }

    /** Luma (0..1) averaged over [factor]x[factor] blocks: the plane alignment and ghost tests run on. */
    fun luma(factor: Int): Plane {
        val f = max(1, factor)
        val w = max(1, width / f)
        val h = max(1, height / f)
        val out = FloatArray(w * h)
        val norm = 1f / (f * f * LUMA_SCALE)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0
                for (dy in 0 until f) {
                    val row = min(y * f + dy, height - 1) * width
                    for (dx in 0 until f) sum += lumaOf(pixels[row + min(x * f + dx, width - 1)])
                }
                out[y * w + x] = sum * norm
            }
        }
        return Plane(w, h, out)
    }

    companion object {
        /** Rec. 601 luma of a packed pixel, 0..255*256. */
        fun lumaOf(argb: Int): Int = ((argb shr 16) and 0xFF) * 77 + ((argb shr 8) and 0xFF) * 150 + (argb and 0xFF) * 29

        const val LUMA_SCALE: Float = 255f * 256f
    }
}

/** Image statistics shared by the multi-frame stages. */
object FrameStats {
    /**
     * Noise standard deviation of [plane] (same units as its values) with Immerkær's fast
     * Laplacian estimator, robust to image content.
     */
    fun noiseSigma(plane: Plane): Float {
        val v = plane.values
        return noiseSigmaOf(plane.width, plane.height) { v[it] }
    }

    /**
     * [noiseSigma] of a [width] x [height] image whose pixel `i` (row-major) is [value]`(i)`, for a
     * channel that is never built as a full plane (the merge's luma at finishing time).
     */
    inline fun noiseSigmaOf(width: Int, height: Int, value: (Int) -> Float): Float {
        val w = width
        val h = height
        if (w < 3 || h < 3) return 0f
        var sum = 0.0
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val i = y * w + x
                val l = value(i - w - 1) - 2f * value(i - w) + value(i - w + 1) - 2f * value(i - 1) + 4f * value(i) -
                    2f * value(i + 1) + value(i + w - 1) - 2f * value(i + w) + value(i + w + 1)
                sum += abs(l)
            }
        }
        return (sqrt(Math.PI / 2.0) / (6.0 * (w - 2) * (h - 2)) * sum).toFloat()
    }

    /** Mean absolute horizontal + vertical gradient around each pixel (edge strength). */
    fun gradient(plane: Plane): Plane {
        val w = plane.width
        val h = plane.height
        val out = FloatArray(plane.size)
        val v = plane.values
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val gx = abs(v[y * w + min(x + 1, w - 1)] - v[y * w + max(x - 1, 0)]) * 0.5f
                val gy = abs(v[min(y + 1, h - 1) * w + x] - v[max(y - 1, 0) * w + x]) * 0.5f
                out[i] = gx + gy
            }
        }
        return Plane(w, h, out)
    }
}
