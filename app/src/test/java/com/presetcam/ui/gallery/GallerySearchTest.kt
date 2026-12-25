package com.presetcam.ui.gallery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class GallerySearchTest {
    private val zone = ZoneOffset.ofHours(1)
    private val now = LocalDateTime.of(2026, 12, 23, 10, 0).toInstant(zone).toEpochMilli()

    private fun at(year: Int, month: Int, day: Int) = LocalDateTime.of(year, month, day, 12, 0).toInstant(zone).toEpochMilli()

    private fun photo(
        time: Long = now,
        video: Boolean = false,
        mime: String? = if (video) "video/mp4" else "image/jpeg",
        favourite: Boolean = false,
        album: String? = "PresetCam",
        name: String? = "PXL_1.jpg",
        preset: String? = null,
        place: String? = null,
    ) = GallerySearch.Fields(video, mime, favourite, time, album, name, preset, place)

    private fun matches(fields: GallerySearch.Fields, query: String) = GallerySearch.matches(fields, query, now, zone)

    @Test
    fun blankQueryShowsEverything() {
        assertTrue(matches(photo(), ""))
        assertTrue(matches(photo(video = true), "   "))
    }

    @Test
    fun kindsFindVideosPhotosRawAndFavourites() {
        assertTrue(matches(photo(video = true), "videos"))
        assertFalse(matches(photo(), "video"))
        assertTrue(matches(photo(), "photos"))
        assertTrue(matches(photo(mime = "image/x-adobe-dng"), "raw"))
        assertFalse(matches(photo(), "dng"))
        assertTrue(matches(photo(favourite = true), "favorites"))
        assertTrue(matches(photo(favourite = true), "Favoris"))
        assertFalse(matches(photo(), "favourite"))
    }

    @Test
    fun datesFindTodayYesterdayMonthsAndYears() {
        assertTrue(matches(photo(), "today"))
        assertTrue(matches(photo(time = at(2026, 12, 22)), "yesterday"))
        assertTrue(matches(photo(time = at(2026, 12, 22)), "hier"))
        assertFalse(matches(photo(time = at(2026, 12, 20)), "yesterday"))
        assertTrue(matches(photo(time = at(2026, 12, 2)), "dec"))
        assertTrue(matches(photo(time = at(2026, 12, 2)), "Décembre"))
        assertTrue(matches(photo(time = at(2025, 8, 2)), "août 2025"))
        assertFalse(matches(photo(time = at(2026, 8, 2)), "aout 2025"))
        assertTrue(matches(photo(time = at(2025, 3, 2)), "2025"))
    }

    @Test
    fun textFindsPresetAlbumAndFileName() {
        assertTrue(matches(photo(preset = "Kodak Portra 400"), "portra"))
        assertTrue(matches(photo(album = "Screenshots"), "screen"))
        assertTrue(matches(photo(name = "IMG_2041.jpg"), "2041"))
        assertFalse(matches(photo(preset = "Film"), "mono"))
    }

    @Test
    fun everyWordHasToMatch() {
        val portra = photo(time = at(2026, 12, 2), preset = "Kodak Portra 400")
        assertTrue(matches(portra, "portra dec"))
        assertFalse(matches(portra, "portra videos"))
        assertFalse(matches(portra, "portra 2025"))
    }

    @Test
    fun presetComesFromPresetCamsDescriptionOnly() {
        assertEquals("Film", GallerySearch.presetFromDescription("PresetCam preset: Film"))
        assertEquals("look Film 80%", GallerySearch.presetFromDescription("PresetCam preset: look Film 80%"))
        assertNull(GallerySearch.presetFromDescription("Samsung camera"))
        assertNull(GallerySearch.presetFromDescription("PresetCam preset:   "))
        // Photos taken after the rename carry the new name; both are read.
        assertEquals("Film", GallerySearch.presetFromDescription("Lumora preset: Film"))
        assertNull(GallerySearch.presetFromDescription(null))
    }

    @Test
    fun placeFindsTownRegionAndCountryWithoutAccents() {
        val marsa = photo(place = "La Marsa, Tunis, Tunisia")
        assertTrue(matches(marsa, "marsa"))
        assertTrue(matches(marsa, "Tunisia 2026"))
        assertFalse(matches(photo(), "marsa"))
        assertTrue(matches(photo(place = "Sidi Bou Saïd, Tunis, Tunisia"), "sidi bou said"))
    }

    @Test
    fun placeNamesDropBlanksAndRepeats() {
        assertEquals("La Marsa, Tunis, Tunisia", GallerySearch.placeName("La Marsa", "Tunis", "tunis", "Tunisia"))
        assertEquals("Ariana, Tunisia", GallerySearch.placeName(null, " ", "Ariana", "Tunisia"))
        assertNull(GallerySearch.placeName(null, ""))
        assertEquals("Ariana", GallerySearch.town("Ariana, Tunisia"))
    }
}
