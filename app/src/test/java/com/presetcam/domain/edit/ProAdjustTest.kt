package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class ProAdjustTest {
    private fun image(w: Int, h: Int, f: (Int, Int) -> FloatArray): RgbImage {
        val img = RgbImage.blank(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val c = f(x, y)
            val i = y * w + x
            img.r.values[i] = c[0]; img.g.values[i] = c[1]; img.b.values[i] = c[2]
        }
        return img
    }

    private fun flat(c: FloatArray, n: Int = 8) = image(n, n) { _, _ -> c }

    /** Runs [tool] the way the engine does: analysis grid if needed, then the whole image as one band. */
    private fun run(img: RgbImage, tool: EditTool, amount: Float, frame: Frame = Frame.IDENTITY, mask: Plane? = null, noise: NoiseProfile? = null): RgbImage {
        val g = AdjustGeometry(img.width, img.height, frame)
        val analysis = Adjust.analysisFactor(tool, g)?.let { f -> GridAverager(img.width, img.height, f).also { it.add(img, 0) }.build() }
        Adjust.apply(img, Adjust.plan(tool, amount, g, analysis, noise), mask)
        return img
    }

    private fun luma(img: RgbImage, i: Int) = ColorMath.luminance(img.r.values[i], img.g.values[i], img.b.values[i])

    private fun hueOf(r: Float, g: Float, b: Float): Float {
        val lab = FloatArray(3)
        ColorMath.linearToOklab(ColorMath.toLinear(r), ColorMath.toLinear(g), ColorMath.toLinear(b), lab)
        return Math.toDegrees(kotlin.math.atan2(lab[2], lab[1]).toDouble()).toFloat()
    }

    @Test
    fun srgbTablesMatchTheExactCurve() {
        for (k in 0..1000) {
            val v = k / 1000f
            assertEquals(ColorMath.srgbToLinearExact(v), ColorMath.toLinear(v), 2e-4f)
            assertEquals(v, ColorMath.toSrgb(ColorMath.toLinear(v)), 1e-3f)
        }
    }

    @Test
    fun everyToolAtZeroLeavesThePhotoAlone() {
        val src = image(64, 48) { x, y -> floatArrayOf(x / 63f, y / 47f, 0.4f) }
        EditTool.entries.filter { it.kind == ToolKind.ADJUST }.forEach { tool ->
            val img = image(64, 48) { x, y -> floatArrayOf(x / 63f, y / 47f, 0.4f) }
            run(img, tool, 0f)
            assertEquals(tool.name, src.g.values[1000], img.g.values[1000], 0f)
        }
    }

    @Test
    fun whiteBalanceAtZeroIsTheIdentityMatrix() {
        val g = AdjustGeometry(4, 4, Frame.IDENTITY)
        val img = flat(floatArrayOf(0.3f, 0.5f, 0.7f))
        Adjust.apply(img, Adjust.plan(EditTool.WARMTH, 1e-6f, g))
        assertEquals(0.3f, img.r.values[0], 2e-3f)
        assertEquals(0.7f, img.b.values[0], 2e-3f)
    }

    @Test
    fun exposureIsStopsInLinearLightAndRollsOffInsteadOfClipping() {
        val mid = run(flat(floatArrayOf(0.3f, 0.3f, 0.3f)), EditTool.EXPOSURE, 0.4f) // +1 stop
        assertEquals(ColorMath.toLinear(0.3f) * 2f, ColorMath.toLinear(mid.g.values[0]), 0.01f)
        val bright = run(flat(floatArrayOf(0.95f, 0.6f, 0.3f)), EditTool.EXPOSURE, 1f)
        assertTrue("no hard clip", bright.r.values[0] <= 1f)
        assertTrue("still warm", bright.r.values[0] > bright.b.values[0])
        val dark = run(flat(floatArrayOf(0.6f, 0.4f, 0.2f)), EditTool.EXPOSURE, -0.4f)
        assertEquals(hueOf(0.6f, 0.4f, 0.2f), hueOf(dark.r.values[0], dark.g.values[0], dark.b.values[0]), 1.5f)
    }

    @Test
    fun toneCurvesKeepTheirEndsAndOrder() {
        listOf(-1f, -0.5f, 0.5f, 1f).forEach { a ->
            assertEquals(0f, Adjust.brightness(0f, a), 1e-6f)
            assertEquals(1f, Adjust.brightness(1f, a), 1e-6f)
            var lastB = -1f
            var lastC = -1f
            for (k in 0..100) {
                val v = k / 100f
                val b = Adjust.brightness(v, a)
                val c = Adjust.contrast(v, a)
                assertTrue(b >= lastB - 1e-6f && c >= lastC - 1e-6f)
                lastB = b
                lastC = c
            }
        }
        assertEquals(0f, Adjust.contrast(0f, 1f), 1e-5f)
        assertEquals(1f, Adjust.contrast(1f, 1f), 1e-5f)
        val p = ColorMath.MID_GREY_PERCEPTUAL
        assertEquals(p, Adjust.contrast(p, 1f), 1e-3f)
        assertTrue(Adjust.contrast(0.2f, 1f) < 0.2f && Adjust.contrast(0.8f, 1f) > 0.8f)
        assertTrue("less contrast lifts blacks", Adjust.contrast(0f, -1f) > 0.1f)
        assertTrue(Adjust.whites(0.9f, 1f) > 0.95f && Adjust.whites(0.2f, 1f) < 0.21f)
        assertTrue(Adjust.blacks(0.1f, -1f) < 0.07f && Adjust.blacks(0.9f, -1f) > 0.89f)
        assertTrue("matte black", Adjust.blacks(0f, 1f) > 0.05f)
    }

    @Test
    fun highlightsAndShadowsOnlyMoveTheirOwnRange() {
        assertEquals(0f, Adjust.highlightStops(-6f, -1f), 1e-4f)
        assertTrue(Adjust.highlightStops(-0.1f, -1f) < -1f)
        assertEquals(0f, Adjust.shadowStops(-0.1f, 1f), 1e-4f)
        assertTrue(Adjust.shadowStops(-6f, 1f) > 1f)
    }

    @Test
    fun localToneKeepsDetailInsideTheRegionItChanges() {
        // A bright sky with fine cloud texture over a dark ground.
        val w = 200
        val h = 200
        val src = { x: Int, y: Int ->
            val v = if (y < 100) 0.85f + 0.08f * ((x / 3 + y / 3) % 2) else 0.15f
            floatArrayOf(v, v, v)
        }
        val img = run(image(w, h, src), EditTool.HIGHLIGHTS, -1f)
        fun at(x: Int, y: Int) = img.g.values[y * w + x]
        assertTrue("sky darker ${at(100, 50)}", at(100, 50) < 0.85f)
        val contrastBefore = 0.08f
        val contrastAfter = abs(at(99, 50) - at(102, 50))
        assertTrue("cloud texture kept: $contrastAfter", contrastAfter > contrastBefore * 0.6f)
        assertEquals("ground untouched", 0.15f, at(100, 170), 0.01f)
        val lifted = run(image(w, h, src), EditTool.SHADOWS, 1f)
        assertTrue("ground lifted", lifted.g.values[170 * w + 100] > 0.25f)
        assertEquals("sky untouched", 0.85f, lifted.g.values[50 * w + 6], 0.03f)
    }

    @Test
    fun previewAndFullSizeMatchForLocalTools() {
        val big = { x: Int, y: Int -> val v = if (x < 160) 0.2f else 0.8f; floatArrayOf(v, v * 0.9f, v * 0.8f) }
        val full = run(image(320, 240, big), EditTool.SHADOWS, 1f)
        val small = run(image(160, 120) { x, y -> big(x * 2, y * 2) }, EditTool.SHADOWS, 1f, Frame(0f, 0f, 0.5f))
        assertEquals(full.g.values[120 * 320 + 40], small.g.values[60 * 160 + 20], 0.02f)
        assertEquals(full.g.values[120 * 320 + 280], small.g.values[60 * 160 + 140], 0.02f)
    }

    @Test
    fun temperatureWarmsAlongTheLocusAndKeepsBrightness() {
        val warm = run(flat(floatArrayOf(0.5f, 0.5f, 0.5f)), EditTool.WARMTH, 1f)
        assertTrue(warm.r.values[0] > warm.b.values[0] + 0.08f)
        val lin = ColorMath.luminance(ColorMath.toLinear(warm.r.values[0]), ColorMath.toLinear(warm.g.values[0]), ColorMath.toLinear(warm.b.values[0]))
        assertEquals(ColorMath.toLinear(0.5f), lin, 0.01f)
        val cool = run(flat(floatArrayOf(0.5f, 0.5f, 0.5f)), EditTool.WARMTH, -1f)
        assertTrue(cool.b.values[0] > cool.r.values[0] + 0.05f)
        val magenta = run(flat(floatArrayOf(0.5f, 0.5f, 0.5f)), EditTool.TINT, 1f)
        assertTrue(magenta.g.values[0] < magenta.r.values[0] && magenta.g.values[0] < magenta.b.values[0])
    }

    @Test
    fun saturationKeepsGreyHueAndGamut() {
        val grey = run(flat(floatArrayOf(0.5f, 0.5f, 0.5f)), EditTool.SATURATION, 1f)
        assertEquals(0.5f, grey.r.values[0], 2e-3f)
        assertEquals(0.5f, grey.b.values[0], 2e-3f)
        val c = floatArrayOf(0.8f, 0.3f, 0.2f)
        val sat = run(flat(c), EditTool.SATURATION, 1f)
        val (r, g, b) = Triple(sat.r.values[0], sat.g.values[0], sat.b.values[0])
        assertTrue(r - b > c[0] - c[2])
        assertEquals(hueOf(c[0], c[1], c[2]), hueOf(r, g, b), 3f)
        val mono = run(flat(c), EditTool.SATURATION, -1f)
        assertEquals(mono.r.values[0], mono.b.values[0], 3e-3f)
    }

    @Test
    fun vibranceBoostsMutedColourMoreThanSkin() {
        fun chromaGain(c: FloatArray): Float {
            val out = run(flat(c), EditTool.VIBRANCE, 1f)
            fun chroma(r: Float, g: Float, b: Float): Float {
                val lab = FloatArray(3)
                ColorMath.linearToOklab(ColorMath.toLinear(r), ColorMath.toLinear(g), ColorMath.toLinear(b), lab)
                return sqrt(lab[1] * lab[1] + lab[2] * lab[2])
            }
            return chroma(out.r.values[0], out.g.values[0], out.b.values[0]) / chroma(c[0], c[1], c[2])
        }
        val mutedBlue = chromaGain(floatArrayOf(0.45f, 0.5f, 0.6f))
        val skin = chromaGain(floatArrayOf(0.85f, 0.65f, 0.55f))
        assertTrue("muted $mutedBlue vs skin $skin", mutedBlue > skin + 0.3f)
    }

    @Test
    fun sharpenAddsEdgeContrastWithLimitedHalo() {
        val w = 40
        val img = image(w, 10) { x, _ -> val v = if (x < 20) 0.3f else 0.7f; floatArrayOf(v, v, v) }
        run(img, EditTool.SHARPEN, 1f)
        assertTrue(img.g[19, 5] < 0.3f)
        assertTrue(img.g[20, 5] > 0.7f)
        assertTrue("halo limited", img.g[19, 5] > 0.3f - 0.4f * 0.3f - 0.02f)
        assertEquals(0.3f, img.g[5, 5], 1e-5f)
    }

    @Test
    fun noiseReductionSmoothsFlatNoiseAndKeepsEdges() {
        val w = 80
        val rnd = java.util.Random(4)
        val src = image(w, 40) { x, _ -> val v = (if (x < 40) 0.3f else 0.7f) + (rnd.nextFloat() - 0.5f) * 0.06f; floatArrayOf(v, v, v) }
        val before = (0 until 40 * w).map { luma(src, it) }
        run(src, EditTool.NOISE_REDUCTION, 1f, Frame(0f, 0f, 1f, 8000f, 4000f))
        fun spread(vals: List<Float>) = vals.maxOrNull()!! - vals.minOrNull()!!
        val leftBefore = (5 until 35).map { before[20 * w + it] }
        val leftAfter = (5 until 35).map { luma(src, 20 * w + it) }
        assertTrue("noise down ${spread(leftAfter)} < ${spread(leftBefore)}", spread(leftAfter) < spread(leftBefore) * 0.7f)
        assertTrue("edge kept", luma(src, 20 * w + 45) - luma(src, 20 * w + 35) > 0.3f)
    }

    @Test
    fun colourNoiseRemovesSpecklesButKeepsBrightness() {
        val rnd = java.util.Random(7)
        val img = image(60, 60) { _, _ -> val n = (rnd.nextFloat() - 0.5f) * 0.2f; floatArrayOf(0.5f + n, 0.5f, 0.5f - n) }
        val lumaBefore = luma(img, 1830)
        run(img, EditTool.COLOR_NOISE, 1f, Frame(0f, 0f, 1f, 4000f, 4000f))
        assertEquals(lumaBefore, luma(img, 1830), 1e-3f)
        assertTrue(abs(img.r.values[1830] - img.b.values[1830]) < 0.06f)
    }

    @Test
    fun dehazeAddsContrastToAHazyPhoto() {
        val w = 120
        val img = image(w, 90) { x, _ -> val v = 0.55f + 0.15f * (x / (w - 1f)); floatArrayOf(v, v, v * 1.02f) }
        val before = img.g[100, 45] - img.g[10, 45]
        run(img, EditTool.DEHAZE, 1f)
        assertTrue(img.g[100, 45] - img.g[10, 45] > before * 1.2f)
    }

    @Test
    fun vignetteDarkensCornersNotTheCentreAndFollowsThePhotoOnACrop() {
        val img = run(flat(floatArrayOf(0.5f, 0.5f, 0.5f), 101), EditTool.VIGNETTE, -1f)
        assertTrue(img.g[0, 0] < 0.3f)
        assertEquals(0.5f, img.g[50, 50], 1e-3f)
        // The top-left quarter of the same photo, as a crop: its bottom-right is the photo centre.
        val crop = run(flat(floatArrayOf(0.5f, 0.5f, 0.5f), 51), EditTool.VIGNETTE, -1f, Frame(0f, 0f, 1f, 101f, 101f))
        assertEquals(img.g[0, 0], crop.g[0, 0], 1e-3f)
        assertEquals(0.5f, crop.g[50, 50], 2e-3f)
    }

    @Test
    fun grainIsFineZeroMeanAndRespectsTheMask() {
        val img = run(flat(floatArrayOf(0.5f, 0.5f, 0.5f), 64), EditTool.GRAIN, 1f, Frame(0f, 0f, 1f, 1400f * 4f, 1400f * 4f))
        val vals = img.g.values
        val mean = vals.average().toFloat()
        assertEquals(0.5f, mean, 0.01f)
        assertTrue(vals.maxOrNull()!! - vals.minOrNull()!! > 0.02f)
        val painted = flat(floatArrayOf(0.4f, 0.4f, 0.4f), 4)
        val mask = Plane(4, 4).also { it.values[0] = 1f }
        run(painted, EditTool.EXPOSURE, 0.4f, mask = mask)
        assertTrue(painted.g.values[0] > 0.45f)
        assertEquals(0.4f, painted.g.values[5], 1e-6f)
    }

    @Test
    fun bandsGiveTheSameResultAsOneImage() {
        val w = 50
        val h = 60
        val f = { x: Int, y: Int -> val v = ((x * 7 + y * 13) % 17) / 17f; floatArrayOf(v, 1f - v, 0.5f) }
        listOf(EditTool.SHARPEN, EditTool.TEXTURE, EditTool.NOISE_REDUCTION, EditTool.COLOR_NOISE).forEach { tool ->
            val frame = Frame(0f, 0f, 1f, 3000f, 3600f)
            // As the editor does: one noise profile measured over the whole photo, shared by every band.
            val noise = if (Adjust.needsNoise(tool)) NoiseProfile.of(image(w, h, f)) else null
            val whole = run(image(w, h, f), tool, 0.8f, frame, noise = noise)
            val g = AdjustGeometry(w, h, frame)
            val plan = Adjust.plan(tool, 0.8f, g, noise = noise)
            val src = image(w, h, f)
            val out = image(w, h, f)
            var top = 0
            while (top < h) {
                val bottom = min(h, top + 16)
                val readTop = max(0, top - plan.pad)
                val readBottom = min(h, bottom + plan.pad)
                val band = image(w, readBottom - readTop) { x, y -> val i = (readTop + y) * w + x; floatArrayOf(src.r.values[i], src.g.values[i], src.b.values[i]) }
                Adjust.apply(band, plan, null, top - readTop, bottom - readTop, 0, readTop)
                for (y in top until bottom) for (x in 0 until w) out.g.values[y * w + x] = band.g.values[(y - readTop) * w + x]
                top = bottom
            }
            for (i in 0 until w * h) assertEquals("${tool.name} at $i", whole.g.values[i], out.g.values[i], 1e-4f)
        }
    }
}
