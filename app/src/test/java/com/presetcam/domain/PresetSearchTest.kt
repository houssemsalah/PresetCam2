package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetSearchTest {

    private val all = DefaultPresets.ALL

    private fun ids(query: String): List<String> = PresetSearch.search(all, query).map { it.id }

    @Test
    fun `slow finds the slow motion presets first`() {
        assertEquals(
            setOf(DefaultPresets.SLOW_MO_120.id, DefaultPresets.SLOW_MO_240.id),
            ids("slow").take(2).toSet(),
        )
        assertEquals(setOf(DefaultPresets.SLOW_MO_120.id, DefaultPresets.SLOW_MO_240.id), ids("slow-mo").take(2).toSet())
    }

    @Test
    fun `raw finds the RAW presets by name first, then by setting`() {
        val found = ids("raw")
        assertEquals(setOf(DefaultPresets.DAYLIGHT_RAW.id, DefaultPresets.TRIPOD_NIGHT_RAW.id), found.take(2).toSet())
        // Every preset that saves RAW is found, whatever its name.
        all.filter { it.mode == CaptureMode.PHOTO && it.photoFormat.includesRaw }.forEach { assertTrue(it.name, it.id in found) }
    }

    @Test
    fun `macro finds the close-up preset`() {
        assertEquals(DefaultPresets.MACRO.id, ids("macro").first())
    }

    @Test
    fun `4k finds the 4K video preset first and every UHD video`() {
        val found = ids("4k")
        assertEquals(DefaultPresets.VIDEO_4K30.id, found.first())
        all.filter { it.mode == CaptureMode.VIDEO && it.video.quality == VideoQuality.UHD }.forEach { assertTrue(it.name, it.id in found) }
    }

    @Test
    fun `night lists presets named Night before others in the Night group`() {
        val found = ids("night")
        assertEquals(DefaultPresets.NIGHT.id, found.first())
        assertTrue(DefaultPresets.CONCERT.id in found)
        assertTrue(found.indexOf(DefaultPresets.NIGHT_STACK.id) < found.indexOf(DefaultPresets.CONCERT.id))
    }

    @Test
    fun `every word of the query must match`() {
        assertEquals(DefaultPresets.TRIPOD_NIGHT_RAW.id, ids("night raw").first())
        assertTrue(ids("night raw").none { it == DefaultPresets.DAYLIGHT_RAW.id })
        assertTrue(ids("zzzz").isEmpty())
    }

    @Test
    fun `a name prefix beats a word start, which beats a substring`() {
        val base = CameraPreset(id = "user.x", name = "x", look = Look.NONE)
        val prefix = base.copy(id = "user.1", name = "Golden")
        val wordStart = base.copy(id = "user.2", name = "My golden")
        val contains = base.copy(id = "user.3", name = "Ungolden")
        val p = PresetSearch.score("gold", prefix)
        val w = PresetSearch.score("gold", wordStart)
        val c = PresetSearch.score("gold", contains)
        assertTrue("prefix $p > word $w", p > w)
        assertTrue("word $w > contains $c", w > c)
        assertTrue(c > 0)
        assertEquals(listOf("user.1", "user.2", "user.3"), PresetSearch.search(listOf(contains, wordStart, prefix), "gold").map { it.id })
    }

    @Test
    fun `search ignores case and separators`() {
        assertEquals(DefaultPresets.KIDS_PETS.id, ids("KIDS & PETS").first())
        assertEquals(DefaultPresets.MACRO.id, ids("close-up").first())
    }

    @Test
    fun `a blank query returns the list unchanged`() {
        assertEquals(all, PresetSearch.search(all, "   "))
        assertEquals(0, PresetSearch.score("", DefaultPresets.DAILY))
    }

    @Test
    fun `settings keywords cover fps, tripod, zoom, hdr and selfie`() {
        assertTrue("60" in PresetSearch.keywords(DefaultPresets.SMOOTH_60))
        assertTrue("tripod" in PresetSearch.keywords(DefaultPresets.TRIPOD_NIGHT_RAW))
        assertTrue("zoom" in PresetSearch.keywords(DefaultPresets.ZOOM_5X))
        assertTrue("5x" in PresetSearch.keywords(DefaultPresets.ZOOM_5X))
        assertTrue("hdr" in PresetSearch.keywords(DefaultPresets.HDR_MERGE))
        assertTrue("selfie" in PresetSearch.keywords(DefaultPresets.SELFIE_NATURAL))
    }
}
