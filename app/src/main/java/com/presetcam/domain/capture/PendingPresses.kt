package com.presetcam.domain.capture

/**
 * Shutter presses made while a photo is still being taken. The stock cameras take each one in turn
 * instead of ignoring it; this keeps up to [max] of them, so a run of quick taps gives a photo per
 * tap without the presses piling up without end. Main thread only.
 */
class PendingPresses(private val max: Int = MAX) {
    init {
        require(max > 0) { "At least one press must be kept" }
    }

    var count: Int = 0
        private set

    /** Keeps a press for later; false when [max] are already waiting (that press is dropped). */
    fun add(): Boolean {
        if (count >= max) return false
        count++
        return true
    }

    /** Takes one waiting press; false when none waits. */
    fun take(): Boolean {
        if (count == 0) return false
        count--
        return true
    }

    fun clear() {
        count = 0
    }

    companion object {
        /** Ten quick taps, the run the shutter test makes, all become photos. */
        const val MAX: Int = 10
    }
}
