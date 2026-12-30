package com.presetcam.domain.selftest

import com.presetcam.domain.ShootingMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The phone self-test's lens checks (IQ2, IQ6). On 1.23.24 the self-test passed CAM-ZOOM-04 (a 3x
 * photo saved from a 1.4 MP crop of the main sensor, EXIF 6.3 mm) and PRE-SHOT-11 (0.6x taken
 * mid-focus-scan, the whole frame soft): it reported the live lens id, which a locked session sets
 * to the locked lens itself, and it waited 900 ms before every shot, longer than the 564 ms that failed.
 */
class LensChecksTest {
    private val chart = Picture("chart", TestChart.render(320, 240), 320, 240)
    private fun ok() = Judgement(CaseStatus.PASS, null, "ok", emptyList(), emptyList(), emptyMap())

    /** CAM-ZOOM-04 on 1.23.24: planned the 2.74x tele (lens 6, 7.9 mm), the file says 6.3 mm (lens 5, 1x). */
    private val zoom04 = LensCheck(plannedLens = "6", plannedZoom = 2.74f, savedLens = "5", savedZoom = 1f, focalMm = 6.3f)

    @Test
    fun `CAM-ZOOM-04's 3x photo from the main sensor fails, the tele's own photo passes`() {
        val shot = PhotoShot(true, widthPx = 4000, heightPx = 3000, picture = chart, timings = mapOf("shutter_to_saved" to 700L), zoom = 2.74f, lensId = "6")
        val oldSelfTest = Verdicts.photo("Photo at 3x", PhotoFacts(saved = true, widthPx = 4000, heightPx = 3000, sharpness = 2.0, shutterToSavedMs = 700, budgetMs = 1000, expectedZoom = 3f, actualZoom = 2.74f), Severity.P1)
        assertEquals("the old verdict saw nothing wrong", CaseStatus.PASS, oldSelfTest.status)
        val bad = LensChecks.judge(ok(), zoom04)
        assertEquals(CaseStatus.FAIL, bad.status)
        assertEquals(Severity.P1, bad.severity)
        assertEquals("Taken with the 1x lens (a crop) instead of the 3x lens (file focal length 6.3 mm)", bad.problems.single())
        assertEquals(0.0, bad.metrics.getValue("lens_as_planned"), 0.0)
        val good = LensChecks.judge(ok(), zoom04.copy(savedLens = "6", savedZoom = 2.74f, focalMm = 7.9f))
        assertEquals(CaseStatus.PASS, good.status)
        assertEquals(1.0, good.metrics.getValue("lens_as_planned"), 0.0)
        // Through the case itself, as the phone runs it.
        val o = runBlocking { CameraCases.run(FullTestPlan.cases.first { it.id == "CAM-ZOOM-04" }, Host(listOf(shot.copy(lensCheck = zoom04)))) }
        assertEquals(CaseStatus.FAIL, o.judgement.status)
        assertTrue(o.judgement.problems.toString(), o.judgement.problems.any { "instead of the 3x lens" in it })
    }

    @Test
    fun `the close-up hand-over is the camera's own fallback and is only noted, an unreadable file is reported`() {
        val close = LensChecks.judge(ok(), zoom04.copy(closeUp = true))
        assertEquals(CaseStatus.PASS, close.status)
        assertTrue(close.remarks.single(), close.remarks.single().startsWith("Close-up: the 1x lens took it in place of the 3x lens"))
        val noFocal = LensChecks.judge(ok(), LensCheck(plannedLens = "6"))
        assertEquals(CaseStatus.PASS, noFocal.status)
        assertTrue(noFocal.remarks.single().contains("no focal length"))
        assertEquals(ok(), LensChecks.judge(ok(), null))
    }

    @Test
    fun `CAM-UWFOCUS-01 fails a soft first photo after the lens switch and passes a held shutter`() = runBlocking {
        val case = FullTestPlan.cases.first { it.id == "CAM-UWFOCUS-01" }
        val settled = PhotoShot(true, widthPx = 4080, heightPx = 3060, picture = chart, timings = mapOf("shutter_to_saved" to 700L), zoom = 0.6f)
        val gate = "Focus gate: lens settled after 312 ms (afMode=4 afState=2 lens=2 frames=19 ready=true)"
        // 1.23.24: the shutter caught the lens mid-scan, the whole frame evenly soft.
        val soft = settled.copy(picture = blurred(chart, 4), lensCheck = LensCheck("2", 0.6f, "2", 0.6f, 2.2f, focusWaitMs = 0L))
        val host = Host(listOf(settled, soft, settled))
        val bad = CameraCases.run(case, host)
        assertEquals(CaseStatus.FAIL, bad.judgement.status)
        assertTrue(bad.judgement.problems.toString(), bad.judgement.problems.any { "first photo after the lens switch is soft" in it })
        // What the case asked the camera for: 1x first, then 0.6x at once, then 0.6x settled.
        assertEquals(listOf(1f, 0.6f, 0.6f), host.asked.map { it.zoom })
        assertEquals(listOf(true, false, true), host.asked.map { it.settle })
        val held = settled.copy(lensCheck = LensCheck("2", 0.6f, "2", 0.6f, 2.2f, focusWaitMs = 312L, focusGate = gate))
        val good = CameraCases.run(case, Host(listOf(settled, held, settled)))
        assertEquals(good.judgement.problems.toString(), CaseStatus.PASS, good.judgement.status)
        assertEquals(312.0, good.judgement.metrics.getValue("first_focus_wait_ms"), 0.0)
        assertTrue(good.judgement.remarks.contains(gate))
        assertEquals(1.0, good.judgement.metrics.getValue("first_to_settled"), 1e-9)
    }

    @Test
    fun `the one-tap test names the file's lens against the plan`() {
        assertEquals("file 6.3 mm, lens 5 INSTEAD OF lens 6", PhotoSelfTest.lensLine(zoom04))
        assertEquals("file 7.9 mm, lens 6 as planned, focus wait 0 ms", PhotoSelfTest.lensLine(zoom04.copy(savedLens = "6", focalMm = 7.9f, focusWaitMs = 0L)))
    }

    private class Host(private val answers: List<PhotoShot>) : CameraHost {
        override suspend fun awaitReady(timeoutMs: Long) = true
        override val minZoom = 0.6f
        override val maxZoom = 100f
        override val modes = ShootingMode.entries.toList()
        override val hasFront = true
        val asked = mutableListOf<PhotoRequest>()
        override suspend fun photo(request: PhotoRequest): PhotoShot {
            asked += request
            return answers[(asked.size - 1).coerceAtMost(answers.size - 1)]
        }
        override suspend fun video(request: VideoRequest) = VideoShot(true)
        override suspend fun switchTo(mode: ShootingMode): Long? = 0L
        override suspend fun restore() = Unit
    }

    private fun blurred(p: Picture, r: Int): Picture {
        val out = IntArray(p.w * p.h)
        for (y in 0 until p.h) for (x in 0 until p.w) {
            var rs = 0
            var gs = 0
            var bs = 0
            var n = 0
            for (dy in -r..r) for (dx in -r..r) {
                val c = p.px[(y + dy).coerceIn(0, p.h - 1) * p.w + (x + dx).coerceIn(0, p.w - 1)]
                rs += (c shr 16) and 0xFF
                gs += (c shr 8) and 0xFF
                bs += c and 0xFF
                n++
            }
            out[y * p.w + x] = (0xFF shl 24) or ((rs / n) shl 16) or ((gs / n) shl 8) or (bs / n)
        }
        return Picture("blurred", out, p.w, p.h)
    }
}
