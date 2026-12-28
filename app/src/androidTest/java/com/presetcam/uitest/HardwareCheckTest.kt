package com.presetcam.uitest

import android.Manifest
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.camera.RecordingState
import com.presetcam.ui.CameraViewModel
import java.io.File
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks on a real phone's camera hardware that the emulator cannot make: which lens a photo came
 * from, the zoom it was framed at, RAW on a locked lens, manual exposure timing, Ultra HDR, the
 * frame rate a video really saved, slow-motion frames, a capture right after the screen comes back,
 * hold-burst counting, a night merge's memory and a look photo.
 *
 * Every check measures, it does not look: lens ids, EXIF focal length, file frame counts and times
 * do not depend on what the camera sees, so this also runs on a remote phone in a rack (Samsung
 * Remote Test Lab). Each check reads the app's own diagnostics lines (they also go to logcat) and
 * writes a result line to ui-gallery/hardware/summary.md, with that check's log next to it.
 *
 * Skipped on an emulator. Run with tools/device-tests/run-hardware-checks.sh.
 */
@RunWith(AndroidJUnit4::class)
class HardwareCheckTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun start() {
        assumeFalse("Hardware checks need a real phone", isEmulator())
        device.wakeUp()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("camera ready", 30_000) { camera().uiState.value.cameraReady }
        // Shutter sound and motion photos off: they add nothing to the measurements.
        onMain { camera().updateAssistant { it.copy(shutterSound = false, motionPhoto = false, focusFirst = false) } }
        pause(1500)
    }

    @After
    fun stop() {
        if (::scenario.isInitialized) scenario.close()
    }

    // ------------------------------------------------------------------ photos and lenses

    /** R20: the 5x lens after another preset was bound, not a fallback lens. */
    @Test
    fun zoom5xAfterPresetSwitch() = check("R20 5x after a preset switch") {
        select("builtin.daily")
        val log = logDuring {
            select("builtin.zoom_5x")
            capture()
        }
        val zoom = readbackZoom(log)
        val fallback = log.lines().filter { "Using fallback without lens lock" in it || "Camera refused" in it }
        val ok = zoom != null && zoom.first > 4.3f && fallback.isEmpty()
        verdict(ok, "framed at ${zoom?.first ?: "?"}x of ${zoom?.second ?: "?"}x; fallbacks: ${fallback.size}" + firstOf(fallback))
    }

    /** R24: Portrait 3x saves a 3x photo (the 1x-only bokeh extension gives way to the lens). */
    @Test
    fun portrait3xIsThreeX() = check("R24 Portrait 3x framing") {
        val log = logDuring {
            select("builtin.portrait_3x")
            capture()
        }
        val zoom = readbackZoom(log)
        val dropped = "works at 1x only" in (camera().uiState.value.message.orEmpty()) || "ExtensionDroppedForZoom" in log
        verdict(zoom != null && zoom.first in 2.5f..3.5f, "framed at ${zoom?.first ?: "?"}x of ${zoom?.second ?: "?"}x; extension kept: ${!dropped}")
    }

    /** R3: RAW at 3x comes from the 3x lens (JPEG only with a warning if the lens can't give RAW), never a 1x DNG. */
    @Test
    fun rawOnThreeX() = check("R3 RAW on the 3x lens") {
        select("builtin.daylight_raw")
        onMain { camera().setZoom(3f) }
        waitReady()
        val log = logDuring { capture() }
        val bound = log.lines().lastOrNull { "Bound PHOTO" in it }.orEmpty()
        val zoom = readbackZoom(log)
        val rawKept = "fmt=RAW" in bound
        val warned = "can't give RAW" in camera().uiState.value.message.orEmpty() || "can't stream RAW" in log
        val ok = zoom != null && zoom.first in 2.5f..3.5f && (rawKept || warned)
        verdict(ok, "framed at ${zoom?.first ?: "?"}x; RAW kept: $rawKept; JPEG-only warning: $warned; ${bound.substringAfter("Bound ").take(120)}")
    }

    /** R4: a manual-exposure photo is taken at once, not after a minute of waiting for auto exposure. */
    @Test
    fun manualExposureIsFast() = check("R4 manual exposure timing") {
        select("builtin.daily")
        onMain { camera().updateWorking { it.copy(exposure = it.exposure.copy(iso = 200, shutterNanos = 10_000_000L)) } }
        waitReady()
        var ms = 0L
        val log = logDuring { ms = capture(timeoutMs = 60_000) }
        val stuck = "Still capture stuck" in log
        verdict(ms in 1..8_000 && !stuck, "saved in $ms ms; watchdog fired: $stuck")
    }

    /** R7: what each lens really saves with Ultra HDR on (the read-back records the gain map). */
    @Test
    fun ultraHdrPerLens() = check("R7 Ultra HDR per lens") {
        onMain { camera().updateAssistant { it.copy(autoHdr = true) } }
        select("builtin.daily")
        val lines = listOf(1f, 3f, 5f).map { zoom ->
            onMain { camera().setZoom(zoom) }
            waitReady()
            val log = logDuring { capture() }
            val line = log.lines().lastOrNull { "Read-back" in it }.orEmpty()
            val gainMap = Regex("gain map (true|false|\\?)").find(line)?.groupValues?.get(1) ?: "?"
            val planned = Regex("uhdr planned (true|false)").find(line)?.groupValues?.get(1) ?: "?"
            Triple(zoom, gainMap, planned)
        }
        // A fault only when Ultra HDR was promised and the file has no gain map.
        val broken = lines.filter { it.third == "true" && it.second == "false" }
        verdict(broken.isEmpty(), lines.joinToString("; ") { "${it.first}x: gain map ${it.second}, promised ${it.third}" })
    }

    /** R23: a look photo is the picture, applied on the GPU, not the LUT atlas. */
    @Test
    fun lookPhoto() = check("R23 look photo") {
        val log = logDuring {
            select("builtin.film_400")
            capture()
        }
        val rejected = "does not resemble" in log
        val cpu = "Look applied on the CPU" in log
        verdict(!rejected, "GPU render rejected: $rejected; CPU fallback used: $cpu")
    }

    // ------------------------------------------------------------------ resume, burst, merge

    /** R9: a photo right after the screen comes back is not lost while the camera reopens. */
    @Test
    fun captureRightAfterScreenOn() = check("R9 capture right after screen on") {
        select("builtin.daily")
        device.sleep()
        pause(3000)
        device.wakeUp()
        pause(300)
        val log = logDuring { capture(timeoutMs = 30_000, waitReadyFirst = false) }
        val closed = "Camera is closed" in log
        val waited = Regex("Capture waited (\\d+) ms").find(log)?.groupValues?.get(1)
        verdict(!closed, "saved; waited for the camera ${waited ?: 0} ms; 'camera is closed' error: $closed")
    }

    /** R11: a hold-burst counts every photo it saved, including the one in flight at release. */
    @Test
    fun holdBurstCount() = check("R11 hold-burst count") {
        select("builtin.daily")
        onMain { camera().updateAssistant { it.copy(burstOnHold = true) } }
        waitReady()
        val since = System.currentTimeMillis() / 1000
        onMain { camera().startBurst() }
        pause(2500)
        onMain { camera().stopBurst() }
        waitFor("burst finished", 60_000) { !camera().uiState.value.busy }
        pause(4000)
        val counted = camera().uiState.value.burstCount
        val saved = photosSince(since)
        verdict(saved > 0 && saved == counted, "counted $counted, saved $saved")
    }

    /** R1: a night stack merges (or falls back) without running out of memory, and logs its memory plan. */
    @Test
    fun nightStackMemory() = check("R1 night stack memory") {
        val log = logDuring {
            select("builtin.night_stack")
            capture(timeoutMs = 180_000)
        }
        val oom = log.lines().filter { "out of memory" in it }
        val plan = log.lines().lastOrNull { "memory plan" in it }?.substringAfter("memory plan: ").orEmpty()
        val peak = Regex("peak heap \\d+ MB of \\d+ MB").find(log)?.value ?: "no peak line"
        verdict(oom.isEmpty(), "plan: $plan; $peak; out-of-memory lines: ${oom.size}" + firstOf(oom))
    }

    // ------------------------------------------------------------------ video

    /** R5: Smooth 60 records at 60 fps, or says so on screen when it can't. */
    @Test
    fun smooth60() = video("R5 Smooth 60", "builtin.smooth_60")

    /** R5: Cinematic 24 records at 24 fps in the planned quality, or says so. */
    @Test
    fun cinematic24() = video("R5 Cinematic 24", "builtin.cinematic_24")

    /** R6: slow motion keeps (close to) every frame of its rate, or says where they were lost. */
    @Test
    fun slowMotion240() = check("R6 slow motion 240") {
        val log = logDuring {
            select("builtin.slow_mo_240")
            waitReady()
            record(6_000)
            waitFor("slow motion read-back", 60_000) { "Slow motion read-back" in logcat() }
        }
        val line = logcat().lines().lastOrNull { "Slow motion read-back" in it }?.substringAfter("read-back: ").orEmpty()
        val file = Regex("file (\\d+) frames \\(([0-9.]+) fps\\) of (\\d+) fps").find(line)
        val ok = file != null && file.groupValues[2].toFloat() >= file.groupValues[3].toFloat() * 0.9f
        val note = "Slow motion:" in log
        verdict(ok, "$line; note shown: $note")
    }

    private fun video(name: String, presetId: String) = check(name) {
        select(presetId)
        waitReady()
        record(6_000)
        waitFor("video read-back", 60_000) { "Video read-back" in logcat() }
        val log = logcat()
        val line = log.lines().lastOrNull { "Video read-back" in it }?.substringAfter("Video read-back: ").orEmpty()
        val asPlanned = line.endsWith("as planned")
        // The fix is honesty: either the file is what the label said, or the app told the user.
        val told = camera().uiState.value.message?.startsWith("Video ") == true || "FpsFallback" in log
        val session = log.lines().lastOrNull { "Video session got=" in it }?.substringAfter("Video session ").orEmpty()
        verdict(asPlanned || told, "$line; session $session; user told: $told")
    }

    // ------------------------------------------------------------------ helpers

    private class CheckFailed(message: String) : AssertionError(message)

    private var currentName = ""

    /** Runs one check: its log goes to a file, its result line to summary.md; a failed verdict fails the test. */
    private fun check(name: String, body: () -> Unit) {
        currentName = name
        shell("logcat -c")
        val started = SystemClock.elapsedRealtime()
        try {
            body()
        } catch (e: CheckFailed) {
            throw e
        } catch (e: Throwable) {
            note("| $name | ERROR | ${e.javaClass.simpleName}: ${e.message.orEmpty().take(200)} |")
            throw e
        } finally {
            File(Gallery.dir(SECTION), "${slug(name)}.log").writeText(logcat())
            File(Gallery.dir(SECTION), "${slug(name)}.png").let { device.takeScreenshot(it) }
            android.util.Log.i(TAG, "$name took ${(SystemClock.elapsedRealtime() - started) / 1000} s")
        }
    }

    private fun verdict(ok: Boolean, detail: String) {
        note("| $currentName | ${if (ok) "PASS" else "FAIL"} | ${detail.replace("|", "/").replace("\n", " ")} |")
        if (!ok) throw CheckFailed("$currentName: $detail")
    }

    private fun note(line: String) {
        val summary = File(Gallery.dir(SECTION), "summary.md")
        if (!summary.exists()) {
            summary.writeText("# Hardware checks on ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, ${Build.DISPLAY})\n\n| Check | Result | Measured |\n|---|---|---|\n")
        }
        summary.appendText(line + "\n")
    }

    /** Clears the log, runs [block] and returns everything logged meanwhile. */
    private fun logDuring(block: () -> Unit): String {
        shell("logcat -c")
        block()
        pause(1500)
        return logcat()
    }

    private fun logcat(): String = shell("logcat -d -v time")

    private fun shell(command: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    /** "(zoom 4.93x of 5.0x" from the read-back line: what the saved photo was framed at, and the plan. */
    private fun readbackZoom(log: String): Pair<Float, Float>? {
        val line = log.lines().lastOrNull { "Read-back" in it } ?: return null
        val m = Regex("zoom ([0-9.]+)x of ([0-9.]+)x").find(line) ?: return null
        return m.groupValues[1].toFloat() to m.groupValues[2].toFloat()
    }

    private fun firstOf(lines: List<String>): String = lines.firstOrNull()?.let { " (first: ${it.substringAfter("): ").take(140)})" }.orEmpty()

    private fun select(id: String) {
        onMain { camera().selectPreset(id) }
        waitFor("preset $id selected", 5_000) { camera().uiState.value.selectedPresetId == id }
        waitReady()
    }

    private fun waitReady() {
        pause(800)
        waitFor("camera ready", 30_000) { camera().uiState.value.cameraReady && !camera().uiState.value.busy }
        pause(2000)
    }

    /** Presses the shutter and waits for the saved photo; returns the time to save in ms. */
    private fun capture(timeoutMs: Long = 60_000, waitReadyFirst: Boolean = true): Long {
        if (waitReadyFirst) waitReady()
        val before = camera().uiState.value.lastCapture
        val started = SystemClock.elapsedRealtime()
        onMain { camera().shutter(withAudio = false) }
        waitFor("photo saved", timeoutMs) { camera().uiState.value.lastCapture != before && !camera().uiState.value.busy }
        return SystemClock.elapsedRealtime() - started
    }

    private fun record(ms: Long) {
        onMain { camera().shutter(withAudio = false) }
        waitFor("recording started", 15_000) { camera().recording.value is RecordingState.Recording }
        pause(ms)
        onMain { camera().shutter(withAudio = false) }
        waitFor("recording saved", 30_000) { camera().recording.value == RecordingState.Idle }
    }

    /** PresetCam photos (PC_*) added to the gallery since [sinceSeconds] (epoch seconds). */
    private fun photosSince(sinceSeconds: Long): Int {
        val resolver = instrumentation.targetContext.contentResolver
        resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.DATE_ADDED} >= ? AND ${MediaStore.Images.Media.DISPLAY_NAME} LIKE ? AND ${MediaStore.Images.Media.MIME_TYPE} = ?",
            arrayOf(sinceSeconds.toString(), "PC_%", "image/jpeg"),
            null,
        )?.use { return it.count }
        return 0
    }

    private fun waitFor(what: String, timeoutMs: Long, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (condition()) return
            pause(250)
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

    private fun slug(name: String): String = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    private fun isEmulator(): Boolean =
        Build.FINGERPRINT.startsWith("generic") || Build.FINGERPRINT.contains("emulator") || Build.HARDWARE.contains("ranchu") ||
            Build.HARDWARE.contains("goldfish") || Build.PRODUCT.contains("sdk")

    private companion object {
        const val SECTION = "hardware"
        const val TAG = "HardwareCheckTest"
    }
}
