package com.presetcam.domain

/** Luminance histogram of one viewfinder frame, normalised so the tallest bin is 1. */
data class Histogram(
    val bins: List<Float>,
    /** Share of sampled pixels at or above [CLIP_HIGH] (blown highlights). */
    val clippedHighlights: Float,
    /** Share of sampled pixels at or below [CLIP_LOW] (crushed shadows). */
    val clippedShadows: Float,
) {
    companion object {
        const val BIN_COUNT: Int = 64
        const val CLIP_HIGH: Int = 250
        const val CLIP_LOW: Int = 5
        /** Above this share the viewfinder warns about clipping. */
        const val WARN_SHARE: Float = 0.02f

        /**
         * Builds a histogram from an 8-bit luma plane, sampling every [step]-th pixel in both
         * directions. [rowStride] and [pixelStride] are the plane's, as Android reports them.
         */
        fun fromLuma(luma: ByteArray, width: Int, height: Int, rowStride: Int, pixelStride: Int, step: Int): Histogram {
            val counts = IntArray(BIN_COUNT)
            var total = 0
            var high = 0
            var low = 0
            var y = 0
            while (y < height) {
                var x = 0
                val row = y * rowStride
                while (x < width) {
                    val index = row + x * pixelStride
                    if (index >= luma.size) break
                    val value = luma[index].toInt() and 0xFF
                    counts[value * BIN_COUNT / 256]++
                    if (value >= CLIP_HIGH) high++
                    if (value <= CLIP_LOW) low++
                    total++
                    x += step
                }
                y += step
            }
            val peak = counts.maxOrNull()?.takeIf { it > 0 } ?: 1
            return Histogram(
                bins = counts.map { it.toFloat() / peak },
                clippedHighlights = if (total == 0) 0f else high.toFloat() / total,
                clippedShadows = if (total == 0) 0f else low.toFloat() / total,
            )
        }

        /** Builds a histogram from ARGB pixels (e.g. a scaled viewfinder bitmap), using Rec. 709 luma. */
        fun fromArgb(pixels: IntArray): Histogram {
            val luma = ByteArray(pixels.size) { i ->
                val p = pixels[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                ((LUMA_R * r + LUMA_G * g + LUMA_B * b) / LUMA_SCALE).coerceIn(0, 255).toByte()
            }
            return fromLuma(luma, width = pixels.size, height = 1, rowStride = pixels.size, pixelStride = 1, step = 1)
        }

        private const val LUMA_R: Int = 2126
        private const val LUMA_G: Int = 7152
        private const val LUMA_B: Int = 722
        private const val LUMA_SCALE: Int = 10000
    }
}
