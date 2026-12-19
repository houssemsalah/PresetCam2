package com.presetcam.domain.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AvSyncTest {
    /** Bursts of noise at random times, like speech or footsteps. */
    private fun scene(ms: Int, seed: Int): FloatArray {
        val rnd = Random(seed)
        val e = FloatArray(ms)
        var t = 0
        while (t < ms) {
            val len = 40 + rnd.nextInt(200)
            val loud = rnd.nextFloat() * 3000f
            for (i in t until minOf(ms, t + len)) e[i] = loud + rnd.nextFloat() * 200f
            t += len + rnd.nextInt(300)
        }
        return e
    }

    @Test
    fun `finds the delay between two recordings of the same sound`() {
        val truth = scene(8000, 7)
        val delay = 137
        // The pro track started 137 ms after the video: its sample i is the scene at i + 137.
        val candidate = FloatArray(7000) { truth[it + delay] * 0.6f + 50f }
        val m = AvSync.match(truth, candidate, maxLagMs = 400)
        assertNotNull(m)
        assertEquals(delay, m!!.lagMs)
        assertTrue(m.reliable)
    }

    @Test
    fun `silence gives no match`() {
        assertNull(AvSync.match(FloatArray(5000), scene(5000, 1)))
    }

    @Test
    fun `envelope has one value per millisecond`() {
        val samples = ShortArray(48000 * 2) { 1000 }
        val e = AvSync.envelope(samples, samples.size, channels = 2, sampleRate = 48000)
        assertEquals(1000, e.size)
        assertEquals(1000f, e[0], 0.5f)
    }

    @Test
    fun `clock is used when the match is weak or far off`() {
        val clock = AvSync.clockOffsetUs(videoStartNanos = 1_000_000_000L, audioStartNanos = 1_050_000_000L, manualMs = 0)
        assertEquals(50_000L, clock)
        assertEquals(clock, AvSync.chooseOffsetUs(clock, AvSync.Match(60, 0.2f), 0))
        assertEquals(60_000L, AvSync.chooseOffsetUs(clock, AvSync.Match(60, 0.9f), 0))
        assertEquals(clock, AvSync.chooseOffsetUs(clock, AvSync.Match(480, 0.9f), 0))
        assertEquals(70_000L, AvSync.chooseOffsetUs(clock, AvSync.Match(60, 0.9f), 10))
    }
}
