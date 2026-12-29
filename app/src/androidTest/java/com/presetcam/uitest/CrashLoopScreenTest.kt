package com.presetcam.uitest

import android.Manifest
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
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
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The "Lumora stopped" screen (docs/design/crash-reporting.md, 9). Run only by
 * tools/ci/recorder-check.sh, right after it made the last two starts crash as the main screen
 * opened: this start shows the stopped screen instead of the camera, its Export diagnostics packs
 * a zip that holds both crashes, and Try again opens the camera.
 */
@RunWith(AndroidJUnit4::class)
class CrashLoopScreenTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Test
    fun stoppedScreenExportsAndTryAgainOpensTheCamera() {
        // Only after the check's planted crashes; any other run would find no loop to show.
        assumeTrue(InstrumentationRegistry.getArguments().getString("recorderCheck") == "1")
        val app = ApplicationProvider.getApplicationContext<PresetCamApp>()
        val share = File(app.cacheDir, "share")
        share.listFiles { f -> f.name.startsWith(CrashRecorder.EXPORT_PREFIX) }?.forEach { it.delete() }
        ActivityScenario.launch(MainActivity::class.java).use {
            assertTrue("no 'Lumora stopped' screen", device.wait(Until.hasObject(By.text("Lumora stopped")), WAIT_MS))
            assertTrue("the camera opened under the stopped screen", !device.hasObject(By.desc(Pattern.compile("Take photo.*"))))
            device.findObject(By.text("Export diagnostics")).click()
            val shareButton = device.wait(Until.findObject(By.text("Share")), READY_WAIT_MS)
            assertTrue("no Share after packing", shareButton != null)
            device.findObject(By.text("Close"))?.click()

            val zips = share.listFiles { f -> f.name.startsWith(CrashRecorder.EXPORT_PREFIX) && f.name.endsWith(".zip") }.orEmpty()
            assertEquals("one export zip", 1, zips.size)
            ZipFile(zips[0]).use { zip ->
                val folder = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})/crashes/"
                val planted = zip.entries().asSequence().filter { it.name.startsWith(folder) }.count { e ->
                    zip.getInputStream(e).readBytes().decodeToString().contains("planted start crash")
                }
                assertTrue("both planted start crashes under $folder (found $planted)", planted >= 2)
            }

            device.findObject(By.text("Try again")).click()
            assertTrue(
                "Try again did not leave the stopped screen",
                device.wait(Until.gone(By.text("Lumora stopped")), WAIT_MS),
            )
        }
    }

    private companion object {
        const val WAIT_MS = 20_000L
        const val READY_WAIT_MS = 60_000L
    }
}
