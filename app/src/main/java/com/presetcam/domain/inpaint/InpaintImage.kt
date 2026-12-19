package com.presetcam.domain.inpaint

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A pixel rectangle; [right] and [bottom] are exclusive. */
data class IntRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val area: Long get() = width.toLong() * height
    val isEmpty: Boolean get() = width <= 0 || height <= 0

    fun expandedBy(margin: Int, maxWidth: Int, maxHeight: Int): IntRect =
        IntRect(max(0, left - margin), max(0, top - margin), min(maxWidth, right + margin), min(maxHeight, bottom + margin))

    fun contains(x: Int, y: Int): Boolean = x in left until right && y in top until bottom

    fun union(other: IntRect): IntRect =
        IntRect(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))
}

/**
 * An RGB image, or a crop of one, stored interleaved (r, g, b per pixel) as 0..1 floats.
 * Interleaved storage keeps a patch's three channels in one cache line, which is what
 * PatchMatch's patch distance reads millions of times.
 */
class InpaintImage(val width: Int, val height: Int, val data: FloatArray = FloatArray(width * height * 3)) {
    init {
        require(width > 0 && height > 0) { "Image must not be empty" }
        require(data.size == width * height * 3) { "Image size mismatch" }
    }

    val pixelCount: Int get() = width * height

    fun copy(): InpaintImage = InpaintImage(width, height, data.copyOf())

    fun r(x: Int, y: Int): Float = data[(y * width + x) * 3]

    fun g(x: Int, y: Int): Float = data[(y * width + x) * 3 + 1]

    fun b(x: Int, y: Int): Float = data[(y * width + x) * 3 + 2]

    fun set(x: Int, y: Int, r: Float, g: Float, b: Float) {
        val i = (y * width + x) * 3
        data[i] = r
        data[i + 1] = g
        data[i + 2] = b
    }

    /** A copy of [rect] (clamped to the image). */
    fun crop(rect: IntRect): InpaintImage {
        val out = InpaintImage(rect.width, rect.height)
        for (y in 0 until rect.height) {
            System.arraycopy(data, ((rect.top + y) * width + rect.left) * 3, out.data, y * rect.width * 3, rect.width * 3)
        }
        return out
    }

    /** Writes [src] back with its top-left corner at ([left], [top]). */
    fun paste(src: InpaintImage, left: Int, top: Int) {
        for (y in 0 until src.height) {
            System.arraycopy(src.data, y * src.width * 3, data, ((top + y) * width + left) * 3, src.width * 3)
        }
    }

    /** Area-averaged downscale by an integer [factor]; partial edge blocks average what they hold. */
    fun downsample(factor: Int): InpaintImage {
        if (factor <= 1) return copy()
        val w = (width + factor - 1) / factor
        val h = (height + factor - 1) / factor
        val out = InpaintImage(w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0f
                var g = 0f
                var b = 0f
                var n = 0
                for (yy in y * factor until min(height, (y + 1) * factor)) {
                    for (xx in x * factor until min(width, (x + 1) * factor)) {
                        val i = (yy * width + xx) * 3
                        r += data[i]
                        g += data[i + 1]
                        b += data[i + 2]
                        n++
                    }
                }
                out.set(x, y, r / n, g / n, b / n)
            }
        }
        return out
    }

    /** Bilinear resize to [w]×[h], pixel centres aligned. */
    fun resized(w: Int, h: Int): InpaintImage {
        if (w == width && h == height) return copy()
        val out = InpaintImage(w, h)
        val sx = width.toFloat() / w
        val sy = height.toFloat() / h
        for (y in 0 until h) {
            val fy = ((y + 0.5f) * sy - 0.5f).coerceIn(0f, (height - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(y0 + 1, height - 1)
            val ty = fy - y0
            for (x in 0 until w) {
                val fx = ((x + 0.5f) * sx - 0.5f).coerceIn(0f, (width - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(x0 + 1, width - 1)
                val tx = fx - x0
                val o = (y * w + x) * 3
                for (c in 0 until 3) {
                    val a = data[(y0 * width + x0) * 3 + c] * (1 - tx) + data[(y0 * width + x1) * 3 + c] * tx
                    val b = data[(y1 * width + x0) * 3 + c] * (1 - tx) + data[(y1 * width + x1) * 3 + c] * tx
                    out.data[o + c] = a * (1 - ty) + b * ty
                }
            }
        }
        return out
    }

    /** Packs to ARGB_8888 with full alpha, rounding and clamping each channel. */
    fun toArgb(): IntArray = IntArray(pixelCount) { argbAt(it) }

    /** ARGB of pixel [index], clamped and rounded. */
    fun argbAt(index: Int): Int {
        val i = index * 3
        val r = (data[i].coerceIn(0f, 1f) * 255f).roundToInt()
        val g = (data[i + 1].coerceIn(0f, 1f) * 255f).roundToInt()
        val b = (data[i + 2].coerceIn(0f, 1f) * 255f).roundToInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    companion object {
        private const val INV_255 = 1f / 255f

        /** Unpacks ARGB_8888 pixels; alpha is ignored. */
        fun fromArgb(pixels: IntArray, width: Int, height: Int): InpaintImage {
            require(pixels.size == width * height) { "Pixel count ${pixels.size} is not $width×$height" }
            return fromArgbRegion(pixels, width, IntRect(0, 0, width, height))
        }

        /**
         * Unpacks only [rect] of a [stride]-wide ARGB photo, so a 50 MP photo never has to exist
         * as floats: only the crop around the edit does.
         */
        fun fromArgbRegion(pixels: IntArray, stride: Int, rect: IntRect): InpaintImage {
            val out = InpaintImage(rect.width, rect.height)
            var o = 0
            for (y in rect.top until rect.bottom) {
                var i = y * stride + rect.left
                for (x in rect.left until rect.right) {
                    val p = pixels[i++]
                    out.data[o++] = ((p shr 16) and 0xFF) * INV_255
                    out.data[o++] = ((p shr 8) and 0xFF) * INV_255
                    out.data[o++] = (p and 0xFF) * INV_255
                }
            }
            return out
        }
    }
}
