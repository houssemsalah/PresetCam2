package com.presetcam.domain.develop

import com.presetcam.domain.Look
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** R-031: picking a look is a history step, so undo, redo and versions bring it back. */
class LookHistoryTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    @Test
    fun undoTakesTheLookAwayAndRedoBringsItBack() {
        val doc = PhotoDocument().withLook(Look.WARM_FILM, 0.6f)
        assertEquals("${Look.WARM_FILM.label} 60%", doc.entries.last().label)
        val undone = doc.undo()
        assertNull(undone.look)
        assertEquals(Look.WARM_FILM, undone.redo().look)
        assertEquals(0.6f, undone.redo().lookStrength, 0f)
    }

    @Test
    fun aSliderAfterTheLookKeepsItAndUndoingTheSliderKeepsItToo() {
        val withLook = PhotoDocument().withLook(Look.COOL, 1f)
        val state = withLook.current.copy(settings = withLook.current.settings.with(DevelopParam.EXPOSURE, 0.5f))
        val moved = withLook.commitSlider(DevelopParam.EXPOSURE, state)
        assertEquals(Look.COOL, moved.look)
        assertEquals(Look.COOL, moved.undo().look)
    }

    @Test
    fun versionsRememberTheLook() {
        val doc = PhotoDocument().withLook(Look.RICH, 0.8f).saveVersion("Rich").withLook(null, 1f)
        assertNull(doc.look)
        val back = doc.restore(doc.versions.single())
        assertEquals(Look.RICH, back.look)
        assertEquals(0.8f, back.lookStrength, 0f)
    }

    @Test
    fun pickingTheLookAlreadyShownAddsNothing() {
        val doc = PhotoDocument().withLook(Look.COOL, 0.5f)
        assertSame(doc, doc.withLook(Look.COOL, 0.5f))
    }

    @Test
    fun anOlderFilesLookStillShowsAndMovesIntoHistoryWhenChanged() {
        // Written before R-031: the look sat beside the history.
        val old = """{"look":"WARM_FILM","lookStrength":0.6}"""
        val doc = json.decodeFromString(PhotoDocument.serializer(), old)
        assertEquals(Look.WARM_FILM, doc.look)
        assertEquals(0.6f, doc.lookStrength, 0f)
        val changed = doc.withLook(Look.COOL, 1f)
        assertEquals(Look.COOL, changed.look)
        assertNull(changed.legacyLook)
        assertNull(changed.undo().look)
    }
}
