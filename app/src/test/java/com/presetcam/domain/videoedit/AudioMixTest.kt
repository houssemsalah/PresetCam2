package com.presetcam.domain.videoedit

import com.presetcam.domain.videoedit.Fixtures.S
import com.presetcam.domain.videoedit.Fixtures.ok
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioMixTest {
    private val editor = Fixtures.editor()

    @Test
    fun `envelope interpolates and holds its ends`() {
        val e = GainEnvelope(listOf(GainPoint(0, 0f), GainPoint(10, 1f)))
        assertEquals(0f, e.gainAt(-5), 0f)
        assertEquals(0.5f, e.gainAt(5), 1e-6f)
        assertEquals(1f, e.gainAt(20), 0f)
        assertEquals(0.25f, (e * GainEnvelope.constant(0.5f)).gainAt(5), 1e-6f)
        assertEquals(0.5f, e.shift(10).gainAt(15), 1e-6f)
    }

    @Test
    fun `simplify drops points on a straight line`() {
        val e = GainEnvelope(listOf(GainPoint(0, 0f), GainPoint(5, 0.5f), GainPoint(10, 1f), GainPoint(20, 1f)))
        assertEquals(3, e.simplified().points.size)
    }

    @Test
    fun `plain clips play at their volume times the master volume`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setClipVolume(t, t.clips[0].id, 0.5f).ok().timeline
        t = editor.setMasterVolume(t, 0.8f).ok().timeline
        val e = AudioMix.clipAudioEnvelope(t, 0)
        assertTrue(e.isConstant)
        assertEquals(0.4f, e.gainAt(3 * S), 1e-6f)
    }

    @Test
    fun `a crossfade is equal power`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.CROSSFADE, 2 * S)).ok().timeline
        val out = AudioMix.clipAudioEnvelope(t, 0)
        val inc = AudioMix.clipAudioEnvelope(t, 1)
        assertEquals(1f, out.gainAt(8 * S), 1e-4f)
        assertEquals(0f, out.gainAt(10 * S), 1e-4f)
        assertEquals(0.7071f, out.gainAt(9 * S), 1e-3f)
        assertEquals(0.7071f, inc.gainAt(9 * S), 1e-3f)
        val power = out.gainAt(8_600_000).let { it * it } + inc.gainAt(8_600_000).let { it * it }
        assertEquals(1f, power, 0.02f)
    }

    @Test
    fun `a dip silences the cut`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.FADE_THROUGH_BLACK, 2 * S)).ok().timeline
        assertEquals(0.5f, AudioMix.clipAudioEnvelope(t, 0).gainAt(9_500_000), 1e-4f)
        assertEquals(0f, AudioMix.clipAudioEnvelope(t, 0).gainAt(10 * S), 1e-4f)
        assertEquals(0f, AudioMix.clipAudioEnvelope(t, 1).gainAt(10 * S), 1e-4f)
        assertEquals(1f, AudioMix.clipAudioEnvelope(t, 1).gainAt(11 * S), 1e-4f)
    }

    @Test
    fun `a voiceover ducks the clips' own sound with short ramps`() {
        var t = Fixtures.threeClips(editor)
        val vo = editor.addAudioTrack(t, AudioTrackKind.VOICEOVER).ok()
        t = editor.addAudioClip(vo.timeline, vo.createdId!!, "voice", 4 * S, TimeRange(0, 4 * S)).ok().timeline
        val e = AudioMix.clipAudioEnvelope(t, 0)
        assertEquals(1f, e.gainAt(3 * S), 1e-4f)
        assertEquals(AudioTrack.DEFAULT_DUCK_GAIN, e.gainAt(5 * S), 1e-4f)
        assertEquals(1f, e.gainAt(9 * S), 1e-4f)
        // The ramp is halfway down 125 ms before the voice starts.
        assertEquals((1f + AudioTrack.DEFAULT_DUCK_GAIN) / 2, e.gainAt(4 * S - 125_000), 1e-3f)
    }

    @Test
    fun `nearby voice clips merge into one dip`() {
        var t = Fixtures.threeClips(editor)
        val vo = editor.addAudioTrack(t, AudioTrackKind.VOICEOVER).ok()
        t = editor.addAudioClip(vo.timeline, vo.createdId!!, "voice", 2 * S, TimeRange(0, 2 * S)).ok().timeline
        t = editor.addAudioClip(t, vo.createdId!!, "voice", 4_300_000, TimeRange(5 * S, 7 * S)).ok().timeline
        val e = AudioMix.clipAudioEnvelope(t, 0)
        assertEquals(AudioTrack.DEFAULT_DUCK_GAIN, e.gainAt(4_150_000), 1e-4f)
    }

    @Test
    fun `muted ducking tracks do not duck`() {
        var t = Fixtures.threeClips(editor)
        val vo = editor.addAudioTrack(t, AudioTrackKind.VOICEOVER).ok()
        t = editor.addAudioClip(vo.timeline, vo.createdId!!, "voice", 4 * S, TimeRange(0, 4 * S)).ok().timeline
        t = editor.setTrackMuted(t, vo.createdId!!, true).ok().timeline
        assertTrue(AudioMix.clipAudioEnvelope(t, 0).isConstant)
    }

    @Test
    fun `sound clip fades and track volume`() {
        var t = Fixtures.threeClips(editor)
        val m = editor.addAudioTrack(t, AudioTrackKind.MUSIC).ok()
        val add = editor.addAudioClip(m.timeline, m.createdId!!, "song", 0, TimeRange(0, 10 * S)).ok()
        t = editor.setAudioFades(add.timeline, add.createdId!!, 2 * S, 2 * S).ok().timeline
        t = editor.setTrackVolume(t, m.createdId!!, 0.5f).ok().timeline
        val track = t.audioTrack(m.createdId!!)!!
        val e = AudioMix.audioClipEnvelope(t, track, track.clips.single())
        assertEquals(0f, e.gainAt(0), 0f)
        assertEquals(0.25f, e.gainAt(1 * S), 1e-4f)
        assertEquals(0.5f, e.gainAt(5 * S), 1e-4f)
        assertEquals(0f, e.gainAt(10 * S), 0f)
    }
}
