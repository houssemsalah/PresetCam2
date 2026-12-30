package com.presetcam.domain

import com.presetcam.domain.look.LookLuts
import com.presetcam.domain.look.LookRecipes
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
    private val SEPIA = Rgb(0.35f, 0.12f, -0.3f)

    /**
     * Every look's colour now lives in its baked 3D LUT ([com.presetcam.domain.look.LookRecipes]),
     * so this shader stage stays neutral for looks. Only the black-and-white looks keep two
     * things here: the monochrome flag (so the Ultra HDR gain map turns luminance-only) and the
     * toning of the grey, which the shader applies after the conversion.
     */
    fun of(look: Look): ColorGrade = when (look) {
        Look.MONO_RED -> ColorGrade(mono = MonoFilter.RED)
        Look.TONED_MONO -> ColorGrade(mono = MonoFilter.NEUTRAL, shadowTint = SEPIA, split = 0.12f)
        Look.PORTRAIT_MONO -> ColorGrade(mono = MonoFilter.ORANGE)
        else -> ColorGrade()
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
    /** Viewfinder-only face tools (under-eye, eyes, teeth, slim, big eyes); photos get the full-resolution retouch instead. */
    val face: FaceTools = FaceTools.OFF,
    /** A tone change on top of the phone's tone map, [LookCurves.TONE_POINTS] display-space outputs; identity = none. Looks bake their tone into [lut]. */
    val tone: List<Float> = IDENTITY_TONE,
    /** The look whose baked 3D LUT runs first (tone, colour, split toning, skin handling); null = none. */
    val lut: Look? = null,
    /** Strength of [lut], 0..[LookLuts.MAX_STRENGTH]: 1 is the designed look; skin never gets more than 1. */
    val lutStrength: Float = 0f,
    /** [lut] in its neutral-keeping bake: greys and whites keep their own colour ([FilterSettings.keepNeutrals]). */
    val lutKeepNeutrals: Boolean = false,
    /**
     * How far the black-and-white mix goes, 0..1: 1 for the Monochrome switch; a black-and-white
     * look follows its strength slider, so 50% is half colour, as Lightroom's profile amount.
     */
    val monoAmount: Float = if (monochrome) 1f else 0f,
) {
    /** True when a look LUT runs. */
    val lutOn: Boolean
        get() = lut != null && lutStrength >= EPS

    /** True when [tone] changes nothing. */
    val toneIsIdentity: Boolean
        get() = tone.size != LookCurves.TONE_POINTS || tone.indices.all { i -> abs(tone[i] - i / (tone.size - 1f)) < TONE_EPS }

    /** True when the shader would leave every pixel unchanged, so it need not run. */
    val isIdentity: Boolean
        get() = !monochrome && grain < EPS && split < EPS && abs(saturation - 1f) < EPS && abs(vibrance) < EPS &&
            abs(gains.r - 1f) < EPS && abs(gains.g - 1f) < EPS && abs(gains.b - 1f) < EPS && skinSmooth < EPS && face.isOff && toneIsIdentity && !lutOn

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

        /**
         * The shader parameters of [look] with [filter] on top. Intensity (0..1.5) is the per-look
         * strength: 1 is the look as designed, above 1 pushes it further (skin excepted, see
         * [LookLuts.effectiveStrength]); the filter's own controls scale with it too.
         */
        fun combine(look: Look, filter: FilterSettings, protectSkin: Boolean, skinSmooth: Float = 0f, face: FaceTools = FaceTools.OFF): GradeParams {
            val f = filter.normalized()
            val grade = look.grade
            val recipe = LookRecipes.of(look)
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
            val wb = 1f + 0.25f * FilterSettings.MAX_INTENSITY
            return GradeParams(
                gains = Rgb(
                    (1f + warmth * WARMTH_GAIN).coerceIn(1f / wb, wb),
                    (1f - tint * TINT_GAIN).coerceIn(1f / wb, wb),
                    (1f - warmth * WARMTH_GAIN).coerceIn(1f / wb, wb),
                ),
                saturation = saturation.coerceIn(0f, FilterSettings.MAX_SATURATION),
                vibrance = vibrance.coerceIn(-1f, 1f),
                shadowTint = grade.shadowTint,
                highlightTint = grade.highlightTint,
                split = split,
                skinProtect = skin,
                monochrome = mono,
                grain = (((recipe?.grain ?: 0f) + f.grain) * k).coerceIn(0f, FilterSettings.MAX_GRAIN),
                monoWeights = monoFilter.weights,
                skinSmooth = skinSmooth.coerceIn(0f, 1f),
                face = face.normalized(),
                tone = IDENTITY_TONE,
                lut = look.takeIf { recipe != null && k > 0f },
                lutStrength = if (recipe != null) k else 0f,
                lutKeepNeutrals = f.keepNeutrals && recipe != null,
                monoAmount = when {
                    !mono -> 0f
                    f.monochrome -> 1f
                    else -> k.coerceAtMost(1f)
                },
            )
        }
    }
}

/**
 * Strengths (0..1) of the Portrait tools that the viewfinder previews on the face it finds:
 * [underEye] lifts dark circles, [eyes] adds clarity to the eyes, [teeth] whitens teeth,
 * [slim] narrows the lower face, [bigEyes] enlarges the eyes. The saved photo is retouched at full
 * resolution from the same settings ([com.presetcam.domain.retouch.RetouchSettings]).
 */
@Serializable
data class FaceTools(
    val underEye: Float = 0f,
    val eyes: Float = 0f,
    val teeth: Float = 0f,
    val slim: Float = 0f,
    val bigEyes: Float = 0f,
    /** Spot removal, 0..1: skin-only, previewed with the smoothing, no face needed. */
    val spots: Float = 0f,
    /**
     * Even tone, 0..1: brown and red patches and uneven zones, measured against the face's own
     * skin as the saved photo does, so it needs a face; with none the saved photo is not
     * retouched and the viewfinder leaves the skin alone too.
     */
    val tone: Float = 0f,
    /** The Texture slider, 0..1: how much pore detail goes back on top of the smoothing. */
    val texture: Float = DEFAULT_TEXTURE,
) {
    /** True when no face tool changes the picture. */
    val isOff: Boolean
        get() = underEye < OFF_BELOW && eyes < OFF_BELOW && teeth < OFF_BELOW && slim < OFF_BELOW && bigEyes < OFF_BELOW &&
            spots < OFF_BELOW && tone < OFF_BELOW

    /** Every strength forced into 0..1. */
    fun normalized(): FaceTools = FaceTools(
        underEye.coerceIn(0f, 1f), eyes.coerceIn(0f, 1f), teeth.coerceIn(0f, 1f), slim.coerceIn(0f, 1f), bigEyes.coerceIn(0f, 1f),
        spots.coerceIn(0f, 1f), tone.coerceIn(0f, 1f), texture.coerceIn(0f, 1f),
    )

    companion object {
        private const val OFF_BELOW: Float = 0.005f
        const val DEFAULT_TEXTURE: Float = 0.7f

        val OFF: FaceTools = FaceTools()
    }
}
