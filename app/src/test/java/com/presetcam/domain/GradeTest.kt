package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeTest {
    @Test
    fun noLookAndNoFilterIsIdentity() {
        assertTrue(GradeParams.combine(Look.NONE, FilterSettings(), protectSkin = true).isIdentity)
        assertTrue(GradeParams.IDENTITY.isIdentity)
    }

    @Test
    fun zeroIntensityTurnsEveryLookAndFilterOff() {
        val heavy = FilterSettings(saturation = 1.8f, warmth = 0.7f, tint = -0.4f, vibrance = 0.5f, grain = 0.6f, monochrome = true, intensity = 0f)
        Look.entries.forEach { look ->
            assertTrue("$look", GradeParams.combine(look, heavy, protectSkin = true).isIdentity)
        }
    }

    @Test
    fun intensityScalesLinearly() {
        val full = GradeParams.combine(Look.GOLDEN, FilterSettings(warmth = 0.5f), protectSkin = false)
        val half = GradeParams.combine(Look.GOLDEN, FilterSettings(warmth = 0.5f, intensity = 0.5f), protectSkin = false)
        assertEquals((full.gains.r - 1f) / 2f, half.gains.r - 1f, 1e-5f)
        assertEquals(full.lutStrength / 2f, half.lutStrength, 1e-5f)
        val toned = GradeParams.combine(Look.TONED_MONO, FilterSettings(), protectSkin = false)
        val tonedHalf = GradeParams.combine(Look.TONED_MONO, FilterSettings(intensity = 0.5f), protectSkin = false)
        assertEquals(toned.split / 2f, tonedHalf.split, 1e-5f)
    }

    @Test
    fun strengthGoesTo150PercentForLooks() {
        val pushed = GradeParams.combine(Look.WARM_FILM, FilterSettings(intensity = 1.5f), protectSkin = true)
        assertEquals(Look.WARM_FILM, pushed.lut)
        assertEquals(1.5f, pushed.lutStrength, 1e-6f)
        val clamped = GradeParams.combine(Look.WARM_FILM, FilterSettings(intensity = 9f), protectSkin = true)
        assertEquals(FilterSettings.MAX_INTENSITY, clamped.lutStrength, 1e-6f)
        assertEquals(null, GradeParams.combine(Look.NATURAL, FilterSettings(intensity = 1.5f), protectSkin = true).lut)
    }

    @Test
    fun lookGrainComesWithTheLook() {
        assertTrue(GradeParams.combine(Look.WARM_FILM, FilterSettings(), protectSkin = true).grain > 0.05f)
        assertEquals(0f, GradeParams.combine(Look.WARM_FILM, FilterSettings(intensity = 0f), protectSkin = true).grain, 0f)
    }

    @Test
    fun warmthRaisesRedAndLowersBlue() {
        val warm = GradeParams.combine(Look.NONE, FilterSettings(warmth = 1f), protectSkin = false)
        assertTrue(warm.gains.r > 1f)
        assertTrue(warm.gains.b < 1f)
        val cool = GradeParams.combine(Look.NONE, FilterSettings(warmth = -1f), protectSkin = false)
        assertTrue(cool.gains.b > 1f)
    }

    @Test
    fun tintMovesGreen() {
        assertTrue(GradeParams.combine(Look.NONE, FilterSettings(tint = 1f), protectSkin = false).gains.g < 1f)
        assertTrue(GradeParams.combine(Look.NONE, FilterSettings(tint = -1f), protectSkin = false).gains.g > 1f)
    }

    @Test
    fun protectSkinSetsAFloorOnlyWhenTheGradeShiftsHues() {
        // A look's own skin handling is baked into its LUT; the shader mask only guards the user's own tweaks.
        val teal = GradeParams.combine(Look.TEAL_ORANGE, FilterSettings(), protectSkin = true)
        assertEquals(0f, teal.skinProtect, 0f)
        val tealWarmed = GradeParams.combine(Look.TEAL_ORANGE, FilterSettings(warmth = 0.4f), protectSkin = true)
        assertEquals(GradeParams.SKIN_PROTECT_DEFAULT, tealWarmed.skinProtect, 0f)
        val warmed = GradeParams.combine(Look.NONE, FilterSettings(warmth = 0.5f), protectSkin = true)
        assertEquals(GradeParams.SKIN_PROTECT_DEFAULT, warmed.skinProtect, 0f)
        val neutral = GradeParams.combine(Look.NONE, FilterSettings(saturation = 1.2f), protectSkin = true)
        assertEquals(0f, neutral.skinProtect, 0f)
        val off = GradeParams.combine(Look.TEAL_ORANGE, FilterSettings(warmth = 0.4f), protectSkin = false)
        assertEquals(0f, off.skinProtect, 0f)
        val mono = GradeParams.combine(Look.NONE, FilterSettings(monochrome = true, warmth = 0.5f), protectSkin = true)
        assertEquals(0f, mono.skinProtect, 0f)
    }

    @Test
    fun valuesStayInsideShaderRanges() {
        val extreme = FilterSettings(saturation = 9f, vibrance = 9f, warmth = 9f, tint = -9f, grain = 9f)
        Look.entries.forEach { look ->
            val p = GradeParams.combine(look, extreme, protectSkin = true)
            assertTrue(p.saturation in 0f..FilterSettings.MAX_SATURATION)
            assertTrue(p.vibrance in -1f..1f)
            assertTrue(p.grain in 0f..FilterSettings.MAX_GRAIN)
            assertTrue(p.gains.r in 0.8f..1.25f && p.gains.b in 0.8f..1.25f)
        }
    }

    @Test
    fun monochromeIsNotIdentity() {
        assertFalse(GradeParams.combine(Look.NONE, FilterSettings(monochrome = true), protectSkin = true).isIdentity)
    }
}
