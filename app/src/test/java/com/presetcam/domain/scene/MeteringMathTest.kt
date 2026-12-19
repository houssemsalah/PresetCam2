package com.presetcam.domain.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeteringMathTest {
    private val array = SensorRect(0, 0, 4000, 3000)

    @Test
    fun `a 4 by 3 buffer uses the whole 4 by 3 crop`() {
        assertEquals(array, MeteringMath.fovAdjusted(array, 4f / 3f))
    }

    @Test
    fun `a 16 by 9 buffer trims the crop top and bottom, centred`() {
        val fov = MeteringMath.fovAdjusted(array, 16f / 9f)
        assertEquals(SensorRect(0, 375, 4000, 2625), fov)
    }

    @Test
    fun `a zoomed crop region is honoured`() {
        val crop = SensorRect(1000, 750, 3000, 2250)
        val region = MeteringMath.region(floatArrayOf(0.4f, 0.6f), floatArrayOf(0.4f, 0.6f), crop, 4f / 3f)
        assertEquals(SensorRect(1800, 1350, 2200, 1650), region)
    }

    @Test
    fun `corners may arrive in any order`() {
        val a = MeteringMath.region(floatArrayOf(0.6f, 0.4f), floatArrayOf(0.2f, 0.5f), array, 4f / 3f)
        val b = MeteringMath.region(floatArrayOf(0.4f, 0.6f), floatArrayOf(0.5f, 0.2f), array, 4f / 3f)
        assertEquals(a, b)
    }

    @Test
    fun `tiny boxes grow to the minimum size and stay inside the crop`() {
        val region = MeteringMath.region(floatArrayOf(0.999f), floatArrayOf(0.001f), array, 4f / 3f)
        assertTrue(region.width >= 140 && region.height >= 140)
        assertEquals(4000, region.right)
        assertEquals(0, region.top)
    }

    @Test
    fun `one region covers every subject when only one is allowed`() {
        val faces = listOf(SensorRect(100, 100, 300, 300), SensorRect(2000, 1000, 2400, 1400))
        val one = MeteringMath.regionsFor(faces, 1, array, grow = 0f)
        assertEquals(listOf(SensorRect(100, 100, 2400, 1400)), one)
        val many = MeteringMath.regionsFor(faces, 3, array, grow = 0f)
        assertEquals(listOf(SensorRect(2000, 1000, 2400, 1400), SensorRect(100, 100, 300, 300)), many)
    }
}
