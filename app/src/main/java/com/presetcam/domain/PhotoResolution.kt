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

    /** The label of [size] for [aspect]: the megapixels of the photo really saved (1:1 and 3:2 are crops). */
    fun label(size: PhotoSize, aspect: PhotoAspect): String = label(saved(size, aspect))

    /**
     * The photo saved from a stream of [size] at [aspect]. 4:3 and 16:9 are the stream itself; 1:1 and
     * 3:2 are centre crops of the 4:3 stream, so a "12M" 4:3 stream saves a 9.4 MP square (C06).
     */
    fun saved(size: PhotoSize, aspect: PhotoAspect): PhotoSize {
        val long = max(size.width, size.height)
        val short = min(size.width, size.height)
        val (cropLong, cropShort) = when (aspect) {
            PhotoAspect.RATIO_1_1 -> short to short
            PhotoAspect.RATIO_3_2 -> if (long * 2 / 3 <= short) long to long * 2 / 3 else short * 3 / 2 to short
            else -> long to short
        }
        return if (size.width >= size.height) size.copy(width = cropLong, height = cropShort) else size.copy(width = cropShort, height = cropLong)
    }

    /**
     * How much a photo captured from a [bound] stream must be scaled down to be the [picked] size, or
     * null when no scaling is needed. The camera library may bind a larger size than the one picked
     * (it falls back upward when the picked one is not allowed in the session); the finishing step
     * then scales the photo to the size the user chose instead of saving the bigger one.
     */
    fun downscale(picked: PhotoSize?, bound: PhotoSize?): Float? {
        if (picked == null || bound == null || bound.pixels <= picked.pixels) return null
        val k = max(picked.width, picked.height).toFloat() / max(bound.width, bound.height)
        return k.takeIf { it < DOWNSCALE_MIN_CHANGE }
    }

    /** Scale factors this close to 1 are left alone (rounding between neighbouring sizes). */
    private const val DOWNSCALE_MIN_CHANGE: Float = 0.98f
}
