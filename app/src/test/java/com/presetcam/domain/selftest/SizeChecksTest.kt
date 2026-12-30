package com.presetcam.domain.selftest

import com.presetcam.domain.ShootingMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * IQ3 on the phone: until a lens passes the super-resolution chart test, no photo may be larger
 * than the lens's own size. On 1.23.24 Hi-Res saved 25 MP from the 12.5 MP main lens and the
 * self-test passed it: it only warned under 1 MP.
 */
class SizeChecksTest {
    private val chart = Picture("chart", TestChart.render(160, 120), 160, 120)

    @Test
    fun `the 25 MP Hi-Res photo of 1_23_24 from the 12_5 MP main lens fails, the lens's own size passes`() {
        val enlarged = PhotoFacts(saved = true, widthPx = 5776, heightPx = 4336, sharpness = 2.0, shutterToSavedMs = 2000, budgetMs = 2500)
        assertEquals("the old verdict saw nothing wrong", CaseStatus.PASS, Verdicts.photo("Hi-Res", enlarged, Severity.P1).status)
        val bad = Verdicts.photo("Hi-Res", enlarged.copy(lensWidthPx = 4080, lensHeightPx = 3060), Severity.P1)
        assertEquals(CaseStatus.FAIL, bad.status)
        assertEquals(Severity.P1, bad.severity)
        assertEquals("Saved 25.0 MP from a 12.5 MP lens: an enlargement, super-resolution has not passed the chart test on this lens", bad.problems.single())
        val own = Verdicts.photo("Hi-Res", enlarged.copy(widthPx = 3060, heightPx = 4080, lensWidthPx = 4080, lensHeightPx = 3060), Severity.P1)
        assertEquals(CaseStatus.PASS, own.status)
        assertEquals(1.0, own.metrics.getValue("saved_to_lens_pixels"), 1e-9)
        val proven = Verdicts.photo("Hi-Res", enlarged.copy(lensWidthPx = 4080, lensHeightPx = 3060, superResProven = true), Severity.P1)
        assertEquals(CaseStatus.PASS, proven.status)
        assertTrue(proven.remarks.any { it.startsWith("Super-resolved: 25.0 MP from a 12.5 MP lens") })
        // Unknown lens size: nothing to hold the photo to.
        assertEquals(CaseStatus.PASS, Verdicts.photo("Hi-Res", enlarged, Severity.P1).status)
    }

    @Test
    fun `CAM-HIRES asks for Hi-Res for its photo and fails an enlargement`() = runBlocking {
        val case = FullTestPlan.cases.first { it.id == "CAM-HIRES-01" }
        val host = Host(PhotoShot(true, widthPx = 5776, heightPx = 4336, lensWidthPx = 4080, lensHeightPx = 3060, picture = chart, timings = mapOf("shutter_to_saved" to 1500L), zoom = 1f, frames = 8))
        val bad = CameraCases.run(case, host)
        assertEquals(true, host.asked.single().hiRes)
        assertEquals(CaseStatus.FAIL, bad.judgement.status)
        assertTrue(bad.judgement.problems.toString(), bad.judgement.problems.any { "an enlargement" in it })
        val good = CameraCases.run(case, Host(host.answer.copy(widthPx = 4080, heightPx = 3060)))
        assertEquals(good.judgement.problems.toString(), CaseStatus.PASS, good.judgement.status)
        // Every other photo case leaves the person's Hi-Res setting alone.
        val plain = Host(host.answer.copy(widthPx = 4080, heightPx = 3060))
        CameraCases.run(FullTestPlan.cases.first { it.id == "CAM-ZOOM-02" }, plain)
        assertEquals(null, plain.asked.single().hiRes)
    }

    private class Host(val answer: PhotoShot) : CameraHost {
        override suspend fun awaitReady(timeoutMs: Long) = true
        override val minZoom = 0.6f
        override val maxZoom = 100f
        override val modes = ShootingMode.entries.toList()
        override val hasFront = true
        val asked = mutableListOf<PhotoRequest>()
        override suspend fun photo(request: PhotoRequest): PhotoShot { asked += request; return answer }
        override suspend fun video(request: VideoRequest) = VideoShot(true)
        override suspend fun switchTo(mode: ShootingMode): Long? = 0L
        override suspend fun restore() = Unit
    }
}
