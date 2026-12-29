package com.presetcam.uitest

import android.Manifest
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.os.Debug
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.camera.LensFacing
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.processing.DevelopEngine
import com.presetcam.ui.CameraViewModel
import com.presetcam.ui.onboarding.FirstRunStore
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.regex.Pattern
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The device half of the speed benchmarks (docs/design/ci-benchmarks.md), run by CI's perf job on
 * the emulator against the "fast" APK (the build the phone runs: not debuggable). The emulator is
 * not the S25 Ultra, so these numbers are compared only with earlier builds measured the same way
 * (tools/perf/compare_perf.py), and the CI ceilings of tools/perf/budgets.json are checked on them.
 *
 * Measured, each as the median of several tries after an untimed warm-up:
 *  - plain photo (Daily preset): shutter press to the photo saved and the camera free again;
 *  - Smart photo (multi-frame merge): the same, plus the merge time the app reports;
 *  - an editor slider move: one develop of a 1440 x 1080 preview of a 12 MP photo;
 *  - Java heap peak, native heap growth from the first to the last sample, errors and crashes.
 * Cold start to live preview is timed by tools/perf/run-device-benchmarks.sh from outside the app.
 *
 * The script runs this class twice (instrumentation argument round = 1 or 2): the comparison
 * fails a measure only when both rounds are slower. Results: ui-gallery/perf/round<N>/device.*.json.
 * In the normal emulator suite (round absent) it runs once and writes round1.
 */
