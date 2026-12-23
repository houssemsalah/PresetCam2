package com.presetcam.domain.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** R-047: one tick as a pinch passes a lens stop, in either direction, none between stops. */
class ZoomTickTest {
    private val stops = listOf(0.6f, 1f, 3f, 5f)

    @Test
    fun ticksWhenAPinchPassesAStop() {
        assertEquals(1f, ZoomTick.crossed(0.9f, 1.05f, stops))
        assertEquals(3f, ZoomTick.crossed(3.2f, 2.9f, stops))
        assertEquals(1f, ZoomTick.crossed(0.9f, 1f, stops))
    }

    @Test
    fun noTickBetweenStopsOrAfterLanding() {
        assertNull(ZoomTick.crossed(1.2f, 1.8f, stops))
        assertNull(ZoomTick.crossed(1f, 1.1f, stops))
        assertNull(ZoomTick.crossed(2f, 2f, stops))
    }
}
