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
    fun rawPresetsCannotMerge() {
        val preset = DefaultPresets.DAILY.copy(multiFrame = MultiFrame.SMART, photoFormat = PhotoFormat.RAW_JPEG)
        val plan = ExposurePlanner.plan(preset, caps)
        assertEquals(MultiFrame.OFF, plan.multiFrame)
        assertTrue(plan.warnings.contains(PlanWarning.MultiFrameOff(MultiFrame.SMART, MultiFrameBlock.RAW_FORMAT)))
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
}
