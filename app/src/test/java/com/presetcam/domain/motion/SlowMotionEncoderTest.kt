package com.presetcam.domain.motion

import com.presetcam.domain.motion.SlowMotionEncoder.Caps
import com.presetcam.domain.motion.SlowMotionEncoder.Codec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R6: the slow-motion encoder is one that says it keeps up with the size and rate. */
class SlowMotionEncoderTest {
    private val avc = SlowMotionEncoder.MIME_AVC
    private val hevc = SlowMotionEncoder.MIME_HEVC

    @Test
    fun h264IsTakenWhenOneOfItsEncodersKeepsUp() {
        // A software H.264 encoder that only reaches 120 fps and a hardware one that reaches 240.
        val caps = listOf(
            Caps(avc, performancePointCovers = false, declaresSizeAndRate = false),
            Caps(avc, performancePointCovers = true, declaresSizeAndRate = false),
            Caps(hevc, performancePointCovers = true, declaresSizeAndRate = false),
        )
        assertEquals(Codec.H264, SlowMotionEncoder.choose(caps))
    }

    @Test
    fun hevcIsTakenWhenNoH264EncoderReachesTheRate() {
        // FHD240: H.264 declares only 120 fps, HEVC declares 240.
        val caps = listOf(
            Caps(avc, performancePointCovers = false, declaresSizeAndRate = false),
            Caps(hevc, performancePointCovers = true, declaresSizeAndRate = false),
        )
        assertEquals(Codec.HEVC, SlowMotionEncoder.choose(caps))
    }

    @Test
    fun performancePointsDecideOverTheDeclaredSupport() {
        // Points that don't cover the rate win over a declared size and rate (which is often optimistic).
        assertFalse(Caps(avc, performancePointCovers = false, declaresSizeAndRate = true).handles)
        // Without points, the declared support decides.
        assertTrue(Caps(avc, performancePointCovers = null, declaresSizeAndRate = true).handles)
        assertFalse(Caps(avc, performancePointCovers = null, declaresSizeAndRate = false).handles)
        assertEquals(Codec.H264, SlowMotionEncoder.choose(listOf(Caps(avc, null, true), Caps(hevc, true, false))))
    }

    @Test
    fun noneQualifyingMeansNoChoice() {
        val caps = listOf(
            Caps(avc, performancePointCovers = false, declaresSizeAndRate = false),
            Caps(hevc, performancePointCovers = null, declaresSizeAndRate = false),
        )
        assertNull(SlowMotionEncoder.choose(caps))
        assertNull(SlowMotionEncoder.choose(emptyList()))
    }

    @Test
    fun otherCodecsAndMimeCaseAreHandled() {
        // A VP9 encoder that keeps up is not a slow-motion choice; mime types compare without case.
        assertNull(SlowMotionEncoder.choose(listOf(Caps("video/x-vnd.on2.vp9", true, true))))
        assertEquals(Codec.HEVC, SlowMotionEncoder.choose(listOf(Caps("VIDEO/HEVC", true, false))))
    }
}
