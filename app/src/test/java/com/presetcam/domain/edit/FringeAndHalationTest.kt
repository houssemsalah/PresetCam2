package com.presetcam.domain.edit

import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec B-45 (defringe) and B-48 (halation). */
class FringeAndHalationTest {
    private fun image(w: Int, h: Int, f: (Int, Int) -> FloatArray): RgbImage {
        val img = RgbImage.blank(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val c = f(x, y)
            val i = y * w + x
            img.r.values[i] = c[0]; img.g.values[i] = c[1]; img.b.values[i] = c[2]
        }
        return img
    }

    private fun run(img: RgbImage, tool: EditTool, amount: Float): RgbImage {
        // A 4000 px photo shown at 1:1 crop, so the radii match a phone photo.
        val g = AdjustGeometry(img.width, img.height, Frame(0f, 0f, 1f, 4000f, 3000f))
        Adjust.apply(img, Adjust.plan(tool, amount, g))
        return img
    }

    private fun chroma(img: RgbImage, i: Int): Float {
        val y = ColorMath.luminance(img.r.values[i], img.g.values[i], img.b.values[i])
        return maxOf(kotlin.math.abs(img.r.values[i] - y), kotlin.math.abs(img.b.values[i] - y))
    }

    @Test
    fun `purple fringe along a bright edge loses its colour, a flat purple area keeps it`() {
        val purple = floatArrayOf(0.45f, 0.2f, 0.55f)
        // Dark left half, white right half, a purple column on the dark side of the edge.
        val edge = image(40, 20) { x, _ ->
            when {
                x >= 20 -> floatArrayOf(1f, 1f, 1f)
                x == 19 -> purple
                else -> floatArrayOf(0.05f, 0.05f, 0.05f)
            }
        }
        val before = chroma(edge, 10 * 40 + 19)
        run(edge, EditTool.DEFRINGE, 1f)
        assertTrue("fringe chroma ${chroma(edge, 10 * 40 + 19)} of $before", chroma(edge, 10 * 40 + 19) < before * 0.3f)

        val flat = image(40, 20) { _, _ -> purple }
        run(flat, EditTool.DEFRINGE, 1f)
        assertEquals(purple[0], flat.r.values[10 * 40 + 19], 1e-6f)
        assertEquals(purple[2], flat.b.values[10 * 40 + 19], 1e-6f)
    }

    @Test
    fun `moire colour on fine stripes is removed, flat colour stays`() {
        val stripes = image(64, 32) { x, _ -> if (x % 2 == 0) floatArrayOf(0.8f, 0.4f, 0.8f) else floatArrayOf(0.2f, 0.5f, 0.2f) }
        val i = 16 * 64 + 32
        fun cr(img: RgbImage) = img.r.values[i] - ColorMath.luminance(img.r.values[i], img.g.values[i], img.b.values[i])
        val before = kotlin.math.abs(cr(stripes))
        run(stripes, EditTool.MOIRE, 1f)
        assertTrue("moire chroma ${kotlin.math.abs(cr(stripes))} of $before", kotlin.math.abs(cr(stripes)) < before * 0.3f)

        val flat = image(64, 32) { _, _ -> floatArrayOf(0.7f, 0.3f, 0.2f) }
        run(flat, EditTool.MOIRE, 1f)
        assertEquals(0.7f, flat.r.values[i], 1e-5f)
        assertEquals(0.2f, flat.b.values[i], 1e-5f)
    }

    @Test
    fun `halation puts a warm glow next to bright lights and leaves dark scenes alone`() {
        val w = 120
        val lamp = image(w, 60) { x, y -> if (x in 55..64 && y in 25..34) floatArrayOf(1f, 1f, 1f) else floatArrayOf(0.1f, 0.1f, 0.1f) }
        val i = 30 * w + 70 // just right of the lamp
        val r0 = lamp.r.values[i]
        val b0 = lamp.b.values[i]
        run(lamp, EditTool.HALATION, 1f)
        val dr = lamp.r.values[i] - r0
        val db = lamp.b.values[i] - b0
        assertTrue("red rises $dr", dr > 0.01f)
        assertTrue("red more than blue: $dr vs $db", dr > db * 2f)

        val dim = image(w, 60) { _, _ -> floatArrayOf(0.4f, 0.4f, 0.4f) }
        run(dim, EditTool.HALATION, 1f)
        // Only the linear-light round trip's table error, no glow.
        assertEquals(0.4f, dim.r.values[i], 2e-3f)
    }
}
