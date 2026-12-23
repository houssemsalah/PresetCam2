package com.presetcam.domain.develop

import com.presetcam.domain.Look
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** An imported .cube style takes the look's place in the history (R-053). */
class LutStyleTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun aLutStyleReplacesTheLookAndUndoBringsTheLookBack() {
        val withLook = PhotoDocument().withLook(Look.RICH, 0.8f)
        val withLut = withLook.withLut("cube-1", "Teal film", 0.6f)
        assertEquals("cube-1", withLut.lut)
        assertNull(withLut.look)
        assertEquals(0.6f, withLut.lookStrength, 0f)
        assertEquals("Teal film 60%", withLut.entries.last().label)
        val back = withLut.undo()
        assertNull(back.lut)
        assertEquals(Look.RICH, back.look)
        assertEquals(0.8f, back.lookStrength, 0f)
    }

    @Test
    fun pickingALookOrNoLookTakesTheLutStyleOff() {
        val withLut = PhotoDocument().withLut("cube-1", "Teal film", 1f)
        val looked = withLut.withLook(Look.COOL, 1f)
        assertNull(looked.lut)
        assertEquals(Look.COOL, looked.look)
        // "Remove look" while only a LUT style is on still removes it.
        val removed = withLut.withLook(null, 1f)
        assertNull(removed.lut)
        assertEquals(withLut.entries.size + 1, removed.entries.size)
        assertNull(withLut.withLut(null, "Teal film", 1f).lut)
    }

    @Test
    fun theSameLutStyleAtTheSameStrengthAddsNothing() {
        val doc = PhotoDocument().withLut("cube-1", "Teal film", 0.5f)
        assertSame(doc, doc.withLut("cube-1", "Teal film", 0.5f))
        assertEquals(doc.entries.size + 1, doc.withLut("cube-1", "Teal film", 0.7f).entries.size)
    }

    @Test
    fun anOlderFileReadsWithNoLutStyleAndTheLutIsSavedAndReadBack() {
        val old = json.decodeFromString(PhotoDocument.serializer(), """{"entries":[{"label":"Original","state":{}}]}""")
        assertNull(old.lut)
        val doc = old.withLut("cube-1", "Teal film", 0.4f)
        val read = json.decodeFromString(PhotoDocument.serializer(), json.encodeToString(PhotoDocument.serializer(), doc))
        assertEquals("cube-1", read.lut)
        assertEquals(0.4f, read.lookStrength, 0f)
    }

    @Test
    fun copyAndPasteBringTheLutStyleAlong() {
        val copied = EditPaste.copy(DevelopSettings(), null, 0.7f, lut = "cube-1")
        assertEquals("Look", copied.label)
        val target = EditState(look = Look.RICH, lookStrength = 1f)
        val pasted = EditPaste.apply(target, copied)
        assertEquals("cube-1", pasted.lut)
        assertNull(pasted.look)
        assertEquals(0.7f, pasted.lookStrength, 0f)
        // A look copied from a photo without a LUT style replaces one that is there.
        val lookCopied = EditPaste.copy(DevelopSettings(), Look.COOL, 1f)
        assertNull(EditPaste.apply(pasted, lookCopied).lut)
    }
}
