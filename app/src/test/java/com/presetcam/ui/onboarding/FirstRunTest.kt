package com.presetcam.ui.onboarding

import com.presetcam.domain.DefaultPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstRunTest {
    @Test
    fun aFirstLaunchShowsEveryCardInOrder() {
        assertEquals(listOf(FirstRun.Card.PRESETS, FirstRun.Card.LOOKS, FirstRun.Card.GALLERY), FirstRun.cardsToShow(0))
    }

    @Test
    fun theTourIsNotShownAgainOnceSeen() {
        assertTrue(FirstRun.cardsToShow(FirstRun.CURRENT_VERSION).isEmpty())
        assertFalse(FirstRun.shouldShow(FirstRun.CURRENT_VERSION, cameraGranted = true))
    }

    @Test
    fun onlyWithTheCameraPermission() {
        assertFalse(FirstRun.shouldShow(0, cameraGranted = false))
        assertTrue(FirstRun.shouldShow(0, cameraGranted = true))
    }

    @Test
    fun everyCardBelongsToAReleasedVersion() {
        FirstRun.Card.entries.forEach { assertTrue("${it.name} is newer than the tour version", it.sinceVersion in 1..FirstRun.CURRENT_VERSION) }
    }

    @Test
    fun theFavouritesStepIsOnlyForAFirstTour() {
        assertTrue(FirstRun.offerFavouritesStep(0))
        assertFalse(FirstRun.offerFavouritesStep(1))
    }

    @Test
    fun favouritesToggleAndStopAtThree() {
        var chosen = emptyList<String>()
        listOf("a", "b", "c", "d").forEach { chosen = FirstRun.toggle(chosen, it) }
        assertEquals(listOf("a", "b", "c"), chosen)
        chosen = FirstRun.toggle(chosen, "b")
        assertEquals(listOf("a", "c"), chosen)
        chosen = FirstRun.toggle(chosen, "d")
        assertEquals(listOf("a", "c", "d"), chosen)
    }

    @Test
    fun everyInterestTileIsABuiltInPhotoPresetAndShowsOnce() {
        val ids = DefaultPresets.ALL.map { it.id }.toSet()
        assertEquals(6, FirstRun.INTERESTS.size)
        assertEquals(FirstRun.INTERESTS, FirstRun.interestsFor(ids))
        assertEquals(FirstRun.INTERESTS.size, FirstRun.INTERESTS.map { it.presetId }.toSet().size)
    }

    @Test
    fun aMissingPresetDropsItsTile() {
        val ids = DefaultPresets.ALL.map { it.id }.toSet() - "builtin.food"
        assertFalse(FirstRun.interestsFor(ids).any { it.label == "Food" })
        assertEquals(5, FirstRun.interestsFor(ids).size)
    }

    @Test
    fun theWelcomeTilesFollowTheDesign() {
        assertEquals(listOf("Sunsets", "Pets", "Night", "Food", "Travel", "Street"), FirstRun.INTERESTS.map { it.label })
    }

    @Test
    fun theWelcomeOpensWithSunsetsAndNightPicked() {
        assertEquals(listOf("builtin.golden_hour", "builtin.night_city"), FirstRun.initialPicks(emptySet(), FirstRun.INTERESTS))
    }

    @Test
    fun existingFavouritesAmongTheTilesWinOverTheDefaults() {
        val picks = FirstRun.initialPicks(setOf("builtin.food", "builtin.daily"), FirstRun.INTERESTS)
        assertEquals(listOf("builtin.food"), picks)
    }

    @Test
    fun aDefaultWhosePresetIsGoneIsNotPicked() {
        val tiles = FirstRun.INTERESTS.filter { it.presetId != "builtin.night_city" }
        assertEquals(listOf("builtin.golden_hour"), FirstRun.initialPicks(emptySet(), tiles))
    }
}
