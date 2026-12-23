package com.presetcam.domain.ai

import com.presetcam.domain.retouch.RgbImage
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Keeps an AI model's colours and brightness on the photo's own, as Lightroom's and Samsung's
 * AI denoise and upscale do: only the model's fine detail is kept, its slow drift is taken out.
 *
 * Denoise and upscale models trained on other cameras often lift or tint a whole window by one
 * or two percent (NAFNet raised every channel about 1.3% on the emulator check). That is enough
 * to fail the hallucination check and keep the photo untouched, and on a phone it shows as a
 * colour step at a mask's edge. Here the model's result is shrunk back to the photo's size, both
 * are blurred over [radius] pixels, and the difference is taken off the result. Noise averages
 * away at that scale, so a denoised photo is anchored to the clean colours, not to the noise.
 */
class ColourAnchoredModel(private val inner: TileModel, private val radius: Int = DEFAULT_RADIUS) : TileModel {
    override val scale: Int get() = inner.scale

    override fun run(input: RgbImage): RgbImage {
        val result = inner.run(input)
        ColourAnchor.apply(input, result, scale, radius)
        return result
    }

    companion object {
        const val DEFAULT_RADIUS: Int = 12
    }
}

object ColourAnchor {
    /** Takes the coarse colour difference between [result] (input size × [scale]) and [input] off [result], in place. */
    fun apply(input: RgbImage, result: RgbImage, scale: Int, radius: Int) {
        val w = input.width
        val h = input.height
        require(result.width == w * scale && result.height == h * scale) { "Result is not the input times $scale" }
        val inPlanes = input.channels
        val outPlanes = result.channels
        for (c in 0 until 3) {
            val src = inPlanes[c].values
            val res = outPlanes[c].values
            val down = shrink(res, w, h, scale)
            val a = blur(down, w, h, radius)
            val b = blur(src, w, h, radius)
            val diff = FloatArray(w * h) { a[it] - b[it] }
            if (scale == 1) {
                for (i in res.indices) res[i] -= diff[i]
            } else {
                val outW = w * scale
                for (oy in 0 until h * scale) {
                    val fy = ((oy + 0.5f) / scale - 0.5f).coerceIn(0f, (h - 1).toFloat())
                    val y0 = floor(fy).toInt()
                    val y1 = min(h - 1, y0 + 1)
                    val ty = fy - y0
                    for (ox in 0 until outW) {
                        val fx = ((ox + 0.5f) / scale - 0.5f).coerceIn(0f, (w - 1).toFloat())
                        val x0 = floor(fx).toInt()
                        val x1 = min(w - 1, x0 + 1)
                        val tx = fx - x0
                        val top = diff[y0 * w + x0] + tx * (diff[y0 * w + x1] - diff[y0 * w + x0])
                        val bottom = diff[y1 * w + x0] + tx * (diff[y1 * w + x1] - diff[y1 * w + x0])
                        res[oy * outW + ox] -= top + ty * (bottom - top)
                    }
                }
            }
        }
    }

    /** Mean of each [scale] × [scale] block: the result at the photo's size. */
    private fun shrink(values: FloatArray, w: Int, h: Int, scale: Int): FloatArray {
        if (scale == 1) return values.copyOf()
        val outW = w * scale
        val inv = 1f / (scale * scale)
        return FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            var s = 0f
            for (dy in 0 until scale) {
                val row = (y * scale + dy) * outW + x * scale
                for (dx in 0 until scale) s += values[row + dx]
            }
            s * inv
        }
    }

    /** Two box blurs of [radius] (close to a Gaussian), edges repeated. */
    internal fun blur(values: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val r = max(1, radius / 2)
        var a = values.copyOf()
        var b = FloatArray(w * h)
        repeat(2) {
            box(a, b, w, h, r, horizontal = true)
            box(b, a, w, h, r, horizontal = false)
        }
        return a
    }

    private fun box(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val n = if (horizontal) w else h
        val lines = if (horizontal) h else w
        val norm = 1f / (2 * r + 1)
        for (line in 0 until lines) {
            fun at(i: Int): Float {
                val k = i.coerceIn(0, n - 1)
                return if (horizontal) src[line * w + k] else src[k * w + line]
            }
            var sum = 0f
            for (i in -r..r) sum += at(i)
            for (i in 0 until n) {
                val idx = if (horizontal) line * w + i else i * w + line
                dst[idx] = sum * norm
                sum += at(i + r + 1) - at(i - r)
            }
        }
    }
}

