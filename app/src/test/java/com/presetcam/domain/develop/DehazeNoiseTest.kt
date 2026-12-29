package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.image.Plane
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Dehaze +100 on noisy photos and on a grey ramp, to the 1.23.28 supervisor's bar: noise grows
 * no more than 1.5 times in flat hazy areas, dark and bright, in brightness and in colour; a
 * noisy photo still gets most of its haze cleared; and the clearing stays monotonic and smooth
 * across a ramp at every strength of haze evidence.
 *
 * Three noise fixtures over [HazeScene.land] at t 0.4, each with a flat patch in the dark lower
 * left and one in the bright upper right: an even 3 levels of noise per channel ("even"), noise
 * that grows toward the shadows the way a phone's does after its tone curve (1.5 to 6.5 levels,
 * "shadows"), and the same with the lower left quarter darkened to a quarter and hazed to t 0.7
 * ("dark"). The noise alone is the noisy photo developed against the clean one, both with the
 * noisy photo's analysis. 1.23.28 results (sRGB luma / perceptual luma / red minus green):
 * flat dark 1.36-1.44 / 1.35-1.37 / 0.84-1.22, flat bright 1.31-1.32 / 1.22-1.24 / 0.91; haze
 * cleared 63.6-70.9% against 71.7-86.3% for the clean photo.
 */
class DehazeNoiseTest {
    private val w = 480
    private val h = 360
    private val air = floatArrayOf(0.88f, 0.9f, 0.93f)

    private fun develop(src: IntArray, a: DevelopAnalysis): IntArray {
        val out = IntArray(src.size)
        val u = DevelopUniforms(DevelopSettings.DEFAULT.with(DevelopParam.DEHAZE, 100f), DevelopFrame(1f, w.toFloat(), h.toFloat()))
        DevelopCpu.develop(src, w, h, 0, 0, u, a, out)
        return out
    }

    private fun hash(x: Int, y: Int, s: Int): Float {
        var n = x * 374761393 + y * 668265263 + s * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        return (((n xor (n ushr 16)) and 0xFFFF) + 0.5f) / 65536f
    }

    private fun gauss(x: Int, y: Int, c: Int) = (sqrt(-2.0 * ln(hash(x, y, c * 2).toDouble())) * cos(6.2831853 * hash(x, y, c * 2 + 1))).toFloat()

    private fun luma(c: Int) = 0.2126 * ((c shr 16) and 255) + 0.7152 * ((c shr 8) and 255) + 0.0722 * (c and 255)

    private fun lin(v: Int) = ColorMath.toLinear(v / 255f).toDouble()

    private fun perceptual(c: Int) = (0.2126 * lin((c shr 16) and 255) + 0.7152 * lin((c shr 8) and 255) + 0.0722 * lin(c and 255)).pow(1 / 2.2) * 255

    private fun redGreen(c: Int) = (((c shr 16) and 255) - ((c shr 8) and 255)).toDouble()

    private val flatDark: (Int, Int) -> Boolean = { x, y -> x in 70..170 && y in 230..320 }
    private val flatBright: (Int, Int) -> Boolean = { x, y -> x in 310..430 && y in 50..140 }

    private class Fixture(val name: String, val hazy: IntArray, val noisy: IntArray, val clear: IntArray)

    private fun fixture(mode: String): Fixture {
        val land = HazeScene.land(w, h)
        val darkCorner: (Int, Int) -> Boolean = { x, y -> x < w / 2 && y > h / 2 }
        if (mode == "dark") for (i in 0 until w * h) if (darkCorner(i % w, i / w)) for (k in 0..2) land[k][i] *= 0.25f
        val p0 = land.map { it[(h * 3 / 4) * w + w / 4] }
        val p1 = land.map { it[(h / 4) * w + w * 3 / 4] }
        for (i in 0 until w * h) {
            val x = i % w
            val y = i / w
            if (x in 60..180 && y in 220..330) for (k in 0..2) land[k][i] = p0[k]
            if (x in 300..440 && y in 40..150) for (k in 0..2) land[k][i] = p1[k]
        }
        val hz = HazeScene.hazed(land, w, h, air) { x, y -> if (mode == "dark" && darkCorner(x, y)) 0.7f else 0.4f }
        val noisy = IntArray(hz.size) { i ->
            var o = 0xFF shl 24
            for ((ci, shift) in intArrayOf(16, 8, 0).withIndex()) {
                val v = (hz[i] shr shift) and 255
                val sd = if (mode == "even") 3f else 1.5f + 5f * (1f - v / 255f)
                o = o or ((v + gauss(i % w, i / w, ci) * sd).roundToInt().coerceIn(0, 255) shl shift)
            }
            o
        }
        return Fixture(mode, hz, noisy, HazeScene.encode(land, w, h))
    }

    private fun std(a: IntArray, b: IntArray, metric: (Int) -> Double, keep: (Int, Int) -> Boolean): Double {
        var s = 0.0
        var q = 0.0
        var n = 0
        for (i in a.indices) {
            if (!keep(i % w, i / w)) continue
            val d = metric(a[i]) - metric(b[i])
            s += d
            q += d * d
            n++
        }
        val m = s / n
        return sqrt(q / n - m * m)
    }

    private fun recovered(hazy: IntArray, out: IntArray, clear: IntArray): Double {
        var e0 = 0.0
        var e1 = 0.0
        for (i in hazy.indices) {
            val d0 = luma(hazy[i]) - luma(clear[i])
            val d1 = luma(out[i]) - luma(clear[i])
            e0 += d0 * d0
            e1 += d1 * d1
        }
        return 1 - sqrt(e1 / e0)
    }

