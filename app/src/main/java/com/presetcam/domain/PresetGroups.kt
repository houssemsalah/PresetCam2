package com.presetcam.domain

/**
 * The groups the preset browser shows, in display order. They are what a person looks for
 * ("something for night", "something for my kids"), not the stored [PresetCategory]: selfies
 * are spread over the groups by what they do, and the Sport category is shown as Action.
 *
 * Pure display data. The stored category is never rewritten, so saved and imported presets
 * need no migration.
 */
enum class PresetGroup(val label: String) {
    EVERYDAY("Everyday"),
    PORTRAIT("Portrait"),
    NIGHT("Night"),
    LANDSCAPE("Landscape"),
    ACTION("Action"),
    FOOD_CLOSEUP("Food & close-up"),
    COLOUR_FILM("Colour & film"),
    CINEMATIC("Cinematic"),
    SOCIAL("Social"),
    HDR("HDR"),
    MINE("Mine"),
}

object PresetGroups {

    /**
     * Built-ins whose group is not what their stored category says (UX analysis §B2), plus the
     * selfies, which the browser files by purpose. Keyed by id so a stored copy of a built-in
     * (favourite flag saved, older category) still lands in the right group.
     */
    private val BUILT_IN_GROUP: Map<String, PresetGroup> = mapOf(
        "builtin.action" to PresetGroup.ACTION,
        "builtin.kids_pets" to PresetGroup.ACTION,
        "builtin.sport_5x" to PresetGroup.ACTION,
        "builtin.smooth_60" to PresetGroup.ACTION,
        "builtin.slow_mo_120" to PresetGroup.ACTION,
        "builtin.slow_mo_240" to PresetGroup.ACTION,
        "builtin.concert" to PresetGroup.NIGHT,
        "builtin.cinematic_night" to PresetGroup.NIGHT,
        "builtin.selfie_night" to PresetGroup.NIGHT,
        "builtin.macro" to PresetGroup.FOOD_CLOSEUP,
        PresetIds.VIDEO_4K30 to PresetGroup.EVERYDAY,
        "builtin.zoom_5x" to PresetGroup.EVERYDAY,
        "builtin.selfie_natural" to PresetGroup.EVERYDAY,
        "builtin.selfie_portrait" to PresetGroup.PORTRAIT,
        "builtin.selfie_beauty" to PresetGroup.PORTRAIT,
        "builtin.vivid" to PresetGroup.COLOUR_FILM,
        "builtin.muted" to PresetGroup.COLOUR_FILM,
        "builtin.vivid_everyday" to PresetGroup.COLOUR_FILM,
        "builtin.true_tone" to PresetGroup.COLOUR_FILM,
        "builtin.selfie_mono" to PresetGroup.COLOUR_FILM,
        "builtin.selfie_bright" to PresetGroup.COLOUR_FILM,
        "builtin.selfie_warm" to PresetGroup.COLOUR_FILM,
    )

    /**
     * The 20 built-ins the browser opens on (ledger 7.11 asked for about 20 instead of every
     * preset at once): one good choice for each kind of shot. Every other preset stays one tap
     * away under All; none is removed.
     */
    val ESSENTIAL_IDS: List<String> = listOf(
        "builtin.original", "builtin.daily", "builtin.smart_photo", "builtin.daylight_raw", "builtin.portrait_3x",
        "builtin.night", "builtin.night_city", "builtin.action", "builtin.kids_pets",
        "builtin.zoom_5x", "builtin.landscape", "builtin.golden_hour", "builtin.food",
        "builtin.selfie_natural", "builtin.selfie_portrait", PresetIds.VIDEO_4K30, "builtin.cinematic_24",
        "builtin.slow_mo_120", "builtin.reels", "builtin.film_400", "builtin.mono_street",
    )

    private val ESSENTIAL_SET: Set<String> by lazy { ESSENTIAL_IDS.toHashSet() }

    /** In the Essentials view: one of [ESSENTIAL_IDS], a favourite, or the person's own preset. */
    fun isEssential(preset: CameraPreset): Boolean = preset.favourite || preset.id in ESSENTIAL_SET || !isBuiltIn(preset)

    private val BUILT_IN_IDS: Set<String> by lazy { DefaultPresets.ALL.mapTo(HashSet()) { it.id } }

    /** True for a built-in preset, also when the stored copy lost its [CameraPreset.builtIn] flag. */
    fun isBuiltIn(preset: CameraPreset): Boolean = preset.builtIn || preset.id in BUILT_IN_IDS

    /** The group a preset is shown in. The person's own and imported presets are under Mine. */
    fun groupOf(preset: CameraPreset): PresetGroup {
        if (!isBuiltIn(preset)) return PresetGroup.MINE
        return BUILT_IN_GROUP[preset.id] ?: groupOf(preset.category)
    }

    /** The category's default group (IPHONE_STYLE is not shown in the UI: it is Everyday). */
    fun groupOf(category: PresetCategory): PresetGroup = when (category) {
        PresetCategory.NATURAL, PresetCategory.IPHONE_STYLE, PresetCategory.SELFIE -> PresetGroup.EVERYDAY
        PresetCategory.PORTRAIT -> PresetGroup.PORTRAIT
        PresetCategory.NIGHT -> PresetGroup.NIGHT
        PresetCategory.LANDSCAPE -> PresetGroup.LANDSCAPE
        PresetCategory.SPORT -> PresetGroup.ACTION
        PresetCategory.FOOD -> PresetGroup.FOOD_CLOSEUP
        PresetCategory.FILM -> PresetGroup.COLOUR_FILM
        PresetCategory.CINEMATIC -> PresetGroup.CINEMATIC
        PresetCategory.SOCIAL -> PresetGroup.SOCIAL
        PresetCategory.HDR -> PresetGroup.HDR
        PresetCategory.CUSTOM -> PresetGroup.MINE
    }

    /** The groups that hold at least one of [presets], in display order. */
    fun groupsPresent(presets: List<CameraPreset>): List<PresetGroup> {
        val present = presets.mapTo(HashSet()) { groupOf(it) }
        return PresetGroup.entries.filter { it in present }
    }
}
