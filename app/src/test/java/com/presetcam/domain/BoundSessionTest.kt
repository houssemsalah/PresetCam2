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
}
