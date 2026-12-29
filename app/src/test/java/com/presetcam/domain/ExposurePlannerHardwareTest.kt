package com.presetcam.domain

import com.presetcam.domain.settings.UltraHdrPriority
import com.presetcam.domain.settings.VideoStabilization
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Planner rules that depend on per-lens hardware limits (review of 0.1.0, "exposure engine"). */
class ExposurePlannerHardwareTest {
    private val caps = s25UltraRear()

    private inline fun <reified T : PlanWarning> ExposurePlan.has(): Boolean = warnings.any { it is T }

    @Test
    fun `metering from the main lens is corrected for the tele's smaller aperture`() {
        val preset = DefaultPresets.DAILY.copy(zoomRatio = 3f, exposure = ExposureSettings(iso = 100))
        val plan = ExposurePlanner.plan(preset, caps, SceneMetering(iso = 100, shutterNanos = 1_000_000L, aperture = 1.7f))
        assertEquals("6", plan.lens?.id)
        val expected = 1_000_000.0 * (2.4 / 1.7) * (2.4 / 1.7)
        assertEquals(expected, plan.manual?.shutterNanos?.toDouble() ?: 0.0, 2.0)
    }

    @Test
    fun `optical stabilisation relaxes the handheld limit two stops for static subjects only`() {
        val preset = DefaultPresets.DAILY.copy(subject = SubjectHint.STATIC, exposure = ExposureSettings(iso = 100))
        val metering = SceneMetering(iso = 400, shutterNanos = 20_000_000L, aperture = 1.7f)
        val without = ExposurePlanner.plan(preset, caps, metering)
        assertEquals(ExposurePlanner.handheldMinShutterNanos(22f), without.manual?.shutterNanos)
        val with = ExposurePlanner.plan(preset, caps, metering, PlanContext(oisActiveLensIds = setOf("5")))
        assertEquals(80_000_000L, with.manual?.shutterNanos)
        assertEquals(100, with.manual?.iso)
        val people = ExposurePlanner.plan(preset.copy(subject = SubjectHint.GENERAL), caps, metering, PlanContext(oisActiveLensIds = setOf("5")))
        assertEquals(ExposurePlanner.handheldMinShutterNanos(22f), people.manual?.shutterNanos)
    }

    @Test
    fun `fixed manual values report how far they are from the metered exposure`() {
        val preset = DefaultPresets.DAILY.copy(exposure = ExposureSettings(iso = 100, shutterNanos = 1_000_000L))
        val plan = ExposurePlanner.plan(preset, caps, SceneMetering(iso = 400, shutterNanos = 10_000_000L, aperture = 1.7f))
        val under = plan.warnings.filterIsInstance<PlanWarning.Underexposed>().single()
        assertEquals(5.32f, under.stops, 0.01f)
        val close = ExposurePlanner.plan(preset, caps, SceneMetering(iso = 100, shutterNanos = 1_100_000L, aperture = 1.7f))
        assertFalse(close.has<PlanWarning.Underexposed>())
    }

    @Test
    fun `a zoom lens without Ultra HDR stays locked, the 1x lens is released for it`() {
        // IQ2: released, the logical camera served "3x" from a main-sensor crop (EXIF 6.3 mm).
        val tele = DefaultPresets.DAILY.copy(zoomRatio = 3f, look = Look.NONE)
        val follow = ExposurePlanner.plan(tele, caps, context = PlanContext(ultraHdrWanted = true))
        assertEquals("6", follow.lens?.id)
        assertFalse(follow.ultraHdr)
        assertTrue(follow.warnings.contains(PlanWarning.UltraHdrNotOnLens(2.74f)))
        assertFalse(follow.warnings.any { it is PlanWarning.LensUnlockedForUltraHdr })

        val main = ExposurePlanner.plan(tele.copy(zoomRatio = 1f), caps, context = PlanContext(ultraHdrWanted = true))
        assertNull(main.lens)
        assertTrue(main.ultraHdr)

        val locked = ExposurePlanner.plan(tele.copy(lens = LensChoice.LOCK), caps, context = PlanContext(ultraHdrWanted = true))
        assertEquals("6", locked.lens?.id)
        assertFalse(locked.ultraHdr)
        assertTrue(locked.warnings.contains(PlanWarning.UltraHdrNotOnLens(2.74f)))

        val wide = ExposurePlanner.plan(tele.copy(zoomRatio = 0.6f), caps, context = PlanContext(ultraHdrWanted = true))
        assertEquals("2", wide.lens?.id)
        assertTrue(wide.ultraHdr)
    }

