package com.presetcam.domain

/**
 * When to end a recording because the phone is too hot (R-024). Android's camera service may
 * close the camera under heat; a recording cut off that way can end without its last seconds
 * and without a word. Stopping it ourselves saves the whole clip and says why, which is what
 * Samsung's camera does when it warns that it is closing (inferred from its warning text).
 *
 * Statuses are PowerManager.THERMAL_STATUS_*: CRITICAL (4) gives the phone [CRITICAL_GRACE_MS]
 * to cool before the stop, so a brief spike does not end a take; EMERGENCY (5) and SHUTDOWN (6),
 * when Android is already turning parts off, stop at once.
 */
object HeatStop {
    const val CRITICAL: Int = 4
    const val EMERGENCY: Int = 5
    const val CRITICAL_GRACE_MS: Long = 10_000L

    const val MESSAGE: String = "Recording stopped and saved: the phone is too hot. Let it cool down before recording again."

    /** How long to wait at [thermalStatus] before stopping, or null when there is no need to stop. */
    fun waitMs(thermalStatus: Int): Long? = when {
        thermalStatus >= EMERGENCY -> 0L
        thermalStatus >= CRITICAL -> CRITICAL_GRACE_MS
        else -> null
    }
}
