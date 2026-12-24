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

    @Test
    fun portraitKeepsTheRetouchPreviewReadyAndShowsOnlyColoursThePhotoGets() {
        val portrait = DefaultPresets.DAILY.copy(extension = ExtensionKind.BOKEH, look = Look.GOLDEN)
        // Ready even with retouching off, so the first move of a face tool needs no camera restart.
        assertTrue(FilterSupport.previewsRetouch(portrait))
        assertTrue(FilterSupport.active(portrait, hlgVideo = false))
        // The phone's Portrait photo keeps its own colours, so the viewfinder shows no look.
        val shown = FilterSupport.viewGrade(portrait, protectSkin = true, gradeVendorPhotos = false)
        assertFalse(shown.lutOn)
        // Graded after capture when asked: the viewfinder then shows the look too.
        assertTrue(FilterSupport.viewGrade(portrait, protectSkin = true, gradeVendorPhotos = true).lutOn)
    }

    @Test
    fun faceToolsFollowTheRetouchSliders() {
        val retouch = com.presetcam.domain.retouch.RetouchSettings(enabled = true, underEye = 40, eyes = 20, teeth = 10, slimFace = 50, enlargeEyes = 30)
        val face = FilterSupport.grade(DefaultPresets.DAILY.copy(retouch = retouch), protectSkin = true).face
        assertEquals(0.4f, face.underEye, 0.001f)
        assertEquals(0.5f, face.slim, 0.001f)
        assertEquals(0.3f, face.bigEyes, 0.001f)
        // Retouching off: no face tool, and the plain preset needs no GPU stage.
        assertTrue(FilterSupport.grade(DefaultPresets.DAILY.copy(retouch = retouch.copy(enabled = false)), protectSkin = true).face.isOff)
        assertFalse(FilterSupport.previewsRetouch(DefaultPresets.DAILY))
        // A face tool alone makes the shader run.
        assertFalse(GradeParams.combine(Look.NONE, FilterSettings(), protectSkin = false, face = FaceTools(teeth = 0.2f)).isIdentity)
    }
}
