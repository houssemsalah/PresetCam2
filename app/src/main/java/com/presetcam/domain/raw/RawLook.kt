package com.presetcam.domain.raw

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The colour rendering phones add on top of a plain camera matrix, for RAW develop. Measured
 * against HDR+ on 9 bursts, the plain matrix left clear skies cyan (CIELAB hue about 230° where the
 * phone shows 265° to 275°) and grass and leaves a quarter less saturated. Skies are turned toward
 * blue and greens made richer; skin (hue 30° to 80°), greys and every other colour are left as
 * they are, and the change fades out toward grey so neutrals never take a tint.
 *
 * Applied in place to 8-bit sRGB ARGB through a 33-point 3D table built once per call.
 */
internal object RawLook {
    /** Daylight strength; noisy photos get less, so night colour stays calm. */
    const val DEFAULT_AMOUNT: Float = 1f

    private const val N = 33

    /**
     * Sky band: hues from [SKY_FROM] to [SKY_TO] degrees, turned by up to [SKY_TURN] at [SKY_PEAK].
     * Past the peak the turn falls in a straight line, at 32/36 of a degree per degree, so hue order
     * always holds: with a smooth (S-shaped) fall the middle was steeper than 1, every blue from 236°
     * up landed on the same shade and some swapped order, so a blue shirt and a violet one matched.
     * A wider band kept the order too, but it turned violets as well and moved two skies further from
     * the phone's (on 9 HDR+ bursts the colour gap summed 60.3 against 59.5 for this).
     */
    private const val SKY_FROM = 195.0
    private const val SKY_PEAK = 236.0
    private const val SKY_TO = 272.0
    private const val SKY_TURN = 32.0

    /** Green band: chroma times up to [GREEN_GAIN] at [GREEN_PEAK] degrees. */
    private const val GREEN_FROM = 95.0
    private const val GREEN_PEAK = 130.0
    private const val GREEN_TO = 170.0
    private const val GREEN_GAIN = 1.25

    /** Chroma below which a colour counts as grey and is left alone, fading in up to twice it. */
    private const val GREY_CHROMA = 4.0

    private const val NOISE_FROM = 0.025f
    private const val NOISE_TO = 0.06f
    private const val NIGHT_SHARE = 0.4f

    fun amountFor(base: Float, relNoise: Float): Float {
        val t = ((relNoise - NOISE_FROM) / (NOISE_TO - NOISE_FROM)).coerceIn(0f, 1f)
        val k = t * t * (3f - 2f * t)
        return base * (1f - (1f - NIGHT_SHARE) * k)
    }

    fun apply(argb: IntArray, amount: Float) {
        if (amount <= 0f) return
        val lut = table(amount.toDouble())
        val s = (N - 1) / 255f
        for (i in argb.indices) {
            val p = argb[i]
            val fr = ((p shr 16) and 0xFF) * s
            val fg = ((p shr 8) and 0xFF) * s
            val fb = (p and 0xFF) * s
            val r0 = min(N - 2, fr.toInt())
            val g0 = min(N - 2, fg.toInt())
            val b0 = min(N - 2, fb.toInt())
            val tr = fr - r0
            val tg = fg - g0
            val tb = fb - b0
            var out = p and 0xFF000000.toInt()
            for (c in 0 until 3) {
                fun v(r: Int, g: Int, b: Int) = lut[((r * N + g) * N + b) * 3 + c]
                val c00 = v(r0, g0, b0) * (1 - tb) + v(r0, g0, b0 + 1) * tb
                val c01 = v(r0, g0 + 1, b0) * (1 - tb) + v(r0, g0 + 1, b0 + 1) * tb
                val c10 = v(r0 + 1, g0, b0) * (1 - tb) + v(r0 + 1, g0, b0 + 1) * tb
                val c11 = v(r0 + 1, g0 + 1, b0) * (1 - tb) + v(r0 + 1, g0 + 1, b0 + 1) * tb
                val value = (c00 * (1 - tg) + c01 * tg) * (1 - tr) + (c10 * (1 - tg) + c11 * tg) * tr
                out = out or ((value + 0.5f).toInt().coerceIn(0, 255) shl (16 - 8 * c))
            }
            argb[i] = out
        }
    }

