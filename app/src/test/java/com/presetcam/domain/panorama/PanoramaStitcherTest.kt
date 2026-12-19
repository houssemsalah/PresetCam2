package com.presetcam.domain.panorama

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.sqrt

class PanoramaStitcherTest {

    private val w = 320
    private val h = 240
    private val f = 300.0
    private val fov = 2 * atan((w - 1) / 2.0 / f)
    private val step = fov * 0.55

    private fun sweep(
        scene: SyntheticScene,
        frames: Int,
        yawNoiseDeg: Double = 0.0,
        exposures: List<Double> = List(frames) { 1.0 },
        rolls: List<Double> = List(frames) { 0.0 },
        leftward: Boolean = false,
    ): List<PanoShot> {
        val rnd = java.util.Random(3)
        return (0 until frames).map { i ->
            val yaw = (if (leftward) -1 else 1) * i * step
            val img = scene.photo(w, h, f, yaw, rolls[i], exposures[i])
            val reported = yaw + Math.toRadians(yawNoiseDeg) * (rnd.nextDouble() * 2 - 1)
            PanoShot(ArgbSource(img), reported.toFloat(), 0f, rolls[i].toFloat())
        }
    }

    @Test
    fun `stitched sweep matches the scene and has no visible seams`() {
        val scene = SyntheticScene()
        val exposures = listOf(1.0, 1.22, 0.85, 1.12, 0.9)
        val rolls = listOf(0.0, Math.toRadians(2.0), Math.toRadians(-1.5), 0.0, Math.toRadians(1.0))
        // The gyroscope is off by up to 2 degrees.
        val shots = sweep(scene, 5, yawNoiseDeg = 2.0, exposures = exposures, rolls = rolls)
        val result = PanoramaStitcher.stitch(shots, focalPx = f.toFloat())

        assertEquals(4, result.report.matchedPairs)
        val expectedWidth = f * (4 * step + fov)
        assertTrue("width ${result.image.width} vs $expectedWidth", result.image.width > expectedWidth * 0.88)
        assertTrue(result.image.height > h * 0.85)
        // Every pixel filled.
        assertTrue(result.image.pixels.all { (it ushr 24) == 0xFF })

        val m = matchTruth(scene, result.image, result.report.focalPx.toDouble())
        assertTrue("NCC with the scene ${m.ncc}", m.ncc > 0.97)
        // Exposure differences evened out: brightness against the scene moves smoothly across.
        assertTrue("column brightness spread ${m.ratioSpread}", m.ratioSpread < 0.04)
        assertTrue("largest column-to-column jump ${m.maxJump}", m.maxJump < 0.015)
    }

    @Test
    fun `a wrong focal length guess is corrected from the matches`() {
        val shots = sweep(SyntheticScene(), 5, yawNoiseDeg = 0.3)
        val result = PanoramaStitcher.stitch(shots, focalPx = (f * 1.1).toFloat())
        assertEquals(f, result.report.focalPx.toDouble(), f * 0.03)
        val m = matchTruth(SyntheticScene(), result.image, result.report.focalPx.toDouble())
        assertTrue("NCC ${m.ncc}", m.ncc > 0.95)
    }

    @Test
    fun `a sweep to the left gives the same panorama`() {
        val scene = SyntheticScene()
        val right = PanoramaStitcher.stitch(sweep(scene, 4), f.toFloat())
        val left = PanoramaStitcher.stitch(sweep(scene, 4, leftward = true), f.toFloat())
        assertEquals(3, left.report.matchedPairs)
        assertEquals(right.image.width.toDouble(), left.image.width.toDouble(), 6.0)
        val m = matchTruth(scene, left.image, f, thetaMin = -3 * step - fov, thetaMax = fov)
        assertTrue("NCC ${m.ncc}", m.ncc > 0.95)
    }

    @Test
    fun `featureless sky falls back on the gyroscope`() {
        val scene = SyntheticScene(flat = true)
        val result = PanoramaStitcher.stitch(sweep(scene, 3), f.toFloat())
        assertEquals(2, result.report.gyroPairs)
        val expectedWidth = f * (2 * step + fov)
        assertEquals(expectedWidth, result.image.width.toDouble(), expectedWidth * 0.1)
    }

