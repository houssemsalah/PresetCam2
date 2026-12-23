package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AeFrameRateTest {
    /** A typical phone's list (Samsung S25 class). */
    private val phone = listOf(15 to 15, 15 to 30, 24 to 24, 24 to 30, 30 to 30, 7 to 30, 60 to 60)

    @Test
    fun noLimitChangesNothing() {
        assertNull(AeFrameRate.forSlowestShutter(0, phone))
    }

    @Test
    fun aLimitTheCameraCanHoldTakesTheLowestRateThatHoldsIt() {
        // 1/15 s: [15, 30] lets each frame expose up to 1/15 s and keeps a 30 fps preview.
        assertEquals(15 to 30, AeFrameRate.forSlowestShutter(15, phone))
        // 1/24 s: [24, 30] beats [24, 24] for the smoother preview.
        assertEquals(24 to 30, AeFrameRate.forSlowestShutter(24, phone))
        assertEquals(30 to 30, AeFrameRate.forSlowestShutter(30, phone))
        assertEquals(60 to 60, AeFrameRate.forSlowestShutter(50, phone))
    }

    @Test
    fun aFasterLimitGetsTheClosestRangeTheCameraHas() {
        // 1/125 s can not be a frame rate: [30, 30] holds exposures to 1/30 s (a fixed 60 fps viewfinder
        // would only cost power), and the still is held to 1/125 s at the shutter.
        assertEquals(30 to 30, AeFrameRate.forSlowestShutter(125, phone))
        assertEquals(30 to 30, AeFrameRate.forSlowestShutter(125, listOf(15 to 30, 30 to 30)))
    }

    @Test
    fun lowLightRangesAreNeverChosen() {
        assertNull(AeFrameRate.forSlowestShutter(125, listOf(3 to 30, 7 to 30)))
        assertEquals(15 to 30, AeFrameRate.forSlowestShutter(10, listOf(7 to 30, 15 to 30)))
    }

    @Test
    fun theHeatOrBatteryCapAlwaysWins() {
        // Capped at 24 fps: 1/30 s can not be held without lifting the cap, so the closest under it.
        assertEquals(24 to 24, AeFrameRate.forSlowestShutter(30, phone, maxFps = 24))
        assertEquals(15 to 15, AeFrameRate.forSlowestShutter(15, phone, maxFps = 15))
        assertNull(AeFrameRate.forSlowestShutter(30, listOf(30 to 30, 60 to 60), maxFps = 15))
    }

    @Test
    fun brokenRangesAreIgnored() {
        assertEquals(30 to 30, AeFrameRate.forSlowestShutter(30, listOf(30 to 15, 30 to 30)))
    }

    @Test
    fun manualVideoKeepsTheBoundFrameRate() {
        // R-021: 1/250 s at 24 and 60 fps must not run at 30 fps.
        val fast = 4_000_000L
        assertEquals(41_666_666L, AeFrameRate.manualFrameDurationNs(fast, 24))
        assertEquals(16_666_666L, AeFrameRate.manualFrameDurationNs(fast, 60))
        assertEquals(33_333_333L, AeFrameRate.manualFrameDurationNs(fast, null))
        // A shutter slower than a frame stretches the frame.
        assertEquals(50_000_000L, AeFrameRate.manualFrameDurationNs(50_000_000L, 60))
    }
}