    /** The table: for each sRGB grid point, the adjusted sRGB (0..255). */
    internal fun table(amount: Double): FloatArray {
        val lut = FloatArray(N * N * N * 3)
        val lab = DoubleArray(3)
        val rgb = DoubleArray(3)
        for (r in 0 until N) for (g in 0 until N) for (b in 0 until N) {
            rgb[0] = r * 255.0 / (N - 1)
            rgb[1] = g * 255.0 / (N - 1)
            rgb[2] = b * 255.0 / (N - 1)
            adjust(rgb, amount, lab)
            val i = ((r * N + g) * N + b) * 3
            lut[i] = rgb[0].toFloat()
            lut[i + 1] = rgb[1].toFloat()
            lut[i + 2] = rgb[2].toFloat()
        }
        return lut
    }

    /** Adjusts one 8-bit sRGB colour in place. */
    internal fun adjust(rgb: DoubleArray, amount: Double, lab: DoubleArray = DoubleArray(3)) {
        toLab(rgb, lab)
        val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        if (chroma < GREY_CHROMA) return
        val greyFade = smooth((chroma - GREY_CHROMA) / GREY_CHROMA)
        var hue = Math.toDegrees(atan2(lab[2], lab[1]))
        if (hue < 0) hue += 360.0
        val turn = SKY_TURN * band(hue, SKY_FROM, SKY_PEAK, SKY_TO, straightFall = true) * amount * greyFade
        val gain = 1.0 + (GREEN_GAIN - 1.0) * band(hue, GREEN_FROM, GREEN_PEAK, GREEN_TO) * amount * greyFade
        if (turn == 0.0 && gain == 1.0) return
        val h = Math.toRadians(hue + turn)
        val c = chroma * gain
        lab[1] = c * cos(h)
        lab[2] = c * sin(h)
        fromLab(lab, rgb)
    }

    /** 0 outside [from]..[to], 1 at [peak], smooth in between; past the peak a straight line if [straightFall]. */
    private fun band(h: Double, from: Double, peak: Double, to: Double, straightFall: Boolean = false): Double = when {
        h <= from || h >= to -> 0.0
        h <= peak -> smooth((h - from) / (peak - from))
        straightFall -> (to - h) / (to - peak)
        else -> smooth((to - h) / (to - peak))
    }

    private fun smooth(t: Double): Double {
        val x = t.coerceIn(0.0, 1.0)
        return x * x * (3 - 2 * x)
    }

    private const val XN = 0.95047
    private const val ZN = 1.08883

    private fun lin(v: Double): Double {
        val c = v / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun enc(v: Double): Double {
        val c = v.coerceIn(0.0, 1.0)
        return 255.0 * (if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1 / 2.4) - 0.055)
    }

    private fun f(t: Double) = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116.0
    private fun fi(t: Double) = if (t > 0.206893) t * t * t else (t - 16.0 / 116.0) / 7.787

    private fun toLab(rgb: DoubleArray, lab: DoubleArray) {
        val r = lin(rgb[0])
        val g = lin(rgb[1])
        val b = lin(rgb[2])
        val x = (0.4124 * r + 0.3576 * g + 0.1805 * b) / XN
        val y = 0.2126 * r + 0.7152 * g + 0.0722 * b
        val z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / ZN
        val fy = f(y)
        lab[0] = 116 * fy - 16
        lab[1] = 500 * (f(x) - fy)
        lab[2] = 200 * (fy - f(z))
    }

    private fun fromLab(lab: DoubleArray, rgb: DoubleArray) {
        val fy = (lab[0] + 16) / 116
        val x = fi(fy + lab[1] / 500) * XN
        val y = fi(fy)
        val z = fi(fy - lab[2] / 200) * ZN
        var r = 3.2406 * x - 1.5372 * y - 0.4986 * z
        var g = -0.9689 * x + 1.8758 * y + 0.0415 * z
        var b = 0.0557 * x - 0.2040 * y + 1.0570 * z
        // Out of gamut: pull toward the grey of the same luminance rather than clip one channel.
        val low = min(r, min(g, b))
        if (low < 0) {
            val l = max(1e-9, y)
            val k = l / (l - low)
            r = l + (r - l) * k
            g = l + (g - l) * k
            b = l + (b - l) * k
        }
        rgb[0] = enc(r)
        rgb[1] = enc(g)
        rgb[2] = enc(b)
    }
}
