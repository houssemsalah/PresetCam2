package com.presetcam.domain.panorama

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SweepGuideTest {

    private val fov = Math.toRadians(60.0).toFloat()

    /** Turns at [degPerSec] for [seconds], reading the sensor at 50 Hz; returns the yaw of each capture. */
    private fun turn(
        guide: SweepGuide,
        degPerSec: Double,
        seconds: Double,
        pitchDeg: (Double) -> Double = { 0.0 },
        startTimeSec: Double = 0.0,
        startYawDeg: Double = 0.0,
    ): List<Double> {
        val captured = mutableListOf<Double>()
        var t = startTimeSec
        val end = startTimeSec + seconds
        while (t < end) {
            t += 0.02
            val yaw = startYawDeg + degPerSec * (t - startTimeSec)
            val o = Orientation(Math.toRadians(yaw).toFloat(), Math.toRadians(pitchDeg(t)).toFloat(), 0f)
            if (guide.update(o, (t * 1e9).toLong())) captured += yaw
        }
        return captured
    }

    @Test
    fun `steady turn takes a frame at every step`() {
        val guide = SweepGuide(fov)
        assertTrue(guide.start(Orientation(0f, 0f, 0f), 0L))
        val shots = turn(guide, degPerSec = 20.0, seconds = 6.0)
        val stepDeg = Math.toDegrees(guide.stepRad.toDouble())
        assertTrue(shots.size >= 3)
        shots.forEachIndexed { i, yaw -> assertEquals(stepDeg * (i + 1), yaw, 1.0) }
        assertEquals(SweepDirection.RIGHT, guide.state.direction)
        assertEquals(SweepHint.NONE, guide.state.hint)
    }

    @Test
    fun `turning left works the same`() {
        val guide = SweepGuide(fov)
        guide.start(Orientation(0f, 0f, 0f), 0L)
        val shots = turn(guide, degPerSec = -20.0, seconds = 4.0)
        assertTrue(shots.size >= 2)
        assertEquals(SweepDirection.LEFT, guide.state.direction)
    }

    @Test
    fun `too fast asks to slow down but still keeps enough overlap`() {
        val guide = SweepGuide(fov)
        guide.start(Orientation(0f, 0f, 0f), 0L)
        var sawSlowDown = false
        var t = 0.0
        val captured = mutableListOf<Double>()
        while (t < 2.0) {
            t += 0.02
            val yaw = 80.0 * t
            if (guide.update(Orientation(Math.toRadians(yaw).toFloat(), 0f, 0f), (t * 1e9).toLong())) captured += yaw
            if (guide.state.hint == SweepHint.SLOW_DOWN) sawSlowDown = true
        }
        assertTrue(sawSlowDown)
        assertTrue(captured.isNotEmpty())
        // Gaps never exceed the frame width minus the minimum overlap (with one reading of slack).
        val gaps = (listOf(0.0) + captured).zipWithNext { a, b -> b - a }
        assertTrue("gaps $gaps", gaps.all { it <= 60.0 * (1 - 0.22) + 1.7 })
    }

    @Test
    fun `tilting is pointed out and holds the frame`() {
        val guide = SweepGuide(fov)
        guide.start(Orientation(0f, 0f, 0f), 0L)
        val stepDeg = Math.toDegrees(guide.stepRad.toDouble())
        // Tilted 9 degrees up while reaching the first step.
        val shots = turn(guide, 15.0, stepDeg / 15.0 + 0.3, pitchDeg = { 9.0 })
        assertTrue(shots.isEmpty())
        assertEquals(SweepHint.TILT_DOWN, guide.state.hint)
    }

    @Test
    fun `turning back is pointed out`() {
        val guide = SweepGuide(fov)
        guide.start(Orientation(0f, 0f, 0f), 0L)
        turn(guide, 15.0, 3.0)
        turn(guide, -15.0, 2.5, startTimeSec = 3.0, startYawDeg = 45.0)
        assertEquals(SweepHint.WRONG_WAY, guide.state.hint)
    }

    @Test
    fun `sweep ends at the frame limit and works across 180 degrees`() {
        val guide = SweepGuide(fov, maxFrames = 6)
        guide.start(Orientation(Math.toRadians(150.0).toFloat(), 0f, 0f), 0L)
        turn(guide, 20.0, 20.0, startYawDeg = 150.0)
        assertEquals(SweepPhase.DONE, guide.state.phase)
        assertEquals(6, guide.state.frames)
        assertFalse(guide.update(Orientation(0f, 0f, 0f), 30_000_000_000L))
    }

    @Test
    fun `finishing needs two frames`() {
        val guide = SweepGuide(fov)
        guide.start(Orientation(0f, 0f, 0f), 0L)
        assertFalse(guide.finish())
        val again = SweepGuide(fov)
        again.start(Orientation(0f, 0f, 0f), 0L)
        turn(again, 20.0, 2.5)
        assertTrue(again.finish())
    }
}
