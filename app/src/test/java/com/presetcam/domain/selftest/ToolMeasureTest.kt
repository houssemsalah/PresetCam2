package com.presetcam.domain.selftest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolMeasureTest {
    private fun flat(w: Int, h: Int, c: Int) = Picture("flat", IntArray(w * h) { c }, w, h)

    @Test
    fun changedBoxFindsOnlyTheMovedPixels() {
        val pic = flat(40, 30, 0xFF808080.toInt())
        assertNull(ToolCases.changedBox(pic.px.copyOf(), pic))
        val after = pic.px.copyOf()
        after[10 * 40 + 5] = 0xFFA08080.toInt()
        after[12 * 40 + 9] = 0xFF8080A0.toInt()
        // A change of 2 levels is rounding, not the tool.
        after[0] = 0xFF828282.toInt()
        assertEquals(PixelRect(5, 10, 10, 13), ToolCases.changedBox(after, pic))
    }

    @Test
    fun spotsNoiseAndFringesChangeTheSample() {
        val staged = flat((FaceStage.X1 - FaceStage.X0) * FaceStage.SCALE, (FaceStage.Y1 - FaceStage.Y0) * FaceStage.SCALE, 0xFFC09080.toInt())
        assertNotEquals(staged.px.toList(), AcneCase.planted(staged, AcneCase.spots()).px.toList())
        val pic = flat(120, 120, 0xFFC09080.toInt())
        val noisy = ToolCases.withNoise(pic, colour = true)
        assertTrue(PixelStats.rmse(noisy.px, pic.px, pic.w, pic.h) > 5)
        val edge = Picture("edge", IntArray(120 * 120) { i -> if (i % 120 < 60) 0xFF101010.toInt() else 0xFFF0F0F0.toInt() }, 120, 120)
        assertTrue(PixelStats.rmse(ToolCases.withFringes(edge).px, edge.px, 120, 120) > 1)
    }

    @Test
    fun thinTextReadsAsItsRealContrast() {
        // White text covering 5% of a black box is 21:1, not 1:1.
        val px = IntArray(400) { if (it % 20 == 0) 0xFFFFFFFF.toInt() else 0xFF000000.toInt() }
        assertTrue(PixelStats.textContrast(px) > 15)
        val dark = IntArray(400) { if (it % 20 == 0) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        assertTrue(PixelStats.textContrast(dark) > 15)
    }
}
