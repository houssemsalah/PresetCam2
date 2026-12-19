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
 * Black-and-white conversion as a coloured filter in front of the lens would do it: the
 * channel weights of the luminance mix. They always sum to 1 so mid-grey stays mid-grey.
 */
@Serializable
enum class MonoFilter(val label: String, val weights: Rgb) {
    NEUTRAL("Neutral", Rgb(0.2126f, 0.7152f, 0.0722f)),
    YELLOW("Yellow", Rgb(0.40f, 0.55f, 0.05f)),
    ORANGE("Orange", Rgb(0.55f, 0.40f, 0.05f)),
    RED("Red", Rgb(0.75f, 0.25f, 0.00f)),
    GREEN("Green", Rgb(0.15f, 0.80f, 0.05f)),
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
 * @property skinProtect 0..1: the look's own skin protection when it shifts hues.
 * @property mono black-and-white filter; null keeps colour. Toning ([split]) then tints the grey.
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
    val mono: MonoFilter? = null,
)

object ColorGrades {
    private val TEAL = Rgb(-0.55f, 0.1f, 0.5f)
    private val ORANGE = Rgb(0.5f, 0.12f, -0.5f)
    private val AMBER = Rgb(0.45f, 0.2f, -0.45f)
    private val BLUE_NIGHT = Rgb(-0.35f, -0.05f, 0.55f)
    private val SEPIA = Rgb(0.35f, 0.12f, -0.3f)
    private val SILVER = Rgb(-0.05f, 0f, 0.08f)

    fun of(look: Look): ColorGrade = when (look) {
        Look.NONE, Look.NATURAL -> ColorGrade()
        Look.RICH -> ColorGrade(saturation = 1.06f, vibrance = 0.12f, skinProtect = 0.8f)
        Look.BRIGHT -> ColorGrade(warmth = 0.03f, vibrance = 0.06f, skinProtect = 0.8f)
        Look.VIVID_POP -> ColorGrade(saturation = 1.06f, vibrance = 0.15f, skinProtect = 0.85f)
        Look.TRUE_TONE -> ColorGrade(warmth = 0.04f, vibrance = 0.08f, skinProtect = 0.9f)
        Look.SOFT_GLOW -> ColorGrade(warmth = 0.03f, saturation = 0.98f, vibrance = 0.04f, skinProtect = 0.9f)
        Look.WARM_FILM -> ColorGrade(warmth = 0.12f, saturation = 0.92f, highlightTint = AMBER, split = 0.04f, skinProtect = 0.7f)
        Look.COOL -> ColorGrade(warmth = -0.12f, skinProtect = 0.8f)
        Look.MATTE -> ColorGrade(saturation = 0.85f, skinProtect = 0.5f)
        Look.TEAL_ORANGE -> ColorGrade(saturation = 1.04f, shadowTint = TEAL, highlightTint = ORANGE, split = 0.1f, skinProtect = 0.9f)
        Look.NIGHT_TUNGSTEN -> ColorGrade(warmth = -0.05f, shadowTint = BLUE_NIGHT, highlightTint = AMBER, split = 0.07f, skinProtect = 0.7f)
        Look.GOLDEN -> ColorGrade(warmth = 0.09f, vibrance = 0.06f, highlightTint = AMBER, split = 0.03f, skinProtect = 0.85f)
        // A flat base must stay neutral: nothing to protect.
        Look.FLAT_LOG -> ColorGrade(saturation = 0.8f)
        Look.FRESH_FOOD -> ColorGrade(warmth = 0.06f, vibrance = 0.15f, skinProtect = 0.8f)
        Look.SOFT_PASTEL -> ColorGrade(saturation = 0.85f, highlightTint = AMBER, split = 0.03f, skinProtect = 0.8f)
        Look.TUNGSTEN_CINEMA -> ColorGrade(warmth = -0.15f, highlightTint = AMBER, split = 0.08f, skinProtect = 0.8f)
        Look.BLEACH_BYPASS -> ColorGrade(saturation = 0.6f, highlightTint = SILVER, split = 0.04f)
        Look.MONO_RED -> ColorGrade(mono = MonoFilter.RED)
        Look.TONED_MONO -> ColorGrade(mono = MonoFilter.NEUTRAL, shadowTint = SEPIA, split = 0.12f)
    }
}

