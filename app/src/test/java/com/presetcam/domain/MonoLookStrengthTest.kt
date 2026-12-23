package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MonoLookStrengthTest {
    private fun chroma(look: Look, strength: Float, monochrome: Boolean = false): Float {
        val grade = GradeParams.combine(look, FilterSettings(intensity = strength, monochrome = monochrome), protectSkin = false)
            .copy(grain = 0f)
        val px = floatArrayOf(0.8f, 0.3f, 0.2f)
        GradeCpu.shade(grade, 8, 8, 0f, px, 4, 4)
        return maxOf(abs(px[0] - px[1]), abs(px[1] - px[2]), abs(px[0] - px[2]))
    }

    @Test
    fun `a black-and-white look fades from colour as its strength goes down`() {
        for (look in listOf(Look.MONO_RED, Look.TONED_MONO)) {
            val full = GradeParams.combine(look, FilterSettings(), protectSkin = false)
            assertEquals(1f, full.monoAmount, 0f)
            assertEquals(0.5f, GradeParams.combine(look, FilterSettings(intensity = 0.5f), protectSkin = false).monoAmount, 1e-6f)
            assertEquals("pushed past 100% it stays fully black and white", 1f,
                GradeParams.combine(look, FilterSettings(intensity = 1.3f), protectSkin = false).monoAmount, 0f)
        }
        val half = chroma(Look.MONO_RED, 0.5f)
        val whole = chroma(Look.MONO_RED, 1f)
        assertTrue("50% keeps some colour ($half)", half > 0.1f)
        assertTrue("100% has none left beyond toning ($whole)", whole < 0.02f)
    }

    @Test
    fun `the Monochrome switch is always fully black and white`() {
        assertEquals(1f, GradeParams.combine(Look.NONE, FilterSettings(monochrome = true, intensity = 0.4f), protectSkin = false).monoAmount, 0f)
        assertEquals(0f, GradeParams.combine(Look.NONE, FilterSettings(), protectSkin = false).monoAmount, 0f)
    }
}
