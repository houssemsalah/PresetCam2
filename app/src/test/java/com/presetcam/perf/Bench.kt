package com.presetcam.perf

import java.io.File
import java.util.Locale

/**
 * A small timing harness for the JVM benchmarks (docs/design/ci-benchmarks.md).
 *
 * GitHub's runners are shared machines whose speed changes from run to run, so each timed run is
 * paired with a run of a fixed calibration workload right before it, and the result that is
 * compared from build to build is the median of (benchmark time / calibration time). A runner that
 * is 20 % slower makes both 20 % slower and leaves the ratio where it was; a slower merge moves only
 * the numerator. The raw milliseconds are written too, for reading, never for comparing.
 */
internal object Bench {
    const val WARM_UP = 3
    const val RUNS = 9

    /**
     * Raise when [calibrate] changes: results are compared only with earlier builds measured the
     * same way (each measure's own version is raised when its input changes).
     */
    const val CALIBRATION_VERSION = 3

    class Measure(val name: String, val version: Int, val ratios: DoubleArray, val millis: DoubleArray) {
        val median: Double get() = median(ratios)
        val medianMs: Double get() = median(millis)

        /** Interquartile range over the median: how much this measure wobbles on this machine. */
        val spread: Double get() {
            val s = ratios.sorted()
            val q1 = s[s.size / 4]
            val q3 = s[(s.size * 3) / 4]
            return (q3 - q1) / median
        }
    }

    /**
     * Runs [setup] once per run (not timed), then [work] on what it returned, [WARM_UP] times
     * untimed and [RUNS] times timed, each timed run right after a calibration run.
     */
    fun <T> measure(name: String, version: Int = 1, setup: () -> T, work: (T) -> Unit): Measure {
        repeat(WARM_UP) {
            calibrate()
            work(setup())
        }
        val ratios = DoubleArray(RUNS)
        val millis = DoubleArray(RUNS)
        for (i in 0 until RUNS) {
            val input = setup()
            settle()
            val calibration = calibrate()
            val start = System.nanoTime()
            work(input)
            val ms = (System.nanoTime() - start) / 1e6
            millis[i] = ms
            ratios[i] = ms / calibration
        }
        return Measure(name, version, ratios, millis).also { write(it) }
    }

    /**
     * A fixed mix of float maths and array traffic, like the image code it stands for, taking
     * about 50 ms on a GitHub runner core. Returns its time in milliseconds.
     */
    fun calibrate(): Double {
        val n = 1 shl 20
        val a = FloatArray(n) { (it % 251) / 251f }
        val b = FloatArray(n)
        val start = System.nanoTime()
        var acc = 0f
        for (pass in 0 until 48) {
            for (i in 1 until n - 1) {
                val v = a[i - 1] * 0.25f + a[i] * 0.5f + a[i + 1] * 0.25f
                b[i] = v * v + pass * 1e-3f
            }
            for (i in 0 until n) a[i] = b[(i * 7919) and (n - 1)]
            acc += a[(pass * 31) and (n - 1)]
        }
        val ms = (System.nanoTime() - start) / 1e6
        sink = acc
        return ms
    }

    @Volatile private var sink: Float = 0f

    /**
     * Collects the garbage of the setup and the run before, outside the timing: the retouch and
     * merge benchmarks allocate hundreds of MB, and a collection landing inside one timed run but
     * not the next made the first runs' spread 47 %.
     */
    private fun settle() {
        System.gc()
        Thread.sleep(SETTLE_MS)
    }

    private const val SETTLE_MS = 100L

    /** Keeps a result alive so the JIT cannot drop the work that made it. */
    fun consume(value: Int) {
        sink += value.toFloat()
    }

    private fun write(m: Measure) {
        val dir = System.getProperty("presetcam.perfOut")?.takeIf { it.isNotBlank() } ?: return
        val file = File(dir, "jvm.${m.name}.json")
        file.parentFile?.mkdirs()
        fun list(values: DoubleArray) = values.joinToString(",") { String.format(Locale.US, "%.5f", it) }
        file.writeText(
            String.format(
                Locale.US,
                "{\"name\":\"jvm.%s\",\"version\":\"c%d.v%d\",\"unit\":\"ratio\",\"median\":%.5f,\"spread\":%.5f,\"median_ms\":%.2f,\"ratios\":[%s],\"ms\":[%s]}\n",
                m.name, CALIBRATION_VERSION, m.version, m.median, m.spread, m.medianMs, list(m.ratios), list(m.millis),
            ),
        )
        println(String.format(Locale.US, "PERF jvm.%s median %.3f (%.1f ms), spread %.1f %%", m.name, m.median, m.medianMs, m.spread * 100))
    }

    private fun median(values: DoubleArray): Double {
        val s = values.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }
}
