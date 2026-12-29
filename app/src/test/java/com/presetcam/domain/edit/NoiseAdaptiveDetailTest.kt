package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Sharpen and Noise reduction against a chart whose noise is known exactly (ledger T1).
 *
 * The chart is a 12 MP photo's 384 px crop with, at every brightness, a smooth area, fine and
 * medium texture, and hard edges of several contrasts. Noise of a known deviation (in levels at
 * mid-grey, shot-noise shaped, slightly correlated like a phone JPEG's) is added, so every number
 * below is measured against the clean chart, not guessed from the noisy one.
 *
 * The old tools fail these: Noise reduction at its default left 72% of the flat-area noise and at
 * 100 took 64% of a clean chart's texture and a quarter of its edge contrast; Sharpen at its
 * default grew flat-area noise by 46%.
 */
class NoiseAdaptiveDetailTest {
    private val size = 384
    private val geometry = AdjustGeometry(size, size, Frame(1800f, 1300f, 1f, 4000f, 3000f))

    private class Chart(val clean: FloatArray, val flat: BooleanArray, val texture: BooleanArray, val edge: BooleanArray)

    private val chart: Chart by lazy { chart(size) }

    private fun chart(s: Int): Chart {
        val c = FloatArray(s * s)
        val flat = BooleanArray(s * s)
        val tex = BooleanArray(s * s)
        val edge = BooleanArray(s * s)
        val rnd = Random(11)
        fun field(r: Int): FloatArray {
            var p = Plane(s, s, FloatArray(s * s) { rnd.nextGaussian().toFloat() })
            repeat(2) { p = Raster.boxBlur(p, r) }
            val sd = sqrt(p.values.sumOf { (it * it).toDouble() } / p.size).toFloat()
            return FloatArray(s * s) { p.values[it] / sd }
        }
        val fine = field(1)
        val medium = field(3)
        val cell = s / 4
        for (y in 0 until s) for (x in 0 until s) {
            val i = y * s + x
            var v = 0.12f + 0.76f * x / s
            val qx = x / cell
            val qy = y / cell
            when ((qx + qy) % 4) {
                0 -> flat[i] = true
                1 -> { v += 0.018f * fine[i]; tex[i] = true }
                2 -> { v += 0.025f * medium[i] + 0.01f * fine[i]; tex[i] = true }
                else -> {
                    val cx = (qx + 0.5f) * cell
                    val cy = (qy + 0.5f) * cell
                    val r = hypot(x - cx, y - cy)
                    val contrast = 0.06f + 0.1f * (qy % 2) + 0.2f * (qx % 2)
                    if (r < s / 10f) v += contrast
                    if (x % 24 in 0..1 && r > s / 9f) v -= contrast * 0.8f
                }
            }
            c[i] = v.coerceIn(0.02f, 0.98f)
        }
        for (y in 2 until s - 2) for (x in 2 until s - 2) {
            val i = y * s + x
            if (max(abs(c[i + 1] - c[i - 1]), abs(c[i + s] - c[i - s])) > 0.04f) edge[i] = true
        }
        val edgeNear = BooleanArray(s * s)
        for (y in 0 until s) for (x in 0 until s) {
            if (!edge[y * s + x]) continue
            for (dy in -4..4) for (dx in -4..4) {
                val yy = y + dy
                val xx = x + dx
                if (yy in 0 until s && xx in 0 until s) edgeNear[yy * s + xx] = true
            }
        }
        for (y in 0 until s) for (x in 0 until s) {
            val i = y * s + x
            val border = x % cell < 6 || y % cell < 6 || x % cell > cell - 6 || y % cell > cell - 6
            if (edgeNear[i] || border) { flat[i] = false; tex[i] = false }
            if (border) edge[i] = false
        }
        return Chart(c, flat, tex, edge)
    }

    /** Chart plus noise of [levels] at mid-grey; [upscale] 2 makes it blotchy like digital zoom's. */
    private fun noisy(levels: Float, upscale: Int = 1, seed: Long = 5): FloatArray {
        val s = size
        val rnd = Random(seed)
        val small = s / upscale + 2
        val white = FloatArray(small * small) { rnd.nextGaussian().toFloat() }
        val corr = 0.1f
        val norm = sqrt((1 - 4 * corr) * (1 - 4 * corr) + 4 * corr * corr)
        fun at(x: Int, y: Int): Float {
            val i = y * small + x
            if (x == 0 || y == 0 || x == small - 1 || y == small - 1) return white[i]
            return ((1 - 4 * corr) * white[i] + corr * (white[i - 1] + white[i + 1] + white[i - small] + white[i + small])) / norm
        }
        val sigma = levels / 255f
        return FloatArray(s * s) { i ->
            val v = chart.clean[i]
            val n = if (upscale == 1) at(i % s, i / s) else {
                // Bilinear upscale of the small field, renormalised to unit deviation.
                val fx = (i % s + 0.5f) / upscale - 0.5f + 1
                val fy = (i / s + 0.5f) / upscale - 0.5f + 1
                val x0 = fx.toInt()
                val y0 = fy.toInt()
                val tx = fx - x0
                val ty = fy - y0
                val top = at(x0, y0) * (1 - tx) + at(x0 + 1, y0) * tx
                val bottom = at(x0, y0 + 1) * (1 - tx) + at(x0 + 1, y0 + 1) * tx
                (top * (1 - ty) + bottom * ty) / UPSCALE_DEVIATION
            }
            v + sigma * sqrt(0.25f + 3f * v * (1 - v)).coerceAtMost(1.3f) * n
        }
    }

    private fun gray(v: FloatArray) = RgbImage(Plane(size, size, v.copyOf()), Plane(size, size, v.copyOf()), Plane(size, size, v.copyOf()))

    private fun run(tool: EditTool, amount: Float, v: FloatArray): FloatArray {
        val img = gray(v)
        Adjust.apply(img, Adjust.plan(tool, amount, geometry))
        return img.g.values
    }

    private fun rms(mask: BooleanArray, a: FloatArray): Double {
        var sum = 0.0
        var n = 0
        for (i in a.indices) if (mask[i]) { val d = a[i] - chart.clean[i]; sum += d * d; n++ }
        return sqrt(sum / n)
    }

    /** Share of the noise left in smooth areas. */
    private fun flatNoiseLeft(noisy: FloatArray, out: FloatArray) = rms(chart.flat, out) / rms(chart.flat, noisy)

    /** Share of the clean chart's texture (its detail around a 7x7 mean) the output keeps. */
    private fun textureKept(out: FloatArray): Double {
        val c = chart.clean
        val cm = Raster.boxBlur(Plane(size, size, c), 3).values
        val om = Raster.boxBlur(Plane(size, size, out), 3).values
        var num = 0.0
        var den = 0.0
        for (i in c.indices) if (chart.texture[i]) {
            num += (out[i] - om[i]) * (c[i] - cm[i])
            den += (c[i] - cm[i]) * (c[i] - cm[i])
        }
        return num / den
    }

    /** Edge contrast kept: mean gradient on the chart's edges, output over clean. */
    private fun edgeKept(out: FloatArray): Double {
        val s = size
        fun g(a: FloatArray, i: Int) = hypot(a[i + 1] - a[i - 1], a[i + s] - a[i - s]).toDouble()
        var num = 0.0
        var den = 0.0
        for (i in out.indices) if (chart.edge[i]) { num += g(out, i); den += g(chart.clean, i) }
        return num / den
    }

    @Test
    fun noiseReductionAtDefaultRemovesMostFlatNoiseAndKeepsEdges() {
        for (levels in floatArrayOf(1f, 2.5f, 8f)) {
            val n = noisy(levels)
            val out = run(EditTool.NOISE_REDUCTION, 0.4f, n)
            val left = flatNoiseLeft(n, out)
            val edges = edgeKept(out)
            assertTrue("noise $levels: flat noise left ${pct(left)} (old 68-86%)", left <= 0.30)
            // First rebuild kept 77% of edge contrast in heavy noise; the inter-scale guard keeps 93%.
            assertTrue("noise $levels: edge contrast kept ${pct(edges)} (first rebuild 77% at 8)", edges >= 0.9)
        }
    }

    @Test
    fun noiseReductionAtFullStrengthStillRemovesMoreThanAtDefault() {
        val n = noisy(2.5f)
        val atDefault = flatNoiseLeft(n, run(EditTool.NOISE_REDUCTION, 0.4f, n))
        val atFull = flatNoiseLeft(n, run(EditTool.NOISE_REDUCTION, 1f, n))
        val atLow = flatNoiseLeft(n, run(EditTool.NOISE_REDUCTION, 0.15f, n))
        assertTrue("slider must order: 15 ${pct(atLow)}, 40 ${pct(atDefault)}, 100 ${pct(atFull)}", atLow > atDefault && atDefault > atFull)
        assertTrue("full strength leaves ${pct(atFull)}", atFull <= 0.15)
    }

    @Test
    fun noiseReductionLeavesACleanPhotoAlone() {
        // A clean chart has no noise to remove: texture and edges must survive even at 100.
        val clean = chart.clean
        val atDefault = run(EditTool.NOISE_REDUCTION, 0.4f, clean)
        val atFull = run(EditTool.NOISE_REDUCTION, 1f, clean)
        assertTrue("texture at 40: ${pct(textureKept(atDefault))} (old 78%)", textureKept(atDefault) >= 0.86)
        assertTrue("texture at 100: ${pct(textureKept(atFull))} (old 36%)", textureKept(atFull) >= 0.65)
        assertTrue("edges at 100: ${pct(edgeKept(atFull))} (old 75%)", edgeKept(atFull) >= 0.95)
    }

    @Test
    fun noiseReductionRemovesDigitalZoomBlotches() {
        // Upscaled noise sits mostly at 2-4 px; one small filter radius cannot reach it.
        val n = noisy(4f, upscale = 2)
        val left = flatNoiseLeft(n, run(EditTool.NOISE_REDUCTION, 0.4f, n))
        assertTrue("blotchy noise left ${pct(left)} (old 85%)", left <= 0.45)
    }

    @Test
    fun sharpenCrispsEdgesWithoutGrowingGrain() {
        for (levels in floatArrayOf(1f, 2.5f, 8f)) {
            val n = noisy(levels)
            val out = run(EditTool.SHARPEN, 0.3f, n)
            val grain = flatNoiseLeft(n, out) - 1
            val edges = edgeKept(out) - 1
            assertTrue("noise $levels: flat-area grain grew ${pct(grain)} (old 23-53%, first rebuild 3-6%)", grain <= 0.02)
            assertTrue("noise $levels: edges only ${pct(edges)} crisper (first rebuild 27-29%)", edges >= 0.38)
        }
    }

    @Test
    fun bandsMatchTheWholeImage() {
        // The editor renders in bands with padFor rows of context and one shared profile: no seams.
        for (tool in listOf(EditTool.NOISE_REDUCTION, EditTool.SHARPEN)) {
            val n = noisy(2.5f)
            val whole = gray(n)
            val profile = NoiseProfile.of(whole)
            Adjust.apply(whole, Adjust.plan(tool, 0.6f, geometry, noise = profile))
            val pad = Adjust.padFor(tool, geometry)
            val bandRows = 64
            var maxDiff = 0f
            var top = 0
            while (top < size) {
                val bottom = minOf(size, top + bandRows)
                val from = max(0, top - pad)
                val to = minOf(size, bottom + pad)
                val h = to - from
                val band = RgbImage(
                    Plane(size, h, n.copyOfRange(from * size, to * size)),
                    Plane(size, h, n.copyOfRange(from * size, to * size)),
                    Plane(size, h, n.copyOfRange(from * size, to * size)),
                )
                Adjust.apply(band, Adjust.plan(tool, 0.6f, geometry, noise = profile), coreTop = top - from, coreBottom = bottom - from, originY = from)
                for (y in top until bottom) for (x in 0 until size) {
                    maxDiff = max(maxDiff, abs(band.g.values[(y - from) * size + x] - whole.g.values[y * size + x]))
                }
                top = bottom
            }
            assertTrue("$tool: bands differ from the whole image by ${maxDiff * 255} levels", maxDiff * 255 < 0.05f)
        }
    }

    private fun pct(x: Double) = "%.0f%%".format(x * 100)

    private companion object {
        /** Deviation of a bilinear 2x upscale of unit noise: weights 0.75 and 0.25 on each axis. */
        const val UPSCALE_DEVIATION = 0.625f
    }
}
