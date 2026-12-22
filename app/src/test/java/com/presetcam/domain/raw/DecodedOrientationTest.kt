package com.presetcam.domain.raw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln

/** R15: DNGs decoded by the platform decoder come out upright; the own developer is camera-bright. */
class DecodedOrientationTest {
    @Test
    fun `a 90 degree DNG decoded landscape is turned, one decoded portrait is left alone`() {
        assertEquals(DecodedOrientation.Correction(90, mirror = false), DecodedOrientation.correction(6, 4080, 3060))
        assertNull(DecodedOrientation.correction(6, 3060, 4080))
        assertEquals(DecodedOrientation.Correction(270, mirror = false), DecodedOrientation.correction(8, 4080, 3060))
        assertEquals(DecodedOrientation.Correction(180, mirror = false), DecodedOrientation.correction(3, 4080, 3060))
        assertEquals(DecodedOrientation.Correction(90, mirror = true), DecodedOrientation.correction(7, 4080, 3060))
        assertNull(DecodedOrientation.correction(1, 4080, 3060))
    }

    @Test
    fun `the base curve lifts mid-tones about one stop and keeps white white`() {
        val stops = RawDevelop.DEFAULT_BASE_CURVE_STOPS
        assertEquals(1.0, RawDevelop.baseCurve(1.0, stops), 1e-12)
        assertEquals(0.0, RawDevelop.baseCurve(0.0, stops), 1e-12)
        val grey = RawDevelop.baseCurve(0.18, stops)
        val lift = ln(grey / 0.18) / ln(2.0)
        assertTrue("middle grey lifted $lift EV", lift in 0.9..1.1)
        // Monotonic: tone order is kept.
        var previous = 0.0
        for (i in 1..100) {
            val v = RawDevelop.baseCurve(i / 100.0, stops)
            assertTrue(v > previous)
            previous = v
        }
        assertEquals(0.5, RawDevelop.baseCurve(0.5, 0.0), 1e-12)
    }
}
