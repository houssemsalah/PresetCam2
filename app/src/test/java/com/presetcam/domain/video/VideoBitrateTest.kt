package com.presetcam.domain.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoBitrateTest {
    private val hevc = EncoderSupport(VideoCodec.HEVC, maxBitrate = 120_000_000, maxWidth = 8192, maxHeight = 4320, tenBit = true, hardware = true)
    private val avc = EncoderSupport(VideoCodec.H264, maxBitrate = 100_000_000, maxWidth = 4096, maxHeight = 2176, tenBit = false, hardware = true)

    @Test
    fun `auto keeps the phone's tuning`() {
        assertEquals(0, VideoBitrate.target(BitrateLevel.AUTO, VideoCodec.H264, 3840, 2160, 30, 0))
        val plan = VideoBitrate.plan(ProVideoSettings(), 3840, 2160, 30, hlg = false, encoders = listOf(hevc, avc))
        assertNull(plan.videoMime)
        assertEquals(0, plan.videoBitrate)
    }

    @Test
    fun `levels grow with resolution and frame rate`() {
        val fhd30 = VideoBitrate.target(BitrateLevel.HIGH, VideoCodec.H264, 1920, 1080, 30, 0)
        val fhd60 = VideoBitrate.target(BitrateLevel.HIGH, VideoCodec.H264, 1920, 1080, 60, 0)
        val uhd30 = VideoBitrate.target(BitrateLevel.HIGH, VideoCodec.H264, 3840, 2160, 30, 0)
        assertEquals(40_000_000, fhd30)
        assertTrue(fhd60 > fhd30 && fhd60 < 2 * fhd30)
        assertTrue(uhd30 > 2.5 * fhd30 && uhd30 < 4 * fhd30)
        assertTrue(VideoBitrate.target(BitrateLevel.MAX, VideoCodec.H264, 3840, 2160, 30, 0) >
            VideoBitrate.target(BitrateLevel.HIGH, VideoCodec.H264, 3840, 2160, 30, 0))
    }

    @Test
    fun `max is capped by the encoder and says so`() {
        val plan = VideoBitrate.plan(ProVideoSettings(codec = VideoCodec.HEVC, bitrate = BitrateLevel.MAX), 3840, 2160, 30, false, listOf(hevc, avc))
        assertEquals(RecorderPlan.MIME_HEVC, plan.videoMime)
        assertTrue(plan.videoBitrate <= hevc.maxBitrate)
        assertEquals(hevc.maxBitrate, plan.videoBitrate)
        assertTrue(plan.notes.any { it.contains("Capped") })
    }

    @Test
    fun `hevc falls back to h264 when the phone has no hevc encoder`() {
        val plan = VideoBitrate.plan(ProVideoSettings(codec = VideoCodec.HEVC), 1920, 1080, 30, false, listOf(avc))
        assertEquals(RecorderPlan.MIME_AVC, plan.videoMime)
        assertTrue(plan.notes.isNotEmpty())
    }

    @Test
    fun `hlg is always hevc`() {
        val plan = VideoBitrate.plan(ProVideoSettings(codec = VideoCodec.H264, bitrate = BitrateLevel.HIGH), 3840, 2160, 30, true, listOf(hevc, avc))
        assertTrue(plan.videoMime == null || plan.videoMime == RecorderPlan.MIME_HEVC)
        assertTrue(plan.videoBitrate in 1..hevc.maxBitrate)
        assertTrue(plan.notes.any { it.contains("HEVC") })
    }

    @Test
    fun `audio settings are clamped`() {
        val plan = VideoBitrate.plan(ProVideoSettings(audioBitrateKbps = 999, audioChannels = AudioChannels.MONO), 1920, 1080, 30, false, listOf(avc))
        assertEquals(320_000, plan.audioBitrate)
        assertEquals(1, plan.audioChannels)
    }

    @Test
    fun `megabytes per minute`() {
        assertEquals(375, VideoBitrate.megabytesPerMinute(50_000_000, 0))
    }
}
