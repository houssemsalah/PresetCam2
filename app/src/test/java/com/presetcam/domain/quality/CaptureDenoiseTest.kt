package com.presetcam.domain.quality

import com.presetcam.domain.settings.NoiseReduction
import com.presetcam.domain.settings.Sharpening
import com.presetcam.domain.stack.ArgbFrame
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * IQ8 (review C3): a single-frame Pro photo at ISO 290-360 came out with 2.7-2.9 levels of luma
 * grain, three times Samsung's own high-quality frame, because the viewfinder's Fast noise
 * reduction reached the still and the finishing pass only sharpened it. These tests hold the
 * finishing pass to a camera-like result: grain on flat areas cut to about Samsung's level,
 * texture and edges kept, a clean photo untouched, and the Minimal setting left as its label says.
 */
class CaptureDenoiseTest {

    private fun argb(v: Double): Int {
        val c = (v + 0.5).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (c shl 16) or (c shl 8) or c
    }

    private val size = 384

    /**
     * Left third flat mid-grey (a wall); middle third woven cloth, fine stripes 6 px apart only
     * 2.4 noise deviations strong, like the shirt in his PRE-SHOT-02; right third hard steps (edges).
     */
    private fun clean(x: Int, y: Int): Double = when {
        x < size / 3 -> 150.0
        x < 2 * size / 3 -> weave(x, y)
        else -> if ((x / 24 + y / 24) % 2 == 0) 90.0 else 180.0
    }

    private fun weave(x: Int, y: Int): Double = 128 + 9 * sin(x * 0.31 + y * 0.98) + 4 * sin(x * 0.05 + y * 0.02)

    /**
     * The scene with grain of deviation [noise] shaped like a phone JPEG's: white sensor noise
     * spread a little over neighbouring pixels by demosaicing ([c, 1 - 2c, c] each way, then
     * scaled back to [noise]). With c = [SPREAD] the fine-scale noise reading
     * ([NoiseEstimate.sigma]) is 0.75 of the true deviation, as on his Pro frames (2.7-2.9 read
     * against 3.6-3.9 measured on flat walls).
     */
    private fun scene(noise: Double, seed: Long = 3): ArgbFrame {
        val rnd = Random(seed)
        val white = DoubleArray(size * size) { rnd.nextGaussian() }
        fun at(x: Int, y: Int) = white[y.coerceIn(0, size - 1) * size + x.coerceIn(0, size - 1)]
        val k = doubleArrayOf(SPREAD, 1 - 2 * SPREAD, SPREAD)
        val shaped = DoubleArray(size * size) {
            val x = it % size
            val y = it / size
            var s = 0.0
            for (dy in -1..1) for (dx in -1..1) s += k[dx + 1] * k[dy + 1] * at(x + dx, y + dy)
            s
        }
        val perAxis = k.sumOf { it * it }
        val gain = noise / perAxis
        return ArgbFrame(size, size, IntArray(size * size) { argb(clean(it % size, it / size) + shaped[it] * gain) })
    }

    private companion object {
        const val SPREAD = 0.08
    }

    private fun luma(f: ArgbFrame, x: Int, y: Int): Double = (f.pixels[y * size + x] and 0xFF).toDouble()

    private inline fun region(x0: Int, x1: Int, y0: Int = 24, y1: Int = size - 24, f: (Int, Int) -> Double): Double {
        var s = 0.0
        var n = 0
        for (y in y0 until y1) for (x in x0 until x1) { s += f(x, y); n++ }
        return s / n
    }

    /** Grain left on the flat wall: RMS of the photo against the true wall. */
    private fun flatGrain(f: ArgbFrame) = sqrt(region(24, size / 3 - 24) { x, y -> (luma(f, x, y) - 150).let { it * it } })

    /** How much of the fabric's true texture the photo keeps (its swing against the scene's own). */
    private fun textureKept(f: ArgbFrame): Double {
        val x0 = size / 3 + 24
        val x1 = 2 * size / 3 - 24
        val cov = region(x0, x1) { x, y -> (luma(f, x, y) - 128) * (clean(x, y) - 128) }
        val varClean = region(x0, x1) { x, y -> (clean(x, y) - 128).let { it * it } }
        return cov / varClean
    }

    /** Error against the true fabric: noise reduction must bring the photo closer to the scene, not just smoother. */
    private fun textureError(f: ArgbFrame): Double =
        sqrt(region(size / 3 + 24, 2 * size / 3 - 24) { x, y -> (luma(f, x, y) - clean(x, y)).let { it * it } })

