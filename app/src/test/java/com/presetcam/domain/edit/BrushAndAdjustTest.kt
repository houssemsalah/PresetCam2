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

    private fun flat(v: FloatArray, n: Int = 4): RgbImage {
        val img = RgbImage.blank(n, n)
        for (i in 0 until n * n) {
            img.r.values[i] = v[0]; img.g.values[i] = v[1]; img.b.values[i] = v[2]
        }
        return img
    }

    @Test
    fun toneCurvesKeepBlackWhiteAndOrderAndMoveTheRightEnd() {
        listOf(-1f, -0.5f, 0.5f, 1f).forEach { a ->
            assertEquals(0f, Adjust.brightness(0f, a), 1e-6f)
            assertEquals(1f, Adjust.brightness(1f, a), 1e-6f)
            var last = -1f
            for (k in 0..100) {
                val y = k / 100f
                listOf(Adjust.brightness(y, a), Adjust.contrast(y, a), Adjust.highlights(y, a), Adjust.shadows(y, a)).forEach { v -> assertTrue(v in 0f..1f) }
                val b = Adjust.brightness(y, a)
                assertTrue("brightness keeps order", b >= last - 1e-6f)
                last = b
            }
        }
        assertTrue(Adjust.brightness(0.5f, 0.5f) > 0.5f)
        assertEquals(0.1f, Adjust.highlights(0.1f, -1f), 1e-3f)
        assertTrue(Adjust.highlights(0.9f, -1f) < 0.85f)
        assertEquals(0.9f, Adjust.shadows(0.9f, 1f), 1e-4f)
        assertTrue(Adjust.shadows(0.1f, 1f) > 0.2f)
        assertTrue(Adjust.contrast(0.25f, 1f) < 0.25f && Adjust.contrast(0.75f, 1f) > 0.75f)
    }

    @Test
    fun colourToolsKeepGreyAndBrightnessAndRespectThePaint() {
        val grey = flat(floatArrayOf(0.5f, 0.5f, 0.5f))
        Adjust.apply(grey, EditTool.SATURATION, 1f)
        assertEquals(0.5f, grey.r[1, 1], 1e-5f)
        val warm = flat(floatArrayOf(0.5f, 0.5f, 0.5f))
        Adjust.apply(warm, EditTool.WARMTH, 1f)
        assertTrue(warm.r[1, 1] > warm.b[1, 1] + 0.05f)
        assertEquals(0.5f, 0.2126f * warm.r[1, 1] + 0.7152f * warm.g[1, 1] + 0.0722f * warm.b[1, 1], 1e-3f)
        val bright = flat(floatArrayOf(0.95f, 0.6f, 0.3f))
        Adjust.apply(bright, EditTool.BRIGHTNESS, 1f)
        assertTrue("no clipping past white", bright.r[1, 1] <= 1f)
        assertTrue("stays warm", bright.r[1, 1] > bright.b[1, 1])
        val painted = flat(floatArrayOf(0.4f, 0.4f, 0.4f))
        val mask = Plane(4, 4).also { it.values[0] = 1f }
        Adjust.apply(painted, EditTool.BRIGHTNESS, 1f, mask)
        assertTrue(painted.g.values[0] > 0.45f)
        assertEquals(0.4f, painted.g.values[5], 1e-6f)
    }

    @Test
    fun sharpenAddsEdgeContrastAndOnlyWritesTheCoreRows() {
        val w = 20
        val img = RgbImage.blank(w, 10)
        for (y in 0 until 10) for (x in 0 until w) {
            val v = if (x < 10) 0.3f else 0.7f
            val i = y * w + x
            img.r.values[i] = v; img.g.values[i] = v; img.b.values[i] = v
        }
        Adjust.apply(img, EditTool.SHARPEN, 1f, coreTop = 2, coreBottom = 8)
        assertTrue(img.g[9, 5] < 0.3f)
        assertTrue(img.g[10, 5] > 0.7f)
        assertEquals(0.3f, img.g[9, 0], 1e-6f)
        assertEquals(0.3f, img.g[2, 5], 1e-6f)
    }
}
