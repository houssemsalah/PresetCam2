package com.presetcam.domain.capture

/**
 * Focus first: before a photo, wait for autofocus to lock when the lens is still searching, so
 * a quick press does not save a soft frame. The wait is capped ([MAX_WAIT_MS]) so the shutter
 * never feels stuck; a scene the lens can't lock on (a blank wall, a dark room) still gets its
 * photo after the cap.
 *
 * AF states are CaptureResult.CONTROL_AF_STATE values, kept as plain ints so this stays testable
 * on the JVM.
 */
object FocusFirst {
    const val AF_INACTIVE = 0
    const val AF_PASSIVE_SCAN = 1
    const val AF_PASSIVE_FOCUSED = 2
    const val AF_ACTIVE_SCAN = 3
    const val AF_FOCUSED_LOCKED = 4
    const val AF_NOT_FOCUSED_LOCKED = 5
    const val AF_PASSIVE_UNFOCUSED = 6

    /** Longest the shutter waits for focus. Phones lock in 150–600 ms in normal light. */
    const val MAX_WAIT_MS = 1_000L

    /**
     * True when the photo should wait for a focus lock: the option is on, focus is automatic, the
     * lens has autofocus, and the last frame does not say the subject is already sharp.
     * An unknown state (no frame yet) waits, since nothing says the lens is ready.
     */
    fun needsFocus(enabled: Boolean, afState: Int?, manualFocus: Boolean, hasAutofocus: Boolean): Boolean {
        if (!enabled || manualFocus || !hasAutofocus) return false
        return when (afState) {
            AF_PASSIVE_FOCUSED, AF_FOCUSED_LOCKED -> false
            else -> true
        }
    }

    /** True when the state says the lens is sharp, so a running wait can end early. */
    fun isSharp(afState: Int?): Boolean = afState == AF_PASSIVE_FOCUSED || afState == AF_FOCUSED_LOCKED
}
