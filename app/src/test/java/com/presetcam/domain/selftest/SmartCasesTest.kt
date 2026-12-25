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
}
