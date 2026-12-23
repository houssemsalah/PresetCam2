package com.presetcam.domain.raw

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Black point and local contrast for RAW develop, the two things that made developed RAWs look
 * flat and hazy next to the phones' own photos (measured against HDR+ on 9 bursts: the darkest
 * 5% sat 6 to 13 L* higher, and detail at the 8 to 50 pixel scale was 20 to 40% weaker).
 *
 * The black point sets the darkest sliver of the photo (a fraction of a percent) to black when
 * haze or flare left it grey, never by more than 20 8-bit steps, through a soft toe so the darkest
 * grains fade together instead of turning into black specks. A photo with no real darks keeps them.
 * Local contrast lifts a band of luminance detail, from about 4 pixels (a softened half-size luma,
 * so single-pixel noise is not boosted) up to a wide blur (sigma about 40 pixels), scaled on R, G
 * and B together so hue holds. A large difference (an edge between sky and a roof) is eased off so
 * it gets no halo, deep shadows and near-white get less, and the amount falls as noise rises.
 *
 * Works in place on 8-bit sRGB ARGB, with blurs kept at half and one sixteenth of the size.
 */
internal object RawClarity {
    /** Default local contrast: the wide-scale luminance detail added back, times itself. */
    const val DEFAULT_AMOUNT: Float = 0.7f

    private const val STEP = 16
    private const val SIGMA_SMALL = 2.5f

    /** Softening of the half-size luma that the detail is read from, in half-size pixels. */
    private const val SIGMA_FINE = 1.0f

    /** Detail (8-bit luma steps) from which the boost eases off, so big edges get no halo. */
    private const val HALO_SOFT = 18f

    /** Darkest share of the photo set to black, and the most the black point may move (8-bit). */
    private const val BLACK_SHARE = 0.003
    private const val BLACK_MAX = 20f

    /** The black level must sit below this share of the median luma to be a real black. */
    private const val DARK_SHARE = 0.35f

    /** Relative noise (sigma / 0.18 in the mosaic) over which local contrast falls to [NIGHT_SHARE]. */
    private const val NOISE_FROM = 0.025f
    private const val NOISE_TO = 0.06f
    private const val NIGHT_SHARE = 0.5f

    fun amountFor(base: Float, relNoise: Float): Float {
        val t = ((relNoise - NOISE_FROM) / (NOISE_TO - NOISE_FROM)).coerceIn(0f, 1f)
        val k = t * t * (3f - 2f * t)
        return base * (1f - (1f - NIGHT_SHARE) * k)
    }

    /**
     * Subtracts [black] from [v], easing in below twice the black level (a quadratic toe) so the
     * darkest noise grains fade toward black together instead of being cut to pure-black specks.
     */
    internal fun toe(v: Float, black: Float): Float =
        if (v >= 2f * black) v - black else v * v / (4f * black)

