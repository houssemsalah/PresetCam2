package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LensMapTest {

    /** Bases measured by the Camera Lab probe on the SM-S938B. */
    private val s25 = listOf(
        PhysicalLens("2", 0.6f, 13.3f),
        PhysicalLens("5", 1.0f, 22.3f),
        PhysicalLens("6", 2.74f, 61.0f),
        PhysicalLens("7", 5.06f, 112.7f),
    )

    @Test
    fun `stops are lens bases plus 2x and capped 10x crops`() {
        val stops = LensMap.stops(s25, minZoom = 0.6f, maxZoom = 10f)
        assertEquals(listOf(0.6f, 1.0f, 2.0f, 2.74f, 5.06f, 10f), stops)
        assertEquals(listOf("0.6", "1", "2", "3", "5", "10"), stops.map(LensMap::label))
    }

    @Test
    fun `only lens bases can be locked`() {
        assertEquals("6", LensMap.lensAt(2.74f, s25)?.id)
        assertEquals("2", LensMap.lensAt(0.6f, s25)?.id)
        assertNull(LensMap.lensAt(2.0f, s25))
        assertNull(LensMap.lensAt(10f, s25))
    }

    @Test
    fun `no lenses means no measured stops`() {
        assertEquals(emptyList<Float>(), LensMap.stops(emptyList(), 1f, 8f))
    }
}
