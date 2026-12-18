package com.presetcam.domain.auto

import com.presetcam.domain.Histogram

/**
 * One small viewfinder sample for Smart Auto: its histogram (contrast, clipping) and a coarse luma
 * grid used to measure subject motion between samples.
 */
class ViewfinderSample(val histogram: Histogram, val luma: FloatArray) {
    companion object {
        const val WIDTH: Int = 64
        const val HEIGHT: Int = 48

        /** Builds a sample from [WIDTH] x [HEIGHT] ARGB pixels. */
        fun fromArgb(pixels: IntArray): ViewfinderSample {
            val luma = FloatArray(pixels.size) { i ->
                val p = pixels[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                (LUMA_R * r + LUMA_G * g + LUMA_B * b) / 255f
            }
            return ViewfinderSample(Histogram.fromArgb(pixels), luma)
        }

        private const val LUMA_R: Float = 0.2126f
        private const val LUMA_G: Float = 0.7152f
        private const val LUMA_B: Float = 0.0722f
    }
}
