package com.presetcam.uitest

import android.Manifest
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.extras.HoldShutter
import com.presetcam.ui.CameraViewModel
import java.io.File
import java.util.regex.Pattern
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * QuickTake on the emulator: in photo mode, hold the shutter, slide up to zoom, slide right onto
 * the lock, lift, stop with a tap; then a plain hold that ends when the finger lifts. The touches
 * are real MotionEvents injected through UiAutomation, so the shutter's own gesture code runs.
 *
 * Results: ui-gallery/quick-take/summary.md with screenshots of the hold, the zoom and the lock.
 */
@RunWith(AndroidJUnit4::class)
class QuickTakeTest {
    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val section = "quick-take"
    private val failures = mutableListOf<String>()
    private var index = 0
    private var scenario: ActivityScenario<MainActivity>? = null
    private var downTime = 0L
    private var fx = 0f
    private var fy = 0f

    @Test
    fun holdSlideToZoomAndLock() {
        Gallery.note(section, "# QuickTake: hold to record, slide up to zoom, slide right to lock (emulator, API ${Build.VERSION.SDK_INT})\n")
        Gallery.note(section, "| Check | Verdict | Detail |")
        Gallery.note(section, "|---|---|---|")
        val extras = (Gallery.target.applicationContext as PresetCamApp).container.cameraExtras
        extras.update { it.copy(holdShutter = HoldShutter.RECORD_VIDEO) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("camera ready", 45_000) { camera().uiState.value.cameraReady }
        SystemClock.sleep(2500)
        if (camera().uiState.value.mode != ShootingMode.PHOTO) instrumentation.runOnMainSync { camera().setShootingMode(ShootingMode.PHOTO) }
        SystemClock.sleep(1500)
        val caps = camera().uiState.value.capabilities
        val startZoom = camera().uiState.value.working.zoomRatio
        Gallery.note(section, "- Camera zoom range ${caps?.minZoom}..${caps?.maxZoom}, start ${startZoom}x")

        check("Holding the shutter starts a video and shows the lock") {
            press()
            waitFor("hold-to-record take", 8_000) { extras.quickTake.value }
            waitFor("recording", 8_000) { device.hasObject(By.desc(Pattern.compile("Stop recording.*"))) }
            shot("holding")
        }
        check("Sliding up zooms in and shows the zoom readout") {
            val h = device.displayHeight
            slideTo(fx, fy - h * 0.3f, steps = 30, totalMs = 700)
            SystemClock.sleep(900)
            val now = camera().uiState.value.working.zoomRatio
            shot("zoomed")
            Gallery.note(section, "- Zoom after sliding up 30% of the screen: ${now}x")
            if ((caps?.maxZoom ?: 1f) > startZoom * 1.05f) {
                if (now <= startZoom * 1.05f) error("zoom stayed at ${now}x (started at ${startZoom}x)")
                device.wait(Until.findObject(By.desc(Pattern.compile("Zoom \\d+(\\.\\d)?x"))), 2_000) ?: error("no zoom readout above the shutter")
            } else {
                Gallery.note(section, "- This emulator camera cannot zoom; zoom checked by unit tests only")
            }
        }
        check("Sliding back down zooms out again") {
            val before = camera().uiState.value.working.zoomRatio
            slideTo(fx, fy + device.displayHeight * 0.15f, steps = 20, totalMs = 500)
            SystemClock.sleep(900)
            val now = camera().uiState.value.working.zoomRatio
            if ((caps?.maxZoom ?: 1f) > startZoom * 1.05f && now >= before) error("zoom did not fall: $before -> $now")
        }
        check("Sliding right onto the lock keeps recording after the finger lifts") {
            val lockPx = 110f * Gallery.target.resources.displayMetrics.density
            slideTo(fx + lockPx, fy, steps = 15, totalMs = 400)
            SystemClock.sleep(400)
            shot("locked")
            release()
            SystemClock.sleep(1500)
            if (!extras.quickTake.value) error("the take ended when the finger lifted after the lock")
            shot("locked-after-lift")
        }
        check("A tap stops the locked take and the photo zoom comes back") {
            val stop = device.wait(Until.findObject(By.desc(Pattern.compile("Stop recording.*"))), 4_000) ?: error("no stop button")
            stop.click()
            waitFor("take finished", 20_000) { !extras.quickTake.value }
            waitFor("zoom back to ${startZoom}x", 8_000) { abs(camera().uiState.value.working.zoomRatio - startZoom) < 0.05f }
            waitFor("back on the photo shutter", 10_000) { device.hasObject(By.desc(Pattern.compile("Take photo.*"))) }
        }
        check("A plain hold ends when the finger lifts") {
            SystemClock.sleep(1500)
            press()
            waitFor("hold-to-record take", 8_000) { extras.quickTake.value }
            SystemClock.sleep(1500)
            release()
            waitFor("take finished after lift", 20_000) { !extras.quickTake.value }
        }

        Gallery.note(section, "\n${failures.size} check(s) failed.")
        failures.forEach { Gallery.note(section, "- $it") }
        runCatching { scenario?.close() }
        assertTrue("Checks failed: ${failures.joinToString("; ")}", failures.isEmpty())
    }

    // ---------------------------------------------------------------- touches

    private fun press() {
        val shutter = device.wait(Until.findObject(By.res("shutter")), 8_000) ?: error("no shutter")
        val c = shutter.visibleCenter
        fx = c.x.toFloat()
        fy = c.y.toFloat()
        downTime = SystemClock.uptimeMillis()
        inject(MotionEvent.ACTION_DOWN, fx, fy)
        // Past the long-press time, so the hold (not a tap) starts.
        SystemClock.sleep(900)
    }

    private fun slideTo(x: Float, y: Float, steps: Int, totalMs: Long) {
        val sx = fx
        val sy = fy
        for (i in 1..steps) {
            val t = i / steps.toFloat()
            fx = sx + (x - sx) * t
            fy = sy + (y - sy) * t
            inject(MotionEvent.ACTION_MOVE, fx, fy)
            SystemClock.sleep(totalMs / steps)
        }
    }

    private fun release() = inject(MotionEvent.ACTION_UP, fx, fy)

    private fun inject(action: Int, x: Float, y: Float) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        instrumentation.uiAutomation.injectInputEvent(event, true)
        event.recycle()
    }

