package com.presetcam.domain.videoedit

import com.presetcam.domain.videoedit.Fixtures.S
import com.presetcam.domain.videoedit.Fixtures.ok
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineCodecTest {
    private val editor = Fixtures.editor()

    @Test
    fun `a project survives saving and opening`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.SLIDE_UP, 700_000)).ok().timeline
        t = editor.setSpeed(t, t.clips[1].id, 1.5f).ok().timeline
        val m = editor.addAudioTrack(t, AudioTrackKind.MUSIC).ok()
        t = editor.addAudioClip(m.timeline, m.createdId!!, "song", 2 * S, TimeRange(0, 10 * S)).ok().timeline
        t = editor.setCanvas(t, CanvasAspect.SQUARE_1_1, FitMode.FILL).ok().timeline
        val decoded = TimelineCodec.decode(TimelineCodec.encode(t))
        assertEquals(TimelineCodec.Decoded.Ok(t), decoded)
    }

    @Test
    fun `unknown fields from a newer minor version are ignored`() {
        val text = TimelineCodec.encode(Fixtures.threeClips(editor)).dropLast(1) + ",\"futureField\":42}"
        assertTrue(TimelineCodec.decode(text) is TimelineCodec.Decoded.Ok)
    }

    @Test
    fun `a newer format is reported, not misread`() {
        val text = "{\"formatVersion\":${Timeline.FORMAT_VERSION + 1}}"
        assertEquals(TimelineCodec.Decoded.TooNew(Timeline.FORMAT_VERSION + 1), TimelineCodec.decode(text))
    }

    @Test
    fun `broken files come back as broken`() {
        assertTrue(TimelineCodec.decode("not json") is TimelineCodec.Decoded.Broken)
        val badClip = "{\"clips\":[{\"id\":\"x\",\"sourceId\":\"a\",\"sourceStartUs\":5,\"sourceEndUs\":1}]}"
        assertTrue(TimelineCodec.decode(badClip) is TimelineCodec.Decoded.Broken)
    }
}