    /** Edge contrast across the checkerboard steps, averaged over the steps away from corners. */
    private fun edgeContrast(f: ArgbFrame): Double {
        var s = 0.0
        var n = 0
        for (y in 36 until size - 36) {
            if (y % 24 in 6..17) {
                var x = 2 * size / 3 + 24
                while (x + 2 < size - 8) {
                    if (x % 24 == 0) { s += kotlin.math.abs(luma(f, x + 1, y) - luma(f, x - 2, y)); n++ }
                    x++
                }
            }
        }
        return s / n
    }

    private fun camera(nr: NoiseReduction = NoiseReduction.ADAPTIVE, merged: Boolean = false) = FinishSettings.forCapture(
        original = false, mono = false, sharpening = Sharpening.LIGHT, protectSkinTones = true,
        autoWhiteBalance = true, vendorMode = false, merged = merged, noiseReduction = nr,
    )

    private fun finished(src: ArgbFrame, settings: FinishSettings): Pair<ArgbFrame, FinishPlan?> {
        val out = ArgbFrame(src.width, src.height, src.pixels.copyOf())
        return out to CaptureFinish.run(FrameRows(out), settings, emptyList())
    }

    @Test
    fun aGrainySingleFrameComesOutNearTheCamerasOwnHighQualityGrain() {
        val noisy = scene(3.7)
        val before = flatGrain(noisy)
        val (out, plan) = finished(noisy, camera())
        assertTrue("the photo starts grainy: $before", before > 3.4)
        assertTrue("noise reduction ran: $plan", plan != null && plan.lumaAmount > 0.3f)
        val after = flatGrain(out)
        // Samsung's own HQ Pro 1x frame reads about 1.1; the old pass (sharpening only) left 3+.
        assertTrue("flat grain $before to $after", after < 1.5)
        assertTrue("a little grain stays, no plastic wall: $after", after > 0.3)
    }

    @Test
    fun textureAndEdgesSurviveTheNoiseReduction() {
        val noisy = scene(3.7)
        val (out, _) = finished(noisy, camera())
        val kept = textureKept(out)
        assertTrue("fabric texture kept: $kept", kept > 0.9)
        assertTrue("closer to the true fabric than the grainy photo: ${textureError(out)} vs ${textureError(noisy)}", textureError(out) < textureError(noisy))
        val cleanEdges = edgeContrast(ArgbFrame(size, size, IntArray(size * size) { argb(clean(it % size, it / size)) }))
        assertTrue("edges keep their contrast: ${edgeContrast(out)} of $cleanEdges", edgeContrast(out) > 0.95 * cleanEdges)
    }

    /**
     * Texture with no one direction, like the carpet and stone in his PRE-SHOT-09: a random field,
     * smoothed over about 4 px, swinging 2.5 noise deviations. Spot-by-spot noise reduction cleans
     * the spots where it dips and keeps the rest, leaving smooth holes. Each 16 px block's share of
     * its true texture is measured: most of it must stay, and evenly, with no block losing half.
     */
    private fun stone(noise: Double): Pair<DoubleArray, ArgbFrame> {
        val rnd = Random(11)
        val raw = DoubleArray(size * size) { rnd.nextGaussian() }
        fun at(a: DoubleArray, x: Int, y: Int) = a[y.coerceIn(0, size - 1) * size + x.coerceIn(0, size - 1)]
        var field = raw
        repeat(2) {
            val src = field
            field = DoubleArray(size * size) { i ->
                val x = i % size
                val y = i / size
                var s = 0.0
                for (dy in -2..2) for (dx in -2..2) s += at(src, x + dx, y + dy)
                s / 25
            }
        }
        val sd = sqrt(field.sumOf { it * it } / field.size)
        val clean = DoubleArray(size * size) { 128 + field[it] / sd * 2.5 * noise }
        val grainy = scene(noise)
        val pixels = IntArray(size * size) { i ->
            val grain = (grainy.pixels[i] and 0xFF) - clean(i % size, i / size)
            argb(clean[i] + grain)
        }
        return clean to ArgbFrame(size, size, pixels)
    }

    @Test
    fun textureWithNoDirectionKeepsItsGrainEvenlyWithoutSmoothHoles() {
        val (truth, noisy) = stone(3.7)
        val (out, plan) = finished(noisy, camera())
        assertTrue("noise reduction ran: $plan", plan != null && plan.lumaAmount > 0.3f)
        val block = 16
        val kept = ArrayList<Double>()
        for (by in 2 until size / block - 2) for (bx in 2 until size / block - 2) {
            var mean = 0.0
            for (y in by * block until (by + 1) * block) for (x in bx * block until (bx + 1) * block) mean += truth[y * size + x]
            mean /= block * block
            var cov = 0.0
            var v = 0.0
            for (y in by * block until (by + 1) * block) for (x in bx * block until (bx + 1) * block) {
                val t = truth[y * size + x] - mean
                cov += (luma(out, x, y) - mean) * t
                v += t * t
            }
            kept += cov / v
        }
        val sorted = kept.sorted()
        val worst = sorted.first()
        val low = sorted[sorted.size / 20]
        val median = sorted[sorted.size / 2]
        // Without the texture give-back: median 0.70, one block in twenty under 0.45, worst 0.27.
        assertTrue("median block keeps $median of its texture", median > 0.8)
        assertTrue("one block in twenty keeps under $low", low > 0.65)
        assertTrue("worst block keeps $worst of its texture", worst > 0.5)
    }

