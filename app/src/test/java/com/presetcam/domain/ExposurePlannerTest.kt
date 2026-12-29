package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExposurePlannerTest {

    private val caps = s25UltraRear()

    private inline fun <reified T : PlanWarning> ExposurePlan.has(): Boolean = warnings.any { it is T }

    @Test
    fun `daily preset plans cleanly with no warnings`() {
        val plan = ExposurePlanner.plan(DefaultPresets.DAILY, caps)
        assertTrue(plan.warnings.isEmpty())
        assertNull(plan.manual)
        assertEquals(DefaultPresets.DAILY, plan.preset)
    }

    @Test
    fun `every built-in preset resolves without changing its intent on S25 Ultra caps`() {
        DefaultPresets.ALL.forEach { preset ->
            val plan = ExposurePlanner.plan(preset, caps)
            assertEquals("${preset.name} mode", preset.mode, plan.preset.mode)
            // The S25 Ultra's extensions shoot at 1x only: a zoomed extension preset uses its lens instead (R24).
            val asked = preset.sessionKey().extension
            val zoomed = kotlin.math.abs(preset.zoomRatio - 1f) > 0.05f && asked !in caps.zoomableExtensions
            val expected = if (asked != ExtensionKind.NONE && zoomed) ExtensionKind.NONE else asked
            assertEquals("${preset.name} extension", expected, plan.preset.extension)
            assertEquals("${preset.name} format", preset.photoFormat, plan.preset.photoFormat)
        }
    }

    @Test
    fun `handheld minimum shutter is one over twice the focal length`() {
        assertEquals(20_833_333L, ExposurePlanner.handheldMinShutterNanos(24f)) // 1/48 s
        assertEquals(4_166_667L, ExposurePlanner.handheldMinShutterNanos(120f)) // 1/240 s
    }

    @Test(expected = IllegalArgumentException::class)
    fun `handheld rule rejects non-positive focal length`() {
        ExposurePlanner.handheldMinShutterNanos(0f)
    }

    @Test
    fun `tripod night RAW keeps ISO 100 and lengthens the shutter from metering`() {
        val metering = SceneMetering(iso = 100, shutterNanos = 200_000_000L)
        val plan = ExposurePlanner.plan(DefaultPresets.TRIPOD_NIGHT_RAW, caps, metering)
        val manual = plan.manual
        assertEquals(100, manual?.iso)
        assertEquals(200_000_000L, manual?.shutterNanos)
        assertFalse(plan.has<PlanWarning.ShutterTooSlowHandheld>())
        assertFalse(plan.has<PlanWarning.IsoAdapted>())
        assertEquals(FocusSetting.Infinity, plan.preset.focus)
    }

    @Test
    fun `tripod night on the locked main lens uses its own 255 ms limit`() {
        val metering = SceneMetering(iso = 3200, shutterNanos = 66_666_667L)
        val plan = ExposurePlanner.plan(DefaultPresets.TRIPOD_NIGHT_RAW, caps, metering)
        assertEquals("5", plan.lens?.id)
        assertEquals(255_000_000.0, plan.manual?.shutterNanos?.toDouble() ?: 0.0, 200_000.0)
        assertEquals(837, plan.manual?.iso)
        assertTrue(plan.has<PlanWarning.IsoAdapted>())
    }

    @Test
    fun `tripod night without a lens lock is held to the logical camera's 176 ms`() {
        val metering = SceneMetering(iso = 3200, shutterNanos = 66_666_667L)
        val plan = ExposurePlanner.plan(DefaultPresets.TRIPOD_NIGHT_RAW.copy(lens = LensChoice.AUTO), caps, metering)
        assertNull(plan.lens)
        assertEquals(176_000_000L, plan.manual?.shutterNanos)
        assertEquals(1212, plan.manual?.iso)
    }

    @Test
    fun `slow shutter handheld is warned`() {
        val preset = DefaultPresets.DAILY.copy(exposure = ExposureSettings(iso = 100, shutterNanos = 2_000_000_000L))
        val plan = ExposurePlanner.plan(preset, caps)
        assertTrue(plan.has<PlanWarning.ShutterTooSlowHandheld>())
    }

    @Test
    fun `people need 1 over 125 or faster`() {
        val preset = DefaultPresets.DAILY.copy(
            subject = SubjectHint.PEOPLE,
            onTripod = true,
            exposure = ExposureSettings(iso = 100, shutterNanos = 1_000_000_000L / 30),
        )
        val plan = ExposurePlanner.plan(preset, caps)
        assertTrue(plan.has<PlanWarning.ShutterTooSlowForPeople>())
    }

    @Test
    fun `iso above 400 on the main sensor is warned but not on telephoto`() {
        val main = DefaultPresets.DAILY.copy(exposure = ExposureSettings(iso = 800, shutterNanos = 1_000_000_000L / 250))
        assertTrue(ExposurePlanner.plan(main, caps).has<PlanWarning.IsoAboveMainSensorLimit>())
        val tele = main.copy(zoomRatio = 5f)
        assertFalse(ExposurePlanner.plan(tele, caps).has<PlanWarning.IsoAboveMainSensorLimit>())
    }

    @Test
    fun `action preset at 1 over 1000 and ISO 400 is clean`() {
        val plan = ExposurePlanner.plan(DefaultPresets.ACTION, caps)
        assertEquals(ManualExposure(400, 1_000_000L), plan.manual)
        assertTrue(plan.warnings.isEmpty())
    }

    @Test
    fun `iso-only manual derives shutter from metering keeping exposure constant`() {
        val preset = DefaultPresets.DAILY.copy(exposure = ExposureSettings(iso = 100), onTripod = true)
        val metering = SceneMetering(iso = 400, shutterNanos = 10_000_000L)
        val plan = ExposurePlanner.plan(preset, caps, metering)
        assertEquals(ManualExposure(100, 40_000_000L), plan.manual)
    }

    @Test
    fun `ev compensation is applied to the derived value when AE is off`() {
        val preset = DefaultPresets.DAILY.copy(exposure = ExposureSettings(iso = 100, evThirds = 3), onTripod = true)
        val metering = SceneMetering(iso = 100, shutterNanos = 10_000_000L)
        assertEquals(20_000_000L, ExposurePlanner.plan(preset, caps, metering).manual?.shutterNanos)
    }

    @Test
    fun `iso-only manual without metering uses the handheld minimum shutter`() {
        val preset = DefaultPresets.DAILY.copy(exposure = ExposureSettings(iso = 200))
        val plan = ExposurePlanner.plan(preset, caps, metering = null)
        assertEquals(ExposurePlanner.handheldMinShutterNanos(22f), plan.manual?.shutterNanos)
    }

    @Test
    fun `shutter-only manual derives iso from metering and clamps to sensor range`() {
        val preset = DefaultPresets.DAILY.copy(exposure = ExposureSettings(shutterNanos = 1_000_000L))
        val plan = ExposurePlanner.plan(preset, caps, SceneMetering(iso = 1600, shutterNanos = 33_000_000L))
        assertEquals(3200, plan.manual?.iso)
    }

    @Test
    fun `manual values outside the sensor range are clamped and reported`() {
        val preset = DefaultPresets.DAILY.copy(exposure = ExposureSettings(iso = 5, shutterNanos = 1_000_000L))
        val plan = ExposurePlanner.plan(preset, caps)
        assertEquals(12, plan.manual?.iso) // the main lens starts at ISO 12, not the logical camera's 50
        assertTrue(plan.warnings.contains(PlanWarning.ManualValueClamped(ManualParameter.ISO)))
    }

    @Test
    fun `manual sensor is dropped with a warning when the camera lacks it`() {
        val plan = ExposurePlanner.plan(DefaultPresets.ACTION, s25UltraRear(manualSensor = false))
        assertNull(plan.manual)
        assertFalse(plan.preset.exposure.isManual)
        assertTrue(plan.has<PlanWarning.ManualSensorUnsupported>())
    }

    @Test
    fun `extensions are photo-only`() {
        val preset = DefaultPresets.VIDEO_4K30.copy(extension = ExtensionKind.NIGHT)
        val plan = ExposurePlanner.plan(preset, caps)
        assertEquals(ExtensionKind.NONE, plan.preset.extension)
        assertTrue(plan.has<PlanWarning.ExtensionIgnoredForVideo>())
    }

    @Test
    fun `unavailable extension falls back to standard capture`() {
        val plan = ExposurePlanner.plan(DefaultPresets.NIGHT, s25UltraRear(extensions = emptySet()))
        assertEquals(ExtensionKind.NONE, plan.preset.extension)
        assertTrue(plan.warnings.contains(PlanWarning.ExtensionUnavailable(ExtensionKind.NIGHT)))
    }

    @Test
    fun `a zoomed portrait uses its optical lens when the vendor extension cannot zoom`() {
        val plan = ExposurePlanner.plan(DefaultPresets.PORTRAIT_3X, caps)
        assertEquals(ExtensionKind.NONE, plan.preset.extension)
        assertTrue(plan.warnings.contains(PlanWarning.ExtensionDroppedForZoom(ExtensionKind.BOKEH, 3f)))
        // The lens of that zoom, not the 1x the extension saved (P03: 6.3 mm, 23 mm equivalent).
        val lens = requireNotNull(plan.lens)
        assertTrue("lens ${lens.id} at ${lens.zoomBase}x", lens.zoomBase > 2f)
    }

    @Test
    fun `a zoomable extension is kept at crop zooms of the main lens, never at a tele framing, and 1x portraits keep it`() {
        val zoomableCaps = s25UltraRear().copy(zoomableExtensions = setOf(ExtensionKind.BOKEH))
        // Portrait 3x: Bokeh on the logical camera at 2.74x saved a main-sensor crop (EXIF 6.3 mm).
        val tele = ExposurePlanner.plan(DefaultPresets.PORTRAIT_3X, zoomableCaps)
        assertEquals(ExtensionKind.NONE, tele.preset.extension)
        assertEquals("6", tele.lens?.id)
        assertTrue(tele.warnings.any { it is PlanWarning.ExtensionDroppedForZoom })
        // 2x is a crop of the main sensor whatever runs it: the extension honours it.
        val crop = ExposurePlanner.plan(DefaultPresets.PORTRAIT_3X.copy(zoomRatio = 2f), zoomableCaps)
        assertEquals(ExtensionKind.BOKEH, crop.preset.extension)
        val oneX = ExposurePlanner.plan(DefaultPresets.PORTRAIT_3X.copy(zoomRatio = 1f), caps)
        assertEquals(ExtensionKind.BOKEH, oneX.preset.extension)
    }

    @Test
    fun `a RAW preset on a lens whose RAW size the camera library cannot pick saves JPEG from that lens`() {
        val lenses = S25_ULTRA_LENSES.map { lens ->
            when (lens.id) {
                "5" -> lens.copy(supportsRaw = true, maxRawSize = PhotoSize(4080, 3060))
                "6" -> lens.copy(supportsRaw = true, maxRawSize = PhotoSize(4000, 3000))
                else -> lens
            }
        }
        val rawCaps = s25UltraRear(lenses = lenses).copy(rawSizes = listOf(PhotoSize(4080, 3060)))
        val tele = ExposurePlanner.plan(DefaultPresets.DAYLIGHT_RAW.copy(zoomRatio = 3f, lens = LensChoice.LOCK), rawCaps)
        assertEquals("6", tele.lens?.id)
        assertEquals(PhotoFormat.JPEG, tele.preset.photoFormat)
        assertTrue(tele.warnings.any { it is PlanWarning.RawNotOnLens })
        // The main lens's RAW size is in the logical list: RAW stays.
        val main = ExposurePlanner.plan(DefaultPresets.DAYLIGHT_RAW.copy(lens = LensChoice.LOCK), rawCaps)
        assertEquals("5", main.lens?.id)
        assertEquals(PhotoFormat.RAW_JPEG, main.preset.photoFormat)
        assertFalse(main.warnings.any { it is PlanWarning.RawNotOnLens })
    }

    @Test
    fun `RAW on a locked lens is only dropped on evidence`() {
        // R3 acts only when the lens's own RAW size is known and the logical list is known and lacks it:
        // with no logical RAW list (unknown), the 3x RAW preset keeps RAW.
        val lenses = S25_ULTRA_LENSES.map { lens ->
            if (lens.id == "6") lens.copy(supportsRaw = true, maxRawSize = PhotoSize(4000, 3000)) else lens
        }
        val unknown = ExposurePlanner.plan(DefaultPresets.DAYLIGHT_RAW.copy(zoomRatio = 3f, lens = LensChoice.LOCK), s25UltraRear(lenses = lenses))
        assertEquals("6", unknown.lens?.id)
        assertEquals(PhotoFormat.RAW_JPEG, unknown.preset.photoFormat)
        assertFalse(unknown.warnings.any { it is PlanWarning.RawNotOnLens })
        // Listed: RAW stays, from the locked lens.
        val listed = ExposurePlanner.plan(
            DefaultPresets.DAYLIGHT_RAW.copy(zoomRatio = 3f, lens = LensChoice.LOCK),
            s25UltraRear(lenses = lenses).copy(rawSizes = listOf(PhotoSize(4080, 3060), PhotoSize(4000, 3000))),
        )
        assertEquals("6", listed.lens?.id)
        assertEquals(PhotoFormat.RAW_JPEG, listed.preset.photoFormat)
    }

    @Test
    fun `extension drops RAW and manual exposure`() {
        val preset = DefaultPresets.NIGHT.copy(photoFormat = PhotoFormat.RAW_JPEG, exposure = ExposureSettings(iso = 100))
        val plan = ExposurePlanner.plan(preset, caps)
        assertEquals(PhotoFormat.JPEG, plan.preset.photoFormat)
        assertNull(plan.manual)
        assertTrue(plan.has<PlanWarning.RawDroppedForExtension>())
        assertTrue(plan.has<PlanWarning.ManualIgnoredWithExtension>())
    }

    @Test
    fun `raw falls back when not exposed`() {
        assertEquals(PhotoFormat.JPEG, ExposurePlanner.plan(DefaultPresets.DAYLIGHT_RAW, s25UltraRear(supportsRaw = false)).preset.photoFormat)
        val rawOnly = ExposurePlanner.plan(DefaultPresets.DAYLIGHT_RAW, s25UltraRear(supportsRawPlusJpeg = false))
        assertEquals(PhotoFormat.RAW, rawOnly.preset.photoFormat)
        assertTrue(rawOnly.has<PlanWarning.RawPlusJpegUnsupported>())
    }

    @Test
    fun `lens stops pass and 2x, 4x and 10x are flagged as crops of the lens below`() {
        listOf(0.6f, 1f, 3f, 5f).forEach { z ->
            assertFalse("$z", ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = z), caps).has<PlanWarning.CropZoom>())
        }
        assertTrue(ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 2f), caps).warnings.contains(PlanWarning.CropZoom(2f, 1f)))
        assertTrue(ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 4f), caps).warnings.contains(PlanWarning.CropZoom(4f, 2.74f)))
        assertTrue(ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 10f), caps).warnings.contains(PlanWarning.CropZoom(10f, 5.061f)))
    }

    @Test
    fun `nominal 3x and 5x are requested at the real lens base`() {
        assertEquals(2.74f, ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 3f), caps).preset.zoomRatio)
        assertEquals(5.061f, ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 5f), caps).preset.zoomRatio)
    }

    @Test
    fun `zoom past 30x warns and out of range is clamped`() {
        assertTrue(ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 50f), caps).has<PlanWarning.ZoomMostlyDigital>())
        val clamped = ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 0.3f), caps)
        assertEquals(0.6f, clamped.preset.zoomRatio)
        assertTrue(clamped.has<PlanWarning.ZoomClamped>())
    }

    @Test
    fun `equivalent focal length follows zoom`() {
        assertEquals(112.7f, ExposurePlanner.plan(DefaultPresets.ZOOM_5X, caps).equivalentFocalMm, 0.01f)
        val unlocked = ExposurePlanner.plan(DefaultPresets.ZOOM_5X, caps, context = PlanContext(autoLensSwitching = true))
        assertEquals(22f * 5.061f, unlocked.equivalentFocalMm, 0.01f)
    }

    @Test
    fun `RAW locks the lens of the zoom so each lens saves its own DNG`() {
        val rawLenses = caps.copy(lenses = caps.lenses.map { it.copy(supportsRaw = true) })
        val raw = DefaultPresets.ZOOM_5X.copy(photoFormat = PhotoFormat.RAW)
        val switching = PlanContext(autoLensSwitching = true)
        assertEquals("7", ExposurePlanner.plan(raw, rawLenses, context = switching).lens?.id)
        // A lens without RAW of its own, or a preset that asks for automatic switching, stays unlocked.
        assertNull(ExposurePlanner.plan(raw, caps, context = switching).lens)
        assertNull(ExposurePlanner.plan(raw.copy(lens = LensChoice.AUTO), rawLenses, context = switching).lens)
        assertNull(ExposurePlanner.plan(DefaultPresets.ZOOM_5X, rawLenses, context = switching).lens)
    }

    @Test
    fun `60 fps falls back to 30 when the quality cannot do 60`() {
        val preset = DefaultPresets.VIDEO_4K30.copy(video = VideoSettings(VideoQuality.HD, 60))
        val plan = ExposurePlanner.plan(preset, caps)
        assertEquals(30, plan.preset.video.fps)
        assertTrue(plan.warnings.contains(PlanWarning.FpsFallback(60, 30)))
    }

    @Test
    fun `unsupported quality falls back to the next lower one`() {
        val limited = s25UltraRear(videoFps = mapOf(VideoQuality.FHD to setOf(30, 60)))
        val plan = ExposurePlanner.plan(DefaultPresets.VIDEO_4K30.copy(video = VideoSettings(VideoQuality.UHD, 60)), limited)
        assertEquals(VideoQuality.FHD, plan.preset.video.quality)
        assertEquals(60, plan.preset.video.fps)
        assertTrue(plan.warnings.contains(PlanWarning.VideoQualityFallback(VideoQuality.UHD, VideoQuality.FHD)))
    }

    @Test
    fun `resolveFps picks highest not above request`() {
        assertEquals(30, ExposurePlanner.resolveFps(60, setOf(24, 30)))
        assertEquals(60, ExposurePlanner.resolveFps(60, setOf(30, 60)))
        assertEquals(24, ExposurePlanner.resolveFps(20, setOf(24, 30)))
        assertNull(ExposurePlanner.resolveFps(30, emptySet()))
    }

    @Test
    fun `manual focus is clamped to the lens range and dropped on fixed focus`() {
        val near = DefaultPresets.DAILY.copy(focus = FocusSetting.Manual(50f))
        assertEquals(FocusSetting.Manual(10f), ExposurePlanner.plan(near, caps).preset.focus)
        val fixed = caps.copy(minFocusDistanceDiopters = 0f, lenses = emptyList())
        val plan = ExposurePlanner.plan(DefaultPresets.TRIPOD_NIGHT_RAW, fixed)
        assertEquals(FocusSetting.Auto, plan.preset.focus)
        assertTrue(plan.has<PlanWarning.ManualFocusUnsupported>())
    }

    @Test
    fun `session key ignores live values and video ignores extension`() {
        val base = DefaultPresets.DAILY
        assertEquals(base.sessionKey(), base.copy(zoomRatio = 5f, exposure = ExposureSettings(iso = 400)).sessionKey())
        assertTrue(base.sessionKey() != base.copy(photoFormat = PhotoFormat.RAW).sessionKey())
        val video = DefaultPresets.VIDEO_4K30
        assertEquals(video.sessionKey(), video.copy(extension = ExtensionKind.NIGHT, photoFormat = PhotoFormat.RAW).sessionKey())
        assertTrue(video.sessionKey() != video.copy(video = video.video.copy(fps = 60)).sessionKey())
    }

    @Test
    fun `handheld iso priority raises ISO to keep the handheld shutter`() {
        val preset = DefaultPresets.DAILY.copy(exposure = ExposureSettings(iso = 100))
        val plan = ExposurePlanner.plan(preset, caps, SceneMetering(iso = 400, shutterNanos = 10_000_000L))
        assertEquals(ExposurePlanner.handheldMinShutterNanos(22f), plan.manual?.shutterNanos)
        assertEquals(176, plan.manual?.iso)
        assertTrue(plan.has<PlanWarning.IsoAdapted>())
    }

    @Test
    fun `action keeps 1 over 1000 in good light`() {
        val plan = ExposurePlanner.plan(DefaultPresets.ACTION, caps, SceneMetering(iso = 100, shutterNanos = 1_000_000L))
        assertEquals(ManualExposure(iso = 100, shutterNanos = 1_000_000L), plan.manual)
        assertFalse(plan.has<PlanWarning.ShutterAdapted>())
    }

    @Test
    fun `action in dim light slows the shutter by two stops at most`() {
        val plan = ExposurePlanner.plan(DefaultPresets.ACTION, caps, SceneMetering(iso = 800, shutterNanos = 16_666_667L))
        assertEquals(4_000_000L, plan.manual?.shutterNanos)
        assertEquals(3200, plan.manual?.iso) // the sensor maximum in this profile
        assertTrue(plan.has<PlanWarning.ShutterAdapted>())
    }

    @Test
    fun `action relaxes only as far as ISO needs`() {
        // 1/1000 would need ISO 2000; at the 1600 ceiling the shutter is 1/800.
        val plan = ExposurePlanner.plan(DefaultPresets.ACTION, caps, SceneMetering(iso = 200, shutterNanos = 10_000_000L))
        assertEquals(1_250_000L, plan.manual?.shutterNanos)
        assertEquals(1600, plan.manual?.iso)
    }

    @Test
    fun `kids and pets never go slower than 1 over 200`() {
        val plan = ExposurePlanner.plan(DefaultPresets.KIDS_PETS, caps, SceneMetering(iso = 3200, shutterNanos = 50_000_000L))
        assertEquals(ExposurePlanner.ADAPTIVE_MOTION_LIMIT_NANOS, plan.manual?.shutterNanos)
    }

    @Test
    fun `bright light keeps the 180 degree video shutter and asks for an ND filter`() {
        val preset = DefaultPresets.ALL.first { it.id == "builtin.cinematic_24" }
        val requested = preset.exposure.shutterNanos ?: error("cinematic preset has a shutter")
        val plan = ExposurePlanner.plan(preset, caps, SceneMetering(iso = 50, shutterNanos = 2_000_000L))
        assertEquals(ManualExposure(iso = 50, shutterNanos = requested), plan.manual)
        assertFalse(plan.has<PlanWarning.ShutterAdapted>())
        val over = plan.warnings.filterIsInstance<PlanWarning.Overexposed>().single()
        assertEquals(3.38f, over.stops, 0.02f)
    }

    @Test
    fun `video keeps its shutter in moderate light`() {
        val preset = DefaultPresets.ALL.first { it.id == "builtin.cinematic_24" }
        val requested = preset.exposure.shutterNanos ?: error("cinematic preset has a shutter")
        val plan = ExposurePlanner.plan(preset, caps, SceneMetering(iso = 800, shutterNanos = 20_000_000L))
        assertEquals(requested, plan.manual?.shutterNanos)
        assertFalse(plan.has<PlanWarning.ShutterAdapted>())
    }

    @Test
    fun `video in the dark opens the shutter up to the frame time and no further`() {
        val preset = DefaultPresets.ALL.first { it.id == "builtin.cinematic_24" }
        val plan = ExposurePlanner.plan(preset, caps, SceneMetering(iso = 3200, shutterNanos = 100_000_000L))
        assertEquals(41_666_667L, plan.manual?.shutterNanos)
        assertEquals(3200, plan.manual?.iso)
        assertTrue(plan.has<PlanWarning.ShutterAdapted>())
        assertTrue(plan.has<PlanWarning.Underexposed>())
    }

    @Test
    fun `white balance the camera does not list falls back to auto`() {
        val limited = caps.copy(awbPresets = setOf(WbIlluminant.DAYLIGHT))
        val shade = DefaultPresets.DAILY.copy(whiteBalance = WhiteBalance.Preset(WbIlluminant.SHADE))
        val plan = ExposurePlanner.plan(shade, limited)
        assertEquals(WhiteBalance.Auto, plan.preset.whiteBalance)
        assertTrue(plan.has<PlanWarning.WhiteBalanceUnavailable>())
        val daylight = DefaultPresets.DAILY.copy(whiteBalance = WhiteBalance.Preset(WbIlluminant.DAYLIGHT))
        assertEquals(daylight.whiteBalance, ExposurePlanner.plan(daylight, limited).preset.whiteBalance)
    }

    @Test
    fun `kelvin white balance needs the sensor calibration, else the nearest preset`() {
        val kelvin = DefaultPresets.DAILY.copy(whiteBalance = WhiteBalance.Kelvin(3100, 5))
        val noCalibration = caps.copy(awbPresets = WbIlluminant.entries.toSet(), wbCalibration = null)
        val fallback = ExposurePlanner.plan(kelvin, noCalibration)
        assertEquals(WhiteBalance.Preset(WbIlluminant.WARM_FLUORESCENT), fallback.preset.whiteBalance)
        assertTrue(fallback.has<PlanWarning.KelvinUnavailable>())
        val calibrated = caps.copy(wbCalibration = com.presetcam.domain.raw.DngColour(colorMatrix1 = DoubleArray(9) { if (it % 4 == 0) 1.0 else 0.0 }))
        assertEquals(kelvin.whiteBalance, ExposurePlanner.plan(kelvin, calibrated).preset.whiteBalance)
    }

    @Test
    fun `metering mode survives planning`() {
        val spot = DefaultPresets.DAILY.copy(exposure = DefaultPresets.DAILY.exposure.copy(metering = MeteringMode.SPOT))
        assertEquals(MeteringMode.SPOT, ExposurePlanner.plan(spot, caps).preset.exposure.metering)
    }

    @Test
    fun `every built-in white balance is validated against a full AWB list without changes`() {
        val full = caps.copy(awbPresets = WbIlluminant.entries.toSet())
        DefaultPresets.ALL.forEach { preset ->
            val plan = ExposurePlanner.plan(preset, full)
            assertEquals(preset.name, preset.whiteBalance, plan.preset.whiteBalance)
        }
    }
}
