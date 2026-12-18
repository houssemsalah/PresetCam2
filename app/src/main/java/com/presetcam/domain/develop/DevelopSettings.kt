package com.presetcam.domain.develop

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** The groups of global sliders, in the order the editor shows them. */
@Serializable
enum class DevelopGroup(val label: String) { LIGHT("Light"), COLOR("Colour"), EFFECTS("Effects"), DETAIL("Detail") }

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
        fun inGroup(group: DevelopGroup): List<DevelopParam> = entries.filter { it.group == group }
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
