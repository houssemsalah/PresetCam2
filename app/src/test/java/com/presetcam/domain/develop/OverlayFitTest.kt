package com.presetcam.domain.develop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayFitTest {

    @Test
    fun aDraftCopyOfTheSameFrameKeepsTheLook() {
        // Full preview 4000x3000 and its screen-sized draft 1281x960 frame the same photo.
        assertTrue(OverlayFit.sameFrame(4000, 3000, 1281, 960))
        assertTrue(OverlayFit.sameFrame(1281, 960, 4000, 3000))
    }

    @Test
    fun aCropOrTurnDropsTheOldLook() {
        assertFalse(OverlayFit.sameFrame(4000, 3000, 3000, 3000))
        assertFalse(OverlayFit.sameFrame(4000, 3000, 3000, 4000))
        assertFalse(OverlayFit.sameFrame(0, 0, 3000, 4000))
    }
}
