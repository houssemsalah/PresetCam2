package com.presetcam.domain.inpaint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class LensBlurTest {

    private val w = 96
    private val h = 72

    /** Fine checkerboard background (far), red square subject in the middle (near). */
    private fun portraitScene(): Triple<InpaintImage, FloatArray, FloatArray> {
        val img = InpaintImage(w, h)
        val disparity = FloatArray(w * h) { 0.1f }
        val matte = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val v = if ((x / 2 + y / 2) % 2 == 0) 0.15f else 0.55f
            img.set(x, y, 0.05f, v, 0.6f)
        }
        for (y in 24 until 48) for (x in 36 until 60) {
            img.set(x, y, 0.9f, 0.1f, 0.1f)
            disparity[y * w + x] = 0.85f
            matte[y * w + x] = 1f
        }
        return Triple(img, disparity, matte)
    }

    private fun variance(img: InpaintImage, rect: IntRect): Float {
        var sum = 0.0
        var sq = 0.0
        var n = 0
        for (y in rect.top until rect.bottom) for (x in rect.left until rect.right) {
            val v = img.g(x, y).toDouble()
            sum += v
            sq += v * v
            n++
        }
        val mean = sum / n
        return (sq / n - mean * mean).toFloat()
    }

    @Test
    fun `blur radius is zero at focus, grows with distance and halves from f1_4 to f2_8`() {
        val s14 = LensBlurSettings(fNumber = 1.4f, focusDisparity = 0.8f, focusBand = 0.05f)
        val s28 = s14.copy(fNumber = 2.8f)
        val max14 = LensBlur.maxRadius(1000, 750, s14)
        val max28 = LensBlur.maxRadius(1000, 750, s28)
        assertEquals(30f, max14, 1e-3f)
        assertEquals(15f, max28, 1e-3f)
        assertEquals(0f, LensBlur.circleOfConfusion(0.82f, s14, max14), 0f)
        val near = LensBlur.circleOfConfusion(0.6f, s14, max14)
        val far = LensBlur.circleOfConfusion(0.1f, s14, max14)
        assertTrue("background radius is negative", near < 0 && far < 0)
        assertTrue("farther is blurrier", abs(far) > abs(near))
        assertEquals(abs(far) / 2, abs(LensBlur.circleOfConfusion(0.1f, s28, max28)), 1e-3f)
        val front = LensBlur.circleOfConfusion(1f, s14, max14)
        assertTrue("foreground radius is positive", front > 0)
        assertTrue(abs(LensBlur.circleOfConfusion(-5f, s14, max14)) <= max14)
    }

    @Test
    fun `kernels are normalised and polygons are narrower across their flats`() {
        val disc = BokehKernel.build(8f)
        val hexagon = BokehKernel.build(8f, blades = 6)
        assertEquals(1f, disc.total(), 1e-4f)
        assertEquals(1f, hexagon.total(), 1e-4f)
        assertTrue(hexagon.weights.size < disc.weights.size)
        val corner = BokehKernel.polygonRadius(8f, 6, 0f, 0f)
        val flat = BokehKernel.polygonRadius(8f, 6, 0f, (Math.PI / 6).toFloat())
        assertEquals(8f, corner, 1e-4f)
        assertEquals(8f * 0.8660254f, flat, 1e-3f)
        assertEquals(1, BokehKernel.build(0.2f).weights.size)
    }

    @Test
    fun `background is blurred, the subject stays sharp and does not bleed into the blur`() {
        val (img, disparity, matte) = portraitScene()
        val settings = LensBlurSettings(fNumber = 1.4f, focusDisparity = 0.85f, maxBlurFraction = 0.06f, matteRefineRadius = 0)
        val out = LensBlur.render(img, disparity, settings, matte).image

        // Subject unchanged.
        for (y in 26 until 46) for (x in 38 until 58) {
            assertEquals(img.r(x, y), out.r(x, y), 1e-4f)
            assertEquals(img.g(x, y), out.g(x, y), 1e-4f)
        }
        // Background texture is smoothed.
        val far = IntRect(2, 2, 26, 20)
        assertTrue(variance(out, far) < variance(img, far) * 0.2f)
        // No halo: background right next to the red subject keeps its own low red.
        for (y in 26 until 46) {
            assertTrue("red leaked at y=$y", out.r(33, y) < 0.12f)
            assertTrue("red leaked at y=$y", out.r(62, y) < 0.12f)
        }
    }

    @Test
    fun `a far point light opens into an even, boosted bokeh disc`() {
        val img = InpaintImage(w, h)
        val c = 48 to 36
        img.set(c.first, c.second, 1f, 1f, 1f)
        val disparity = FloatArray(w * h) { 0f }
        val settings = LensBlurSettings(fNumber = 1.4f, focusDisparity = 1f, focusBand = 0f, maxBlurFraction = 0.06f)
        val result = LensBlur.render(img, disparity, settings)
        val r = result.maxRadius
        assertTrue("radius ${'$'}r", r in 5f..6f)
        val centre = result.image.g(c.first, c.second)
        val inside = result.image.g(c.first + 3, c.second)
        val outside = result.image.g(c.first + 9, c.second)
        assertTrue(centre > 0.05f)
        assertEquals("flat top like a real bokeh ball", centre, inside, centre * 0.15f)
        assertTrue(outside < 0.01f)

        val plain = LensBlur.render(img, disparity, settings.copy(highlightGain = 0f))
        assertTrue("highlights are boosted", centre > plain.image.g(c.first, c.second) * 1.3f)
    }

    @Test
    fun `a near object blurs over the edge of the sharp subject`() {
        val (img, disparity, matte) = portraitScene()
        // A thin bright bar right in front of the subject's left edge, nearer than focus.
        for (y in 0 until h) for (x in 33 until 36) {
            img.set(x, y, 1f, 1f, 1f)
            disparity[y * w + x] = 1f
            matte[y * w + x] = 0f
        }
        val settings = LensBlurSettings(fNumber = 1.4f, focusDisparity = 0.85f, focusBand = 0f, maxBlurFraction = 0.06f, matteRefineRadius = 0)
        val out = LensBlur.render(img, disparity, settings, matte).image
        // Pixels inside the subject next to the bar pick up the bar's light.
        assertTrue(out.g(37, 36) > img.g(37, 36) + 0.1f)
        // Deep inside the subject nothing changes.
        assertEquals(img.g(50, 36), out.g(50, 36), 1e-4f)
    }

    @Test
    fun `everything in focus leaves the photo unchanged`() {
        val (img, _, _) = portraitScene()
        val disparity = FloatArray(w * h) { 0.5f }
        val out = LensBlur.render(img, disparity, LensBlurSettings(focusDisparity = 0.5f)).image
        var maxErr = 0f
        for (i in img.data.indices) maxErr = maxOf(maxErr, abs(img.data[i] - out.data[i]))
        assertTrue("max error $maxErr", maxErr < 2e-3f)
    }

    @Test
    fun `tap to focus takes the median disparity under the finger`() {
        val (_, disparity, _) = portraitScene()
        assertEquals(0.85f, LensBlur.focusAt(disparity, w, h, 48, 36), 0f)
        assertEquals(0.1f, LensBlur.focusAt(disparity, w, h, 5, 5), 0f)
    }

    @Test(expected = InpaintCancelledException::class)
    fun `render stops when cancelled`() {
        val (img, disparity, matte) = portraitScene()
        LensBlur.render(img, disparity, LensBlurSettings(focusDisparity = 0.85f), matte) { true }
    }

    @Test
    fun `guided filter pulls a blocky matte onto the real edge`() {
        val img = InpaintImage(40, 20)
        for (y in 0 until 20) for (x in 0 until 40) {
            val v = if (x < 22) 0.9f else 0.1f
            img.set(x, y, v, v, v)
        }
        // Coarse matte edge at x = 18, the real edge is at x = 22.
        val matte = FloatArray(40 * 20) { if (it % 40 < 18) 1f else 0f }
        val refined = GuidedFilter.refine(matte, img, 6)
        val row = 10 * 40
        // The cut now sits on the real edge: past the old edge it is partly on, past the real edge it is off.
        assertTrue(refined[row + 21] > 0.3f)
        assertTrue(refined[row + 22] < 0.05f)
        assertTrue(refined[row + 2] > 0.95f)
        assertTrue(refined[row + 37] < 0.05f)
    }

    @Test
    fun `push pull fills hidden pixels from the surrounding background`() {
        val pw = 16
        val ph = 16
        val colour = FloatArray(pw * ph * 3) { if (it % 3 == 2) 0.7f else 0.2f }
        val weight = FloatArray(pw * ph) { 1f }
        for (y in 5 until 11) for (x in 5 until 11) {
            weight[y * pw + x] = 0f
            for (c in 0..2) colour[(y * pw + x) * 3 + c] = 1f
        }
        val filled = PushPull.fill(colour, weight, pw, ph)
        val centre = (8 * pw + 8) * 3
        assertEquals(0.2f, filled[centre], 1e-3f)
        assertEquals(0.7f, filled[centre + 2], 1e-3f)
        assertEquals(0.2f, filled[0], 1e-5f)
    }

    @Test
    fun `big radii run on a smaller copy and keep their energy`() {
        val size = 120
        val img = InpaintImage(size, size)
        for (y in 0 until size) for (x in 0 until size) img.set(x, y, 0.3f, if ((x + y) % 2 == 0) 0.2f else 0.6f, 0.3f)
        val disparity = FloatArray(size * size) { 0f }
        val settings = LensBlurSettings(fNumber = 1.4f, focusDisparity = 1f, focusBand = 0f, maxBlurFraction = 0.2f, highlightGain = 0f)
        val out = LensBlur.render(img, disparity, settings).image
        // Mean brightness in linear light is preserved within a small tolerance.
        fun linearMean(im: InpaintImage): Double {
            var s = 0.0
            for (y in 0 until size) for (x in 0 until size) s += Math.pow(im.g(x, y).toDouble(), 2.2)
            return s / (size * size)
        }
        assertEquals(linearMean(img), linearMean(out), 0.01)
        assertTrue(sqrt(variance(out, IntRect(10, 10, 110, 110)).toDouble()) < 0.02)
    }
}
