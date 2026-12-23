package com.presetcam.ui.presets

import androidx.compose.ui.graphics.Color
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.PresetGroup
import com.presetcam.domain.PresetGroups
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.PresetStyles
import com.presetcam.ui.theme.Accents

/** The shelves of the presets page: which ones there are, what is on them and how they look. */
internal object PresetShelves {
    const val FOR_YOU = "for_you"
    const val ALL = "all"

    /** The groups people look for first; the others follow in their usual order. */
    private val FIRST = listOf(PresetGroup.NIGHT, PresetGroup.FOOD_CLOSEUP, PresetGroup.PORTRAIT, PresetGroup.COLOUR_FILM, PresetGroup.LANDSCAPE)

    /** "For you" opens on a varied set: a night, a plate, a pet, a film look, and so on. */
    private val OPENING = listOf(
        "builtin.night_city", "builtin.food", "builtin.kids_pets", "builtin.cinematic_film", "builtin.mono_street", "builtin.landscape",
        "builtin.cinematic_night", "builtin.golden_hour", "builtin.film_400", "builtin.daily", "builtin.portrait_3x", "builtin.macro",
    ).withIndex().associate { (index, id) -> id to index }

    /** Cards of two heights give the page its rhythm: the first and fourth of every eight are tall. */
    private const val TALL = 228
    private const val SHORT = 176
    private const val CYCLE = 8
    private val TALL_AT = setOf(0, 3)

    fun groups(presets: List<CameraPreset>): List<PresetGroup> {
        val present = PresetGroups.groupsPresent(presets)
        return FIRST.filter { it in present } + present.filter { it !in FIRST }
    }

    /** The presets on the shelf [key]: "For you", everything, or one group by its name. */
    fun of(presets: List<CameraPreset>, key: String): List<CameraPreset> = when (key) {
        FOR_YOU -> presets
            .filter { PresetGroups.isEssential(it) || it.id in OPENING }
            .sortedBy { if (PresetGroups.isBuiltIn(it)) OPENING[it.id] ?: OPENING.size else -1 }
        ALL -> presets
        else -> presets.filter { PresetGroups.groupOf(it).name == key }
    }

    fun cardHeight(index: Int): Int = if (index % CYCLE in TALL_AT) TALL else SHORT

    /** One word each, so several fit on the screen. */
    fun label(group: PresetGroup): String = when (group) {
        PresetGroup.PORTRAIT -> "People"
        PresetGroup.FOOD_CLOSEUP -> "Food"
        PresetGroup.COLOUR_FILM -> "Film"
        PresetGroup.LANDSCAPE -> "Travel"
        else -> group.label
    }

    fun colour(group: PresetGroup): Color = when (group) {
        PresetGroup.COLOUR_FILM -> Accents.Sand
        PresetGroup.LANDSCAPE -> Accents.Aqua
        else -> PresetStyles.accentOf(group)
    }

    fun icon(group: PresetGroup): Duo = if (group == PresetGroup.LANDSCAPE) Duo.MapPin else PresetStyles.iconOf(group)
}
