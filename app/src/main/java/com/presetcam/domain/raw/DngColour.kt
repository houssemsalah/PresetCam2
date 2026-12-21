package com.presetcam.domain.raw

/**
 * The colour description a DNG carries (Adobe DNG specification, chapter 6), as Android's
 * DngCreator writes it from the camera's calibration.
 *
 * @property cfa colour of each photosite of the 2×2 pattern, row by row: 0 red, 1 green, 2 blue.
 * @property asShotNeutral the camera's white balance: the camera-space colour of a neutral grey.
 * @property colorMatrix1 XYZ → camera matrix under [illuminant1] (row-major 3×3).
 * @property forwardMatrix1 white-balanced camera → XYZ (D50) under [illuminant1].
 * @property illuminant1 EXIF LightSource code of the first calibration (17 = Standard A, 21 = D65…).
 * @property baselineExposure stops the camera wants added to look right (DNG BaselineExposure).
 * @property orientation EXIF orientation (1 = upright, 6 = rotate 90° clockwise, 3 = 180°, 8 = 270°).
 */
class DngColour(
    val cfa: IntArray = RGGB,
    val asShotNeutral: DoubleArray? = null,
    val colorMatrix1: DoubleArray? = null,
    val colorMatrix2: DoubleArray? = null,
    val forwardMatrix1: DoubleArray? = null,
    val forwardMatrix2: DoubleArray? = null,
    val illuminant1: Int = 0,
    val illuminant2: Int = 0,
    val baselineExposure: Double = 0.0,
    val orientation: Int = 1,
) {
    companion object {
        val RGGB: IntArray = intArrayOf(0, 1, 1, 2)

        /** Correlated colour temperature (K) of an EXIF LightSource code; null when it has none. */
        fun temperatureOf(illuminant: Int): Double? = when (illuminant) {
            17, 3 -> 2856.0 // Standard light A, tungsten
            18 -> 4874.0 // Standard light B
            19 -> 6774.0 // Standard light C
            20 -> 5503.0 // D55
            21 -> 6504.0 // D65
            22 -> 7504.0 // D75
            23 -> 5003.0 // D50
            24 -> 3200.0 // ISO studio tungsten
            1, 4, 9 -> 5500.0 // daylight, flash, fine weather
            10 -> 6500.0 // cloudy
            11 -> 7500.0 // shade
            2, 14 -> 4150.0 // fluorescent, cool white fluorescent
            12 -> 6430.0 // daylight fluorescent
            13 -> 5000.0 // day white fluorescent
            15 -> 3450.0 // white fluorescent
            16 -> 2940.0 // warm white fluorescent
            else -> null
        }
    }
}
