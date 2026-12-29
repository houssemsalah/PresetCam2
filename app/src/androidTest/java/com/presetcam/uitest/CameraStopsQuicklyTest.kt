package com.presetcam.uitest

import android.Manifest
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.domain.StopTimings
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Build checks finding (Dec 29): each time the camera screen went behind another screen, the
 * main thread was held 4 to 5 s in HardwareRenderer.nSetStopped, waiting for the render thread,
 * which was working through the viewfinder copies the screen's timers had queued. A real phone
 * gives up on an app whose main thread does not answer input for 5 s.
 *
 * With the viewfinder streaming and every timer running for a few seconds, taking the screen to
 * the background (the activity stopped) must take under [STOP_LIMIT_MS], on the CI emulator's
 * software GPU, and so must coming back and stopping again. Numbers go to the output as "stop-ms".
 *
 * Supervisor L10 (Dec 29): the stop itself is also timed inside the app, from just before the
 * activity starts stopping to just after onStop ([StopTimings], MainActivity), which leaves out
 * the instrumentation's own wait. Each must be at most [IN_APP_LIMIT_MS]. The GPU filter's shared
 * analysis frame and its cost per frame go to the output as "viewfinder-frames".
 */
@RunWith(AndroidJUnit4::class)
class CameraStopsQuicklyTest {

    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA)

    private fun findPreview(view: View): PreviewView? = when (view) {
        is PreviewView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findPreview(view.getChildAt(it)) }
        else -> null
    }

    private fun waitForViewfinder(scenario: ActivityScenario<MainActivity>) {
        var seen = false
        val end = SystemClock.elapsedRealtime() + START_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < end && !seen) {
            scenario.onActivity { activity -> seen = findPreview(activity.window.decorView)?.bitmap != null }
            if (!seen) SystemClock.sleep(POLL_MS)
        }
        assertTrue("The viewfinder never showed a frame", seen)
    }

    @Test
    fun leavingTheCameraDoesNotHoldTheMainThread() {
        StopTimings.clear()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val stops = ArrayList<Long>()
            repeat(ROUNDS) {
                waitForViewfinder(scenario)
                SystemClock.sleep(TIMERS_RUN_MS)
                val t0 = SystemClock.elapsedRealtime()
                scenario.moveToState(Lifecycle.State.CREATED)
                stops += SystemClock.elapsedRealtime() - t0
                scenario.moveToState(Lifecycle.State.RESUMED)
            }
            val inApp = StopTimings.all()
            val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PresetCamApp
            val frames = app.container.cameraEngine.viewfinderFrames
            println("stop-ms ${stops.joinToString()}")
            println("stop-in-app-ms ${inApp.joinToString()}")
            println(
                "viewfinder-frames made ${frames.made}, ${frames.lastWidth}x${frames.lastHeight}, " +
                    "GPU %.2f ms mean, %.2f ms worst per copy, async readback ${frames.asyncReadback}".format(frames.meanMs, frames.worstMs),
            )
            assertTrue("Stopping the camera screen took ${stops.joinToString()} ms (limit $STOP_LIMIT_MS)", stops.all { it < STOP_LIMIT_MS })
            assertTrue("No stop was timed inside the app", inApp.size >= ROUNDS)
            assertTrue("The window stops took ${inApp.joinToString()} ms inside the app (limit $IN_APP_LIMIT_MS)", inApp.all { it <= IN_APP_LIMIT_MS })
        }
    }

    private companion object {
        const val ROUNDS = 3
        const val START_TIMEOUT_MS = 30_000L
        const val POLL_MS = 200L
        const val TIMERS_RUN_MS = 4_000L
        /** Includes the instrumentation's own wait for the activity to report it stopped. */
        const val STOP_LIMIT_MS = 1_500L
        /** The stop measured inside the app, on the emulator (supervisor L10). */
        const val IN_APP_LIMIT_MS = 300L
    }
}
