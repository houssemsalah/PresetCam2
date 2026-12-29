package com.presetcam.domain

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StopTimingsTest {
    @After
    fun tearDown() = StopTimings.clear()

    @Test
    fun keepsTheNewestStopsInOrder() {
        StopTimings.clear()
        assertNull(StopTimings.worst())
        repeat(StopTimings.KEEP + 5) { StopTimings.record(it.toLong()) }
        val kept = StopTimings.all()
        assertEquals(StopTimings.KEEP, kept.size)
        assertEquals(5L, kept.first())
        assertEquals((StopTimings.KEEP + 4).toLong(), kept.last())
        assertEquals((StopTimings.KEEP + 4).toLong(), StopTimings.worst())
    }
}
