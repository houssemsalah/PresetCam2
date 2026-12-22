package com.presetcam.domain.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R11: hold-for-burst counts the frame in flight when the finger lifts, and later frames skip the focus wait. */
class BurstPolicyTest {
    /** The burst loop as CameraViewModel.startBurst runs it; [releaseAfter] frames are taken before the finger lifts. */
    private fun burst(firstShotTaken: Boolean, releaseAfter: Int, max: Int = 50): List<Boolean> {
        var taken = BurstPolicy.startCount(firstShotTaken)
        var stop = false
        val focusWaits = mutableListOf<Boolean>()
        while (BurstPolicy.takeAnother(taken, max, stop)) {
            val frame = BurstPolicy.isBurstFrame(taken)
            focusWaits += BurstPolicy.focusFirst(focusFirst = true, burstFrame = frame)
            // The release lands while this frame is in flight: it still completes and counts.
            taken++
            if (taken >= releaseAfter) stop = true
        }
        return focusWaits
    }

    @Test
    fun aReleaseDuringTheFirstFrameStillCountsIt() {
        // "Burst ended after 0 photos" was the first frame cancelled mid-capture.
        assertEquals(1, burst(firstShotTaken = false, releaseAfter = 1).size)
    }

    @Test
    fun onlyTheFirstFrameWaitsForFocus() {
        assertEquals(listOf(true, false, false, false), burst(firstShotTaken = false, releaseAfter = 4))
    }

    @Test
    fun theBurstFollowsTheQuickTapPhoto() {
        assertEquals(1, BurstPolicy.startCount(firstShotTaken = true))
        assertEquals(0, BurstPolicy.startCount(firstShotTaken = false))
        // After the quick tap's photo, every burst frame is a later frame: none waits for focus.
        assertEquals(listOf(false, false), burst(firstShotTaken = true, releaseAfter = 3))
    }

    @Test
    fun theBurstStopsAtItsMaximum() {
        assertEquals(50, burst(firstShotTaken = false, releaseAfter = Int.MAX_VALUE).size)
        assertFalse(BurstPolicy.takeAnother(taken = 50, max = 50, stopRequested = false))
    }

    @Test
    fun aStopIsReadOnlyBetweenFrames() {
        assertTrue(BurstPolicy.takeAnother(taken = 0, max = 50, stopRequested = false))
        assertFalse(BurstPolicy.takeAnother(taken = 0, max = 50, stopRequested = true))
    }

    @Test
    fun focusFirstOffMeansNoWaitEver() {
        assertFalse(BurstPolicy.focusFirst(focusFirst = false, burstFrame = false))
        assertFalse(BurstPolicy.focusFirst(focusFirst = false, burstFrame = true))
    }
}
