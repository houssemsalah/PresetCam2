package com.presetcam.domain

import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RetouchStyle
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
    fun `beauty mode turns on PresetCam's own retouch, not the vendor extension`() {
        val beauty = ShootingMode.BEAUTY.applyTo(DefaultPresets.DAILY)
        assertEquals(ExtensionKind.NONE, beauty.extension)
        assertTrue(beauty.retouch.enabled)
        assertEquals(ShootingMode.BEAUTY, ShootingMode.of(beauty))
        assertEquals(ShootingMode.BEAUTY, ShootingMode.of(DefaultPresets.SELFIE_BEAUTY))
        assertEquals(ShootingMode.BEAUTY, ShootingMode.of(DefaultPresets.BEAUTY_PORTRAIT))
    }

    @Test
    fun `beauty keeps the user's retouch values and other modes switch retouch off`() {
        val chosen = DefaultPresets.DAILY.copy(retouch = RetouchSettings.of(RetouchStyle.GLAM).copy(enabled = false, teeth = 5))
        val beauty = ShootingMode.BEAUTY.applyTo(chosen)
        assertEquals(5, beauty.retouch.teeth)
        assertEquals(RetouchStyle.GLAM, beauty.retouch.style)
        ShootingMode.entries.filter { it != ShootingMode.BEAUTY }.forEach { mode ->
            assertFalse("$mode", mode.applyTo(beauty).retouch.enabled)
        }
    }

    @Test
    fun `beauty works on every phone because it needs no vendor extension`() {
        assertTrue(ShootingMode.BEAUTY in ShootingMode.available(emptySet()))
    }

    @Test
    fun `beauty previews the retouch on the viewfinder`() {
        val beauty = ShootingMode.BEAUTY.applyTo(DefaultPresets.DAILY)
        assertTrue(FilterSupport.grade(beauty, protectSkin = true).skinSmooth > 0f)
        assertTrue(FilterSupport.active(beauty, hlgVideo = false))
        assertEquals(0f, FilterSupport.grade(DefaultPresets.DAILY, protectSkin = true).skinSmooth)
    }

    @Test
    fun `panorama is a plain auto photo session on every phone and never opens by itself`() {
        val pro = DefaultPresets.DAILY.copy(extension = ExtensionKind.NIGHT, photoFormat = PhotoFormat.RAW, exposure = ExposureSettings(iso = 100, shutterNanos = 1_000_000))
        val pano = ShootingMode.PANORAMA.applyTo(pro)
        assertEquals(CaptureMode.PHOTO, pano.mode)
        assertEquals(ExtensionKind.NONE, pano.extension)
        assertEquals(PhotoFormat.JPEG, pano.photoFormat)
        assertFalse(pano.exposure.isManual)
        assertTrue(ShootingMode.PANORAMA in ShootingMode.available(emptySet()))
        DefaultPresets.ALL.forEach { assertTrue(ShootingMode.of(it) != ShootingMode.PANORAMA) }
    }

    @Test
    fun `slow motion opens at 240 fps full HD without sound and keeps a slow rate already chosen`() {
        val slow = ShootingMode.SLOW_MOTION.applyTo(DefaultPresets.DAILY)
        assertEquals(CaptureMode.VIDEO, slow.mode)
        assertEquals(ShootingMode.SLOW_MOTION_FPS, slow.video.fps)
        assertEquals(VideoQuality.FHD, slow.video.quality)
        assertFalse(slow.video.audio)
        assertFalse(slow.exposure.isManual)
        assertEquals(ShootingMode.SLOW_MOTION, ShootingMode.of(slow))
        assertEquals(120, ShootingMode.SLOW_MOTION.applyTo(DefaultPresets.SLOW_MO_120).video.fps)
        assertEquals(ShootingMode.SLOW_MOTION, ShootingMode.of(DefaultPresets.SLOW_MO_240))
        assertEquals(ShootingMode.SLOW_MOTION, ShootingMode.of(DefaultPresets.SLOW_MO_120))
    }

    @Test
    fun `video and pro video leave slow motion at a normal rate with sound`() {
        val slow = ShootingMode.SLOW_MOTION.applyTo(DefaultPresets.DAILY)
        listOf(ShootingMode.VIDEO, ShootingMode.PRO_VIDEO).forEach { mode ->
            val video = mode.applyTo(slow).video
            assertEquals("$mode", 30, video.fps)
            assertTrue("$mode", video.audio)
        }
        assertTrue(ShootingMode.SLOW_MOTION.isVideo)
    }

    @Test
    fun `slow motion only shows on a camera with high-speed video`() {
        assertTrue(ShootingMode.SLOW_MOTION in ShootingMode.available(emptySet()))
        assertFalse(ShootingMode.SLOW_MOTION in ShootingMode.available(emptySet(), highSpeed = false))
        assertTrue(ShootingMode.VIDEO in ShootingMode.available(emptySet(), highSpeed = false))
    }
}
