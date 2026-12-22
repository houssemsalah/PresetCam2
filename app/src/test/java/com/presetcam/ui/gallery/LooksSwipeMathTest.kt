package com.presetcam.ui.gallery

import com.presetcam.domain.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LooksSwipeMathTest {
    private val width = 1000f
    private val count = LooksSwipeMath.looks.size

    @Test
    fun `a slow swipe commits only past 30 percent of the width`() {
        assertEquals(0, LooksSwipeMath.commitDirection(-299f, width, 0f, current = 3, count = count))
        assertEquals(1, LooksSwipeMath.commitDirection(-300f, width, 0f, current = 3, count = count))
        assertEquals(-1, LooksSwipeMath.commitDirection(301f, width, 0f, current = 3, count = count))
        assertEquals(0, LooksSwipeMath.commitDirection(200f, width, 0f, current = 3, count = count))
    }

    @Test
    fun `a quick flick commits a short swipe in its own direction only`() {
        assertEquals(1, LooksSwipeMath.commitDirection(-100f, width, -2_000f, current = 3, count = count))
        assertEquals(-1, LooksSwipeMath.commitDirection(100f, width, 2_000f, current = 3, count = count))
        // Flicked back against the drag: springs back.
        assertEquals(0, LooksSwipeMath.commitDirection(-100f, width, 2_000f, current = 3, count = count))
        // Too short to be more than a wobble.
        assertEquals(0, LooksSwipeMath.commitDirection(-20f, width, -5_000f, current = 3, count = count))
    }

    @Test
    fun `no swipe past the first or last look`() {
        assertEquals(0, LooksSwipeMath.commitDirection(900f, width, 0f, current = 0, count = count))
        assertEquals(0, LooksSwipeMath.commitDirection(-900f, width, 0f, current = count - 1, count = count))
        assertNull(LooksSwipeMath.neighbour(10f, current = 0, count = count))
        assertNull(LooksSwipeMath.neighbour(-10f, current = count - 1, count = count))
        assertEquals(1, LooksSwipeMath.neighbour(-10f, current = 0, count = count))
        assertNull(LooksSwipeMath.neighbour(0f, current = 2, count = count))
    }

    @Test
    fun `dragging past an end moves a third as far`() {
        assertEquals(100f, LooksSwipeMath.resistedDrag(300f, width, current = 0, count = count), 0.01f)
        assertEquals(-300f, LooksSwipeMath.resistedDrag(-300f, width, current = 0, count = count), 0.01f)
        assertEquals(-width, LooksSwipeMath.resistedDrag(-5_000f, width, current = 2, count = count), 0.01f)
    }

    @Test
    fun `degenerate input never commits`() {
        assertEquals(0, LooksSwipeMath.commitDirection(-500f, 0f, 0f, current = 1, count = count))
        assertEquals(0, LooksSwipeMath.commitDirection(-500f, width, 0f, current = 0, count = 1))
        assertEquals(0, LooksSwipeMath.commitDirection(0f, width, -9_000f, current = 1, count = count))
    }

    @Test
    fun `intensity is clamped to 0 to 100 percent and never boosts a look`() {
        assertEquals(0f, LooksSwipeMath.clampIntensity(-0.5f), 0f)
        assertEquals(1f, LooksSwipeMath.clampIntensity(1.5f), 0f)
        assertEquals(0.6f, LooksSwipeMath.clampIntensity(0.6f), 0f)
        assertEquals(1f, LooksSwipeMath.clampIntensity(Float.NaN), 0f)
        assertEquals(LooksSwipeMath.FULL, 1f, 0f)
    }

    @Test
    fun `intensity is spoken and labelled in whole percent`() {
        assertEquals("Intensity 60 percent", LooksSwipeMath.spokenIntensity(0.6f))
        assertEquals(100, LooksSwipeMath.percent(2f))
        assertEquals("${Look.WARM_FILM.label} 60 %", LooksSwipeMath.lookLabel(Look.WARM_FILM, 0.6f))
        assertEquals(Look.WARM_FILM.label, LooksSwipeMath.lookLabel(Look.WARM_FILM, 1f))
    }

    @Test
    fun `double tap needs the second press soon after the first lift`() {
        assertTrue(LooksSwipeMath.isDoubleTap(previousUpMs = 1_000L, downMs = 1_200L, timeoutMs = 300L))
        assertFalse(LooksSwipeMath.isDoubleTap(previousUpMs = 1_000L, downMs = 1_400L, timeoutMs = 300L))
        assertFalse(LooksSwipeMath.isDoubleTap(previousUpMs = 0L, downMs = 100L, timeoutMs = 300L))
    }

    @Test
    fun `only looks are offered, Original first, and Original changes nothing`() {
        assertEquals(Look.NONE, LooksSwipeMath.looks.first())
        assertEquals(Look.entries.toList(), LooksSwipeMath.looks)
        assertFalse(LooksSwipeMath.changesPixels(Look.NONE, 1f))
        assertFalse(LooksSwipeMath.changesPixels(Look.RICH, 0f))
        assertTrue(LooksSwipeMath.changesPixels(Look.RICH, 0.4f))
    }
}
