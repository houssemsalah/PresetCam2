package com.presetcam.domain.develop

import kotlin.math.max

/**
 * The red, green, blue and brightness counts of an image in 256 levels, as Lightroom draws
 * above its sliders, with the share of pixels clipped to pure black or pure white.
 */
class Histogram(
    val red: IntArray,
    val green: IntArray,
    val blue: IntArray,
    val luma: IntArray,
    val total: Int,
    private val lowCount: Int,
    private val highCount: Int,
) {
    /** Share of pixels with any channel at 0. */
    val shadowClip: Float get() = if (total == 0) 0f else lowCount / total.toFloat()

    /** Share of pixels with any channel at 255. */
    val highlightClip: Float get() = if (total == 0) 0f else highCount / total.toFloat()

    /** The tallest bin across the colour channels, ignoring the two end bins so clipping doesn't flatten the curve. */
    val peak: Int
        get() {
            var m = 1
            for (i in 1 until LEVELS - 1) m = max(m, max(red[i], max(green[i], blue[i])))
            return m
        }

    companion object {
        const val LEVELS: Int = 256

        /** Counts every [step]th pixel of ARGB [pixels]; a step of 2 or 3 is plenty for a preview. */
        fun of(pixels: IntArray, step: Int = 1): Histogram {
            val r = IntArray(LEVELS)
            val g = IntArray(LEVELS)
            val b = IntArray(LEVELS)
            val y = IntArray(LEVELS)
            var low = 0
            var high = 0
            var n = 0
            var i = 0
            val s = max(1, step)
            while (i < pixels.size) {
                val c = pixels[i]
                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF
                r[cr]++
                g[cg]++
                b[cb]++
                y[(cr * 54 + cg * 183 + cb * 19 + 128) shr 8]++
                if (cr == 0 || cg == 0 || cb == 0) low++
                if (cr == 255 || cg == 255 || cb == 255) high++
                n++
                i += s
            }
            return Histogram(r, g, b, y, n, low, high)
        }
    }
}
