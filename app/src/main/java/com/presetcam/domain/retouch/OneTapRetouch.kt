package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * One-tap Retouch: looks at the face first, then runs the existing skin, eye and teeth tools at
 * the strength this face needs, never more. A smooth face gets almost no smoothing, a face with
 * spots gets them healed, dark circles are lifted only when they are there. Nothing is reshaped,
 * so the person always looks like themselves. The slider scales the whole plan.
 */
object OneTapRetouch {
    /** One planned step and its strength, 0..1, before the slider. */
    data class Step(val name: String, val strength: Float)

    data class Plan(val steps: List<Step>) {
        fun strength(name: String): Float = steps.firstOrNull { it.name == name }?.strength ?: 0f
    }

    /** What this face needs, measured on the skin [skin] of [image]. */
    fun analyse(image: RgbImage, c: FaceContours?, skin: Plane, faceWidth: Float): Plan {
        val ycc = RetouchEngine.Ycc.of(image)
        val steps = mutableListOf<Step>()
        // Texture: high-frequency energy on the skin, relative to its brightness.
        val r = max(1, (faceWidth / 90f).roundToInt())
        val low = Raster.boxBlur(ycc.y, r)
        var energy = 0.0
        var weight = 0.0
        for (i in 0 until skin.size) {
            val m = skin.values[i]
            if (m <= 0.5f) continue
            val d = ycc.y.values[i] - low.values[i]
            energy += m * d * d
            weight += m
        }
        val roughness = if (weight > 0.0) sqrt(energy / weight).toFloat() else 0f
        steps += Step(SMOOTH, SMOOTH_BASE + SMOOTH_RANGE * Raster.smoothstep(ROUGH_LOW, ROUGH_HIGH, roughness))
        steps += Step(SPOTS, SPOTS_STRENGTH)
        steps += Step(TONE, TONE_STRENGTH)
        steps += Step(REDNESS, REDNESS_STRENGTH)
        if (c != null) {
            val under = underEyeDeficit(ycc.y, skin, c)
            if (under > UNDER_EYE_MIN) steps += Step(DARK_CIRCLES, min(DARK_MAX, DARK_BASE + under * DARK_GAIN))
            steps += Step(EYES, EYES_STRENGTH)
            steps += Step(TEETH, TEETH_STRENGTH)
        }
        steps += Step(LIGHT, LIGHT_STRENGTH)
        return Plan(steps)
    }

    /** Runs [plan] scaled by [amount]; returns the steps that ran. */
    fun apply(image: RgbImage, face: FaceLandmarks, c: FaceContours?, skin: Plane, faceWidth: Float, plan: Plan, amount: Float): List<String> {
        if (amount <= 0f) return emptyList()
        val a = amount.coerceIn(0f, 1f)
        val ran = mutableListOf<String>()
        plan.steps.forEach { step ->
            val k = step.strength * a
            if (k <= 0f) return@forEach
            when (step.name) {
                SPOTS -> if (SkinHealer.removeSpots(image, skin, faceWidth, k) > 0) ran += step.name
                SMOOTH -> RetouchEngine.smooth(image, skin, faceWidth, k, texture = 1f - TEXTURE_DROP * k).also { ran += step.name }
                TONE -> RetouchEngine.evenTone(image, skin, faceWidth, k).also { ran += step.name }
                REDNESS -> FaceTone.reduceRedness(image, skin, faceWidth, k).also { ran += step.name }
                DARK_CIRCLES -> if (c != null) RetouchEngine.liftUnderEyes(image, skin, c, k).also { ran += step.name }
                EYES -> if (c != null) RetouchEngine.brightenEyes(image, c, k).also { ran += step.name }
                TEETH -> if (c != null) RetouchEngine.whitenTeeth(image, c, k).also { ran += step.name }
                LIGHT -> FaceTone.faceLight(image, FaceTone.FaceRegion.of(image.width, image.height, face.bounds, c), k).also { ran += step.name }
            }
        }
        return ran
    }

    /** How much darker the hollows under the eyes are than the cheek below them, 0..~0.2. */
    private fun underEyeDeficit(y: Plane, skin: Plane, c: FaceContours): Float {
        val f = FaceFrame(c)
        var total = 0f
        var n = 0
        listOf(c.leftEye, c.rightEye).forEach { eye ->
            val centre = FaceContours.centroid(eye)
            val eyeWidth = (eye.maxOf { f.side(it) } - eye.minOf { f.side(it) }) * f.faceWidth
            if (eyeWidth < 4f) return@forEach
            val hollow = mean(y, skin, centre + f.down * (0.5f * eyeWidth), eyeWidth * 0.25f)
            val cheek = mean(y, skin, centre + f.down * (1.15f * eyeWidth), eyeWidth * 0.25f)
            if (hollow.isNaN() || cheek.isNaN() || cheek <= 0f) return@forEach
            total += max(0f, (cheek - hollow) / cheek)
            n++
        }
        return if (n == 0) 0f else total / n
    }

    private fun mean(y: Plane, skin: Plane, at: Pt, radius: Float): Float {
        var s = 0f
        var w = 0f
        val r = radius.roundToInt().coerceAtLeast(1)
        for (dy in -r..r) for (dx in -r..r) {
            val x = at.x.roundToInt() + dx
            val yy = at.y.roundToInt() + dy
            if (x !in 0 until y.width || yy !in 0 until y.height) continue
            val m = skin[x, yy]
            s += m * y[x, yy]
            w += m
        }
        return if (w < 1f) Float.NaN else s / w
    }

    const val SMOOTH = "Smooth"
    const val SPOTS = "Acne"
    const val TONE = "Skin tone"
    const val REDNESS = "Redness"
    const val DARK_CIRCLES = "Dark circles"
    const val EYES = "Eyes"
    const val TEETH = "Whiten"
    const val LIGHT = "Face light"

    private const val SMOOTH_BASE = 0.25f
    private const val SMOOTH_RANGE = 0.35f
    private const val ROUGH_LOW = 0.008f
    private const val ROUGH_HIGH = 0.03f
    private const val SPOTS_STRENGTH = 0.7f
    private const val TONE_STRENGTH = 0.35f
    private const val REDNESS_STRENGTH = 0.4f
    private const val UNDER_EYE_MIN = 0.03f
    private const val DARK_BASE = 0.25f
    private const val DARK_GAIN = 3f
    private const val DARK_MAX = 0.65f
    private const val EYES_STRENGTH = 0.3f
    private const val TEETH_STRENGTH = 0.4f
    private const val LIGHT_STRENGTH = 0.2f
    private const val TEXTURE_DROP = 0.7f
}
