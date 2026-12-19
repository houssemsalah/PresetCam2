package com.presetcam.domain.quality

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * What the skin balance does to one photo: skin whose colour sits near ([meanA], [meanB]) in
 * OKLab turns by [hueShiftDegrees] and has its colour amount scaled by [chromaScale].
 */
data class SkinCorrection(
    val meanL: Float,
    val meanA: Float,
    val meanB: Float,
    val hueShiftDegrees: Float,
    val chromaScale: Float,
) {
    val meanChroma: Float get() = hypot(meanA, meanB)
    val meanHue: Float get() = SkinToneBalance.hueOf(meanA, meanB)
}

/**
 * Natural skin tones at capture. Phone pipelines and auto white balance often push faces orange
 * (too much colour), red or magenta, or yellow-green under mixed light. Skin of every complexion
 * sits in a narrow band of hue: in OKLab about 42 to 68 degrees, from deep brown to very fair,
 * with a colour amount up to about 0.10 (measured on reference complexions, see the tests). Only
 * the brightness and the amount of colour differ between people.
 *
 * The balance measures the skin on the faces found in the photo (their cheeks, nose and
 * forehead; eyes, brows, lips and beard are filtered out by colour), and only when that skin is
 * outside the natural band does it pull it back: 75% of the way, at most [MAX_HUE_SHIFT] degrees
 * and [MIN_CHROMA_SCALE] of the colour. Every pixel near the measured skin colour moves with it,
 * smoothly by distance, so neck, ears, arms and hands stay the same colour as the face. Skin that
 * is already natural is left exactly as captured. Brightness never changes, so the face's shape
 * and light stay as they were.
 */
object SkinToneBalance {
    const val HUE_MIN: Float = 42f
    const val HUE_MAX: Float = 68f
    const val CHROMA_MAX: Float = 0.098f
    const val CHROMA_MIN: Float = 0.03f
    const val MAX_HUE_SHIFT: Float = 12f
    const val MIN_CHROMA_SCALE: Float = 0.82f
    const val MAX_CHROMA_SCALE: Float = 1.08f
    private const val PULL: Float = 0.75f
    private const val CHROMA_KEEP: Float = 0.35f

    /** How far (OKLab a, b) a colour may be from the measured skin and still move with it. */
    const val RADIUS: Float = 0.045f

    /** Smallest correction worth applying. */
    private const val MIN_HUE: Float = 1.5f
    private const val MIN_CHROMA: Float = 0.02f

    private const val SAMPLES_PER_FACE: Int = 3000
    private const val MIN_SAMPLES: Int = 80
    /** Samples further than this (OKLab a, b) from the first mean are left out of the second. */
    private const val TRIM_RADIUS: Float = 0.06f
    private const val CLIP_LEVEL: Int = 248

    /**
     * Measures the skin inside [faces] (photo pixel boxes) and returns the correction it needs,
     * or null when there is no usable skin or it is already natural.
     */
    fun measure(source: PixelRows, faces: List<Region>): SkinCorrection? {
        val samples = ArrayList<FloatArray>()
        val lab = FloatArray(3)
        val row = IntArray(source.width)
        for (face in faces) {
            // The middle half of the box in both directions: cheeks, nose, eyes and forehead
            // whichever way the photo is rotated, without hair or background.
            val x0 = (face.x0 + (face.x1 - face.x0) * 0.25f).toInt().coerceIn(0, source.width - 1)
            val x1 = (face.x0 + (face.x1 - face.x0) * 0.75f).toInt().coerceIn(x0 + 1, source.width)
            val y0 = (face.y0 + (face.y1 - face.y0) * 0.25f).toInt().coerceIn(0, source.height - 1)
            val y1 = (face.y0 + (face.y1 - face.y0) * 0.75f).toInt().coerceIn(y0 + 1, source.height)
            val area = (x1 - x0).toLong() * (y1 - y0)
            val step = maxOf(1, kotlin.math.sqrt(area.toDouble() / SAMPLES_PER_FACE).toInt())
            var y = y0
            while (y < y1) {
                source.read(y, 1, row)
                var x = x0
                while (x < x1) {
                    val p = row[x]
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    if (maxOf(r, g, b) < CLIP_LEVEL) {
                        FastOklab.fromArgb(p, lab)
                        if (isSkinLike(lab[0], lab[1], lab[2])) samples += floatArrayOf(lab[0], lab[1], lab[2])
                    }
                    x += step
                }
                y += step
            }
        }
        if (samples.size < MIN_SAMPLES) return null
        // Mean, then the mean again without samples far from it (lips, beard, shadowed creases).
        var mean = meanOf(samples, null)
        mean = meanOf(samples, mean).takeIf { it[3] >= MIN_SAMPLES } ?: mean
        return correctionFor(mean[0], mean[1], mean[2])
    }

