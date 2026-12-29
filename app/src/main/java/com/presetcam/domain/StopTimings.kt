package com.presetcam.domain

/**
 * How long each stop of the app's window took, measured inside the app: from just before the
 * activity starts stopping to just after it has stopped (window stopped, onStop run). It includes
 * the wait for the window's last frame (nSetStopped), which is what got long while viewfinder
 * copies were still being drawn (supervisor L10, Dec 29). The newest [KEEP] stops are kept.
 */
object StopTimings {
    const val KEEP: Int = 20

    private val lock = Any()
    private val times = ArrayDeque<Long>()

    /** Records one stop of [ms] milliseconds. */
    fun record(ms: Long) {
        synchronized(lock) {
            times.addLast(ms)
            while (times.size > KEEP) times.removeFirst()
        }
    }

    /** The stops kept, oldest first. */
    fun all(): List<Long> = synchronized(lock) { times.toList() }

    /** The slowest stop kept, or null before the first. */
    fun worst(): Long? = synchronized(lock) { times.maxOrNull() }

    fun clear() {
        synchronized(lock) { times.clear() }
    }
}
