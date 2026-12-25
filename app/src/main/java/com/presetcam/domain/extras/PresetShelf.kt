package com.presetcam.domain.extras

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.PresetIds

/**
 * The preset shelf: about twenty-three presets on the strip, the rest a tap away under "All". The
 * built-in set covers each camera and mode once (daily, portrait, night, action, zoom, landscape,
 * food, macro, RAW, golden hour, pets, black and white; selfies; 4K, cinematic, smooth, slow motion, HDR; vlog). The user's own
 * presets and favourites are always on the shelf unless taken off by hand.
 */
object PresetShelf {

    val DEFAULT_IDS: Set<String> = linkedSetOf(
        // Back camera photo. Original, the plain camera, first.
        "builtin.original",
        "builtin.daily",
        "builtin.smart_photo",
        "builtin.portrait_3x",
        "builtin.night",
        "builtin.action",
        "builtin.zoom_5x",
        "builtin.landscape",
        "builtin.food",
        "builtin.macro",
        "builtin.daylight_raw",
        // Colour, a fast one and black and white: the ring shows them as live pictures.
        "builtin.golden_hour",
        "builtin.kids_pets",
        "builtin.mono_street",
        // Front camera photo.
        "builtin.selfie_natural",
        "builtin.selfie_portrait",
        "builtin.selfie_beauty",
        "builtin.selfie_night",
        // Back camera video.
        PresetIds.VIDEO_4K30,
        "builtin.cinematic_24",
        "builtin.smooth_60",
        "builtin.slow_mo_240",
        "builtin.hdr_60",
        // Front camera video.
        "builtin.vlog_selfie",
    )

    private const val BUILT_IN_PREFIX = "builtin."

    fun isBuiltIn(id: String): Boolean = id.startsWith(BUILT_IN_PREFIX)

    /** True when [preset] sits on the shelf (not only under "All"). */
    fun onShelf(preset: CameraPreset, extras: CameraExtras): Boolean {
        val id = preset.id
        if (id in extras.hiddenPresets) return false
        return preset.favourite || !isBuiltIn(id) || id in DEFAULT_IDS || id in extras.shownPresets
    }

    /**
     * The shelf part of [presets], in their order. [keepId] (the selected preset) always stays,
     * so choosing a preset from "All" never makes it vanish from the strip.
     */
    fun shelf(presets: List<CameraPreset>, extras: CameraExtras, keepId: String?): List<CameraPreset> =
        presets.filter { it.id == keepId || onShelf(it, extras) }

    /** How many presets of [presets] are not on the shelf. */
    fun hiddenCount(presets: List<CameraPreset>, extras: CameraExtras): Int = presets.count { !onShelf(it, extras) }

    /** Puts [id] on the shelf or takes it off. */
    fun toggle(extras: CameraExtras, preset: CameraPreset): CameraExtras {
        val id = preset.id
        return if (onShelf(preset, extras)) {
            extras.copy(hiddenPresets = extras.hiddenPresets + id, shownPresets = extras.shownPresets - id)
        } else {
            val shown = if (isBuiltIn(id) && id !in DEFAULT_IDS && !preset.favourite) extras.shownPresets + id else extras.shownPresets
            extras.copy(hiddenPresets = extras.hiddenPresets - id, shownPresets = shown)
        }
    }

    /**
     * The user starred or unstarred [preset]. A star always puts it on the shelf; taking the star off a
     * built-in takes it off the shelf too, even one of the suggested ones, so the strip shows what was
     * asked for. The user's own presets stay on the shelf either way.
     */
    fun favouriteChanged(extras: CameraExtras, preset: CameraPreset, nowFavourite: Boolean): CameraExtras {
        val id = preset.id
        return when {
            nowFavourite -> extras.copy(hiddenPresets = extras.hiddenPresets - id)
            isBuiltIn(id) -> extras.copy(hiddenPresets = extras.hiddenPresets + id, shownPresets = extras.shownPresets - id)
            else -> extras
        }
    }

    /** Back to the built-in shelf. */
    fun reset(extras: CameraExtras): CameraExtras = extras.copy(shownPresets = emptySet(), hiddenPresets = emptySet())
}
