package com.presetcam.domain.ai

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class NoiseEstimateTest {
    private fun patch(sigma: Float, seed: Long, texture: Boolean = false, size: Int = 128): RgbImage {
        val rnd = Random(seed)
        fun plane(base: Float) = Plane(size, size, FloatArray(size * size) { i ->
            val x = i % size
            val y = i / size
            val gradient = base + 0.3f * x / size + 0.1f * y / size
            val edge = if (texture && (x / 16 + y / 16) % 2 == 0) 0.3f else 0f
            (gradient + edge + rnd.nextGaussian().toFloat() * sigma).coerceIn(0f, 1f)
        })
        return RgbImage(plane(0.3f), plane(0.32f), plane(0.28f))
    }

    @Test
    fun measuresKnownGrain() {
        for (sigma in listOf(0.005f, 0.01f, 0.02f, 0.04f)) {
            val r = NoiseEstimate.of((0 until 5).map { patch(sigma, it.toLong()) })
            assertEquals("sigma $sigma read ${r.luma}", sigma, r.luma, sigma * 0.2f)
        }
    }

    @Test
    fun edgesAndGradientsAreNotNoise() {
        val r = NoiseEstimate.of((0 until 5).map { patch(0.004f, it.toLong(), texture = true) })
        assertEquals(0.004f, r.luma, 0.0015f)
        assertEquals(NoiseLevel.CLEAN, r.level)
    }

    @Test
    fun strengthFollowsNoise() {
        val clean = NoiseEstimate.of(listOf(patch(0.002f, 1)))
        val night = NoiseEstimate.of(listOf(patch(0.04f, 2)))
        assertEquals(NoiseLevel.CLEAN, clean.level)
        assertEquals(NoiseLevel.HIGH, night.level)
        assertTrue(clean.suggestedDenoise < 45)
        assertEquals(100, night.suggestedDenoise)
    }
}