    @Test
    fun `auto lens choice never locks and auto lens switching releases follow-setting presets`() {
        assertNull(ExposurePlanner.plan(DefaultPresets.DAILY.copy(lens = LensChoice.AUTO), caps).lens)
        assertNull(ExposurePlanner.plan(DefaultPresets.DAILY, caps, context = PlanContext(autoLensSwitching = true)).lens)
        assertEquals("5", ExposurePlanner.plan(DefaultPresets.DAILY.copy(lens = LensChoice.LOCK), caps, context = PlanContext(autoLensSwitching = true)).lens?.id)
    }

    @Test
    fun `close-up releases the lens lock so the camera can switch to a closer-focusing lens`() {
        val plan = ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 3f), caps, context = PlanContext(closeUp = true))
        assertNull(plan.lens)
        assertTrue(plan.closeUp)
    }

    @Test
    fun `stabilisation falls back to what the camera can do and says so`() {
        val video = DefaultPresets.VIDEO_4K30
        val front = ExposurePlanner.plan(video, s25UltraFront(), context = PlanContext(stabilization = VideoStabilization.STANDARD))
        assertEquals(VideoStabilization.OFF, front.stabilization)
        assertTrue(front.warnings.contains(PlanWarning.StabilizationUnavailable(VideoStabilization.STANDARD, VideoStabilization.OFF)))
        val rear = ExposurePlanner.plan(video, caps, context = PlanContext(stabilization = VideoStabilization.SUPER_STEADY))
        assertEquals(VideoStabilization.SUPER_STEADY, rear.stabilization)
        assertEquals(VideoStabilization.OFF, ExposurePlanner.plan(DefaultPresets.DAILY, caps).stabilization)
    }

    @Test
    fun `per-preset stabilisation and HDR video override the global settings`() {
        val video = DefaultPresets.VIDEO_4K30.copy(options = PresetOptions(stabilization = VideoStabilization.OFF, hdrVideo = true))
        val plan = ExposurePlanner.plan(video, caps, context = PlanContext(stabilization = VideoStabilization.STANDARD, hdrVideo = false))
        assertEquals(VideoStabilization.OFF, plan.stabilization)
        assertTrue(plan.hdrVideo)
    }

    @Test
    fun `HDR video is dropped with a warning when the camera has no HLG`() {
        val plan = ExposurePlanner.plan(DefaultPresets.VIDEO_4K30, s25UltraRear(supportsHlgVideo = false), context = PlanContext(hdrVideo = true))
        assertFalse(plan.hdrVideo)
        assertTrue(plan.has<PlanWarning.HdrVideoUnavailable>())
    }

    @Test
    fun `hyperfocal focus is computed from the serving lens`() {
        val plan = ExposurePlanner.plan(DefaultPresets.DAILY.copy(focus = FocusSetting.Hyperfocal), caps)
        val focus = plan.preset.focus as FocusSetting.Manual
        // f = 6.3 mm, N = 1.7, c = 12.4 / 1500 mm: H ≈ 2.83 m.
        assertEquals(0.3533f, focus.diopters, 0.002f)
        val wide = ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 0.6f, focus = FocusSetting.Hyperfocal), caps)
        // Ultra-wide: f = 2.2 mm, N = 1.9, c = 7.2 / 1500 mm: H ≈ 0.53 m, so everything from ~27 cm is sharp.
        assertEquals(1.874f, (wide.preset.focus as FocusSetting.Manual).diopters, 0.01f)
    }

    @Test
    fun `hyperfocal without lens data falls back to infinity with a warning`() {
        val bare = caps.copy(lenses = emptyList(), sensorDiagonalMm = 0f)
        val plan = ExposurePlanner.plan(DefaultPresets.DAILY.copy(focus = FocusSetting.Hyperfocal), bare)
        assertEquals(FocusSetting.Infinity, plan.preset.focus)
        assertTrue(plan.has<PlanWarning.HyperfocalUnknown>())
    }

    @Test
    fun `hyperfocal formula`() {
        assertNull(ExposurePlanner.hyperfocalDiopters(0f, 1.7f, 12f))
        val d = ExposurePlanner.hyperfocalDiopters(6.3f, 1.7f, 12.4f) ?: 0f
        assertEquals(1000f / (6.3f * 6.3f / (1.7f * 12.4f / 1500f) + 6.3f), d, 0.0001f)
    }

    @Test
    fun `every built-in plans on the front camera or is a back preset`() {
        DefaultPresets.ALL.filter { it.facing == CameraFacing.FRONT }.forEach { preset ->
            val plan = ExposurePlanner.plan(preset, s25UltraFront())
            assertNull(preset.name, plan.lens)
        }
    }

    @Test
    fun `lens priority keeps the lens and the zoom when the lens can't save Ultra HDR`() {
        val tele = DefaultPresets.DAILY.copy(zoomRatio = 3f, look = Look.NONE)
        val lensFirst = PlanContext(ultraHdrWanted = true, ultraHdrPriority = UltraHdrPriority.LENS)
        val global = ExposurePlanner.plan(tele, caps, context = lensFirst)
        assertEquals("6", global.lens?.id)
        assertFalse(global.ultraHdr)
        assertTrue(global.warnings.contains(PlanWarning.UltraHdrNotOnLens(2.74f)))

        // A preset's own choice wins over the global one, both ways: Ultra HDR first releases the 1x lens
        // only; a zoom lens stays locked whatever the priority (IQ2).
        val presetHdr = tele.copy(options = PresetOptions(ultraHdrPriority = UltraHdrPriority.ULTRA_HDR))
        assertEquals("6", ExposurePlanner.plan(presetHdr, caps, context = lensFirst).lens?.id)
        assertNull(ExposurePlanner.plan(presetHdr.copy(zoomRatio = 1f), caps, context = lensFirst).lens)
        val presetLens = tele.copy(options = PresetOptions(ultraHdrPriority = UltraHdrPriority.LENS))
        val kept = ExposurePlanner.plan(presetLens, caps, context = PlanContext(ultraHdrWanted = true))
        assertEquals("6", kept.lens?.id)
        assertEquals("5", ExposurePlanner.plan(presetLens.copy(zoomRatio = 1f), caps, context = PlanContext(ultraHdrWanted = true)).lens?.id)
        // The zoom is never changed: "3x" snaps to the 2.74x tele.
        val follow = ExposurePlanner.plan(tele, caps, context = PlanContext(ultraHdrWanted = true))
        assertEquals(global.preset.zoomRatio, follow.preset.zoomRatio, 0.001f)
        assertEquals(2.74f, follow.preset.zoomRatio, 0.001f)
    }

    @Test
    fun `tele built-ins keep their lens even with Ultra HDR on`() {
        val context = PlanContext(ultraHdrWanted = true)
        for (preset in listOf(DefaultPresets.ZOOM_5X, DefaultPresets.SPORT_5X, DefaultPresets.PORTRAIT_NATURAL, DefaultPresets.BACKLIT_PORTRAIT)) {
            val plan = ExposurePlanner.plan(preset, caps, context = context)
            assertTrue("${preset.name} keeps its lens", plan.lens != null)
            assertFalse(plan.warnings.any { it is PlanWarning.LensUnlockedForUltraHdr })
        }
        // Daily at 1x still prefers Ultra HDR by default.
        assertNull(ExposurePlanner.plan(DefaultPresets.DAILY.copy(look = Look.NONE), caps, context = context).lens)
    }

    @Test
    fun `a pinch locks no new lens until it ends, and keeps the lens it started on`() {
        val tele = DefaultPresets.DAILY.copy(lens = LensChoice.LOCK, zoomRatio = 2.74f)
        assertEquals("6", ExposurePlanner.plan(tele, caps).lens?.id)
        // Passing through 3x during a pinch that began on the main lens: no restart for the tele.
        assertNull(ExposurePlanner.plan(tele, caps, context = PlanContext(zooming = true, heldLensId = "5")).lens)
        assertNull(ExposurePlanner.plan(tele, caps, context = PlanContext(zooming = true, heldLensId = null)).lens)
        // A pinch that began on the tele and stays at 3x keeps it.
        assertEquals("6", ExposurePlanner.plan(tele, caps, context = PlanContext(zooming = true, heldLensId = "6")).lens?.id)
        // Leaving the tele's framing mid-pinch releases it, as before.
        assertNull(ExposurePlanner.plan(tele.copy(zoomRatio = 3.4f), caps, context = PlanContext(zooming = true, heldLensId = "6")).lens)
    }
}
