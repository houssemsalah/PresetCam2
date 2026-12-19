package com.presetcam.domain.extras

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Multiple exposure: the shots of one series merged into a single picture, one pixel at a time.
 * Blending happens in linear light (sRGB decoded), the way light really adds up on film or a
 * sensor, so averages and screens don't turn muddy and dark the way plain 8-bit maths does.
 *
 * Each new shot is merged into the running result, so only two images are ever in memory.
 */
object MultiExposure {

    private val toLinear = FloatArray(256) { v ->
        val c = v / 255f
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    }

    /** 4096-step table from linear light back to 8-bit sRGB. */
    private val toSrgb = IntArray(LUT_SIZE + 1) { i ->
        val l = i / LUT_SIZE.toFloat()
        val c = if (l <= 0.0031308f) l * 12.92f else 1.055f * l.pow(1f / 2.4f) - 0.055f
        (c * 255f).roundToInt().coerceIn(0, 255)
    }

    private fun encode(linear: Float): Int = toSrgb[(linear.coerceIn(0f, 1f) * LUT_SIZE).roundToInt()]

    /**
     * Merges [shot] into [result] (both ARGB_8888 pixels). [index] is the shot's place in the
     * series, from 2 for the second shot; the first shot is the result as it is.
     */
    fun blend(result: Int, shot: Int, index: Int, mode: ExposureBlend): Int {
        var out = 0xFF shl 24
        for (shift in intArrayOf(16, 8, 0)) {
            val a = (result shr shift) and 0xFF
            val b = (shot shr shift) and 0xFF
            val value = when (mode) {
                ExposureBlend.LIGHTEN -> max(a, b)
                ExposureBlend.DARKEN -> min(a, b)
                ExposureBlend.AVERAGE -> {
                    val w = 1f / index
                    encode(toLinear[a] * (1f - w) + toLinear[b] * w)
                }
                ExposureBlend.SCREEN -> {
                    val la = toLinear[a]
                    val lb = toLinear[b]
                    encode(1f - (1f - la) * (1f - lb))
                }
            }
            out = out or (value shl shift)
        }
        return out
    }

    /** Merges one row (or any run) of pixels in place into [result]. */
    fun blendRow(result: IntArray, shot: IntArray, count: Int, index: Int, mode: ExposureBlend) {
        for (i in 0 until count) result[i] = blend(result[i], shot[i], index, mode)
    }

    private const val LUT_SIZE = 4096
}
