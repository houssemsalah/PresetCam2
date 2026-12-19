package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage

/** Showing a mask on screen and applying an edit through it. */
object MaskOverlay {
    /** Lightroom's default overlay colour, a red that reads on most photos. */
    const val DEFAULT_COLOUR: Int = 0xFFE8344E.toInt()

    /**
     * The mask as ARGB pixels (not premultiplied, for Bitmap.setPixels): [colour] with alpha
     * following the mask, at most [maxAlpha]. Drawn over the photo it shows what is selected.
     */
    fun argb(mask: Plane, colour: Int = DEFAULT_COLOUR, maxAlpha: Float = 0.55f): IntArray {
        val rgb = colour and 0x00FFFFFF
        val top = maxAlpha.coerceIn(0f, 1f) * 255f
        return IntArray(mask.size) { i ->
            val a = (mask.values[i].coerceIn(0f, 1f) * top + 0.5f).toInt()
            (a shl 24) or rgb
        }
    }

    /** White where selected, black elsewhere, as ARGB (Lightroom's "show mask" in black and white). */
    fun greyscale(mask: Plane): IntArray = IntArray(mask.size) { i ->
        val v = (mask.values[i].coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
}

/** Applies a local edit: the edited pixels where the mask is 1, the original where it is 0. */
object MaskBlend {
    /** [base] + mask · ([edited] − [base]), written into [base]. All three must be the same size. */
    fun applyInPlace(base: RgbImage, edited: RgbImage, mask: Plane) {
        require(base.width == edited.width && base.height == edited.height) { "Images differ in size" }
        require(mask.width == base.width && mask.height == base.height) { "Mask size differs from the image" }
        val m = mask.values
        for (c in 0..2) {
            val b = base.channels[c].values
            val e = edited.channels[c].values
            for (i in b.indices) {
                val w = m[i]
                if (w <= 0f) continue
                b[i] += (e[i] - b[i]) * w.coerceAtMost(1f)
            }
        }
    }
}