/**
 * Everything the shader needs for one frame: the look's [ColorGrade] combined with the
 * preset's own [FilterSettings], scaled by intensity. Pure, so it is unit tested and mirrored
 * on the CPU by [GradeMath].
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
    /** Luminance weights of the black-and-white mix; Rec. 709 unless a colour filter is chosen. */
    val monoWeights: Rgb = MonoFilter.NEUTRAL.weights,
    /**
     * Viewfinder-only skin smoothing (0..1): an edge-aware blur inside the skin-colour mask that
     * previews Retouch Studio. Photos never get it from the shader; they are retouched at full
     * resolution with face outlines instead (see RetouchEngine).
     */
    val skinSmooth: Float = 0f,
    /** The look's tone change, [LookCurves.TONE_POINTS] display-space outputs; identity = none. */
    val tone: List<Float> = IDENTITY_TONE,
) {
    /** True when [tone] changes nothing. */
    val toneIsIdentity: Boolean
        get() = tone.size != LookCurves.TONE_POINTS || tone.indices.all { i -> abs(tone[i] - i / (tone.size - 1f)) < TONE_EPS }

    /** True when the shader would leave every pixel unchanged, so it need not run. */
    val isIdentity: Boolean
        get() = !monochrome && grain < EPS && split < EPS && abs(saturation - 1f) < EPS && abs(vibrance) < EPS &&
            abs(gains.r - 1f) < EPS && abs(gains.g - 1f) < EPS && abs(gains.b - 1f) < EPS && skinSmooth < EPS && toneIsIdentity

    companion object {
        private const val EPS: Float = 0.005f
        private const val TONE_EPS: Float = 0.002f
        val IDENTITY_TONE: List<Float> = List(LookCurves.TONE_POINTS) { i -> i / (LookCurves.TONE_POINTS - 1f) }
        private const val WARMTH_GAIN: Float = 0.10f
        private const val TINT_GAIN: Float = 0.06f
        /**
         * Floor for skin protection when "Protect skin tones" is on and the grade shifts hues
         * (warmth, tint or split toning). Neutral, flat and monochrome grades keep their own
         * value (usually 0): there is no hue shift to protect against and the mask costs GPU time.
         */
        const val SKIN_PROTECT_DEFAULT: Float = 0.8f

        val IDENTITY: GradeParams = combine(Look.NONE, FilterSettings(), protectSkin = false)

        fun combine(look: Look, filter: FilterSettings, protectSkin: Boolean, skinSmooth: Float = 0f): GradeParams {
            val f = filter.normalized()
            val grade = look.grade
            val k = f.intensity
            val warmth = (grade.warmth + f.warmth) * k
            val tint = (grade.tint + f.tint) * k
            val saturation = 1f + (grade.saturation * f.saturation - 1f) * k
            val vibrance = (grade.vibrance + f.vibrance) * k
            val split = grade.split * k
            val mono = (f.monochrome || grade.mono != null) && k > 0f
            val monoFilter = when {
                f.monochrome && f.monoFilter != MonoFilter.NEUTRAL -> f.monoFilter
                grade.mono != null -> grade.mono
                else -> f.monoFilter
            }
            val shiftsHue = abs(warmth) > EPS || abs(tint) > EPS || split > EPS
            val skin = when {
                !protectSkin || mono -> 0f
                shiftsHue -> maxOf(grade.skinProtect, SKIN_PROTECT_DEFAULT)
                else -> grade.skinProtect * k
            }
            return GradeParams(
                gains = Rgb(1f + warmth * WARMTH_GAIN, 1f - tint * TINT_GAIN, 1f - warmth * WARMTH_GAIN),
                saturation = saturation.coerceIn(0f, FilterSettings.MAX_SATURATION),
                vibrance = vibrance.coerceIn(-1f, 1f),
                shadowTint = grade.shadowTint,
                highlightTint = grade.highlightTint,
                split = split,
                skinProtect = skin,
                monochrome = mono,
                grain = f.grain * k,
                monoWeights = monoFilter.weights,
                skinSmooth = skinSmooth.coerceIn(0f, 1f),
                tone = LookCurves.relative(look, k).toList(),
            )
        }
    }
}
