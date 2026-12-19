package com.presetcam.domain.hdr

import com.presetcam.domain.stack.ArgbFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightGainMapTest {
    private fun grey(v: Int): Int = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    @Test
    fun midtonesAndFacesStayAsTheyAre() {
        val frame = ArgbFrame(64, 64, IntArray(64 * 64) { grey(150) })
        val map = HighlightGainMap.build(frame)
        assertEquals(16, map.width)
        assertTrue(map.values.all { HighlightGainMap.gain(it, map.metadata) < 1.001f })
    }

    @Test
    fun whiteSkyGetsTheFullLift() {
        val frame = ArgbFrame(64, 64, IntArray(64 * 64) { grey(255) })
        val map = HighlightGainMap.build(frame, HighlightGainMap.HDR_STOPS)
        map.values.forEach { assertEquals(4f, HighlightGainMap.gain(it, map.metadata), 0.02f) }
        assertEquals(4f, map.maxRatio, 0f)
    }

    @Test
    fun darkBranchAgainstTheSkyIsNotBrightened() {
        // A 4-pixel-wide dark vertical line through a white sky.
        val frame = ArgbFrame(64, 64, IntArray(64 * 64) { i -> if (i % 64 in 30..33) grey(40) else grey(255) })
        val map = HighlightGainMap.build(frame)
        val branchCell = 32 / HighlightGainMap.SCALE
        for (y in 0 until map.height) {
            assertTrue(HighlightGainMap.gain(map.values[y * map.width + branchCell], map.metadata) < 1.05f)
        }
        // Far from the branch the sky is lifted.
        assertTrue(HighlightGainMap.gain(map.values[2], map.metadata) > 2.9f)
    }

    @Test
    fun liftRisesSmoothlyFromTheKnee() {
        var previous = 0f
        for (v in 0..100) {
            val stops = HighlightGainMap.stopsFor(v / 100f, 2f)
            assertTrue(stops >= previous)
            previous = stops
        }
        assertEquals(0f, HighlightGainMap.stopsFor(HighlightGainMap.KNEE, 2f), 0f)
        assertEquals(2f, HighlightGainMap.stopsFor(1f, 2f), 1e-6f)
    }
}
