package com.presetcam.diagnostics.recorder

import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList

/** What the stall watch reports. */
interface StallSink {
    /** A preview gap with its stack samples; at most [StallWatch.maxRecords] per process. */
    fun previewStall(s: StallWatch.PreviewStall)

    /** Every preview gap, recorded or not, for the per-version counts. */
    fun previewGapCounted(ms: Long)

    /** A photo that took more than 3 times its budget. */
    fun slowCapture(c: StallWatch.SlowCapture)
}

/**
 * Preview and capture stalls (docs/design/crash-reporting.md, 6b). The camera's frames reach [frame]
 * (from the GPU filter's draw when it runs, else from the camera's per-frame result), and a gap of
 * [gapMs] or more while the camera is open and the app is in front is a preview stall, with stack
 * samples of the drawing thread and the main thread taken while it lasted. A photo is timed from
 * the shutter press to the saved file; one over 3 times its budget (1 s for one frame, 2.5 s for a
 * merge, not counting the exposure itself) is a slow capture, with the stage times and samples
 * of the app's busy threads after 3 s. [step] runs on the recorder's thread; the frame and capture
 * calls are a volatile write and, rarely, a queue offer, so the camera threads pay nothing. Plain
 * Kotlin with no Android class, so it runs in JVM tests on a fake clock.
 */
