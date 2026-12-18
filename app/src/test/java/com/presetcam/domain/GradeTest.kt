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
        val full = GradeParams.combine(Look.GOLDEN, FilterSettings(), protectSkin = false)
        val half = GradeParams.combine(Look.GOLDEN, FilterSettings(intensity = 0.5f), protectSkin = false)
        assertEquals((full.gains.r - 1f) / 2f, half.gains.r - 1f, 1e-5f)
        assertEquals(full.split / 2f, half.split, 1e-5f)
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
        val teal = GradeParams.combine(Look.TEAL_ORANGE, FilterSettings(), protectSkin = true)
        assertEquals(maxOf(Look.TEAL_ORANGE.grade.skinProtect, GradeParams.SKIN_PROTECT_DEFAULT), teal.skinProtect, 0f)
        val warmed = GradeParams.combine(Look.NONE, FilterSettings(warmth = 0.5f), protectSkin = true)
        assertEquals(GradeParams.SKIN_PROTECT_DEFAULT, warmed.skinProtect, 0f)
        val neutral = GradeParams.combine(Look.NONE, FilterSettings(saturation = 1.2f), protectSkin = true)
        assertEquals(0f, neutral.skinProtect, 0f)
        val off = GradeParams.combine(Look.TEAL_ORANGE, FilterSettings(), protectSkin = false)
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
