package com.presetcam.domain.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickTakeZoomTest {

    // A Galaxy S25 Ultra-like range: 0.6x to 100x, lens stops at 0.6, 1, 2 (crop), 3, 5, 10.
    private fun zoom(start: Float = 1f) = QuickTakeZoom(
        startZoom = start,
        minZoom = 0.6f,
        maxZoom = 100f,
        upRangePx = 1200f,
        downRangePx = 300f,
        deadZonePx = 40f,
        stops = listOf(0.6f, 1f, 2f, 3f, 5f, 10f),
    )

    @Test fun restingFingerNeverZooms() {
        val z = zoom()
        listOf(0f, 10f, -25f, 40f, -40f).forEach { assertEquals(1f, z.zoomFor(it), 0f) }
    }

    @Test fun slideUpZoomsInAndDownZoomsOut() {
        val z = zoom(start = 2f)
        assertTrue(z.zoomFor(400f) > 2f)
        assertTrue(z.zoomFor(-200f) < 2f)
    }

    @Test fun zoomRisesSteadilyWithTravel() {
        val z = zoom()
        var last = 0f
        for (px in 0..1300 step 5) {
            val now = z.zoomFor(px.toFloat())
            assertTrue("zoom fell at $px px", now >= last)
            last = now
        }
    }

    @Test fun zoomFallsSteadilyWithTravelDown() {
        val z = zoom(start = 3f)
        var last = Float.MAX_VALUE
        for (px in 0..400 step 5) {
            val now = z.zoomFor(-px.toFloat())
            assertTrue("zoom rose at -$px px", now <= last)
            last = now
        }
    }

    @Test fun fullSlideReachesTheCeilingNotSpaceZoom() {
        val z = zoom()
        assertEquals(QuickTakeZoom.MAX_ZOOM, z.zoomFor(5000f), 0f)
        assertEquals(0.6f, z.zoomFor(-5000f), 0f)
    }

    @Test fun lowCeilingPhoneKeepsItsOwnMax() {
        val z = QuickTakeZoom(1f, 1f, 8f, 1000f, 300f, 20f)
        assertEquals(8f, z.zoomFor(2000f), 0f)
        assertEquals(1f, z.zoomFor(-2000f), 0f)
    }

    @Test fun noJumpAnywhere() {
        // A 2 px step of the finger never moves the zoom by more than a few percent.
        val z = zoom()
        var px = -400f
        var last = z.zoomFor(px)
        while (px < 1300f) {
            px += 2f
            val now = z.zoomFor(px)
            assertTrue("jump at $px px: $last -> $now", now / last < 1.03f && last / now < 1.03f)
            last = now
        }
    }

    @Test fun startsGently() {
        // Just past the dead zone the zoom has barely moved (ease-in), well under the linear slope.
        val z = zoom()
        val early = z.zoomFor(40f + 30f)
        assertTrue(early < 1.02f)
    }

    @Test fun restsExactlyOnLensStops() {
        val z = zoom()
        val values = (0..1300 step 1).map { z.zoomFor(it.toFloat()) }
        listOf(2f, 3f, 5f, 10f).forEach { stop ->
            val resting = values.count { it == stop }
            assertTrue("no detent at ${stop}x", resting >= 3)
        }
    }

    @Test fun eachStopTicksOnceOnTheWayUp() {
        val z = zoom()
        val ticks = mutableListOf<Float>()
        var last = z.zoomFor(0f)
        for (px in 0..1300) {
            val now = z.zoomFor(px.toFloat())
            z.stopReached(last, now)?.let { ticks += it }
            last = now
        }
        assertEquals(listOf(2f, 3f, 5f, 10f, QuickTakeZoom.MAX_ZOOM), ticks)
    }

    @Test fun slidingBackDownTicksTheStopsAgain() {
        val z = zoom(start = 5f)
        val ticks = mutableListOf<Float>()
        var last = z.zoomFor(0f)
        for (px in 0 downTo -400) {
            val now = z.zoomFor(px.toFloat())
            z.stopReached(last, now)?.let { ticks += it }
            last = now
        }
        assertEquals(listOf(3f, 2f, 1f, 0.6f), ticks)
    }

    @Test fun noTickWhileResting() = assertNull(zoom().stopReached(2f, 2f))

    @Test fun startOutsideTheRangeIsClamped() {
        val z = QuickTakeZoom(50f, 0.6f, 100f, 1000f, 300f, 20f)
        assertEquals(QuickTakeZoom.MAX_ZOOM, z.start, 0f)
        assertEquals(QuickTakeZoom.MAX_ZOOM, z.zoomFor(500f), 0f)
    }

    @Test fun lockFollowsTheFingerRightOnly() {
        assertEquals(0f, QuickTakeLock.progress(-50f, 200f), 0f)
        assertEquals(0.5f, QuickTakeLock.progress(100f, 200f), 0f)
        assertEquals(1f, QuickTakeLock.progress(400f, 200f), 0f)
        assertFalse(QuickTakeLock.locks(199f, 200f))
        assertTrue(QuickTakeLock.locks(200f, 200f))
        assertFalse(QuickTakeLock.locks(-300f, 200f))
    }
}
