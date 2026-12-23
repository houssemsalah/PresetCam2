package com.presetcam.uitest

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.presetcam.MainActivity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * R-043: what one viewfinder copy (PreviewView.getBitmap) costs on the main thread. Auto mode,
 * the histogram, scene sampling, peaking and tracking each take one on their own timer, and the
 * main thread is blocked for the whole copy. The bar is one frame at 60 Hz (16.7 ms): a copy that
 * takes longer drops a frame of the viewfinder and of every animation on screen. The numbers are
 * printed in the instrumentation output as "frame-cost".
 */
@RunWith(AndroidJUnit4::class)
class ViewfinderFrameCostTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun findPreview(view: View): PreviewView? = when (view) {
        is PreviewView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findPreview(view.getChildAt(it)) }
        else -> null
    }

    @Test
    fun oneViewfinderCopyFitsInAFrame() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var preview: PreviewView? = null
            val end = SystemClock.elapsedRealtime() + START_TIMEOUT_MS
            while (SystemClock.elapsedRealtime() < end) {
                scenario.onActivity { activity -> preview = findPreview(activity.window.decorView)?.takeIf { it.bitmap != null } }
                if (preview != null) break
                SystemClock.sleep(POLL_MS)
            }
            val view = preview
            assertNotNull("The viewfinder never showed a frame", view)
            SystemClock.sleep(SETTLE_MS)
            val times = mutableListOf<Double>()
            var size = ""
            var mode = ""
            instrumentation.runOnMainSync { mode = view!!.implementationMode.name }
            repeat(COPIES) {
                instrumentation.runOnMainSync {
                    val start = System.nanoTime()
                    val bitmap = view!!.bitmap
                    times += (System.nanoTime() - start) / 1e6
                    if (bitmap != null) size = "${bitmap.width}x${bitmap.height}"
                }
                SystemClock.sleep(GAP_MS)
            }
            val sorted = times.sorted()
            val median = sorted[sorted.size / 2]
            val p90 = sorted[(sorted.size * 9) / 10]
            val text = "frame copy ${"%.1f".format(median)} ms median, ${"%.1f".format(p90)} ms p90, " +
                "max ${"%.1f".format(sorted.last())} ms over $COPIES copies of $size ($mode)"
            instrumentation.sendStatus(0, Bundle().apply { putString("frame-cost", text) })
            assertTrue("A viewfinder copy blocks the main thread longer than one frame: $text", median <= FRAME_MS)
        }
    }

    private companion object {
        const val START_TIMEOUT_MS = 20_000L
        const val POLL_MS = 250L
        const val SETTLE_MS = 2_000L
        const val COPIES = 30
        const val GAP_MS = 60L
        const val FRAME_MS = 16.7
    }
}
