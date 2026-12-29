package com.presetcam.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * At most one job at a time, and its result is shared: a caller that arrives while a job runs
 * waits for that job instead of queueing one of its own.
 *
 * The viewfinder copies (PixelCopy) run on the window's render thread. When each timer asked for
 * its own, a dozen could stand in that thread's queue, and the window could not stop until it was
 * empty (4 to 5 s on the CI emulator, Dec 29). With this, the queue there is never longer than one.
 *
 * Each job is made at a size; a caller needing more than the running job's size waits for that job
 * to end and then starts a bigger one, so there is still only one at a time. Jobs run in [scope], so
 * a caller that is cancelled does not cancel a job others wait for. Call from one thread.
 */
class Coalescer<T>(private val scope: CoroutineScope) {
    private var running: Deferred<T>? = null
    private var runningSize: Int = 0

    /** Jobs started so far, for the tests and diagnostics. */
    var started: Int = 0
        private set

    /** The result of a job of at least [size], started with [job] only when none is running that will do. */
    suspend fun get(size: Int, job: suspend (Int) -> T): T {
        while (true) {
            val current = running
            if (current == null || current.isCompleted) break
            if (runningSize >= size) return current.await()
            // Too small for this caller: let it finish (others are waiting for it), then start one that fits.
            current.join()
        }
        val next = scope.async(start = CoroutineStart.LAZY) { job(size) }
        running = next
        runningSize = size
        started += 1
        next.start()
        return next.await()
    }
}
