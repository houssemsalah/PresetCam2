package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneLimitsTest {

    @Test
    fun `before the camera opens, built-ins are clean`() {
        DefaultPresets.ALL.forEach { preset ->
            val limits = PhoneLimits.of(preset, caps = null)
            assertEquals(preset.name, CompatLevel.CLEAN, limits.level)
            assertTrue(limits.changes.isEmpty())
        }
    }

    @Test
    fun `a self-contradicting preset is blocked whatever the phone`() {
        val bad = DefaultPresets.NIGHT.copy(id = "user.bad", photoFormat = PhotoFormat.RAW_JPEG)
        assertEquals(CompatLevel.BLOCKED, PhoneLimits.of(bad, caps = null).level)
        val withCaps = PhoneLimits.of(bad, s25UltraRear())
        assertEquals(CompatLevel.BLOCKED, withCaps.level)
        assertEquals(listOf(PresetConflict.EXTENSION_WITH_RAW), withCaps.conflicts)
    }

    @Test
    fun `a phone without RAW marks the RAW preset as adjusted before it is chosen`() {
        val noRaw = s25UltraRear(supportsRaw = false, supportsRawPlusJpeg = false)
        val limits = PhoneLimits.of(DefaultPresets.DAYLIGHT_RAW, noRaw)
        assertEquals(CompatLevel.ADJUSTED, limits.level)
        assertTrue(limits.conflicts.isEmpty())
        assertTrue(limits.changes.all { it.isHardwareAdjustment })
    }

    @Test
    fun `the limits match the apply-time check, without the Ultra HDR trade-offs`() {
        val caps = s25UltraRear(supportsRaw = false, supportsRawPlusJpeg = false)
        val context = PlanContext(ultraHdrWanted = true)
        DefaultPresets.ALL.filter { it.facing == CameraFacing.BACK }.forEach { preset ->
            val report = PresetCompatibility.check(preset, caps, context)
            val limits = PhoneLimits.of(preset, caps, context)
            assertEquals(preset.name, report.conflicts, limits.conflicts)
            assertEquals(preset.name, report.adjustments.filterNot { PhoneLimits.isLeftToUltraHdrSetting(it) }, limits.changes)
        }
    }

    @Test
    fun `Ultra HDR and lens trade-offs are left to their setting`() {
        assertTrue(PhoneLimits.isLeftToUltraHdrSetting(PlanWarning.UltraHdrNotOnLens(3f)))
        assertTrue(PhoneLimits.isLeftToUltraHdrSetting(PlanWarning.LensUnlockedForUltraHdr(3f)))
        assertFalse(PhoneLimits.isLeftToUltraHdrSetting(PlanWarning.RawUnsupported))
    }

    @Test
    fun `a preset for the other camera gets only the phone-independent check`() {
        val noRaw = s25UltraRear(supportsRaw = false, supportsRawPlusJpeg = false)
        val frontRaw = DefaultPresets.DAYLIGHT_RAW.copy(id = "user.front_raw", facing = CameraFacing.FRONT)
        assertEquals(CompatLevel.CLEAN, PhoneLimits.of(frontRaw, noRaw, capsFacing = CameraFacing.BACK).level)
        assertEquals(CompatLevel.ADJUSTED, PhoneLimits.of(DefaultPresets.DAYLIGHT_RAW, noRaw, capsFacing = CameraFacing.BACK).level)
    }

    @Test
    fun `forAll keys every preset by id`() {
        val map = PhoneLimits.forAll(DefaultPresets.ALL, s25UltraRear(), capsFacing = CameraFacing.BACK)
        assertEquals(DefaultPresets.ALL.map { it.id }.toSet(), map.keys)
        assertTrue(map.values.none { it.level == CompatLevel.BLOCKED })
    }
}
