package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightPriorityTest {
    /** A dark frame with [clipped] of it blown out. */
    private fun stage(clipped: Float): Histogram {
        val bins = MutableList(Histogram.BIN_COUNT) { 0.02f }
        for (i in 0 until 8) bins[i] = 1f
        return Histogram(bins, clippedHighlights = clipped, clippedShadows = 0.2f)
    }

    private fun bright(clipped: Float): Histogram {
        val bins = MutableList(Histogram.BIN_COUNT) { 0.05f }
        for (i in 40 until 64) bins[i] = 1f
        return Histogram(bins, clippedHighlights = clipped, clippedShadows = 0f)
    }

    @Test
    fun `stage lights on a dark frame pull exposure down a third at a time, to at most 2 EV`() {
        val c = HighlightPriority.Controller()
        assertNull(c.update(stage(0.02f)))
        assertEquals(-1, c.update(stage(0.02f)))
        repeat(40) { c.update(stage(0.02f)) }
        assertEquals(HighlightPriority.MAX_BIAS_THIRDS, c.biasThirds)
    }

    @Test
    fun `exposure comes back once nothing clips`() {
        val c = HighlightPriority.Controller()
        repeat(4) { c.update(stage(0.02f)) }
        assertEquals(-2, c.biasThirds)
        repeat(4) { c.update(stage(0f)) }
        assertEquals(0, c.biasThirds)
    }

    @Test
    fun `a bright scene, or clipping between the thresholds, changes nothing`() {
        val c = HighlightPriority.Controller()
        repeat(10) { assertNull(c.update(bright(0.3f))) }
        repeat(10) { assertNull(c.update(stage(0.002f))) }
        assertEquals(0, c.biasThirds)
    }

    @Test
    fun `a single frame of clipping does not step`() {
        val c = HighlightPriority.Controller()
        c.update(stage(0.02f))
        c.update(stage(0f))
        c.update(stage(0.02f))
        assertEquals(0, c.biasThirds)
    }

    @Test
    fun `only auto-exposure night photos use it`() {
        val caps = s25UltraRear()
        val reference = SceneMetering(iso = 800, shutterNanos = 33_000_000L)
        fun plan(p: CameraPreset) = ExposurePlanner.plan(p, caps, reference, PlanContext())
        assertTrue(HighlightPriority.appliesTo(plan(DefaultPresets.NIGHT_CITY)))
        assertFalse(HighlightPriority.appliesTo(plan(DefaultPresets.DAILY)))
        assertFalse(HighlightPriority.appliesTo(plan(DefaultPresets.MOON)))
        assertFalse(HighlightPriority.appliesTo(plan(DefaultPresets.CINEMATIC_NIGHT)))
    }
}
