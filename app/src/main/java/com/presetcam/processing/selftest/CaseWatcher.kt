package com.presetcam.processing.selftest

import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import com.presetcam.diagnostics.DiagLevel
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.selftest.CaseWatch
import com.presetcam.domain.selftest.TestCase
import com.presetcam.domain.selftest.WatchReport
import java.util.Collections

/**
 * Watches the app while each self-test case runs: Java and native memory before and after, the
 * screen's frames (how many, how many were dropped, the longest), and every warning, error or
 * crash the app logged during the case. The numbers go into the case's measured values and the
 * log lines into its remarks.
 */
class CaseWatcher(private val context: android.content.Context, private val diagnostics: DiagnosticsLog) : CaseWatch {
    private val battery = context.getSystemService(android.os.BatteryManager::class.java)
    private var chargeStart = Long.MIN_VALUE
    private val main = Handler(Looper.getMainLooper())
    private val lines: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val stages: MutableList<String> = Collections.synchronizedList(mutableListOf())
    // One app-wide log: errors are sorted by case, so work a case left running is not blamed on the next.
    private val blame = com.presetcam.domain.selftest.ErrorBlame(com.presetcam.domain.selftest.ErrorBlame.SETTLE_MS, MAX_LINES) { System.currentTimeMillis() }

    /** An info line that times a capture or processing stage, such as "RAW HDR: 8 frames merged in 21409 ms". */
    private fun isStage(line: String): Boolean =
        STAGE_TIME.containsMatchIn(line) && STAGE_WORDS.any { line.contains(it, ignoreCase = true) }

    @Volatile private var counting = false
    @Volatile private var frames = 0
    @Volatile private var dropped = 0
    @Volatile private var worstNs = 0L
    @Volatile private var lastNs = 0L
    private var heapStart = 0L
    private var nativeStart = 0L
    private var crashesStart = 0

    private val callback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!counting) return
            if (lastNs != 0L) {
                val gap = frameTimeNanos - lastNs
                if (gap > worstNs) worstNs = gap
                // A frame is 16.7 ms at 60 Hz; anything past 1.5 frames counts the frames it skipped.
                val missed = ((gap - FRAME_NS / 2) / FRAME_NS).toInt()
                if (missed > 0) dropped += missed
            }
            lastNs = frameTimeNanos
            frames++
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun begin(case: TestCase) {
        lines.clear()
        val rt = Runtime.getRuntime()
        heapStart = rt.totalMemory() - rt.freeMemory()
        nativeStart = Debug.getNativeHeapAllocatedSize()
        crashesStart = diagnostics.counts.value.crashes
        chargeStart = charge()
        stages.clear()
        blame.begin(case.id)
        // The listener stays on between cases, so an error from work still finishing is still seen.
        diagnostics.listener = { level, line ->
            if (level == DiagLevel.ERROR) blame.error(line)
            if (!counting) {
                // Between cases: only the error sorting above.
            } else if (level != DiagLevel.INFO) {
                if (lines.size < MAX_LINES) lines += "${level.name.lowercase()}: $line"
            } else if (stages.size < MAX_STAGES && isStage(line)) {
                stages += line
            }
        }
        frames = 0
        dropped = 0
        worstNs = 0L
        lastNs = 0L
        counting = true
        main.post { Choreographer.getInstance().postFrameCallback(callback) }
    }

    override fun end(case: TestCase): WatchReport {
        counting = false
        main.post { Choreographer.getInstance().removeFrameCallback(callback) }
        val sorted = blame.end(case.exec in com.presetcam.domain.selftest.ErrorBlame.LEAVES_WORK)
        val rt = Runtime.getRuntime()
        val heap = rt.totalMemory() - rt.freeMemory()
        val native = Debug.getNativeHeapAllocatedSize()
        val metrics = linkedMapOf(
            "memory_java_mb" to heap / MB,
            "memory_java_change_mb" to (heap - heapStart) / MB,
            "memory_native_mb" to native / MB,
            "memory_native_change_mb" to (native - nativeStart) / MB,
            "screen_frames" to frames.toDouble(),
            "screen_dropped_frames" to dropped.toDouble(),
            "screen_longest_frame_ms" to worstNs / 1_000_000.0,
        )
        // The battery's charge counter, in µAh; used only when the phone is not charging.
        val now = charge()
        if (chargeStart != Long.MIN_VALUE && now != Long.MIN_VALUE && chargeStart >= now && battery?.isCharging == false) {
            metrics["battery_used_mah"] = (chargeStart - now) / 1000.0
        }
        val crashes = diagnostics.counts.value.crashes - crashesStart
        val remarks = buildList {
            if (crashes > 0) add("The app recorded $crashes crash${if (crashes == 1) "" else "es"} during this case")
            synchronized(lines) { lines.forEach { add("App log, $it") } }
            // Where the time went: the camera pipeline's own stage timings (merge, develop, save).
            synchronized(stages) { stages.forEach { add("Stage, $it") } }
        }
        return WatchReport(metrics, remarks, sorted.own, crashes, sorted.carried, sorted.carriedFrom)
    }

    private fun charge(): Long = runCatching {
        battery?.getLongProperty(android.os.BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)?.takeIf { it > 0L && it != Long.MIN_VALUE }
    }.getOrNull() ?: Long.MIN_VALUE

    private companion object {
        const val FRAME_NS = 16_666_667L
        const val MAX_LINES = 8
        const val MAX_STAGES = 6
        val STAGE_TIME = Regex("""\d+ ms""")
        val STAGE_WORDS = listOf("merge", "fused", "develop", "frames", "super-resolution", "finished", "saved", "align", "splat", "timings")
        const val MB = 1_000_000.0
    }
}
