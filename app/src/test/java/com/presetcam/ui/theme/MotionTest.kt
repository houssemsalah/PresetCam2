package com.presetcam.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    @Test
    fun removeAnimationsTurnsMotionOff() {
        assertTrue(Motion.animationsOff(0f))
    }

    @Test
    fun normalAndSlowedScalesKeepMotion() {
        assertFalse(Motion.animationsOff(1f))
        assertFalse(Motion.animationsOff(0.5f))
        assertFalse(Motion.animationsOff(5f))
    }

    @Test
    fun durationsAreOrdered() {
        assertTrue(Motion.SHORT_MS < Motion.MEDIUM_MS)
        assertTrue(Motion.MEDIUM_MS < Motion.LONG_MS)
    }
}
