package com.presetcam.domain.inpaint

import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Synthetic photos with a known background, so a fill can be scored against the truth. */
internal object InpaintTestImages {
    /** Diagonal stripes with mild noise: a texture a fill must continue. */
    fun stripes(w: Int, h: Int, period: Float = 9f, seed: Int = 1): InpaintImage {
        val rnd = Random(seed)
        val img = InpaintImage(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val s = 0.5f + 0.3f * sin((x + y) * (2f * Math.PI.toFloat() / period))
            val n = (rnd.nextFloat() - 0.5f) * 0.04f
            img.set(x, y, s + n, s * 0.8f + 0.1f + n, 0.3f + n)
        }
        return img
    }

    /** A smooth left-to-right brightness ramp with fine grain, like a lit wall. */
    fun ramp(w: Int, h: Int, seed: Int = 2): InpaintImage {
        val rnd = Random(seed)
        val img = InpaintImage(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val t = 0.2f + 0.6f * x / (w - 1)
            val n = (rnd.nextFloat() - 0.5f) * 0.03f
            img.set(x, y, t + n, t * 0.9f + n, t * 0.7f + n)
        }
        return img
    }

    /** Paints a solid square of colour into [img]; returns the matching hole mask. */
    fun paintSquare(img: InpaintImage, l: Int, t: Int, size: Int, r: Float = 0.95f, g: Float = 0.05f, b: Float = 0.05f): HoleMask {
        val m = HoleMask(img.width, img.height)
        for (y in t until t + size) for (x in l until l + size) {
            img.set(x, y, r, g, b)
            m[x, y] = true
        }
        return m
    }

    fun meanAbsError(a: InpaintImage, b: InpaintImage, mask: HoleMask): Float {
        var s = 0.0
        var n = 0
        for (i in 0 until a.pixelCount) {
            if (!mask.hole[i]) continue
            for (c in 0 until 3) s += abs(a.data[i * 3 + c] - b.data[i * 3 + c])
            n += 3
        }
        return (s / n).toFloat()
    }

    fun meanRed(img: InpaintImage, mask: HoleMask): Float {
        var s = 0.0
        var n = 0
        for (i in 0 until img.pixelCount) if (mask.hole[i]) {
            s += img.data[i * 3] - (img.data[i * 3 + 1] + img.data[i * 3 + 2]) / 2
            n++
        }
        return (s / n).toFloat()
    }
}
