package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.image.Plane
import com.presetcam.domain.selftest.PixelRect
import com.presetcam.domain.selftest.PixelStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Dehaze +100 with the skin model's mask (1.23.28 supervisor review, ledger D2): a person in
 * front of hazy distance, with fair, mid and deep skin. On the mask, Dehaze may move OKLab
 * lightness by at most 5% and hue by at most 2 degrees, the mask's soft edge shows no step, and
 * the haze behind the person is cleared as much as without the mask.
 */
class DehazeSkinGuardTest {
    private val w = 480
    private val h = 360
    private val air = floatArrayOf(0.88f, 0.9f, 0.93f)
    private val skins = listOf("fair" to intArrayOf(236, 196, 170), "mid" to intArrayOf(198, 150, 118), "deep" to intArrayOf(128, 86, 62))

    /** The person: a head and shoulders, centre (240, 230). */
    private fun inside(x: Float, y: Float): Float {
        val head = ((x - 240f) / 95f).let { it * it } + ((y - 170f) / 120f).let { it * it }
        val body = abs(x - 240f) / 170f + max(0f, 270f - y) / 30f
        return minOf(head, body)
    }

    private fun scene(skin: IntArray): IntArray {
        val land = HazeScene.land(w, h)
        val bg = HazeScene.hazed(land, w, h, air) { _, _ -> 0.45f }
        return IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (inside(x + 0.5f, y + 0.5f) >= 1f) return@IntArray bg[i]
            val n = ((hash(x, y) - 0.5f) * 8f)
            val shade = 1f - 0.22f * (x / w.toFloat())
            var o = 0xFF shl 24
            for ((k, shift) in intArrayOf(16, 8, 0).withIndex()) o = o or ((skin[k] * shade + n).roundToInt().coerceIn(0, 255) shl shift)
            o
        }
    }

    /** The mask at the analysis' own size: 1 on the person, feathered over about 12 pixels. */
    private fun mask(): Plane = mask(1.06f, 0.12f)

    /** A mask ending at [reach] of the person's size with a feather [soft] wide. */
    private fun mask(reach: Float, soft: Float): Plane {
        val mw = 160
        val mh = 120
        return Plane(mw, mh, FloatArray(mw * mh) { i ->
            val x = (i % mw + 0.5f) * w / mw
            val y = (i / mw + 0.5f) * h / mh
            val d = inside(x, y)
            ((reach - d) / soft).coerceIn(0f, 1f)
        })
    }

    private fun develop(src: IntArray, a: DevelopAnalysis): IntArray {
        val out = IntArray(src.size)
        val u = DevelopUniforms(DevelopSettings.DEFAULT.with(DevelopParam.DEHAZE, 100f), DevelopFrame(1f, w.toFloat(), h.toFloat()))
        DevelopCpu.develop(src, w, h, 0, 0, u, a, out)
        return out
    }

    private fun lab(c: Int): FloatArray {
        val o = FloatArray(3)
        ColorMath.linearToOklab(
            ColorMath.toLinear(((c shr 16) and 255) / 255f),
            ColorMath.toLinear(((c shr 8) and 255) / 255f),
            ColorMath.toLinear((c and 255) / 255f), o,
        )
        return o
    }

    /**
     * Where the mask is full: the 99th-percentile lightness change of a pixel (share), and how far
     * the skin's hue turns (degrees), read off the mean OKLab a and b of the skin. A single pixel's
     * hue is not the measure: one level of 8-bit rounding alone turns fair skin's hue about 2
     * degrees, with or without Dehaze.
     */
    private fun skinChange(src: IntArray, out: IntArray, m: Plane): Pair<Double, Double> {
        val dl = ArrayList<Double>()
        val sum0 = DoubleArray(2)
        val sum1 = DoubleArray(2)
        for (y in 0 until h) for (x in 0 until w) {
            if (sampleMask(m, x, y) < 0.999f) continue
            val i = y * w + x
            val a = lab(src[i])
            val b = lab(out[i])
            dl += abs(b[0] - a[0]).toDouble() / a[0]
            sum0[0] += a[1]; sum0[1] += a[2]
            sum1[0] += b[1]; sum1[1] += b[2]
        }
        dl.sort()
        var d = atan2(sum1[1], sum1[0]) - atan2(sum0[1], sum0[0])
        if (d > PI) d -= 2 * PI
        if (d < -PI) d += 2 * PI
        return dl[(dl.size * 0.99).toInt()] to abs(d) * 180.0 / PI
    }

    private fun sampleMask(m: Plane, x: Int, y: Int): Float {
        val a = DevelopAnalysis.of(IntArray(4) { -1 }, 2, 2).withSkinGuard(m)
        return a.skinGuardAt((x + 0.5f) / w, (y + 0.5f) / h)
    }

    @Test fun skinHoldsItsLightnessAndHueAtPlus100() {
        val m = mask()
        for ((name, skin) in skins) {
            val src = scene(skin)
            val out = develop(src, DevelopAnalysis.of(src, w, h).withSkinGuard(m))
            val (l, hue) = skinChange(src, out, m)
            val (l0, hue0) = skinChange(src, develop(src, DevelopAnalysis.of(src, w, h)), m)
            println("GUARD $name L ${pct(l)} hue ${"%.2f".format(hue)} (no mask: L ${pct(l0)} hue ${"%.2f".format(hue0)})")
            assertTrue("$name skin: Dehaze +100 moves its lightness ${pct(l)}", l <= 0.05)
            assertTrue("$name skin: Dehaze +100 turns its hue ${"%.2f".format(hue)} degrees", hue <= 2.0)
        }
    }

    /** Without the mask the same scene shows what the guard is for (deep skin darkens, mid turns). */
    @Test fun withoutTheMaskSkinMovesMore() {
        val m = mask()
        val src = scene(skins[2].second)
        val (l, _) = skinChange(src, develop(src, DevelopAnalysis.of(src, w, h)), m)
        val (lg, _) = skinChange(src, develop(src, DevelopAnalysis.of(src, w, h).withSkinGuard(m)), m)
        assertTrue("deep skin: unguarded ${pct(l)}, guarded ${pct(lg)}", lg < l)
    }

    /**
     * A mask that ends on the face, so its whole feather lies on skin, feathered as the editor
     * feathers the model's mask (about 20 pixels here). The guard's own change (guarded less
     * unguarded), averaged over 7 by 7 pixels so the skin's noise drops out, may move at most
     * [STEP] levels from one pixel to the next: a ramp, not a seam. The same mask cut hard is the
     * check that the measure sees a seam.
     */
    @Test fun theMaskEdgeShowsNoStep() {
        for ((name, skin) in skins) {
            val src = scene(skin)
            val a = DevelopAnalysis.of(src, w, h)
            val free = develop(src, a)
            val soft = seam(develop(src, a.withSkinGuard(mask(0.75f, 0.35f))), free)
            val hard = seam(develop(src, a.withSkinGuard(mask(0.75f, 0.001f))), free)
            println("EDGE $name soft $soft hard $hard")
            assertTrue("$name skin: the feathered guard steps ${"%.2f".format(soft)} levels", soft <= STEP)
            assertTrue("$name skin: a hard-cut guard steps only ${"%.2f".format(hard)} levels", hard > soft)
        }
    }

    /** The largest step between neighbours of the 7x7 mean of ([a] − [b]), any channel. */
    private fun seam(a: IntArray, b: IntArray): Double {
        var worst = 0.0
        for (shift in intArrayOf(16, 8, 0)) {
            val d = DoubleArray(a.size) { i -> (((a[i] shr shift) and 255) - ((b[i] shr shift) and 255)).toDouble() }
            val m = boxMean(d, 3)
            for (y in 3 until h - 3) for (x in 4 until w - 3) worst = max(worst, abs(m[y * w + x] - m[y * w + x - 1]))
            for (y in 4 until h - 3) for (x in 3 until w - 3) worst = max(worst, abs(m[y * w + x] - m[(y - 1) * w + x]))
        }
        return worst
    }

    private fun boxMean(d: DoubleArray, r: Int): DoubleArray {
        val t = DoubleArray(d.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0.0
            var n = 0
            for (k in -r..r) { val xx = x + k; if (xx in 0 until w) { s += d[y * w + xx]; n++ } }
            t[y * w + x] = s / n
        }
        val o = DoubleArray(d.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0.0
            var n = 0
            for (k in -r..r) { val yy = y + k; if (yy in 0 until h) { s += t[yy * w + x]; n++ } }
            o[y * w + x] = s / n
        }
        return o
    }

    @Test fun theHazeBehindIsClearedAsWithoutTheMask() {
        val m = mask()
        val land = HazeScene.land(w, h)
        val clear = HazeScene.encode(land, w, h)
        for ((name, skin) in skins) {
            val src = scene(skin)
            val a = DevelopAnalysis.of(src, w, h)
            val guarded = develop(src, a.withSkinGuard(m))
            val free = develop(src, a)
            val sky = PixelRect(0, 0, w, 40)
            val got = rec(src, guarded, clear, sky)
            val ref = rec(src, free, clear, sky)
            assertEquals("$name: haze above the person cleared ${pct(got)}, without the mask ${pct(ref)}", ref, got, 0.005)
            var off = 0
            for (i in src.indices) if (sampleMask(m, i % w, i / w) == 0f && guarded[i] != free[i]) off++
            assertEquals("$name: $off pixels off the mask differ", 0, off)
        }
    }

    @Test fun noMaskIsTheSameAnalysis() {
        val src = scene(skins[1].second)
        val a = DevelopAnalysis.of(src, w, h)
        assertTrue(a.withSkinGuard(null) === a)
        assertTrue(develop(src, a).contentEquals(develop(src, a.withSkinGuard(null))))
    }

    private fun rec(hazy: IntArray, out: IntArray, clear: IntArray, r: PixelRect): Double {
        val before = PixelStats.rmse(hazy, clear, w, h, r)
        return (before - PixelStats.rmse(out, clear, w, h, r)) / before
    }

    private fun hash(x: Int, y: Int): Float {
        var n = x * 374761393 + y * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0xFFFF) / 65535f
    }

    private companion object {
        const val STEP = 1.0
    }

    private fun pct(v: Double) = "${"%.1f".format(v * 100)}%"
}
