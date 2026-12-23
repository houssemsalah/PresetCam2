package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RAW HDR: PresetCam's own RAW burst, merged and developed into the saved JPEG. */
class RawHdrModeTest {
    private val caps = s25UltraRear()

    @Test
    fun rawHdrModeSetsTheOwnBurstOnAJpegPreset() {
        val raw = ShootingMode.RAW_HDR.applyTo(DefaultPresets.DAILY)
        assertEquals(MultiFrame.RAW_FUSION, raw.multiFrame)
        assertEquals(PhotoFormat.JPEG, raw.photoFormat)
        assertEquals(ExtensionKind.NONE, raw.extension)
        assertFalse(raw.smartAuto)
        assertEquals(ShootingMode.RAW_HDR, ShootingMode.of(raw))
        assertEquals(8, MultiFrame.RAW_FUSION.frames(onTripod = false))
    }

    @Test
    fun theSessionStreamsRawAndJpegForTheBurst() {
        val plan = ExposurePlanner.plan(ShootingMode.RAW_HDR.applyTo(DefaultPresets.DAILY), caps, null, PlanContext(ultraHdrWanted = true))
        assertEquals(MultiFrame.RAW_FUSION, plan.multiFrame)
        assertEquals(PhotoFormat.RAW_JPEG, plan.preset.photoFormat)
        assertFalse(plan.ultraHdr)
        assertFalse(plan.warnings.any { it is PlanWarning.MultiFrameOff || it == PlanWarning.RawFusionUnavailable })
    }

    @Test
    fun withoutRawPlusJpegItBecomesASmartMerge() {
        val noRaw = s25UltraRear(supportsRaw = false, supportsRawPlusJpeg = false)
        val plan = ExposurePlanner.plan(ShootingMode.RAW_HDR.applyTo(DefaultPresets.DAILY), noRaw)
        assertEquals(MultiFrame.SMART, plan.multiFrame)
        assertEquals(PhotoFormat.JPEG, plan.preset.photoFormat)
        assertTrue(PlanWarning.RawFusionUnavailable in plan.warnings)
    }

    @Test
    fun theModeIsHiddenWithoutRawPlusJpeg() {
        assertTrue(ShootingMode.RAW_HDR in ShootingMode.available(emptySet()))
        assertFalse(ShootingMode.RAW_HDR in ShootingMode.available(emptySet(), rawPlusJpeg = false))
        assertTrue(ShootingMode.PHOTO in ShootingMode.available(emptySet(), rawPlusJpeg = false))
    }

    @Test
    fun otherModesDropTheRawBurst() {
        val raw = ShootingMode.RAW_HDR.applyTo(DefaultPresets.DAILY)
        listOf(ShootingMode.PHOTO, ShootingMode.PRO, ShootingMode.BEAUTY, ShootingMode.NIGHT, ShootingMode.PORTRAIT, ShootingMode.PANORAMA).forEach { mode ->
            assertFalse("$mode keeps RAW HDR", mode.applyTo(raw).multiFrame == MultiFrame.RAW_FUSION)
        }
        assertEquals(MultiFrame.SMART, ShootingMode.AUTO.applyTo(raw).multiFrame)
        assertEquals(ShootingMode.PHOTO, ShootingMode.of(ShootingMode.PHOTO.applyTo(raw)))
    }

    @Test
    fun aRawJpegPresetIsNotAConflict() {
        assertTrue(ExposurePlanner.rawStackAllowed(MultiFrame.RAW_FUSION, PhotoFormat.RAW_JPEG))
        assertFalse(ExposurePlanner.rawStackAllowed(MultiFrame.RAW_FUSION, PhotoFormat.RAW))
        val conflicts = PresetCompatibility.conflicts(ShootingMode.RAW_HDR.applyTo(DefaultPresets.DAILY))
        assertFalse(PresetConflict.MULTI_FRAME_WITH_RAW in conflicts)
    }
}
