package com.presetcam.ai

import android.graphics.Bitmap
import com.presetcam.domain.ai.PixelSink
import com.presetcam.domain.ai.PixelSource
import com.presetcam.domain.retouch.RgbImage

/** Reads sRGB 0..1 from an ARGB_8888 bitmap, repeating edge pixels outside it. */
class BitmapSource(private val bitmap: Bitmap) : PixelSource {
    override val width: Int get() = bitmap.width
    override val height: Int get() = bitmap.height

    override fun read(x: Int, y: Int, into: RgbImage) {
        val x0 = x.coerceIn(0, width - 1)
        val y0 = y.coerceIn(0, height - 1)
        val x1 = (x + into.width).coerceIn(x0 + 1, width)
        val y1 = (y + into.height).coerceIn(y0 + 1, height)
        val w = x1 - x0
        val h = y1 - y0
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, x0, y0, w, h)
        for (j in 0 until into.height) {
            val sy = ((y + j).coerceIn(0, height - 1) - y0).coerceIn(0, h - 1)
            for (i in 0 until into.width) {
                val sx = ((x + i).coerceIn(0, width - 1) - x0).coerceIn(0, w - 1)
                val p = pixels[sy * w + sx]
                val d = j * into.width + i
                into.r.values[d] = ((p shr 16) and 0xFF) * INV
                into.g.values[d] = ((p shr 8) and 0xFF) * INV
                into.b.values[d] = (p and 0xFF) * INV
            }
        }
    }

    private companion object {
        const val INV = 1f / 255f
    }
}

/** Writes blocks into a mutable ARGB_8888 bitmap, opaque. */
class BitmapSink(private val bitmap: Bitmap) : PixelSink {
    override fun write(x: Int, y: Int, from: RgbImage, fromX: Int, fromY: Int, width: Int, height: Int) {
        val w = minOf(width, bitmap.width - x)
        val h = minOf(height, bitmap.height - y)
        if (w <= 0 || h <= 0) return
        val pixels = IntArray(w * h)
        for (j in 0 until h) {
            for (i in 0 until w) {
                val s = (fromY + j) * from.width + fromX + i
                pixels[j * w + i] = rgb(from.r.values[s], from.g.values[s], from.b.values[s])
            }
        }
        bitmap.setPixels(pixels, 0, w, x, y, w, h)
    }
}

internal fun rgb(r: Float, g: Float, b: Float): Int {
    val rr = (r * 255f + 0.5f).toInt().coerceIn(0, 255)
    val gg = (g * 255f + 0.5f).toInt().coerceIn(0, 255)
    val bb = (b * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
}
