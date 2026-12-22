package com.presetcam.domain.capture

import com.presetcam.domain.ManualExposure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BracketPlannerTest {
    // S25 Ultra main camera: ISO 50-3200, 1/100000 s to 0.25 s.
    private val limits = ExposureLimits(50..3200, 10_000L..255_000_000L, BracketPlanner.HANDHELD_SLOWEST_NANOS)
    private val daylight = ManualExposure(50, 1_000_000L) // ISO 50, 1/1000 s

    @Test
    fun hdrBracketChangesShutterFirst() {
        val frames = BracketPlanner.plan(daylight, listOf(0f, -2f, 1f), limits)
        assertEquals(ManualExposure(50, 1_000_000L), frames[0].exposure)
        assertEquals(ManualExposure(50, 250_000L), frames[1].exposure)
        assertEquals(ManualExposure(50, 2_000_000L), frames[2].exposure)
        assertEquals(-2f, frames[1].ev, 0.01f)
        assertEquals(1f, frames[2].ev, 0.01f)
    }

    @Test
    fun brighterFrameMovesToIsoAtTheHandheldLimit() {
        val dim = ManualExposure(400, 40_000_000L) // 1/25 s
        val plus = BracketPlanner.frame(dim, 1f, limits)
        assertEquals(50_000_000L, plus.exposure.shutterNanos)
        assertEquals(640, plus.exposure.iso)
        assertEquals(1f, plus.ev, 0.02f)
    }

    @Test
    fun limitsCutTheStepAndReportTheRealStops() {
        val dark = ManualExposure(3200, 100_000_000L)
        val plus = BracketPlanner.frame(dark, 2f, limits)
        // Neither the shutter (metered already slower than the hand limit) nor ISO can rise.
        assertEquals(ManualExposure(3200, 100_000_000L), plus.exposure)
        assertEquals(0f, plus.ev, 0.01f)
        val bright = ManualExposure(50, 20_000L)
        val minus = BracketPlanner.frame(bright, -2f, limits)
        assertEquals(10_000L, minus.exposure.shutterNanos)
        assertEquals(50, minus.exposure.iso)
        assertEquals(-1f, minus.ev, 0.01f)
    }

    @Test
    fun aebOrderStartsWithTheMeteredFrame() {
        assertEquals(listOf(0f, -1f, 1f), BracketPlanner.aebStops(3))
        assertEquals(listOf(0f, -1f, 1f, -2f, 2f, -3f, 3f), BracketPlanner.aebStops(7))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aebNeedsAnOddCount() {
        BracketPlanner.aebStops(4)
    }

    @Test
    fun autoIsoCapSlowsTheShutterThenGoesDarker() {
        val night = ManualExposure(3200, 20_000_000L) // 1/50 s at ISO 3200
        val capped = BracketPlanner.limitAutoIso(night, 800, limits)!!
        assertEquals(800, capped.iso)
        assertEquals(50_000_000L, capped.shutterNanos) // stopped at 1/20 s, so darker than metered
        assertTrue(capped.stopsFrom(night) < -0.5f)
        val fits = ManualExposure(200, 10_000_000L)
        assertNull(BracketPlanner.limitAutoIso(fits, 800, limits))
    }

    @Test
    fun bothLimitsHoldWhenIsoIsCappedAndTheMeteredShutterIsTooSlow() {
        // R4b (D4): ISO 343 at 30 ms, cap ISO 200, slowest 1/125 s. The old clamp kept 30 ms.
        val metered = ManualExposure(343, 30_000_000L)
        val limited = BracketPlanner.limitAutoIso(metered, 200, limits.copy(slowestNanos = 8_000_000L))!!
        assertEquals(200, limited.iso)
        assertEquals(8_000_000L, limited.shutterNanos)
        // The remainder goes into a darker photo: log2(343 * 30 / (200 * 8)) = 2.7 stops.
        assertEquals(-2.68f, limited.stopsFrom(metered), 0.02f)
    }

    @Test
    fun slowestShutterLimitRaisesIso() {
        val slow = ManualExposure(400, 100_000_000L) // 1/10 s
        val fixed = BracketPlanner.limitAutoIso(slow, null, limits)!!
        assertEquals(50_000_000L, fixed.shutterNanos)
        assertEquals(800, fixed.iso)
        assertEquals(0f, fixed.stopsFrom(slow), 0.01f)
    }

    @Test
    fun longExposureStretchesFramesWithoutBrightening() {
        val dusk = ManualExposure(800, 10_000_000L) // 1/100 s at ISO 800
        val frame = BracketPlanner.stretch(dusk, BracketPlanner.LONG_HANDHELD_NANOS, limits)
        assertEquals(100_000_000L, frame.shutterNanos)
        assertEquals(80, frame.iso)
        assertEquals(0f, frame.stopsFrom(dusk), 0.02f)
        val daylight = ManualExposure(50, 1_000_000L)
        assertEquals(daylight, BracketPlanner.stretch(daylight, BracketPlanner.LONG_HANDHELD_NANOS, limits))
    }

    @Test
    fun astroUsesTheLongestFrameAndReportsTheDeficit() {
        val sky = ManualExposure(3200, 2_000_000_000L) // what a 2 s exposure would need
        val frame = BracketPlanner.astro(sky, limits)
        assertEquals(255_000_000L, frame.shutterNanos)
        assertEquals(3200, frame.iso)
        assertEquals(BracketPlanner.ASTRO_MAX_GAIN_STOPS, BracketPlanner.astroGainStops(frame, sky), 0f)
        val brightSky = ManualExposure(400, 100_000_000L)
        assertEquals(0f, BracketPlanner.astroGainStops(BracketPlanner.astro(brightSky, limits), brightSky), 0.02f)
    }
}
