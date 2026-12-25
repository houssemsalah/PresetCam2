package com.presetcam.ui.gallery

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class OwnPhotosQueryTest {
    @Test
    fun `photos and videos from the Lumora folders and the old PresetCam ones`() {
        val selection = OwnPhotosQuery.selection(includeVideos = true)
        assertEquals("media_type IN (1, 3) AND (relative_path LIKE ? OR relative_path LIKE ? OR relative_path LIKE ? OR relative_path LIKE ?)", selection)
        assertArrayEquals(arrayOf("Pictures/Lumora%", "Movies/Lumora%", "Pictures/PresetCam%", "Movies/PresetCam%"), OwnPhotosQuery.selectionArgs(includeVideos = true))
        // One argument per placeholder.
        assertEquals(selection.count { it == '?' }, OwnPhotosQuery.selectionArgs(true).size)
    }

    @Test
    fun `photos only`() {
        val selection = OwnPhotosQuery.selection(includeVideos = false)
        assertEquals("media_type = 1 AND (relative_path LIKE ? OR relative_path LIKE ?)", selection)
        assertArrayEquals(arrayOf("Pictures/Lumora%", "Pictures/PresetCam%"), OwnPhotosQuery.selectionArgs(includeVideos = false))
    }

    @Test
    fun `newest first and the columns the list reads`() {
        assertEquals("date_added DESC, _id DESC", OwnPhotosQuery.SORT_ORDER)
        listOf("_id", "media_type", "datetaken", "date_added", "mime_type", "duration").forEach {
            assertTrue(it, it in OwnPhotosQuery.projection)
        }
    }

    @Test
    fun `time taken wins over time added`() {
        assertEquals(5_000L, OwnPhotosQuery.timeMillis(5_000L, 9L))
        assertEquals(9_000L, OwnPhotosQuery.timeMillis(0L, 9L))
    }

    @Test
    fun `date headers group newest first by day`() {
        val zone = ZoneOffset.UTC
        fun at(day: LocalDate, hour: Int) = day.atTime(hour, 0).toInstant(zone).toEpochMilli()
        val today = LocalDate.of(2026, 12, 22)
        val now = at(today, 18)
        val times = listOf(at(today, 10), at(today, 9), at(today.minusDays(1), 20), at(LocalDate.of(2025, 3, 1), 12))
        val groups = GalleryDays.group(times, { it }, now, zone, Locale.UK)
        assertEquals(listOf("Today", "Yesterday", "1 March 2025"), groups.map { it.first })
        assertEquals(2, groups[0].second.size)
        assertEquals("21 November", GalleryDays.header(LocalDate.of(2026, 11, 21), today, Locale.UK))
    }

    @Test
    fun `all photos and one album use the phone's folders`() {
        assertEquals("media_type IN (1, 3)", OwnPhotosQuery.phoneSelection(includeVideos = true, album = null))
        assertEquals("media_type = 1 AND bucket_display_name = ?", OwnPhotosQuery.phoneSelection(includeVideos = false, album = "Camera"))
        assertEquals(listOf("Camera"), OwnPhotosQuery.phoneSelectionArgs("Camera")?.toList())
        assertEquals(null, OwnPhotosQuery.phoneSelectionArgs(null))
    }

    @Test
    fun `albums list Camera first then the biggest`() {
        val albums = OwnPhotosQuery.albums(mapOf("WhatsApp Images" to 40, "Screenshots" to 90, "Camera" to 12, "Download" to 70, "" to 3))
        assertEquals(listOf("Camera", "Screenshots", "Download", "WhatsApp Images"), albums.map { it.first })
        assertEquals(12, albums.first().second)
    }
}
