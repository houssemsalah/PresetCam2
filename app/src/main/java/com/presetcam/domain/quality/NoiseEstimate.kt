package com.presetcam.domain.quality

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Measures how much noise a finished photo still carries, so sharpening can follow the photo
 * itself (a clean daylight shot, a merged night shot, a noisy indoor single frame) instead of a
 * guess from the ISO. Works on luma (0..255) and returns a standard deviation in 8-bit levels.
 *
 * Method: Immerkær's fast noise variance estimate (1996). The 3×3 kernel
 * [1 −2 1; −2 4 −2; 1 −2 1] is the difference of two Laplacians, so it cancels flat areas,
 * gradients and most smooth shading (its response grows with the fourth power of frequency),
 * leaving mainly noise. The photo is cut into tiles; each tile's mean absolute response is an
 * upper bound on its noise, so a low percentile of the tile values is a robust estimate of the
 * noise floor: texture raises some tiles, never lowers them. Clipped and crushed tiles (no noise
 * left to see) are skipped.
 */
object NoiseEstimate {
    const val TILE: Int = 48
    private const val STEP: Int = 2
    private const val MIN_SAMPLES: Int = 64
    private const val PERCENTILE: Float = 0.1f
    private const val DARK_LIMIT: Float = 16f
    private const val BRIGHT_LIMIT: Float = 238f

    /** The kernel's response to white noise has σ·6 spread, so E|r| = 6σ·√(2/π). */
    private val MEAN_ABS_TO_SIGMA: Float = (sqrt(Math.PI / 2.0) / 6.0).toFloat()

    /** Noise standard deviation in 8-bit luma levels; 0 for a photo too small or too flat to tell. */
    fun sigma(source: PixelRows): Float {
        val w = source.width
        val h = source.height
        if (w < 3 || h < 3) return 0f
        val tilesX = (w + TILE - 1) / TILE
        val tilesY = (h + TILE - 1) / TILE
        val sumAbs = FloatArray(tilesX * tilesY)
        val sumLuma = FloatArray(tilesX * tilesY)
        val count = IntArray(tilesX * tilesY)
        val rows = IntArray(w * 3)
        var y = 1
        while (y < h - 1) {
            source.read(y - 1, 3, rows)
            val tileRow = (y / TILE) * tilesX
            var x = 1
            while (x < w - 1) {
                val c = luma(rows[w + x])
                val edges = luma(rows[w + x - 1]) + luma(rows[w + x + 1]) + luma(rows[x]) + luma(rows[2 * w + x])
                val corners = luma(rows[x - 1]) + luma(rows[x + 1]) + luma(rows[2 * w + x - 1]) + luma(rows[2 * w + x + 1])
                val t = tileRow + x / TILE
                sumAbs[t] += abs(4f * c - 2f * edges + corners)
                sumLuma[t] += c
                count[t]++
                x += STEP
            }
            y += STEP
        }
        val values = ArrayList<Float>(tilesX * tilesY)
        for (t in count.indices) {
            val n = count[t]
            if (n < MIN_SAMPLES) continue
            val meanLuma = sumLuma[t] / n
            if (meanLuma < DARK_LIMIT || meanLuma > BRIGHT_LIMIT) continue
            values += sumAbs[t] / n
        }
        if (values.isEmpty()) return 0f
        values.sort()
        val pick = values[((values.size - 1) * PERCENTILE).toInt()]
        return max(0f, pick * MEAN_ABS_TO_SIGMA)
    }

    /** Rec. 709 luma of a packed sRGB pixel, 0..255. */
    fun luma(argb: Int): Float =
        ((argb shr 16) and 0xFF) * 0.2126f + ((argb shr 8) and 0xFF) * 0.7152f + (argb and 0xFF) * 0.0722f
}
