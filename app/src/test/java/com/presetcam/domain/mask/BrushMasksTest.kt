package com.presetcam.domain.mask

import com.presetcam.domain.edit.Frame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushMasksTest {
    private val target = MaskTestImages.whole(64, 32)

    private fun dab(x: Float, y: Float, radius: Float, flow: Float = 1f, density: Float = 1f, erase: Boolean = false, auto: Boolean = false, feather: Float = MaskStroke.DEFAULT_FEATHER) =
        MaskStroke(listOf(MaskPoint(x, y)), radius, feather = feather, flow = flow, density = density, erase = erase, autoMask = auto)

    @Test
    fun aDabIsFullInTheMiddleAndEmptyOutside() {
        val m = BrushMasks.render(MaskShape.Brush(listOf(dab(20f, 16f, 8f))), target, null)
        assertEquals(1f, m[20, 16], 1e-6f)
        assertEquals(0f, m[29, 16], 1e-6f)
        assertEquals(0f, m[50, 5], 1e-6f)
        assertTrue(m[26, 16] in 0.01f..0.99f)
    }

    @Test
    fun flowBuildsUpOverTheSameSpot() {
        val once = BrushMasks.render(MaskShape.Brush(listOf(dab(20f, 16f, 8f, flow = 0.3f))), target, null)
        assertEquals(0.3f, once[20, 16], 1e-5f)
        // Scrubbing back and forth over the same spot in one stroke builds up paint.
        val scrub = MaskStroke(List(6) { MaskPoint(if (it % 2 == 0) 19f else 21f, 16f) }, 8f, flow = 0.3f)
        val built = BrushMasks.render(MaskShape.Brush(listOf(scrub)), target, null)
        assertTrue(built[20, 16] > 0.8f)
    }

    @Test
    fun densityCapsPaintEvenWhenPaintedTwice() {
        val m = BrushMasks.render(MaskShape.Brush(listOf(dab(20f, 16f, 8f, density = 0.5f), dab(20f, 16f, 8f, density = 0.5f))), target, null)
        assertEquals(0.5f, m[20, 16], 1e-5f)
    }

    @Test
    fun eraseTakesPaintAway() {
        val m = BrushMasks.render(MaskShape.Brush(listOf(dab(20f, 16f, 8f), dab(20f, 16f, 4f, erase = true))), target, null)
        assertEquals(0f, m[20, 16], 1e-6f)
        assertTrue(m[26, 16] > 0f)
    }

    @Test
    fun halfDensityEraseHalvesThePaint() {
        val m = BrushMasks.render(MaskShape.Brush(listOf(dab(20f, 16f, 8f), dab(20f, 16f, 8f, density = 0.5f, erase = true))), target, null)
        assertEquals(0.5f, m[20, 16], 1e-5f)
    }

    @Test
    fun strokesAreEvenAlongTheirLength() {
        val line = MaskStroke(listOf(MaskPoint(8f, 16f), MaskPoint(56f, 16f)), 5f)
        val m = BrushMasks.render(MaskShape.Brush(listOf(line)), target, null)
        for (x in 10..54) assertEquals("x=$x", 1f, m[x, 16], 1e-4f)
    }

    @Test
    fun autoMaskStopsAtAColourEdge() {
        val image = MaskTestImages.redBlue()
        val lab = LabImage.of(image)
        // A big brush centred on the red side, overlapping the blue half.
        val plain = BrushMasks.render(MaskShape.Brush(listOf(dab(28f, 16f, 10f))), target, lab)
        val auto = BrushMasks.render(MaskShape.Brush(listOf(dab(28f, 16f, 10f, auto = true))), target, lab)
        assertTrue(plain[34, 16] > 0.5f)
        assertEquals(0f, auto[34, 16], 1e-6f)
        assertEquals(1f, auto[28, 16], 1e-6f)
    }

    @Test
    fun brushLandsInTheSamePlaceOnACrop() {
        val stroke = MaskShape.Brush(listOf(dab(300f, 200f, 40f)))
        val full = BrushMasks.render(stroke, MaskCanvas(Frame(0f, 0f, 1f), 400, 300, 400f, 300f), null)
        val crop = BrushMasks.render(stroke, MaskCanvas(Frame(250f, 150f, 1f), 100, 100, 400f, 300f), null)
        for (y in 0 until 100) for (x in 0 until 100) assertEquals(full[x + 250, y + 150], crop[x, y], 1e-5f)
    }
}
