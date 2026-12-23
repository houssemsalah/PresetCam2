package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeatStopTest {

    @Test
    fun aWarmPhoneKeepsRecording() {
        for (status in 0..3) assertNull("status $status", HeatStop.waitMs(status))
    }

    @Test
    fun criticalHeatStopsAfterAShortGrace() {
        assertEquals(HeatStop.CRITICAL_GRACE_MS, HeatStop.waitMs(4))
    }

    @Test
    fun emergencyAndShutdownStopAtOnce() {
        assertEquals(0L, HeatStop.waitMs(5))
        assertEquals(0L, HeatStop.waitMs(6))
    }
}
