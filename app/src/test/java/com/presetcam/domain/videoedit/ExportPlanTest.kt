package com.presetcam.domain.videoedit

import com.presetcam.domain.videoedit.Fixtures.S
import com.presetcam.domain.videoedit.Fixtures.ok
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportPlanTest {
    private val editor = Fixtures.editor()

    private fun plan(t: Timeline, settings: ExportSettings = ExportSettings()): ExportPlan =
        (ExportPlanner.plan(t, settings) as ExportPlanResult.Ready).plan

    @Test
    fun `cuts only need one lane`() {
        val p = plan(Fixtures.threeClips(editor))
        assertEquals(1, p.videoLanes.size)
        assertEquals(3, p.videoLanes[0].items.size)
        assertTrue(p.videoLanes[0].items.all { it is LaneItem.Video })
        assertEquals(30 * S, p.durationUs)
        assertTrue(p.transitions.isEmpty())
    }

    @Test
    fun `dips stay on one lane and are carried by the clips`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.FADE_THROUGH_WHITE, S)).ok().timeline
        val p = plan(t)
        assertEquals(1, p.videoLanes.size)
        val items = p.videoLanes[0].items.filterIsInstance<LaneItem.Video>()
        assertEquals(Dip(toWhite = true, durationUs = 500_000), items[0].dipOut)
        assertEquals(Dip(toWhite = true, durationUs = 500_000), items[1].dipIn)
        assertNull(items[2].dipIn)
    }

    @Test
    fun `overlapping transitions alternate clips between two lanes with gaps`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransitionForAll(t, Transition(TransitionType.CROSSFADE, S)).ok().timeline
        // a: 0-10, b: 9-19, c: 18-28
        val p = plan(t)
        assertEquals(2, p.videoLanes.size)
        val laneA = p.videoLanes[0].items
        val laneB = p.videoLanes[1].items
        assertEquals(listOf("clip-1", null, "clip-3"), laneA.map { (it as? LaneItem.Video)?.clipId })
        assertEquals(8 * S, (laneA[1] as LaneItem.Gap).durationUs)
        assertEquals(9 * S, (laneB[0] as LaneItem.Gap).durationUs)
        assertEquals("clip-2", (laneB[1] as LaneItem.Video).clipId)
        assertEquals(28 * S, p.videoLanes[0].durationUs)
        assertEquals(listOf(9 * S to 10 * S, 18 * S to 19 * S), p.transitions.map { it.startUs to it.endUs })
        assertEquals(0 to 1, p.transitions[0].outgoingLane to p.transitions[0].incomingLane)
        assertEquals(1 to 0, p.transitions[1].outgoingLane to p.transitions[1].incomingLane)
    }

    @Test
    fun `crossfade placement fades whichever lane is on top`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransitionForAll(t, Transition(TransitionType.CROSSFADE, S)).ok().timeline
        val p = plan(t)
        // First window: incoming lane 1 is on top, so it fades in.
        assertEquals(0.5f, p.lanePlacement(1, 9_500_000).alpha, 1e-4f)
        assertEquals(1f, p.lanePlacement(0, 9_500_000).alpha, 1e-4f)
        // Second window: incoming lane 0 is underneath, so the outgoing lane 1 fades out.
        assertEquals(0.5f, p.lanePlacement(1, 18_500_000).alpha, 1e-4f)
        assertEquals(1f, p.lanePlacement(0, 18_500_000).alpha, 1e-4f)
        // Outside windows nothing changes.
        assertEquals(LanePlacement(), p.lanePlacement(0, 5 * S))
    }

    @Test
    fun `slides move both lanes and wipes ask for the shader`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.SLIDE_LEFT, S)).ok().timeline
        t = editor.setTransition(t, t.clips[1].id, Transition(TransitionType.WIPE_RIGHT, S)).ok().timeline
        val p = plan(t)
        assertEquals(1f, p.lanePlacement(1, 9_500_000).translateX, 1e-4f)
        assertEquals(-1f, p.lanePlacement(0, 9_500_000).translateX, 1e-4f)
        assertTrue(p.transitions[1].needsMaskShader)
        assertTrue(ExportWarning.WIPE_NEEDS_SHADER in p.warnings)
        assertEquals(0.5f, p.lanePlacement(1, 18_500_000).wipeFraction!!, 1e-4f)
    }

    @Test
    fun `muted clips and photos drop their sound`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setClipMuted(t, t.clips[0].id, true).ok().timeline
        t = editor.insertClip(t, "p").ok().timeline
        val items = plan(t).videoLanes[0].items.filterIsInstance<LaneItem.Video>()
        assertEquals(listOf(true, false, false, true), items.map { it.removeAudio })
    }

    @Test
    fun `item gain is in the item's own time`() {
        var t = Fixtures.threeClips(editor)
        t = editor.setTransition(t, t.clips[0].id, Transition(TransitionType.CROSSFADE, 2 * S)).ok().timeline
        val b = plan(t).videoLanes[1].items.filterIsInstance<LaneItem.Video>().first()
        assertEquals(8 * S, b.timelineStartUs)
        assertEquals(0f, b.gain.gainAt(0), 1e-4f)
        assertEquals(1f, b.gain.gainAt(2 * S), 1e-4f)
    }

    @Test
    fun `extra sound is laid out with gaps and cut at the end of the video`() {
        var t = Fixtures.threeClips(editor)
        val m = editor.addAudioTrack(t, AudioTrackKind.MUSIC).ok()
        t = editor.addAudioClip(m.timeline, m.createdId!!, "song", 5 * S, TimeRange(0, 40 * S)).ok().timeline
        t = editor.addAudioClip(t, m.createdId!!, "song", 50 * S, TimeRange(0, 5 * S)).ok().timeline
        val p = plan(t)
        val lane = p.audioLanes.single().items
        assertEquals(5 * S, (lane[0] as LaneItem.Gap).durationUs)
        val song = lane[1] as LaneItem.Audio
        assertEquals(25 * S, song.durationUs)
        assertEquals(25 * S, song.sourceEndUs)
        assertEquals(2, lane.size)
        assertTrue(ExportWarning.AUDIO_PAST_END_TRIMMED in p.warnings)
    }

    @Test
    fun `muted tracks are left out`() {
        var t = Fixtures.threeClips(editor)
        val m = editor.addAudioTrack(t, AudioTrackKind.MUSIC).ok()
        t = editor.addAudioClip(m.timeline, m.createdId!!, "song", 0, TimeRange(0, 5 * S)).ok().timeline
        t = editor.setTrackMuted(t, m.createdId!!, true).ok().timeline
        assertTrue(plan(t).audioLanes.isEmpty())
    }

    @Test
    fun `size follows the canvas and the first clip`() {
        var t = Fixtures.threeClips(editor)
        assertEquals(OutputSize(1920, 1080), plan(t).outputSize)
        t = editor.setCanvas(t, CanvasAspect.PORTRAIT_9_16).ok().timeline
        assertEquals(OutputSize(1080, 1920), plan(t).outputSize)
        t = editor.setCanvas(t, CanvasAspect.PORTRAIT_4_5).ok().timeline
        assertEquals(OutputSize(1080, 1350), plan(t, ExportSettings(resolution = ExportResolution.FHD_1080)).outputSize)
        val rotated = Timeline(sources = listOf(Fixtures.videoA.copy(rotationDegrees = 90)), clips = listOf(VideoClip("x", "a", 0, S)))
        assertEquals(OutputSize(720, 1280), plan(rotated, ExportSettings(resolution = ExportResolution.HD_720)).outputSize)
    }

    @Test
    fun `automatic bitrate and file size`() {
        val p = plan(Fixtures.threeClips(editor), ExportSettings(codec = VideoCodec.H264))
        assertEquals(11_819_520, p.videoBitrate)
        val hevc = plan(Fixtures.threeClips(editor), ExportSettings(codec = VideoCodec.HEVC))
        assertTrue(hevc.videoBitrate < p.videoBitrate)
        assertEquals(((11_819_520L + 192_000) * 30 / 8 * 1.01).toLong(), p.estimatedBytes)
        assertEquals(8_000_000, plan(Fixtures.threeClips(editor), ExportSettings(videoBitrate = 8_000_000)).videoBitrate)
    }

    @Test
    fun `HDR is kept only when every clip is HDR and the codec is HEVC`() {
        val hdrA = Fixtures.videoA.copy(isHdr = true)
        val hdrB = Fixtures.videoB.copy(id = "b", isHdr = true)
        val allHdr = Timeline(sources = listOf(hdrA, hdrB), clips = listOf(VideoClip("1", "a", 0, S), VideoClip("2", "b", 0, S)))
        assertTrue(plan(allHdr).keepHdr)
        val h264 = plan(allHdr, ExportSettings(codec = VideoCodec.H264, hdrMode = HdrMode.KEEP_HDR))
        assertFalse(h264.keepHdr)
        assertTrue(ExportWarning.HDR_NEEDS_HEVC in h264.warnings)
        val mixed = allHdr.copy(sources = listOf(hdrA, Fixtures.videoB))
        val m = plan(mixed)
        assertFalse(m.keepHdr)
        assertTrue(ExportWarning.HDR_MIXED_TONE_MAPPED in m.warnings)
        assertFalse(plan(allHdr, ExportSettings(hdrMode = HdrMode.TONE_MAP_TO_SDR)).keepHdr)
    }

    @Test
    fun `warns about upscaling, frame rate and large files`() {
        val t = Fixtures.threeClips(editor)
        val p = plan(t, ExportSettings(resolution = ExportResolution.UHD_2160, frameRate = 60, videoBitrate = 1_200_000_000 / 10))
        assertTrue(ExportWarning.UPSCALED in p.warnings)
        assertTrue(ExportWarning.FRAME_RATE_ABOVE_SOURCES in p.warnings)
        assertFalse(ExportWarning.LARGE_FILE in p.warnings)
        val long = Timeline(sources = listOf(Fixtures.videoA.copy(durationUs = 600 * S)), clips = listOf(VideoClip("x", "a", 0, 600 * S)))
        assertTrue(ExportWarning.LARGE_FILE in plan(long, ExportSettings(videoBitrate = 100_000_000)).warnings)
    }

    @Test
    fun `refuses an empty timeline and missing files`() {
        assertEquals(ExportPlanResult.Reason.EMPTY_TIMELINE, (ExportPlanner.plan(Timeline(), ExportSettings()) as ExportPlanResult.Invalid).reason)
        val broken = Timeline(clips = listOf(VideoClip("x", "gone", 0, S)))
        assertEquals(ExportPlanResult.Reason.MISSING_SOURCE, (ExportPlanner.plan(broken, ExportSettings()) as ExportPlanResult.Invalid).reason)
    }
}
