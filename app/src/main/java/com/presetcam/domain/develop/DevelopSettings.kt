package com.presetcam.domain.develop

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** The groups of global sliders, in the order the editor shows them. */
@Serializable
enum class DevelopGroup(val label: String) { LIGHT("Light"), COLOR("Colour"), EFFECTS("Effects"), DETAIL("Detail") }

/**
 * Where in its group's panel a slider lives: the main list, or one of the Colour panel's
 * own screens (Colour mix, Grading, Black & white), as in Lightroom.
 */
@Serializable
enum class DevelopSection(val label: String) {
    BASIC(""),
    MIX("Colour mix"),
    GRADING("Grading"),
    MONO("Black & white"),
}

/**
 * Every global slider, with Lightroom's range, default and step. A slider that only refines
 * another (sharpening radius, vignette midpoint) names it as [parent], and the editor shows it
 * indented under that slider.
 */
@Serializable
enum class DevelopParam(
    val label: String,
    val group: DevelopGroup,
    val min: Float,
    val max: Float,
    val default: Float = 0f,
    /** The smallest change the slider makes, and the value's decimals. */
    val step: Float = 1f,
    val parent: DevelopParam? = null,
    val unit: String = "",
    val section: DevelopSection = DevelopSection.BASIC,
) {
    EXPOSURE("Exposure", DevelopGroup.LIGHT, -5f, 5f, step = 0.01f, unit = " EV"),
    CONTRAST("Contrast", DevelopGroup.LIGHT, -100f, 100f),
    HIGHLIGHTS("Highlights", DevelopGroup.LIGHT, -100f, 100f),
    SHADOWS("Shadows", DevelopGroup.LIGHT, -100f, 100f),
    WHITES("Whites", DevelopGroup.LIGHT, -100f, 100f),
    BLACKS("Blacks", DevelopGroup.LIGHT, -100f, 100f),

    TEMPERATURE("Temp", DevelopGroup.COLOR, -100f, 100f),
    TINT("Tint", DevelopGroup.COLOR, -100f, 100f),
    VIBRANCE("Vibrance", DevelopGroup.COLOR, -100f, 100f),
    SATURATION("Saturation", DevelopGroup.COLOR, -100f, 100f),
    MIX_RED_HUE("Red hue", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_RED_SAT("Red saturation", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_RED_LUM("Red luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_ORANGE_HUE("Orange hue", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_ORANGE_SAT("Orange saturation", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_ORANGE_LUM("Orange luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_YELLOW_HUE("Yellow hue", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_YELLOW_SAT("Yellow saturation", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_YELLOW_LUM("Yellow luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_GREEN_HUE("Green hue", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_GREEN_SAT("Green saturation", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_GREEN_LUM("Green luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_AQUA_HUE("Aqua hue", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_AQUA_SAT("Aqua saturation", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_AQUA_LUM("Aqua luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_BLUE_HUE("Blue hue", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_BLUE_SAT("Blue saturation", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_BLUE_LUM("Blue luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_PURPLE_HUE("Purple hue", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_PURPLE_SAT("Purple saturation", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_PURPLE_LUM("Purple luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_MAGENTA_HUE("Magenta hue", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_MAGENTA_SAT("Magenta saturation", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    MIX_MAGENTA_LUM("Magenta luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.MIX),
    GRADE_SHADOW_HUE("Shadows hue", DevelopGroup.COLOR, 0f, 359f, unit = "°", section = DevelopSection.GRADING),
    GRADE_SHADOW_SAT("Shadows saturation", DevelopGroup.COLOR, 0f, 100f, section = DevelopSection.GRADING),
    GRADE_SHADOW_LUM("Shadows luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.GRADING),
    GRADE_MID_HUE("Midtones hue", DevelopGroup.COLOR, 0f, 359f, unit = "°", section = DevelopSection.GRADING),
    GRADE_MID_SAT("Midtones saturation", DevelopGroup.COLOR, 0f, 100f, section = DevelopSection.GRADING),
    GRADE_MID_LUM("Midtones luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.GRADING),
    GRADE_HIGH_HUE("Highlights hue", DevelopGroup.COLOR, 0f, 359f, unit = "°", section = DevelopSection.GRADING),
    GRADE_HIGH_SAT("Highlights saturation", DevelopGroup.COLOR, 0f, 100f, section = DevelopSection.GRADING),
    GRADE_HIGH_LUM("Highlights luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.GRADING),
    GRADE_GLOBAL_HUE("Global hue", DevelopGroup.COLOR, 0f, 359f, unit = "°", section = DevelopSection.GRADING),
    GRADE_GLOBAL_SAT("Global saturation", DevelopGroup.COLOR, 0f, 100f, section = DevelopSection.GRADING),
    GRADE_GLOBAL_LUM("Global luminance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.GRADING),
    GRADE_BLENDING("Blending", DevelopGroup.COLOR, 0f, 100f, 50f, section = DevelopSection.GRADING),
    GRADE_BALANCE("Balance", DevelopGroup.COLOR, -100f, 100f, section = DevelopSection.GRADING),
    BW("Black & white", DevelopGroup.COLOR, 0f, 1f, section = DevelopSection.MONO),
    BW_RED("Red", DevelopGroup.COLOR, -100f, 100f, parent = BW, section = DevelopSection.MONO),
    BW_ORANGE("Orange", DevelopGroup.COLOR, -100f, 100f, parent = BW, section = DevelopSection.MONO),
    BW_YELLOW("Yellow", DevelopGroup.COLOR, -100f, 100f, parent = BW, section = DevelopSection.MONO),
    BW_GREEN("Green", DevelopGroup.COLOR, -100f, 100f, parent = BW, section = DevelopSection.MONO),
    BW_AQUA("Aqua", DevelopGroup.COLOR, -100f, 100f, parent = BW, section = DevelopSection.MONO),
    BW_BLUE("Blue", DevelopGroup.COLOR, -100f, 100f, parent = BW, section = DevelopSection.MONO),
    BW_PURPLE("Purple", DevelopGroup.COLOR, -100f, 100f, parent = BW, section = DevelopSection.MONO),
    BW_MAGENTA("Magenta", DevelopGroup.COLOR, -100f, 100f, parent = BW, section = DevelopSection.MONO),

    TEXTURE("Texture", DevelopGroup.EFFECTS, -100f, 100f),
    CLARITY("Clarity", DevelopGroup.EFFECTS, -100f, 100f),
    DEHAZE("Dehaze", DevelopGroup.EFFECTS, -100f, 100f),
    VIGNETTE("Vignette", DevelopGroup.EFFECTS, -100f, 100f),
    VIGNETTE_MIDPOINT("Midpoint", DevelopGroup.EFFECTS, 0f, 100f, 50f, parent = VIGNETTE),
    VIGNETTE_FEATHER("Feather", DevelopGroup.EFFECTS, 0f, 100f, 50f, parent = VIGNETTE),
    VIGNETTE_ROUNDNESS("Roundness", DevelopGroup.EFFECTS, -100f, 100f, 0f, parent = VIGNETTE),
    VIGNETTE_HIGHLIGHTS("Highlights", DevelopGroup.EFFECTS, 0f, 100f, 0f, parent = VIGNETTE),
    GRAIN("Grain", DevelopGroup.EFFECTS, 0f, 100f),
    GRAIN_SIZE("Size", DevelopGroup.EFFECTS, 0f, 100f, 25f, parent = GRAIN),
    GRAIN_ROUGHNESS("Roughness", DevelopGroup.EFFECTS, 0f, 100f, 50f, parent = GRAIN),

    SHARPENING("Sharpening", DevelopGroup.DETAIL, 0f, 150f),
    SHARPEN_RADIUS("Radius", DevelopGroup.DETAIL, 0.5f, 3f, 1f, step = 0.1f, parent = SHARPENING),
    SHARPEN_DETAIL("Detail", DevelopGroup.DETAIL, 0f, 100f, 25f, parent = SHARPENING),
    SHARPEN_MASKING("Masking", DevelopGroup.DETAIL, 0f, 100f, 0f, parent = SHARPENING),
    NOISE_REDUCTION("Noise reduction", DevelopGroup.DETAIL, 0f, 100f),
    NOISE_DETAIL("Detail", DevelopGroup.DETAIL, 0f, 100f, 50f, parent = NOISE_REDUCTION),
    COLOR_NOISE("Colour noise", DevelopGroup.DETAIL, 0f, 100f),
    COLOR_NOISE_DETAIL("Detail", DevelopGroup.DETAIL, 0f, 100f, 50f, parent = COLOR_NOISE),
    ;

    /** True when the slider runs either side of zero, so its track fills from the middle. */
    val bipolar: Boolean get() = min < 0f

    /** True for an on/off setting (Black & white), shown as a switch. */
    val toggle: Boolean get() = min == 0f && max == 1f && step == 1f

    /** Decimals the value is shown and typed with. */
    val decimals: Int get() = if (step >= 1f) 0 else if (step >= 0.1f) 1 else 2

    /** [value] clamped to the range and rounded to the slider's step. */
    fun snap(value: Float): Float {
        val clamped = value.coerceIn(min, max)
        val snapped = (clamped / step).roundToInt() * step
        return if (abs(snapped) < step / 2f) 0f else snapped.coerceIn(min, max)
    }

    /** The value as the slider shows it: +0.45, -12, 1.0. */
    fun format(value: Float): String {
        val v = snap(value)
        if (toggle) return if (v >= 0.5f) "On" else "Off"
        val text = when (decimals) {
            0 -> v.roundToInt().toString()
            1 -> "%.1f".format(java.util.Locale.US, v)
            else -> "%.2f".format(java.util.Locale.US, v)
        }
        return if (bipolar && v > 0f) "+$text" else text
    }

    /** Parses a typed value (comma or point), or null when it isn't a number in range. */
    fun parse(text: String): Float? {
        val v = text.trim().replace(',', '.').removePrefix("+").toFloatOrNull() ?: return null
        if (v.isNaN() || v < min - step / 2f || v > max + step / 2f) return null
        return snap(v)
    }

    companion object {
        /** The sliders of [group]'s main list. */
        fun inGroup(group: DevelopGroup): List<DevelopParam> = entries.filter { it.group == group && it.section == DevelopSection.BASIC }

        fun inSection(section: DevelopSection): List<DevelopParam> = entries.filter { it.section == section }
    }
}

/**
 * The global settings of one photo: every slider's value, kept as numbers and applied by the
 * engine in a fixed order, whatever order they were moved in. The original photo is never
 * changed; these settings are saved beside it and can be changed at any time.
 */
@Serializable
data class DevelopSettings(val values: Map<DevelopParam, Float> = emptyMap()) {
    operator fun get(p: DevelopParam): Float = values[p] ?: p.default

    fun with(p: DevelopParam, value: Float): DevelopSettings {
        val v = p.snap(value)
        return DevelopSettings(if (v == p.default) values - p else values + (p to v))
    }

    /** Every slider of [group] back at its default. */
    fun reset(group: DevelopGroup): DevelopSettings = DevelopSettings(values.filterKeys { it.group != group })

    /** Every setting of [section] back at its default. */
    fun reset(section: DevelopSection): DevelopSettings = DevelopSettings(values.filterKeys { it.section != section })

    fun isDefault(section: DevelopSection): Boolean = values.keys.none { it.section == section }

    /** Several settings at once, each snapped (Auto, white balance, a grading wheel). */
    fun with(changes: Map<DevelopParam, Float>): DevelopSettings = changes.entries.fold(this) { s, (p, v) -> s.with(p, v) }

    val isDefault: Boolean get() = values.isEmpty()

    fun isDefault(group: DevelopGroup): Boolean = values.keys.none { it.group == group }

    /** Sliders that differ from their defaults, in display order. */
    val changed: List<DevelopParam> get() = DevelopParam.entries.filter { it in values }

    /** A short description of what differs between [before] and this, for the history list. */
    fun describeChange(before: DevelopSettings): String {
        val moved = DevelopParam.entries.filter { this[it] != before[it] }
        return when {
            moved.isEmpty() -> "No change"
            moved.size == 1 -> moved[0].let { p -> "${fullLabel(p)} ${p.format(this[p])}" }
            moved.all { this[it] == it.default } && moved.map { it.section }.distinct().size == 1 && moved[0].section != DevelopSection.BASIC -> "Reset ${moved[0].section.label}"
            moved.all { this[it] == it.default } && moved.map { it.group }.distinct().size == 1 -> "Reset ${moved[0].group.label}"
            else -> "${moved.size} sliders"
        }
    }

    /** The edit summary written into a saved photo's description. */
    fun summary(): String = changed.joinToString(", ") { "${fullLabel(it)} ${it.format(this[it])}" }

    companion object {
        val DEFAULT: DevelopSettings = DevelopSettings()

        fun fullLabel(p: DevelopParam): String = p.parent?.let { "${it.label} ${p.label.lowercase()}" } ?: p.label
    }
}
