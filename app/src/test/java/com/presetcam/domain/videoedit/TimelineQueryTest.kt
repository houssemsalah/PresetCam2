package com.presetcam.domain.videoedit

import com.presetcam.domain.videoedit.Fixtures.S
import com.presetcam.domain.videoedit.Fixtures.ok
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineQueryTest {
    private val editor = Fixtures.editor()

    private fun withTransitions(): Timeline {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.CROSSFADE, 2 * S)).ok().timeline
        t = editor.setTransition(t, t.clips[1].id, Transition(TransitionType.FADE_THROUGH_BLACK, 2 * S)).ok().timeline
        // a: 0-10, b: 8-18, c: 18-28. Crossfade 8-10, dip 17-19.
        return t
    }

    @Test
    fun `single clip frames map to source time with speed`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setSpeed(t, t.clips[1].id, 2f).ok().timeline
        val f = TimelineQuery.frameAt(t, 12 * S) as FrameAt.Single
        assertEquals("b", f.frame.clip.sourceId)
        assertEquals(4 * S, f.frame.sourceUs)
    }

    @Test
    fun `outside the timeline is empty`() {
        val t = Fixtures.threeClips(editor)
        assertEquals(FrameAt.Empty, TimelineQuery.frameAt(t, -1))
        assertEquals(FrameAt.Empty, TimelineQuery.frameAt(t, 30 * S))
        assertEquals(FrameAt.Empty, TimelineQuery.frameAt(Timeline(), 0))
    }

    @Test
    fun `a crossfade shows both clips with eased progress`() {
        val t = withTransitions()
        val f = TimelineQuery.frameAt(t, 9 * S) as FrameAt.Blend
        assertEquals("a", f.outgoing.clip.sourceId)
        assertEquals(9 * S, f.outgoing.sourceUs)
        assertEquals("b", f.incoming.clip.sourceId)
        assertEquals(1 * S, f.incoming.sourceUs)
        assertEquals(0.5f, f.progress, 1e-4f)
    }

    @Test
    fun `a dip fades the outgoing clip out and the incoming clip in`() {
        val t = withTransitions()
        val before = TimelineQuery.frameAt(t, 17_500_000) as FrameAt.Dip
        assertEquals("b", before.frame.clip.sourceId)
        assertEquals(0.5f, before.amount, 1e-4f)
        val after = TimelineQuery.frameAt(t, 18_500_000) as FrameAt.Dip
        assertEquals("c", after.frame.clip.sourceId)
        assertEquals(0.5f, after.amount, 1e-4f)
        assertEquals(false, after.toWhite)
        assertTrue(TimelineQuery.frameAt(t, 19_500_000) is FrameAt.Single)
    }

    @Test
    fun `thumbnails sit in the middle of equal slices`() {
        val t = Fixtures.threeClips(editor)
        val thumbs = TimelineQuery.thumbnailTimes(t, 3)
        assertEquals(listOf(5 * S, 15 * S, 25 * S), thumbs.map { it.first })
        assertEquals(listOf("a", "b", "c"), thumbs.map { it.second.clip.sourceId })
    }

    @Test
    fun `clip lookup and start times`() {
        val t = withTransitions()
        assertEquals(1, TimelineQuery.clipIndexAt(t, 9 * S))
        assertEquals(8 * S, TimelineQuery.startOf(t, t.clips[1].id))
    }

    @Test
    fun `snapping pulls to the nearest edge within tolerance`() {
        val t = Fixtures.threeClips(editor)
        val targets = Snapping.targets(t, playheadUs = 14 * S)
        assertEquals(10 * S, Snapping.snap(10 * S + 60_000, targets))
        assertEquals(14 * S, Snapping.snap(14 * S - 90_000, targets))
        assertEquals(12 * S, Snapping.snap(12 * S, targets))
    }
}
