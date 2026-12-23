package com.presetcam.domain

/**
 * R-044: a long press locks exposure and focus while the finger is still down, as on an iPhone
 * (the AE/AF lock badge appears mid-press), not when it lifts. This says how long the press still
 * has to stay put before the lock, or that it doesn't qualify.
 */
object PressLock {
    /** Milliseconds left before the lock, 0 to lock now, or null when this press can't lock. */
    fun waitMs(elapsedMs: Long, holdMs: Long, movedPx: Float, slopPx: Float, pinched: Boolean, recording: Boolean, locked: Boolean): Long? {
        if (locked || pinched || recording || movedPx >= slopPx) return null
        return (holdMs - elapsedMs).coerceAtLeast(0L)
    }
}
