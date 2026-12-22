package com.presetcam.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkingSizeTest {
    private val preview = 2048

    @Test
    fun neverLargerThanOneAndAHalfScreens() {
        // A 720 × 1280 screen: 1.5 × 1280 = 1920, below the preview size.
        assertEquals(1920, WorkingSize.longSide(8160, 6120, 1280, preview))
        for (screen in listOf(800, 1280, 1920, 2400, 3120)) {
            val side = WorkingSize.longSide(8160, 6120, screen, preview)
            assertTrue("$side for a $screen px screen", side <= screen * 1.5)
        }
    }

    @Test
    fun neverLargerThanThePreview() {
        // A 1440 × 3120 phone would allow 4680; the edits are drawn at 2048, so more is wasted memory.
        assertEquals(preview, WorkingSize.longSide(8160, 6120, 3120, preview))
        assertEquals(preview, WorkingSize.longSide(4000, 3000, 2400, preview))
    }

    @Test
    fun neverUpscaled() {
        assertEquals(1600, WorkingSize.longSide(1600, 1200, 3120, preview))
        assertEquals(900, WorkingSize.longSide(600, 900, 3120, preview))
        assertEquals(1600 to 1200, WorkingSize.size(1600, 1200, 4000))
    }

    @Test
    fun keepsThePhotosProportions() {
        val (w, h) = WorkingSize.size(8160, 6120, 2048)
        assertEquals(2048, w)
        assertEquals(1536, h)
        val (pw, ph) = WorkingSize.size(3000, 4000, 2048)
        assertEquals(1536, pw)
        assertEquals(2048, ph)
    }

    @Test
    fun oddInputsStaySafe() {
        assertEquals(1, WorkingSize.longSide(0, 0, 0, preview))
        assertTrue(WorkingSize.longSide(5000, 1, 1, preview) >= 1)
    }

    @Test
    fun workingCopyIsAFractionOfTheFullPhoto() {
        val full = WorkingSize.bytes(8160, 6120)
        val (w, h) = WorkingSize.size(8160, 6120, WorkingSize.longSide(8160, 6120, 3120, preview))
        val working = WorkingSize.bytes(w, h)
        assertEquals(199_756_800L, full)
        assertTrue("working $working vs full $full", working * 15 < full)
    }
}
