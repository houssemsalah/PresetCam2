package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * sRGB to OKLab (Björn Ottosson, 2020), the perceptual space the colour range, luminance range and
 * auto-mask brush measure in: equal distances look like equal colour differences, and L is
 * perceived lightness. Inputs are sRGB-encoded 0..1, like every [RgbImage] in the editor.
 */
object MaskColour {
    private const val LUT_SIZE = 4096
    private val toLinear = FloatArray(LUT_SIZE + 1) { i ->
        val v = i / LUT_SIZE.toFloat()
        if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    }

    fun linear(v: Float): Float {
        val c = v.coerceIn(0f, 1f) * LUT_SIZE
        val i = c.toInt().coerceAtMost(LUT_SIZE - 1)
        val f = c - i
        return toLinear[i] + (toLinear[i + 1] - toLinear[i]) * f
    }

    /** OKLab of an sRGB-encoded colour, written into [out] as L, a, b. */
    fun oklab(r: Float, g: Float, b: Float, out: FloatArray) {
        val lr = linear(r)
        val lg = linear(g)
        val lb = linear(b)
        val l = cbrt(0.4122214708f * lr + 0.5363325363f * lg + 0.0514459929f * lb)
        val m = cbrt(0.2119034982f * lr + 0.6806995451f * lg + 0.1073969566f * lb)
        val s = cbrt(0.0883024619f * lr + 0.2817188376f * lg + 0.6299787005f * lb)
        out[0] = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        out[1] = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        out[2] = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
    }

    fun chroma(a: Float, b: Float): Float = sqrt(a * a + b * b)
}

/** An image in OKLab, one plane per channel, made once per render and shared by every component. */
class LabImage(val l: Plane, val a: Plane, val b: Plane) {
    val width: Int get() = l.width
    val height: Int get() = l.height

    companion object {
        fun of(image: RgbImage): LabImage {
            val n = image.width * image.height
            val l = FloatArray(n)
            val a = FloatArray(n)
            val b = FloatArray(n)
            val tmp = FloatArray(3)
            val rv = image.r.values
            val gv = image.g.values
            val bv = image.b.values
            for (i in 0 until n) {
                MaskColour.oklab(rv[i], gv[i], bv[i], tmp)
                l[i] = tmp[0]
                a[i] = tmp[1]
                b[i] = tmp[2]
            }
            return LabImage(Plane(image.width, image.height, l), Plane(image.width, image.height, a), Plane(image.width, image.height, b))
        }
    }
}

/** Picks the colour for a colour-range sample: the mean OKLab over a small square, so one noisy pixel can't decide it. */
object ColourSampler {
    /**
     * The sample at image pixel ([x], [y]) of [image], averaged over a (2·[radius]+1)² square;
     * [at] is the same spot in original photo pixels, kept for the on-screen marker.
     */
    fun sample(image: RgbImage, x: Int, y: Int, at: MaskPoint, radius: Int = 2): ColourSample {
        val tmp = FloatArray(3)
        var sl = 0.0
        var sa = 0.0
        var sb = 0.0
        var n = 0
        for (yy in (y - radius)..(y + radius)) {
            if (yy < 0 || yy >= image.height) continue
            for (xx in (x - radius)..(x + radius)) {
                if (xx < 0 || xx >= image.width) continue
                val i = yy * image.width + xx
                MaskColour.oklab(image.r.values[i], image.g.values[i], image.b.values[i], tmp)
                sl += tmp[0]
                sa += tmp[1]
                sb += tmp[2]
                n++
            }
        }
        require(n > 0) { "Sample point is outside the image" }
        return ColourSample(at, (sl / n).toFloat(), (sa / n).toFloat(), (sb / n).toFloat())
    }
}
