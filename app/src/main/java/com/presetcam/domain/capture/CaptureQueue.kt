package com.presetcam.domain.capture

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore

/**
 * Lets the shutter go as soon as a photo's frames are in hand, while the photo finishes (merge,
 * look, retouch, tags) in the background on [scope]. At most [maxPending] photos finish at once;
 * a press beyond that waits for one to be done, so memory stays bounded.
 *
 * The work keeps running when the caller that submitted it is cancelled (a burst released
 * mid-shot): its frames are already captured, so the photo is still saved.
 */
class CaptureQueue(private val scope: CoroutineScope, private val maxPending: Int = MAX_PENDING) {
    init {
        require(maxPending > 0) { "At least one photo must be able to finish" }
    }

    private val slots = Semaphore(maxPending)
    private val _pending = MutableStateFlow(0)

    /** Photos captured and still finishing. */
    val pending: StateFlow<Int> = _pending.asStateFlow()

    /**
     * Runs [work] in the background and returns once it calls its `captured` signal (true: the
     * camera is free for the next photo) or ends without calling it (false: nothing was captured).
     * [done] receives the finished result.
     */
    suspend fun <T> submit(work: suspend (captured: () -> Unit) -> T, done: suspend (T) -> Unit = {}): Boolean {
        slots.acquire()
        val captured = CompletableDeferred<Boolean>()
        _pending.update { it + 1 }
        try {
            scope.launch {
                try {
                    val result = work { captured.complete(true) }
                    captured.complete(false)
                    done(result)
                } finally {
                    captured.complete(false)
                    _pending.update { it - 1 }
                    slots.release()
                }
            }
        } catch (e: Throwable) {
            // The scope refused the work (already cancelled): give the slot back.
            _pending.update { it - 1 }
            slots.release()
            throw e
        }
        return captured.await()
    }

    companion object {
        /** Up to three photos finish behind the shutter; each holds only its frames until it merges. */
        const val MAX_PENDING: Int = 3
    }
}