    @Test
    fun aCleanPhotoIsNotDenoised() {
        val clean = scene(0.8)
        val (out, plan) = finished(clean, camera())
        assertEquals(0f, plan?.lumaAmount ?: 0f)
        val reference = ArgbFrame(size, size, clean.pixels.copyOf())
        val refPlan = CaptureFinish.plan(FrameRows(reference), camera(), emptyList())
        CaptureFinish.apply(FrameRows(reference), refPlan)
        assertArrayEquals("a clean photo gets exactly the old finishing pass", reference.pixels, out.pixels)
    }

    @Test
    fun minimalNoiseReductionAndMergedShotsGetNoLumaNoiseReduction() {
        assertFalse(camera(NoiseReduction.MINIMAL).lumaNoise)
        assertFalse(camera(merged = true).lumaNoise)
        assertTrue(camera(NoiseReduction.FAST).lumaNoise)
        assertTrue(camera(NoiseReduction.HIGH_QUALITY).lumaNoise)
        val (out, plan) = finished(scene(3.7), camera(NoiseReduction.MINIMAL))
        assertEquals(0f, plan?.lumaAmount ?: 0f)
        assertTrue("Minimal keeps the grain: ${flatGrain(out)}", flatGrain(out) > 3.2)
    }

    @Test
    fun strengthFollowsTheMeasuredNoise() {
        assertEquals(0f, CaptureDenoise.amountFor(0.5f))
        assertEquals(0f, CaptureDenoise.amountFor(CaptureDenoise.START))
        assertEquals(CaptureDenoise.REF_AMOUNT, CaptureDenoise.amountFor(CaptureDenoise.REF_NOISE), 1e-6f)
        assertEquals(CaptureDenoise.MAX_AMOUNT, CaptureDenoise.amountFor(20f))
        var last = 0f
        var s = CaptureDenoise.START
        while (s < 6f) { val a = CaptureDenoise.amountFor(s); assertTrue(a >= last); last = a; s += 0.1f }
    }

    @Test
    fun sharpeningAfterNoiseReductionIsCoredAtTheOriginalGrain() {
        val (_, plan) = finished(scene(3.7), camera())
        requireNotNull(plan)
        assertTrue("cleaned photo measured lower: ${plan.noise} < ${plan.noiseBefore}", plan.noise < plan.noiseBefore)
        assertEquals(CaptureFinish.CORING_PER_NOISE * plan.noiseBefore, plan.coring, 1e-4f)
    }

    @Test
    fun bandsJoinWithoutSeamsAndThreadsDoNotChangeTheResult() {
        // A smooth ramp, taller than three bands, with grain: no step may appear where bands meet.
        val h = CaptureDenoise.BAND_ROWS * 3 + 40
        val w = 200
        val rnd = Random(9)
        val src = ArgbFrame(w, h, IntArray(w * h) { argb(60 + 120.0 * (it / w) / h + rnd.nextGaussian() * 3.0) })
        val one = ArgbFrame(w, h, src.pixels.copyOf())
        CaptureDenoise.apply(FrameRows(one), 0.45f)
        val many = ArgbFrame(w, h, src.pixels.copyOf())
        val pool = Executors.newFixedThreadPool(4)
        try {
            CaptureDenoise.apply(FrameRows(many), 0.45f) { count, task ->
                val next = AtomicInteger(0)
                pool.invokeAll((0 until 4).map { Callable { while (true) { val i = next.getAndIncrement(); if (i >= count) break; task(i) } } }).forEach { it.get() }
            }
        } finally {
            pool.shutdown()
        }
        assertArrayEquals(one.pixels, many.pixels)
        fun rowMean(y: Int) = (0 until w).sumOf { (one.pixels[y * w + it] and 0xFF).toDouble() } / w
        val steps = (1 until h).map { rowMean(it) - rowMean(it - 1) }
        val typical = steps.map { kotlin.math.abs(it) }.sorted()[steps.size / 2]
        for (b in 1..3) {
            val y = b * CaptureDenoise.BAND_ROWS
            assertTrue("no step at band edge $y: ${steps[y - 1]} vs typical $typical", kotlin.math.abs(steps[y - 1]) < typical + 0.6)
        }
    }
}
