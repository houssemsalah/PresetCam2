package com.presetcam.domain.capture

/**
 * Decides which way a captured frame has to turn to stand upright. Some phones (seen on a Galaxy
 * S25 Ultra) report a rotation that does not match the pixels they hand over, so photos came out
 * sideways. The way the phone was held when the shutter fired is the truth: the upright photo is
 * portrait when the phone was held upright and landscape when it was held sideways.
 */
object UprightCheck {

    /**
     * The rotation (0, 90, 180 or 270, clockwise) to apply to stored pixels of [width] x [height].
     * [reported] is what the camera said, [expected] what the sensor and the phone's hold give
     * (null when unknown) and [heldUpright] whether the phone was held in portrait.
     */
    fun rotation(reported: Int, width: Int, height: Int, expected: Int?, heldUpright: Boolean): Int {
        val r = normal(reported)
        if (width <= 0 || height <= 0 || width == height) return r
        if (portraitAfter(width, height, r) == heldUpright) return r
        val e = expected?.let { normal(it) } ?: return r
        if (portraitAfter(width, height, e) == heldUpright) return e
        // Neither fits: the camera already turned the pixels and still reported the turn, so take
        // one quarter back off the report.
        return normal(r + 270)
    }

    /** True when [width] x [height] pixels turned by [degrees] stand taller than wide. */
    fun portraitAfter(width: Int, height: Int, degrees: Int): Boolean {
        val quarter = normal(degrees) % 180 != 0
        return if (quarter) width > height else height > width
    }

    fun normal(degrees: Int): Int = ((degrees % 360) + 360) % 360 / 90 * 90
}