    /** The correction for skin measured at OKLab ([lL], [a], [b]); null when it is natural. */
    fun correctionFor(lL: Float, a: Float, b: Float): SkinCorrection? {
        val hue = hueOf(a, b)
        val signed = if (hue > 180f) hue - 360f else hue
        val target = signed.coerceIn(HUE_MIN, HUE_MAX)
        val shift = ((target - signed) * PULL).coerceIn(-MAX_HUE_SHIFT, MAX_HUE_SHIFT)
        val chroma = hypot(a, b)
        val scale = when {
            chroma > CHROMA_MAX -> ((CHROMA_MAX + (chroma - CHROMA_MAX) * CHROMA_KEEP) / chroma).coerceAtLeast(MIN_CHROMA_SCALE)
            chroma in 1e-4f..CHROMA_MIN -> (CHROMA_MIN / chroma).coerceAtMost(MAX_CHROMA_SCALE)
            else -> 1f
        }
        if (kotlin.math.abs(shift) < MIN_HUE && kotlin.math.abs(scale - 1f) < MIN_CHROMA) return null
        return SkinCorrection(lL, a, b, shift, scale)
    }

    /** Colours that can be skin, generously (a red or magenta face must still count). */
    fun isSkinLike(lL: Float, a: Float, b: Float): Boolean {
        if (lL < 0.25f || lL > 0.95f) return false
        val c = hypot(a, b)
        if (c < 0.02f || c > 0.2f) return false
        val h = hueOf(a, b)
        return h <= 115f || h >= 335f
    }

    /**
     * How much a pixel at OKLab ([lL], [a], [b]) belongs to the measured skin, 0..1: by its colour
     * distance from the skin mean, faded out for very dark and nearly white pixels.
     */
    fun weight(c: SkinCorrection, lL: Float, a: Float, b: Float): Float {
        val da = a - c.meanA
        val db = b - c.meanB
        val d2 = da * da + db * db
        if (d2 > 9f * RADIUS * RADIUS) return 0f
        val near = exp(-d2 / (2f * RADIUS * RADIUS))
        return near * smoothstep(0.12f, 0.28f, lL) * (1f - smoothstep(0.92f, 0.99f, lL))
    }

    /** Moves ([a], [b]) by [w] of the correction; writes the new a, b into [out]. */
    fun shift(c: SkinCorrection, w: Float, a: Float, b: Float, out: FloatArray) {
        val angle = Math.toRadians((c.hueShiftDegrees * w).toDouble())
        val cs = cos(angle).toFloat()
        val sn = sin(angle).toFloat()
        val k = 1f + (c.chromaScale - 1f) * w
        out[0] = (a * cs - b * sn) * k
        out[1] = (a * sn + b * cs) * k
    }

    fun hueOf(a: Float, b: Float): Float {
        val h = Math.toDegrees(atan2(b.toDouble(), a.toDouble())).toFloat()
        return if (h < 0f) h + 360f else h
    }

    internal fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Mean L, a, b and count of [samples], keeping only those within [TRIM_RADIUS] of [around] when given. */
    private fun meanOf(samples: List<FloatArray>, around: FloatArray?): FloatArray {
        var l = 0.0
        var a = 0.0
        var b = 0.0
        var n = 0
        val limit = TRIM_RADIUS * TRIM_RADIUS
        for (s in samples) {
            if (around != null) {
                val da = s[1] - around[1]
                val db = s[2] - around[2]
                if (da * da + db * db > limit) continue
            }
            l += s[0]
            a += s[1]
            b += s[2]
            n++
        }
        if (n == 0) return floatArrayOf(0f, 0f, 0f, 0f)
        return floatArrayOf((l / n).toFloat(), (a / n).toFloat(), (b / n).toFloat(), n.toFloat())
    }
}
