package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** R-044: the lock fires during the press once it has stayed put long enough. */
class PressLockTest {
    @Test
    fun stillPressLocksWhenTheHoldIsReached() {
        assertEquals(350L, PressLock.waitMs(200, 550, 2f, 20f, pinched = false, recording = false, locked = false))
        assertEquals(0L, PressLock.waitMs(600, 550, 2f, 20f, pinched = false, recording = false, locked = false))
    }

    @Test
    fun movedPinchedRecordingOrLockedPressesDontLock() {
        assertNull(PressLock.waitMs(600, 550, 25f, 20f, pinched = false, recording = false, locked = false))
        assertNull(PressLock.waitMs(600, 550, 0f, 20f, pinched = true, recording = false, locked = false))
        assertNull(PressLock.waitMs(600, 550, 0f, 20f, pinched = false, recording = true, locked = false))
        assertNull(PressLock.waitMs(600, 550, 0f, 20f, pinched = false, recording = false, locked = true))
    }
}
