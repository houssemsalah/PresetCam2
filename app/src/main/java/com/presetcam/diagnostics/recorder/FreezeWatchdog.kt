package com.presetcam.diagnostics.recorder

/** The main thread as the watchdog sees it. */
interface MainThreadProbe {
    /** Runs [r] on the main thread when it is free. */
    fun post(r: Runnable)

    /** The main thread's stack right now. */
    fun stack(): Array<StackTraceElement>
}

/** What the watchdog reports. */
interface FreezeSink {
    /** A stall shorter than a freeze, counted only. */
    fun stall(ms: Long)

    /** A freeze, while it goes on ([ended] false; at 2 s, 5 s and 10 s) and once it ends. */
    fun freeze(f: FreezeWatchdog.Freeze, ended: Boolean)
}

/**
 * Main-thread watchdog (docs/design/crash-reporting.md, 6). [step] is called every [tickMs] from
 * its own thread: it posts a tick to the main thread and, while the tick has not run, measures how
 * long the main thread has been blocked on [uptime] (deep sleep does not count). From [freezeMs]
 * on, each step samples the main thread's stack; when the tick runs, the freeze is reported with
 * its length and samples. Plain Kotlin with no Android class, so it runs in JVM tests on a fake
 * clock.
 */
class FreezeWatchdog(
    private val main: MainThreadProbe,
    private val uptime: () -> Long,
    private val sink: FreezeSink,
    val tickMs: Long = 500,
    private val freezeMs: Long = 2_000,
    private val maxSamples: Int = 20,
    private val reportAtMs: List<Long> = listOf(2_000, 5_000, 10_000),
) {
    class Freeze(val number: Int, val startUptimeMs: Long) {
        var lengthMs: Long = 0
            internal set
        val samples: MutableList<List<StackTraceElement>> = mutableListOf()

        /** Each distinct stack (top 12 frames) with how many samples saw it, most first. */
        fun hotStacks(): List<Pair<List<StackTraceElement>, Int>> =
            samples.groupingBy { it.take(12) }.eachCount().entries.sortedByDescending { it.value }.map { it.key to it.value }

        /** The frame most samples were in: the top of the most common stack. */
        fun hottestFrame(): StackTraceElement? = hotStacks().firstOrNull()?.first?.firstOrNull()

        fun text(): String = buildString {
            appendLine(String.format(java.util.Locale.US, "Main thread blocked for %.1f s (%d stack samples, every 0.5 s)", lengthMs / 1000.0, samples.size))
            hottestFrame()?.let { appendLine("Hottest frame: $it") }
            hotStacks().forEach { (stack, count) ->
                appendLine()
                appendLine("$count of ${samples.size} samples:")
                stack.forEach { appendLine("\tat $it") }
            }
        }
    }

    @Volatile private var answeredAt: Long = 0
    private var postedAt: Long = -1
    private var current: Freeze? = null
    private var reported = 0
    private var count = 0

    /** One check; returns how long the main thread has been blocked (0 when it answered). */
    fun step(): Long {
        val now = uptime()
        if (postedAt < 0) {
            post(now)
            return 0
        }
        val answered = answeredAt
        if (answered >= postedAt) {
            val lag = answered - postedAt
            val f = current
            if (f != null) {
                f.lengthMs = lag
                sink.freeze(f, ended = true)
                current = null
            } else if (lag >= tickMs) {
                sink.stall(lag)
            }
            post(now)
            return 0
        }
        val blocked = now - postedAt
        if (blocked >= freezeMs) {
            val f = current ?: Freeze(++count, postedAt).also {
                current = it
                reported = 0
            }
            f.lengthMs = blocked
            if (f.samples.size < maxSamples) f.samples += main.stack().toList()
            while (reported < reportAtMs.size && blocked >= reportAtMs[reported]) {
                reported++
                sink.freeze(f, ended = false)
            }
        }
        return blocked
    }

    private fun post(now: Long) {
        postedAt = now
        main.post { answeredAt = uptime() }
    }
}
