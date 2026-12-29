package com.presetcam.uitest

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.domain.selftest.CaseStatus
import com.presetcam.domain.selftest.FullTestReport
import com.presetcam.domain.selftest.RunPhase
import com.presetcam.domain.selftest.TestArea
import java.io.File
import kotlinx.coroutines.runBlocking
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The in-app full self-test (Settings > Diagnostics > Full self-test), run on the emulator as a
 * person would: start, pause partway, check nothing done is lost, resume, let it finish, then
 * export. The run's own report, its CSV and a sheet of its pictures go to the gallery, so every
 * case's result on the emulator can be read next to the phone's.
 *
 * Results: ui-gallery/full-selftest/ (summary.md, report.html, results.csv, report.md).
 */
@RunWith(AndroidJUnit4::class)
class FullSelfTestTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val section = "full-selftest"

    @After
    fun close() {
        runCatching { hub().runner.stop() }
        runCatching { scenario?.close() }
    }

    private fun hub() = (instrumentation.targetContext.applicationContext as PresetCamApp).container.fullTest

    private fun waitFor(ms: Long, what: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + ms
        while (SystemClock.uptimeMillis() < end) {
            if (what()) return true
            SystemClock.sleep(250)
        }
        return what()
    }

    @Test
    fun runsPausesResumesAndExports() {
        Gallery.note(section, "# Full self-test on the emulator (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})\n")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        val hub = hub()
        assertTrue("The plan has cases", hub.plan.size > 300)
        // The emulator's camera is a test scene: every area but the 51 preset shots on the camera.
        val areas = TestArea.entries.toSet() - TestArea.PRESET_CAPTURE
        // Start from the self-test screen, as on the phone: the app must open the camera by itself.
        // (Started from the camera screen, the first phone run's bug did not show here.)
        runBlocking { hub.screens?.read(com.presetcam.domain.selftest.FullTestPlan.Screen.SELFTEST) }
        assertTrue("The self-test screen is open", device.wait(androidx.test.uiautomator.Until.hasObject(By.res("full_selftest")), 10_000) == true)
        instrumentation.runOnMainSync { hub.runner.startNew(areas) }
        assertTrue("The run starts", waitFor(10_000) { hub.runner.snapshot.value?.phase == RunPhase.RUNNING })
        val runId = hub.runner.snapshot.value!!.info.runId
        val firstCamera = hub.plan.first { it.area == TestArea.CAMERA }
        assertTrue("The first camera case finishes", waitFor(120_000) { hub.runner.snapshot.value?.results?.any { it.id == firstCamera.id } == true })
        val firstResult = hub.runner.snapshot.value!!.results.first { it.id == firstCamera.id }
        Gallery.note(section, "- First camera case ${firstCamera.id}: ${firstResult.status.label}. ${firstResult.actual}")
        assertTrue(
            "The app opened the camera for ${firstCamera.id}: ${firstResult.actual}",
            (firstResult.metrics[com.presetcam.domain.selftest.CameraCases.UNREACHABLE] ?: 0.0) < 0.5,
        )

        // Partway, the person pauses: the cases already done stay done, on screen and on disk.
        waitFor(PART_MS) { done(hub) >= PAUSE_AFTER }
        instrumentation.runOnMainSync { hub.runner.pause() }
        assertTrue("Pause stops the run", waitFor(60_000) { !hub.runner.running })
        val atPause = hub.runner.snapshot.value!!
        assertEquals(RunPhase.PAUSED, atPause.phase)
        val saved = hub.store.loadCurrent()
        assertEquals("The saved state matches the screen", FullTestReport.latest(atPause).keys, saved?.let { FullTestReport.latest(it).keys })
        Gallery.note(section, "- Paused after ${done(hub)} of ${hub.plan.size} cases; ${atPause.results.size} results saved.")
        runBlocking { hub.export() }?.let { assertTrue("Export while paused", it.length() > 0) }

        // Resume carries on with what is left only.
        val before = FullTestReport.latest(atPause).keys
        instrumentation.runOnMainSync { hub.runner.resume() }
        assertTrue("Resume starts again", waitFor(10_000) { hub.runner.running })
        val finished = waitFor(RUN_MS) { hub.runner.snapshot.value?.phase == RunPhase.DONE }
        val snap = hub.runner.snapshot.value!!
        assertEquals("Same run after resume", runId, snap.info.runId)
        val again = snap.results.groupBy { it.id }.filter { it.key in before && it.value.size > 1 }.keys
        assertTrue("Resume ran no case twice: $again", again.isEmpty())

        val counts = FullTestReport.counts(hub.plan, snap)
        Gallery.note(section, "- ${if (finished) "Finished" else "Not finished in time"}: ${counts.pass} passed, ${counts.warn} warnings, ${counts.fail} failed, ${counts.error} errors, ${counts.skip} skipped, ${counts.left} left; ${FullTestReport.duration(snap.activeMs)} of test time.")
        val latest = FullTestReport.latest(snap)
        TestArea.entries.forEach { a ->
            val rs = hub.plan.filter { it.area == a }.mapNotNull { latest[it.id] }
            Gallery.note(section, "- ${a.label}: ${rs.count { it.status == CaseStatus.PASS }} pass, ${rs.count { it.status == CaseStatus.WARN }} warn, ${rs.count { it.status == CaseStatus.FAIL }} fail, ${rs.count { it.status == CaseStatus.ERROR }} error, ${rs.count { it.status == CaseStatus.SKIP }} skip")
        }
        val problems = hub.plan.mapNotNull { tc -> latest[tc.id]?.takeIf { it.status == CaseStatus.FAIL || it.status == CaseStatus.ERROR }?.let { tc to it } }
        if (problems.isNotEmpty()) {
            Gallery.note(section, "\n## Failed and errors\n")
            problems.forEach { (tc, r) -> Gallery.note(section, "- **${tc.id}** ${tc.title}: ${r.status.label}. ${r.actual}${if (r.problems.isEmpty()) "" else " (" + r.problems.joinToString("; ") + ")"}") }
        }

        // The report files, as Export and Share hand them out.
        val out = Gallery.dir(section)
        File(out, "report.md").writeText(FullTestReport.markdown(hub.plan, snap))
        File(out, "results.csv").writeText(FullTestReport.csv(hub.plan, snap))
        File(out, "report.html").writeText(FullTestReport.html(hub.plan, snap))
        val zip = runBlocking { hub.export() }
        assertTrue("Export makes a file", zip != null && zip.length() > 0)
        Gallery.note(section, "- Export: ${zip?.name}, ${(zip?.length() ?: 0) / 1024} KB")
        // The detailed report (picture sizes, phone state) as the app wrote it into the run folder.
        File(hub.store.dir(runId), "report.html").takeIf { it.exists() }?.copyTo(File(out, "report-detailed.html"), overwrite = true)
        File(hub.store.dir(runId), "report.md").takeIf { it.exists() }?.copyTo(File(out, "report-detailed.md"), overwrite = true)
        val results = runBlocking { hub.exportResults() }
        assertTrue("Results export writes a file to Downloads", results != null && results.parts.isNotEmpty())
        Gallery.note(section, "- Results export: ${if (results!!.zipped) "${results.parts.size} zip parts" else "one HTML file"}, ${results.bytes / 1024} KB of pictures, ${results.photos} full-size photos: ${results.parts.joinToString(", ")}")

        // The self-test screen itself shows the run.
        val shown = device.wait(androidx.test.uiautomator.Until.hasObject(By.res("full_selftest")), 3_000) == true ||
            device.hasObject(By.res("selftest_progress"))
        Gallery.note(section, "- Self-test screen ${if (shown) "shown" else "not on screen at the end"}")

        assertTrue("Every case has a result (${counts.left} left)", finished && counts.left == 0)
        assertEquals("No case ended in an error: ${problems.filter { it.second.status == CaseStatus.ERROR }.map { it.first.id }}", 0, counts.error)
    }

    private fun done(hub: com.presetcam.processing.selftest.FullTestHub): Int =
        hub.runner.snapshot.value?.let { FullTestReport.counts(hub.plan, it).done } ?: 0

    private companion object {
        const val PAUSE_AFTER = 120
        const val PART_MS = 600_000L
        const val RUN_MS = 2_400_000L
    }
}
