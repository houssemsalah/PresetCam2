package com.presetcam.domain.quality

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UprightBoxTest {
    /** Turns stored pixel (x, y) of a [w]×[h] photo clockwise by [rotation], as a viewer shows it. */
    private fun upright(x: Int, y: Int, rotation: Int, w: Int, h: Int): Pair<Int, Int> = when (rotation) {
        90 -> (h - 1 - y) to x
        180 -> (w - 1 - x) to (h - 1 - y)
        270 -> y to (w - 1 - x)
        else -> x to y
    }

    @Test
    fun everyRotationMapsBackOntoTheSamePixels() {
        val w = 40
        val h = 30
        val stored = Region(5, 7, 12, 20)
        for (rotation in listOf(0, 90, 180, 270)) {
            // The upright box that covers exactly the stored box's pixels.
            val corners = listOf(stored.x0 to stored.y0, stored.x1 - 1 to stored.y1 - 1).map { upright(it.first, it.second, rotation, w, h) }
            val box = Region(
                minOf(corners[0].first, corners[1].first),
                minOf(corners[0].second, corners[1].second),
                maxOf(corners[0].first, corners[1].first) + 1,
                maxOf(corners[0].second, corners[1].second) + 1,
            )
            val (uw, uh) = UprightBox.uprightSize(rotation, w, h)
            assertTrue(box.x1 <= uw && box.y1 <= uh)
            assertEquals("rotation $rotation", stored, UprightBox.toStored(box, rotation, w, h))
        }
    }

    @Test
    fun boxesAreClampedToThePhoto() {
        assertEquals(Region(0, 0, 10, 10), UprightBox.toStored(Region(-5, -5, 10, 10), 0, 40, 30))
        assertNull(UprightBox.toStored(Region(50, 50, 60, 60), 0, 40, 30))
        assertEquals(30 to 40, UprightBox.uprightSize(-90, 40, 30))
    }
}
