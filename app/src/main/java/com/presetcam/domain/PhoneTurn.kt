package com.presetcam.domain

/**
 * Which way up the phone is held, from its gravity sensor, for saving photos the right way up.
 * The screen is locked to portrait (like the stock camera), so this decides each photo's rotation.
 */
object PhoneTurn {
    /**
     * The quarter the phone is turned to, in degrees clockwise (0, 90, 180, 270), from an
     * OrientationEventListener angle; within [hysteresis] of a boundary the [previous] quarter holds.
     */
    fun quarter(orientation: Int, previous: Int, hysteresis: Int = HYSTERESIS): Int {
        if (orientation < 0) return previous
        val nearest = ((orientation + 45) / 90 % 4) * 90
        val distance = minOf(Math.floorMod(orientation - nearest, 360), Math.floorMod(nearest - orientation, 360))
        return if (nearest != previous && distance > 45 - hysteresis) previous else nearest
    }

    /**
     * The quarter from the gravity sensor ([x], [y], [z] in the phone's axes, m/s²). Pointed at the
     * floor or a table the screen's own tilt is mostly noise, and the old listener turned photos
     * sideways there: under [FLAT_HOLD] degrees from flat the last quarter held upright is kept,
     * and up to [STEEP] degrees the quarter needs a wider margin to change.
     */
    fun quarterFromGravity(x: Float, y: Float, z: Float, previous: Int): Int {
        val side = kotlin.math.sqrt(x * x + y * y)
        if (side < MIN_GRAVITY) return previous
        val tilt = Math.toDegrees(kotlin.math.atan2(side.toDouble(), kotlin.math.abs(z).toDouble()))
        if (tilt < FLAT_HOLD) return previous
        // OrientationEventListener's angle: 0 upright, 90 turned clockwise (top to the right).
        val angle = Math.toDegrees(kotlin.math.atan2(y.toDouble(), -x.toDouble()))
        val orientation = Math.floorMod(90 - Math.round(angle).toInt(), 360)
        return quarter(orientation, previous, if (tilt < STEEP) WIDE_HYSTERESIS else HYSTERESIS)
    }

    /** Degrees either side of a 45° boundary before the quarter changes, so it does not flicker. */
    const val HYSTERESIS = 10

    /** Margin while the phone leans far toward flat, where a small twist swings the angle a lot. */
    const val WIDE_HYSTERESIS = 25

    /** Degrees from flat under which the quarter never changes (pointing at the floor or a table). */
    const val FLAT_HOLD = 35.0

    /** Degrees from flat under which the wider margin applies. */
    const val STEEP = 60.0

    /** Gravity across the screen (m/s²) under which the reading says nothing. */
    const val MIN_GRAVITY = 1.0f
}