    @Test
    fun `a very wide sweep is scaled to the width limit`() {
        val result = PanoramaStitcher.stitch(
            sweep(SyntheticScene(), 4),
            f.toFloat(),
            PanoramaStitcher.Options(maxWidth = 500),
        )
        assertTrue("width ${result.image.width}", result.image.width in 400..500)
        assertTrue(result.report.focalPx < f)
    }

    @Test
    fun `progress reaches the end`() {
        val seen = mutableListOf<Float>()
        PanoramaStitcher.stitch(sweep(SyntheticScene(), 3), f.toFloat()) { seen += it }
        assertTrue(seen.isNotEmpty())
        assertEquals(1f, seen.last(), 1e-4f)
        assertTrue(seen.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test
    fun `seam follows the columns where both frames agree`() {
        val w = 40
        val h = 30
        val old = IntArray(w * h) { 0xFF808080.toInt() }
        val new = IntArray(w * h) { i -> if (i % w < 25) 0xFFFFFFFF.toInt() else 0xFF808080.toInt() }
        val seam = PanoramaStitcher.bestSeam(old, new, w, h)
        assertTrue(seam.all { it >= 25 })
    }

    @Test
    fun `crop keeps only filled pixels`() {
        val img = ArgbImage(50, 40)
        for (y in 0 until 40) for (x in 0 until 50) {
            // A slanted band, like a tilted sweep.
            if (y >= 5 + x / 10 && y < 30 + x / 10) img.pixels[y * 50 + x] = 0xFF336699.toInt()
        }
        val out = PanoramaStitcher.cropToClean(img)
        assertTrue(out.pixels.all { it == 0xFF336699.toInt() })
        assertTrue(out.width * out.height >= 50 * 15)
    }

    private class Match(val ncc: Double, val ratioSpread: Double, val maxJump: Double)

    /**
     * Compares the panorama with the unrolled scene block by block (each block finds its own
     * place, so a slightly different overall scale is not counted as an error): [Match.ncc] is the
     * worst block, and the brightness ratio against the scene shows any exposure step at a seam.
     */
    private fun matchTruth(
        scene: SyntheticScene,
        pano: ArgbImage,
        focal: Double,
        thetaMin: Double = -fov,
        thetaMax: Double = 4 * step + fov,
    ): Match {
        val margin = 40
        val tw = ((thetaMax - thetaMin) * focal).toInt() + 2 * margin
        val th = pano.height + 2 * margin
        val truth = scene.truth(tw, th, focal, thetaMin - margin / focal, th / 2.0)
        val tg = FrameAligner.Gray.of(truth)
        val pg = FrameAligner.Gray.of(pano)
        val block = 100
        var worst = 1.0
        val ratios = ArrayList<Double>()
        var x = 0
        var guess = -1
        while (x < pano.width) {
            val bw = minOf(block, pano.width - x)
            if (bw < 30) break
            val img = ArgbImage(bw, pano.height)
            for (y in 0 until pano.height) System.arraycopy(pano.pixels, y * pano.width + x, img.pixels, y * bw, bw)
            val bg = FrameAligner.Gray.of(img)
            var best = Triple(0, 0, -2f)
            val range = if (guess < 0) 0..(tw - bw) else (guess - 12).coerceAtLeast(0)..(guess + 12).coerceAtMost(tw - bw)
            for (dy in 0..(th - pano.height)) {
                for (dx in range) {
                    val s = FrameAligner.ncc(tg, bg, dx, dy, step = 3) ?: continue
                    if (s > best.third) best = Triple(dx, dy, s)
                }
            }
            val (bx, by, _) = best
            val exact = FrameAligner.ncc(tg, bg, bx, by, step = 1) ?: -1f
            worst = minOf(worst, exact.toDouble())
            for (u in 0 until bw) {
                var a = 0.0
                var b = 0.0
                for (v in 0 until pano.height) {
                    a += bg.at(u, v)
                    b += tg.at(u + bx, v + by)
                }
                ratios += a / b
            }
            guess = bx + bw
            x += bw
        }
        val smooth = ratios.indices.map { u ->
            val lo = maxOf(0, u - 2)
            val hi = minOf(ratios.size - 1, u + 2)
            (lo..hi).sumOf { ratios[it] } / (hi - lo + 1)
        }
        val mean = smooth.average()
        val spread = sqrt(smooth.sumOf { (it - mean) * (it - mean) } / smooth.size) / mean
        val jump = smooth.zipWithNext().maxOf { (a, b) -> abs(a - b) } / mean
        return Match(worst, spread, jump)
    }
}
