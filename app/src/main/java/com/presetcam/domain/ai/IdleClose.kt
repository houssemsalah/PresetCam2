package com.presetcam.domain.ai

/**
 * When to close AI models nobody is using. A run [begin]s and [end]s; once nothing has run for
 * [idleMs] since the last run ended, [check] says to close. Confined to one thread (the AI thread).
 *
 * Second review of 1.23.26: the first version stamped the start of a run, so a run longer than the
 * idle time had its models closed the moment it finished, and every run queued its own delayed
 * check. Now the idle time counts from the end of the last run, and at most one check waits.
 */
class IdleClose(private val idleMs: Long, private val now: () -> Long) {
    private var running = 0
    private var lastEnd = 0L
    private var pending = false

    fun begin() {
        running += 1
    }

    /** Ends a run. True when the caller must schedule a [check] in [idleMs] (none is waiting yet). */
    fun end(): Boolean {
        running = maxOf(0, running - 1)
        lastEnd = now()
        if (pending) return false
        pending = true
        return true
    }

    /**
     * Run by the scheduled check: [CLOSE] to close the models now, [NOTHING] when a run is going (its
     * end schedules the next check), or the milliseconds until the next check.
     */
    fun check(): Long {
        pending = false
        if (running > 0) return NOTHING
        val left = lastEnd + idleMs - now()
        if (left > 0) {
            pending = true
            return left
        }
        return CLOSE
    }

    companion object {
        const val CLOSE: Long = 0L
        const val NOTHING: Long = -1L
    }
}
