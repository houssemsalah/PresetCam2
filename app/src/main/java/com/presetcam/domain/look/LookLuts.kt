package com.presetcam.domain.look

import com.presetcam.domain.Look
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Baked LUTs of the built-in looks, made once per look on first use (a few milliseconds each)
 * and kept for the life of the app. Also the CPU twin of the shader's LUT stage, so tests can
 * measure exactly what the GPU will show.
 */
object LookLuts {
    const val SIZE: Int = LutBaker.SIZE

    /** Strength range of the per-look slider: 0 = off, 1 = the designed look, 1.5 = 150%. */
    const val MAX_STRENGTH: Float = 1.5f

    private val luts = ConcurrentHashMap<Look, FloatArray>()
    private val atlases = ConcurrentHashMap<Look, ByteArray>()
    private val neutralLuts = ConcurrentHashMap<Look, FloatArray>()
    private val neutralAtlases = ConcurrentHashMap<Look, ByteArray>()

    private val warmer: ExecutorService by lazy {
        Executors.newSingleThreadExecutor { r -> Thread(r, "look-luts").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
    }

    /**
     * Bakes [first] (its neutral-keeping bake too with [keepNeutrals]) and then every other look on
     * a background thread, so switching looks never waits for a bake on the GPU thread.
     */
    fun prewarm(first: Look?, keepNeutrals: Boolean = false) {
        if (keepNeutrals && first != null && has(first) && !neutralAtlases.containsKey(first)) warmer.execute { atlas(first, keepNeutrals = true) }
        val order = listOfNotNull(first) + Look.entries
        order.filter { has(it) && !atlases.containsKey(it) }.distinct().forEach { look -> warmer.execute { atlas(look) } }
    }

    /** True when [look] is graded by a LUT (every look but Original and Natural). */
    fun has(look: Look): Boolean = LookRecipes.of(look) != null

    /**
     * The baked LUT of [look], or null for Original and Natural. With [keepNeutrals] (a preset's
     * signature look) greys and whites keep their own colour; see [LutBaker.bake].
     */
    fun lut(look: Look, keepNeutrals: Boolean = false): FloatArray? {
        val recipe = LookRecipes.of(look) ?: return null
        return if (keepNeutrals) neutralLuts.getOrPut(look) { LutBaker.bake(recipe, SIZE, keepNeutrals = true) }
        else luts.getOrPut(look) { LutBaker.bake(recipe, SIZE) }
    }

    /** The GPU image of [look]'s LUT (see [LutBaker.atlas]), or null for Original and Natural. */
    fun atlas(look: Look, keepNeutrals: Boolean = false): ByteArray? {
        val lut = lut(look, keepNeutrals) ?: return null
        return (if (keepNeutrals) neutralAtlases else atlases).getOrPut(look) { LutBaker.atlas(lut, SIZE, skin) }
    }

    private val skin: FloatArray by lazy { LutBaker.skinGrid(SIZE) }

    /**
     * How much a display colour is skin, 0..1, exactly as the shader reads it (the atlas's
     * alpha). Above 100% strength skin gets no more than the designed look, so pushing a look
     * never pushes faces further.
     */
    fun skinMask(r: Float, g: Float, b: Float): Float = LutBaker.sampleScalar(skin, SIZE, r, g, b)

    /** Strength applied to a pixel: [strength] elsewhere, at most 1 on skin. */
    fun effectiveStrength(strength: Float, r: Float, g: Float, b: Float): Float {
        val s = strength.coerceIn(0f, MAX_STRENGTH)
        val w = skinMask(r, g, b)
        return s + (minOf(s, 1f) - s) * w
    }

    /** CPU twin of the shader's LUT stage for one display colour; [out] gets the result, clamped to 0..1 like the shader. */
    fun grade(look: Look, strength: Float, r: Float, g: Float, b: Float, out: FloatArray, keepNeutrals: Boolean = false) {
        val lut = lut(look, keepNeutrals)
        if (lut == null || strength <= 0f) {
            out[0] = r
            out[1] = g
            out[2] = b
            return
        }
        LutBaker.sample(lut, SIZE, r, g, b, out)
        val k = effectiveStrength(strength, r, g, b)
        out[0] = (r + k * (out[0] - r)).coerceIn(0f, 1f)
        out[1] = (g + k * (out[1] - g)).coerceIn(0f, 1f)
        out[2] = (b + k * (out[2] - b)).coerceIn(0f, 1f)
    }
}
