package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShootingModeTest {

    @Test
    fun `built-in presets open in the matching mode`() {
        assertEquals(ShootingMode.PHOTO, ShootingMode.of(DefaultPresets.DAILY))
        assertEquals(ShootingMode.NIGHT, ShootingMode.of(DefaultPresets.ALL.first { it.extension == ExtensionKind.NIGHT }))
        assertEquals(ShootingMode.PORTRAIT, ShootingMode.of(DefaultPresets.ALL.first { it.extension == ExtensionKind.BOKEH }))
        assertEquals(ShootingMode.PRO, ShootingMode.of(DefaultPresets.ALL.first { it.photoFormat.includesRaw }))
    }

    @Test
    fun `extension modes are hidden when the vendor does not expose them`() {
        val modes = ShootingMode.available(setOf(ExtensionKind.NIGHT))
        assertTrue(ShootingMode.NIGHT in modes)
        assertFalse(ShootingMode.PORTRAIT in modes)
    }

    @Test
    fun `photo mode clears manual exposure and extensions`() {
        val pro = DefaultPresets.DAILY.copy(extension = ExtensionKind.NIGHT, exposure = ExposureSettings(iso = 100, shutterNanos = 1_000_000))
        val photo = ShootingMode.PHOTO.applyTo(pro)
        assertEquals(ExtensionKind.NONE, photo.extension)
        assertFalse(photo.exposure.isManual)
    }

    @Test
    fun `pro keeps manual values`() {
        val manual = DefaultPresets.DAILY.copy(exposure = ExposureSettings(iso = 100, shutterNanos = 1_000_000))
        assertEquals(manual.exposure, ShootingMode.PRO.applyTo(manual).exposure)
    }

    @Test
    fun `beauty mode uses face retouch with a light default strength`() {
        val beauty = ShootingMode.BEAUTY.applyTo(DefaultPresets.DAILY)
        assertEquals(ExtensionKind.FACE_RETOUCH, beauty.extension)
        assertEquals(ShootingMode.DEFAULT_BEAUTY_STRENGTH, beauty.options.extensionStrength)
        assertEquals(ShootingMode.BEAUTY, ShootingMode.of(beauty))
        assertEquals(ShootingMode.BEAUTY, ShootingMode.of(DefaultPresets.SELFIE_BEAUTY))
    }

    @Test
    fun `beauty keeps a strength the user already chose`() {
        val chosen = DefaultPresets.DAILY.copy(options = PresetOptions(extensionStrength = 75))
        assertEquals(75, ShootingMode.BEAUTY.applyTo(chosen).options.extensionStrength)
    }

    @Test
    fun `beauty is hidden without the face retouch extension`() {
        assertFalse(ShootingMode.BEAUTY in ShootingMode.available(setOf(ExtensionKind.NIGHT, ExtensionKind.BOKEH)))
        assertTrue(ShootingMode.BEAUTY in ShootingMode.available(setOf(ExtensionKind.FACE_RETOUCH)))
    }
}
