package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BoundSessionTest {
    private val planned = listOf<PlanWarning>(PlanWarning.Underexposed(1.5f))

    @Test
    fun `a lower bound frame rate adds the fallback warning`() {
        val out = BoundSession.warnings(planned, plannedFps = 60, boundFps = 30, timeLapse = false)
        assertEquals(planned + PlanWarning.FpsFallback(60, 30), out)
    }

    @Test
    fun `the planned rate, photo mode and time-lapse add nothing`() {
        assertEquals(planned, BoundSession.warnings(planned, 60, 60, false))
        assertEquals(planned, BoundSession.warnings(planned, null, 30, false))
        assertEquals(planned, BoundSession.warnings(planned, 30, null, false))
        assertEquals(planned, BoundSession.warnings(planned, 30, 15, true))
    }

    @Test
    fun `the planner's own fallback is not repeated`() {
        val withFallback = planned + PlanWarning.FpsFallback(60, 30)
        assertEquals(withFallback, BoundSession.warnings(withFallback, 30, 30, false))
        assertEquals(withFallback, BoundSession.warnings(withFallback, 60, 30, false))
    }

    @Test
    fun `a higher rate than planned also warns (24 that runs at 30)`() {
        assertEquals(planned + PlanWarning.FpsFallback(24, 30), BoundSession.warnings(planned, 24, 30, false))
    }

    @Test
    fun `the recorder quality fallback is shown`() {
        val out = BoundSession.warnings(planned, 30, 30, false, plannedQuality = VideoQuality.UHD, boundQuality = BoundSession.qualityOf(2560, 1440))
        assertEquals(planned + PlanWarning.VideoQualityFallback(VideoQuality.UHD, VideoQuality.FHD), out)
        assertEquals(planned, BoundSession.warnings(planned, 30, 30, false, VideoQuality.FHD, BoundSession.qualityOf(1080, 1920)))
    }

    @Test
    fun `labels and recorded differences come from the real file`() {
        assertEquals("QHD", BoundSession.sizeLabel(2560, 1440))
        assertEquals("FHD", BoundSession.sizeLabel(1080, 1920))
        assertEquals("4K", BoundSession.sizeLabel(3840, 2160))
        // Smooth 60 that saved 30.01 fps.
        val diff = BoundSession.recordedDifferences(VideoQuality.FHD, 60, 1920, 1080, frames = 150, durationMs = 4998)
        assertEquals(listOf("saved at 30.0 fps instead of 60"), diff)
        assertEquals(emptyList<String>(), BoundSession.recordedDifferences(VideoQuality.UHD, 30, 3840, 2160, 140, 4665))
    }
}
