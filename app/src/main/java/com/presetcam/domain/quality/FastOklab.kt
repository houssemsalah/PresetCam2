package com.presetcam.domain.quality

import com.presetcam.domain.look.LookColor
import kotlin.math.cbrt

/**
 * Packed sRGB to OKLab and back in floats, with table-driven sRGB transfer functions, for
 * per-pixel work on 12 to 50 MP photos. Matches [LookColor] (double precision) to about 1e-3.
 */
internal object FastOklab {
    private const val ENCODE_STEPS: Int = 4096

    /** sRGB 8-bit to linear light. */
    private val decode: FloatArray = FloatArray(256) { LookColor.srgbDecode(it / 255.0).toFloat() }

    /** Linear light (0..1, [ENCODE_STEPS] steps) to sRGB 0..255. */
    private val encode: FloatArray = FloatArray(ENCODE_STEPS + 1) { (LookColor.srgbEncode(it.toDouble() / ENCODE_STEPS) * 255.0).toFloat() }

    /** Writes L, a, b of the packed pixel into [out]. */
    fun fromArgb(argb: Int, out: FloatArray) {
        fromLinear(decode[(argb shr 16) and 0xFF], decode[(argb shr 8) and 0xFF], decode[argb and 0xFF], out)
    }

    fun fromLinear(r: Float, g: Float, b: Float, out: FloatArray) {
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        out[0] = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        out[1] = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        out[2] = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
    }

    /** OKLab to sRGB 0..255 (unclamped above, clamped at 0), written into [out] as r, g, b. */
    fun toSrgb(lL: Float, a: Float, b: Float, out: FloatArray) {
        val l = lL + 0.3963377774f * a + 0.2158037573f * b
        val m = lL - 0.1055613458f * a - 0.0638541728f * b
        val s = lL - 0.0894841775f * a - 1.2914855480f * b
        val l3 = l * l * l
        val m3 = m * m * m
        val s3 = s * s * s
        out[0] = enc(4.0767416621f * l3 - 3.3077115913f * m3 + 0.2309699292f * s3)
        out[1] = enc(-1.2684380046f * l3 + 2.6097574011f * m3 - 0.3413193965f * s3)
        out[2] = enc(-0.0041960863f * l3 - 0.7034186147f * m3 + 1.7076147010f * s3)
    }

    fun linear(channel8: Int): Float = decode[channel8 and 0xFF]

    private fun enc(v: Float): Float {
        if (v <= 0f) return 0f
        if (v >= 1f) return 255f
        val p = v * ENCODE_STEPS
        val i = p.toInt()
        val f = p - i
        return encode[i] + (encode[minOf(i + 1, ENCODE_STEPS)] - encode[i]) * f
    }
}
