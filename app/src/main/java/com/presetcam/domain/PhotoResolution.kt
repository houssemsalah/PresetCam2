package com.presetcam.domain

import com.presetcam.domain.settings.PhotoAspect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A JPEG size the camera lists; [highResolution] sizes come from the slower high-resolution list. */
data class PhotoSize(val width: Int, val height: Int, val highResolution: Boolean = false) {
    val pixels: Long get() = width.toLong() * height
    val megapixels: Int get() = (pixels / PIXELS_PER_MP).roundToInt().coerceAtLeast(1)
    val ratio: Float get() = max(width, height).toFloat() / min(width, height).coerceAtLeast(1)

    private companion object {
        const val PIXELS_PER_MP: Double = 1_000_000.0
    }
}

/**
 * Photo resolution choices built only from the sizes the camera driver lists for apps
 * (SCALER_STREAM_CONFIGURATION_MAP JPEG sizes plus high-resolution sizes). A stored target of
 * 0 means "largest the camera offers"; any other value is a megapixel count picked from [choices].
 */
object PhotoResolutions {
    const val LARGEST: Int = 0
    /** Smaller sizes than this are thumbnails, not photo choices. */
    const val MIN_CHOICE_MP: Int = 2
    const val MAX_CHOICES: Int = 5
    private const val RATIO_TOLERANCE: Float = 0.02f
    private const val PIXELS_PER_MP: Long = 1_000_000L

    /** The stream ratio a photo aspect is cut from: 16:9 has its own stream, the others crop 4:3. */
    fun streamRatio(aspect: PhotoAspect): Float = if (aspect == PhotoAspect.RATIO_16_9) 16f / 9f else 4f / 3f

    /** One size per distinct megapixel count at the aspect's stream ratio, largest first. */
    fun choices(sizes: List<PhotoSize>, aspect: PhotoAspect): List<PhotoSize> {
        val ratio = streamRatio(aspect)
        return sizes
            .filter { abs(it.ratio - ratio) <= RATIO_TOLERANCE && it.pixels >= MIN_CHOICE_MP * PIXELS_PER_MP }
            .sortedByDescending { it.pixels }
            .distinctBy { it.megapixels }
            .take(MAX_CHOICES)
    }

    /** The size for [targetMp] (0: largest); the nearest smaller choice when that count is not listed. */
    fun pick(sizes: List<PhotoSize>, aspect: PhotoAspect, targetMp: Int): PhotoSize? {
        val options = choices(sizes, aspect)
        if (targetMp <= LARGEST) return options.firstOrNull()
        return options.firstOrNull { it.megapixels <= targetMp } ?: options.lastOrNull()
    }

    fun label(size: PhotoSize): String = "${size.megapixels} MP"
}
