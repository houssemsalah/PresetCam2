package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Clarity must lift local contrast on plain texture (bark, fabric, skin pores at a distance), not
 * only on soft ripples. Dec 25 phone run: +100 added 3% local contrast on the sample photos,
 * because the halo guard read texture as edges (DEV-073 87 to 90). Measured on the CPU
 * reference, which the GPU shader mirrors (the emulator's DevelopGpuCheckTest compares the two).
 */
class ClarityTextureTest {

    private val w = 512
    private val h = 512

    /** Band-limited noise around mid grey, [AMP] stops RMS: texture at 8 to 20 px. */
    private fun texture(): IntArray {
        val rnd = Random(11)
        val noise = FloatArray(w * h) { rnd.nextFloat() - 0.5f }
        val fine = box(noise, 3)
        val coarse = box(noise, 9)
        val band = FloatArray(w * h) { fine[it] - coarse[it] }
        val rms = sqrt(band.map { it * it }.average()).toFloat()
        return IntArray(w * h) { i ->
            val stops = AMP * band[i] / rms
            val v = (0.18f * Math.pow(2.0, stops.toDouble()).toFloat()).coerceIn(0f, 1f)
            val q = (ColorMath.linearToSrgbExact(v) * 255f + 0.5f).toInt()
            (0xFF shl 24) or (q shl 16) or (q shl 8) or q
        }
    }

    private fun box(src: FloatArray, r: Int): FloatArray {
        val tmp = FloatArray(src.size)
        val out = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            var n = 0
            for (k in maxOf(0, x - r)..minOf(w - 1, x + r)) { s += src[y * w + k]; n++ }
            tmp[y * w + x] = s / n
        }
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            var n = 0
            for (k in maxOf(0, y - r)..minOf(h - 1, y + r)) { s += tmp[k * w + x]; n++ }
            out[y * w + x] = s / n
        }
        return out
    }

    private fun develop(px: IntArray, s: DevelopSettings): IntArray {
        val out = IntArray(px.size)
        DevelopCpu.develop(px, w, h, 0, 0, DevelopUniforms(s, DevelopFrame(1f, w.toFloat(), h.toFloat())), DevelopAnalysis.of(px, w, h), out)
        return out
    }

    /** RMS of the 5 to 49 px band of the green channel, in 8-bit levels, away from the borders. */
    private fun midBand(px: IntArray): Float {
        val g = FloatArray(px.size) { ((px[it] shr 8) and 0xFF).toFloat() }
        val a = box(g, 2)
        val b = box(g, 24)
        var sum = 0.0
        var n = 0
        for (y in 32 until h - 32) for (x in 32 until w - 32) {
            val d = a[y * w + x] - b[y * w + x]
            sum += d * d
            n++
        }
        return sqrt(sum / n).toFloat()
    }

    @Test
    fun plusHundredLiftsTextureContrastByAQuarterOrMore() {
        val px = texture()
        val plain = midBand(develop(px, DevelopSettings.DEFAULT))
        val punchy = midBand(develop(px, DevelopSettings.DEFAULT.with(DevelopParam.CLARITY, 100f)))
        assertTrue("Clarity +100 lifts texture contrast only ${"%.0f".format((punchy / plain - 1f) * 100)}% (need 25%)", punchy > plain * 1.25f)
    }

    @Test
    fun minusHundredSoftensTexture() {
        val px = texture()
        val plain = midBand(develop(px, DevelopSettings.DEFAULT))
        val soft = midBand(develop(px, DevelopSettings.DEFAULT.with(DevelopParam.CLARITY, -100f)))
        assertTrue("Clarity -100 softens texture only ${"%.0f".format((1f - soft / plain) * 100)}% (need 8%)", soft < plain * 0.92f)
    }

    @Test
    fun halfwayIsAboutHalfTheEffect() {
        val px = texture()
        val plain = midBand(develop(px, DevelopSettings.DEFAULT))
        val half = midBand(develop(px, DevelopSettings.DEFAULT.with(DevelopParam.CLARITY, 50f))) / plain - 1f
        val full = midBand(develop(px, DevelopSettings.DEFAULT.with(DevelopParam.CLARITY, 100f))) / plain - 1f
        assertTrue("Clarity +50 gives ${"%.0f".format(half * 100)}% against +100's ${"%.0f".format(full * 100)}%", half > full * 0.35f && half < full * 0.75f)
    }

    private companion object {
        /** Texture strength: at 0.6 the guide's slope is as high as on real photos (about 0.4), which is what defeated the old guard. */
        const val AMP = 0.6f
    }
}
