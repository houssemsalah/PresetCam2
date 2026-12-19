package com.presetcam.domain.videoedit

import com.presetcam.domain.videoedit.Fixtures.S
import com.presetcam.domain.videoedit.Fixtures.ok
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEditorTest {
    private val editor = Fixtures.editor()

    private fun rejected(result: EditResult): EditError =
        (result as? EditResult.Rejected)?.error ?: throw AssertionError("expected a refusal, got $result")

    @Test
    fun `clips play back to back`() {
        val t = Fixtures.threeClips(editor)
        assertEquals(30 * S, t.durationUs)
        assertEquals(listOf(0L, 10 * S, 20 * S), t.placedClips().map { it.startUs })
    }

    @Test
    fun `a photo gets three seconds and can be held up to a minute`() {
        var t = Fixtures.threeClips(editor)
        val added = editor.insertClip(t, "p", index = 0).ok()
        t = added.timeline
        assertEquals(MediaSource.DEFAULT_IMAGE_DURATION_US, t.clips[0].durationUs)
        t = editor.trimClip(t, added.createdId!!, Edge.END, 120 * S).ok().timeline
        assertEquals(MediaSource.MAX_IMAGE_DURATION_US, t.clips[0].durationUs)
    }

    @Test
    fun `refuses sound files and unknown sources on the picture track`() {
        val t = Fixtures.threeClips(editor)
        assertEquals(EditError.WRONG_SOURCE_KIND, rejected(editor.insertClip(t, "song")))
        assertEquals(EditError.UNKNOWN_SOURCE, rejected(editor.insertClip(t, "nope")))
        assertEquals(EditError.OUT_OF_SOURCE, rejected(editor.insertClip(t, "a", sourceRange = TimeRange(0, 11 * S))))
        assertEquals(EditError.INDEX_OUT_OF_RANGE, rejected(editor.insertClip(t, "a", index = 9)))
    }

    @Test
    fun `adding the same source twice is harmless, a different one with the same id is refused`() {
        val t = Fixtures.threeClips(editor)
        assertEquals(t, editor.addSource(t, Fixtures.videoA).ok().timeline)
        assertEquals(EditError.DUPLICATE_ID, rejected(editor.addSource(t, Fixtures.videoA.copy(uri = "content://other"))))
    }

    @Test
    fun `a source can only be removed once nothing uses it`() {
        var t = Fixtures.threeClips(editor)
        assertEquals(EditError.SOURCE_IN_USE, rejected(editor.removeSource(t, "a")))
        t = editor.removeClip(t, t.clips[0].id).ok().timeline
        t = editor.removeSource(t, "a").ok().timeline
        assertNull(t.source("a"))
    }

    @Test
    fun `trimming the start moves the source in point and shortens the clip`() {
        var t = Fixtures.threeClips(editor)
        val id = t.clips[1].id
        t = editor.trimClip(t, id, Edge.START, 2 * S).ok().timeline
        assertEquals(2 * S, t.clip(id)!!.sourceStartUs)
        assertEquals(28 * S, t.durationUs)
        assertEquals(18 * S, t.placedClips()[2].startUs)
    }

    @Test
    fun `trims stop at the source ends and at the shortest clip`() {
        var t = Fixtures.threeClips(editor)
        val id = t.clips[0].id
        t = editor.trimClip(t, id, Edge.START, -5 * S).ok().timeline
        assertEquals(0L, t.clip(id)!!.sourceStartUs)
        t = editor.trimClip(t, id, Edge.END, 5 * S).ok().timeline
        assertEquals(10 * S, t.clip(id)!!.sourceEndUs)
        t = editor.trimClip(t, id, Edge.START, 20 * S).ok().timeline
        assertEquals(VideoClip.MIN_DURATION_US, t.clip(id)!!.durationUs)
    }

    @Test
    fun `trims on a fast clip are converted to source time`() {
        var t = Fixtures.threeClips(editor)
        val id = t.clips[0].id
        t = editor.setSpeed(t, id, 2f).ok().timeline
        assertEquals(5 * S, t.clip(id)!!.durationUs)
        t = editor.trimClip(t, id, Edge.END, -1 * S).ok().timeline
        assertEquals(8 * S, t.clip(id)!!.sourceEndUs)
        assertEquals(4 * S, t.clip(id)!!.durationUs)
    }

    @Test
    fun `split cuts the clip under the playhead and keeps the outgoing transition on the second half`() {
        var t = Fixtures.threeClips(editor)
        val first = t.clips[0].id
        t = editor.setTransition(t, first, Transition(TransitionType.FADE_THROUGH_BLACK, S)).ok().timeline
        val result = editor.splitAt(t, 4 * S).ok()
        t = result.timeline
        assertEquals(4, t.clips.size)
        assertEquals(TimeRange(0, 4 * S), t.clips[0].sourceRange)
        assertEquals(TimeRange(4 * S, 10 * S), t.clips[1].sourceRange)
        assertNull(t.clips[0].transitionOut)
        assertEquals(TransitionType.FADE_THROUGH_BLACK, t.clips[1].transitionOut?.type)
        assertEquals(result.createdId, t.clips[1].id)
        assertEquals(30 * S, t.durationUs)
    }

    @Test
    fun `split respects speed`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setSpeed(t, t.clips[0].id, 0.5f).ok().timeline
        t = editor.splitAt(t, 4 * S).ok().timeline
        assertEquals(2 * S, t.clips[0].sourceEndUs)
        assertEquals(4 * S, t.clips[0].durationUs)
    }

    @Test
    fun `split is refused inside a crossfade, near an edge and past the end`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.CROSSFADE, S)).ok().timeline
        // The second clip now starts at 9 s and the crossfade runs 9 s to 10 s.
        assertEquals(EditError.INSIDE_TRANSITION, rejected(editor.splitAt(t, 9_500_000)))
        assertEquals(EditError.TOO_SHORT, rejected(editor.splitAt(t, 50_000)))
        assertEquals(EditError.NOT_ON_A_CLIP, rejected(editor.splitAt(t, 40 * S)))
    }

    @Test
    fun `moving a clip keeps its transition, and the last clip loses it`() {
        var t = Fixtures.threeClips(editor)
        val a = t.clips[0].id
        t = editor.setTransition(t, a, Transition(TransitionType.CROSSFADE)).ok().timeline
        t = editor.moveClip(t, 0, 1).ok().timeline
        assertEquals(a, t.clips[1].id)
        assertEquals(TransitionType.CROSSFADE, t.clips[1].transitionOut?.type)
        t = editor.moveClip(t, 1, 2).ok().timeline
        assertEquals(a, t.clips[2].id)
        assertNull(t.clips[2].transitionOut)
    }

    @Test
    fun `duplicate puts a copy with a new id right after`() {
        var t = Fixtures.threeClips(editor)
        val original = t.clips[1]
        val r = editor.duplicateClip(t, original.id).ok()
        t = r.timeline
        assertEquals(4, t.clips.size)
        assertEquals(original.copy(id = r.createdId!!), t.clips[2])
        assertNotEquals(original.id, r.createdId)
    }

    @Test
    fun `transitions are shortened to fit and refused on the last clip`() {
        var t = Fixtures.threeClips(editor)
        t = editor.trimClip(t, t.clips[1].id, Edge.END, -8 * S).ok().timeline // middle clip 2 s
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.CROSSFADE, 3 * S)).ok().timeline
        assertEquals(1 * S, t.clips[0].transitionOut!!.durationUs)
        assertEquals(EditError.LAST_CLIP, rejected(editor.setTransition(t, t.clips[2].id, Transition(TransitionType.CROSSFADE))))
    }

    @Test
    fun `shortening a clip later shortens its transitions`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.CROSSFADE, 2 * S)).ok().timeline
        t = editor.trimClip(t, t.clips[1].id, Edge.END, -8 * S).ok().timeline
        assertEquals(1 * S, t.clips[0].transitionOut!!.durationUs)
        t = editor.trimClip(t, t.clips[1].id, Edge.END, -10 * S).ok().timeline // 100 ms clip
        assertNull(t.clips[0].transitionOut)
    }

    @Test
    fun `overlapping transitions shorten the timeline, dips do not`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.CROSSFADE, S)).ok().timeline
        t = editor.setTransition(t, t.clips[1].id, Transition(TransitionType.FADE_THROUGH_WHITE, S)).ok().timeline
        assertEquals(29 * S, t.durationUs)
        assertTrue(t.hasOverlappingTransitions)
        assertEquals(listOf(TimeRange(9 * S, 10 * S), TimeRange(18_500_000, 19_500_000)), t.placedTransitions().map { it.range })
    }

    @Test
    fun `one transition for every cut`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransitionForAll(t, Transition(TransitionType.SLIDE_LEFT)).ok().timeline
        assertEquals(listOf(TransitionType.SLIDE_LEFT, TransitionType.SLIDE_LEFT, null), t.clips.map { it.transitionOut?.type })
        t = editor.setTransitionForAll(t, null).ok().timeline
        assertTrue(t.clips.all { it.transitionOut == null })
    }

    @Test
    fun `speed is clamped and changes the clip length`() {
        var t = Fixtures.threeClips(editor)
        val id = t.clips[0].id
        t = editor.setSpeed(t, id, 50f).ok().timeline
        assertEquals(Speed.MAX, t.clip(id)!!.speed)
        assertEquals(1 * S, t.clip(id)!!.durationUs)
        t = editor.setSpeed(t, id, 0.25f).ok().timeline
        assertEquals(40 * S, t.clip(id)!!.durationUs)
    }

    @Test
    fun `detaching sound mutes the clip and lines the sound up with it`() {
        var t = Fixtures.threeClips(editor)
        val id = t.clips[1].id
        t = editor.setSpeed(t, id, 2f).ok().timeline
        val r = editor.detachAudio(t, id).ok()
        t = r.timeline
        assertTrue(t.clip(id)!!.muted)
        val audio = t.audioTracks.single().clips.single()
        assertEquals(10 * S, audio.timelineStartUs)
        assertEquals(5 * S, audio.durationUs)
        assertEquals(r.createdId, audio.id)
    }

    @Test
    fun `volume and mute`() {
        var t = Fixtures.threeClips(editor)
        val id = t.clips[0].id
        t = editor.setClipVolume(t, id, 5f).ok().timeline
        assertEquals(Gain.MAX, t.clip(id)!!.volume)
        t = editor.setClipMuted(t, id, true).ok().timeline
        assertEquals(0f, t.clip(id)!!.effectiveVolume)
    }
}
