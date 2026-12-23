package com.presetcam.domain

import com.presetcam.domain.raw.DngColour
import com.presetcam.domain.raw.RawDevelop
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Kelvin and tint white balance for a live camera with no colour-temperature mode (the S25 Ultra
 * lists TRANSFORM_MATRIX, FAST and HIGH_QUALITY but no CCT). The camera's calibration (the same
 * ColorMatrix, ForwardMatrix and illuminants that go into its DNGs) gives the camera-space colour
 * of a light at that temperature; its inverse is the white-balance gain, and the DNG colour pipeline
 * gives the matrix from the balanced sensor colour to linear sRGB.
 */
object ManualWhiteBalance {
    const val MIN_KELVIN: Int = 2300
    const val MAX_KELVIN: Int = 10000
    const val MAX_TINT: Int = 50
    const val DEFAULT_KELVIN: Int = 5500

    /** Gains are kept within this, as a HAL clamps beyond it and colour noise grows. */
    private const val MAX_GAIN: Double = 8.0

    /**
     * What the camera is sent: per-channel gains (red, even green, odd green, blue) and a row-major
     * 3×3 matrix from gain-applied camera colour to linear sRGB.
     */
    class Solution(val red: Float, val green: Float, val blue: Float, val transform: DoubleArray) {
        override fun toString(): String = "gains R%.3f G%.3f B%.3f".format(java.util.Locale.US, red, green, blue)
    }

    /** The gains and matrix for [kelvin] and [tint], or null when the calibration can't give them. */
    fun solve(calibration: DngColour, kelvin: Int, tint: Int): Solution? {
        val k = kelvin.coerceIn(MIN_KELVIN, MAX_KELVIN).toDouble()
        val t = tint.coerceIn(-MAX_TINT, MAX_TINT) / MAX_TINT.toDouble()
        val neutral = RawDevelop.neutralFor(calibration, k, t) ?: return null
        if (neutral.any { it <= 0.0 || it.isNaN() }) return null
        val raw = DoubleArray(3) { 1.0 / neutral[it] }
        // The smallest gain becomes 1, as a camera's own white balance does, so exposure stays put.
        val floor = raw.min()
        val gains = DoubleArray(3) { (raw[it] / floor).coerceAtMost(MAX_GAIN) }
        val matrix = RawDevelop.cameraToSrgb(calibration, neutral) ?: return null
        if (matrix.any { it.isNaN() || abs(it) > MAX_MATRIX_ENTRY }) return null
        // cameraToSrgb takes camera / neutral; the gains give that times 1/floor, so undo the scale.
        val transform = DoubleArray(9) { matrix[it] * floor }
        return Solution(gains[0].toFloat(), gains[1].toFloat(), gains[2].toFloat(), transform)
    }

    /** A matrix entry beyond this means a broken calibration. */
    private const val MAX_MATRIX_ENTRY: Double = 16.0

    /** Rough colour temperature of each AWB preset, used to start the Kelvin dial and to fall back. */
    fun kelvinOf(illuminant: WbIlluminant): Int = when (illuminant) {
        WbIlluminant.INCANDESCENT -> 2850
        WbIlluminant.WARM_FLUORESCENT -> 3000
        WbIlluminant.FLUORESCENT -> 4000
        WbIlluminant.DAYLIGHT -> 5500
        WbIlluminant.CLOUDY_DAYLIGHT -> 6500
        WbIlluminant.SHADE -> 7500
        WbIlluminant.TWILIGHT -> 7000
    }

    /** The listed preset nearest to [kelvin] (Twilight is a look, never a stand-in); null when none. */
    fun nearestPreset(kelvin: Int, available: Set<WbIlluminant>?): WbIlluminant? {
        val candidates = (available ?: WbIlluminant.entries.toSet()) - WbIlluminant.TWILIGHT
        return candidates.minByOrNull { abs(kelvinOf(it) - kelvin) }
    }

    /** Kelvin on the dial snaps to 50 K steps below 5000 K and 100 K above, like a camera body. */
    fun snap(kelvin: Float): Int {
        val k = kelvin.coerceIn(MIN_KELVIN.toFloat(), MAX_KELVIN.toFloat())
        val step = if (k < 5000f) 50f else 100f
        return ((k / step).roundToInt() * step).roundToInt()
    }

    /** "5500K" or "5500K M10" / "G10" for the tint. */
    fun label(wb: WhiteBalance.Kelvin): String {
        val tint = when {
            wb.tint > 0 -> " M${wb.tint}"
            wb.tint < 0 -> " G${-wb.tint}"
            else -> ""
        }
        return "${wb.kelvin}K$tint"
    }
}
