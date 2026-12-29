package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchdogTest {
    /** A main thread that runs posted work only when it is not "blocked", on a fake clock. */
    private class FakeMain(val clock: LongArray) : MainThreadProbe {
        var blockedUntil = 0L
        var blockingFrame = StackTraceElement("com.presetcam.processing.StackMerger", "accumulate", "StackMerger.kt", 120)
        val queue = ArrayDeque<Runnable>()
        override fun post(r: Runnable) { queue += r }
        override fun stack(): Array<StackTraceElement> =
            if (clock[0] < blockedUntil) arrayOf(blockingFrame, StackTraceElement("android.os.Looper", "loop", "Looper.java", 300))
            else arrayOf(StackTraceElement("android.os.MessageQueue", "nativePollOnce", "MessageQueue.java", -2))
        fun run() { if (clock[0] >= blockedUntil) while (queue.isNotEmpty()) queue.removeFirst().run() }
    }

    private class Sink : FreezeSink {
        val stalls = mutableListOf<Long>()
        val ended = mutableListOf<FreezeWatchdog.Freeze>()
        var ongoing = 0
        override fun stall(ms: Long) { stalls += ms }
        override fun freeze(f: FreezeWatchdog.Freeze, ended: Boolean) { if (ended) this.ended += f else ongoing++ }
    }

    /** Advances the fake clock in 100 ms steps, running the main thread and the watchdog. */
    private fun run(ms: Long, clock: LongArray, main: FakeMain, dog: FreezeWatchdog) {
        var next = clock[0]
        val end = clock[0] + ms
        while (clock[0] < end) {
            clock[0] += 100
            main.run()
            if (clock[0] >= next) { dog.step(); next = clock[0] + dog.tickMs }
        }
    }

    @Test
    fun aBlockOf2point6SecondsIsOneFreezeWithTheBlockingFrameHottest() {
        val clock = longArrayOf(10_000)
        val main = FakeMain(clock)
        val sink = Sink()
        val dog = FreezeWatchdog(main, { clock[0] }, sink)
        run(2_000, clock, main, dog)
        main.blockedUntil = clock[0] + 2_600
        run(6_000, clock, main, dog)
        assertEquals(1, sink.ended.size)
        val f = sink.ended.single()
        assertTrue("length ${f.lengthMs}", f.lengthMs in 2_500..3_100)
        assertEquals("accumulate", f.hottestFrame()?.methodName)
        assertEquals(1, sink.ongoing) // reported once at 2 s, not at 5 or 10
        assertTrue(f.text().contains("StackMerger.accumulate"))
    }

    @Test
    fun aStallUnderTwoSecondsIsOnlyCounted() {
        val clock = longArrayOf(0)
        val main = FakeMain(clock)
        val sink = Sink()
        val dog = FreezeWatchdog(main, { clock[0] }, sink)
        run(1_000, clock, main, dog)
        main.blockedUntil = clock[0] + 1_200
        run(4_000, clock, main, dog)
        assertTrue(sink.ended.isEmpty())
        assertEquals(1, sink.stalls.size)
        assertTrue("${sink.stalls}", sink.stalls.single() in 1_000..1_800)
    }

    @Test
    fun aLongFreezeIsReportedAt2And5And10Seconds() {
        val clock = longArrayOf(0)
        val main = FakeMain(clock)
        val sink = Sink()
        val dog = FreezeWatchdog(main, { clock[0] }, sink)
        run(1_000, clock, main, dog)
        main.blockedUntil = clock[0] + 12_000
        run(15_000, clock, main, dog)
        assertEquals(3, sink.ongoing)
        assertEquals(1, sink.ended.size)
        assertEquals(20, sink.ended.single().samples.size)
    }

    @Test
    fun timeAsleepIsNotAFreeze() {
        // Uptime stops in deep sleep: the clock does not move, so nothing is blocked.
        val clock = longArrayOf(0)
        val main = FakeMain(clock)
        val sink = Sink()
        val dog = FreezeWatchdog(main, { clock[0] }, sink)
        run(3_000, clock, main, dog)
        repeat(50) { dog.step() } // the watchdog thread wakes many times at the same uptime
        run(3_000, clock, main, dog)
        assertTrue(sink.ended.isEmpty() && sink.stalls.isEmpty())
    }
}
