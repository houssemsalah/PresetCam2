package com.presetcam.domain

/**
 * Focus enhancer decision, fed one capture result at a time. Pure so the thresholds can be
 * unit tested; the AF state values are Camera2's CONTROL_AF_STATE constants.
 *
 * Enter close-up when the active lens sits at its minimum focus distance without reaching
 * focus for [enterFrames] frames in a row. Leave when the close-up lens reports a subject
 * comfortably beyond the normal lens's limit for [exitFrames] frames.
 */
class CloseUpDetector(private val enterFrames: Int = 20, private val exitFrames: Int = 30) {
    private var streak: Int = 0

    /**
     * @param focusDiopters LENS_FOCUS_DISTANCE of the frame.
     * @param activeMinFocus minimum focus distance of the lens producing the frame.
     * @param normalMinFocus minimum focus distance of the lens the preset asked for.
     * @return the new close-up state when it should change, otherwise null.
     */
    fun update(afState: Int?, focusDiopters: Float?, activeMinFocus: Float, normalMinFocus: Float, closeUpActive: Boolean): Boolean? {
        if (afState == null || focusDiopters == null || activeMinFocus <= 0f) {
            streak = 0
            return null
        }
        val condition = if (!closeUpActive) {
            focusDiopters >= activeMinFocus * NEAR_LIMIT && afState !in FOCUSED_STATES
        } else {
            afState in FOCUSED_STATES && focusDiopters <= normalMinFocus * FAR_ENOUGH
        }
        streak = if (condition) streak + 1 else 0
        val needed = if (closeUpActive) exitFrames else enterFrames
        if (streak < needed) return null
        streak = 0
        return !closeUpActive
    }

    fun reset() {
        streak = 0
    }

    companion object {
        const val AF_PASSIVE_FOCUSED: Int = 2
        const val AF_FOCUSED_LOCKED: Int = 4
        private val FOCUSED_STATES: Set<Int> = setOf(AF_PASSIVE_FOCUSED, AF_FOCUSED_LOCKED)
        private const val NEAR_LIMIT: Float = 0.95f
        private const val FAR_ENOUGH: Float = 0.6f
    }
}
