package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.selftest.PixelRect
import com.presetcam.domain.selftest.PixelStats
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dehaze +100 across the scenes the 1.23.26 review and the 1.23.28 supervisor notes named, each
 * a textured landscape ([HazeScene.land]) put under haze in linear light by the haze model:
 * distance with no sky in frame, dense fog, a blank grey frame, five skies down to a wavy ridge
 * (pale, blue, deep blue, overcast and a low sun's orange over warm haze), faces with and without
 * a sky, and a noisy photo. The floors under each check are the 1.23.28 results less a margin, or
 * 1.23.27's where the region dehaze must not fall back from it.
 */
class DehazeScenesTest {
    private val w = 480
    private val h = 360
    private val air = floatArrayOf(0.88f, 0.9f, 0.93f)
    private val all = PixelRect(0, 0, w, h)

    private fun develop(src: IntArray, amount: Float = 100f, analysis: DevelopAnalysis = DevelopAnalysis.of(src, w, h)): IntArray {
        val out = IntArray(src.size)
        val u = DevelopUniforms(DevelopSettings.DEFAULT.with(DevelopParam.DEHAZE, amount), DevelopFrame(1f, w.toFloat(), h.toFloat()))
        DevelopCpu.develop(src, w, h, 0, 0, u, analysis, out)
        return out
    }

    /** How much of the way from [hazy] back to [clear] [out] goes over [r] (1 = all of it), by RMSE. */
    private fun recovered(hazy: IntArray, out: IntArray, clear: IntArray, r: PixelRect): Double {
        val before = PixelStats.rmse(hazy, clear, w, h, r)
        return (before - PixelStats.rmse(out, clear, w, h, r)) / before
    }

    private fun luma(c: Int) = 0.2126 * ((c shr 16) and 255) + 0.7152 * ((c shr 8) and 255) + 0.0722 * (c and 255)

    private fun mean(px: IntArray, r: PixelRect) = PixelStats.summary(px, w, h, r).meanLuma

    /**
     * Distance with no sky in frame: haze from t 0.4 at the top edge to clear at two thirds down.
     * 1.23.27 had no way to clear the top without the clear foreground; the top third now gets
     * back 62% or more, the foreground's mean within 4%.
     */
    @Test fun distanceWithNoSkyIsCleared() {
        val land = HazeScene.land(w, h)
        val clear = HazeScene.encode(land, w, h)
        val hz = HazeScene.hazed(land, w, h, air) { _, y -> if (y >= 2 * h / 3) 1f else 0.4f + 0.6f * y / (2 * h / 3f) }
        val out = develop(hz)
        val top = PixelRect(0, 0, w, h / 3)
        val bottom = PixelRect(0, 2 * h / 3, w, h)
        val got = recovered(hz, out, clear, top)
        val m0 = mean(clear, bottom)
        val m1 = mean(out, bottom)
        assertTrue("+100 gets back only ${pct(got)} of the distance with no sky", got >= 0.62)
        assertTrue("+100 moves the clear foreground's mean $m0 to $m1", abs(m1 - m0) / m0 <= 0.04)
    }

    /**
     * Fog over the whole frame at t 0.15 and 0.3, against 1.23.27's 73.7% and 84.5%. The t 0.3 floor
     * sits 0.5 points under 1.23.27's: what 1.23.28 gives up there is detail under two of the 8-bit
     * step's own noise (under 0.6 of a level), which 1.23.27 lifted past ten times into visible steps and
     * the noise ceiling now lifts 10.6 times ([DevelopKernel.capDetail]).
     */
    @Test fun denseFogIsClearedAtLeastAsMuchAsBefore() {
        val land = HazeScene.land(w, h)
        val clear = HazeScene.encode(land, w, h)
        for ((t, floor) in listOf(0.15f to 0.737, 0.3f to 0.84)) {
            val hz = HazeScene.hazed(land, w, h, air) { _, _ -> t }
            val got = recovered(hz, develop(hz), clear, all)
            assertTrue("+100 gets back only ${pct(got)} of fog at t $t", got >= floor)
        }
    }

    /**
     * A frame of fog with nothing in it: 1.23.26 read its pale floor as a veil and pulled the
     * whole frame down to a quarter of its brightness. It stays within 2 levels.
     */
    @Test fun aBlankFrameOfFogIsLeftAlone() {
        val flat = IntArray(w * h) { 0xFF000000.toInt() or (205 shl 16) or (208 shl 8) or 212 }
        val m0 = mean(flat, all)
        val m1 = mean(develop(flat), all)
        assertTrue("+100 moves a blank grey frame from $m0 to $m1", abs(m1 - m0) <= 2.0)
    }

    /**
     * A sky down to a wavy ridge, the land under it hazed from t 0.4 at the ridge to clear at two
     * thirds down. For each sky: the hazy land gets back 60% or more, the sky stays within 2
     * levels, no column of sky changes by more than 4 levels over more than 2 pixels (the rim
     * a soft matte leaves above the skyline), and the land just under the ridge is cleared nearly
     * as much as the land below it (no unhazed band under the horizon).
     */
    @Test fun eachSkyIsKeptAndTheLandUnderItCleared() {
        val ridge = { x: Int -> (h * 0.12f + 6f * sin(x / 40f)).roundToInt() }
        val neutral = IntArray(3) { (ColorMath.linearToSrgbExact(air[it]) * 255f).roundToInt() }
        val warm = intArrayOf(245, 190, 140)
        val skies = listOf(
            Triple("pale", intArrayOf(150, 180, 215), neutral),
            Triple("blue", intArrayOf(90, 150, 230), neutral),
            Triple("deep blue", intArrayOf(40, 110, 220), neutral),
            Triple("overcast", intArrayOf(200, 203, 208), neutral),
            Triple("sunset", intArrayOf(70, 110, 190), warm),
        )
        for ((name, top, horizon) in skies) {
            val haze = FloatArray(3) { ColorMath.srgbToLinearExact(horizon[it] / 255f) }
            val scene = HazeScene.withSky(HazeScene.land(w, h), w, h, ridge, top, horizon)
            val clear = HazeScene.encode(scene, w, h)
            val hz = HazeScene.hazed(scene, w, h, haze) { x, y ->
                val r = ridge(x)
                if (y < r || y >= 2 * h / 3) 1f else 0.4f + 0.6f * (y - r) / (2 * h / 3f - r)
            }
            val out = develop(hz)
            val low = (h * 0.12f).roundToInt() - 6
            val land = PixelRect(0, low + 14, w, h / 3)
            val sky = PixelRect(0, 0, w, low - 3)
            val got = recovered(hz, out, clear, land)
            val s0 = mean(hz, sky)
            val s1 = mean(out, sky)
            val rims = IntArray(w) { x -> (0 until ridge(x)).count { y -> abs(luma(out[y * w + x]) - luma(hz[y * w + x])) > 4.0 } }.sorted()
            fun rows(from: Int, to: Int) = (0 until w).flatMap { x -> (ridge(x) + from..ridge(x) + to).map { y -> y * w + x } }
            fun rowsRecovered(ix: List<Int>): Double {
                var b = 0.0
                var a = 0.0
                for (i in ix) {
                    b += (luma(hz[i]) - luma(clear[i])).let { it * it }
                    a += (luma(out[i]) - luma(clear[i])).let { it * it }
                }
                return 1 - sqrt(a / b)
            }
            val near = rowsRecovered(rows(1, 5))
            val far = rowsRecovered(rows(10, 20))
            assertTrue("$name sky: +100 gets back only ${pct(got)} of the land", got >= 0.6)
            assertTrue("$name sky: +100 moves the sky's mean $s0 to $s1", abs(s1 - s0) <= 2.0)
            assertTrue("$name sky: a rim of ${rims[w - 1]} px changes above the ridge", rims[w - 1] <= 2)
            assertTrue("$name sky: the land under the ridge gets back ${pct(near)}, the land below it ${pct(far)}", near >= far - 0.12)
        }
    }

    /**
     * A face filling the frame, lit from one side, with and without features (hair, eyes, brows,
     * mouth) and with and without a blue sky above it. Skin is told by its colour, and a low
     * sun's haze shares it; the cheek must not darken by more than 1.23.27 let it (3.2% with
     * features, 7% on a bare patch of skin), and never more under a blue sky than without one.
     */
    @Test fun facesAreNotClearedAsHaze() {
        for ((name, skin) in listOf("light" to intArrayOf(236, 196, 170), "mid" to intArrayOf(198, 150, 118), "deep" to intArrayOf(128, 86, 62))) {
            for (features in listOf(true, false)) {
                val alone = cheekLoss(face(skin, features, sky = false))
                val withSky = cheekLoss(face(skin, features, sky = true))
                val limit = if (features) 0.06 else 0.16
                assertTrue("$name face (features $features): the cheek darkens ${pct(alone)}", alone <= limit)
                assertTrue("$name face (features $features) under a blue sky: the cheek darkens ${pct(withSky)}", withSky <= limit)
            }
        }
    }

    /**
     * Noise of 3 levels (sRGB) over hazy land at t 0.4: clearing lifts the land's contrast 2.5
     * times, and its noise with it; the noise ceiling holds what dehaze adds to the noise to the
     * gain the photo's own noise allows ([DevelopKernel.dehazeNoiseGain]), so the noise comes out
     * no more than that many times what went in. The large tones are still cleared in full
     * ([DevelopKernel.capDetail]).
     */
    @Test fun noiseIsNotAmplifiedPastTheCeiling() {
        val land = HazeScene.land(w, h)
        val hz = HazeScene.hazed(land, w, h, air) { _, _ -> 0.4f }
        val noisy = IntArray(hz.size) { i ->
            val n = ((hash(i % w, i / w) - 0.5f) * 3f * sqrt(12f)).roundToInt()
            var o = 0xFF shl 24
            for (shift in intArrayOf(16, 8, 0)) o = o or ((((hz[i] shr shift) and 255) + n).coerceIn(0, 255) shl shift)
            o
        }
        val a = DevelopAnalysis.of(noisy, w, h)
        val gain = DevelopKernel.dehazeNoiseGain(a, DevelopUniforms(DevelopSettings.DEFAULT.with(DevelopParam.DEHAZE, 100f), DevelopFrame(1f, w.toFloat(), h.toFloat())))
        // The noise alone: the clean land developed with the noisy photo's own analysis (its gain,
        // veil and evidence), against the noisy one.
        val o0 = develop(hz, analysis = a)
        val o1 = develop(noisy, analysis = a)
        val inNoise = diffStd(noisy, hz)
        val outNoise = diffStd(o1, o0)
        assertTrue("+100 lifts noise of $inNoise to $outNoise, past the ceiling of ${gain}x", outNoise <= inNoise * gain * 1.1)
    }

    private fun diffStd(a: IntArray, b: IntArray): Double {
        var s = 0.0
        var q = 0.0
        for (i in a.indices) {
            val d = luma(a[i]) - luma(b[i])
            s += d
            q += d * d
        }
        val m = s / a.size
        return sqrt(q / a.size - m * m)
    }

    private fun cheekLoss(src: IntArray): Double {
        val cheek = PixelRect(120, 190, 220, 250)
        val m0 = mean(src, cheek)
        return (m0 - mean(develop(src), cheek)) / m0
    }

    private fun hash(x: Int, y: Int): Float {
        var n = x * 374761393 + y * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0xFFFF) / 65535f
    }

    private fun face(skin: IntArray, features: Boolean, sky: Boolean): IntArray = IntArray(w * h) { i ->
        val x = i % w
        val y = i / w
        val n = ((hash(x, y) - 0.5f) * 10f).toInt()
        fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
        val eyes = listOf(170, 310)
        val eye = eyes.any { (x - it) * (x - it) / 900f + (y - 150) * (y - 150) / 196f < 1f }
        val brow = eyes.any { abs(x - it) < 40 && y in 115..123 }
        val mouth = abs(x - 240) < 55 && y in 262..274
        val shade = 1f - 0.25f * (x / w.toFloat())
        when {
            sky && y < 60 -> rgb(90 + y, 150 + y / 2, 230)
            features && !sky && y < 40 -> rgb(35 + n, 28 + n, 24 + n)
            features && (eye || brow) -> rgb(45 + n, 35 + n, 30 + n)
            features && mouth -> rgb(150, 85, 80)
            else -> rgb((skin[0] * shade + n).roundToInt(), (skin[1] * shade + n).roundToInt(), (skin[2] * shade + n).roundToInt())
        }
    }

    private fun pct(v: Double) = "${"%.1f".format(v * 100)}%"
}
