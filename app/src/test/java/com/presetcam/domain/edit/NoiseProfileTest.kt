package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.sqrt

class NoiseProfileTest {
    private fun image(s: Int, f: (Int, Int) -> Float): RgbImage {
        val v = FloatArray(s * s) { f(it % s, it / s) }
        return RgbImage(Plane(s, s, v.copyOf()), Plane(s, s, v.copyOf()), Plane(s, s, v))
    }

    @Test
    fun measuresWhiteNoiseAtEveryBrightness() {
        val rnd = Random(3)
        for (levels in floatArrayOf(1f, 3f, 8f)) {
            val img = image(512) { x, _ -> 0.1f + 0.8f * x / 512f + (rnd.nextGaussian() * levels / 255).toFloat() }
            val p = NoiseProfile.of(img)
            for (bin in 1..6) {
                val got = p.values()[bin] * 255
                assertEquals("noise $levels, band $bin read $got", levels, got, levels * 0.12f)
            }
        }
    }

    @Test
    fun followsNoiseThatChangesWithBrightness() {
        val rnd = Random(4)
        // Shot-noise shape: deviation grows with signal, as a phone sensor's does before the tone curve.
        val img = image(512) { x, _ -> val v = 0.1f + 0.8f * x / 512f; v + (rnd.nextGaussian() * 4.0 * sqrt(v) / 255).toFloat() }
        val p = NoiseProfile.of(img)
        val dark = p.at(0.2f) * 255
        val bright = p.at(0.8f) * 255
        assertEquals(4f * sqrt(0.2f), dark, 0.3f)
        assertEquals(4f * sqrt(0.8f), bright, 0.45f)
    }

    @Test
    fun doesNotReadTextureAsNoise() {
        // A clean image with strong texture in three quarters of it and smooth areas in the rest.
        val img = image(512) { x, y ->
            val base = 0.1f + 0.8f * x / 512f
            if ((x / 128 + y / 128) % 4 == 0) base else base + 0.04f * kotlin.math.sin(x * 0.9f) * kotlin.math.cos(y * 1.3f)
        }
        val p = NoiseProfile.of(img)
        for (bin in 1..6) assertTrue("band $bin read ${p.values()[bin] * 255} levels of noise", p.values()[bin] * 255 <= 0.6f)
    }

    @Test
    fun coarseLevelsFollowBlotchyNoise() {
        // Digital zoom: noise drawn on a half-size grid and upscaled has most of its energy at level 1.
        val rnd = Random(9)
        val small = FloatArray(258 * 258) { rnd.nextGaussian().toFloat() }
        val img = image(512) { x, y -> 0.5f + small[(y / 2 + 1) * 258 + x / 2 + 1] * 4f / 255 }
        val p = NoiseProfile.of(img)
        val ratio = p.levelValues(1)[4] / p.levelValues(0)[4]
        assertTrue("level 1 over level 0 = $ratio; white noise gives ${Wavelet.whiteGain(1) / Wavelet.whiteGain(0)}", ratio > 0.6f)
    }
}
