package com.presetcam.domain.hdr

import com.presetcam.domain.GradeParams
import com.presetcam.domain.Rgb
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Per-channel Ultra HDR gain map metadata (android.graphics.Gainmap), free of Android. */
data class GainMapMetadata(
    val ratioMin: Rgb,
    val ratioMax: Rgb,
    val gamma: Rgb,
    val epsilonSdr: Rgb,
    val epsilonHdr: Rgb,
)

/** What happens to a photo's gain map when PresetCam re-encodes it after a look. */
enum class GainMapHandling {
    /** The gain map is kept as the camera wrote it. */
    KEEP,

    /**
     * A colour gain map is turned into one luminance channel, so a black-and-white or strongly
     * desaturated look does not get its colour back in the HDR highlights.
     */
    LUMINANCE,
}

/**
 * The Ultra HDR gain map maths PresetCam needs when it edits a photo. A gain map stores, per
 * pixel, how much brighter the HDR rendition is than the SDR base:
 * `log(gain) = mix(log(ratioMin), log(ratioMax), pow(encoded, 1 / gamma))`.
 * Colour looks keep the map; a monochrome look must not, because a three-channel map would
 * tint the highlights again on an HDR screen.
 */
object GainMapMath {
    /** Saturation at or below this counts as a black-and-white look for the gain map. */
    const val MONOCHROME_SATURATION: Float = 0.15f

    /** Rec. 709 luminance weights. */
    val LUMA_WEIGHTS: Rgb = Rgb(0.2126f, 0.7152f, 0.0722f)

    fun handling(grade: GradeParams?): GainMapHandling = when {
        grade == null -> GainMapHandling.KEEP
        grade.monochrome || grade.saturation <= MONOCHROME_SATURATION -> GainMapHandling.LUMINANCE
        else -> GainMapHandling.KEEP
    }

    /** A single-channel map: [values] are the encoded bytes, [metadata] has equal channels. */
    class Luminance(val values: ByteArray, val metadata: GainMapMetadata)

    /**
     * Converts a three-channel map ([argb], channels in R, G and B) into one luminance channel.
     * Each pixel's gains are decoded per channel, combined in the log domain with [LUMA_WEIGHTS],
     * and re-encoded with gamma 1 over the combined range.
     */
    fun toLuminance(argb: IntArray, metadata: GainMapMetadata): Luminance {
        val minLog = floatArrayOf(ln(metadata.ratioMin.r), ln(metadata.ratioMin.g), ln(metadata.ratioMin.b))
        val maxLog = floatArrayOf(ln(metadata.ratioMax.r), ln(metadata.ratioMax.g), ln(metadata.ratioMax.b))
        val inverseGamma = floatArrayOf(1f / metadata.gamma.r, 1f / metadata.gamma.g, 1f / metadata.gamma.b)
        val weights = floatArrayOf(LUMA_WEIGHTS.r, LUMA_WEIGHTS.g, LUMA_WEIGHTS.b)
        val outMin = minLog.min()
        val outMax = maxLog.max()
        val span = max(outMax - outMin, EPSILON)
        val values = ByteArray(argb.size)
        for (i in argb.indices) {
            val p = argb[i]
            var log = 0f
            for (c in 0 until CHANNELS) {
                val encoded = ((p shr (RED_SHIFT - c * BITS)) and BYTE_MASK) / BYTE_MAX
                val g = encoded.pow(inverseGamma[c])
                log += weights[c] * (minLog[c] * (1f - g) + maxLog[c] * g)
            }
            val normalized = ((log - outMin) / span).coerceIn(0f, 1f)
            values[i] = (normalized * BYTE_MAX).roundToInt().toByte()
        }
        val ratioMin = exp(outMin)
        val ratioMax = exp(outMax)
        val epsSdr = weighted(metadata.epsilonSdr)
        val epsHdr = weighted(metadata.epsilonHdr)
        return Luminance(
            values,
            GainMapMetadata(
                ratioMin = Rgb(ratioMin, ratioMin, ratioMin),
                ratioMax = Rgb(ratioMax, ratioMax, ratioMax),
                gamma = Rgb(1f, 1f, 1f),
                epsilonSdr = Rgb(epsSdr, epsSdr, epsSdr),
                epsilonHdr = Rgb(epsHdr, epsHdr, epsHdr),
            ),
        )
    }

    /** The HDR/SDR gain an encoded byte stands for under one channel's metadata. */
    fun decode(encoded: Int, ratioMin: Float, ratioMax: Float, gamma: Float): Float {
        val g = (min(max(encoded, 0), BYTE_MASK) / BYTE_MAX).pow(1f / gamma)
        return exp(ln(ratioMin) * (1f - g) + ln(ratioMax) * g)
    }

    private fun weighted(v: Rgb): Float = v.r * LUMA_WEIGHTS.r + v.g * LUMA_WEIGHTS.g + v.b * LUMA_WEIGHTS.b

    private const val CHANNELS: Int = 3
    private const val BITS: Int = 8
    private const val RED_SHIFT: Int = 16
    private const val BYTE_MASK: Int = 0xFF
    private const val BYTE_MAX: Float = 255f
    private const val EPSILON: Float = 1e-6f
}
