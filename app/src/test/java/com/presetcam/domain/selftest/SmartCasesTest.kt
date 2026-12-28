package com.presetcam.domain.selftest

import com.presetcam.domain.scene.SceneLabelHit
import com.presetcam.domain.scene.SmartScene
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartCasesTest {

    @Test
    fun `the tracker follows slow and walking-pace subjects without losing them`() {
        for (speed in listOf(0.006f, 0.02f, 0.04f)) {
            val r = SmartCases.trackRun(speed)
            println("speed $speed: $r")
            assertNull("lost at $speed", r.lostAt)
            assertTrue("error ${r.meanError} at $speed", r.meanError < SmartCases.TRACK_ERROR)
        }
    }

    @Test
    fun `a still subject keeps a still box`() {
        val out = SmartCases.trackingStill()
        assertEquals(out.judgement.actual, CaseStatus.PASS, out.judgement.status)
    }

    @Test
    fun `flashes of a scene never show`() {
        assertEquals(CaseStatus.PASS, SmartCases.suggestionSteadiness().judgement.status)
    }

    @Test
    fun `accuracy counts a false pet on the floor as a failure`() = runBlocking {
        val floor = SmartCases.ordinaryScenes().first()
        val dog = SmartCases.Labelled("dog", floor.picture, setOf(SmartScene.PET), "dog")
        // The labeller wrongly calls both a dog: right on the dog, a false suggestion on the floor.
        val readings = SmartCases.read(listOf(floor, dog)) { listOf(SceneLabelHit("Dog", 0.95f), SceneLabelHit("Pet", 0.9f)) }
        val bad = SmartCases.accuracy(readings, positive = false)
        assertEquals(CaseStatus.FAIL, bad.judgement.status)
        val good = SmartCases.accuracy(readings, positive = true)
        assertEquals(CaseStatus.PASS, good.judgement.status)
        assertTrue(good.judgement.remarks.first().contains("Dog 95%"))
    }

    @Test
    fun `a slow, lost or off-target tracking run is reported, never crashes the case`() {
        // 1.23.26 threw IllegalFormatConversionException here on a slow emulator (TRK-03, Dec 28).
        val all = SmartCases.trackProblems(lostAt = 40, frames = 90, msP95 = 20.0, meanError = 0.5)
        assertEquals(3, all.size)
        assertEquals("Lost the subject at frame 40 of 90", all[0])
        assertEquals("Slowest 5% of updates took 20.0 ms; 30 updates a second need under 8 ms", all[1])
        assertEquals("Box centre off by 50% of the subject on average (aim under 35%)", all[2])
        assertTrue(SmartCases.trackProblems(lostAt = null, frames = 90, msP95 = 3.0, meanError = 0.1).isEmpty())
    }
}
