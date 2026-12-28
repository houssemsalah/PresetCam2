package com.presetcam.uitest

import android.os.Bundle
import android.os.StrictMode
import android.os.SystemClock
import android.os.strictmode.Violation
import android.view.View
import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.presetcam.MainActivity
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors

/**
 * Area 7 target: no disk or network work on the main thread in the camera screen (StrictMode
 * clean). This turns on StrictMode's thread checks for the main thread, opens the camera, lets the
 * viewfinder run, and lists every violation whose stack passes through the app's own code, by the
 * first app method on the stack. Platform-only violations (no app frame) are counted but not held
 * against the app. Results go to the instrumentation output as "strict-mode".
 */
@RunWith(AndroidJUnit4::class)
class MainThreadStrictModeTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun findPreview(view: View): PreviewView? = when (view) {
        is PreviewView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findPreview(view.getChildAt(it)) }
        else -> null
    }

    /** The first stack frame in the app's own code (not this test), or null. */
    private fun appFrame(v: Violation): String? = v.stackTrace.firstOrNull { frame ->
        frame.className.startsWith("com.presetcam.") && !frame.className.startsWith("com.presetcam.uitest.")
    }?.let { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }

    @Test
    fun theCameraScreenDoesNoDiskOrNetworkWorkOnTheMainThread() {
        val violations = ConcurrentLinkedQueue<Violation>()
        val listener = Executors.newSingleThreadExecutor()
        var previous: StrictMode.ThreadPolicy? = null
        instrumentation.runOnMainSync {
            previous = StrictMode.getThreadPolicy()
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyListener(listener) { violations += it }
                    .build(),
            )
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                var preview: PreviewView? = null
                val end = SystemClock.elapsedRealtime() + START_TIMEOUT_MS
                while (SystemClock.elapsedRealtime() < end) {
                    scenario.onActivity { activity -> preview = findPreview(activity.window.decorView) }
                    if (preview != null) break
                    SystemClock.sleep(POLL_MS)
                }
                assertNotNull("The camera screen never showed a viewfinder", preview)
                SystemClock.sleep(RUN_MS)
            }
        } finally {
            instrumentation.runOnMainSync { previous?.let(StrictMode::setThreadPolicy) }
            listener.shutdown()
        }
        val all = violations.toList()
        val byApp = all.mapNotNull { v -> appFrame(v)?.let { it to v.javaClass.simpleName } }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
        val text = "${all.size} violations, ${byApp.sumOf { it.value }} through app code" +
            byApp.take(MAX_LISTED).joinToString(prefix = if (byApp.isEmpty()) "" else ": ") { (key, count) -> "${key.second} at ${key.first} x$count" }
        instrumentation.sendStatus(0, Bundle().apply { putString("strict-mode", text) })
        assertTrue("Disk or network work on the main thread in app code: $text", byApp.isEmpty())
    }

    private companion object {
        const val START_TIMEOUT_MS = 20_000L
        const val POLL_MS = 250L
        const val RUN_MS = 8_000L
        const val MAX_LISTED = 12
    }
}
