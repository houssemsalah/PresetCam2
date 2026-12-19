package com.presetcam.domain.extras

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeLapsePlanTest {
    @Test
    fun `auto keeps short recordings at the slowest time-lapse speed`() {
        assertEquals(TimeLapsePlan.AUTO_MIN_SPEED, TimeLapsePlan.speedFor(30.0, 0))
    }

    @Test
    fun `auto speeds long recordings up to about twenty seconds`() {
        val speed = TimeLapsePlan.speedFor(600.0, 0)
        assertEquals(30, speed)
        val hour = TimeLapsePlan.speedFor(3600.0, 0)
        assertTrue(TimeLapsePlan.outputSeconds(3600.0, hour) <= TimeLapsePlan.AUTO_TARGET_SECONDS)
    }

    @Test
    fun `a chosen speed is kept`() {
        assertEquals(15, TimeLapsePlan.speedFor(5.0, 15))
    }

    @Test
    fun `the sampler keeps every nth frame of a steady 30 fps stream`() {
        val sampler = TimeLapseSampler(speed = 10)
        val kept = (0 until 300).mapNotNull { i -> sampler.offer(i * 33_333L) }
        assertEquals(30, kept.size)
        assertEquals((0 until 30).map { it * 33_333L }, kept)
    }

    @Test
    fun `the sampler is not thrown off by jittery timestamps`() {
        val sampler = TimeLapseSampler(speed = 4)
        val random = java.util.Random(7)
        var t = 0L
        var kept = 0
        repeat(1200) {
            if (sampler.offer(t) != null) kept++
            t += 33_333L + random.nextInt(8_000) - 4_000
        }
        // 1200 frames at 30 fps is 40 s; at 4x that is 10 s, so about 300 frames.
        assertTrue("kept $kept", kept in 290..310)
    }

    @Test
    fun `the sampler skips frames that arrive between picks`() {
        val sampler = TimeLapseSampler(speed = 30)
        sampler.offer(0L)
        assertNull(sampler.offer(33_333L))
    }

    @Test
    fun `a gap in the recording does not burst frames`() {
        val sampler = TimeLapseSampler(speed = 10)
        sampler.offer(0L)
        sampler.offer(10_000_000L) // 10 s later
        assertNull(sampler.offer(10_033_333L))
    }
}
