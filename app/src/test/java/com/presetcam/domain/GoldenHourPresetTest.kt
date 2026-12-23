package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoldenHourPresetTest {
    @Test
    fun `golden hour uses a lighter golden look as its description and the preset list say`() {
        val preset = DefaultPresets.GOLDEN_HOUR
        assertEquals(Look.GOLDEN, preset.look)
        assertEquals(0.6f, preset.filter.intensity, 1e-6f)
        val full = GradeParams.combine(Look.GOLDEN, FilterSettings(), protectSkin = false)
        val light = GradeParams.combine(Look.GOLDEN, preset.filter, protectSkin = false)
        assertTrue("60% look must differ from the full look", full != light)
    }
}
