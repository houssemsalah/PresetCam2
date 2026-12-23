package com.presetcam.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class SliderDragTest {

    private val width = 1000f
    private val endPx = 15f

    private fun step(value: Float, dx: Float, x: Float, fine: Boolean = false, low: Float = -100f, high: Float = 100f) =
        SliderDrag.step(value, dx, x, width, low, high, fine, endPx, 0.2f)

    @Test
    fun aFastDragFollowsTheFinger() {
        // 100 px of a 1000 px track is a tenth of the 200-wide range.
        assertEquals(20f, step(0f, 100f, 600f), 1e-4f)
        assertEquals(-20f, step(0f, -100f, 400f), 1e-4f)
    }

    @Test
    fun aSlowDragMovesInFineSteps() {
        assertEquals(4f, step(0f, 100f, 600f, fine = true), 1e-4f)
    }

    @Test
    fun aFastDragNearAnEndReachesThatEnd() {
        assertEquals(100f, step(70f, 10f, 990f), 0f)
        assertEquals(-100f, step(-70f, -10f, 10f), 0f)
    }

    @Test
    fun aDragPastAnEndReachesThatEndEvenInFineMode() {
        // The finger is past the track's right end: it can't move further, so the end is reached.
        assertEquals(100f, step(75f, 5f, 1030f, fine = true), 0f)
        assertEquals(-100f, step(-75f, -5f, -20f, fine = true), 0f)
        // A one-sided slider such as Sharpening (0..150) too.
        assertEquals(150f, step(127f, 8f, 1040f, low = 0f, high = 150f), 0f)
    }

    @Test
    fun aSlowDragInsideTheEndBandStaysPrecise() {
        // Fine mode near (not past) the end keeps the precise value, so 98 or 99 can be set.
        assertEquals(98.4f, step(98f, 10f, 995f, fine = true), 1e-4f)
    }

    @Test
    fun movingBackFromAnEndLeavesIt() {
        assertEquals(98f, step(100f, -10f, 1020f), 1e-4f)
    }

    @Test
    fun theValueStaysInsideTheRange() {
        assertEquals(100f, step(95f, 300f, 700f), 0f)
        assertEquals(-100f, step(-95f, -300f, 300f), 0f)
    }
}