    @Test fun noiseInFlatHazyAreasGrowsNoMoreThanHalfAgain() {
        val metrics = listOf<Pair<String, (Int) -> Double>>("luma" to { luma(it) }, "perceptual luma" to { perceptual(it) }, "red minus green" to { redGreen(it) })
        for (mode in listOf("even", "shadows", "dark")) {
            val f = fixture(mode)
            val a = DevelopAnalysis.of(f.noisy, w, h)
            val o0 = develop(f.hazy, a)
            val o1 = develop(f.noisy, a)
            for ((area, keep) in listOf("flat dark" to flatDark, "flat bright" to flatBright)) for ((name, m) in metrics) {
                val ratio = std(o1, o0, m, keep) / std(f.noisy, f.hazy, m, keep)
                assertTrue("$mode, $area: +100 grows $name noise ${"%.2f".format(ratio)}x (at most 1.5x)", ratio <= 1.5)
            }
        }
    }

    /** On the land's texture the noise may grow only as far as the land's own contrast does. */
    @Test fun noiseOnTextureGrowsNoMoreThanTheTexture() {
        for (mode in listOf("even", "shadows", "dark")) {
            val f = fixture(mode)
            val a = DevelopAnalysis.of(f.noisy, w, h)
            val o0 = develop(f.hazy, a)
            val o1 = develop(f.noisy, a)
            val textured: (Int, Int) -> Boolean = { x, y -> !flatDark(x, y) && !flatBright(x, y) && !(x in 60..180 && y in 220..330) && !(x in 300..440 && y in 40..150) }
            val grey = IntArray(w * h) { 0xFF000000.toInt() }
            val noise = std(o1, o0, { luma(it) }, textured) / std(f.noisy, f.hazy, { luma(it) }, textured)
            val texture = std(o0, grey, { luma(it) }, textured) / std(f.hazy, grey, { luma(it) }, textured)
            assertTrue("$mode: noise on the land grows ${"%.2f".format(noise)}x, its texture ${"%.2f".format(texture)}x", noise <= texture)
        }
    }

    @Test fun aNoisyPhotoStillGetsMostOfItsHazeCleared() {
        for (mode in listOf("even", "shadows", "dark")) {
            val f = fixture(mode)
            val noisy = recovered(f.hazy, develop(f.noisy, DevelopAnalysis.of(f.noisy, w, h)), f.clear)
            val clean = recovered(f.hazy, develop(f.hazy, DevelopAnalysis.of(f.hazy, w, h)), f.clear)
            assertTrue("$mode: noisy photo cleared ${"%.1f".format(noisy * 100)}% (clean ${"%.1f".format(clean * 100)}%)", noisy >= 0.6 && noisy >= 0.75 * clean)
        }
    }

    /**
     * A grey ramp across the middle of the hazy land (t 0.4), with the analysis's haze evidence
     * set to each of five levels, the clearing curve and the physical model blending by it: the
     * output rises left to right everywhere, and no step over 8 columns is more than twice the
     * average such step. Half a level of dither keeps the input's 8-bit steps from reading as
     * breaks; columns are averaged over the band. 1.23.28: largest step 1.25x to 1.29x the average,
     * never falling.
     */
    @Test fun aHazyRampStaysMonotonicAndSmoothAtEveryEvidenceLevel() {
        val lin = HazeScene.land(w, h)
        val band = 150 until 210
        val left = 20
        val right = w - 20
        for (y in band) for (x in 0 until w) {
            val v = (0.04f + 0.92f * ((x - left).coerceIn(0, right - left) / (right - left).toFloat())).pow(2.2f)
            for (k in 0..2) lin[k][y * w + x] = v
        }
        val hz = HazeScene.hazed(lin, w, h, air) { _, _ -> 0.4f }
        val src = IntArray(hz.size) { i ->
            if (i / w !in band) return@IntArray hz[i]
            val n = hash(i % w, i / w, 9) - 0.5f
            var o = 0xFF shl 24
            for ((k, shift) in intArrayOf(16, 8, 0).withIndex()) {
                val v = lin[k][i] * 0.4f + air[k] * 0.6f
                o = o or ((ColorMath.linearToSrgbExact(v) * 255f + n).roundToInt().coerceIn(0, 255) shl shift)
            }
            o
        }
        val a0 = DevelopAnalysis.of(src, w, h)
        for (e in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val ev = Plane(a0.haze.width, a0.haze.height).also { p -> p.values.fill(e) }
            val out = develop(src, withEvidence(a0, ev))
            val cols = DoubleArray(w) { x -> var s = 0.0; for (y in band) s += luma(out[y * w + x]); s / band.count() }
            val step = 8
            val xs = (left until right - step step step).toList()
            val steps = xs.map { cols[it + step] - cols[it] }
            val mean = (cols[xs.last() + step] - cols[xs.first()]) / steps.size
            assertTrue("evidence $e: the ramp falls back ${"%.3f".format(-steps.min())} levels", steps.min() >= -0.1)
            assertTrue("evidence $e: largest 8-column step ${"%.2f".format(steps.max() / mean)}x the average", steps.max() <= 2.0 * mean)
        }
    }

    private fun withEvidence(a: DevelopAnalysis, ev: Plane) = DevelopAnalysis(
        a.toneA, a.toneB, a.clarityA, a.clarityB, a.guideCellsX, a.guideCellsY, a.haze, a.hazeCellsX, a.hazeCellsY, a.air,
        top = a.top, clarityEdge = a.clarityEdge, veil = a.veil, veilA = a.veilA, veilB = a.veilB, evidence = ev,
        skyA = a.skyA, skyB = a.skyB, noise = a.noise, noiseByLuma = a.noiseByLuma, analysedLong = a.analysedLong,
        modelAir = a.modelAir, peak = a.peak, skyRead = a.skyRead,
    )
}
