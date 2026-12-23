package com.presetcam.domain.capture

import org.junit.Assert.assertEquals
import org.junit.Test

/** R-051: the hold starts with the first finishing photo and stops when the last one is saved. */
class FinishingHoldTest {
    @Test
    fun holdFollowsThePhotosStillFinishing() {
        assertEquals(FinishingHold.Action.START, FinishingHold.next(holding = false, pending = 1))
        assertEquals(FinishingHold.Action.UPDATE, FinishingHold.next(holding = true, pending = 2))
        assertEquals(FinishingHold.Action.STOP, FinishingHold.next(holding = true, pending = 0))
        assertEquals(FinishingHold.Action.NONE, FinishingHold.next(holding = false, pending = 0))
    }

    @Test
    fun textCountsPhotos() {
        assertEquals("Finishing 1 photo", FinishingHold.text(1))
        assertEquals("Finishing 3 photos", FinishingHold.text(3))
    }
}