@RunWith(AndroidJUnit4::class)
class PerfBenchmarkTest {
    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val round: String = InstrumentationRegistry.getArguments().getString("round") ?: "1"
    private val out: File by lazy { File(Gallery.dir("perf"), "round$round").apply { mkdirs() } }
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Test
    fun captureEditAndMemory() {
        // Timings mean something only on the fast build the phone runs (tools/perf/run-device-benchmarks.sh):
        // a debuggable build runs image code several times slower. The full emulator suite, on the
        // debug build, lists this test as skipped.
        val debuggable = Gallery.target.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        assumeFalse("speed benchmarks run on the fast build only", debuggable)
        // The fast build shows the first-run tour; mark it seen as a person would have after day one.
        runBlocking { FirstRunStore(Gallery.target).markSeen() }
        val memory = MemorySampler().also { it.start() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        val problems = mutableListOf<String>()
        try {
            waitFor("camera ready", 60_000) { camera().uiState.value.cameraReady }
            pause(3000)
            if (camera().uiState.value.facing == LensFacing.FRONT) {
                click(By.desc("Switch to back camera"))
                waitFor("back camera", 30_000) { camera().uiState.value.facing == LensFacing.BACK && camera().uiState.value.cameraReady }
                pause(2500)
            }
            val countsBefore = camera().diagnosticsCounts.value
            memory.mark()

            select(PLAIN_PRESET)
            val plain = shots(PLAIN_TRIES)
            write("plain_shutter_to_saved_ms", "ms", plain.map { it.wallMs.toDouble() })

            select(SMART_PRESET)
            val smart = shots(SMART_TRIES)
            val labels = smart.map { it.label }.toSet()
            // The comparison is meaningless if the planner switched the merge off on this camera.
            if (labels.none { it.startsWith("SMART") }) problems += "Smart photo did not merge frames on this emulator (captures: $labels)"
            write("smart_shutter_to_saved_ms", "ms", smart.map { it.wallMs.toDouble() })
            smart.mapNotNull { it.mergeMs?.toDouble() }.takeIf { it.size == smart.size }?.let { write("smart_merge_ms", "ms", it) }
                ?: run { problems += "the app reported no merge time for some Smart photos" }

            // The editor works with the camera stopped, as in the app: the emulator's camera renders its
            // 3D scene on the same processor, and with it running the renders varied 15 to 23 %.
            // Home, as a person leaving the camera: the activity stops and the camera closes with it.
            // (ActivityScenario.moveToState(CREATED) could not stop it on the emulator: its empty
            // activity from the test APK never covered the app's task.)
            device.pressHome()
            waitFor("camera closed", 30_000) { scenario.state == Lifecycle.State.CREATED }
            pause(2000)
            write("slider_render_ms", "ms", sliderRenders())
            // Back as from the launcher icon: the same task comes to the front, no new activity. Started
            // from the shell, since Android does not let an app in the background start an activity.
            device.executeShellCommand(
                "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER " +
                    "-n ${Gallery.target.packageName}/${MainActivity::class.java.name}",
            )
            waitFor("camera ready again", 60_000) { scenario.state == Lifecycle.State.RESUMED && camera().uiState.value.cameraReady }

            memory.mark()
            val countsAfter = camera().diagnosticsCounts.value
            val faults = (countsAfter.errors - countsBefore.errors) + (countsAfter.crashes - countsBefore.crashes)
            write("errors_and_crashes", "count", listOf(faults.toDouble()))
            if (faults > 0) problems += "the app logged $faults error(s) or crash(es) during the benchmark"
        } finally {
            memory.stop()
            runCatching { scenario.close() }
        }
        write("java_heap_peak_mb", "MB", listOf(memory.javaPeakMb))
        write("native_growth_mb", "MB", listOf(memory.nativeGrowthMb), NATIVE_VERSION)
        write("native_peak_over_start_mb", "MB", listOf(memory.nativePeakOverStartMb), NATIVE_VERSION)
        assertTrue(problems.joinToString("; "), problems.isEmpty())
    }

    // ---------------------------------------------------------------- capture

    private class Shot(val wallMs: Long, val label: String, val mergeMs: Long?)

    /** One untimed warm-up shot, then [tries] timed ones: press to saved with the camera free again. */
    private fun shots(tries: Int): List<Shot> {
        shoot()
        return List(tries) { shoot() }
    }

    private fun shoot(): Shot {
        waitFor("camera ready to shoot", 60_000) { camera().uiState.value.cameraReady && !camera().uiState.value.busy }
        // The garbage of the shot before is collected now, not during this one's merge: Smart merges
        // took either about 2.0 or about 2.6 s on the same build, as a collection landed in them or not.
        Runtime.getRuntime().gc()
        pause(SETTLE_MS)
        val before = camera().uiState.value.lastCapture
        val started = SystemClock.elapsedRealtime()
        click(By.desc(Pattern.compile("Take photo.*")))
        // Merging modes run in software on the emulator: allow two minutes.
        waitFor("photo saved", 120_000) { camera().uiState.value.lastCapture != before && !camera().uiState.value.busy }
        val ms = SystemClock.elapsedRealtime() - started
        val perf = camera().perf.value
        return Shot(ms, perf.lastCaptureKind.orEmpty(), perf.mergeMs)
    }

    private fun select(presetId: String) {
        if (camera().uiState.value.selectedPresetId != presetId) {
            onMain { camera().selectPreset(presetId) }
            waitFor("$presetId selected", 15_000) { camera().uiState.value.selectedPresetId == presetId }
        }
        waitFor("camera ready with $presetId", 60_000) { camera().uiState.value.cameraReady }
        pause(3000)
    }

    // ---------------------------------------------------------------- editor

    /** Develop times of a 1440 x 1080 preview of a 12 MP photo, one per slider step, after warm-ups. */
    private fun sliderRenders(): List<Double> = runBlocking {
        val sample = Gallery.samples().maxByOrNull { it.bitmap.width * it.bitmap.height } ?: error("No sample photo")
        val preview = Bitmap.createScaledBitmap(sample.bitmap, PREVIEW_W, PREVIEW_H, true)
        val engine = DevelopEngine(DiagnosticsLog(Gallery.target)).also { it.start() }
        try {
            val analysis = engine.analyse(preview)
            val base = DevelopSettings.DEFAULT
                .with(DevelopParam.HIGHLIGHTS, -40f).with(DevelopParam.SHADOWS, 30f).with(DevelopParam.CLARITY, 15f)
                .with(DevelopParam.VIBRANCE, 20f).with(DevelopParam.SHARPENING, 40f).with(DevelopParam.VIGNETTE, -20f)
            var target: Bitmap? = null
            val times = mutableListOf<Double>()
            for (step in 0 until SLIDER_WARM_UP + SLIDER_STEPS) {
                val settings = base.with(DevelopParam.EXPOSURE, -1f + step * 0.08f)
                val started = SystemClock.elapsedRealtimeNanos()
                val rendered = engine.develop(preview, settings, analysis, PHOTO_W, PHOTO_H, target = target)
                val ms = (SystemClock.elapsedRealtimeNanos() - started) / 1e6
                if (target == null) target = rendered
                if (step >= SLIDER_WARM_UP) times += ms
            }
            Gallery.note("perf", "Slider renders on ${engine.mode}")
            times
        } finally {
            engine.close()
            preview.recycle()
        }
    }

    // ---------------------------------------------------------------- memory

    /** Samples the app's Java heap in use and its native heap every 100 ms on a thread of its own. */
    private class MemorySampler {
        private val running = AtomicBoolean(false)
        private var worker: Thread? = null
        @Volatile private var javaPeak = 0L
        @Volatile private var nativeFirst = -1L
        @Volatile private var nativeLast = 0L
        @Volatile private var nativePeak = 0L

        val javaPeakMb: Double get() = javaPeak / MB
        val nativeGrowthMb: Double get() = (nativeLast - nativeFirst.coerceAtLeast(0L)) / MB

        /**
         * The highest native heap seen after the camera opened, over its level then. Growth from the first
         * mark to the last misses memory that a capture takes and gives back; on the phone that peak is the
         * one that ends in an out-of-memory kill (1.23.24: 271 MB at start, 691 MB during a pre-shot burst).
         */
        val nativePeakOverStartMb: Double get() = if (nativeFirst < 0) 0.0 else (nativePeak - nativeFirst).coerceAtLeast(0L) / MB

        fun start() {
            running.set(true)
            worker = thread(name = "perf-memory", isDaemon = true) {
                while (running.get()) {
                    sample()
                    SystemClock.sleep(100)
                }
            }
        }

        /**
         * The first mark sets the native starting point (camera open, before any photo); later ones the end.
         * Both are the native heap at rest (L13): base rounds 16.3 / 17.9 / 24.0 MB apart on one build
         * (run 52511344545) came from garbage still holding native memory when the mark was read.
         */
        fun mark() {
            sample()
            val native = settledNative()
            if (nativeFirst < 0) {
                nativeFirst = native
                nativePeak = native
            } else {
                nativeLast = native
                if (native > nativePeak) nativePeak = native
            }
        }

        fun stop() {
            running.set(false)
            worker?.join(1_000)
            sample()
        }

        /**
         * The native heap in use after two garbage collections with finalizers between them (a bitmap's
         * pixels and other native buffers are freed by their cleaners only then), as the median of 3 reads
         * 100 ms apart. No malloc trim: it returns free pages to the system and so changes the process's
         * resident memory, not the bytes in use that getNativeHeapAllocatedSize reports.
         */
        private fun settledNative(): Long {
            repeat(2) {
                Runtime.getRuntime().gc()
                System.runFinalization()
            }
            val reads = LongArray(SETTLED_READS)
            for (i in reads.indices) {
                if (i > 0) SystemClock.sleep(SETTLED_GAP_MS)
                reads[i] = Debug.getNativeHeapAllocatedSize()
            }
            reads.sort()
            return reads[reads.size / 2]
        }

        private fun sample() {
            val rt = Runtime.getRuntime()
            val used = rt.totalMemory() - rt.freeMemory()
            if (used > javaPeak) javaPeak = used
            if (nativeFirst >= 0) {
                val native = Debug.getNativeHeapAllocatedSize()
                if (native > nativePeak) nativePeak = native
            }
        }

        private companion object {
            const val MB = 1024.0 * 1024.0
            const val SETTLED_READS = 3
            const val SETTLED_GAP_MS = 100L
        }
    }

    // ---------------------------------------------------------------- results

    /** One measure as compare_perf.py reads it: the median of [samples] and their spread. */
    private fun write(name: String, unit: String, samples: List<Double>, version: Int = VERSION) {
        require(samples.isNotEmpty()) { "no samples for $name" }
        val sorted = samples.sorted()
        val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2] else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
        val spread = if (sorted.size < 3 || median == 0.0) 0.0 else (sorted[(sorted.size * 3) / 4] - sorted[sorted.size / 4]) / median
        val list = samples.joinToString(",") { String.format(Locale.US, "%.2f", it) }
        val json = String.format(
            Locale.US,
            "{\"name\":\"device.%s\",\"version\":\"d%d\",\"unit\":\"%s\",\"median\":%.3f,\"spread\":%.5f,\"samples\":[%s]}\n",
            name, version, unit, median, spread, list,
        )
        File(out, "device.$name.json").writeText(json)
        Gallery.note("perf", String.format(Locale.US, "round %s: device.%s median %.1f %s, spread %.1f %% (%s)", round, name, median, unit, spread * 100, list))
    }

