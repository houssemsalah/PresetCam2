package com.presetcam.processing

import android.os.Debug
import com.presetcam.domain.image.MemoryBudget
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Measures the peak memory of one job (a merge, a retouch): samples the Java heap in use and the
 * native heap every [periodMs] while running, so the timing log line says what the job really
 * needed (F09 must be measured, not inferred). Cheap: two counters read a few times a second.
 */
class HeapMonitor private constructor(private val periodMs: Long) : AutoCloseable {
    private val javaPeak = AtomicLong(0)
    private val nativePeak = AtomicLong(0)
    private val task: ScheduledFuture<*> = scheduler.scheduleAtFixedRate({ sample() }, 0, periodMs, TimeUnit.MILLISECONDS)

    private fun sample() {
        val rt = Runtime.getRuntime()
        javaPeak.accumulateAndGet(rt.totalMemory() - rt.freeMemory()) { a, b -> maxOf(a, b) }
        nativePeak.accumulateAndGet(Debug.getNativeHeapAllocatedSize()) { a, b -> maxOf(a, b) }
    }

    /** Stops sampling (takes one last sample). */
    override fun close() {
        task.cancel(false)
        sample()
    }

    /** "peak heap 312 MB of 512 MB, native 140 MB", for a timing line. */
    fun summary(): String {
        sample()
        return "peak heap ${MemoryBudget.mb(javaPeak.get())} MB of ${MemoryBudget.mb(Runtime.getRuntime().maxMemory())} MB, " +
            "native ${MemoryBudget.mb(nativePeak.get())} MB"
    }

    companion object {
        private const val DEFAULT_PERIOD_MS = 100L

        private val scheduler = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "heap-monitor").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
        }

        fun start(periodMs: Long = DEFAULT_PERIOD_MS): HeapMonitor = HeapMonitor(periodMs)
    }
}
