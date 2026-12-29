package com.presetcam.uitest

import android.Manifest
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.presetcam.BuildConfig
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.diagnostics.recorder.CrashRecorder
import java.io.File
import java.util.regex.Pattern
import java.util.zip.ZipFile
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Settings > Diagnostics > Export diagnostics, as a person taps it (docs/design/crash-reporting.md):
 * the zip is packed, its size is shown, Share opens the share sheet, and the zip it offers is the
 * one export, with its index and this version's folder.
 */
@RunWith(AndroidJUnit4::class)
class ExportDiagnosticsButtonTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Test
    fun exportButtonOpensTheShareSheetWithOneZip() {
        val app = ApplicationProvider.getApplicationContext<PresetCamApp>()
        val share = File(app.cacheDir, "share")
        share.listFiles { f -> f.name.startsWith(CrashRecorder.EXPORT_PREFIX) }?.forEach { it.delete() }
        ActivityScenario.launch(MainActivity::class.java).use {
            device.wait(Until.hasObject(By.desc(Pattern.compile("Take photo.*|Start recording.*"))), CAMERA_WAIT_MS)
            CameraUi.control(device, "Settings").click()
            device.wait(Until.hasObject(By.textStartsWith("Camera settings")), WAIT_MS)
            openExport()
            // Packing shows a progress bar; then the size, and the share sheet opens only on Share.
            val ready = device.wait(Until.findObject(By.text("Share")), READY_WAIT_MS)
            assertTrue("no 'Diagnostics ready' dialog with Share; on screen: ${screenText()}", ready != null && device.hasObject(By.text("Diagnostics ready")))
            val sizeLine = device.findObject(By.textStartsWith(CrashRecorder.EXPORT_PREFIX))?.text.orEmpty()
            assertTrue("the dialog shows the zip's size: '$sizeLine'", Regex("""\d+(\.\d+)? (B|kB|KB|MB)""").containsMatchIn(sizeLine))
            ready!!.click()

            val until = android.os.SystemClock.uptimeMillis() + SHEET_WAIT_MS
            while (device.currentPackageName !in SHARE_SHEETS && android.os.SystemClock.uptimeMillis() < until) {
                android.os.SystemClock.sleep(POLL_MS)
            }
            val sheet = device.currentPackageName in SHARE_SHEETS
            val seen = device.currentPackageName
            device.pressBack()
            assertTrue("the share sheet did not open (in front: $seen)", sheet)

            val zips = share.listFiles { f -> f.name.startsWith(CrashRecorder.EXPORT_PREFIX) && f.name.endsWith(".zip") }.orEmpty()
            assertEquals("one export zip in the share folder", 1, zips.size)
            ZipFile(zips[0]).use { zip ->
                val names = zip.entries().asSequence().map { it.name }.toList()
                assertTrue("index.md in the zip: $names", "index.md" in names)
                assertTrue("index.json in the zip: $names", "index.json" in names)
                val folder = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})/"
                assertTrue("this version's folder $folder in the zip: $names", names.any { it.startsWith(folder) })
            }
        }
    }

    /**
     * Taps Export diagnostics until its dialog opens. A tap that lands while the list still drifts
     * from the last drag only stops the list, so the row is found again after the list is idle and
     * tapped again, at most [TAPS] times.
     */
    private fun openExport() {
        val dialog = By.text(Pattern.compile("Packing diagnostics|Diagnostics ready|Diagnostics not exported"))
        repeat(TAPS) {
            device.waitForIdle()
            scrollTo("Export diagnostics").click()
            if (device.wait(Until.hasObject(dialog), DIALOG_WAIT_MS)) {
                val failed = device.findObject(By.text("Diagnostics not exported"))
                assertTrue("the export failed; on screen: ${screenText()}", failed == null)
                return
            }
        }
        error("Export diagnostics opened no dialog after $TAPS taps; on screen: ${screenText()}")
    }

    /** Every text on screen, for a failure's message. */
    private fun screenText(): String =
        device.findObjects(By.textContains("")).joinToString(" | ") { o -> runCatching { o.text }.getOrNull().orEmpty() }.take(MAX_SCREEN_TEXT)

    /**
     * Scrolls the settings list until the row whose text starts with [title] shows. A row merges its
     * title and summary into one text, so the match is on the start. Slow drags that stop before the
     * finger lifts, a settle wait per look, and a stop once three looks show the same screen (the end).
     */
    private fun scrollTo(title: String): UiObject2 {
        fun find(): UiObject2? = device.wait(Until.findObject(By.textStartsWith(title)), ROW_SETTLE_MS)
        val x = device.displayWidth / 2
        val h = device.displayHeight
        var last = ""
        var same = 0
        for (i in 0 until SCROLLS) {
            find()?.let { return it }
            // A row can scroll away between the list and its read: it then counts as no text.
            val now = device.findObjects(By.textContains("")).joinToString("|") { o -> runCatching { o.text }.getOrNull().orEmpty() }
            same = if (now == last) same + 1 else 0
            if (same >= 3) break
            last = now
            device.swipe(x, (h * 0.65).toInt(), x, (h * 0.40).toInt(), SWIPE_STEPS)
            device.waitForIdle()
        }
        return find() ?: error("no row starting '$title' in Settings")
    }

    private companion object {
        const val CAMERA_WAIT_MS = 20_000L
        const val WAIT_MS = 8_000L
        const val SHEET_WAIT_MS = 30_000L
        // In the whole emulator suite the self-test runs before it leave hundreds of MB to pack.
        const val READY_WAIT_MS = 240_000L
        const val SCROLLS = 120
        const val SWIPE_STEPS = 60
        const val ROW_SETTLE_MS = 600L
        const val POLL_MS = 250L
        const val TAPS = 3
        const val DIALOG_WAIT_MS = 5_000L
        const val MAX_SCREEN_TEXT = 1_500
        val SHARE_SHEETS = setOf("android", "com.android.intentresolver")
    }
}
