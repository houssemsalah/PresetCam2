package com.presetcam.domain

/**
 * Burst frames the camera was asked for and has not answered yet. A rebind waits for them, since
 * unbinding aborts every queued request (Dec 25 phone run: "Burst frame failed (code 3) Camera is
 * closed"). A frame whose answer never comes, because the camera was closed under it, would
 * otherwise keep the count up for good and make every later restart wait the full timeout
 * (second review of 1.23.26). So [reset] forgets every frame asked for so far, after a timeout or
 * an unbind, and a late answer from one of those frames no longer counts.
 */
class InFlightFrames {
    private var generation = 0
    private var count = 0

    /** One frame asked for: call [answer] when the camera answers it, success or failure. */
    inner class Frame internal constructor(private val asked: Int) {
        private var answered = false

        fun answer() = synchronized(this@InFlightFrames) {
            if (answered) return
            answered = true
            if (asked == generation && count > 0) count -= 1
        }
    }

    fun begin(): Frame = synchronized(this) {
        count += 1
        Frame(generation)
    }

    val inFlight: Int get() = synchronized(this) { count }

    /** Forgets every frame asked for so far; returns how many had not answered. */
    fun reset(): Int = synchronized(this) {
        val dropped = count
        count = 0
        generation += 1
        dropped
    }
}