    fun apply(argb: IntArray, w: Int, h: Int, amount: Float, blackPoint: Boolean = true) {
        if (w < STEP * 4 || h < STEP * 4) return
        val black = if (blackPoint) blackLevel(argb) else 0f
        val sw = (w + STEP - 1) / STEP
        val sh = (h + STEP - 1) / STEP
        val small = FloatArray(sw * sh)
        val count = IntArray(sw * sh)
        for (y in 0 until h) {
            val sy = (y / STEP) * sw
            val row = y * w
            for (x in 0 until w) {
                val i = sy + x / STEP
                small[i] += luma(argb[row + x])
                count[i]++
            }
        }
        for (i in small.indices) small[i] /= max(1, count[i])
        val base = blur(small, sw, sh, SIGMA_SMALL)
        // The fine side of the band: luma at half size, softened, so single-pixel noise and grain
        // are not part of the detail that gets boosted (that is sharpening's job, and it knows noise).
        val hw = (w + 1) / 2
        val hh = (h + 1) / 2
        val half = FloatArray(hw * hh)
        val halfCount = IntArray(hw * hh)
        for (y in 0 until h) {
            val hy = (y / 2) * hw
            val row = y * w
            for (x in 0 until w) {
                val i = hy + x / 2
                half[i] += luma(argb[row + x])
                halfCount[i]++
            }
        }
        for (i in half.indices) half[i] /= max(1, halfCount[i])
        val fine = blur(half, hw, hh, SIGMA_FINE)
        val scale = 255f / (255f - black)
        for (y in 0 until h) {
            val fy = ((y + 0.5f) / STEP - 0.5f).coerceIn(0f, sh - 1f)
            val y0 = fy.toInt()
            val y1 = min(sh - 1, y0 + 1)
            val ty = fy - y0
            val row = y * w
            for (x in 0 until w) {
                val fx = ((x + 0.5f) / STEP - 0.5f).coerceIn(0f, sw - 1f)
                val x0 = fx.toInt()
                val x1 = min(sw - 1, x0 + 1)
                val tx = fx - x0
                val b = (base[y0 * sw + x0] * (1 - tx) + base[y0 * sw + x1] * tx) * (1 - ty) +
                    (base[y1 * sw + x0] * (1 - tx) + base[y1 * sw + x1] * tx) * ty
                val p = argb[row + x]
                var r = ((p shr 16) and 0xFF).toFloat()
                var g = ((p shr 8) and 0xFF).toFloat()
                var bl = (p and 0xFF).toFloat()
                if (black > 0f) {
                    r = toe(r, black) * scale
                    g = toe(g, black) * scale
                    bl = toe(bl, black) * scale
                }
                val l = 0.2126f * r + 0.7152f * g + 0.0722f * bl
                if (amount > 0f && l > 0.5f) {
                    val baseL = (if (black > 0f) toe(b, black) else b) * scale
                    val hfx = ((x + 0.5f) / 2f - 0.5f).coerceIn(0f, hw - 1f)
                    val hfy = ((y + 0.5f) / 2f - 0.5f).coerceIn(0f, hh - 1f)
                    val hx0 = hfx.toInt()
                    val hy0 = hfy.toInt()
                    val hx1 = min(hw - 1, hx0 + 1)
                    val hy1 = min(hh - 1, hy0 + 1)
                    val htx = hfx - hx0
                    val hty = hfy - hy0
                    val f = (fine[hy0 * hw + hx0] * (1 - htx) + fine[hy0 * hw + hx1] * htx) * (1 - hty) +
                        (fine[hy1 * hw + hx0] * (1 - htx) + fine[hy1 * hw + hx1] * htx) * hty
                    val fineL = (if (black > 0f) toe(f, black) else f) * scale
                    val d = fineL - baseL
                    val eased = d / (1f + abs(d) / HALO_SOFT)
                    // Most in the midtones: none at black, little near white.
                    val m = l / 255f
                    val weight = min(1f, m * 4f) * min(1f, (1f - m) * 4f)
                    val target = (l + amount * eased * weight).coerceIn(0f, 255f)
                    val k = target / l
                    r *= k
                    g *= k
                    bl *= k
                }
                argb[row + x] = (p and 0xFF000000.toInt()) or (c(r) shl 16) or (c(g) shl 8) or c(bl)
            }
        }
    }

    /** The luma level under which [BLACK_SHARE] of the photo lies, capped at [BLACK_MAX]. */
    internal fun blackLevel(argb: IntArray): Float {
        val hist = IntArray(256)
        val stride = max(1, argb.size / 400_000)
        var n = 0
        var i = 0
        while (i < argb.size) {
            hist[luma(argb[i]).toInt().coerceIn(0, 255)]++
            n++
            i += stride
        }
        fun level(share: Double): Int {
            val want = (n * share).toInt()
            var seen = 0
            for (v in 0 until 256) {
                seen += hist[v]
                if (seen > want) return v
            }
            return 255
        }
        val black = level(BLACK_SHARE)
        // A photo with no real darks (one even grey, a misty scene at night) keeps its blacks: there
        // the darkest pixels are only noise, and cutting them would leave black specks.
        return if (black > level(0.5) * DARK_SHARE) 0f else min(black.toFloat(), BLACK_MAX)
    }

    private fun blur(src: FloatArray, w: Int, h: Int, sigma: Float): FloatArray {
        val radius = (sigma * 3f).toInt().coerceAtLeast(1)
        val kernel = FloatArray(2 * radius + 1) { exp(-((it - radius) * (it - radius)) / (2f * sigma * sigma)) }
        val sum = kernel.sum()
        for (k in kernel.indices) kernel[k] /= sum
        val tmp = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            for (k in -radius..radius) s += kernel[k + radius] * src[y * w + (x + k).coerceIn(0, w - 1)]
            tmp[y * w + x] = s
        }
        val out = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            for (k in -radius..radius) s += kernel[k + radius] * tmp[(y + k).coerceIn(0, h - 1) * w + x]
            out[y * w + x] = s
        }
        return out
    }

    private fun luma(p: Int): Float =
        0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)

    private fun c(v: Float): Int = (v + 0.5f).toInt().coerceIn(0, 255)
}
