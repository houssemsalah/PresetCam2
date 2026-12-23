package com.presetcam.ui.editor

import com.presetcam.domain.develop.DevelopGroup
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSection
import com.presetcam.domain.develop.DevelopSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompareScopeTest {
    private val edited = DevelopSettings()
        .with(DevelopParam.EXPOSURE, 0.6f)
        .with(DevelopParam.CURVE_LIGHTS, 20f)
        .with(DevelopParam.TEMPERATURE, 15f)
        .with(DevelopParam.MIX_BLUE_SAT, -30f)

    @Test
    fun `Light takes away only the Light sliders`() {
        val before = CompareScope.without(edited, DevelopGroup.LIGHT, DevelopSection.BASIC)
        assertEquals(0f, before[DevelopParam.EXPOSURE])
        // The tone curve is its own section, and the other groups stay as edited.
        assertEquals(20f, before[DevelopParam.CURVE_LIGHTS])
        assertEquals(15f, before[DevelopParam.TEMPERATURE])
        assertEquals(-30f, before[DevelopParam.MIX_BLUE_SAT])
        assertEquals("Before Light", CompareScope.title(DevelopGroup.LIGHT, DevelopSection.BASIC))
    }

    @Test
    fun `Colour mix takes away only the mix`() {
        val before = CompareScope.without(edited, DevelopGroup.COLOR, DevelopSection.MIX)
        assertEquals(0f, before[DevelopParam.MIX_BLUE_SAT])
        assertEquals(15f, before[DevelopParam.TEMPERATURE])
        assertEquals(0.6f, before[DevelopParam.EXPOSURE])
        assertEquals("Before Colour mix", CompareScope.title(DevelopGroup.COLOR, DevelopSection.MIX))
    }

    @Test
    fun `Moving a slider inside the section leaves the before image as it is`() {
        val moved = edited.with(DevelopParam.EXPOSURE, 1.4f).with(DevelopParam.CONTRAST, 30f)
        assertEquals(
            CompareScope.without(edited, DevelopGroup.LIGHT, DevelopSection.BASIC),
            CompareScope.without(moved, DevelopGroup.LIGHT, DevelopSection.BASIC),
        )
    }

    @Test
    fun `A section with no change has nothing to compare`() {
        assertFalse(CompareScope.changes(edited, DevelopGroup.EFFECTS, DevelopSection.BASIC))
        assertFalse(CompareScope.changes(edited, DevelopGroup.COLOR, DevelopSection.GRADING))
        assertTrue(CompareScope.changes(edited, DevelopGroup.COLOR, DevelopSection.BASIC))
    }
}
