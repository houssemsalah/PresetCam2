package com.presetcam.domain.quality

import kotlin.math.pow

/**
 * Develops a photo that was taken darker to keep its highlights (IQ11: Portrait's highlight
 * priority lowers exposure by up to ⅔ EV while a white wall behind the face clips).
 *
 * In linear light, shadows and middle tones get back the full gain the bias took away, so a face
 * comes out as bright as it would have; above [KNEE_OUT] (linear 0.5, about level 188) a rational
 * shoulder eases the rest into the top of the range, with the same slope where they meet and 1.0
 * still at 1.0. What used to clip now lands in the top levels with its gradation: with −⅔ EV, light
 * at 1.2× the old clipping point comes out near 243 and 1.5× near 253, while a white top that was at
 * 237 comes out near 225. A tone curve only, so the phone's depth blur, face rendering and colour
 * stay as it made them; it runs per channel, so near-white colours fade toward white as on film.
 */
object ExposureRestore {
    /** Output (linear) where the shoulder starts. */
    const val KNEE_OUT: Float = 0.5f

    private val cache = HashMap<Int, FloatArray>()

    /** Linear gain that undoes a bias of [thirds] (0 or negative) thirds of a stop. */
    fun gain(thirds: Int): Float = 2f.pow(-thirds / 3f)

    /** Maps linear [x] (0..1) of a photo taken [thirds] darker. */
    fun linear(x: Float, thirds: Int): Float {
        if (thirds >= 0) return x
        val g = gain(thirds)
        val kneeIn = KNEE_OUT / g
        if (x <= kneeIn) return x * g
        val u = ((x - kneeIn) / (1f - kneeIn)).coerceIn(0f, 1f)
        // Slope g at the knee: (1 - KNEE_OUT) * a / (1 - kneeIn) = g.
        val a = g * (1f - kneeIn) / (1f - KNEE_OUT)
        return KNEE_OUT + (1f - KNEE_OUT) * (a * u) / (1f + (a - 1f) * u)
    }

    /** 256-entry curve on sRGB-encoded 8-bit values (outputs 0..255, unrounded), for [thirds]. */
    fun lut(thirds: Int): FloatArray = synchronized(cache) {
        cache.getOrPut(thirds) {
            FloatArray(256) { v -> encode(linear(decode(v / 255f), thirds)) * 255f }
        }
    }

    private fun decode(v: Float): Float = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

    private fun encode(v: Float): Float = if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1f / 2.4f) - 0.055f
}
