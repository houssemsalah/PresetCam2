package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings

/** Groups imported styles are filed under (the look sheet's groups, UX analysis §B2). */
enum class StyleGroup(val label: String) {
    NATURAL("Natural"),
    WARM("Warm"),
    COOL("Cool & cinematic"),
    FILM("Film"),
    BW("Black & white"),
    VIVID("Vivid"),
    SOFT("Soft"),
    PORTRAIT("Portrait"),
    FOOD("Food"),
    TRAVEL("Travel"),
}

/**
 * Guesses a group for an imported style: from the Lightroom group or preset name first (the
 * author already said what it is), otherwise from what the settings do. The user can always
 * change it on the review screen.
 */
object StyleCategorizer {
    private val NAME_RULES: List<Pair<Regex, StyleGroup>> = listOf(
        Regex("""\b(b\s*&\s*w|b/w|bw|black\s*(&|and)\s*white|mono(chrome)?|noir|grey|gray)\b""") to StyleGroup.BW,
        Regex("""\b(film|kodak|portra\b|fuji|ektar|cinestill|analog(ue)?|35\s?mm|vintage|retro|polaroid)""") to StyleGroup.FILM,
        Regex("""\b(cinematic|cinema|movie|teal|cool|cold|blue|moody|winter)""") to StyleGroup.COOL,
        Regex("""\b(warm|golden|sunset|autumn|fall|summer|amber)""") to StyleGroup.WARM,
        Regex("""\b(portrait|skin|wedding|people|selfie)""") to StyleGroup.PORTRAIT,
        Regex("""\b(food|cafe|coffee|restaurant|dish)""") to StyleGroup.FOOD,
        Regex("""\b(travel|landscape|city|urban|street|nature|beach)""") to StyleGroup.TRAVEL,
        Regex("""\b(vivid|vibrant|pop|punch|bold)""") to StyleGroup.VIVID,
        Regex("""\b(soft|matte|faded|pastel|airy|light\s*&\s*airy|dreamy)""") to StyleGroup.SOFT,
        Regex("""\b(natural|clean|true|neutral)""") to StyleGroup.NATURAL,
    )

    /** A group from a name or Lightroom group name, or null when nothing in it says. */
    fun fromName(text: String?): StyleGroup? {
        val t = text?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        return NAME_RULES.firstOrNull { (re, _) -> re.containsMatchIn(t) }?.second
    }

    fun infer(result: PresetImportResult): StyleGroup =
        fromName(result.group) ?: fromName(result.name) ?: fromSettings(result.settings, result.toneCurve)

    /** A group from what the sliders do, checked most distinctive first. */
    fun fromSettings(s: DevelopSettings, curve: ImportedToneCurve? = null): StyleGroup {
        if (s[DevelopParam.BW] >= 0.5f) return StyleGroup.BW
        val temp = s[DevelopParam.TEMPERATURE]
        if (temp > 8f || warmSplit(s)) return StyleGroup.WARM
        if (temp < -8f) return StyleGroup.COOL
        val liftedBlacks = curve?.master?.points?.firstOrNull()?.let { it.x <= 5f && it.y > LIFT_THRESHOLD } ?: false
        if (s[DevelopParam.SATURATION] < -25f || liftedBlacks) return StyleGroup.SOFT
        if (s[DevelopParam.CONTRAST] > 25f || s[DevelopParam.VIBRANCE] > 25f) return StyleGroup.VIVID
        if (s[DevelopParam.GRAIN] > 0f) return StyleGroup.FILM
        return StyleGroup.NATURAL
    }

    /** A group for a LUT: what it does to a grey ramp and to saturated colours. */
    fun fromLut(lut: CubeLut, name: String? = null): StyleGroup {
        fromName(name)?.let { return it }
        val out = FloatArray(3)
        var chroma = 0f
        var warmth = 0f
        var blackLift = 0f
        val probes = listOf(
            floatArrayOf(0.8f, 0.2f, 0.2f), floatArrayOf(0.2f, 0.7f, 0.2f), floatArrayOf(0.2f, 0.3f, 0.8f),
            floatArrayOf(0.8f, 0.7f, 0.2f), floatArrayOf(0.6f, 0.4f, 0.3f),
        )
        for (p in probes) {
            lut.apply(p[0], p[1], p[2], out)
            chroma += (maxOf(out[0], out[1], out[2]) - minOf(out[0], out[1], out[2])) / (maxOf(p[0], p[1], p[2]) - minOf(p[0], p[1], p[2]))
        }
        chroma /= probes.size
        for (i in 1..4) {
            val g = i / 5f
            lut.apply(g, g, g, out)
            warmth += out[0] - out[2]
        }
        warmth /= 4f
        lut.apply(0f, 0f, 0f, out)
        blackLift = (out[0] + out[1] + out[2]) / 3f
        return when {
            chroma < 0.12f -> StyleGroup.BW
            warmth > 0.04f -> StyleGroup.WARM
            warmth < -0.04f -> StyleGroup.COOL
            chroma < 0.75f || blackLift > 0.08f -> StyleGroup.SOFT
            chroma > 1.25f -> StyleGroup.VIVID
            else -> StyleGroup.NATURAL
        }
    }

    private fun warmSplit(s: DevelopSettings): Boolean {
        val hiSat = s[DevelopParam.GRADE_HIGH_SAT]
        val hiHue = s[DevelopParam.GRADE_HIGH_HUE]
        return hiSat >= 10f && (hiHue in 20f..70f)
    }

    /** Point curves are in 0..255; a first point above this (≈ 0.08) means lifted, faded blacks. */
    private const val LIFT_THRESHOLD: Float = 20f
}
