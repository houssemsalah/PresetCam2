package com.presetcam.domain.quality

import com.presetcam.domain.stack.ArgbFrame
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/** A rectangle of pixels, [x0, x1) by [y0, y1). */
data class Region(val x0: Int, val y0: Int, val x1: Int, val y1: Int) {
    init {
        require(x1 > x0 && y1 > y0) { "Empty region" }
    }

    val area: Int get() = (x1 - x0) * (y1 - y0)

    companion object {
        fun whole(frame: ArgbFrame): Region = Region(0, 0, frame.width, frame.height)

        /** [frame] without a [margin] border, where alignment and filters have edge effects. */
        fun inset(frame: ArgbFrame, margin: Int): Region = Region(margin, margin, frame.width - margin, frame.height - margin)
    }
}

/**
 * Objective measures for comparing two renderings of the same scene: the regression tests pin
 * the merge pipelines with them, and the on-device benchmark (noise reduction A/B, merge vs
 * single frame) reports them. All work on the green channel, which carries most of the luma.
 */
object ImageQuality {
    private const val MAX_8BIT: Double = 255.0
    private const val CLIP_HIGH: Int = 254
    private const val CLIP_LOW: Int = 1

    fun green(frame: ArgbFrame, x: Int, y: Int): Int = (frame.pixels[y * frame.width + x] shr 8) and 0xFF

    /** Root-mean-square error against [truth], in 8-bit units. */
    fun rmse(frame: ArgbFrame, truth: ArgbFrame, region: Region = Region.whole(frame)): Double {
        requireSameSize(frame, truth)
        var sum = 0.0
        for (y in region.y0 until region.y1) for (x in region.x0 until region.x1) {
            val d = (green(frame, x, y) - green(truth, x, y)).toDouble()
            sum += d * d
        }
        return sqrt(sum / region.area)
    }

    /** Peak signal-to-noise ratio against [truth] in dB (higher is closer). */
    fun psnr(frame: ArgbFrame, truth: ArgbFrame, region: Region = Region.whole(frame)): Double {
        val e = rmse(frame, truth, region)
        return if (e == 0.0) Double.POSITIVE_INFINITY else 20.0 * log10(MAX_8BIT / e)
    }

    /**
     * How much of the true texture survived: gradient energy of [frame] over that of [truth],
     * measured on the difference from a local mean so noise does not count as detail. 1 = all
     * detail kept; below 1 = smoothed; well above 1 = noise or oversharpening.
     */
    fun detailRetention(frame: ArgbFrame, truth: ArgbFrame, region: Region = Region.whole(frame)): Double {
        requireSameSize(frame, truth)
        val inner = Region(region.x0 + 1, region.y0 + 1, region.x1 - 1, region.y1 - 1)
        var kept = 0.0
        var total = 0.0
        for (y in inner.y0 until inner.y1) for (x in inner.x0 until inner.x1) {
            val gt = gradientAt(truth, x, y)
            val gf = gradientAt(frame, x, y)
            // Correlation with the true gradient: detail in the right place, not noise.
            kept += gf.first * gt.first + gf.second * gt.second
            total += gt.first * gt.first + gt.second * gt.second
        }
        return if (total == 0.0) 1.0 else kept / total
    }

    /** Noise left in a region: RMS of [frame] minus [truth] after removing the mean offset. */
    fun residualNoise(frame: ArgbFrame, truth: ArgbFrame, region: Region): Double {
        requireSameSize(frame, truth)
        var mean = 0.0
        for (y in region.y0 until region.y1) for (x in region.x0 until region.x1) mean += green(frame, x, y) - green(truth, x, y)
        mean /= region.area
        var sum = 0.0
        for (y in region.y0 until region.y1) for (x in region.x0 until region.x1) {
            val d = green(frame, x, y) - green(truth, x, y) - mean
            sum += d * d
        }
        return sqrt(sum / region.area)
    }

    /** Share of pixels at the top (or bottom) of the 8-bit range. */
    fun clippedHighlights(frame: ArgbFrame): Double = frame.pixels.count { ((it shr 8) and 0xFF) >= CLIP_HIGH }.toDouble() / frame.pixels.size

    fun crushedShadows(frame: ArgbFrame): Double = frame.pixels.count { ((it shr 8) and 0xFF) <= CLIP_LOW }.toDouble() / frame.pixels.size

    /**
     * Ghosting inside [region]: mean absolute difference from the frame that should win there
     * ([expected], usually the reference frame). A double image or a half-transparent subject
     * scores high; a clean merge scores near the noise level.
     */
    fun ghosting(frame: ArgbFrame, expected: ArgbFrame, region: Region): Double {
        requireSameSize(frame, expected)
        var sum = 0.0
        for (y in region.y0 until region.y1) for (x in region.x0 until region.x1) sum += abs(green(frame, x, y) - green(expected, x, y))
        return sum / region.area
    }

    private fun gradientAt(frame: ArgbFrame, x: Int, y: Int): Pair<Double, Double> {
        val gx = (green(frame, x + 1, y) - green(frame, x - 1, y)) * 0.5
        val gy = (green(frame, x, y + 1) - green(frame, x, y - 1)) * 0.5
        return gx to gy
    }

    private fun requireSameSize(a: ArgbFrame, b: ArgbFrame) {
        require(a.width == b.width && a.height == b.height) { "Frames differ in size" }
    }
}