    // ---------------------------------------------------------------- report

    private fun check(name: String, block: () -> Unit) {
        try {
            block()
            Gallery.note(section, "| $name | PASS | - |")
        } catch (e: Throwable) {
            val why = "${e.javaClass.simpleName}: ${e.message}".replace("|", "/").replace("\n", " ")
            failures += "$name: $why"
            Gallery.note(section, "| $name | FAIL | $why |")
            runCatching { shot("FAIL-${name.lowercase().replace(Regex("[^a-z0-9]+"), "-").take(40)}") }
        }
    }

    private fun shot(name: String) {
        device.waitForIdle(1_000)
        val label = String.format(java.util.Locale.US, "%03d-%s", ++index, name)
        repeat(5) {
            instrumentation.uiAutomation.takeScreenshot()?.let { Gallery.save(section, label, it); return }
            SystemClock.sleep(300)
        }
        device.takeScreenshot(File(Gallery.dir(section), "$label.png"))
    }

    private fun waitFor(what: String, timeoutMs: Long, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (runCatching(condition).getOrDefault(false)) return
            SystemClock.sleep(200)
        }
        error("Timed out after ${timeoutMs / 1000}s waiting for $what")
    }

    private fun camera(): CameraViewModel {
        var vm: CameraViewModel? = null
        requireNotNull(scenario) { "App not launched" }.onActivity { activity ->
            vm = ViewModelProvider(activity, CameraViewModel.factory((activity.application as PresetCamApp).container))[CameraViewModel::class.java]
        }
        return requireNotNull(vm)
    }
}
