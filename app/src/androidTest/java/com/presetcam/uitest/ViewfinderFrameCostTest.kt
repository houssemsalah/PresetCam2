package com.presetcam.uitest

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.camera.ViewfinderCopier
import com.presetcam.ui.CameraViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * R-043: what a viewfinder copy costs the main thread. Auto mode, the histogram, scene sampling,
 * peaking, tracking and the exposure monitors each take one on their own timer. PreviewView.getBitmap
 * blocks the main thread for the whole copy (118 ms median measured here before the fix), so the
 * screen now uses ViewfinderCopier, which only starts the copy on the main thread.
 *
 * The bar is one frame at 60 Hz (16.7 ms) of main-thread time per copy, and the copy must show the
 * same picture getBitmap does (same framing and orientation), or tap and tracking positions would
 * be wrong. Numbers go to the instrumentation output as "frame-cost" and "framing".
 */
@RunWith(AndroidJUnit4::class)
class ViewfinderFrameCostTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun findPreview(view: View): PreviewView? = when (view) {
        is PreviewView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findPreview(view.getChildAt(it)) }
        else -> null
    }

    private fun summary(times: List<Double>): Triple<Double, Double, Double> {
        val sorted = times.sorted()
        return Triple(sorted[sorted.size / 2], sorted[(sorted.size * 9) / 10], sorted.last())
    }

    private fun ms(v: Double) = "%.1f".format(v)

    /** Mean difference per colour channel (0 to 255) between two bitmaps of the same size. */
    private fun meanDifference(a: Bitmap, b: Bitmap): Double {
        val n = a.width * a.height
        val pa = IntArray(n).also { a.getPixels(it, 0, a.width, 0, 0, a.width, a.height) }
        val pb = IntArray(n).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        var sum = 0L
        for (i in 0 until n) {
            sum += abs(Color.red(pa[i]) - Color.red(pb[i])) + abs(Color.green(pa[i]) - Color.green(pb[i])) + abs(Color.blue(pa[i]) - Color.blue(pb[i]))
        }
        return sum / (3.0 * n)
    }

    @Test
    fun oneViewfinderCopyFitsInAFrame() = runBlocking<Unit> {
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
            var mode = ""
            instrumentation.runOnMainSync { mode = view!!.implementationMode.name }
            val copier = ViewfinderCopier(view!!)

            // The old way, for the record: getBitmap on the main thread.
            val old = mutableListOf<Double>()
            repeat(OLD_COPIES) {
                instrumentation.runOnMainSync {
                    val start = System.nanoTime()
                    view.bitmap?.recycle()
                    old += (System.nanoTime() - start) / 1e6
                }
                SystemClock.sleep(GAP_MS)
            }

            // The new way: main-thread time is what runs before the copy is handed to PixelCopy.
            val onMain = mutableListOf<Double>()
            val whole = mutableListOf<Double>()
            var size = ""
            repeat(COPIES) {
                var job: Job? = null
                var result: Bitmap? = null
                var started = 0L
                instrumentation.runOnMainSync {
                    started = System.nanoTime()
                    job = CoroutineScope(Dispatchers.Main.immediate).launch { result = copier.copy(WIDTH) }
                    onMain += (System.nanoTime() - started) / 1e6
                }
                job!!.join()
                whole += (System.nanoTime() - started) / 1e6
                result?.let { size = "${it.width}x${it.height}"; it.recycle() }
                SystemClock.sleep(GAP_MS)
            }
            assertTrue("ViewfinderCopier gave no frame", size.isNotEmpty())

            // Same picture as getBitmap: compare at the same small size.
            var reference: Bitmap? = null
            instrumentation.runOnMainSync { reference = view.bitmap }
            val fresh = withContext(Dispatchers.Main) { copier.copy(WIDTH) }
            assertNotNull(fresh)
            val expected = ViewfinderCopier.fit(reference!!, WIDTH)
            val sameSize = abs(expected.width - fresh!!.width) <= 1 && abs(expected.height - fresh.height) <= 1
            val difference = if (sameSize) {
                val matched = if (fresh.width == expected.width && fresh.height == expected.height) fresh else Bitmap.createScaledBitmap(fresh, expected.width, expected.height, true)
                meanDifference(matched, expected)
            } else {
                Double.NaN
            }

            val (oldMedian, oldP90, oldMax) = summary(old)
            val (median, p90, max) = summary(onMain)
            val (wholeMedian, _, _) = summary(whole)
            val text = "getBitmap ${ms(oldMedian)} ms median (p90 ${ms(oldP90)}, max ${ms(oldMax)}) on the main thread; " +
                "ViewfinderCopier ${ms(median)} ms median (p90 ${ms(p90)}, max ${ms(max)}) on the main thread, " +
                "${ms(wholeMedian)} ms until the copy is ready, $COPIES copies of $size ($mode); " +
                "${copier.fallbacks} fell back to getBitmap (last PixelCopy error ${copier.lastCopyError ?: "none"})"
            // If the picture is off, say how: turned a quarter either way, or mirrored, and the surface's layout.
            var geometry = ""
            instrumentation.runOnMainSync {
                val sv = (0 until view.childCount).map { view.getChildAt(it) }.firstOrNull { it is android.view.SurfaceView }
                geometry = sv?.let { "surface ${it.width}x${it.height} at ${it.left},${it.top} scale ${it.scaleX},${it.scaleY} move ${it.translationX},${it.translationY} rotation ${it.rotation}" } ?: "no surface view"
            }
            fun turned(degrees: Float, flip: Boolean): Double {
                val m = android.graphics.Matrix().apply { if (flip) postScale(-1f, 1f); postRotate(degrees) }
                val t = Bitmap.createBitmap(fresh, 0, 0, fresh.width, fresh.height, m, true)
                return meanDifference(Bitmap.createScaledBitmap(t, expected.width, expected.height, true), expected)
            }
            val alternatives = if (sameSize && difference <= MAX_DIFFERENCE) "" else
                "; as is ${"%.1f".format(turned(0f, false))}, turned 90 ${"%.1f".format(turned(90f, false))}, 270 ${"%.1f".format(turned(270f, false))}, mirrored ${"%.1f".format(turned(0f, true))}; $geometry"
            val framing = "copier ${fresh.width}x${fresh.height} vs getBitmap scaled ${expected.width}x${expected.height}, " +
                "mean difference ${"%.2f".format(difference)} of 255$alternatives"
            instrumentation.sendStatus(0, Bundle().apply {
                putString("frame-cost", text)
                putString("framing", framing)
            })
            assertTrue("A viewfinder copy holds the main thread longer than one frame: $text", p90 <= FRAME_MS)
            assertTrue("The copy is not the picture getBitmap shows: $framing", sameSize && difference <= MAX_DIFFERENCE)
        }
    }

    /**
     * Supervisor L10: where a look runs on the GPU, the screen's copies come from the small frame
     * the GPU filter draws beside the viewfinder and reads back a frame late, not from the window.
     * That copy must show the same picture, framed and turned the same way, as a window copy taken
     * at once after it (the shared frame has no grain or peaking, so a little more difference is
     * allowed). Numbers go to the output as "shared-frame".
     */
    @Test
    fun sharedFrameShowsWhatTheWindowShows() = runBlocking<Unit> {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var preview: PreviewView? = null
            val end = SystemClock.elapsedRealtime() + START_TIMEOUT_MS
            while (SystemClock.elapsedRealtime() < end) {
                scenario.onActivity { activity -> preview = findPreview(activity.window.decorView)?.takeIf { it.bitmap != null } }
                if (preview != null) break
                SystemClock.sleep(POLL_MS)
            }
            val view = requireNotNull(preview) { "The viewfinder never showed a frame" }
            val app = instrumentation.targetContext.applicationContext as PresetCamApp
            val frames = app.container.cameraEngine.viewfinderFrames
            var camera: CameraViewModel? = null
            scenario.onActivity { activity ->
                camera = ViewModelProvider(activity, CameraViewModel.factory((activity.application as PresetCamApp).container))[CameraViewModel::class.java]
            }
            val vm = requireNotNull(camera)
            val shared = ViewfinderCopier(view, frames)
            val window = ViewfinderCopier(view)
            try {
                // The first preset whose look runs on the GPU filter (a plain one keeps the window copy).
                var picked: String? = null
                for (id in vm.uiState.value.presets.map { it.id }.take(PRESETS_TRIED)) {
                    instrumentation.runOnMainSync { vm.selectPreset(id) }
                    SystemClock.sleep(SETTLE_MS)
                    repeat(WARM_COPIES) {
                        withContext(Dispatchers.Main) { shared.copy(WIDTH) }?.recycle()
                        delay(GAP_MS)
                    }
                    if (frames.fresh()) {
                        picked = id
                        break
                    }
                }
                assertNotNull("No preset ran its look on the GPU filter, so no shared frame was made", picked)
                val fromShared = requireNotNull(withContext(Dispatchers.Main) { shared.copy(WIDTH) })
                val fromWindow = requireNotNull(withContext(Dispatchers.Main) { window.copy(WIDTH) })
                val sameSize = fromShared.width == fromWindow.width && fromShared.height == fromWindow.height
                val difference = if (sameSize) meanDifference(fromShared, fromWindow) else Double.NaN
                fun turned(degrees: Float, flip: Boolean): Double {
                    val m = android.graphics.Matrix().apply { if (flip) postScale(-1f, 1f); postRotate(degrees) }
                    val t = Bitmap.createBitmap(fromShared, 0, 0, fromShared.width, fromShared.height, m, true)
                    return meanDifference(Bitmap.createScaledBitmap(t, fromWindow.width, fromWindow.height, true), fromWindow)
                }
                val alternatives = if (sameSize && difference <= MAX_SHARED_DIFFERENCE) "" else
                    "; upside down ${"%.1f".format(turned(180f, false))}, turned 90 ${"%.1f".format(turned(90f, false))}, mirrored ${"%.1f".format(turned(0f, true))}"
                val text = "preset $picked: shared ${fromShared.width}x${fromShared.height} vs window ${fromWindow.width}x${fromWindow.height}, " +
                    "mean difference ${"%.2f".format(difference)} of 255$alternatives; " +
                    "${shared.sharedCopies} shared copies, ${shared.windowRequests} window copies; GPU frame ${frames.lastWidth}x${frames.lastHeight}, " +
                    "%.2f ms mean, %.2f ms worst on the GL thread, async readback ${frames.asyncReadback}".format(frames.meanMs, frames.worstMs)
                instrumentation.sendStatus(0, Bundle().apply { putString("shared-frame", text) })
                println("shared-frame $text")
                fromShared.recycle()
                fromWindow.recycle()
                assertTrue("No copy came from the shared frame: $text", shared.sharedCopies > 0)
                assertTrue("The shared frame is not the picture the window shows: $text", sameSize && difference <= MAX_SHARED_DIFFERENCE)
            } finally {
                shared.close()
                window.close()
            }
        }
    }

    private companion object {
        const val PRESETS_TRIED = 12
        const val WARM_COPIES = 8

        /** The shared frame has no grain or peaking, and is a frame older than the window's. */
        const val MAX_SHARED_DIFFERENCE = 16.0
        const val START_TIMEOUT_MS = 20_000L
        const val POLL_MS = 250L
        const val SETTLE_MS = 2_000L
        const val OLD_COPIES = 10
        const val COPIES = 30
        const val GAP_MS = 60L
        const val WIDTH = 270
        const val FRAME_MS = 16.7

        /** Two copies a few milliseconds apart of a live picture, one scaled by the GPU and one on the CPU. */
        const val MAX_DIFFERENCE = 12.0
    }
}
