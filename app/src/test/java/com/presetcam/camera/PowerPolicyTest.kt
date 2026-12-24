package com.presetcam.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerPolicyTest {

    private fun reading(status: Int = 0, headroom: Float? = 0.3f, battery: Int? = 80, charging: Boolean = false, saver: Boolean = false) =
        PowerReading(status, headroom, battery, charging, saver)

    @Test
    fun `heat levels follow Android's thermal status`() {
        assertEquals(PowerLevel.NORMAL, PowerPolicy.target(reading(status = 0)).first)
        assertEquals(PowerLevel.NORMAL, PowerPolicy.target(reading(status = 1)).first)
        assertEquals(PowerLevel.SAVING to PowerCause.HEAT, PowerPolicy.target(reading(status = 2)))
        assertEquals(PowerLevel.COOLING, PowerPolicy.target(reading(status = 3, headroom = null)).first)
        assertEquals(PowerLevel.CRITICAL, PowerPolicy.target(reading(status = 4, headroom = null)).first)
        // A high forecast alone does nothing until the governor's guard has seen it hold.
        assertEquals(PowerLevel.NORMAL, PowerPolicy.target(reading(headroom = 0.99f)).first)
        assertEquals(PowerLevel.SAVING, PowerPolicy.target(reading(headroom = 0.99f), headroomGuard = true).first)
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
        // A low battery eases quietly: no note on every screen while saving power works.
        assertNull(PowerPolicy.plan(PowerLevel.SAVING, PowerCause.LOW_BATTERY, r, false, true).warning)
        assertNotNull(PowerPolicy.plan(PowerLevel.SAVING, PowerCause.LOW_BATTERY, r, false, false).warning)
        // "Near its heat limit" only from COOLING.
        assertNull(PowerPolicy.plan(PowerLevel.SAVING, PowerCause.HEAT, r, true, true).warning)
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
    fun `levels rise at once and fall one step per full cool-down`() {
        val g = PowerGovernor()
        assertEquals(PowerLevel.CRITICAL, g.update(reading(status = 4), 1_000L))
        // Cooler, but not for long enough.
        assertEquals(PowerLevel.CRITICAL, g.update(reading(status = 0), 2_000L))
        assertEquals(PowerLevel.CRITICAL, g.update(reading(status = 0), 61_000L))
        // 60 s of cooler readings: one step down, then another full minute for each further step.
        assertEquals(PowerLevel.COOLING, g.update(reading(status = 0), 62_000L))
        assertEquals(PowerLevel.COOLING, g.update(reading(status = 0), 100_000L))
        assertEquals(PowerLevel.SAVING, g.update(reading(status = 0), 122_000L))
        assertEquals(PowerLevel.NORMAL, g.update(reading(status = 0), 182_000L))
        assertEquals(PowerCause.NONE, g.cause)
    }

    @Test
    fun `one warm reading restarts the cool-down`() {
        val g = PowerGovernor()
        g.update(reading(status = 3), 0L)
        g.update(reading(status = 1), 10_000L)
        assertEquals(PowerLevel.COOLING, g.update(reading(status = 3), 50_000L))
        assertEquals(PowerLevel.COOLING, g.update(reading(status = 1), 60_000L))
        assertEquals(PowerLevel.COOLING, g.update(reading(status = 1), 115_000L))
        assertEquals(PowerLevel.SAVING, g.update(reading(status = 1), 120_000L))
    }

    @Test
    fun `the headroom guard needs a sustained high forecast and holds until it clearly drops`() {
        val g = PowerGovernor()
        assertEquals(PowerLevel.NORMAL, g.update(reading(headroom = 0.96f), 0L))
        assertEquals(PowerLevel.NORMAL, g.update(reading(headroom = 0.97f), 29_000L))
        // A dip below 0.95 before the 30 s restarts the timer.
        assertEquals(PowerLevel.NORMAL, g.update(reading(headroom = 0.93f), 29_500L))
        assertEquals(PowerLevel.NORMAL, g.update(reading(headroom = 0.96f), 30_000L))
        assertEquals(PowerLevel.NORMAL, g.update(reading(headroom = 0.96f), 59_000L))
        assertEquals(PowerLevel.SAVING, g.update(reading(headroom = 0.96f), 60_000L))
        assertTrue(g.headroomGuard)
        // Between 0.90 and 0.95 the guard holds; below 0.90 it releases, and the level follows after a minute.
        assertEquals(PowerLevel.SAVING, g.update(reading(headroom = 0.92f), 70_000L))
        assertTrue(g.headroomGuard)
        assertEquals(PowerLevel.SAVING, g.update(reading(headroom = 0.85f), 80_000L))
        assertFalse(g.headroomGuard)
        assertEquals(PowerLevel.NORMAL, g.update(reading(headroom = 0.85f), 140_000L))
    }

    @Test
    fun `low battery keeps saving until it's clearly back`() {
        val g = PowerGovernor()
        assertEquals(PowerLevel.SAVING, g.update(reading(battery = 15), 0L))
        assertEquals(PowerLevel.SAVING, g.update(reading(battery = 17), 120_000L))
        assertEquals(PowerLevel.SAVING, g.update(reading(battery = 25), 121_000L))
        assertEquals(PowerLevel.NORMAL, g.update(reading(battery = 25), 181_000L))
    }

    /**
     * Every power transition logged on the 21-22 Dec test day (thermal status, headroom): the old
     * guard switched 51 times though the phone never passed status 1. Held for ten minutes each, none
     * of these readings may move the level now.
     */
    @Test
    fun `none of the recorded transitions of the test day change the level`() {
        val recorded = listOf(
            0 to 0.71f, 1 to 0.8583577f, 1 to 0.7554929f, 1 to 0.9057144f, 0 to 0.6966667f, 0 to 0.72756284f,
            0 to 0.7033183f, 1 to 0.859898f, 1 to 0.8511101f, 1 to 0.7577962f, 1 to 0.85476047f, 1 to 0.76884043f,
            0 to 0.7733334f, 0 to 0.7533333f, 0 to 0.72333336f, 0 to 0.61860096f, 0 to 0.7168064f, 0 to 0.7032815f,
            0 to 0.8549179f, 0 to 0.75785714f, 1 to 0.87939477f, 0 to 0.7266666f, 0 to 0.7910641f, 1 to 0.8515742f,
            1 to 0.88451946f, 1 to 0.79f, 1 to 0.8466667f, 1 to 0.8533333f, 1 to 0.87666667f, 0 to 0.721907f,
            0 to 0.75588596f, 0 to 0.7925859f, 0 to 0.71894974f, 1 to 0.8262043f, 1 to 0.8539613f, 1 to 0.84784853f,
            1 to 0.85297966f, 1 to 0.85179f, 1 to 0.84014106f, 1 to 0.85906297f, 1 to 0.86174f, 1 to 0.8472289f,
            1 to 0.82016426f, 1 to 0.8155375f, 1 to 0.8055651f, 1 to 0.77507085f, 1 to 0.81666666f, 1 to 0.77985257f,
            1 to 0.7950277f, 1 to 0.85195976f, 0 to 0.7135194f,
        )
        assertEquals(51, recorded.size)
        val g = PowerGovernor()
        var now = 0L
        recorded.forEach { (status, headroom) ->
            repeat(120) {
                now += 5_000L
                assertEquals("status $status headroom $headroom", PowerLevel.NORMAL, g.update(reading(status = status, headroom = headroom, battery = 50), now))
            }
        }
    }

    @Test
    fun `a warm phone shows no viewfinder note, a hot one does`() {
        // The viewfinder shows the plan's warning, else the thermal level's (CameraScreen).
        fun shown(status: Int, level: ThermalLevel, enabled: Boolean): String? {
            val r = reading(status = status, headroom = null)
            val (lvl, cause) = PowerPolicy.target(r)
            return PowerPolicy.plan(lvl, cause, r, recording = false, enabled = enabled).warning ?: level.warning
        }
        assertNull(shown(1, ThermalLevel.LIGHT, enabled = true))
        assertNull(shown(2, ThermalLevel.MODERATE, enabled = true))
        assertNull(shown(2, ThermalLevel.MODERATE, enabled = false))
        assertNotNull(shown(3, ThermalLevel.SEVERE, enabled = true))
        assertNotNull(shown(4, ThermalLevel.CRITICAL, enabled = false))
        // No 8K on any phone PresetCam knows of, so no note names it.
        ThermalLevel.entries.forEach { assertFalse(it.warning.orEmpty().contains("8K")) }
    }
}
