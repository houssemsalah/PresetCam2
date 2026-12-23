package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R-028: an imported style sets what it changes and keeps the photo's other edits. */
class StyleApplyTest {
    private val colourStyle = UserStyle(
        id = "a",
        name = "Warm Film",
        settings = DevelopSettings().with(DevelopParam.TEMPERATURE, 18f).with(DevelopParam.SATURATION, -10f),
    )

    @Test
    fun styleReplacesItsGroupsAndKeepsTheRest() {
        val photo = DevelopSettings().with(DevelopParam.EXPOSURE, 0.4f).with(DevelopParam.VIBRANCE, 25f)
        val out = StyleApply.onto(photo, colourStyle)
        assertEquals(0.4f, out[DevelopParam.EXPOSURE], 1e-4f) // Light untouched
        assertEquals(18f, out[DevelopParam.TEMPERATURE], 1e-4f)
        assertEquals(-10f, out[DevelopParam.SATURATION], 1e-4f)
        assertEquals(0f, out[DevelopParam.VIBRANCE], 1e-4f) // Colour is the style's, as in Lightroom
    }

    @Test
    fun applyingTwiceIsTheSameAsOnce() {
        val once = StyleApply.onto(DevelopSettings(), colourStyle)
        assertEquals(once, StyleApply.onto(once, colourStyle))
    }

    @Test
    fun lutStylesWithTheirTableAreOfferedButEmptyStylesAreNot() {
        // R-053: a .cube style is drawn in the look's place, so it is offered once its table is saved.
        val lut = colourStyle.copy(id = "b", source = StyleSource.CUBE, lutFile = "lut-b.bin", lutSize = 33)
        val lutWithoutTable = UserStyle(id = "d", name = "Lost table", source = StyleSource.CUBE)
        val empty = UserStyle(id = "c", name = "Nothing")
        assertEquals(listOf(colourStyle, lut), StyleApply.usable(listOf(colourStyle, lut, empty, lutWithoutTable)))
        assertTrue(StyleApply.isLut(lut))
        assertFalse(StyleApply.isLut(colourStyle))
        assertEquals("Style Warm Film", StyleApply.label(colourStyle))
    }
}
