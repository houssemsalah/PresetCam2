package com.presetcam.domain.edit

import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Colour science for the editor: sRGB transfer through lookup tables, Rec. 709 luminance,
 * OKLab for perceptual saturation, and Bradford white balance along the Planckian locus.
 * Everything is pure Kotlin so it is tested on the JVM and gives the same result in the
 * preview and in the saved photo.
 */
object ColorMath {
    const val LR: Float = 0.2126f
    const val LG: Float = 0.7152f
    const val LB: Float = 0.0722f

    /** Perceptual position of 18 % grey: the pivot for contrast. */
    val MID_GREY_PERCEPTUAL: Float = 0.18f.pow(1f / 2.2f)

    private const val DECODE_SIZE = 4096
    private const val ENCODE_SIZE = 8192

    private val decodeLut = FloatArray(DECODE_SIZE + 1) { i -> srgbToLinearExact(i / DECODE_SIZE.toFloat()) }
    private val encodeLut = FloatArray(ENCODE_SIZE + 1) { i -> linearToSrgbExact(i / ENCODE_SIZE.toFloat()) }

    fun srgbToLinearExact(v: Float): Float = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

    fun linearToSrgbExact(v: Float): Float = if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1f / 2.4f) - 0.055f

    /** sRGB-encoded 0..1 to linear light, interpolated from a table. */
    fun toLinear(v: Float): Float {
        val c = v.coerceIn(0f, 1f) * DECODE_SIZE
        val i = c.toInt().coerceAtMost(DECODE_SIZE - 1)
        val f = c - i
        return decodeLut[i] + (decodeLut[i + 1] - decodeLut[i]) * f
    }

    /** Linear light to sRGB-encoded 0..1. The table is denser near black, where the curve is steep. */
    fun toSrgb(v: Float): Float {
        if (v <= 0f) return 0f
        if (v >= 1f) return 1f
        if (v < 1f / 64f) return linearToSrgbExact(v)
        val c = v * ENCODE_SIZE
        val i = c.toInt().coerceAtMost(ENCODE_SIZE - 1)
        val f = c - i
        return encodeLut[i] + (encodeLut[i + 1] - encodeLut[i]) * f
    }

    fun luminance(r: Float, g: Float, b: Float): Float = LR * r + LG * g + LB * b

    /**
     * Scales linear [rgb] by [gain] and rolls anything past [knee] softly into white, keeping
     * the hue; colours pushed far past white lose saturation the way film does, instead of
     * turning into flat blobs of one channel.
     */
    fun gainWithShoulder(rgb: FloatArray, gain: Float, knee: Float = SHOULDER_KNEE) {
        rgb[0] *= gain
        rgb[1] *= gain
        rgb[2] *= gain
        shoulder(rgb, knee)
    }

    fun shoulder(rgb: FloatArray, knee: Float = SHOULDER_KNEE) {
        val peak = max(rgb[0], max(rgb[1], rgb[2]))
        if (peak <= knee) return
        val range = 1f - knee
        val compressed = knee + range * tanh((peak - knee) / range)
        val s = compressed / peak
        val whiten = ((peak - 1f) / 2f).coerceIn(0f, 1f) * 0.85f
        for (c in 0..2) {
            val v = rgb[c] * s
            rgb[c] = v + (compressed - v) * whiten
        }
    }

    /** Brings a linear colour with a negative channel back into gamut by moving it toward its own grey. */
    fun liftNegative(rgb: FloatArray) {
        val low = min(rgb[0], min(rgb[1], rgb[2]))
        if (low >= 0f) return
        val y = max(0f, luminance(rgb[0], rgb[1], rgb[2]))
        val t = if (y - low > 1e-6f) y / (y - low) else 0f
        for (c in 0..2) rgb[c] = max(0f, y + (rgb[c] - y) * t)
    }

    // --- OKLab ---------------------------------------------------------------------------

    /** Linear sRGB to OKLab, written into [out] as L, a, b. */
    fun linearToOklab(r: Float, g: Float, b: Float, out: FloatArray) {
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        out[0] = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        out[1] = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        out[2] = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
    }

    /** OKLab to linear sRGB, written into [out]; may fall outside 0..1. */
    fun oklabToLinear(lab0: Float, a: Float, b: Float, out: FloatArray) {
        val l = lab0 + 0.3963377774f * a + 0.2158037573f * b
        val m = lab0 - 0.1055613458f * a - 0.0638541728f * b
        val s = lab0 - 0.0894841775f * a - 1.2914855480f * b
        val l3 = l * l * l
        val m3 = m * m * m
        val s3 = s * s * s
        out[0] = 4.0767416621f * l3 - 3.3077115913f * m3 + 0.2309699292f * s3
        out[1] = -1.2684380046f * l3 + 2.6097574011f * m3 - 0.3413193965f * s3
        out[2] = -0.0041960863f * l3 - 0.7034186147f * m3 + 1.7076147010f * s3
    }

    /**
     * Linear colour with its OKLab chroma multiplied by [factor], lightness and hue kept. When
     * the result would leave the sRGB gamut, the largest factor that stays inside is used, so
     * strong saturation never shifts hue or clips a channel.
     */
    fun scaleChroma(rgb: FloatArray, factor: Float, scratch: FloatArray) {
        if (factor == 1f) return
        linearToOklab(rgb[0], rgb[1], rgb[2], scratch)
        val lab0 = scratch[0]
        val a = scratch[1]
        val b = scratch[2]
        oklabToLinear(lab0, a * factor, b * factor, rgb)
        if (inGamut(rgb)) return
        var lo = min(1f, factor)
        var hi = factor
        if (factor < 1f) {
            lo = 0f
            hi = factor
        }
        repeat(GAMUT_STEPS) {
            val mid = (lo + hi) / 2f
            oklabToLinear(lab0, a * mid, b * mid, rgb)
            if (inGamut(rgb)) lo = mid else hi = mid
        }
        oklabToLinear(lab0, a * lo, b * lo, rgb)
        for (c in 0..2) rgb[c] = rgb[c].coerceIn(0f, 1f)
    }

    private fun inGamut(rgb: FloatArray): Boolean = rgb.all { it >= -1e-4f && it <= 1.0001f }

    // --- White balance -------------------------------------------------------------------

    /** CIE xy of the Planckian locus at [kelvin] (Kim et al. cubic fit, 1667 K to 25000 K). */
    fun planckianXy(kelvin: Float): Pair<Float, Float> {
        val t = kelvin.coerceIn(1667f, 25000f).toDouble()
        val x = if (t <= 4000.0) {
            -0.2661239e9 / (t * t * t) - 0.2343589e6 / (t * t) + 0.8776956e3 / t + 0.179910
        } else {
            -3.0258469e9 / (t * t * t) + 2.1070379e6 / (t * t) + 0.2226347e3 / t + 0.240390
        }
        val y = when {
            t <= 2222.0 -> -1.1063814 * x * x * x - 1.34811020 * x * x + 2.18555832 * x - 0.20219683
            t <= 4000.0 -> -0.9549476 * x * x * x - 1.37418593 * x * x + 2.09137015 * x - 0.16748867
            else -> 3.0817580 * x * x * x - 5.87338670 * x * x + 3.75112997 * x - 0.37001483
        }
        return x.toFloat() to y.toFloat()
    }

    private fun xyToUv(x: Float, y: Float): Pair<Float, Float> {
        val d = -2f * x + 12f * y + 3f
        return 4f * x / d to 6f * y / d
    }

    private fun uvToXy(u: Float, v: Float): Pair<Float, Float> {
        val d = 2f * u - 8f * v + 4f
        return 3f * u / d to 2f * v / d
    }

    /**
     * White point (CIE xy) at [kelvin] on the locus, moved off it by [duv] in CIE 1960 uv
     * (positive toward green, negative toward magenta).
     */
    fun whitePoint(kelvin: Float, duv: Float): Pair<Float, Float> {
        val (x, y) = planckianXy(kelvin)
        if (duv == 0f) return x to y
        val (u, v) = xyToUv(x, y)
        val (x2, y2) = planckianXy(kelvin * 1.01f)
        val (u2, v2) = xyToUv(x2, y2)
        var nu = -(v2 - v)
        var nv = u2 - u
        val len = sqrt(nu * nu + nv * nv)
        nu /= len
        nv /= len
        if (nv < 0f) {
            nu = -nu
            nv = -nv
        }
        return uvToXy(u + nu * duv, v + nv * duv)
    }

    /**
     * Linear-sRGB matrix (row-major, 9 values) that re-renders a neutral seen under the
     * [fromXy] white as neutral under [toXy], with Bradford cone adaptation. Luminance of white
     * is kept, so balancing never brightens or darkens the photo.
     */
    fun whiteBalanceMatrix(fromXy: Pair<Float, Float>, toXy: Pair<Float, Float>): FloatArray {
        val src = bradford(xyz(fromXy))
        val dst = bradford(xyz(toXy))
        val scale = DoubleArray(3) { dst[it] / src[it] }
        val cat = Array(3) { i -> DoubleArray(3) { j -> (0..2).sumOf { k -> BRADFORD_INV[i][k] * scale[k] * BRADFORD[k][j] } } }
        val catRgb = mul(XYZ_TO_SRGB, mul(cat, SRGB_TO_XYZ))
        return FloatArray(9) { catRgb[it / 3][it % 3].toFloat() }
    }

    private fun xyz(xy: Pair<Float, Float>): DoubleArray {
        val (x, y) = xy
        return doubleArrayOf(x / y.toDouble(), 1.0, (1.0 - x - y) / y)
    }

    private fun bradford(v: DoubleArray): DoubleArray = DoubleArray(3) { i -> (0..2).sumOf { BRADFORD[i][it] * v[it] } }

    private fun mul(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> =
        Array(3) { i -> DoubleArray(3) { j -> (0..2).sumOf { a[i][it] * b[it][j] } } }

    fun applyMatrix(m: FloatArray, rgb: FloatArray) {
        val r = rgb[0]
        val g = rgb[1]
        val b = rgb[2]
        rgb[0] = m[0] * r + m[1] * g + m[2] * b
        rgb[1] = m[3] * r + m[4] * g + m[5] * b
        rgb[2] = m[6] * r + m[7] * g + m[8] * b
    }

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Hue distance in degrees on the colour wheel, 0..180. */
    fun hueDistance(a: Float, b: Float): Float {
        val d = abs(a - b) % 360f
        return if (d > 180f) 360f - d else d
    }

    const val SHOULDER_KNEE: Float = 0.82f
    private const val GAMUT_STEPS = 7

    private val BRADFORD = arrayOf(
        doubleArrayOf(0.8951, 0.2664, -0.1614),
        doubleArrayOf(-0.7502, 1.7135, 0.0367),
        doubleArrayOf(0.0389, -0.0685, 1.0296),
    )
    private val BRADFORD_INV = arrayOf(
        doubleArrayOf(0.9869929, -0.1470543, 0.1599627),
        doubleArrayOf(0.4323053, 0.5183603, 0.0492912),
        doubleArrayOf(-0.0085287, 0.0400428, 0.9684867),
    )
    private val SRGB_TO_XYZ = arrayOf(
        doubleArrayOf(0.4124564, 0.3575761, 0.1804375),
        doubleArrayOf(0.2126729, 0.7151522, 0.0721750),
        doubleArrayOf(0.0193339, 0.1191920, 0.9503041),
    )
    private val XYZ_TO_SRGB = arrayOf(
        doubleArrayOf(3.2404542, -1.5371385, -0.4985314),
        doubleArrayOf(-0.9692660, 1.8760108, 0.0415560),
        doubleArrayOf(0.0556434, -0.2040259, 1.0572252),
    )
}
