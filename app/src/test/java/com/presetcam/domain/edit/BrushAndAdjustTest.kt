package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushAndAdjustTest {
    private fun line(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, erase: Boolean = false) =
        Stroke(listOf(BrushPoint(x0, y0), BrushPoint(x1, y1)), r, erase)

    @Test
    fun aStrokePaintsAFullCoreWithASoftEdgeAndEraseTakesItAway() {
        val mask = BrushMask.rasterize(listOf(line(20f, 50f, 80f, 50f, 10f)), Frame.IDENTITY, 100, 100)
        assertEquals(1f, mask[50, 50], 1e-6f)
        assertEquals(1f, mask[20, 52], 1e-6f)
        assertEquals(0f, mask[50, 70], 1e-6f)
        val edge = mask[50, 58]
        assertTrue("soft edge $edge", edge > 0f && edge < 1f)
        val erased = BrushMask.rasterize(listOf(line(20f, 50f, 80f, 50f, 10f), line(50f, 30f, 50f, 70f, 6f, erase = true)), Frame.IDENTITY, 100, 100)
        assertEquals(0f, erased[50, 50], 1e-6f)
        assertEquals(1f, erased[30, 50], 1e-6f)
    }

    @Test
    fun strokesLandInTheSamePlaceAtPreviewSizeAndOnACrop() {
        val stroke = listOf(line(400f, 400f, 600f, 400f, 40f))
        val preview = BrushMask.rasterize(stroke, Frame(0f, 0f, 0.25f), 250, 250)
        assertEquals(1f, preview[125, 100], 1e-6f)
        assertEquals(0f, preview[125, 140], 1e-6f)
        val crop = Frame(300f, 300f, 1f)
        val detail = BrushMask.rasterize(stroke, crop, 400, 400)
        assertEquals(1f, detail[200, 100], 1e-6f)
        assertEquals(detail[150, 100], BrushMask.rasterize(stroke, crop.shifted(50, 0), 400, 400)[100, 100], 1e-6f)
        val box = BrushMask.bounds(stroke)!!
        assertNotNull(box)
        assertEquals(360f, box.left, 1e-3f)
        assertEquals(640f, box.right, 1e-3f)
        assertNull(BrushMask.bounds(listOf(line(0f, 0f, 1f, 1f, 3f, erase = true))))
    }

    private fun gradient(w: Int, h: Int): RgbImage {
        val img = RgbImage.blank(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            img.r.values[i] = x / (w - 1f)
            img.g.values[i] = x / (w - 1f)
            img.b.values[i] = x / (w - 1f)
        }
        return img
    }

    @Test
    fun liquifyPushesAlongTheDragFadesOutAndEraseRestores() {
        val w = 120
        val img = gradient(w, 60)
        val before = img.g.copy()
        Liquify.apply(img, listOf(Stroke((0..10).map { BrushPoint(50f + it, 30f) }, 20f)), Frame.IDENTITY, 1f)
        // Pushed right: the pixel at the brush centre now shows what was to its left (darker).
        assertTrue(img.g[60, 30] < before[60, 30] - 0.02f)
        assertEquals(before[5, 5], img.g[5, 5], 1e-6f)
        assertEquals(before[110, 30], img.g[110, 30], 1e-6f)
        val restored = gradient(w, 60)
        Liquify.apply(restored, listOf(Stroke((0..10).map { BrushPoint(50f + it, 30f) }, 20f), line(40f, 30f, 80f, 30f, 30f, erase = true)), Frame.IDENTITY, 1f)
        assertEquals(before[60, 30], restored.g[60, 30], 1e-4f)
    }
}
