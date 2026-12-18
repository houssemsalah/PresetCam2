package com.presetcam.domain.develop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DevelopSettingsTest {
    @Test
    fun exposureSnapsToHundredthsAndFormatsWithSign() {
        val p = DevelopParam.EXPOSURE
        assertEquals(0.46f, p.snap(0.456f), 1e-6f)
        assertEquals("+0.46", p.format(0.456f))
        assertEquals("-1.50", p.format(-1.5f))
        assertEquals("0.00", p.format(0.001f))
        assertEquals(5f, p.snap(9f), 0f)
    }

    @Test
    fun typedValuesAcceptCommaAndRejectOutOfRange() {
        assertEquals(-1.5f, DevelopParam.EXPOSURE.parse("-1,5")!!, 1e-6f)
        assertEquals(12f, DevelopParam.CONTRAST.parse("+12")!!, 0f)
        assertNull(DevelopParam.CONTRAST.parse("200"))
        assertNull(DevelopParam.CONTRAST.parse("abc"))
        assertEquals(1.2f, DevelopParam.SHARPEN_RADIUS.parse("1.23")!!, 1e-6f)
    }

    @Test
    fun defaultsAreNotStored() {
        val s = DevelopSettings().with(DevelopParam.CONTRAST, 20f).with(DevelopParam.VIGNETTE_MIDPOINT, 50f)
        assertEquals(setOf(DevelopParam.CONTRAST), s.values.keys)
        assertTrue(s.with(DevelopParam.CONTRAST, 0f).isDefault)
        assertEquals(50f, s[DevelopParam.VIGNETTE_MIDPOINT], 0f)
    }

    @Test
    fun resetGroupOnlyTouchesThatGroup() {
        val s = DevelopSettings().with(DevelopParam.EXPOSURE, 1f).with(DevelopParam.SHADOWS, 20f).with(DevelopParam.SATURATION, 30f)
        val r = s.reset(DevelopGroup.LIGHT)
        assertTrue(r.isDefault(DevelopGroup.LIGHT))
        assertFalse(r.isDefault(DevelopGroup.COLOR))
        assertEquals("Reset Light", r.describeChange(s))
    }

    @Test
    fun changeDescriptionsNameTheSlider() {
        val a = DevelopSettings()
        assertEquals("Vignette midpoint 30", a.with(DevelopParam.VIGNETTE_MIDPOINT, 30f).describeChange(a))
        assertEquals("Exposure +0.70", a.with(DevelopParam.EXPOSURE, 0.7f).describeChange(a))
    }

    @Test
    fun everyChildFollowsItsParentInTheSameGroup() {
        DevelopParam.entries.forEach { p ->
            p.parent?.let { parent ->
                assertEquals(parent.group, p.group)
                assertTrue(DevelopParam.entries.indexOf(parent) < DevelopParam.entries.indexOf(p))
            }
            assertTrue(p.default in p.min..p.max)
        }
    }
}
