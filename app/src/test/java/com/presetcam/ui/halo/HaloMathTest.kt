package com.presetcam.ui.halo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HaloMathTest {
    private val near = 0.001f

    @Test
    fun `the ring wraps by the shorter way round`() {
        assertEquals(1f, HaloMath.distance(1, 0f, 10), near)
        assertEquals(-1f, HaloMath.distance(9, 0f, 10), near)
        assertEquals(1f, HaloMath.distance(0, 9f, 10), near)
        assertEquals(0f, HaloMath.distance(0, 20f, 10), near)
    }

    @Test
    fun `turning past the last preset arrives at the first without a jump`() {
        assertEquals(0, HaloMath.indexAt(10f, 10))
        assertEquals(9, HaloMath.indexAt(-1f, 10))
        assertEquals(10f, HaloMath.nearest(0, 9f, 10), near)
        assertEquals(-1f, HaloMath.nearest(9, 0f, 10), near)
    }

    @Test
    fun `an empty ring has nothing under the shutter`() {
        assertEquals(-1, HaloMath.indexAt(3f, 0))
        assertEquals(0f, HaloMath.distance(0, 3f, 0), near)
    }

    @Test
    fun `places mirror left and right and shrink outwards`() {
        val right = HaloMath.place(2f)
        val left = HaloMath.place(-2f)
        assertEquals(right.x, -left.x, near)
        assertEquals(right.y, left.y, near)
        assertTrue(HaloMath.place(1f).size > right.size && right.size > HaloMath.place(3f).size)
    }

    @Test
    fun `the picture fades out under the shutter and past the last place`() {
        assertEquals(0f, HaloMath.place(0f).alpha, near)
        assertEquals(1f, HaloMath.place(1f).alpha, near)
        assertEquals(0f, HaloMath.place(HaloMath.REACH).alpha, near)
        assertEquals(0f, HaloMath.place(20f).alpha, near)
    }

    @Test
    fun `a short nudge springs back and a slow drag moves one`() {
        assertEquals(0f, HaloMath.settle(0f, 0.1f, 0f, -10f), near)
        assertEquals(1f, HaloMath.settle(0f, 0.4f, 0f, -37f), near)
        assertEquals(-1f, HaloMath.settle(0f, -0.4f, 0f, 37f), near)
    }

    @Test
    fun `a hard fling is limited`() {
        assertEquals(HaloMath.MAX_TURN.toFloat(), HaloMath.settle(0f, 1f, 500f, -92f), near)
        assertEquals(-HaloMath.MAX_TURN.toFloat(), HaloMath.settle(0f, -1f, -500f, 92f), near)
        assertTrue(HaloMath.springVelocity(500f) < 500f)
    }

    @Test
    fun `sliding up brightens and stays within two stops`() {
        assertEquals(3, LightSlide.thirds(0, LightSlide.DP_PER_EV))
        assertEquals(-3, LightSlide.thirds(0, -LightSlide.DP_PER_EV))
        assertEquals(LightSlide.MAX_EV_THIRDS, LightSlide.thirds(0, 5_000f))
        assertEquals("a preset outside the slider's range is not pulled in by a touch", 9, LightSlide.thirds(9, 0f))
    }

    @Test
    fun `light reads in tenths of a stop`() {
        assertEquals("0.0", LightSlide.label(0))
        assertEquals("+0.7", LightSlide.label(2))
        assertEquals("\u22121.0", LightSlide.label(-3))
    }
}
