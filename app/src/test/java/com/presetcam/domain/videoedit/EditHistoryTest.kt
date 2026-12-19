package com.presetcam.domain.videoedit

import com.presetcam.domain.videoedit.Fixtures.S
import com.presetcam.domain.videoedit.Fixtures.ok
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EditHistoryTest {
    private val editor = Fixtures.editor()
    private val start = Fixtures.threeClips(editor)

    @Test
    fun `undo and redo walk back and forth`() {
        var h = EditHistory(start)
        h = h.record(editor.splitAt(h.present, 5 * S))
        h = h.record(editor.removeClip(h.present, h.present.clips[0].id))
        assertEquals(3, h.present.clips.size)
        assertEquals(EditKind.REMOVE_CLIP, h.undoKind)
        h = h.undo()
        assertEquals(4, h.present.clips.size)
        h = h.undo()
        assertEquals(start, h.present)
        assertFalse(h.canUndo)
        h = h.redo().redo()
        assertEquals(3, h.present.clips.size)
        assertFalse(h.canRedo)
    }

    @Test
    fun `a slider drag with one key is one undo step`() {
        val id = start.clips[0].id
        var h = EditHistory(start)
        for (v in listOf(0.9f, 0.7f, 0.5f, 0.3f)) {
            h = h.record(editor.setClipVolume(h.present, id, v), coalesceKey = "volume:$id")
        }
        assertEquals(1, h.undoDepth)
        assertEquals(0.3f, h.present.clip(id)!!.volume)
        assertEquals(start, h.undo().present)
    }

    @Test
    fun `ending the gesture starts a new step for the same key`() {
        val id = start.clips[0].id
        var h = EditHistory(start)
        h = h.record(editor.setClipVolume(h.present, id, 0.5f), "volume:$id").endGesture()
        h = h.record(editor.setClipVolume(h.present, id, 0.2f), "volume:$id")
        assertEquals(2, h.undoDepth)
        assertEquals(0.5f, h.undo().present.clip(id)!!.volume)
    }

    @Test
    fun `refused and unchanged edits add no step`() {
        val h = EditHistory(start)
        assertSame(h, h.record(editor.splitAt(start, 99 * S)))
        assertSame(h, h.record(editor.moveClip(start, 1, 1)))
    }

    @Test
    fun `a new edit after undo clears redo`() {
        var h = EditHistory(start).record(editor.splitAt(start, 5 * S)).undo()
        assertTrue(h.canRedo)
        h = h.record(editor.removeClip(h.present, h.present.clips[0].id))
        assertFalse(h.canRedo)
    }

    @Test
    fun `old steps fall off past the limit`() {
        var h = EditHistory(start, limit = 3)
        repeat(5) { i -> h = h.record(editor.setClipVolume(h.present, start.clips[0].id, i / 10f + 0.05f)) }
        assertEquals(3, h.undoDepth)
    }
}
