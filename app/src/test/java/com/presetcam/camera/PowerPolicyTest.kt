package com.presetcam.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PowerPolicyTest {

    private fun reading(status: Int = 0, headroom: Float? = 0.3f, battery: Int? = 80, charging: Boolean = false, saver: Boolean = false) =
        PowerReading(status, headroom, battery, charging, saver)

    @Test
    fun `the forecast acts before Android throttles`() {
        assertEquals(PowerLevel.NORMAL, PowerPolicy.target(reading(headroom = 0.5f)).first)
        assertEquals(PowerLevel.SAVING to PowerCause.HEAT, PowerPolicy.target(reading(headroom = 0.72f)))
        assertEquals(PowerLevel.COOLING, PowerPolicy.target(reading(headroom = 0.9f)).first)
        assertEquals(PowerLevel.CRITICAL, PowerPolicy.target(reading(headroom = 1.02f)).first)
        // Without a forecast the status still counts.
        assertEquals(PowerLevel.COOLING, PowerPolicy.target(reading(status = 3, headroom = null)).first)
        assertEquals(PowerLevel.CRITICAL, PowerPolicy.target(reading(status = 4, headroom = null)).first)
    }

    @Test
    fun `low battery and battery saver save power, charging doesn't`() {
        assertEquals(PowerLevel.SAVING to PowerCause.LOW_BATTERY, PowerPolicy.target(reading(battery = 12)))
        assertEquals(PowerLevel.NORMAL, PowerPolicy.target(reading(battery = 12, charging = true)).first)
        assertEquals(PowerLevel.SAVING to PowerCause.BATTERY_SAVER, PowerPolicy.target(reading(saver = true)))
    }

    @Test
    fun `plans ease the viewfinder and Smart Auto step by step`() {
        val r = reading()
        assertEquals(PowerPlan(), PowerPolicy.plan(PowerLevel.NORMAL, PowerCause.NONE, r, recording = false, enabled = true))
        assertEquals(30, PowerPolicy.plan(PowerLevel.SAVING, PowerCause.HEAT, r, false, true).previewFpsCap)
        assertEquals(24, PowerPolicy.plan(PowerLevel.COOLING, PowerCause.HEAT, r, false, true).previewFpsCap)
        val critical = PowerPolicy.plan(PowerLevel.CRITICAL, PowerCause.HEAT, r, false, true)
        assertEquals(15, critical.previewFpsCap)
        assertEquals(0, critical.sceneLabelEvery)
        assertEquals(4, critical.frameSampleScale)
        assertNull(PowerPolicy.plan(PowerLevel.SAVING, PowerCause.BATTERY_SAVER, r, false, true).warning)
    }

    @Test
    fun `turned off, only the warning stays`() {
        val plan = PowerPolicy.plan(PowerLevel.COOLING, PowerCause.HEAT, reading(), recording = true, enabled = false)
        assertNull(plan.previewFpsCap)
        assertEquals(PowerPolicy.NORMAL_LABEL_EVERY, plan.sceneLabelEvery)
        assertNotNull(plan.warning)
        assertEquals("Phone is near its heat limit: recording may stop soon", plan.warning)
    }

    @Test
    fun `levels rise at once and fall one step after the cool-down`() {
        val g = PowerGovernor(0L)
        assertEquals(PowerLevel.CRITICAL, g.update(reading(headroom = 1.1f), 1_000L))
        // Cooler, but not for long enough.
        assertEquals(PowerLevel.CRITICAL, g.update(reading(headroom = 0.4f), 30_000L))
        // Long enough: one step down at a time.
        assertEquals(PowerLevel.COOLING, g.update(reading(headroom = 0.4f), 62_000L))
        assertEquals(PowerLevel.COOLING, g.update(reading(headroom = 0.4f), 100_000L))
        assertEquals(PowerLevel.SAVING, g.update(reading(headroom = 0.4f), 123_000L))
        assertEquals(PowerLevel.NORMAL, g.update(reading(headroom = 0.4f), 184_000L))
        assertEquals(PowerCause.NONE, g.cause)
    }

    @Test
    fun `a reading just under the threshold doesn't step down`() {
        val g = PowerGovernor(0L)
        g.update(reading(headroom = 0.86f), 0L)
        assertEquals(PowerLevel.COOLING, g.update(reading(headroom = 0.82f), 120_000L))
        assertEquals(PowerLevel.SAVING, g.update(reading(headroom = 0.75f), 121_000L))
    }

    @Test
    fun `low battery keeps saving until it's clearly back`() {
        val g = PowerGovernor(0L)
        assertEquals(PowerLevel.SAVING, g.update(reading(battery = 15), 0L))
        assertEquals(PowerLevel.SAVING, g.update(reading(battery = 17), 120_000L))
        assertEquals(PowerLevel.NORMAL, g.update(reading(battery = 25), 121_000L))
    }
}
