package com.presetcam.domain

import kotlinx.serialization.Serializable
import kotlin.math.abs

/** Linear RGB offset used for split toning; components roughly in -1..1. */
@Serializable
data class Rgb(val r: Float, val g: Float, val b: Float) {
    companion object {
        val ZERO: Rgb = Rgb(0f, 0f, 0f)
    }
}

/**
 * The GPU colour stage of a [Look]. Every field maps to a uniform of the filter shader.
 *
 * @property warmth white-balance shift, -1 (cooler) .. 1 (warmer); about ±10% R/B gain at the ends.
 * @property tint -1 (green) .. 1 (magenta).
 * @property saturation multiplier, 1 = unchanged.
 * @property vibrance boosts low-saturation colours more than saturated ones, -1..1.
 * @property shadowTint colour pushed into shadows, scaled by [split].
 * @property highlightTint colour pushed into highlights, scaled by [split].
 * @property skinProtect 0..1: how strongly skin-coloured pixels keep their original hue and saturation.
 */
@Serializable
data class ColorGrade(
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val saturation: Float = 1f,
    val vibrance: Float = 0f,
    val shadowTint: Rgb = Rgb.ZERO,
    val highlightTint: Rgb = Rgb.ZERO,
    val split: Float = 0f,
    val skinProtect: Float = 0f,
)

object ColorGrades {
    private val TEAL = Rgb(-0.55f, 0.1f, 0.5f)
    private val ORANGE = Rgb(0.5f, 0.12f, -0.5f)
    private val AMBER = Rgb(0.45f, 0.2f, -0.45f)
    private val BLUE_NIGHT = Rgb(-0.35f, -0.05f, 0.55f)

    fun of(look: Look): ColorGrade = when (look) {
        Look.NONE, Look.NATURAL -> ColorGrade()
        Look.RICH -> ColorGrade(saturation = 1.06f, vibrance = 0.12f, skinProtect = 0.8f)
        Look.BRIGHT -> ColorGrade(warmth = 0.03f, vibrance = 0.06f, skinProtect = 0.8f)
        Look.WARM_FILM -> ColorGrade(warmth = 0.12f, saturation = 0.92f, highlightTint = AMBER, split = 0.04f, skinProtect = 0.7f)
        Look.COOL -> ColorGrade(warmth = -0.12f, skinProtect = 0.8f)
        Look.MATTE -> ColorGrade(saturation = 0.85f, skinProtect = 0.5f)
        Look.TEAL_ORANGE -> ColorGrade(saturation = 1.04f, shadowTint = TEAL, highlightTint = ORANGE, split = 0.1f, skinProtect = 0.9f)
        Look.NIGHT_TUNGSTEN -> ColorGrade(warmth = -0.05f, shadowTint = BLUE_NIGHT, highlightTint = AMBER, split = 0.07f, skinProtect = 0.7f)
        Look.GOLDEN -> ColorGrade(warmth = 0.14f, vibrance = 0.08f, highlightTint = AMBER, split = 0.05f, skinProtect = 0.85f)
        Look.FLAT_LOG -> ColorGrade(saturation = 0.8f)
    }
}

/**
 * Everything the shader needs for one frame: the look's [ColorGrade] combined with the
 * preset's own [FilterSettings], scaled by intensity. Pure, so it is unit tested.
 */
@Serializable
data class GradeParams(
    val gains: Rgb,
    val saturation: Float,
    val vibrance: Float,
    val shadowTint: Rgb,
    val highlightTint: Rgb,
    val split: Float,
    val skinProtect: Float,
    val monochrome: Boolean,
    val grain: Float,
) {
    /** True when the shader would leave every pixel unchanged, so it need not run. */
    val isIdentity: Boolean
        get() = !monochrome && grain < EPS && split < EPS && abs(saturation - 1f) < EPS && abs(vibrance) < EPS &&
            abs(gains.r - 1f) < EPS && abs(gains.g - 1f) < EPS && abs(gains.b - 1f) < EPS

    companion object {
        private const val EPS: Float = 0.005f
        private const val WARMTH_GAIN: Float = 0.10f
        private const val TINT_GAIN: Float = 0.06f
        /** Floor for skin protection when the user keeps "Protect skin tones" on. */
        const val SKIN_PROTECT_DEFAULT: Float = 0.8f

        val IDENTITY: GradeParams = combine(Look.NONE, FilterSettings(), protectSkin = false)

        fun combine(look: Look, filter: FilterSettings, protectSkin: Boolean): GradeParams {
            val f = filter.normalized()
            val grade = look.grade
            val k = f.intensity
            val warmth = (grade.warmth + f.warmth) * k
            val tint = (grade.tint + f.tint) * k
            val saturation = 1f + (grade.saturation * f.saturation - 1f) * k
            val vibrance = (grade.vibrance + f.vibrance) * k
            return GradeParams(
                gains = Rgb(1f + warmth * WARMTH_GAIN, 1f - tint * TINT_GAIN, 1f - warmth * WARMTH_GAIN),
                saturation = saturation.coerceIn(0f, FilterSettings.MAX_SATURATION),
                vibrance = vibrance.coerceIn(-1f, 1f),
                shadowTint = grade.shadowTint,
                highlightTint = grade.highlightTint,
                split = grade.split * k,
                skinProtect = if (protectSkin) maxOf(grade.skinProtect, SKIN_PROTECT_DEFAULT) else grade.skinProtect,
                monochrome = f.monochrome && k > 0f,
                grain = f.grain * k,
            )
        }
    }
}
