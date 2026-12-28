package com.presetcam.domain.capture

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Report copies of Night and Portrait photos came out sideways in the Dec 25 self-test (fixed in
 * 1.23.26, 53e71ef). Each EXIF orientation must stand the stored pixels up exactly as the EXIF
 * standard defines it. The stored image is the upright letter grid below, written the way a
 * camera stores it for each orientation; standing it up must give the grid back.
 */
class ExifTurnTest {
    // Upright, 3 wide and 2 tall:
    //   1 2 3
    //   4 5 6
    private val upright = intArrayOf(1, 2, 3, 4, 5, 6)

    /** The stored pixels for each orientation (EXIF 2.32, Orientation tag), with their stored width. */
    private val stored: Map<Int, Pair<IntArray, Int>> = mapOf(
        ExifTurn.NORMAL to (intArrayOf(1, 2, 3, 4, 5, 6) to 3),
        ExifTurn.FLIP_HORIZONTAL to (intArrayOf(3, 2, 1, 6, 5, 4) to 3),
        ExifTurn.ROTATE_180 to (intArrayOf(6, 5, 4, 3, 2, 1) to 3),
        ExifTurn.FLIP_VERTICAL to (intArrayOf(4, 5, 6, 1, 2, 3) to 3),
        // Stored 2 wide and 3 tall from here on.
        ExifTurn.TRANSPOSE to (intArrayOf(1, 4, 2, 5, 3, 6) to 2),
        ExifTurn.ROTATE_90 to (intArrayOf(3, 6, 2, 5, 1, 4) to 2),
        ExifTurn.TRANSVERSE to (intArrayOf(6, 3, 5, 2, 4, 1) to 2),
        ExifTurn.ROTATE_270 to (intArrayOf(4, 1, 5, 2, 6, 3) to 2),
    )

    @Test
    fun everyOrientationStandsThePhotoUpright() {
        for ((orientation, entry) in stored) {
            val (pixels, width) = entry
            val height = pixels.size / width
            assertArrayEquals("orientation $orientation", upright, ExifTurn.turn(pixels, width, height, orientation))
            assertEquals("orientation $orientation size", 3 to 2, ExifTurn.uprightSize(orientation, width, height))
        }
    }

    @Test
    fun onlyTheQuarterTurnsSwapTheSize() {
        assertEquals(setOf(5, 6, 7, 8), (1..8).filter { ExifTurn.isSideways(it) }.toSet())
        assertEquals(ExifTurn.Step(0, false), ExifTurn.step(0))
    }
}
