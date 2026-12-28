package com.presetcam.domain.selftest

import com.presetcam.domain.ShootingMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraCasesTest {
    private class FakeHost(val answer: PhotoShot, override val maxZoom: Float = 10f) : CameraHost {
        override suspend fun awaitReady(timeoutMs: Long) = true
        override val minZoom = 0.6f
        override val modes = ShootingMode.entries.filter { it != ShootingMode.SLOW_MOTION }
        override val hasFront = true
        val asked = mutableListOf<PhotoRequest>()
        override suspend fun photo(request: PhotoRequest): PhotoShot { asked += request; return answer }
        override suspend fun video(request: VideoRequest) = VideoShot(true, timings = mapOf("start_recording" to 400L, "stop_to_saved" to 900L))
        override suspend fun switchTo(mode: ShootingMode): Long? = 500L
        override suspend fun restore() = Unit
    }

    private val chart = Picture("p", TestChart.render(160, 120), 160, 120)
    private val good = PhotoShot(true, widthPx = 4000, heightPx = 3000, picture = chart, timings = mapOf("shutter_to_saved" to 700L), zoom = 1f, lensId = "0")

    private fun case(id: String) = FullTestPlan.cases.first { it.id == id }

    @Test
    fun aGoodPhotoPasses() = runBlocking {
        val o = CameraCases.run(case("CAM-ZOOM-02"), FakeHost(good))
        assertEquals(o.judgement.problems.toString(), CaseStatus.PASS, o.judgement.status)
        assertEquals(700L, o.timingsMs["shutter_to_saved"])
    }

    /** Second review of 1.23.26 (S6): the time limit follows the frames merged, not the mode name. */
    @Test
    fun aMergedPhotoGetsTheMergedLimitInAnyMode() = runBlocking {
        val photoMode = FullTestPlan.cases.first { it.exec == CaseExec.CAMERA_PHOTO && it.params["mode"] == ShootingMode.PHOTO.name && it.params["zoom"]?.toFloat() == 1f }
        val slow = good.copy(timings = mapOf("shutter_to_saved" to 1_800L))
        val merged = CameraCases.run(photoMode, FakeHost(slow.copy(frames = 4)))
        assertTrue(merged.judgement.problems.toString(), merged.judgement.problems.none { "limit" in it })
        val single = CameraCases.run(photoMode, FakeHost(slow.copy(frames = 1)))
        assertEquals(CaseStatus.FAIL, single.judgement.status)
        assertTrue(single.judgement.problems.any { "1000 ms limit" in it })
        assertEquals(CameraCases.MERGED_MS, CameraCases.budgetMs(ShootingMode.PHOTO, frames = 4))
        assertEquals(CameraCases.SINGLE_MS, CameraCases.budgetMs(ShootingMode.AUTO, frames = 1))
        assertEquals("not reported: the mode decides", CameraCases.MERGED_MS, CameraCases.budgetMs(ShootingMode.AUTO))
        assertEquals(6_000L, CameraCases.budgetMs(ShootingMode.NIGHT, frames = 1))
    }

    @Test
    fun zoomsBeyondThePhoneAreSkipped() = runBlocking {
        val host = FakeHost(good, maxZoom = 10f)
        val o = CameraCases.run(case("CAM-ZOOM-08"), host)
        assertEquals(CaseStatus.SKIP, o.judgement.status)
        assertTrue(host.asked.isEmpty())
    }

    @Test
    fun aSilentCameraFailsAndIsMarked() = runBlocking {
        val o = CameraCases.run(case("CAM-MODE-01"), FakeHost(PhotoShot(false, silent = true)))
        assertEquals(CaseStatus.FAIL, o.judgement.status)
        assertEquals(1.0, o.judgement.metrics["silent"])
    }

    @Test
    fun noCameraScreenSkips() = runBlocking {
        assertEquals(CaseStatus.SKIP, CameraCases.run(case("CAM-MODE-01"), null).judgement.status)
    }

    @Test
    fun videoSwitchAndPresetShotsRun() = runBlocking {
        val host = FakeHost(good)
        assertEquals(CaseStatus.PASS, CameraCases.run(case("CAM-VID-01"), host).judgement.status)
        val sw = CameraCases.run(case("CAM-SWITCH-01"), host)
        assertEquals(500.0, sw.judgement.metrics["average_ms"]!!, 0.01)
        FullTestPlan.cases.filter { it.exec == CaseExec.PRESET_SHOT }.forEach {
            val s = CameraCases.run(it, host).judgement.status
            assertTrue("${it.id} $s", s == CaseStatus.PASS || s == CaseStatus.WARN)
        }
    }

    @Test
    fun cameraLandmarksFeedTheUsabilityRules() {
        val screen = ScreenInfo(1440, 3120, 3.5f)
        val nodes = listOf(
            UiNode(570, 2600, 870, 2900, true, "Take photo", null, tag = "shutter"),
            UiNode(100, 2650, 300, 2850, true, "Last photo", null, tag = "thumbnail"),
            UiNode(1140, 2650, 1340, 2850, true, "Switch to front camera", null, tag = "switch_camera"),
            UiNode(1200, 100, 1380, 280, true, "Settings", null),
        )
        val m = UxCases.camera(nodes, screen)
        assertEquals(0.5, m["shutter_x_share"]!!, 0.01)
        assertEquals(1.0, m["entry_gallery"])
        val result = CaseResult("UX-CAM-TAP", CaseStatus.PASS, "", metrics = m)
        val reach = Verdicts.usability(FullTestPlan.Rule.SHUTTER_REACH, mapOf("UX-CAM-TAP" to result))
        assertEquals(CaseStatus.PASS, reach.status)
    }
}
