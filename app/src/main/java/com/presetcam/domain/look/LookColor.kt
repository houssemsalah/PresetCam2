package com.presetcam.domain.look

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Colour maths for building and checking looks: sRGB transfer, OKLab (the perceptual space the
 * looks are designed in, so a hue or lightness change looks even across colours), CIELAB and
 * ΔE2000 (the industry measure of how different two colours look, used by the tests).
 * Pure Kotlin so it runs in JVM unit tests and on the phone.
 */
object LookColor {
    /** Rec. 709 / sRGB luminance weights. */
    const val LUMA_R: Float = 0.2126f
    const val LUMA_G: Float = 0.7152f
    const val LUMA_B: Float = 0.0722f

    fun srgbDecode(x: Double): Double = if (x <= 0.04045) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)

    fun srgbEncode(x: Double): Double {
        val v = if (x < 0.0) 0.0 else x
        return if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1.0 / 2.4) - 0.055
    }

    fun smoothstep(e0: Double, e1: Double, x: Double): Double {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    /** Linear sRGB to OKLab, written into [out] (L, a, b). */
    fun linearToOklab(r: Double, g: Double, b: Double, out: DoubleArray) {
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        out[0] = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
        out[1] = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        out[2] = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
    }

    /** OKLab to linear sRGB, written into [out] (r, g, b); may fall outside 0..1. */
    fun oklabToLinear(lL: Double, a: Double, b: Double, out: DoubleArray) {
        val l = lL + 0.3963377774 * a + 0.2158037573 * b
        val m = lL - 0.1055613458 * a - 0.0638541728 * b
        val s = lL - 0.0894841775 * a - 1.2914855480 * b
        val l3 = l * l * l
        val m3 = m * m * m
        val s3 = s * s * s
        out[0] = 4.0767416621 * l3 - 3.3077115913 * m3 + 0.2309699292 * s3
        out[1] = -1.2684380046 * l3 + 2.6097574011 * m3 - 0.3413193965 * s3
        out[2] = -0.0041960863 * l3 - 0.7034186147 * m3 + 1.7076147010 * s3
    }

    /** Hue in degrees 0..360 of an (a, b) pair. */
    fun hueDegrees(a: Double, b: Double): Double {
        val h = Math.toDegrees(atan2(b, a))
        return if (h < 0.0) h + 360.0 else h
    }

    /** Display sRGB (0..1) to CIELAB (D65), written into [out]. */
    fun srgbToLab(r: Double, g: Double, b: Double, out: DoubleArray) {
        val lr = srgbDecode(r)
        val lg = srgbDecode(g)
        val lb = srgbDecode(b)
        val x = (0.4124564 * lr + 0.3575761 * lg + 0.1804375 * lb) / 0.95047
        val y = 0.2126729 * lr + 0.7151522 * lg + 0.0721750 * lb
        val z = (0.0193339 * lr + 0.1191920 * lg + 0.9503041 * lb) / 1.08883
        val fx = labF(x)
        val fy = labF(y)
        val fz = labF(z)
        out[0] = 116.0 * fy - 16.0
        out[1] = 500.0 * (fx - fy)
        out[2] = 200.0 * (fy - fz)
    }

    private fun labF(t: Double): Double = if (t > 216.0 / 24389.0) cbrt(t) else (24389.0 / 27.0 * t + 16.0) / 116.0

    /** CIEDE2000 colour difference between two CIELAB colours. About 1 is just noticeable. */
    fun deltaE2000(l1: Double, a1: Double, b1: Double, l2: Double, a2: Double, b2: Double): Double {
        val c1 = hypot(a1, b1)
        val c2 = hypot(a2, b2)
        val cb = (c1 + c2) / 2.0
        val cb7 = cb.pow(7)
        val g = 0.5 * (1.0 - sqrt(cb7 / (cb7 + POW25_7)))
        val a1p = a1 * (1.0 + g)
        val a2p = a2 * (1.0 + g)
        val c1p = hypot(a1p, b1)
        val c2p = hypot(a2p, b2)
        val h1p = hueDegrees(a1p, b1)
        val h2p = hueDegrees(a2p, b2)
        val dLp = l2 - l1
        val dCp = c2p - c1p
        var dh = h2p - h1p
        if (c1p * c2p == 0.0) dh = 0.0 else if (dh > 180.0) dh -= 360.0 else if (dh < -180.0) dh += 360.0
        val dHp = 2.0 * sqrt(c1p * c2p) * sin(Math.toRadians(dh / 2.0))
        val lbp = (l1 + l2) / 2.0
        val cbp = (c1p + c2p) / 2.0
        val hs = h1p + h2p
        val hbp = when {
            c1p * c2p == 0.0 -> hs
            abs(h1p - h2p) <= 180.0 -> hs / 2.0
            hs < 360.0 -> (hs + 360.0) / 2.0
            else -> (hs - 360.0) / 2.0
        }
        val t = 1.0 - 0.17 * cos(Math.toRadians(hbp - 30.0)) + 0.24 * cos(Math.toRadians(2.0 * hbp)) +
            0.32 * cos(Math.toRadians(3.0 * hbp + 6.0)) - 0.20 * cos(Math.toRadians(4.0 * hbp - 63.0))
        val dTheta = 30.0 * exp(-((hbp - 275.0) / 25.0).pow(2))
        val cbp7 = cbp.pow(7)
        val rc = 2.0 * sqrt(cbp7 / (cbp7 + POW25_7))
        val sl = 1.0 + 0.015 * (lbp - 50.0).pow(2) / sqrt(20.0 + (lbp - 50.0).pow(2))
        val sc = 1.0 + 0.045 * cbp
        val sh = 1.0 + 0.015 * cbp * t
        val rt = -sin(Math.toRadians(2.0 * dTheta)) * rc
        val x = dLp / sl
        val y = dCp / sc
        val z = dHp / sh
        return sqrt(x * x + y * y + z * z + rt * y * z)
    }

    private val POW25_7: Double = 25.0.pow(7)
}
