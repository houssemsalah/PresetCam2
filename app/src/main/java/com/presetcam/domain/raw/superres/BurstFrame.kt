package com.presetcam.domain.raw.superres

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One frame of a RAW burst, ready for the super-resolution merge: the balanced, black-subtracted,
 * shading-corrected mosaic ([com.presetcam.domain.raw.RawDevelop.prepare] without photosite
 * smoothing), stored in 16 bits per photosite so a burst of 12.5 MP frames costs 25 MB a frame
 * instead of 50. Values from [MIN_VALUE] (noise below black) to about 7.7 (8 x white after
 * shading and white balance gains) keep a step of 1/8192, eight times finer than a 10-bit sensor's.
 */
class BurstFrame(
    val width: Int,
    val height: Int,
    /** Colour of each position of the 2x2 CFA quad, row by row: 0 red, 1 green, 2 blue. */
    val cfa: IntArray,
    private val codes: ShortArray,
) {
    init {
        require(width >= 2 && height >= 2 && codes.size == width * height && cfa.size == 4)
    }

    /** Photosite (x, y), clamped to the frame. */
    fun at(x: Int, y: Int): Float {
        val cx = min(width - 1, max(0, x))
        val cy = min(height - 1, max(0, y))
        return decode(codes[cy * width + cx])
    }

    /** Photosite at index [i] (y * width + x), no bounds clamp. */
    fun atIndex(i: Int): Float = decode(codes[i])

    fun colourAt(x: Int, y: Int): Int = cfa[(y and 1) * 2 + (x and 1)]

    val quadWidth: Int get() = width / 2
    val quadHeight: Int get() = height / 2

    /**
     * Half-size grey: the mean of each 2x2 quad (red, two greens, blue; balanced, so a neutral
     * surface reads the same in all four). Alignment and the robustness test work on it.
     */
    fun grey(): FloatArray {
        val qw = quadWidth
        val qh = quadHeight
        val out = FloatArray(qw * qh)
        for (qy in 0 until qh) {
            val row = 2 * qy * width
            for (qx in 0 until qw) {
                val i = row + 2 * qx
                out[qy * qw + qx] = QUARTER * (decode(codes[i]) + decode(codes[i + 1]) + decode(codes[i + width]) + decode(codes[i + width + 1]))
            }
        }
        return out
    }

    /** Red, green (mean of two) and blue of quad (qx, qy), clamped to the frame, into [out]. */
    fun quadColour(qx: Int, qy: Int, out: FloatArray) {
        val x = 2 * min(quadWidth - 1, max(0, qx))
        val y = 2 * min(quadHeight - 1, max(0, qy))
        out[0] = 0f
        out[1] = 0f
        out[2] = 0f
        for (dy in 0..1) for (dx in 0..1) {
            val c = cfa[dy * 2 + dx]
            out[c] += decode(codes[(y + dy) * width + x + dx]) * if (c == 1) HALF else 1f
        }
    }

    companion object {
        const val MIN_VALUE: Float = -0.25f
        private const val STEP: Float = 1f / 8192f
        private const val QUARTER: Float = 0.25f
        private const val HALF: Float = 0.5f
        private const val MAX_CODE: Int = 0xFFFF

        fun decode(code: Short): Float = (code.toInt() and MAX_CODE) * STEP + MIN_VALUE

        fun encode(value: Float): Short = ((value - MIN_VALUE) / STEP).roundToInt().coerceIn(0, MAX_CODE).toShort()

        /** A frame from a float mosaic (balanced photosites), e.g. [com.presetcam.domain.raw.RawDevelop.Prepared.mosaic]. */
        fun of(width: Int, height: Int, cfa: IntArray, mosaic: FloatArray): BurstFrame {
            val codes = ShortArray(width * height) { encode(mosaic[it]) }
            return BurstFrame(width, height, cfa.copyOf(), codes)
        }
    }
}
