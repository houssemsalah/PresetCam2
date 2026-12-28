package com.presetcam.domain.develop

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Texture lifts fine structure (fabric, weave, bark, pores) without turning sensor noise into
 * grain. Dec 25 review: on his 12 MP photos Texture +100 doubled the pixel-level noise in the
 * shadows, because it boosted everything finer than its blur, noise included. Measured on the CPU
 * reference at a 12 MP photo's scale; the emulator's DevelopGpuCheckTest compares the GPU to it.
 */
class TextureNoiseTest {

    private val w = 320
    private val h = 320

    private fun box(src: FloatArray, r: Int): FloatArray {
        if (r == 0) return src.copyOf()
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

    private fun rmsNormalised(v: FloatArray): FloatArray {
        val rms = sqrt(v.map { it * it }.average()).toFloat()
        return FloatArray(v.size) { v[it] / rms }
    }

    /** Mid grey with 8 levels RMS of 2 to 12 px structure and 4 levels RMS of pixel noise. */
    private fun photo(): IntArray {
        val a = Random(3)
        val raw = FloatArray(w * h) { a.nextFloat() - 0.5f }
        val structure = rmsNormalised(box(raw, 1).let { f -> val c = box(raw, 6); FloatArray(f.size) { f[it] - c[it] } })
        val b = Random(4)
        val noise = rmsNormalised(FloatArray(w * h) { b.nextFloat() - 0.5f })
        return IntArray(w * h) { i ->
            val v = (110f + 8f * structure[i] + 4f * noise[i] + 0.5f).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
    }

    private fun develop(px: IntArray, texture: Float): FloatArray {
        val out = IntArray(px.size)
        val s = DevelopSettings.DEFAULT.with(DevelopParam.TEXTURE, texture)
        DevelopCpu.develop(px, w, h, 0, 0, DevelopUniforms(s, DevelopFrame(1f, 4080f, 3060f)), DevelopAnalysis.of(px, w, h), out)
        return FloatArray(out.size) { ((out[it] shr 8) and 0xFF).toFloat() }
    }

    /** RMS of the band between box blurs of radius [fine] and [coarse], away from the borders. */
    private fun band(g: FloatArray, fine: Int, coarse: Int): Float {
        val a = box(g, fine)
        val b = box(g, coarse)
        var sum = 0.0
        var n = 0
        for (y in 16 until h - 16) for (x in 16 until w - 16) {
            val d = a[y * w + x] - b[y * w + x]
            sum += d * d
            n++
        }
        return sqrt(sum / n).toFloat()
    }

    @Test
    fun plusHundredLiftsStructureMoreThanNoise() {
        val px = photo()
        val plain = develop(px, 0f)
        val lifted = develop(px, 100f)
        val structure = band(lifted, 1, 6) / band(plain, 1, 6)
        val noise = band(lifted, 0, 1) / band(plain, 0, 1)
        assertTrue("Texture +100 lifts 2 to 12 px structure only ${"%.2f".format(structure)}x (need 1.4x)", structure > 1.4f)
        assertTrue("Texture +100 lifts pixel noise ${"%.2f".format(noise)}x (keep it under 1.25x)", noise < 1.25f)
        assertTrue("Texture +100 should lift structure well ahead of noise ($structure vs $noise)", structure > noise + 0.3f)
    }

    @Test
    fun minusHundredSmoothsStructure() {
        val px = photo()
        val ratio = band(develop(px, -100f), 1, 6) / band(develop(px, 0f), 1, 6)
        assertTrue("Texture -100 keeps ${"%.2f".format(ratio)} of the structure (need under 0.85)", ratio < 0.85f)
    }

    @Test
    fun fiftyIsBetweenZeroAndHundred() {
        val px = photo()
        val zero = band(develop(px, 0f), 1, 6)
        val half = band(develop(px, 50f), 1, 6)
        val full = band(develop(px, 100f), 1, 6)
        assertTrue("Texture 0 < 50 < 100 ($zero, $half, $full)", zero < half && half < full)
    }
}
