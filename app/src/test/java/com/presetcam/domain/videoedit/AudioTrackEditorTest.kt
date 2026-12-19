package com.presetcam.domain.videoedit

import com.presetcam.domain.videoedit.Fixtures.S
import com.presetcam.domain.videoedit.Fixtures.ok
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioTrackEditorTest {
    private val editor = Fixtures.editor()

    private fun withMusic(): Pair<Timeline, String> {
        var t = Fixtures.threeClips(editor)
        val r = editor.addAudioTrack(t, AudioTrackKind.MUSIC).ok()
        return r.timeline to r.createdId!!
    }

    @Test
    fun `voiceover tracks duck by default, music does not`() {
        var (t, music) = withMusic()
        val voice = editor.addAudioTrack(t, AudioTrackKind.VOICEOVER).ok()
        t = voice.timeline
        assertFalse(t.audioTrack(music)!!.ducksClipAudio)
        assertTrue(t.audioTrack(voice.createdId!!)!!.ducksClipAudio)
    }

    @Test
    fun `sound clips on one track may not overlap`() {
        var (t, track) = withMusic()
        t = editor.addAudioClip(t, track, "song", 0, TimeRange(0, 5 * S)).ok().timeline
        val clash = editor.addAudioClip(t, track, "song", 4 * S, TimeRange(0, 5 * S))
        assertEquals(EditError.OVERLAPS_AUDIO, (clash as EditResult.Rejected).error)
        t = editor.addAudioClip(t, track, "song", 5 * S, TimeRange(10 * S, 15 * S)).ok().timeline
        assertEquals(listOf(0L, 5 * S), t.audioTrack(track)!!.clips.map { it.timelineStartUs })
    }

    @Test
    fun `a photo has no sound to add`() {
        val (t, track) = withMusic()
        assertEquals(EditError.NO_AUDIO, (editor.addAudioClip(t, track, "p", 0) as EditResult.Rejected).error)
    }

    @Test
    fun `move to another track, refused where it would overlap`() {
        var (t, music) = withMusic()
        val fx = editor.addAudioTrack(t, AudioTrackKind.EFFECTS).ok()
        t = fx.timeline
        val first = editor.addAudioClip(t, music, "song", 0, TimeRange(0, 5 * S)).ok()
        t = first.timeline
        t = editor.addAudioClip(t, fx.createdId!!, "voice", 0, TimeRange(0, 3 * S)).ok().timeline
        assertTrue(editor.moveAudioClip(t, first.createdId!!, 1 * S, fx.createdId) is EditResult.Rejected)
        t = editor.moveAudioClip(t, first.createdId!!, 3 * S, fx.createdId).ok().timeline
        assertTrue(t.audioTrack(music)!!.clips.isEmpty())
        assertEquals(2, t.audioTrack(fx.createdId!!)!!.clips.size)
    }

    @Test
    fun `trimming the start keeps the rest of the sound in place`() {
        var (t, track) = withMusic()
        val add = editor.addAudioClip(t, track, "song", 2 * S, TimeRange(10 * S, 20 * S)).ok()
        t = editor.trimAudioClip(add.timeline, add.createdId!!, Edge.START, 3 * S).ok().timeline
        val c = t.audioTrack(track)!!.clips.single()
        assertEquals(13 * S, c.sourceStartUs)
        assertEquals(5 * S, c.timelineStartUs)
        assertEquals(12 * S, c.timelineEndUs)
    }

    @Test
    fun `trimming the start backwards stops at the timeline start`() {
        var (t, track) = withMusic()
        val add = editor.addAudioClip(t, track, "song", 2 * S, TimeRange(10 * S, 20 * S)).ok()
        t = editor.trimAudioClip(add.timeline, add.createdId!!, Edge.START, -5 * S).ok().timeline
        val c = t.audioTrack(track)!!.clips.single()
        assertEquals(0L, c.timelineStartUs)
        assertEquals(8 * S, c.sourceStartUs)
        assertEquals(12 * S, c.timelineEndUs)
    }

    @Test
    fun `split keeps the fade in on the first part and the fade out on the second`() {
        var (t, track) = withMusic()
        val add = editor.addAudioClip(t, track, "song", 0, TimeRange(0, 10 * S)).ok()
        t = editor.setAudioFades(add.timeline, add.createdId!!, 2 * S, 3 * S).ok().timeline
        val r = editor.splitAudioClip(t, add.createdId!!, 4 * S).ok()
        val clips = r.timeline.audioTrack(track)!!.clips
        assertEquals(listOf(2 * S, 0L), clips.map { it.fadeInUs })
        assertEquals(listOf(0L, 3 * S), clips.map { it.fadeOutUs })
        assertEquals(listOf(TimeRange(0, 4 * S), TimeRange(4 * S, 10 * S)), clips.map { it.timelineRange })
    }

    @Test
    fun `fades are shortened to fit the clip`() {
        var (t, track) = withMusic()
        val add = editor.addAudioClip(t, track, "song", 0, TimeRange(0, 4 * S)).ok()
        t = editor.setAudioFades(add.timeline, add.createdId!!, 4 * S, 4 * S).ok().timeline
        val c = t.audioTrack(track)!!.clips.single()
        assertEquals(4 * S, c.fadeInUs + c.fadeOutUs)
    }

    @Test
    fun `track volume, mute and ducking settings`() {
        var (t, track) = withMusic()
        t = editor.setTrackVolume(t, track, 0.5f).ok().timeline
        t = editor.setTrackDucking(t, track, true, 0.1f).ok().timeline
        t = editor.setTrackMuted(t, track, true).ok().timeline
        val tr = t.audioTrack(track)!!
        assertEquals(0.5f, tr.volume)
        assertTrue(tr.ducksClipAudio)
        assertEquals(0.1f, tr.duckGain)
        assertEquals(0f, tr.effectiveVolume)
        t = editor.removeAudioTrack(t, track).ok().timeline
        assertTrue(t.audioTracks.isEmpty())
    }
}
