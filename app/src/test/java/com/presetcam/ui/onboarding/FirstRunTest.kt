package com.presetcam.ui.onboarding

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
}
