package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LensMapTest {

    @Test
    fun `stops are the four lenses (ultra-wide included) plus marked 2x and 10x crops`() {
        val stops = LensMap.stops(S25_ULTRA_LENSES, minZoom = 0.6f, maxZoom = 100f)
        assertEquals(listOf(0.599f, 1.0f, 2.0f, 2.74f, 5.061f, 10.122f), stops.map { it.zoom })
        assertEquals(listOf("0.6", "1", "2", "3", "5", "10"), stops.map { LensMap.label(it.zoom) })
        assertEquals(
            listOf(ZoomStop.Kind.LENS, ZoomStop.Kind.LENS, ZoomStop.Kind.CROP, ZoomStop.Kind.LENS, ZoomStop.Kind.LENS, ZoomStop.Kind.CROP),
            stops.map { it.kind },
        )
        assertEquals(1.0f, stops[2].lensZoomBase)
        assertEquals(5.061f, stops[5].lensZoomBase)
    }

    @Test
    fun `the ultra-wide just below the reported minimum zoom is still a stop`() {
        assertEquals(0.599f, LensMap.lensStops(S25_ULTRA_LENSES, 0.6f, 10f).first())
    }

    @Test
    fun `nominal zooms snap to the real lens`() {
        assertEquals(2.74f, LensMap.snapNominal(3f, S25_ULTRA_LENSES))
        assertEquals(5.061f, LensMap.snapNominal(5f, S25_ULTRA_LENSES))
        assertEquals(0.599f, LensMap.snapNominal(0.6f, S25_ULTRA_LENSES))
        assertEquals(4f, LensMap.snapNominal(4f, S25_ULTRA_LENSES))
        assertEquals(2f, LensMap.snapNominal(2f, S25_ULTRA_LENSES))
    }

    @Test
    fun `only lens bases can be locked and crops are served by the lens below`() {
        assertEquals("6", LensMap.lensAt(2.74f, S25_ULTRA_LENSES)?.id)
        assertEquals("2", LensMap.lensAt(0.6f, S25_ULTRA_LENSES)?.id)
        assertNull(LensMap.lensAt(2.0f, S25_ULTRA_LENSES))
        assertNull(LensMap.lensAt(10f, S25_ULTRA_LENSES))
        assertEquals("5", LensMap.servingLens(2f, S25_ULTRA_LENSES)?.id)
        assertEquals("6", LensMap.servingLens(4f, S25_ULTRA_LENSES)?.id)
        assertEquals("7", LensMap.servingLens(10f, S25_ULTRA_LENSES)?.id)
    }

    @Test
    fun `focus enhancer hands over to the next shorter lens that focuses closer`() {
        val byId = S25_ULTRA_LENSES.associateBy { it.id }
        assertEquals("6", LensMap.closeFocusFallback(S25_ULTRA_LENSES, byId.getValue("7"))?.id)
        assertEquals("5", LensMap.closeFocusFallback(S25_ULTRA_LENSES, byId.getValue("6"))?.id)
        assertEquals("2", LensMap.closeFocusFallback(S25_ULTRA_LENSES, byId.getValue("5"))?.id)
        assertNull(LensMap.closeFocusFallback(S25_ULTRA_LENSES, byId.getValue("2")))
    }

    @Test
    fun `no lenses means no measured stops`() {
        assertEquals(emptyList<ZoomStop>(), LensMap.stops(emptyList(), 1f, 8f))
    }
}
