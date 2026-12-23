package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class HorizonLockTest {
    private val g = 9.81f
    private fun deg(d: Double): Float = (d * PI / 180.0).toFloat()

    /** Gravity's "up" on the phone's axes when it leans clockwise by [lean] from upright portrait. */
    private fun gravityLeaning(lean: Float): Pair<Float, Float> = (-sin(lean) * g) to (cos(lean) * g)

    @Test
    fun uprightReadsNoRoll() {
        assertEquals(0f, HorizonLock.rollFromGravity(0f, g)!!, 1e-4f)
        // Landscape either way and upside down are upright too.
        assertEquals(0f, HorizonLock.rollFromGravity(g, 0f)!!, 1e-4f)
        assertEquals(0f, HorizonLock.rollFromGravity(-g, 0f)!!, 1e-4f)
        assertEquals(0f, HorizonLock.rollFromGravity(0f, -g)!!, 1e-4f)
    }

    @Test
    fun aClockwiseLeanReadsPositive() {
        val (gx, gy) = gravityLeaning(deg(10.0))
        assertEquals(deg(10.0), HorizonLock.rollFromGravity(gx, gy)!!, 1e-4f)
        val (lx, ly) = gravityLeaning(deg(-12.0))
        assertEquals(deg(-12.0), HorizonLock.rollFromGravity(lx, ly)!!, 1e-4f)
    }

    @Test
    fun theLeanIsReadTheSameWayInLandscape() {
        // Landscape (turned 90 degrees) plus a 10 degree clockwise lean.
        val (gx, gy) = gravityLeaning(deg(100.0))
        assertEquals(deg(10.0), HorizonLock.rollFromGravity(gx, gy)!!, 1e-4f)
    }

    @Test
    fun aPhoneLyingFlatHasNoRoll() {
        assertNull(HorizonLock.rollFromGravity(0.5f, 0.8f))
    }

    @Test
    fun theTurnIsClampedTo25Degrees() {
        assertEquals(HorizonLock.MAX_ROLL_RADIANS, HorizonLock.clampRoll(deg(40.0)), 1e-6f)
        assertEquals(-HorizonLock.MAX_ROLL_RADIANS, HorizonLock.clampRoll(deg(-40.0)), 1e-6f)
        assertEquals(deg(5.0), HorizonLock.clampRoll(deg(5.0)), 1e-6f)
    }

    @Test
    fun smoothingFollowsSmallChangesAndRestartsOnJumps() {
        val next = HorizonLock.smooth(0f, deg(10.0))
        assertTrue(next > 0f && next < deg(10.0))
        assertEquals(deg(-44.0), HorizonLock.smooth(deg(44.0), deg(-44.0)), 1e-6f)
    }

    @Test
    fun noLeanMeansOnlyTheFixedZoom() {
        val m = HorizonLock.levelMatrix(0f, 1920, 1080)
        val k = HorizonLock.cropZoom(1920, 1080)
        val (cx, cy) = HorizonLock.apply(m, 0.5f, 0.5f)
        assertEquals(0.5f, cx, 1e-5f)
        assertEquals(0.5f, cy, 1e-5f)
        val (x0, _) = HorizonLock.apply(m, 0f, 0.5f)
        assertEquals(0.5f - 0.5f / k, x0, 1e-5f)
    }

    @Test
    fun theTurnedFrameAlwaysCoversThePicture() {
        for ((w, h) in listOf(1920 to 1080, 1080 to 1920, 3840 to 2160, 1440 to 1440)) {
            for (lean in listOf(-25.0, -10.0, 0.0, 7.5, 25.0, 40.0)) {
                val m = HorizonLock.levelMatrix(deg(lean), w, h)
                for ((x, y) in listOf(0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f)) {
                    val (sx, sy) = HorizonLock.apply(m, x, y)
                    assertTrue("$w x $h at $lean: corner samples ($sx, $sy)", sx in -1e-4f..1.0001f && sy in -1e-4f..1.0001f)
                }
            }
        }
    }

    @Test
    fun theTurnKeepsSquarePixels() {
        // A turned frame must not stretch: the distance between two samples is the same on both axes.
        val w = 1920
        val h = 1080
        val m = HorizonLock.levelMatrix(deg(20.0), w, h)
        val (ax, ay) = HorizonLock.apply(m, 0.5f, 0.5f)
        val (bx, by) = HorizonLock.apply(m, 0.6f, 0.5f)
        val (cx, cy) = HorizonLock.apply(m, 0.5f, 0.5f + 0.1f * w / h)
        val alongX = kotlin.math.hypot((bx - ax) * w, (by - ay) * h)
        val alongY = kotlin.math.hypot((cx - ax) * w, (cy - ay) * h)
        assertEquals(alongX, alongY, 0.01f)
    }
}
