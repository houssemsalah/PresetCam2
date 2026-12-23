package com.presetcam.domain.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressClockTest {
    @Test
    fun noEstimateUntilEnoughIsDone() {
        assertNull(ProgressClock.timeLeft(elapsedMs = 1_000, fraction = 0.5f))
        assertNull(ProgressClock.timeLeft(elapsedMs = 10_000, fraction = 0.01f))
        assertNull(ProgressClock.timeLeft(elapsedMs = 10_000, fraction = 1f))
    }

    @Test
    fun timeLeftFollowsTheMeasuredPace() {
        // A quarter done in 60 s: three quarters left at that pace is 180 s.
        assertEquals("about 3 min left", ProgressClock.timeLeft(60_000, 0.25f))
        // Half done in 20 s: 20 s left.
        assertEquals("about 20 s left", ProgressClock.timeLeft(20_000, 0.5f))
        assertEquals("a few seconds left", ProgressClock.timeLeft(9_000, 0.6f))
    }

    @Test
    fun aNewStageStartsTheClockAgain() {
        val clock = ProgressClock()
        assertEquals("AI denoise", clock.label("AI denoise", 0f, nowMs = 0))
        assertEquals("AI denoise · about 3 min left", clock.label("AI denoise", 0.25f, nowMs = 60_000))
        // The next stage starts at 60 s; its own pace counts, not the denoise's.
        assertEquals("Developing", clock.label("Developing", 0f, nowMs = 60_000))
        assertEquals("Developing · a few seconds left", clock.label("Developing", 0.5f, nowMs = 63_000))
    }

    @Test
    fun progressThatGoesBackIsANewStage() {
        val clock = ProgressClock()
        clock.label("Full size: AI denoise", 0.5f, nowMs = 0)
        clock.label("Full size: AI denoise", 0.9f, nowMs = 100_000)
        // Same label, back to the start: a second AI step of the same kind.
        assertEquals("Full size: AI denoise", clock.label("Full size: AI denoise", 0.1f, nowMs = 100_500))
    }
}
