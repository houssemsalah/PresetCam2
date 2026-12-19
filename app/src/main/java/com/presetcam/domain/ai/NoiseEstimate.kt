package com.presetcam.domain.ai

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** How noisy a photo looks at full size. */
enum class NoiseLevel(val label: String) {
    CLEAN("Clean"),
    LOW("A little noise"),
    MEDIUM("Visible noise"),
    HIGH("Heavy noise"),
}

/**
 * Measured noise of a photo, as standard deviations in 0..1 sRGB units: [luma] is grain in
 * brightness, [chroma] is coloured speckle.
 */
data class NoiseReading(val luma: Float, val chroma: Float, val samples: Int) {
    val level: NoiseLevel
        get() {
            val n = maxOf(luma, chroma * CHROMA_WEIGHT)
            return when {
                n < CLEAN_BELOW -> NoiseLevel.CLEAN
                n < LOW_BELOW -> NoiseLevel.LOW
                n < MEDIUM_BELOW -> NoiseLevel.MEDIUM
                else -> NoiseLevel.HIGH
            }
        }

    /**
     * The AI denoise strength that removes this much noise without wiping fine texture: gentle on
     * a clean photo (a phone's own processing already denoised it), full on a night shot.
     */
    val suggestedDenoise: Int
        get() {
            val n = maxOf(luma, chroma * CHROMA_WEIGHT)
            val t = ((n - CLEAN_BELOW) / (HIGH_AT - CLEAN_BELOW)).coerceIn(0f, 1f)
            return (MIN_STRENGTH + t * (MAX_STRENGTH - MIN_STRENGTH)).roundToInt()
        }

    /** One plain line for the editor. */
    val summary: String
        get() = when (level) {
            NoiseLevel.CLEAN -> "This photo is already clean, so AI denoise is set gently to $suggestedDenoise"
            else -> "${level.label} measured, so AI denoise is set to $suggestedDenoise"
        }

    companion object {
        const val CLEAN_BELOW: Float = 0.006f
        const val LOW_BELOW: Float = 0.012f
        const val MEDIUM_BELOW: Float = 0.025f
        const val HIGH_AT: Float = 0.035f
        const val CHROMA_WEIGHT: Float = 0.7f
        const val MIN_STRENGTH: Int = 35
        const val MAX_STRENGTH: Int = 100
    }
}

/**
 * Estimates noise from full-resolution patches with Immerkær's method: a 3×3 operator that
 * cancels smooth gradients and keeps noise, averaged as an absolute value. Edges and texture would
 * read as noise too, so only the flattest half of each patch counts.
 */
object NoiseEstimate {
    fun of(patches: List<RgbImage>): NoiseReading {
        val lumaValues = mutableListOf<Float>()
        val chromaValues = mutableListOf<Float>()
        patches.forEach { p ->
            if (p.width < 8 || p.height < 8) return@forEach
            val y = Plane(p.width, p.height, FloatArray(p.width * p.height) { i -> 0.299f * p.r.values[i] + 0.587f * p.g.values[i] + 0.114f * p.b.values[i] })
            val cb = Plane(p.width, p.height, FloatArray(p.width * p.height) { i -> 0.5f * (p.b.values[i] - y.values[i]) })
            val cr = Plane(p.width, p.height, FloatArray(p.width * p.height) { i -> 0.5f * (p.r.values[i] - y.values[i]) })
            val flat = flatMask(y)
            sigma(y, flat)?.let { lumaValues += it }
            val c1 = sigma(cb, flat)
            val c2 = sigma(cr, flat)
            if (c1 != null && c2 != null) chromaValues += sqrt((c1 * c1 + c2 * c2) / 2f) * 2f
        }
        return NoiseReading(median(lumaValues), median(chromaValues), lumaValues.size)
    }

    /** Pixels whose local gradient is in the lower half of the patch: flat areas. */
    internal fun flatMask(p: Plane): BooleanArray {
        val w = p.width
        val g = FloatArray(p.size)
        for (y in 1 until p.height - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            g[i] = abs(p.values[i + 1] - p.values[i - 1]) + abs(p.values[i + w] - p.values[i - w])
        }
        val inner = (1 until p.height - 1).flatMap { y -> (1 until w - 1).map { x -> g[y * w + x] } }.sorted()
        val cut = inner[inner.size / 2]
        return BooleanArray(p.size) { i ->
            val x = i % w
            val y = i / w
            x in 1 until w - 1 && y in 1 until p.height - 1 && g[i] <= cut
        }
    }

    /** Immerkær's noise standard deviation over the [where] pixels, or null with too few of them. */
    internal fun sigma(p: Plane, where: BooleanArray): Float? {
        val w = p.width
        var sum = 0.0
        var n = 0
        for (y in 1 until p.height - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            if (!where[i]) continue
            val v = p.values
            val conv = v[i - w - 1] - 2 * v[i - w] + v[i - w + 1] -
                2 * v[i - 1] + 4 * v[i] - 2 * v[i + 1] +
                v[i + w - 1] - 2 * v[i + w] + v[i + w + 1]
            sum += abs(conv)
            n++
        }
        if (n < MIN_PIXELS) return null
        return (sqrt(PI / 2.0) * sum / (6.0 * n) * FLAT_BIAS).toFloat()
    }

    private fun median(v: List<Float>): Float = if (v.isEmpty()) 0f else v.sorted()[v.size / 2]

    private const val MIN_PIXELS = 200

    /** Keeping only the flattest pixels also keeps the calmer noise samples; this undoes it (measured on synthetic grain). */
    private const val FLAT_BIAS = 1.49
}
