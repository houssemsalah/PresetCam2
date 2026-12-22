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
        // 1/125 s can not be a frame rate here: [60, 60] holds exposures to 1/60 s, and the still is
        // held to 1/125 s at the shutter.
        assertEquals(60 to 60, AeFrameRate.forSlowestShutter(125, phone))
        assertEquals(30 to 30, AeFrameRate.forSlowestShutter(125, listOf(15 to 30, 30 to 30)))
    }

    @Test
    fun lowLightRangesAreNeverChosen() {
        assertNull(AeFrameRate.forSlowestShutter(125, listOf(3 to 30, 7 to 30)))
        assertEquals(15 to 30, AeFrameRate.forSlowestShutter(10, listOf(7 to 30, 15 to 30)))
    }

    @Test
    fun brokenRangesAreIgnored() {
        assertEquals(30 to 30, AeFrameRate.forSlowestShutter(30, listOf(30 to 15, 30 to 30)))
    }
}