    // ---------------------------------------------------------------- helpers

    private fun click(selector: androidx.test.uiautomator.BySelector) {
        repeat(3) { attempt ->
            val obj = device.wait(Until.findObject(selector), 8_000) ?: error("Not on screen: $selector")
            try {
                obj.click()
                return
            } catch (e: StaleObjectException) {
                if (attempt == 2) throw e
                pause(700)
            }
        }
    }

    private fun waitFor(what: String, timeoutMs: Long, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (runCatching(condition).getOrDefault(false)) return
            SystemClock.sleep(POLL_MS)
        }
        error("Timed out after ${timeoutMs / 1000}s waiting for $what")
    }

    private fun pause(ms: Long) = SystemClock.sleep(ms)

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun camera(): CameraViewModel {
        var vm: CameraViewModel? = null
        scenario.onActivity { activity ->
            vm = ViewModelProvider(activity, CameraViewModel.factory((activity.application as PresetCamApp).container))[CameraViewModel::class.java]
        }
        return requireNotNull(vm)
    }

    private companion object {
        /** Raise when what is measured changes, so the comparison starts again from this build. */
        // 2: the APKs are compiled ahead of time before measuring, and Smart takes 5 shots.
        // 3: a garbage collection before each shot, 9 Smart shots, slider renders with the camera
        //    stopped, and the native peak over the start.
        const val VERSION = 3

        /**
         * The two native heap measures (version 4, L13): their start and end marks are the heap at rest,
         * after collections, as the median of 3 reads. Only they start again from this build; the other
         * device measures keep comparing with the base.
         */
        const val NATIVE_VERSION = 4
        const val PLAIN_PRESET = "builtin.daily"
        const val SMART_PRESET = "builtin.smart_photo"
        const val PLAIN_TRIES = 5
        const val SMART_TRIES = 9
        const val SETTLE_MS = 1500L
        // A short poll: the wall time is press to the first poll that sees the photo saved.
        const val POLL_MS = 20L
        const val SLIDER_WARM_UP = 3
        const val SLIDER_STEPS = 15
        const val PREVIEW_W = 1440
        const val PREVIEW_H = 1080
        const val PHOTO_W = 4000
        const val PHOTO_H = 3000
    }
}
