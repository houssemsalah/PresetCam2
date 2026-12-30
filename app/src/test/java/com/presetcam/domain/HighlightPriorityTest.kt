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

    /**
     * PRE-SHOT-21 as the viewfinder sees it: a face in the middle tones and a white wall behind it,
     * [clipped] of the frame at 255 and [nearWhite] more just under it (levels 228-249).
     */
    private fun portrait(clipped: Float, nearWhite: Float = 0f): Histogram {
        val counts = FloatArray(Histogram.BIN_COUNT)
        val mids = 1f - clipped - nearWhite
        for (i in 20 until 44) counts[i] = mids / 24f
        for (i in 57 until 62) counts[i] = nearWhite / 5f
        counts[62] += clipped / 2f
        counts[63] += clipped / 2f
        val peak = counts.max()
        return Histogram(counts.map { it / peak }, clippedHighlights = clipped, clippedShadows = 0f)
    }

    private fun frontPlan(p: CameraPreset) = ExposurePlanner.plan(p, s25UltraFront(), SceneMetering(iso = 800, shutterNanos = 33_000_000L), PlanContext())

    @Test
    fun `front Portrait uses the portrait profile, night keeps its own`() {
        assertEquals(HighlightPriority.PORTRAIT, HighlightPriority.profileFor(frontPlan(DefaultPresets.SELFIE_PORTRAIT)))
        assertEquals(ExtensionKind.BOKEH, frontPlan(DefaultPresets.SELFIE_PORTRAIT).preset.extension)
        val rear = ExposurePlanner.plan(DefaultPresets.NIGHT_CITY, s25UltraRear(), SceneMetering(iso = 800, shutterNanos = 33_000_000L), PlanContext())
        assertEquals(HighlightPriority.NIGHT, HighlightPriority.profileFor(rear))
        assertNull(HighlightPriority.profileFor(frontPlan(DefaultPresets.SELFIE_MONO)))
    }

    @Test
    fun `a blown wall behind a face steps Portrait down to two thirds at most`() {
        val c = HighlightPriority.Controller(HighlightPriority.PORTRAIT)
        // 15% of PRE-SHOT-21 was at 255: far too much for the night rule, which reads it as the scene.
        repeat(2) { c.update(portrait(0.15f)) }
        assertEquals(-1, c.biasThirds)
        repeat(20) { c.update(portrait(0.15f)) }
        assertEquals(HighlightPriority.PORTRAIT_MAX_BIAS_THIRDS, c.biasThirds)
        val night = HighlightPriority.Controller(HighlightPriority.NIGHT)
        repeat(20) { night.update(portrait(0.15f)) }
        assertEquals(0, night.biasThirds)
    }

    @Test
    fun `Portrait holds while the wall would clip a third brighter, and comes back once it would not`() {
        val c = HighlightPriority.Controller(HighlightPriority.PORTRAIT)
        repeat(6) { c.update(portrait(0.15f)) }
        assertEquals(-2, c.biasThirds)
        // Stepped down, the wall sits just under white: nothing clips, but a third up would clip it again.
        repeat(10) { c.update(portrait(0f, nearWhite = 0.15f)) }
        assertEquals(-2, c.biasThirds)
        // The wall is gone from the frame (he turned around): exposure comes back.
        repeat(4) { c.update(portrait(0f)) }
        assertEquals(0, c.biasThirds)
    }

    @Test
    fun `a little clipping in a portrait, a lamp or a window corner, changes nothing`() {
        val c = HighlightPriority.Controller(HighlightPriority.PORTRAIT)
        repeat(10) { assertNull(c.update(portrait(0.012f))) }
        assertEquals(0, c.biasThirds)
    }
}
