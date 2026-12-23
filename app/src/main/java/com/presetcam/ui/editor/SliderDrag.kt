package com.presetcam.ui.editor

/**
 * The value a develop slider takes for one step of a drag, kept apart from the gesture code so
 * it can be tested. A fast drag follows the finger, a slow one moves at [fineFactor] of its
 * travel, and a finger that reaches an end of the track reaches that end of the range.
 */
internal object SliderDrag {

    /**
     * The new value after the finger moved [dx] pixels to [x] (both along the track, [x] measured
     * from the track's left end, which is [width] pixels long).
     *
     * A fast drag that comes within [endPx] of an end, or any drag that goes past an end, takes
     * the value to that end. The second case also holds in fine mode, because a finger that is
     * already at the edge of the track can't travel any further to reach the end slowly.
     */
    fun step(
        value: Float,
        dx: Float,
        x: Float,
        width: Float,
        low: Float,
        high: Float,
        fine: Boolean,
        endPx: Float,
        fineFactor: Float,
    ): Float {
        val w = if (width > 1f) width else 1f
        val factor = if (fine) fineFactor else 1f
        var v = (value + dx / w * (high - low) * factor).coerceIn(low, high)
        val nearRight = if (fine) x >= w else x >= w - endPx
        val nearLeft = if (fine) x <= 0f else x <= endPx
        if (nearRight && dx > 0f) v = high
        if (nearLeft && dx < 0f) v = low
        return v
    }
}
