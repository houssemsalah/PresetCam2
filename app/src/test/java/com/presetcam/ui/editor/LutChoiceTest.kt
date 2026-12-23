package com.presetcam.ui.editor

import com.presetcam.domain.Look
import com.presetcam.domain.presetimport.CubeLut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** An imported .cube style in the Looks tab, in the look's place (R-053). */
class LutChoiceTest {
    private val table = CubeLut.identity(2)
    private val teal = LookChoice(Look.NONE, 0.6f, lutId = "cube-1", lutName = "Teal film", lut = table)

    @Test
    fun theStylesNameAndStrengthAreShown() {
        assertEquals("Teal film 60 %", EditorLookMath.label(teal))
        assertEquals("Teal film", EditorLookMath.label(teal.atFull))
    }

    @Test
    fun itChangesThePhotoOnlyOnceItsTableIsReadAndAboveZero() {
        assertTrue(teal.active)
        assertFalse(teal.copy(lut = null).active)
        assertFalse(teal.copy(strength = 0f).active)
    }

    @Test
    fun tappingALookWhileAStyleIsOnPutsThatLookOnAtFull() {
        val picked = EditorLookMath.pick(teal, Look.NONE)
        assertEquals(LookChoice(Look.NONE, 1f), picked)
        assertNull(picked.lutId)
        assertEquals(LookChoice(Look.COOL, 1f), EditorLookMath.pick(teal, Look.COOL))
    }
}
