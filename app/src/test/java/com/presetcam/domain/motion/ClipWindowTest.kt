package com.presetcam.domain.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R14 / ST32: a motion photo keeps the 1.5 s before the shutter press, starting on a key frame. */
class ClipWindowTest {
    private data class S(val ptsUs: Long, val key: Boolean)

    private val before = 1_500_000L
    private val after = 1_500_000L

    /** 30 fps from [fromUs] to [toUs], a key frame every [gopFrames] frames, the first one a key frame. */
    private fun stream(fromUs: Long, toUs: Long, gopFrames: Int = 30): List<S> {
        val out = ArrayList<S>()
        var t = fromUs
        var i = 0
        while (t <= toUs) {
            out += S(t, i % gopFrames == 0)
            t += 33_333
            i++
        }
        return out
    }

    private fun cut(samples: List<S>, shutterUs: Long) =
        ClipWindow.cut(samples, { it.ptsUs }, { it.key }, shutterUs, before, after)

    @Test
    fun aFullBufferKeepsTheWholeSecondAndAHalfBeforeTheShutter() {
        val shutter = 10_000_000L
        val c = cut(stream(6_500_000, 12_000_000), shutter)!!
        // Starts on the last key frame at or before shutter - 1.5 s: never later, so nothing is lost.
        assertTrue(c.samples.first().key)
        assertTrue(c.samples.first().ptsUs <= shutter - before)
        assertTrue(c.preRollUs >= before)
        assertFalse(ClipWindow.shortPreRoll(c.preRollUs, before))
        // Ends at the last sample within 1.5 s after it.
        assertTrue(c.samples.last().ptsUs <= shutter + after)
        assertTrue(c.samples.last().ptsUs > shutter + after - 33_334)
        // The still sits at its own time in the clip.
        assertEquals(shutter - c.firstUs, c.presentationUs)
        assertEquals(c.samples.last().ptsUs - c.firstUs, c.lengthUs)
    }

    @Test
    fun timestampsAreRebasedSoTheClipStartsAtZero() {
        val c = cut(stream(6_500_000, 12_000_000), 10_000_000)!!
        assertEquals(0L, c.rebasedUs(c.samples.first().ptsUs))
        assertEquals(c.lengthUs, c.rebasedUs(c.samples.last().ptsUs))
        assertTrue(c.samples.zipWithNext().all { (a, b) -> c.rebasedUs(b.ptsUs) > c.rebasedUs(a.ptsUs) })
    }

    @Test
    fun theClipStartsOnTheKeyFrameBeforeTheWindowNotAfterIt() {
        // Key frames every 2 s at 0, 2, 4 ... s; shutter at 7.0 s wants video from 5.5 s: the clip
        // must reach back to the key frame at 4 s, not start at 6 s with only 1 s of pre-roll.
        val samples = stream(0, 9_000_000, gopFrames = 60)
        val c = cut(samples, 7_000_000)!!
        assertEquals(samples.last { it.key && it.ptsUs <= 5_500_000 }.ptsUs, c.firstUs)
        assertTrue(c.preRollUs >= before)
    }

    @Test
    fun aBufferShorterThanTheWindowKeepsWhatThereIsAndIsReportedShort() {
        // Motion photos just turned on: video starts 0.4 s before the shutter.
        val shutter = 5_000_000L
        val c = cut(stream(4_600_000, 7_000_000), shutter)!!
        assertEquals(4_600_000L, c.firstUs)
        assertEquals(400_000L, c.preRollUs)
        assertEquals(400_000L, c.presentationUs)
        assertTrue(ClipWindow.shortPreRoll(c.preRollUs, before))
    }

    @Test
    fun videoStartingAfterTheShutterPutsTheStillAtZero() {
        val shutter = 5_000_000L
        val c = cut(stream(5_200_000, 7_000_000), shutter)!!
        assertEquals(-200_000L, c.preRollUs)
        assertEquals(0L, c.presentationUs)
        assertTrue(ClipWindow.shortPreRoll(c.preRollUs, before))
    }

    @Test
    fun noKeyFrameMeansNoClip() {
        assertNull(cut(listOf(S(1_000_000, false), S(1_033_333, false)), 1_000_000))
        assertNull(cut(emptyList(), 1_000_000))
    }

    @Test
    fun theShortPreRollThresholdIsTwoThirdsInWholeMilliseconds() {
        assertFalse(ClipWindow.shortPreRoll(1_000_000, before))
        assertTrue(ClipWindow.shortPreRoll(999_999, before))
    }

    @Test
    fun motionClipSliceKeepsItsBehaviour() {
        val clip = MotionClip(keepUs = 3_500_000)
        stream(0, 10_000_000).forEach { clip.add(EncodedSample(ByteArray(1), it.ptsUs, it.key)) }
        val shutter = 8_000_000L
        val slice = clip.slice(shutter - before, shutter + after)
        val cut = clip.cut(shutter, before, after)!!
        assertEquals(slice.map { it.ptsUs }, cut.samples.map { it.ptsUs })
        assertTrue(slice.first().keyFrame && slice.first().ptsUs <= shutter - before)
    }
}
