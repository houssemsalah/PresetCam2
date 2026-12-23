package com.presetcam.domain.edit

import com.presetcam.domain.mask.MaskCanvas
import com.presetcam.domain.mask.MaskRenderer
import com.presetcam.domain.mask.MaskSources
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec B-49 stage 1: regions for Light, Colour and Detail tools. */
class EditAreaTest {
    private val w = 80
    private val h = 60
    private val canvas = MaskCanvas.wholePhoto(w, h, w, h)

    private fun grey(v: (Int, Int) -> Float): RgbImage {
        val img = RgbImage.blank(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val c = v(x, y)
            img.r.values[i] = c; img.g.values[i] = c; img.b.values[i] = c
        }
        return img
    }

    private fun render(area: EditArea, image: RgbImage? = null) =
        MaskRenderer.render(requireNotNull(area.mask(w.toFloat(), h.toFloat())), canvas, MaskSources(image = image))

    @Test
    fun `whole photo has no mask`() {
        assertNull(EditArea.WHOLE.mask(100f, 100f))
    }

    @Test
    fun `top and bottom gradients cover their own half`() {
        val top = render(EditArea.TOP)
        assertEquals(1f, top.values[2 * w + 40], 1e-3f)
        assertEquals(0f, top.values[(h - 3) * w + 40], 1e-3f)
        val bottom = render(EditArea.BOTTOM)
        assertEquals(0f, bottom.values[2 * w + 40], 1e-3f)
        assertEquals(1f, bottom.values[(h - 3) * w + 40], 1e-3f)
    }

    @Test
    fun `centre and edges are opposites`() {
        val centre = render(EditArea.CENTRE)
        val edges = render(EditArea.EDGES)
        val mid = (h / 2) * w + w / 2
        assertTrue(centre.values[mid] > 0.9f && edges.values[mid] < 0.1f)
        assertTrue(centre.values[0] < 0.1f && edges.values[0] > 0.9f)
    }

    @Test
    fun `tonal ranges pick shadows and highlights from the photo`() {
        // Left half dark, right half bright.
        val image = grey { x, _ -> if (x < w / 2) 0.08f else 0.92f }
        val shadows = render(EditArea.SHADOWS, image)
        val highlights = render(EditArea.HIGHLIGHTS, image)
        assertTrue(shadows.values[30 * w + 10] > 0.9f && shadows.values[30 * w + 70] < 0.1f)
        assertTrue(highlights.values[30 * w + 70] > 0.9f && highlights.values[30 * w + 10] < 0.1f)
        assertTrue(EditArea.SHADOWS.needsImage && !EditArea.TOP.needsImage)
    }

    @Test
    fun `exposure limited to the top brightens the sky and leaves the ground`() {
        val image = grey { _, _ -> 0.4f }
        val geometry = AdjustGeometry(w, h, Frame.IDENTITY)
        Adjust.apply(image, Adjust.plan(EditTool.EXPOSURE, 0.4f, geometry), render(EditArea.TOP))
        assertTrue(image.g.values[2 * w + 40] > 0.5f)
        assertEquals(0.4f, image.g.values[(h - 3) * w + 40], 1e-3f)
    }

    @Test
    fun `area is kept only for adjust tools`() {
        val adjust = ToolSession(EditStep.of(EditTool.EXPOSURE)).withArea(EditArea.TOP)
        assertEquals(EditArea.TOP, adjust.step.area)
        val portrait = ToolSession(EditStep.of(EditTool.SKIN_SMOOTH)).withArea(EditArea.TOP)
        assertEquals(EditArea.WHOLE, portrait.step.area)
    }

    @Test
    fun `AI areas draw the model's map, and skin joins face and body`() {
        val face = com.presetcam.domain.image.Plane(w, h, FloatArray(w * h) { if (it % w < w / 2) 1f else 0f })
        val body = com.presetcam.domain.image.Plane(w, h, FloatArray(w * h) { if (it / w >= h / 2) 1f else 0f })
        val lookup = com.presetcam.domain.mask.SegmentLookup { ref ->
            when (ref.kind) {
                com.presetcam.domain.mask.SegmentKind.FACE_SKIN -> com.presetcam.domain.mask.PhotoPlane(face, w.toFloat(), h.toFloat())
                com.presetcam.domain.mask.SegmentKind.BODY_SKIN -> com.presetcam.domain.mask.PhotoPlane(body, w.toFloat(), h.toFloat())
                else -> null
            }
        }
        val skin = MaskRenderer.render(requireNotNull(EditArea.SKIN.mask(w.toFloat(), h.toFloat())), canvas, MaskSources(segments = lookup))
        assertTrue(skin.values[2 * w + 5] > 0.9f) // face, top left
        assertTrue(skin.values[(h - 3) * w + w - 5] > 0.9f) // body, bottom right
        assertTrue(skin.values[2 * w + w - 5] < 0.1f) // neither, top right
        // No model on the phone: the area is empty rather than the whole photo.
        val sky = MaskRenderer.render(requireNotNull(EditArea.SKY.mask(w.toFloat(), h.toFloat())), canvas, MaskSources())
        assertTrue(sky.values.all { it < 1e-3f })
    }

    @Test
    fun `saved areas keep their names`() {
        listOf("WHOLE", "TOP", "BOTTOM", "CENTRE", "EDGES", "SHADOWS", "MIDTONES", "HIGHLIGHTS").forEach { EditArea.valueOf(it) }
        assertTrue(EditArea.entries.count { it.isAi } >= 10)
    }
}
