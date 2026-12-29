package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.selftest.PixelRect
import com.presetcam.domain.selftest.PixelStats
import com.presetcam.domain.selftest.TestChart
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Supervisor, 1.23.27 review (Dehaze blocked): the haze floor and the depth curve read one veil
 * for the whole photo, so a landscape with a clear foreground and hazy distance had its distant
 * haze barely touched. Haze is now judged per region (docs/design/dehaze.md, 1.23.28). Both
 * checks here fail on 1.23.27.
 */
class DehazeByRegionTest {
    private val w = 480
    private val h = 360
    private val air = floatArrayOf(0.88f, 0.9f, 0.93f)

    private fun develop(src: IntArray, amount: Float): IntArray {
        val out = IntArray(src.size)
        val u = DevelopUniforms(DevelopSettings.DEFAULT.with(DevelopParam.DEHAZE, amount), DevelopFrame(1f, w.toFloat(), h.toFloat()))
        DevelopCpu.develop(src, w, h, 0, 0, u, DevelopAnalysis.of(src, w, h), out)
        return out
    }

    /** [scene] under haze in linear light, with transmission [t] per row. */
    private fun hazed(scene: IntArray, t: (Int) -> Float): IntArray = IntArray(scene.size) { i ->
        val c = scene[i]
        val ti = t(i / w)
        var o = 0xFF shl 24
        for ((k, shift) in intArrayOf(16, 8, 0).withIndex()) {
            val lin = ColorMath.srgbToLinearExact(((c shr shift) and 0xFF) / 255f) * ti + air[k] * (1f - ti)
            o = o or ((ColorMath.linearToSrgbExact(lin).coerceIn(0f, 1f) * 255f).roundToInt() shl shift)
        }
        o
    }

    private fun third(k: Int) = PixelRect(0, h * k / 3, w, h * (k + 1) / 3)

    /** sRGB 0..255 of linear [air], the colour a sky has at the horizon under that haze. */
    private fun horizon() = IntArray(3) { (ColorMath.linearToSrgbExact(air[it]) * 255f).roundToInt() }

    /**
     * A textured landscape ([HazeScene.land]) under a sky down to a ridge at 12% of the height,
     * hazed from t 0.4 at the ridge to 1.0 at two thirds of the way down, as distance falls
     * toward the foreground, and clear below. At +100 the hazy land of the top third gets back at
     * least 70% of the way to the clear scene, the clear bottom third keeps its brightness within
     * 6%, and the sky stays within 3 levels.
     */
    @Test fun distantHazeIsClearedAndTheClearForegroundKept() {
        val ridge = (h * 0.12f).roundToInt()
        val scene = HazeScene.withSky(HazeScene.land(w, h), w, h, { ridge }, intArrayOf(150, 180, 215), horizon())
        val t = { y: Int -> if (y < ridge) 0f else if (y >= 2 * h / 3) 1f else 0.4f + 0.6f * (y - ridge) / (2 * h / 3f - ridge) }
        // The sky is the haze itself: drawn already as it looks, not hazed again.
        val clear = HazeScene.encode(scene, w, h)
        val hz = HazeScene.hazed(scene, w, h, air) { _, y -> if (y < ridge) 1f else t(y) }
        val out = develop(hz, 100f)
        val land = PixelRect(0, ridge + 2, w, h / 3)
        val before = PixelStats.rmse(hz, clear, w, h, land)
        val after = PixelStats.rmse(out, clear, w, h, land)
        val recovered = (before - after) / before
        val bottom = third(2)
        val m0 = PixelStats.summary(clear, w, h, bottom).meanLuma
        val m1 = PixelStats.summary(out, w, h, bottom).meanLuma
        val sky = PixelRect(0, 0, w, ridge - 3)
        val s0 = PixelStats.summary(hz, w, h, sky).meanLuma
        val s1 = PixelStats.summary(out, w, h, sky).meanLuma
        assertTrue("+100 gets back only ${"%.0f".format(recovered * 100)}% of the distant haze", recovered >= 0.7)
        assertTrue("+100 moves the clear foreground's mean $m0 to $m1", abs(m1 - m0) / m0 <= 0.06)
        assertTrue("+100 moves the sky's mean $s0 to $s1", abs(s1 - s0) <= 3.0)
    }

    /**
     * Full-suite run, 1.23.28: grain on a flat pale wall read as haze evidence. The wall sits
     * near the airlight, so the room below it is small, and +-2% noise spread its darkest channel
     * far past the evidence threshold; the wall's own floor (the wall) was then cleared as haze,
     * and the clearing changed across it (EdgeRimTest's rim, 7.4 levels). Here the same wall, with
     * a dark band on its left for the photo's floor: no evidence on the wall away from the band.
     */
    @Test fun grainOnAPaleWallIsNotEvidenceOfHaze() {
        val rnd = kotlin.random.Random(7)
        val px = IntArray(w * h) { i ->
            val base = if (i % w < w / 4) 0.02f else 0.55f
            val v = (ColorMath.linearToSrgbExact((base * (1f + (rnd.nextFloat() - 0.5f) * 0.04f)).coerceIn(0f, 1f)) * 255f + 0.5f).toInt()
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val a = DevelopAnalysis.of(px, w, h)
        for (x in listOf(w / 2, 3 * w / 4, w - 8)) {
            val e = a.evidenceAt((x + 0.5f) / w, 0.5f)
            assertTrue("grain on the wall at x $x reads as evidence of haze: $e", e < 0.05f)
        }
    }
}
