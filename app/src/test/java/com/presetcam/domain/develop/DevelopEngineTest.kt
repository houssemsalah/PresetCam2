package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DevelopEngineTest {
    private fun argb(r: Float, g: Float, b: Float): Int {
        fun q(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        return (0xFF shl 24) or (q(r) shl 16) or (q(g) shl 8) or q(b)
    }

    private fun linArgb(r: Float, g: Float, b: Float) =
        argb(ColorMath.linearToSrgbExact(r), ColorMath.linearToSrgbExact(g), ColorMath.linearToSrgbExact(b))

    private fun ch(c: Int, s: Int) = ((c shr s) and 0xFF) / 255f
    private fun lin(c: Int, s: Int) = ColorMath.srgbToLinearExact(ch(c, s))
    private fun lum(c: Int) = ColorMath.luminance(lin(c, 16), lin(c, 8), lin(c, 0))

    private fun develop(px: IntArray, w: Int, h: Int, s: DevelopSettings, analysis: DevelopAnalysis? = null, photo: Float = 0f): IntArray {
        val u = DevelopUniforms(s, DevelopFrame(1f, if (photo > 0f) photo else w.toFloat(), if (photo > 0f) photo * 0.75f else h.toFloat()))
        val out = IntArray(w * h)
        DevelopCpu.develop(px, w, h, 0, 0, u, analysis ?: DevelopAnalysis.of(px, w, h), out)
        return out
    }

    private fun random(w: Int, h: Int, seed: Int = 1): IntArray {
        val rnd = Random(seed)
        return IntArray(w * h) { (0xFF shl 24) or rnd.nextInt(0x1000000) }
    }

    private fun settings(vararg pairs: Pair<DevelopParam, Float>) = pairs.fold(DevelopSettings()) { s, (p, v) -> s.with(p, v) }

    private fun clipped(px: IntArray): Float = px.count { c ->
        listOf(16, 8, 0).any { s -> (c shr s) and 0xFF == 255 } || listOf(16, 8, 0).all { s -> (c shr s) and 0xFF == 0 }
    } / px.size.toFloat()

    @Test
    fun defaultSettingsLeaveEveryPixelExactlyAsItWas() {
        val px = random(64, 48)
        assertArrayEquals(px, develop(px, 64, 48, DevelopSettings()))
    }

    @Test
    fun oneStopOfExposureDoublesAMidtone() {
        val px = IntArray(16 * 16) { linArgb(0.18f, 0.18f, 0.18f) }
        val out = develop(px, 16, 16, settings(DevelopParam.EXPOSURE to 1f))
        assertEquals(0.36f, lum(out[100]), 0.01f)
    }

    @Test
    fun pushedExposureRollsOffInsteadOfClipping() {
        val w = 256
        val px = IntArray(w) { linArgb(0.1f + 0.4f * it / w, 0.1f + 0.4f * it / w, 0.1f + 0.4f * it / w) }
        val out = develop(px, w, 1, settings(DevelopParam.EXPOSURE to 1.5f))
        // A hard clip would turn everything above 0.35 linear into 255; the shoulder keeps steps.
        val levels = out.map { (it shr 8) and 0xFF }
        assertTrue("monotonic within dither", levels.zipWithNext().all { (a, b) -> b >= a - 1 })
        assertTrue("few pure whites ${levels.count { it == 255 }}", levels.count { it == 255 } < w / 10)
    }

    @Test
    fun temperatureMovesGreyWarmAndStartsGently() {
        val px = IntArray(64) { linArgb(0.2f, 0.2f, 0.2f) }
        val warm = develop(px, 8, 8, settings(DevelopParam.TEMPERATURE to 100f))[10]
        assertTrue(lin(warm, 16) > lin(warm, 0) * 1.15f)
        assertTrue(lin(warm, 16) < lin(warm, 0) * 2.2f)
        val step = develop(px, 8, 8, settings(DevelopParam.TEMPERATURE to 1f))[10]
        assertTrue(abs(((step shr 16) and 0xFF) - ((px[10] shr 16) and 0xFF)) <= 1)
    }

    private fun colourful(w: Int, h: Int): IntArray = IntArray(w * h) { i ->
        val x = i % w
        val y = i / w
        val hue = x / w.toFloat() * 6f
        val sat = 0.35f + 0.6f * y / h
        val f = hue - hue.toInt()
        val (r, g, b) = when (hue.toInt() % 6) {
            0 -> Triple(1f, f, 0f); 1 -> Triple(1 - f, 1f, 0f); 2 -> Triple(0f, 1f, f)
            3 -> Triple(0f, 1 - f, 1f); 4 -> Triple(f, 0f, 1f); else -> Triple(1f, 0f, 1 - f)
        }
        val v = 0.75f
        argb(v * (1 - sat + sat * r), v * (1 - sat + sat * g), v * (1 - sat + sat * b))
    }

    @Test
    fun fullSaturationKeepsColoursApartInsteadOfFlatteningThem() {
        val w = 96
        val h = 32
        val px = colourful(w, h)
        val sat = develop(px, w, h, settings(DevelopParam.SATURATION to 100f))
        val vib = develop(px, w, h, settings(DevelopParam.VIBRANCE to 100f))
        assertTrue("saturation clip ${clipped(sat)}", clipped(sat) < 0.2f)
        assertTrue("vibrance clips no more", clipped(vib) <= clipped(sat) + 0.01f)
        val distinctIn = px.toSet().size
        assertTrue("distinct ${sat.toSet().size} of $distinctIn", sat.toSet().size > distinctIn * 0.85f)
    }

    private fun chroma(c: Int): Float {
        val lab = FloatArray(3)
        ColorMath.linearToOklab(lin(c, 16), lin(c, 8), lin(c, 0), lab)
        return sqrt(lab[1] * lab[1] + lab[2] * lab[2])
    }

    @Test
    fun saturationProtectsSkin() {
        val skin = linArgb(0.55f, 0.33f, 0.24f)
        val teal = linArgb(0.22f, 0.40f, 0.42f)
        val px = IntArray(64) { if (it < 32) skin else teal }
        val out = develop(px, 8, 8, settings(DevelopParam.SATURATION to 100f))
        val skinGain = chroma(out[0]) / chroma(skin)
        val tealGain = chroma(out[40]) / chroma(teal)
        assertTrue("skin $skinGain teal $tealGain", skinGain < tealGain * 0.85f)
        assertTrue(skinGain > 1.1f)
    }

    private fun blocks(w: Int, h: Int, left: Float, right: Float) = IntArray(w * h) { i -> if (i % w < w / 2) linArgb(left, left, left) else linArgb(right, right, right) }

    private fun stops(before: Float, after: Float) = (ln(after / before) / ln(2f))

    @Test
    fun shadowsOpenDarkAreasByMoreThanOneAndAHalfStops() {
        val w = 256
        val h = 128
        val px = blocks(w, h, 0.01f, 0.3f)
        val out = develop(px, w, h, settings(DevelopParam.SHADOWS to 100f))
        val lift = stops(lum(px[64 * w + 40]), lum(out[64 * w + 40]))
        assertTrue("lift $lift", lift > 1.5f)
        val bright = stops(lum(px[64 * w + 220]), lum(out[64 * w + 220]))
        assertTrue("bright side moves little: $bright", bright < 0.6f)
    }

    @Test
    fun highlightsDownDarkensBrightAreasAndSparesShadows() {
        val w = 256
        val h = 128
        val px = blocks(w, h, 0.03f, 0.75f)
        val out = develop(px, w, h, settings(DevelopParam.HIGHLIGHTS to -100f))
        assertTrue(stops(lum(px[64 * w + 220]), lum(out[64 * w + 220])) < -0.6f)
        assertTrue(abs(stops(lum(px[64 * w + 30]), lum(out[64 * w + 30]))) < 0.15f)
    }

    @Test
    fun whitesUpKeepsDetailInAWhiteSuit() {
        val w = 128
        val rnd = Random(3)
        val px = IntArray(w * 32) { val v = 0.65f + 0.25f * rnd.nextFloat(); linArgb(v, v, v * 0.97f) }
        val out = develop(px, w, 32, settings(DevelopParam.WHITES to 100f))
        assertTrue("clipped ${clipped(out)}", clipped(out) < 0.05f)
        assertTrue("brighter", out.map { lum(it) }.average() > px.map { lum(it) }.average())
    }

    @Test
    fun noiseReductionCutsNoiseOnAFlatArea() {
        val w = 96
        val rnd = Random(5)
        val px = IntArray(w * w) { val v = 0.45f + 0.06f * (rnd.nextFloat() - 0.5f) * 2f; argb(v, v, v) }
        fun std(a: IntArray): Double {
            val v = a.map { ch(it, 8).toDouble() }
            val m = v.average()
            return sqrt(v.sumOf { (it - m) * (it - m) } / v.size)
        }
        // A crop of a 12 MP photo at 100 %, where the filter has its real size.
        val out = develop(px, w, w, settings(DevelopParam.NOISE_REDUCTION to 100f), photo = 4000f)
        assertTrue("${std(out)} vs ${std(px)}", std(out) < std(px) * 0.5)
    }

    @Test
    fun colourNoiseCutsColourSpeckles() {
        val w = 96
        val rnd = Random(9)
        val px = IntArray(w * w) { argb(0.4f + 0.08f * rnd.nextFloat(), 0.4f, 0.4f + 0.08f * rnd.nextFloat()) }
        fun spread(a: IntArray): Double {
            val v = a.map { (ch(it, 16) - ch(it, 0)).toDouble() }
            val m = v.average()
            return sqrt(v.sumOf { (it - m) * (it - m) } / v.size)
        }
        val out = develop(px, w, w, settings(DevelopParam.COLOR_NOISE to 100f), photo = 4000f)
        assertTrue(spread(out) < spread(px) * 0.4)
    }

    @Test
    fun sharpeningRaisesEdgeContrastWithoutBigHalos() {
        val w = 64
        val px = IntArray(w * 16) { i -> val x = i % w; val v = if (x < 32) 0.25f else 0.6f; argb(v, v, v) }
        val blurred = develop(px, w, 16, settings(DevelopParam.NOISE_REDUCTION to 0f))
        val out = develop(px, w, 16, settings(DevelopParam.SHARPENING to 150f, DevelopParam.SHARPEN_DETAIL to 100f))
        val row = 8 * w
        val before = ch(blurred[row + 32], 8) - ch(blurred[row + 31], 8)
        val after = ch(out[row + 32], 8) - ch(out[row + 31], 8)
        assertTrue("$after vs $before", after > before)
        // Halo clamp: nothing goes far outside the two flat levels.
        val values = (0 until w).map { ch(out[row + it], 8) }
        assertTrue("${values.min()}..${values.max()}", values.min() > 0.25f - 0.12f && values.max() < 0.6f + 0.12f)
    }

    @Test
    fun tilesJoinWithoutSeams() {
        val w = 120
        val h = 80
        val px = random(w, h, 11).map { c -> (c and 0xFF7F7F7F.toInt()) or 0x202020 }.toIntArray()
        val s = settings(
            DevelopParam.NOISE_REDUCTION to 60f, DevelopParam.COLOR_NOISE to 50f, DevelopParam.SHARPENING to 80f,
            DevelopParam.TEXTURE to 40f, DevelopParam.CLARITY to 30f, DevelopParam.SHADOWS to 40f,
            DevelopParam.VIGNETTE to -40f, DevelopParam.GRAIN to 30f, DevelopParam.SHARPEN_MASKING to 30f,
        )
        val analysis = DevelopAnalysis.of(px, w, h)
        val whole = develop(px, w, h, s, analysis)
        val u = DevelopUniforms(s, DevelopFrame(1f, w.toFloat(), h.toFloat()))
        val pad = u.pad
        val tiled = IntArray(w * h)
        for (tx in 0 until w step 50) for (ty in 0 until h step 30) {
            val cw = minOf(50, w - tx)
            val chh = minOf(30, h - ty)
            val l = max(0, tx - pad)
            val t = max(0, ty - pad)
            val r = minOf(w, tx + cw + pad)
            val b = minOf(h, ty + chh + pad)
            val region = IntArray((r - l) * (b - t)) { i -> px[(t + i / (r - l)) * w + l + i % (r - l)] }
            val out = IntArray(cw * chh)
            DevelopCpu.develop(region, r - l, b - t, l, t, u, analysis, out, tx - l, ty - t, cw, chh)
            for (i in out.indices) tiled[(ty + i / cw) * w + tx + i % cw] = out[i]
        }
        assertArrayEquals(whole, tiled)
    }

    @Test
    fun dehazeDoesNotTurnSkinMurky() {
        val w = 128
        val px = IntArray(w * 64) { i -> if (i % w < 64) linArgb(0.5f, 0.31f, 0.22f) else linArgb(0.6f, 0.62f, 0.65f) }
        val out = develop(px, w, 64, settings(DevelopParam.DEHAZE to 100f))
        val face = 32 * w + 20
        assertTrue("face darkens at most ~0.7 stop", stops(lum(px[face]), lum(out[face])) > -0.7f)
        val hueIn = lin(px[face], 16) / max(lin(px[face], 0), 1e-4f)
        val hueOut = lin(out[face], 16) / max(lin(out[face], 0), 1e-4f)
        assertTrue("skin colour kept: $hueIn -> $hueOut", hueOut < hueIn * 1.6f)
    }
}
