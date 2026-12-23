package com.presetcam.processing

import android.graphics.Bitmap
import android.graphics.ColorSpace

/**
 * Keeps the colours of a wide-gamut photo (Display P3, as iPhones and Pixels shoot) through the
 * editor (R-052). Such a photo is decoded to Display P3 values and then labelled sRGB, so every
 * editing step reads and writes those values as they are: Bitmap.getPixels and setPixels convert a
 * bitmap labelled anything but sRGB to sRGB, which would clip the very colours this keeps. The
 * Display P3 label goes back on where the pixels leave the editor: on screen and in the saved file.
 */
object WorkingGamut {
    val SRGB: ColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
    val P3: ColorSpace = ColorSpace.get(ColorSpace.Named.DISPLAY_P3)

    /** What a photo stored in [source] is decoded to: Display P3 for any space wider than sRGB, else sRGB. */
    fun decodeTo(source: ColorSpace?): ColorSpace = if (source != null && source.isWideGamut) P3 else SRGB

    /** Labels [bitmap] sRGB without changing its values, so the editor works on them as they are. */
    fun asWorking(bitmap: Bitmap): Bitmap {
        if (bitmap.colorSpace != SRGB) bitmap.setColorSpace(SRGB)
        return bitmap
    }

    /**
     * [bitmap] as the screen should draw it. For a wide photo this is a copy labelled Display P3, so
     * Android converts it for the display; the working bitmap keeps its label. Otherwise [bitmap].
     */
    fun forScreen(bitmap: Bitmap, wide: Boolean): Bitmap {
        if (!wide || bitmap.isRecycled) return bitmap
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, true) ?: return bitmap
        copy.setColorSpace(P3)
        return copy
    }

    /** Labels a new [bitmap] that only the screen reads (a look overlay, a thumbnail) Display P3 when [wide]. */
    fun labelForScreen(bitmap: Bitmap, wide: Boolean): Bitmap {
        if (wide && !bitmap.isRecycled) bitmap.setColorSpace(P3)
        return bitmap
    }

    /** Runs [block] with [bitmap] labelled Display P3 when [wide] (a save writes the P3 profile), then labels it sRGB again. */
    inline fun <T> labelledWhile(bitmap: Bitmap, wide: Boolean, block: () -> T): T {
        if (!wide) return block()
        bitmap.setColorSpace(P3)
        try {
            return block()
        } finally {
            if (!bitmap.isRecycled) bitmap.setColorSpace(SRGB)
        }
    }
}
