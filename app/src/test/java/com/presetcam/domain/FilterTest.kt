package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterTest {
    @Test
    fun defaultFilterIsIdentityAndInactive() {
        assertTrue(FilterSettings().isIdentity)
        assertFalse(FilterSupport.active(DefaultPresets.DAILY, hlgVideo = false))
    }

    @Test
    fun anyChangeMakesTheFilterActive() {
        assertFalse(FilterSettings(monochrome = true).isIdentity)
        assertFalse(FilterSettings(saturation = 1.2f).isIdentity)
        assertFalse(FilterSettings(grain = 0.1f).isIdentity)
        assertFalse(FilterSettings(warmth = 0.2f).isIdentity)
        assertFalse(FilterSettings(tint = -0.2f).isIdentity)
        assertFalse(FilterSettings(vibrance = 0.2f).isIdentity)
    }

    @Test
    fun aLookAloneActivatesTheGpuStage() {
        assertTrue(FilterSupport.active(DefaultPresets.DAILY.copy(look = Look.GOLDEN), hlgVideo = false))
        assertFalse(FilterSupport.active(DefaultPresets.DAILY.copy(look = Look.NATURAL), hlgVideo = false))
        assertFalse(FilterSupport.active(DefaultPresets.DAILY.copy(look = Look.GOLDEN, filter = FilterSettings(intensity = 0f)), hlgVideo = false))
    }

    @Test
    fun normalizedClampsToShaderRanges() {
        val clamped = FilterSettings(saturation = 5f, grain = -1f, intensity = 3f).normalized()
        assertEquals(FilterSettings.MAX_INTENSITY, clamped.intensity, 0f)
        assertEquals(FilterSettings.MAX_SATURATION, clamped.saturation, 0f)
        assertEquals(0f, clamped.grain, 0f)
    }

    @Test
    fun extensionsRawOnlyAndHlgBlockTheFilter() {
        val mono = FilterSettings(monochrome = true)
        assertNotNull(FilterSupport.blockReason(DefaultPresets.NIGHT.copy(filter = mono), hlgVideo = false))
        assertNotNull(FilterSupport.blockReason(DefaultPresets.DAILY.copy(photoFormat = PhotoFormat.RAW, filter = mono), hlgVideo = false))
        assertNotNull(FilterSupport.blockReason(DefaultPresets.CINEMATIC_MONO, hlgVideo = true))
        assertNull(FilterSupport.blockReason(DefaultPresets.CINEMATIC_MONO, hlgVideo = false))
        // RAW + JPEG: the JPEG is filtered, the DNG never is.
        assertNull(FilterSupport.blockReason(DefaultPresets.DAILY.copy(photoFormat = PhotoFormat.RAW_JPEG, filter = mono), hlgVideo = false))
    }

    @Test
    fun filterPresetsAreRunnable() {
        listOf(
            DefaultPresets.MONO_STREET, DefaultPresets.FILM_400, DefaultPresets.VIVID, DefaultPresets.MUTED,
            DefaultPresets.SELFIE_MONO, DefaultPresets.CINEMATIC_MONO, DefaultPresets.CINEMATIC_FILM,
        ).forEach { preset ->
            assertTrue(preset.name, FilterSupport.active(preset, hlgVideo = false))
            assertEquals(preset.name, preset.filter, preset.filter.normalized())
        }
    }

    @Test
    fun ultraHdrPausesOnlyWhenAGradedPhotoWouldUseIt() {
        val graded = DefaultPresets.DAILY.copy(look = Look.GOLDEN)
        assertNotNull(FilterSupport.ultraHdrOffReason(graded, ultraHdrWanted = true))
        assertNull(FilterSupport.ultraHdrOffReason(graded, ultraHdrWanted = false))
        assertNull(FilterSupport.ultraHdrOffReason(DefaultPresets.DAILY, ultraHdrWanted = true))
        assertNull(FilterSupport.ultraHdrOffReason(DefaultPresets.CINEMATIC_FILM, ultraHdrWanted = true))
    }
}
