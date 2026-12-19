package com.presetcam.domain.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionClipTest {

    private fun fill(clip: MotionClip, untilUs: Long) {
        // 30 fps, a key frame every second.
        var t = 0L
        var i = 0
        while (t <= untilUs) {
            clip.add(EncodedSample(ByteArray(1), t, i % 30 == 0))
            t += 33_333
            i++
        }
    }

    @Test
    fun `clip keeps enough to start on a key frame before the window`() {
        val clip = MotionClip(keepUs = 2_000_000)
        fill(clip, 10_000_000)
        val slice = clip.slice(8_400_000, 9_900_000)
        assertTrue(slice.first().keyFrame)
        assertTrue(slice.first().ptsUs <= 8_400_000)
        assertTrue(slice.last().ptsUs <= 9_900_000)
        assertTrue(clip.size < 120)
    }

    @Test
    fun `best moment only replaces a blink`() {
        val open = FaceScore(0.95f, 0.9f, 0.6f, 0.05f)
        val blink = FaceScore(0.1f, 0.2f, 0.6f, 0.05f)
        val tiny = FaceScore(0.05f, 0.05f, 0.1f, 0.001f)
        val photo = Moment(1_500_000, listOf(open, blink))
        val better = Moment(1_300_000, listOf(open, open))
        val worse = Moment(1_400_000, listOf(blink, open))
        assertEquals(better, BestMoment.pick(photo, listOf(worse, better)))
        assertNull(BestMoment.pick(Moment(0, listOf(open, open, tiny)), listOf(better)))
        // A candidate that lost a face is no improvement.
        assertNull(BestMoment.pick(photo, listOf(Moment(1_200_000, listOf(open)))))
    }
}
