package com.presetcam.ui.halo

import androidx.compose.ui.graphics.Color
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.Look
import com.presetcam.domain.LookGroup
import com.presetcam.domain.PresetGroup
import com.presetcam.domain.PresetGroups
import com.presetcam.ui.theme.Accents

/** How a preset looks everywhere in the app: its colour, its icon and one line that says what it does. */
internal data class PresetStyle(val accent: Color, val icon: Duo, val line: String)

internal object PresetStyles {
    private val OWN: Map<String, PresetStyle> = mapOf(
        "builtin.daily" to PresetStyle(Accents.Mono, Duo.Sun, "Balanced for every day"),
        "builtin.daylight_raw" to PresetStyle(Accents.Sand, Duo.Aperture, "Full RAW to edit later"),
        "builtin.action" to PresetStyle(Accents.Mint, Duo.Timer, "Freezes fast movement"),
        "builtin.smart_photo" to PresetStyle(Accents.Gold, Duo.StarFour, "Picks the best of several frames"),
        "builtin.golden_hour" to PresetStyle(Accents.Gold, Duo.SunHorizon, "Warm light, soft highlights"),
        "builtin.landscape" to PresetStyle(Accents.Sand, Duo.Mountains, "Sharp to the horizon"),
        "builtin.architecture" to PresetStyle(Accents.Sand, Duo.Buildings, "Straight lines, fine detail"),
        "builtin.food" to PresetStyle(Accents.Coral, Duo.ForkKnife, "Fresh colour, close focus"),
        "builtin.macro" to PresetStyle(Accents.Rose, Duo.Flower, "Tiny things, up close"),
        "builtin.kids_pets" to PresetStyle(Accents.Mint, Duo.PawPrint, "Fast shutter, sharp eyes"),
        "builtin.night" to PresetStyle(Accents.Violet, Duo.MoonStars, "Bright, clean nights"),
        "builtin.night_city" to PresetStyle(Accents.Violet, Duo.MoonStars, "Cool shadows, city glow"),
        "builtin.moon" to PresetStyle(Accents.Violet, Duo.Moon, "The moon, close and sharp"),
        "builtin.mono_street" to PresetStyle(Accents.Mono, Duo.FilmStrip, "Deep blacks, visible grain"),
        "builtin.film_400" to PresetStyle(Accents.Sand, Duo.FilmStrip, "Soft grain, warm"),
        "builtin.cinematic_film" to PresetStyle(Accents.Aqua, Duo.FilmSlate, "Teal shadows, warm light"),
        "builtin.cinematic_night" to PresetStyle(Accents.Violet, Duo.Buildings, "Deep blues, held lights"),
        "builtin.portrait_3x" to PresetStyle(Accents.Rose, Duo.UserFocus, "Soft background, sharp face"),
        "builtin.zoom_5x" to PresetStyle(Accents.Aqua, Duo.MagnifyingGlass, "Far away, held steady"),
    )

    fun of(preset: CameraPreset): PresetStyle = OWN[preset.id] ?: general(preset)

    private fun general(preset: CameraPreset): PresetStyle {
        val group = PresetGroups.groupOf(preset)
        val accent = if (preset.look.group == LookGroup.BW) Accents.Mono else accentOf(group)
        val icon = if (group == PresetGroup.MINE && preset.mode == CaptureMode.VIDEO) Duo.VideoCamera else iconOf(group)
        val line = if (preset.look == Look.NONE) group.label else "${group.label}, ${preset.look.label}"
        return PresetStyle(accent, icon, line)
    }

    fun accentOf(group: PresetGroup): Color = when (group) {
        PresetGroup.EVERYDAY -> Accents.Mono
        PresetGroup.PORTRAIT, PresetGroup.SOCIAL -> Accents.Rose
        PresetGroup.NIGHT -> Accents.Violet
        PresetGroup.LANDSCAPE -> Accents.Sand
        PresetGroup.ACTION -> Accents.Mint
        PresetGroup.FOOD_CLOSEUP, PresetGroup.MINE -> Accents.Coral
        PresetGroup.COLOUR_FILM, PresetGroup.HDR -> Accents.Gold
        PresetGroup.CINEMATIC -> Accents.Aqua
    }

    fun iconOf(group: PresetGroup): Duo = when (group) {
        PresetGroup.EVERYDAY -> Duo.Camera
        PresetGroup.PORTRAIT -> Duo.UserFocus
        PresetGroup.NIGHT -> Duo.MoonStars
        PresetGroup.LANDSCAPE -> Duo.Mountains
        PresetGroup.ACTION -> Duo.Timer
        PresetGroup.FOOD_CLOSEUP -> Duo.ForkKnife
        PresetGroup.COLOUR_FILM -> Duo.FilmStrip
        PresetGroup.CINEMATIC -> Duo.FilmSlate
        PresetGroup.SOCIAL -> Duo.Play
        PresetGroup.HDR -> Duo.SunDim
        PresetGroup.MINE -> Duo.Heart
    }
}
