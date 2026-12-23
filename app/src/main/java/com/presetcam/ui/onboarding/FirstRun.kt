package com.presetcam.ui.onboarding

/**
 * What the first-run tour shows and when (docs/UX_ANALYSIS.md section 4 §2, F15).
 *
 * The tour is shown once, after the camera permission is granted, and can be skipped at any card.
 * Each card carries the tour version it was added in: when a later release adds a card and bumps
 * [CURRENT_VERSION], people who already saw the tour see only the new cards, the same way a
 * "What's new" screen works. Pure logic, so it is unit tested without Android.
 */
object FirstRun {
    /** Bump when cards are added; people who saw an older tour then see only the new cards. */
    const val CURRENT_VERSION = 1

    /** Most presets the optional last step lets people star. */
    const val MAX_FAVOURITES = 3

    /** One answer to "What do you love to shoot?": the built-in preset it puts at the front of the ring. */
    data class Interest(val label: String, val presetId: String)

    /** The six picture tiles of the welcome screen (docs/v2-plus, screen 01), in reading order. */
    val INTERESTS: List<Interest> = listOf(
        Interest("Sunsets", "builtin.golden_hour"),
        Interest("Pets", "builtin.kids_pets"),
        Interest("Night", "builtin.night_city"),
        Interest("Food", "builtin.food"),
        Interest("Travel", "builtin.landscape"),
        Interest("Street", "builtin.mono_street"),
    )

    /** Picked when the welcome opens and none of the tiles' presets is a favourite yet, as in the design. */
    val DEFAULT_PICKS: List<String> = listOf("builtin.golden_hour", "builtin.night_city")

    /**
     * What the welcome opens with: the tiles' presets that are already favourites, or [DEFAULT_PICKS]
     * when there are none, never more than [MAX_FAVOURITES].
     */
    fun initialPicks(favourites: Set<String>, tiles: List<Interest>): List<String> {
        val ids = tiles.map { it.presetId }
        val already = ids.filter { it in favourites }
        return (already.ifEmpty { DEFAULT_PICKS.filter { it in ids } }).take(MAX_FAVOURITES)
    }

    /** The tiles whose preset is on the phone, so a removed or renamed preset never shows an empty tile. */
    fun interestsFor(presetIds: Set<String>): List<Interest> = INTERESTS.filter { it.presetId in presetIds }

    enum class Card(val sinceVersion: Int) {
        /** Presets set up the whole camera for a kind of shot. */
        PRESETS(1),

        /** Looks are colour styles, with an intensity. */
        LOOKS(1),

        /** The gallery and the editor. */
        GALLERY(1),
    }

    /** Cards for someone who last saw tour [seenVersion] (0 = never), in order. */
    fun cardsToShow(seenVersion: Int): List<Card> = Card.entries.filter { it.sinceVersion > seenVersion }

    /**
     * Whether to show the tour now: only with the camera permission granted (the system dialog
     * and the permission screen come first) and only when there is at least one card not seen.
     */
    fun shouldShow(seenVersion: Int, cameraGranted: Boolean): Boolean =
        cameraGranted && cardsToShow(seenVersion).isNotEmpty()

    /**
     * The optional "pick your favourites" step is offered only on a first ever tour: someone
     * seeing only new cards after an update already has their favourites.
     */
    fun offerFavouritesStep(seenVersion: Int): Boolean = seenVersion == 0

    /**
     * Selection in the favourites step: tapping a chosen preset removes it; tapping another adds
     * it while fewer than [max] are chosen, and is ignored once [max] are chosen.
     */
    fun toggle(selected: List<String>, id: String, max: Int = MAX_FAVOURITES): List<String> = when {
        id in selected -> selected - id
        selected.size >= max -> selected
        else -> selected + id
    }
}
