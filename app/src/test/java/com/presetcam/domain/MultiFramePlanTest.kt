package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiFramePlanTest {
    private val caps = s25UltraRear()
    private val ultraHdr = PlanContext(ultraHdrWanted = true)

    @Test
    fun smartMergeRunsOnJpegAndTurnsUltraHdrOff() {
        val plan = ExposurePlanner.plan(DefaultPresets.DAILY.copy(multiFrame = MultiFrame.SMART), caps, null, ultraHdr)
        assertEquals(MultiFrame.SMART, plan.multiFrame)
        assertFalse(plan.ultraHdr)
    }

    @Test
    fun rawOnlyPresetsCannotMerge() {
        val preset = DefaultPresets.DAILY.copy(multiFrame = MultiFrame.SMART, photoFormat = PhotoFormat.RAW)
        val plan = ExposurePlanner.plan(preset, caps)
        assertEquals(MultiFrame.OFF, plan.multiFrame)
        assertTrue(plan.warnings.contains(PlanWarning.MultiFrameOff(MultiFrame.SMART, MultiFrameBlock.RAW_FORMAT)))
    }

    @Test
    fun smartRawJpegKeepsAMergedRaw() {
        val preset = DefaultPresets.DAILY.copy(multiFrame = MultiFrame.SMART, photoFormat = PhotoFormat.RAW_JPEG)
        val plan = ExposurePlanner.plan(preset, caps)
        assertEquals(MultiFrame.SMART, plan.multiFrame)
        assertFalse(plan.warnings.any { it is PlanWarning.MultiFrameOff })
    }

    @Test
    fun hdrBracketNeedsAutoExposure() {
        val preset = DefaultPresets.DAILY.copy(multiFrame = MultiFrame.HDR, exposure = ExposureSettings(iso = 100, shutterNanos = 10_000_000))
        val plan = ExposurePlanner.plan(preset, caps)
        assertEquals(MultiFrame.OFF, plan.multiFrame)
        assertTrue(plan.warnings.contains(PlanWarning.MultiFrameOff(MultiFrame.HDR, MultiFrameBlock.MANUAL_EXPOSURE)))
    }

    @Test
    fun nightModeSwitchesBetweenPhoneNightAndOwnStack() {
        val phone = ShootingMode.NIGHT.applyTo(DefaultPresets.DAILY)
        assertEquals(ExtensionKind.NIGHT, phone.extension)
        assertEquals(MultiFrame.OFF, phone.multiFrame)
        val own = ShootingMode.NIGHT.applyTo(DefaultPresets.DAILY.copy(multiFrame = MultiFrame.NIGHT))
        assertEquals(ExtensionKind.NONE, own.extension)
        assertEquals(ShootingMode.NIGHT, ShootingMode.of(own))
        assertEquals(MultiFrame.NIGHT, ExposurePlanner.plan(own, caps).multiFrame)
        // Leaving Night drops the stack; Smart and HDR survive between photo modes.
        assertEquals(MultiFrame.OFF, ShootingMode.PHOTO.applyTo(own).multiFrame)
        assertEquals(MultiFrame.HDR, ShootingMode.PRO.applyTo(DefaultPresets.DAILY.copy(multiFrame = MultiFrame.HDR)).multiFrame)
        assertEquals(MultiFrame.OFF, ShootingMode.PORTRAIT.applyTo(DefaultPresets.DAILY.copy(multiFrame = MultiFrame.HDR)).multiFrame)
    }

    @Test
    fun vendorProcessingBlocksTheMerge() {
        val preset = DefaultPresets.DAILY.copy(multiFrame = MultiFrame.SMART, extension = ExtensionKind.BOKEH)
        val plan = ExposurePlanner.plan(preset, caps)
        assertEquals(MultiFrame.OFF, plan.multiFrame)
    }

    @Test
    fun tripodNightRawRunsTheNightStackOnTheLockedMainLens() {
        val night = SceneMetering(iso = 3200, shutterNanos = 66_666_667L)
        val plan = ExposurePlanner.plan(DefaultPresets.TRIPOD_NIGHT_RAW, caps, night)
        assertEquals(MultiFrame.NIGHT, plan.multiFrame)
        assertEquals(MultiFrame.NIGHT_TRIPOD_FRAMES, plan.multiFrame.frames(plan.preset.onTripod))
        assertEquals(PhotoFormat.RAW_JPEG, plan.preset.photoFormat)
        assertEquals("5", plan.lens?.id)
        // Each frame gets the main lens's own longest exposure.
        assertEquals(255_000_000.0, plan.manual?.shutterNanos?.toDouble() ?: 0.0, 200_000.0)
        assertFalse(plan.warnings.any { it is PlanWarning.MultiFrameOff })
    }

    @Test
    fun tripodNightRawOpensInProAndKeepsItsStack() {
        val tripod = DefaultPresets.TRIPOD_NIGHT_RAW
        assertEquals(ShootingMode.PRO, ShootingMode.of(tripod))
        val inPro = ShootingMode.PRO.applyTo(tripod)
        assertEquals(MultiFrame.NIGHT, inPro.multiFrame)
        assertEquals(PhotoFormat.RAW_JPEG, inPro.photoFormat)
        assertEquals(100, inPro.exposure.iso)
    }

    @Test
    fun nightAndSmartKeepRawFrames() {
        assertTrue(ExposurePlanner.rawStackAllowed(MultiFrame.NIGHT, PhotoFormat.RAW_JPEG))
        assertTrue(ExposurePlanner.rawStackAllowed(MultiFrame.SMART, PhotoFormat.RAW_JPEG))
        assertFalse(ExposurePlanner.rawStackAllowed(MultiFrame.SMART, PhotoFormat.RAW))
        assertFalse(ExposurePlanner.rawStackAllowed(MultiFrame.NIGHT, PhotoFormat.RAW))
        assertFalse(ExposurePlanner.rawStackAllowed(MultiFrame.HDR, PhotoFormat.RAW_JPEG))
        val rawOnly = ExposurePlanner.plan(DefaultPresets.TRIPOD_NIGHT_RAW.copy(photoFormat = PhotoFormat.RAW), caps)
        assertEquals(MultiFrame.OFF, rawOnly.multiFrame)
        assertTrue(rawOnly.warnings.contains(PlanWarning.MultiFrameOff(MultiFrame.NIGHT, MultiFrameBlock.RAW_FORMAT)))
    }
}
