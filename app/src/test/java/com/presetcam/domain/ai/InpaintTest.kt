package com.presetcam.domain.ai

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.sqrt

class InpaintTest {
    private fun photo(w: Int, h: Int, grain: Float, seed: Long = 3): RgbImage {
        val rnd = Random(seed)
        fun plane(base: Float) = Plane(w, h, FloatArray(w * h) { i -> (base + 0.2f * (i % w) / w + rnd.nextGaussian().toFloat() * grain).coerceIn(0f, 1f) })
        return RgbImage(plane(0.4f), plane(0.5f), plane(0.3f))
    }

    private fun disc(w: Int, h: Int, cx: Float, cy: Float, r: Float) =
        Plane(w, h, FloatArray(w * h) { i -> val dx = i % w - cx; val dy = i / w - cy; if (sqrt(dx * dx + dy * dy) < r) 1f else 0f })

    @Test
    fun cropIsSquareAroundThePaintAndInsideThePhoto() {
        val c = Inpaint.cropFor(Box(1000f, 800f, 1100f, 900f), 4000, 3000)
        assertEquals(c.width, c.height)
        assertEquals(220, c.width)
        assertTrue(c.left <= 1000 && c.right >= 1100 && c.top <= 800 && c.bottom >= 900)
        val corner = Inpaint.cropFor(Box(0f, 0f, 50f, 40f), 4000, 3000)
        assertEquals(0, corner.left)
        assertEquals(0, corner.top)
        assertEquals(Inpaint.MIN_CROP, corner.width)
        val huge = Inpaint.cropFor(Box(100f, 100f, 2900f, 2800f), 3000, 3000)
        assertEquals(PixelRect(0, 0, 3000, 3000), huge)
    }

    @Test
    fun nothingPaintedMeansNothingToDo() {
        assertNull(Inpaint.prepare(photo(300, 300, 0f), Plane(300, 300)))
    }

    @Test
    fun inputFollowsTheModelsLayout() {
        val img = photo(512, 512, 0f)
        val p = requireNotNull(Inpaint.prepare(img, disc(512, 512, 256f, 256f, 40f)))
        val n = 512 * 512
        assertEquals(4 * n, p.input.size)
        val centre = 256 * 512 + 256
        val corner = 0
        assertEquals(-0.5f, p.input[centre], 1e-6f) // erased
        assertEquals(0f, p.input[n + centre], 1e-6f)
        assertEquals(0.5f, p.input[corner], 1e-6f) // kept
        assertEquals(img.r.values[corner] * 2f - 1f, p.input[n + corner], 1e-5f)
        // The hole grows past the paint to catch the object's edge.
        val justOutside = 256 * 512 + 256 + 42
        assertEquals(1f, p.hole.values[justOutside], 0f)
        assertTrue(p.holeShare in 0.01f..0.05f)
    }

    @Test
    fun onlyThePaintedAreaChanges() {
        val img = photo(900, 700, 0.01f)
        val before = img.r.values.copyOf()
        val mask = disc(900, 700, 450f, 350f, 60f)
        val p = requireNotNull(Inpaint.prepare(img, mask))
        // A stand-in model that paints mid grey everywhere.
        val out = FloatArray(3 * 512 * 512) { 0f }
        val alpha = Inpaint.merge(img, p, out, 1f, seed = 1)
        var changedFar = 0
        for (i in before.indices) {
            val x = i % 900
            val y = i / 900
            val d = sqrt(((x - 450f) * (x - 450f) + (y - 350f) * (y - 350f)))
            if (d > 90f && before[i] != img.r.values[i]) changedFar++
            if (d > 90f) assertEquals(0f, alpha.values[i], 0f)
        }
        assertEquals(0, changedFar)
        // The centre is now the model's grey plus matching grain.
        val centre = 350 * 900 + 450
        assertEquals(0.5f, img.r.values[centre], 0.06f)
    }

    @Test
    fun smoothFillGetsThePhotosGrainBack() {
        val img = photo(1400, 1400, 0.02f)
        val mask = disc(1400, 1400, 700f, 700f, 200f)
        val p = requireNotNull(Inpaint.prepare(img, mask))
        val out = FloatArray(3 * 512 * 512) { 0f }
        Inpaint.merge(img, p, out, 1f, seed = 9)
        val inside = FloatArray(img.r.size) { i -> val dx = i % 1400 - 700f; val dy = i / 1400 - 700f; if (sqrt(dx * dx + dy * dy) < 120f) 1f else 0f }
        val far = FloatArray(img.r.size) { i -> if (i % 1400 < 200 && i / 1400 < 200) 1f else 0f }
        val grain = requireNotNull(Inpaint.detailStd(Inpaint.luma(img), inside))
        val reference = requireNotNull(Inpaint.detailStd(Inpaint.luma(img), far))
        assertTrue("grain $grain vs photo $reference", abs(grain - reference) < reference * 0.2f)
    }

    @Test
    fun sameSeedSameResult() {
        fun run(): FloatArray {
            val img = photo(600, 600, 0.02f)
            val p = requireNotNull(Inpaint.prepare(img, disc(600, 600, 300f, 300f, 50f)))
            Inpaint.merge(img, p, FloatArray(3 * 512 * 512), 1f, seed = 4)
            return img.g.values
        }
        assertTrue(run().contentEquals(run()))
    }

    @Test
    fun areaResizeKeepsTheMean() {
        val p = Plane(1000, 600, FloatArray(600_000) { (it % 7) / 7f })
        val small = Inpaint.resize(p, 512, 512)
        assertEquals(p.values.average(), small.values.average(), 0.003)
    }
}
