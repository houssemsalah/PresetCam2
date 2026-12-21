package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCompatibilityTest {
    private val caps = s25UltraRear()

    @Test
    fun `no built-in contradicts itself`() {
        DefaultPresets.ALL.forEach { preset ->
            assertEquals(preset.name, emptyList<PresetConflict>(), PresetCompatibility.conflicts(preset))
        }
    }

    @Test
    fun `contradictions are found whatever the phone`() {
        val night = DefaultPresets.NIGHT
        assertEquals(listOf(PresetConflict.EXTENSION_WITH_RAW), PresetCompatibility.conflicts(night.copy(photoFormat = PhotoFormat.RAW_JPEG)))
        assertEquals(
            listOf(PresetConflict.EXTENSION_WITH_MANUAL, PresetConflict.MULTI_FRAME_WITH_EXTENSION),
            PresetCompatibility.conflicts(night.copy(exposure = ExposureSettings(iso = 100), multiFrame = MultiFrame.SMART)),
        )
        assertEquals(
            listOf(PresetConflict.MULTI_FRAME_WITH_RAW),
            PresetCompatibility.conflicts(DefaultPresets.DAILY.copy(photoFormat = PhotoFormat.RAW, multiFrame = MultiFrame.NIGHT)),
        )
        assertEquals(
            listOf(PresetConflict.HDR_MERGE_WITH_MANUAL),
            PresetCompatibility.conflicts(DefaultPresets.DAILY.copy(multiFrame = MultiFrame.HDR, exposure = ExposureSettings(shutterNanos = 4_000_000L))),
        )
        val slowMo = DefaultPresets.DAILY.copy(
            mode = CaptureMode.VIDEO,
            video = VideoSettings(quality = VideoQuality.FHD, fps = 240),
            options = PresetOptions(hdrVideo = true),
            exposure = ExposureSettings(iso = 400),
        )
        assertEquals(listOf(PresetConflict.SLOW_MOTION_WITH_HDR_VIDEO, PresetConflict.SLOW_MOTION_WITH_MANUAL), PresetCompatibility.conflicts(slowMo))
        assertEquals(
            listOf(PresetConflict.EXTENSION_ON_VIDEO),
            PresetCompatibility.conflicts(DefaultPresets.DAILY.copy(mode = CaptureMode.VIDEO, extension = ExtensionKind.BOKEH)),
        )
    }

    @Test
    fun `the RAW night stack is not a contradiction`() {
        assertTrue(PresetCompatibility.conflicts(DefaultPresets.TRIPOD_NIGHT_RAW).isEmpty())
    }

    @Test
    fun `import refuses only the contradictory presets`() {
        val good = DefaultPresets.DAILY.copy(id = "user.good", name = "Good")
        val bad = DefaultPresets.NIGHT.copy(id = "user.bad", name = "Bad", photoFormat = PhotoFormat.RAW)
        val screened = PresetCompatibility.screen(listOf(good, bad))
        assertEquals(listOf(good), screened.kept)
        assertEquals("Bad", screened.refused.single().presetName)
        assertEquals(PresetConflict.EXTENSION_WITH_RAW, screened.refused.single().conflicts.single())
    }

    @Test
    fun `hardware changes are listed and scene warnings are not`() {
        // 4K at 240 fps is not offered: the phone changes fps or quality, which the check reports.
        val video = DefaultPresets.DAILY.copy(mode = CaptureMode.VIDEO, video = VideoSettings(quality = VideoQuality.UHD, fps = 240))
        val report = PresetCompatibility.check(video, caps)
        assertFalse(report.blocked)
        assertTrue(report.adjustments.isNotEmpty())
        assertTrue(report.adjustments.all { it.isHardwareAdjustment })
        // Moon's shake and exposure warnings depend on the scene, not on the preset: not compatibility issues.
        val moon = PresetCompatibility.check(DefaultPresets.MOON, caps)
        assertTrue(moon.adjustments.none { it is PlanWarning.ShutterTooSlowHandheld || it is PlanWarning.Underexposed })
    }

    @Test
    fun `a preset with no camera yet still gets its contradictions checked`() {
        val report = PresetCompatibility.check(DefaultPresets.NIGHT.copy(photoFormat = PhotoFormat.RAW), caps = null)
        assertTrue(report.blocked)
        assertTrue(report.adjustments.isEmpty())
    }

    @Test
    fun `moon explains its dark sky and its crop before the shot`() {
        // At 1/640 s the Moon preset is faster than the 10x handheld limit, so no tripod caveat.
        val caveats = PresetCaveats.of(DefaultPresets.MOON, caps)
        assertEquals(2, caveats.size)
        assertTrue(caveats[0].contains("sunlit moon"))
        assertTrue(caveats[1].contains("crop"))
        val slow = DefaultPresets.MOON.copy(exposure = DefaultPresets.MOON.exposure.copy(shutterNanos = 4_000_000L))
        assertTrue(PresetCaveats.of(slow, caps).any { it.contains("1/250 s") && it.contains("tripod") })
        assertTrue(PresetCaveats.of(DefaultPresets.DAILY, caps).isEmpty())
    }

    @Test
    fun `zone focus warns when the lens reports distances only approximately`() {
        val approx = caps.copy(focusCalibration = FocusCalibration.APPROXIMATE)
        val calibrated = caps.copy(focusCalibration = FocusCalibration.CALIBRATED)
        assertTrue(PresetCaveats.of(DefaultPresets.STREET_ZONE, approx).any { it.contains("approximately") && it.contains("3.0 m") })
        assertTrue(PresetCaveats.of(DefaultPresets.STREET_ZONE, calibrated).none { it.contains("approximately") })
        assertTrue(approx.focusDistanceApproximate)
        assertFalse(calibrated.focusDistanceApproximate)
    }

    @Test
    fun `shutter labels read like a camera`() {
        assertEquals("1/250 s", PresetCaveats.shutterLabel(4_000_000L))
        assertEquals("0.5 s", PresetCaveats.shutterLabel(500_000_000L))
    }

    @Test
    fun `result risks are the warnings that change the photo`() {
        assertTrue(PlanWarning.Underexposed(3f).isResultRisk)
        assertTrue(PlanWarning.ShutterTooSlowHandheld(4_000_000L, 2_000_000L).isResultRisk)
        assertFalse(PlanWarning.RawUnsupported.isResultRisk)
    }
}
