package com.presetcam.domain.extras

import com.presetcam.domain.DefaultPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetShelfTest {
    private val all = DefaultPresets.ALL

    @Test
    fun `every default shelf id is a real built-in preset`() {
        val ids = all.map { it.id }.toSet()
        PresetShelf.DEFAULT_IDS.forEach { assertTrue("missing $it", it in ids) }
    }

    @Test
    fun `the default shelf holds a set for each camera and mode`() {
        val shelf = PresetShelf.shelf(all, CameraExtras(), keepId = null)
        assertEquals(PresetShelf.DEFAULT_IDS, shelf.map { it.id }.toSet())
        assertEquals(all.size - PresetShelf.DEFAULT_IDS.size, PresetShelf.hiddenCount(all, CameraExtras()))
    }

    @Test
    fun `the shelf keeps the strip's order`() {
        val shelf = PresetShelf.shelf(all, CameraExtras(), keepId = null)
        assertEquals(all.filter { it in shelf }, shelf)
    }

    @Test
    fun `the selected preset stays on the strip even when it is not on the shelf`() {
        val hidden = all.first { it.id !in PresetShelf.DEFAULT_IDS }
        assertTrue(PresetShelf.shelf(all, CameraExtras(), keepId = hidden.id).any { it.id == hidden.id })
    }

    @Test
    fun `own presets and favourites are always on the shelf`() {
        val own = DefaultPresets.DAILY.copy(id = "user.123", name = "Mine")
        val fav = all.first { it.id !in PresetShelf.DEFAULT_IDS }.copy(favourite = true)
        assertTrue(PresetShelf.onShelf(own, CameraExtras()))
        assertTrue(PresetShelf.onShelf(fav, CameraExtras()))
    }

    @Test
    fun `toggling adds a hidden built-in and removes a shown one`() {
        val extra = all.first { it.id !in PresetShelf.DEFAULT_IDS }
        val added = PresetShelf.toggle(CameraExtras(), extra)
        assertTrue(PresetShelf.onShelf(extra, added))
        val removed = PresetShelf.toggle(added, extra)
        assertFalse(PresetShelf.onShelf(extra, removed))
        val daily = DefaultPresets.DAILY
        val noDaily = PresetShelf.toggle(CameraExtras(), daily)
        assertFalse(PresetShelf.onShelf(daily, noDaily))
        assertTrue(PresetShelf.onShelf(daily, PresetShelf.toggle(noDaily, daily)))
    }

    @Test
    fun `reset brings back the built-in shelf`() {
        val changed = PresetShelf.toggle(CameraExtras(), DefaultPresets.DAILY)
        assertEquals(CameraExtras(), PresetShelf.reset(changed))
    }

    @Test
    fun `unstarring a suggested built-in takes it off the strip and starring brings it back`() {
        val daily = DefaultPresets.DAILY
        val off = PresetShelf.favouriteChanged(CameraExtras(), daily, nowFavourite = false)
        assertFalse(PresetShelf.onShelf(daily.copy(favourite = false), off))
        val on = PresetShelf.favouriteChanged(off, daily, nowFavourite = true)
        assertTrue(PresetShelf.onShelf(daily.copy(favourite = true), on))
        assertTrue(PresetShelf.onShelf(daily.copy(favourite = false), on))
    }
}
