package com.presetcam.domain.raw

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Capture sharpening for RAW develop, as every RAW converter applies by default: the demosaic and
 * the noise reduction leave a RAW softer than the camera's own photo, whose processing sharpens.
 *
 * An unsharp mask on luminance (Gaussian, sigma about one pixel), added equally to R, G and B so
 * colours keep their hue. Small differences, the size of the remaining noise, are cored away so
 * flat skies and skin don't turn gritty, and each pixel's change is held inside its neighbours'
 * range plus a little, so edges get no bright or dark rims. Strength falls as the photo gets
 * noisier and stops in deep night.
 *
 * Works in place on 8-bit sRGB ARGB, one row at a time with a five-row ring buffer, so it needs
 * no full-size copy of the photo.
 */
internal object RawSharpen {
    /** Gaussian sigma 1.0, five taps. */
    private val KERNEL = floatArrayOf(0.0545f, 0.2442f, 0.4026f, 0.2442f, 0.0545f)

    /** Default amount: the luminance detail added back, times the detail itself. */
    const val DEFAULT_AMOUNT: Float = 2.5f

    /** Relative noise at middle grey (sigma / 0.18, in the mosaic) where sharpening starts to fade and ends. */
    private const val NOISE_FROM = 0.025f
    private const val NOISE_TO = 0.05f

    /** Coring threshold in 8-bit steps: a floor and its growth with the relative noise. */
    private const val CORE_FLOOR = 1.5f
    private const val CORE_PER_NOISE = 40f

    /** How far past its neighbours' range a pixel may be pushed, in 8-bit steps. */
    private const val OVERSHOOT = 6f

    /** The amount to use for a photo whose relative noise at middle grey is [relNoise]. */
    fun amountFor(base: Float, relNoise: Float): Float {
        val t = ((relNoise - NOISE_FROM) / (NOISE_TO - NOISE_FROM)).coerceIn(0f, 1f)
        return base * (1f - t * t * (3f - 2f * t))
    }

    fun apply(argb: IntArray, w: Int, h: Int, amount: Float, relNoise: Float) {
        if (amount <= 0f || w < 5 || h < 5) return
        val core = CORE_FLOOR + CORE_PER_NOISE * relNoise
        // Ring of horizontally blurred luma rows, and of luma rows, both from the original pixels.
        val blurRows = Array(5) { FloatArray(w) }
        val lumaRows = Array(5) { FloatArray(w) }
        fun load(y: Int) {
            val slot = Math.floorMod(y, 5)
            val yy = reflect(y, h)
            val l = lumaRows[slot]
            val row = yy * w
            for (x in 0 until w) l[x] = luma(argb[row + x])
            val b = blurRows[slot]
            for (x in 0 until w) {
                var s = 0f
                for (k in -2..2) s += KERNEL[k + 2] * l[reflect(x + k, w)]
                b[x] = s
            }
        }
        for (y in -2..2) load(y)
        for (y in 0 until h) {
            val row = y * w
            val c = lumaRows[Math.floorMod(y, 5)]
            val up = lumaRows[Math.floorMod(y - 1, 5)]
            val down = lumaRows[Math.floorMod(y + 1, 5)]
            for (x in 0 until w) {
                var blur = 0f
                for (k in -2..2) blur += KERNEL[k + 2] * blurRows[Math.floorMod(y + k, 5)][x]
                val v = c[x]
                val d = v - blur
                val ad = abs(d)
                if (ad <= core) continue
                var delta = amount * (ad - core) * (if (d > 0f) 1f else -1f)
                // Hold the result near the 3×3 range of the original, so edges get no rims.
                val xl = max(0, x - 1)
                val xr = min(w - 1, x + 1)
                var lo = v
                var hi = v
                for (xx in xl..xr) {
                    lo = min(lo, min(up[xx], min(c[xx], down[xx])))
                    hi = max(hi, max(up[xx], max(c[xx], down[xx])))
                }
                delta = delta.coerceIn(lo - OVERSHOOT - v, hi + OVERSHOOT - v)
                val p = argb[row + x]
                argb[row + x] = (p and 0xFF000000.toInt()) or
                    (ch(((p shr 16) and 0xFF) + delta) shl 16) or
                    (ch(((p shr 8) and 0xFF) + delta) shl 8) or
                    ch((p and 0xFF) + delta)
            }
            // Row y + 3 replaces row y − 2, which no later row needs; read before row y + 3 changes.
            if (y + 3 <= h + 1) load(y + 3)
        }
    }

    private fun luma(p: Int): Float = 0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)

    private fun ch(v: Float): Int = (v + 0.5f).toInt().coerceIn(0, 255)

    private fun reflect(i: Int, n: Int): Int = when {
        i < 0 -> -i
        i >= n -> 2 * n - 2 - i
        else -> i
    }
}
