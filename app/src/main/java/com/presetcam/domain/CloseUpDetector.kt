package com.presetcam.domain

/**
 * Focus enhancer decision, fed one capture result at a time. Pure so the thresholds can be
 * unit tested; the AF state values are Camera2's CONTROL_AF_STATE constants.
 *
 * Enter close-up when the active lens sits at its closest focus distance: each such frame adds to a
 * score (more while autofocus has not reached focus, less while it claims focus there anyway, which
 * a lens pinned at its limit can do), each frame away from the limit drains it, and close-up starts
 * at [enterFrames] unfocused frames' worth. A strict run of unfocused frames never completed at 6 cm
 * on the S25 Ultra (C18): autofocus hunts between scan and "focused" at its closest distance, and
 * every focused frame restarted the count. Leave when the close-up lens reports a subject comfortably
 * beyond the normal lens's limit for [exitFrames] frames in a row.
 */
class CloseUpDetector(private val enterFrames: Int = 20, private val exitFrames: Int = 30) {
    private var exitStreak: Int = 0

    /** Evidence for entering close-up, 0..[enterScore]. Exposed for the diagnostics log. */
    var score: Int = 0
        private set

    private val enterScore: Int get() = enterFrames * UNFOCUSED_POINTS

    /**
     * @param focusDiopters LENS_FOCUS_DISTANCE of the frame.
     * @param activeMinFocus minimum focus distance of the lens producing the frame.
     * @param normalMinFocus minimum focus distance of the lens the preset asked for.
     * @return the new close-up state when it should change, otherwise null.
     */
    fun update(afState: Int?, focusDiopters: Float?, activeMinFocus: Float, normalMinFocus: Float, closeUpActive: Boolean): Boolean? {
        if (afState == null || focusDiopters == null || activeMinFocus <= 0f) {
            score = 0
            exitStreak = 0
            return null
        }
        if (!closeUpActive) {
            exitStreak = 0
            val pinned = focusDiopters >= activeMinFocus * NEAR_LIMIT
            score = when {
                pinned && afState !in FOCUSED_STATES -> score + UNFOCUSED_POINTS
                pinned -> score + FOCUSED_AT_LIMIT_POINTS
                else -> maxOf(0, score - DRAIN_POINTS)
            }
            if (score < enterScore) return null
            score = 0
            return true
        }
        score = 0
        val farEnough = afState in FOCUSED_STATES && focusDiopters <= normalMinFocus * FAR_ENOUGH
        exitStreak = if (farEnough) exitStreak + 1 else 0
        if (exitStreak < exitFrames) return null
        exitStreak = 0
        return false
    }

    fun reset() {
        score = 0
        exitStreak = 0
    }

    companion object {
        const val AF_PASSIVE_FOCUSED: Int = 2
        const val AF_FOCUSED_LOCKED: Int = 4
        private val FOCUSED_STATES: Set<Int> = setOf(AF_PASSIVE_FOCUSED, AF_FOCUSED_LOCKED)
        private const val NEAR_LIMIT: Float = 0.95f
        private const val FAR_ENOUGH: Float = 0.6f
        private const val UNFOCUSED_POINTS: Int = 2
        private const val FOCUSED_AT_LIMIT_POINTS: Int = 1
        private const val DRAIN_POINTS: Int = 4
    }
}
