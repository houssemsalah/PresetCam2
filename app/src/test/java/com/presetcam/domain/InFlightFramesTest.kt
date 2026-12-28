package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Second review of 1.23.26: the burst's in-flight count was never reset after a timeout or an
 * unbind, so one frame the closed camera never answered made every later camera restart wait the
 * full 4 s.
 */
class InFlightFramesTest {
    @Test
    fun answeredFramesLeaveNothingInFlight() {
        val frames = InFlightFrames()
        val a = frames.begin()
        val b = frames.begin()
        assertEquals(2, frames.inFlight)
        a.answer()
        a.answer()
        assertEquals("a frame counts once however often it is answered", 1, frames.inFlight)
        b.answer()
        assertEquals(0, frames.inFlight)
    }

    @Test
    fun aFrameNeverAnsweredDoesNotHoldLaterRestarts() {
        val frames = InFlightFrames()
        frames.begin() // the camera is closed under it: no answer ever comes
        assertEquals(1, frames.reset())
        assertEquals("after the timeout or unbind nothing is in flight", 0, frames.inFlight)
        val next = frames.begin()
        assertEquals(1, frames.inFlight)
        next.answer()
        assertEquals(0, frames.inFlight)
    }

    @Test
    fun aLateAnswerFromBeforeAResetDoesNotUndercountNewFrames() {
        val frames = InFlightFrames()
        val old = frames.begin()
        frames.reset()
        val fresh = frames.begin()
        old.answer()
        assertEquals("the old frame's late answer must not cancel the new one", 1, frames.inFlight)
        fresh.answer()
        assertEquals(0, frames.inFlight)
    }
}