class StallWatch(
    private val uptime: () -> Long,
    private val sink: StallSink,
    /** The main thread's stack. */
    private val mainStack: () -> List<StackTraceElement>,
    /** Stacks of the app's own busy threads, by name (for a slow capture). */
    private val busyStacks: () -> Map<String, List<StackTraceElement>>,
    val gapMs: Long = 500,
    val maxRecords: Int = 20,
    private val sampleEveryMs: Long = 250,
    private val maxSamples: Int = 12,
) {
    class Sample(val atMs: Long, val stacks: Map<String, List<StackTraceElement>>)

    class PreviewStall(val startUptimeMs: Long, val lengthMs: Long, val source: String, val duringCapture: Boolean, val samples: List<Sample>) {
        fun text(): String = buildString {
            appendLine(
                String.format(
                    Locale.US, "No preview frame for %.2f s (frames from the %s)%s", lengthMs / 1000.0, source,
                    if (duringCapture) ", while a photo was being taken" else "",
                ),
            )
            appendSamples(samples, startUptimeMs)
        }
    }

    class SlowCapture(
        val kind: String,
        val frames: Int,
        val totalMs: Long,
        val framesMs: Long,
        val measuredMs: Long,
        val budgetMs: Long,
        val stages: String,
        val outcome: String,
        val startUptimeMs: Long,
        val samples: List<Sample>,
    ) {
        fun text(): String = buildString {
            appendLine(
                String.format(
                    Locale.US, "Photo %s (%d frame%s): %.1f s from the shutter press to %s; budget %.1f s, so over 3 times it",
                    kind, frames, if (frames == 1) "" else "s", totalMs / 1000.0, outcome, budgetMs / 1000.0,
                ),
            )
            appendLine(String.format(Locale.US, "Frames in after %.1f s; timed %.1f s against the budget", framesMs / 1000.0, measuredMs / 1000.0))
            appendLine("Stages: $stages")
            appendSamples(samples, startUptimeMs)
        }
    }

    private class Gap(val start: Long, val length: Long, val duringCapture: Boolean)

    @Volatile private var open = false
    @Volatile private var front = false
    @Volatile private var lastFrame = 0L
    @Volatile private var fromGpu = false
    @Volatile private var gpuThread: Thread? = null
    private val gaps = ConcurrentLinkedQueue<Gap>()
    private val captures = CopyOnWriteArrayList<Capture>()
    private var sampledGapStart = 0L
    private var gapSamples = mutableListOf<Sample>()
    private var lastGapSample = 0L
    private var recorded = 0

    fun previewOpened() {
        lastFrame = 0
        fromGpu = false
        gpuThread = null
        open = true
    }

    fun previewClosed() {
        open = false
        lastFrame = 0
    }

    fun foreground(inFront: Boolean) {
        front = inFront
        lastFrame = 0
    }

    /** One preview frame. [gpu] frames win once one has come: they are what the screen shows. */
    fun frame(gpu: Boolean) {
        if (gpu) {
            if (!fromGpu) {
                gpuThread = Thread.currentThread()
                fromGpu = true
                lastFrame = 0
            }
        } else if (fromGpu) {
            return
        }
        val now = uptime()
        val last = lastFrame
        lastFrame = now
        if (last == 0L || !open || !front) return
        val gap = now - last
        if (gap >= gapMs) gaps.offer(Gap(last, gap, captures.isNotEmpty()))
    }

    /** Called every tick on the recorder's thread. */
    fun step() {
        val now = uptime()
        val last = lastFrame
        if (open && front && last != 0L && now - last >= gapMs) {
            if (sampledGapStart != last) {
                sampledGapStart = last
                gapSamples = mutableListOf()
                lastGapSample = 0
            }
            if (gapSamples.size < maxSamples && now - lastGapSample >= sampleEveryMs) {
                lastGapSample = now
                val stacks = linkedMapOf("main" to mainStack())
                gpuThread?.let { t -> stacks["preview drawing (${t.name})"] = t.stackTrace.toList() }
                gapSamples += Sample(now, stacks)
            }
        }
        while (true) {
            val g = gaps.poll() ?: break
            sink.previewGapCounted(g.length)
            if (recorded >= maxRecords) continue
            recorded++
            val samples = if (sampledGapStart == g.start) gapSamples.toList() else emptyList()
            sink.previewStall(PreviewStall(g.start, g.length, if (fromGpu) "GPU filter" else "camera", g.duringCapture, samples))
        }
        captures.forEach { c ->
            if (now - c.start >= SAMPLE_CAPTURE_AFTER_MS && c.samples.size < maxSamples && now - c.lastSample >= SAMPLE_CAPTURE_EVERY_MS) {
                c.lastSample = now
                c.samples += Sample(now, busyStacks())
            }
        }
    }

    fun captureStarted(): Capture = Capture(uptime()).also { captures += it }

    inner class Capture internal constructor(val start: Long) {
        @Volatile private var framesAt = 0L
        @Volatile internal var lastSample = 0L
        internal val samples: MutableList<Sample> = CopyOnWriteArrayList()

        /** Every frame of the photo is in. */
        fun framesIn() {
            if (framesAt == 0L) framesAt = uptime()
        }

        /**
         * The photo is saved (or failed). [exposureMs] is the sensor's exposure summed over the
         * frames: the time the user asked the camera to spend, which is not timed. [stages] are its
         * stage times.
         */
        fun ended(kind: String, frames: Int, exposureMs: Long, stages: String, outcome: String) {
            if (!captures.remove(this)) return
            val end = uptime()
            val total = end - start
            val framesMs = (if (framesAt == 0L) end else framesAt) - start
            val measured = (total - exposureMs.coerceIn(0, framesMs)).coerceAtLeast(0)
            val budget = if (frames > 1) MERGE_BUDGET_MS else SINGLE_BUDGET_MS
            if (measured > SLOW_FACTOR * budget) {
                sink.slowCapture(SlowCapture(kind, frames, total, framesMs, measured, budget, stages, outcome, start, samples.toList()))
            }
        }
    }

    companion object {
        const val SINGLE_BUDGET_MS = 1_000L
        const val MERGE_BUDGET_MS = 2_500L
        const val SLOW_FACTOR = 3
        private const val SAMPLE_CAPTURE_AFTER_MS = 3_000L
        private const val SAMPLE_CAPTURE_EVERY_MS = 500L

        private fun StringBuilder.appendSamples(samples: List<Sample>, start: Long) {
            if (samples.isEmpty()) {
                appendLine("(it ended before a stack sample was taken)")
                return
            }
            samples.forEach { s ->
                appendLine()
                appendLine(String.format(Locale.US, "Sample at +%.2f s:", (s.atMs - start) / 1000.0))
                s.stacks.forEach { (name, frames) ->
                    appendLine("\"$name\"")
                    frames.take(STACK_FRAMES).forEach { appendLine("\tat $it") }
                }
            }
        }

        private const val STACK_FRAMES = 40
    }
}
