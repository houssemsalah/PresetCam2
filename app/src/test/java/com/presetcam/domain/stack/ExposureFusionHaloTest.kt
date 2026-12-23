package com.presetcam.domain.stack

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R-009: the merge keeps a wall next to a bright window the same brightness as the rest of the wall. */
class ExposureFusionHaloTest {
    private val w = 256
    private val h = 128

    /** A bright window on the left half, a dim wall with a little texture on the right, seen [gain] times brighter. */
    private fun frame(gain: Float, shiftX: Int = 0): ArgbFrame = ArgbFrame(w, h, IntArray(w * h) { i ->
        val x = i % w - shiftX
        val y = i / w
        val linear = if (x < w / 2) 4f else 0.05f * (1f + 0.15f * (((x / 3) + (y / 3)) % 2))
        val v = ((linear * gain).coerceIn(0f, 1f).pow(1f / 2.2f) * 255f + 0.5f).toInt()
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    })

    private fun green(f: ArgbFrame, x: Int, y: Int) = (f.pixels[y * w + x] shr 8) and 0xFF

    private fun wallMean(f: ArgbFrame, x0: Int, x1: Int): Double =
        (x0 until x1).flatMap { x -> (h / 4 until 3 * h / 4).map { y -> green(f, x, y) } }.average()

    @Test
    fun noDarkHaloOnTheWallBesideAWindow() {
        val fused = ExposureFusion.fuse(
            listOf(ExposureFusion.Exposure(frame(1f), 0f), ExposureFusion.Exposure(frame(0.125f), -3f), ExposureFusion.Exposure(frame(4f), 2f)),
            referenceIndex = 0,
        )
        val nearEdge = wallMean(fused, w / 2 + 2, w / 2 + 14)
        val farWall = wallMean(fused, w - 40, w - 10)
        assertEquals("wall beside the window $nearEdge, rest of the wall $farWall", farWall, nearEdge, 6.0)
        // The window still comes from the dark frame, not clipped.
        assertTrue(wallMean(fused, 10, w / 2 - 20) < 240.0)
    }

    @Test
    fun aShiftedFrameDoesNotRepeatItsEdgeIntoTheBorder() {
        // The bright frame moved 6 px: the columns it can't cover come from the other frames,
        // not from its own last column stretched.
        val reference = frame(1f)
        val fused = ExposureFusion.fuse(
            listOf(ExposureFusion.Exposure(reference, 0f), ExposureFusion.Exposure(frame(0.125f), -3f), ExposureFusion.Exposure(frame(4f, shiftX = -6), 2f)),
            referenceIndex = 0,
        )
        val border = wallMean(fused, w - 4, w)
        val inside = wallMean(fused, w - 30, w - 10)
        assertEquals("border $border, inside $inside", inside, border, 25.0)
    }

    @Test
    fun framesThatDidNotMoveAreNotShifted() {
        // The search used to count disagreements over a shrinking overlap and so drifted to its
        // largest shift (8 px here) on frames that had not moved.
        for (gain in listOf(0.125f, 4f)) {
            val field = Aligner.alignExposures(frame(1f).luma(2), frame(gain).luma(2), 2)
            assertEquals("x at gain $gain", 0f, field.dx[0], 0.01f)
            assertEquals("y at gain $gain", 0f, field.dy[0], 0.01f)
        }
    }

    @Test
    fun movementInFrontOfAClippedWindowIsCaught() {
        // Clipped in the reference (scene at least that bright); 3 stops darker it should read at
        // least 0.39. A person walking past reads 0.1: moved. The window itself (0.73) is not.
        val gain = 0.125f
        assertTrue(ExposureFusion.moved(0.1f, 1f, gain))
        assertFalse(ExposureFusion.moved(0.73f, 1f, gain))
        // Black in the reference; 2 stops brighter can't reach 0.6.
        assertTrue(ExposureFusion.moved(0.6f, 0.01f, 4f))
        assertFalse(ExposureFusion.moved(0.04f, 0.01f, 4f))
    }

    @Test
    fun aFlatPictureIsNotShiftedByTheNightAligner() {
        // Every offset matches a flat frame equally; the search used to take the first, the largest.
        val flat = com.presetcam.domain.image.Plane(192, 128, FloatArray(192 * 128) { 0.2f })
        val field = Aligner.align(flat, flat.copy(), 2)
        assertTrue("dx ${field.dx.toList().distinct()}", field.dx.all { it == 0f })
        assertTrue("dy ${field.dy.toList().distinct()}", field.dy.all { it == 0f })
    }
}
