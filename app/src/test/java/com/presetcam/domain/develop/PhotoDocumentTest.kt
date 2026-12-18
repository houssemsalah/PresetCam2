package com.presetcam.domain.develop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoDocumentTest {
    private fun state(c: Float) = EditState(DevelopSettings().with(DevelopParam.CONTRAST, c))

    @Test
    fun undoRedoAndANewChangeDropsTheRedoTail() {
        var d = PhotoDocument().commitSlider(DevelopParam.CONTRAST, state(10f)).commitSlider(DevelopParam.CONTRAST, state(20f))
        assertEquals(listOf("Original", "Contrast +10", "Contrast +20"), d.entries.map { it.label })
        d = d.undo()
        assertEquals(10f, d.current.settings[DevelopParam.CONTRAST], 0f)
        assertTrue(d.canRedo)
        d = d.commit("Contrast +5", state(5f))
        assertFalse(d.canRedo)
        assertEquals(3, d.entries.size)
        assertTrue(d.undo().undo().current.isOriginal)
    }

    @Test
    fun anUnchangedStateIsNotAStep() {
        val d = PhotoDocument().commit("x", state(10f))
        assertSame(d, d.commit("y", state(10f)))
    }

    @Test
    fun theOriginalStaysFirstWhenTheListIsFull() {
        var d = PhotoDocument()
        for (i in 1..PhotoDocument.MAX_ENTRIES + 20) d = d.commit("c$i", state((i % 200 - 100).toFloat().let { if (it == 0f) 1f else it }))
        assertEquals(PhotoDocument.MAX_ENTRIES, d.entries.size)
        assertEquals("Original", d.entries.first().label)
        assertEquals(d.entries.lastIndex, d.position)
    }

    @Test
    fun versionsSaveReplaceAndRestoreAsAStep() {
        var d = PhotoDocument().commit("a", state(10f)).saveVersion("  Warm ")
        d = d.commit("b", state(40f)).saveVersion("Warm")
        assertEquals(1, d.versions.size)
        assertEquals(40f, d.versions[0].state.settings[DevelopParam.CONTRAST], 0f)
        d = d.commit("c", state(-30f)).restore(d.versions[0])
        assertEquals("Restored Warm", d.entries.last().label)
        assertEquals(40f, d.current.settings[DevelopParam.CONTRAST], 0f)
        assertEquals("Version 2", d.saveVersion(" ").versions.last().name)
    }
}
