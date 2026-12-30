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
    private fun edgeKept(out: FloatArray, minStep: Double = 0.0, maxStep: Double = 9.0): Double {
        val s = size
        fun g(a: FloatArray, i: Int) = hypot(a[i + 1] - a[i - 1], a[i + s] - a[i - s]).toDouble()
        var num = 0.0
        var den = 0.0
        for (i in out.indices) if (chart.edge[i]) {
            val clean = g(chart.clean, i)
            if (clean >= minStep && clean < maxStep) { num += g(out, i); den += clean }
        }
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
    fun noiseReductionKeepsLetteringInHeavyNoise() {
        // Ledger T1 third round (image reviewer IQ19): on the noisiest gate crop (dark lettering
        // in heavy, slightly blotchy noise) the second rebuild kept 86% of structure at 40 and 69%
        // at 100. The strokes are 8-16 px wide, so their detail sits at the coarsest level, which
        // had no coarser level to guard it. This scene is such strokes in such noise, measured
        // the way the reviewer measures: structure kept on the strongest smoothed gradients, and
        // grain left on the flattest pixels.
        val s = size
        val clean = strokes(s)
        val rnd = Random(21)
        val field = Raster.boxBlur(Plane(s, s, FloatArray(s * s) { rnd.nextGaussian().toFloat() }), 1)
        val fsd = sqrt(field.values.sumOf { (it * it).toDouble() } / field.size).toFloat()
        val n = FloatArray(s * s) { clean[it] + STROKE_NOISE / 255f * field.values[it] / fsd }
        val at40 = run(EditTool.NOISE_REDUCTION, 0.4f, n)
        val at100 = run(EditTool.NOISE_REDUCTION, 1f, n)
        val (e40, f40) = structureAndGrain(n, at40)
        val (e100, f100) = structureAndGrain(n, at100)
        report("lettering: 40 keeps ${pct(e40)} (grain ${pct(f40)}), 100 keeps ${pct(e100)} (grain ${pct(f100)})")
        assertTrue("structure kept at 40: ${pct(e40)} (second rebuild ${pct(OLD_STROKES_40)})", e40 >= STROKES_AT_40)
        assertTrue("structure kept at 100: ${pct(e100)} (second rebuild ${pct(OLD_STROKES_100)})", e100 >= STROKES_AT_100)
        assertTrue("grain left at 40: ${pct(f40)}", f40 <= GRAIN_AT_40)
        assertTrue("grain left at 100: ${pct(f100)}", f100 <= GRAIN_AT_100)
    }

    /** Dark strokes 8-16 px wide, anti-aliased, at random angles on a light ground. */
    private fun strokes(s: Int): FloatArray {
        val rnd = Random(7)
        val v = FloatArray(s * s) { 0.62f }
        repeat(14) {
            val x0 = rnd.nextFloat() * s
            val y0 = rnd.nextFloat() * s
            val ang = rnd.nextFloat() * Math.PI.toFloat()
            val len = 40f + rnd.nextFloat() * 80f
            val half = (8 + rnd.nextInt(9)) / 2f
            val dx = kotlin.math.cos(ang)
            val dy = kotlin.math.sin(ang)
            for (y in 0 until s) for (x in 0 until s) {
                val t = ((x - x0) * dx + (y - y0) * dy).coerceIn(0f, len)
                val d = hypot(x - (x0 + t * dx), y - (y0 + t * dy))
                val cover = (half + 0.5f - d).coerceIn(0f, 1f)
                val i = y * s + x
                v[i] = minOf(v[i], 0.62f - 0.25f * cover)
            }
        }
        return v
    }

    /**
     * The reviewer's two numbers on a grey image: mean gradient of the output (smoothed about
     * 2.5 px) over the input's on the input's strongest 3% of smoothed gradients, and the grain
     * (detail under 2 px) left on the input's flattest 40%, output over input.
     */
    private fun structureAndGrain(input: FloatArray, out: FloatArray): Pair<Double, Double> {
        val s = size
        fun blur(a: FloatArray, passes: Int): FloatArray {
            var p = Plane(s, s, a)
            repeat(passes) { p = Raster.boxBlur(p, 2) }
            return p.values
        }
        fun grad(a: FloatArray) = FloatArray(s * s) { i ->
            val x = i % s
            val y = i / s
            if (x < 1 || y < 1 || x >= s - 1 || y >= s - 1) 0f else hypot(a[i + 1] - a[i - 1], a[i + s] - a[i - s])
        }
        val inEdge = grad(blur(input, 3))
        val gi = grad(blur(input, 2))
        val go = grad(blur(out, 2))
        val edgeCut = inEdge.sorted()[(inEdge.size * 0.97).toInt()]
        var num = 0.0
        var den = 0.0
        for (i in gi.indices) if (inEdge[i] >= edgeCut) { num += go[i]; den += gi[i] }
        val flatCut = inEdge.sorted()[(inEdge.size * 0.4).toInt()]
        val hi = blur(input, 1)
        val ho = blur(out, 1)
        var a = 0.0
        var b = 0.0
        for (i in gi.indices) if (inEdge[i] <= flatCut) {
            a += (out[i] - ho[i]).let { it * it }
            b += (input[i] - hi[i]).let { it * it }
        }
        return Pair(num / den, sqrt(a / b))
    }

    @Test
    fun sharpenAtThirtyIsAModerateCrispWithoutHalos() {
        // Ledger T1 third round (image reviewer IQ19): 30 should read as +15-20% on real edges,
        // with no visible halo. On this chart the second rebuild gave +44-46% and a halo on 6-10%
        // of edge pixels; on the gate crops +24-40% and a halo on 9-45% of near-edge pixels.
        val results = floatArrayOf(1f, 2.5f, 8f).map { levels ->
            val n = noisy(levels)
            val out = run(EditTool.SHARPEN, 0.3f, n)
            val r = doubleArrayOf(flatNoiseLeft(n, out) - 1, edgeKept(out) - 1, haloShare(n, out))
            report("Sharpen 30 at $levels levels: edges +${pct(r[1])}, grain ${pct(r[0])}, halo ${pct(r[2])}")
            levels to r
        }
        for ((levels, r) in results) {
            val (grain, edges, halo) = r.toList()
            assertTrue("noise $levels: flat-area grain grew ${pct(grain)} (old 23-53%)", grain <= 0.02)
            assertTrue("noise $levels: edges +${pct(edges)} crisper, want +6% to +30% (second rebuild +44-46%)", edges in 0.06..0.30)
            assertTrue("noise $levels: halo past the local range on ${pct(halo)} of edge pixels (second rebuild 6-10%)", halo <= 0.02)
        }
    }

    @Test
    fun sharpenKeepsItsFullStrengthAtTheTopOfTheSlider() {
        val n = noisy(2.5f)
        val out = floatArrayOf(0.3f, 0.6f, 1f).map { run(EditTool.SHARPEN, it, n) }
        val (at30, at60, at100) = out.map { edgeKept(it, minStep = STRONG_STEP) - 1 }
        val (weak30, weak60, weak100) = out.map { edgeKept(it, maxStep = STRONG_STEP) - 1 }
        report("Sharpen edges: 30 +${pct(at30)}, 60 +${pct(at60)}, 100 +${pct(at100)}; weak and thin: +${pct(weak30)}, +${pct(weak60)}, +${pct(weak100)}")
        assertTrue("slider must order: 30 +${pct(at30)}, 60 +${pct(at60)}, 100 +${pct(at100)}", at30 < at60 && at60 < at100)
        assertTrue("100 gives only +${pct(at100)} on real edges (old +56%)", at100 >= STRONG_AT_100)
        // Past 30 the gain goes mostly to edges (IQ23), so faint and thin lines (under 25 levels
        // across two pixels) no longer double at 100 (old +110%, which read as crunch on the night
        // bricks), but they still gain at every step.
        assertTrue("weak lines must order: +${pct(weak30)}, +${pct(weak60)}, +${pct(weak100)}", weak30 < weak60 && weak60 < weak100)
        assertTrue("100 gives weak lines +${pct(weak100)}, want +40% to +80%", weak100 in WEAK_AT_100)
    }

    @Test
    fun sharpenPastThirtyGoesToEdgesNotToTexture() {
        // Ledger IQ23 (image reviewer, round 3c): at 60 / 100 on the night bricks the old Sharpen
        // grew the flattest 40%'s fine detail to 122% / 166% while the edges only got +25% / +42%.
        // That ground is real, low-contrast texture far above the noise, so the noise gate passes
        // it; past 30 the extra gain must go to edges (sharpenMask) and the halo bound must follow
        // the gain each pixel gets. Measured with the reviewer's structure / grain method.
        val results = floatArrayOf(0.5f, 1f, 2.5f).map { levels ->
            val n = noisy(levels)
            val r = floatArrayOf(0.3f, 0.6f, 1f).map { structureAndGrain(n, run(EditTool.SHARPEN, it, n)) }
            report("Sharpen at $levels levels: edges " + r.joinToString { "+" + pct(it.first - 1) } + ", grain " + r.joinToString { pct(it.second) })
            levels to r
        }
        for ((levels, r) in results) {
            val (at30, at60, at100) = r
            assertTrue("noise $levels: flat grain ${pct(at60.second)} at 60, want <= 115% (old 122%)", at60.second <= 1.15)
            assertTrue("noise $levels: flat grain ${pct(at100.second)} at 100, want <= 130% (old 166%)", at100.second <= 1.30)
            assertTrue("noise $levels: edges must still order 30 < 60 < 100", at30.first < at60.first && at60.first < at100.first)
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

    /**
     * Share of edge pixels (and the 2 px around them) pushed more than 6 levels past the input's
     * own 5x5 range: the overshoot that reads as a halo.
     */
    private fun haloShare(input: FloatArray, out: FloatArray): Double {
        val s = size
        val lo = Raster.minFilter(Plane(s, s, input), 2).values
        val hi = Raster.maxFilter(Plane(s, s, input), 2).values
        var count = 0
        var over = 0
        for (y in 2 until s - 2) for (x in 2 until s - 2) {
            var near = false
            for (dy in -2..2) for (dx in -2..2) if (chart.edge[(y + dy) * s + x + dx]) near = true
            if (!near) continue
            val i = y * s + x
            count++
            if (out[i] > hi[i] + HALO_LEVELS / 255f || out[i] < lo[i] - HALO_LEVELS / 255f) over++
        }
        return over.toDouble() / count
    }

    private fun report(line: String) {
        if (System.getProperty("t1.report") != null) println(line)
    }

    private fun pct(x: Double) = "%.0f%%".format(x * 100)

    private companion object {
        /** Deviation of a bilinear 2x upscale of unit noise: weights 0.75 and 0.25 on each axis. */
        const val UPSCALE_DEVIATION = 0.625f
        const val HALO_LEVELS = 6f
        /** Clean central difference that counts as a real edge: 25 levels across two pixels. */
        const val STRONG_STEP = 0.1
        const val STRONG_AT_100 = 0.5
        val WEAK_AT_100 = 0.4..0.8
        const val STROKE_NOISE = 14f
        const val STROKES_AT_40 = 0.79
        const val STROKES_AT_100 = 0.67
        const val OLD_STROKES_40 = 0.75
        const val OLD_STROKES_100 = 0.57
        const val GRAIN_AT_40 = 0.22
        const val GRAIN_AT_100 = 0.12
    }
}
