package com.presetcam.domain.hdr

import com.presetcam.domain.Rgb
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.stack.ArgbFrame
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * An Ultra HDR gain map for a photo PresetCam made itself (a multi-frame merge, or a lens that
 * can't save Ultra HDR), so it lights up on HDR screens like the camera's own Ultra HDR photos.
 *
 * Only highlights are lifted: the gain rises smoothly from 1 (no change) at [KNEE] luma to
 * `2^maxStops` at white, so faces and midtones look exactly like the SDR photo and skies, lamps and
 * reflections gain brightness. The map is quarter resolution like the camera's, eroded by one cell
 * so dark detail next to a bright area (branches against the sky) is not brightened.
 */
object HighlightGainMap {
    /** The map has one value per [SCALE]x[SCALE] pixels. */
    const val SCALE: Int = 4

    /** Luma (0..1, gamma encoded) where the lift starts. */
    const val KNEE: Float = 0.65f

    /** Brightest lift for an HDR (bracketed) merge, whose highlights hold detail: 2 stops. */
    const val HDR_STOPS: Float = 2f

    /** Brightest lift for a single exposure or a same-exposure stack: 1.6 stops. */
    const val DEFAULT_STOPS: Float = 1.6f

    /** Android's default gain map offsets (1/64). */
    const val EPSILON: Float = 1f / 64f

    /** One luminance channel: [values] are encoded bytes, row-major, [width] x [height]. */
    class Map(val width: Int, val height: Int, val values: ByteArray, val metadata: GainMapMetadata, val maxRatio: Float)

    fun build(frame: ArgbFrame, maxStops: Float = DEFAULT_STOPS): Map {
        require(maxStops > 0f) { "The lift must be positive" }
        val luma = frame.luma(SCALE)
        // Erode (darkest neighbour) then soften: no lift spills onto dark detail, no blocky edges.
        val shaped = Raster.boxBlur(Raster.minFilter(luma, 1), 1)
        return fromStops(Plane(shaped.width, shaped.height, FloatArray(shaped.size) { stopsFor(shaped.values[it], maxStops) }), maxStops)
    }

    /** A map lifting each cell of [stops] by that many stops (0..[maxStops]), with Android's usual metadata. */
    fun fromStops(stops: Plane, maxStops: Float): Map {
        require(maxStops > 0f) { "The lift must be positive" }
        val values = ByteArray(stops.size)
        for (i in values.indices) values[i] = encode(stops.values[i] / maxStops)
        val ratioMax = 2f.pow(maxStops)
        val one = Rgb(1f, 1f, 1f)
        val eps = Rgb(EPSILON, EPSILON, EPSILON)
        return Map(
            stops.width,
            stops.height,
            values,
            GainMapMetadata(ratioMin = one, ratioMax = Rgb(ratioMax, ratioMax, ratioMax), gamma = one, epsilonSdr = eps, epsilonHdr = eps),
            ratioMax,
        )
    }

    /** The lift in stops for one luma value. */
    fun stopsFor(luma: Float, maxStops: Float): Float {
        val t = ((luma - KNEE) / (1f - KNEE)).coerceIn(0f, 1f)
        return maxStops * t * t * (3f - 2f * t)
    }

    /**
     * [map] mirrored as a selfie's pixels are: top to bottom when [rows] (the sensor is turned a
     * quarter), else left to right, so the lift stays on the same parts of the picture.
     */
    fun mirrored(map: Map, rows: Boolean): Map {
        val w = map.width
        val h = map.height
        val out = ByteArray(map.values.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                out[y * w + x] = if (rows) map.values[(h - 1 - y) * w + x] else map.values[y * w + (w - 1 - x)]
            }
        }
        return Map(w, h, out, map.metadata, map.maxRatio)
    }

    /** The gain (HDR / SDR) a map value stands for, as an HDR screen applies it. */
    fun gain(encoded: Byte, metadata: GainMapMetadata): Float =
        GainMapMath.decode(encoded.toInt() and BYTE_MASK, metadata.ratioMin.g, metadata.ratioMax.g, metadata.gamma.g)

    private fun encode(normalized: Float): Byte = (normalized.coerceIn(0f, 1f) * BYTE_MAX).roundToInt().toByte()

    private const val BYTE_MASK: Int = 0xFF
    private const val BYTE_MAX: Float = 255f
}
