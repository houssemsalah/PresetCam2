package com.presetcam.domain.quality

import com.presetcam.domain.settings.NoiseReduction
import com.presetcam.domain.settings.Sharpening
import com.presetcam.domain.stack.ArgbFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

class CaptureFinishTest {

    private fun argb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    private fun gray(v: Int): Int = argb(v, v, v)

    private fun frame(w: Int, h: Int, f: (Int, Int) -> Int): ArgbFrame =
        ArgbFrame(w, h, IntArray(w * h) { f(it % w, it / w) })

    private fun blurred(src: ArgbFrame, sigma: Double): ArgbFrame {
        val r = (sigma * 3).toInt() + 1
        val k = DoubleArray(2 * r + 1) { exp(-((it - r) * (it - r)) / (2 * sigma * sigma)) }
        val s = k.sum()
        val w = src.width
        val h = src.height
        val chans = Array(3) { c -> DoubleArray(w * h) { ((src.pixels[it] shr (16 - 8 * c)) and 0xFF).toDouble() } }
        val out = Array(3) { DoubleArray(w * h) }
        for (c in 0 until 3) {
            val tmp = DoubleArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                var a = 0.0
                for (j in k.indices) a += k[j] * chans[c][y * w + (x + j - r).coerceIn(0, w - 1)]
                tmp[y * w + x] = a / s
            }
            for (y in 0 until h) for (x in 0 until w) {
                var a = 0.0
                for (j in k.indices) a += k[j] * tmp[(y + j - r).coerceIn(0, h - 1) * w + x]
                out[c][y * w + x] = a / s
            }
        }
        return ArgbFrame(w, h, IntArray(w * h) { argb(out[0][it].toInt(), out[1][it].toInt(), out[2][it].toInt()) })
    }

    private fun addNoise(src: ArgbFrame, sigma: Double, seed: Long = 7): ArgbFrame {
        val rnd = Random(seed)
        return ArgbFrame(src.width, src.height, IntArray(src.pixels.size) {
            val p = src.pixels[it]
            val n = rnd.nextGaussian() * sigma
            argb(
                (((p shr 16) and 0xFF) + n + 0.5).toInt(),
                (((p shr 8) and 0xFF) + n + 0.5).toInt(),
                ((p and 0xFF) + n + 0.5).toInt(),
            )
        })
    }

    private fun copy(f: ArgbFrame) = ArgbFrame(f.width, f.height, f.pixels.copyOf())

    private fun finish(src: ArgbFrame, settings: FinishSettings, faces: List<Region> = emptyList(), strip: Int = CaptureFinish.STRIP_ROWS): Pair<ArgbFrame, FinishPlan> {
        val out = copy(src)
        val plan = CaptureFinish.plan(FrameRows(out), settings, faces)
        CaptureFinish.apply(FrameRows(out), plan, strip)
        return out to plan
    }

    /** Fine texture of mid-grey: a mix of sinusoids, like fabric or foliage. */
    private fun texture(w: Int = 160, h: Int = 160) = frame(w, h) { x, y ->
        val v = 128 + 40 * sin(x * 0.9) * sin(y * 0.7) + 25 * sin((x + 2 * y) * 0.45)
        gray(v.toInt())
    }

    // ---- noise estimate ----

    @Test
    fun noiseEstimateTracksTheAddedNoise() {
        val flat = frame(256, 256) { x, y -> gray(60 + (x + y) / 4) }
        for (sigma in listOf(1.0, 3.0, 6.0)) {
            val est = NoiseEstimate.sigma(FrameRows(addNoise(flat, sigma)))
            assertEquals("sigma $sigma", sigma, est.toDouble(), sigma * 0.3 + 0.3)
        }
    }

    @Test
    fun noiseEstimateIgnoresRealDetail() {
        // A textured subject on a plain background, as most photos have somewhere.
        val tex = texture(256, 256)
        val scene = frame(256, 256) { x, y -> if (x < 160) tex.pixels[y * 256 + x] else gray(90 + y / 8) }
        val est = NoiseEstimate.sigma(FrameRows(addNoise(scene, 2.0)))
        assertEquals(2.0, est.toDouble(), 0.6)
    }

    @Test
    fun noiseEstimateStaysModestOnAllOverTexture() {
        // Fine texture edge to edge is the worst case: it may read as some noise, never as a lot.
        val est = NoiseEstimate.sigma(FrameRows(blurred(texture(256, 256), 0.7)))
        assertTrue("estimate $est", est < 3f)
    }

    // ---- detail ----

    @Test
    fun detailBringsBackSoftenedTexture() {
        val truth = texture()
        val soft = blurred(truth, 1.1)
        val inner = Region.inset(truth, 8)
        val before = ImageQuality.detailRetention(soft, truth, inner)
        val (sharp, plan) = finish(soft, FinishSettings(detail = FinishSettings.FULL_DETAIL, highlightRolloff = false))
        val after = ImageQuality.detailRetention(sharp, truth, inner)
        assertTrue("noise measured ${plan.noise}", plan.noise < 1.5f)
        assertTrue("before $before after $after", after > before * 1.08)
        assertTrue("not oversharpened: $after", after < 1.15)
    }

    @Test
    fun lightSharpeningIsGentlerThanFull() {
        val truth = texture()
        val soft = blurred(truth, 1.1)
        val inner = Region.inset(truth, 8)
        val light = ImageQuality.detailRetention(finish(soft, FinishSettings(detail = FinishSettings.LIGHT_DETAIL, highlightRolloff = false)).first, truth, inner)
        val full = ImageQuality.detailRetention(finish(soft, FinishSettings(detail = FinishSettings.FULL_DETAIL, highlightRolloff = false)).first, truth, inner)
        val none = ImageQuality.detailRetention(soft, truth, inner)
        assertTrue("$none < $light < $full", none < light && light < full)
    }

    @Test
    fun edgesGetNoHalos() {
        // A soft step from dark to light: sharpening must not ring past either side.
        val step = blurred(frame(120, 60) { x, _ -> if (x < 60) gray(50) else gray(200) }, 1.2)
        val (sharp, _) = finish(step, FinishSettings(detail = FinishSettings.FULL_DETAIL, highlightRolloff = false))
        for (y in 10 until 50) for (x in 0 until 120) {
            val g = (sharp.pixels[y * 120 + x] shr 8) and 0xFF
            assertTrue("undershoot $g at $x", g >= 50 - CaptureFinish.OVERSHOOT - 1)
            assertTrue("overshoot $g at $x", g <= 200 + CaptureFinish.OVERSHOOT + 1)
        }
        // And it did get crisper: the transition is steeper.
        fun slope(f: ArgbFrame) = ((f.pixels[30 * 120 + 61] shr 8) and 0xFF) - ((f.pixels[30 * 120 + 58] shr 8) and 0xFF)
        assertTrue("${slope(sharp)} vs ${slope(step)}", slope(sharp) > slope(step))
    }

    @Test
    fun noiseIsNotSharpenedOnFlatAreas() {
        val flatTruth = frame(160, 160) { _, _ -> gray(120) }
        val noisy = addNoise(flatTruth, 4.0)
        val region = Region.inset(flatTruth, 8)
        val before = ImageQuality.residualNoise(noisy, flatTruth, region)
        val (out, plan) = finish(noisy, FinishSettings(detail = FinishSettings.FULL_DETAIL, highlightRolloff = false))
        val after = ImageQuality.residualNoise(out, flatTruth, region)
        assertTrue("gate lowers the amount: ${plan.detail}", plan.detail < FinishSettings.FULL_DETAIL * 0.4f)
        assertTrue("noise $before -> $after", after < before * 1.06)
    }

    @Test
    fun sharpeningLeavesColourAlone() {
        // A soft red-to-blue edge: luma-only sharpening must not shift hue.
        val src = blurred(frame(80, 40) { x, _ -> if (x < 40) argb(200, 60, 50) else argb(40, 60, 190) }, 1.0)
        val (out, _) = finish(src, FinishSettings(detail = FinishSettings.FULL_DETAIL, highlightRolloff = false))
        for (x in 0 until 80) {
            val a = src.pixels[20 * 80 + x]
            val b = out.pixels[20 * 80 + x]
            val chromaA = ((a shr 16) and 0xFF) - (a and 0xFF)
            val chromaB = ((b shr 16) and 0xFF) - (b and 0xFF)
            assertTrue("x $x: $chromaA vs $chromaB", abs(chromaA - chromaB) <= 2)
        }
    }

    @Test
    fun deepShadowsAreNotSharpened() {
        val truth = frame(120, 120) { x, y -> gray((3 + 2 * sin(x * 0.9) * sin(y * 0.8)).toInt()) }
        val (out, _) = finish(truth, FinishSettings(detail = FinishSettings.FULL_DETAIL, highlightRolloff = false))
        var maxDiff = 0
        for (i in truth.pixels.indices) maxDiff = maxOf(maxDiff, abs(((truth.pixels[i] shr 8) and 0xFF) - ((out.pixels[i] shr 8) and 0xFF)))
        assertTrue("max change $maxDiff", maxDiff <= 1)
    }

    @Test
    fun resultDoesNotDependOnStripHeight() {
        val src = addNoise(blurred(texture(97, 131), 1.0), 1.5)
        val settings = FinishSettings(detail = FinishSettings.FULL_DETAIL, highlightRolloff = true)
        val a = finish(src, settings, strip = 1000).first
        for (strip in listOf(7, 16, 50)) {
            val b = finish(src, settings, strip = strip).first
            assertTrue("strip $strip", a.pixels.contentEquals(b.pixels))
        }
    }

    @Test
    fun parallelRunnerGivesTheSameResult() {
        val src = addNoise(blurred(texture(120, 300), 1.0), 1.5)
        val settings = FinishSettings(detail = FinishSettings.LIGHT_DETAIL)
        val serial = finish(src, settings, strip = 32).first
        val out = copy(src)
        val rows = FrameRows(out)
        val plan = CaptureFinish.plan(rows, settings, emptyList())
        CaptureFinish.apply(rows, plan, 32) { n, task ->
            val threads = (0 until n).map { i -> Thread { task(n - 1 - i) } }
            threads.forEach(Thread::start)
            threads.forEach(Thread::join)
        }
        assertTrue(serial.pixels.contentEquals(out.pixels))
    }

    // ---- highlight roll-off ----

    private fun rolled(p: Int): Int {
        val f = ArgbFrame(16, 16, IntArray(256) { p })
        return finish(f, FinishSettings(detail = 0f, skinTone = false, highlightRolloff = true)).first.pixels[8 * 16 + 8]
    }

    @Test
    fun paleHighlightsFadeToWhite() {
        val out = rolled(argb(255, 225, 190))
        val g = (out shr 8) and 0xFF
        val b = out and 0xFF
        assertTrue("g $g", g in 233..244)
        assertTrue("b $b", b in 210..226)
        assertEquals(255, (out shr 16) and 0xFF)
    }

    @Test
    fun saturatedBrightColoursAndMidtonesStay() {
        assertEquals(argb(255, 230, 0), rolled(argb(255, 230, 0)))
        assertEquals(argb(230, 190, 160), rolled(argb(230, 190, 160)))
        assertEquals(argb(40, 120, 220), rolled(argb(40, 120, 220)))
        assertEquals(gray(250), rolled(gray(250)))
    }

    @Test
    fun rollOffIsSmooth() {
        // A gradient of warm highlights must stay monotonic: no band where the roll-off starts.
        var lastB = -1
        for (v in 200..255) {
            val p = rolled(argb(v, (v * 0.9).toInt(), (v * 0.78).toInt()))
            val b = p and 0xFF
            assertTrue("blue $b after $lastB at $v", b >= lastB)
            lastB = b
        }
    }

    // ---- skin ----

    private fun oklabOf(p: Int): FloatArray = FloatArray(3).also { FastOklab.fromArgb(p, it) }

    private fun hueDeg(p: Int): Double {
        val l = oklabOf(p)
        return Math.toDegrees(atan2(l[2].toDouble(), l[1].toDouble())).let { if (it < 0) it + 360 else it }
    }

    private fun chroma(p: Int): Double {
        val l = oklabOf(p)
        return sqrt((l[1] * l[1] + l[2] * l[2]).toDouble())
    }

    /** A face-sized patch of [skin] (with a little texture) on a blue-grey background. */
    private fun portrait(skin: Int, background: Int = argb(70, 90, 120)): Pair<ArgbFrame, Region> {
        val face = Region(60, 50, 140, 150)
        val rnd = Random(3)
        val f = frame(200, 200) { x, y ->
            if (x in face.x0 until face.x1 && y in face.y0 until face.y1) {
                val n = (rnd.nextGaussian() * 2).toInt()
                argb(((skin shr 16) and 0xFF) + n, ((skin shr 8) and 0xFF) + n, (skin and 0xFF) + n)
            } else {
                background
            }
        }
        return f to face
    }

    private fun skinSettings() = FinishSettings(detail = 0f, skinTone = true, highlightRolloff = false)

    @Test
    fun naturalSkinIsLeftAlone() {
        for (skin in listOf(argb(224, 172, 140), argb(141, 85, 60), argb(250, 214, 190), argb(74, 46, 36))) {
            val (f, face) = portrait(skin)
            val (out, plan) = finish(f, skinSettings(), listOf(face))
            assertNull("skin ${Integer.toHexString(skin)}: ${plan.skin}", plan.skin)
            assertTrue(f.pixels.contentEquals(out.pixels))
        }
    }

    @Test
    fun overcookedSkinIsCalmedDown() {
        // Right hue, far too much colour: the "orange face" look of an over-saturated phone shot.
        val orange = argb(235, 150, 80)
        val (f, face) = portrait(orange)
        val (out, plan) = finish(f, skinSettings(), listOf(face))
        assertNotNull(plan.skin)
        val c = out.pixels[100 * 200 + 100]
        assertTrue("chroma ${chroma(orange)} -> ${chroma(c)}", chroma(c) < chroma(orange) - 0.01)
        assertEquals("hue kept", hueDeg(orange), hueDeg(c), 3.0)
        // Brightness kept within a level or two.
        assertEquals(oklabOf(orange)[0].toDouble(), oklabOf(c)[0].toDouble(), 0.012)
    }

    @Test
    fun yellowCastSkinIsPulledBackTowardNatural() {
        val yellow = argb(215, 175, 95)
        val (f, face) = portrait(yellow)
        val (out, plan) = finish(f, skinSettings(), listOf(face))
        assertNotNull(plan.skin)
        val c = out.pixels[100 * 200 + 100]
        assertTrue("hue ${hueDeg(yellow)} -> ${hueDeg(c)}", hueDeg(c) < hueDeg(yellow) - 5)
        assertEquals(oklabOf(yellow)[0].toDouble(), oklabOf(c)[0].toDouble(), 0.012)
    }

    @Test
    fun redSkinIsWarmedTowardNatural() {
        val red = argb(220, 130, 130)
        val (f, face) = portrait(red)
        val (out, plan) = finish(f, skinSettings(), listOf(face))
        assertNotNull(plan.skin)
        val c = out.pixels[100 * 200 + 100]
        assertTrue("hue ${hueDeg(red)} -> ${hueDeg(c)}", hueDeg(c) > hueDeg(red) + 3)
    }

    @Test
    fun skinCorrectionStaysGentle() {
        val (f, face) = portrait(argb(240, 140, 60))
        val plan = CaptureFinish.plan(FrameRows(f), skinSettings(), listOf(face))
        val skin = plan.skin!!
        assertTrue(abs(skin.hueShiftDegrees) <= SkinToneBalance.MAX_HUE_SHIFT + 0.01f)
        assertTrue(skin.chromaScale >= SkinToneBalance.MIN_CHROMA_SCALE - 0.001f)
    }

    @Test
    fun backgroundColoursAreUntouchedBySkinBalance() {
        val bg = argb(70, 90, 120)
        val (f, face) = portrait(argb(235, 150, 80), bg)
        val green = argb(60, 160, 70)
        f.pixels[10 * 200 + 10] = green
        val (out, _) = finish(f, skinSettings(), listOf(face))
        assertEquals(bg, out.pixels[5 * 200 + 190])
        assertEquals(green, out.pixels[10 * 200 + 10])
    }

    @Test
    fun noFacesMeansNoSkinStep() {
        val (f, _) = portrait(argb(235, 150, 80))
        assertNull(CaptureFinish.plan(FrameRows(f), skinSettings(), emptyList()).skin)
    }

    // ---- settings ----

    @Test
    fun settingsFollowTheCamera() {
        val original = FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = true, mono = false, sharpening = Sharpening.FULL, protectSkinTones = true, autoWhiteBalance = true, vendorMode = false)
        assertTrue(original.isNoOp)
        val vendor = FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = false, mono = false, sharpening = Sharpening.FULL, protectSkinTones = true, autoWhiteBalance = true, vendorMode = true)
        assertTrue(vendor.isNoOp)

        val look = FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = false, mono = false, sharpening = Sharpening.LIGHT, protectSkinTones = true, autoWhiteBalance = true, vendorMode = false)
        assertEquals(FinishSettings.LIGHT_DETAIL, look.detail, 0f)
        assertTrue(look.skinTone && look.highlightRolloff && look.worthAPass)

        val mono = FinishSettings.forCapture(noiseReduction = NoiseReduction.MINIMAL, original = false, mono = true, sharpening = Sharpening.OFF, protectSkinTones = true, autoWhiteBalance = true, vendorMode = false)
        assertFalse(mono.skinTone)
        assertFalse(mono.worthAPass)
        assertTrue(mono.highlightRolloff)
        // With noise reduction left to the camera, a single frame is checked for grain.
        val monoAdaptive = mono.copy(lumaNoise = true)
        assertEquals(monoAdaptive, FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = false, mono = true, sharpening = Sharpening.OFF, protectSkinTones = true, autoWhiteBalance = true, vendorMode = false))
        assertTrue(monoAdaptive.worthAPass)

        val manualWb = FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = false, mono = false, sharpening = Sharpening.FULL, protectSkinTones = true, autoWhiteBalance = false, vendorMode = false)
        assertFalse(manualWb.skinTone)
        assertEquals(FinishSettings.FULL_DETAIL, manualWb.detail, 0f)
    }

    // ---- colour noise ----

    /** Colour-only speckle a few pixels wide (luma kept), as a high-ISO phone JPEG shows. */
    private fun colourSpeckle(src: ArgbFrame, sigma: Double, seed: Long = 11): ArgbFrame {
        val rnd = Random(seed)
        val w = src.width
        val h = src.height
        // Noise on a half-resolution grid, as 4:2:0 colour is stored.
        val gw = (w + 1) / 2
        val gh = (h + 1) / 2
        val ncb = DoubleArray(gw * gh) { rnd.nextGaussian() * sigma }
        val ncr = DoubleArray(gw * gh) { rnd.nextGaussian() * sigma }
        return ArgbFrame(w, h, IntArray(w * h) {
            val x = it % w
            val y = it / w
            val p = src.pixels[it]
            val r = ((p shr 16) and 0xFF).toDouble()
            val g = ((p shr 8) and 0xFF).toDouble()
            val b = (p and 0xFF).toDouble()
            val k = (y / 2) * gw + x / 2
            argb((r + 1.402 * ncr[k] + 0.5).toInt(), (g - 0.344 * ncb[k] - 0.714 * ncr[k] + 0.5).toInt(), (b + 1.772 * ncb[k] + 0.5).toInt())
        })
    }

    private fun chromaSpread(f: ArgbFrame, region: Region): Double {
        var s = 0.0
        var n = 0
        for (y in region.y0 until region.y1) for (x in region.x0 until region.x1) {
            val p = f.pixels[y * f.width + x]
            val cb = NoiseEstimate.chroma(p, 0).toDouble()
            val cr = NoiseEstimate.chroma(p, 1).toDouble()
            s += cb * cb + cr * cr
            n++
        }
        return sqrt(s / n)
    }

    @Test
    fun colourNoiseEstimateTracksTheSpeckle() {
        val flat = frame(256, 256) { x, y -> gray(80 + (x + y) / 6) }
        assertTrue(NoiseEstimate.chromaSigma(FrameRows(flat)) < 0.3f)
        val low = NoiseEstimate.chromaSigma(FrameRows(colourSpeckle(flat, 3.0)))
        val high = NoiseEstimate.chromaSigma(FrameRows(colourSpeckle(flat, 8.0)))
        assertTrue("low $low high $high", low > CaptureFinish.CHROMA_MIN && high > low * 2f)
    }

    @Test
    fun colourNoiseReductionClearsSpeckleAndKeepsLuma() {
        val flat = frame(192, 192) { x, y -> gray(90 + (x + y) / 8) }
        val noisy = colourSpeckle(flat, 6.0)
        val inner = Region(16, 16, 176, 176)
        val (out, plan) = finish(noisy, FinishSettings(highlightRolloff = false, colourNoise = true))
        assertTrue(plan.colourNoise)
        val before = chromaSpread(noisy, inner)
        val after = chromaSpread(out, inner)
        assertTrue("before $before after $after", after < before * 0.45)
        // Luma is never touched beyond rounding.
        var maxLuma = 0f
        for (y in inner.y0 until inner.y1) for (x in inner.x0 until inner.x1) {
            val i = y * 192 + x
            maxLuma = maxOf(maxLuma, abs(NoiseEstimate.luma(out.pixels[i]) - NoiseEstimate.luma(noisy.pixels[i])))
        }
        // Brightness (BT.601 Y) is kept exactly; Rec. 709 luma moves a little with the colour.
        assertTrue("luma moved $maxLuma", maxLuma < 4f)
    }

    @Test
    fun colourNoiseReductionKeepsRealColourEdges() {
        // A red label on white with mild speckle: the edge must stay sharp, no colour bleeding.
        val scene = frame(160, 160) { x, _ -> if (x < 80) argb(200, 40, 40) else gray(225) }
        val noisy = colourSpeckle(scene, 2.0)
        val (out, _) = finish(noisy, FinishSettings(highlightRolloff = false, colourNoise = true))
        for (y in 20 until 140) {
            val red = out.pixels[y * 160 + 77]
            val white = out.pixels[y * 160 + 83]
            assertTrue("red side at y=$y", ((red shr 16) and 0xFF) - ((red shr 8) and 0xFF) > 120)
            assertTrue("white side at y=$y", abs(((white shr 16) and 0xFF) - ((white shr 8) and 0xFF)) < 20)
        }
    }

    @Test
    fun cleanPhotosSkipColourNoiseReduction() {
        val clean = texture()
        val plan = CaptureFinish.plan(FrameRows(clean), FinishSettings(highlightRolloff = false, colourNoise = true), emptyList())
        assertFalse(plan.colourNoise)
        assertTrue(plan.isNoOp)
    }

    @Test
    fun mergedAndMonoPhotosSkipColourNoise() {
        val merged = FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = false, mono = false, sharpening = Sharpening.LIGHT, protectSkinTones = false, autoWhiteBalance = true, vendorMode = false, merged = true)
        assertFalse(merged.colourNoise)
        val single = FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = false, mono = false, sharpening = Sharpening.OFF, protectSkinTones = false, autoWhiteBalance = true, vendorMode = false)
        assertTrue(single.colourNoise && single.worthAPass)
    }
}
