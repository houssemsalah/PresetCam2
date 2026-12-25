package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetGroupsTest {

    @Test
    fun `every built-in has a real category and a group other than Mine`() {
        DefaultPresets.ALL.forEach { preset ->
            assertNotEquals(preset.name, PresetCategory.CUSTOM, preset.category)
            assertNotEquals(preset.name, PresetGroup.MINE, PresetGroups.groupOf(preset))
        }
    }

    @Test
    fun `built-in ids are unique`() {
        assertEquals(DefaultPresets.ALL.size, DefaultPresets.ALL.map { it.id }.toSet().size)
    }

    @Test
    fun `misfiled presets are in the right group`() {
        val expected = mapOf(
            DefaultPresets.ACTION to PresetGroup.ACTION,
            DefaultPresets.KIDS_PETS to PresetGroup.ACTION,
            DefaultPresets.SMOOTH_60 to PresetGroup.ACTION,
            DefaultPresets.SPORT_5X to PresetGroup.ACTION,
            DefaultPresets.SLOW_MO_120 to PresetGroup.ACTION,
            DefaultPresets.SLOW_MO_240 to PresetGroup.ACTION,
            DefaultPresets.CONCERT to PresetGroup.NIGHT,
            DefaultPresets.CINEMATIC_NIGHT to PresetGroup.NIGHT,
            DefaultPresets.MACRO to PresetGroup.FOOD_CLOSEUP,
            DefaultPresets.FOOD to PresetGroup.FOOD_CLOSEUP,
            DefaultPresets.VIDEO_4K30 to PresetGroup.EVERYDAY,
            DefaultPresets.ZOOM_5X to PresetGroup.EVERYDAY,
            DefaultPresets.VIVID to PresetGroup.COLOUR_FILM,
            DefaultPresets.MUTED to PresetGroup.COLOUR_FILM,
            DefaultPresets.VIVID_EVERYDAY to PresetGroup.COLOUR_FILM,
            DefaultPresets.TRUE_TONE_EVERYDAY to PresetGroup.COLOUR_FILM,
            DefaultPresets.DAILY to PresetGroup.EVERYDAY,
            DefaultPresets.NIGHT to PresetGroup.NIGHT,
            DefaultPresets.HDR_MERGE to PresetGroup.HDR,
            DefaultPresets.REELS to PresetGroup.SOCIAL,
            DefaultPresets.CINEMATIC_24 to PresetGroup.CINEMATIC,
        )
        expected.forEach { (preset, group) -> assertEquals(preset.name, group, PresetGroups.groupOf(preset)) }
    }

    @Test
    fun `selfies are filed by what they do`() {
        assertEquals(PresetGroup.EVERYDAY, PresetGroups.groupOf(DefaultPresets.SELFIE_NATURAL))
        assertEquals(PresetGroup.PORTRAIT, PresetGroups.groupOf(DefaultPresets.SELFIE_PORTRAIT))
        assertEquals(PresetGroup.PORTRAIT, PresetGroups.groupOf(DefaultPresets.SELFIE_BEAUTY))
        assertEquals(PresetGroup.NIGHT, PresetGroups.groupOf(DefaultPresets.SELFIE_NIGHT))
        assertEquals(PresetGroup.COLOUR_FILM, PresetGroups.groupOf(DefaultPresets.SELFIE_MONO))
    }

    @Test
    fun `a stored copy of a built-in with an old category still lands in its group`() {
        val storedConcert = DefaultPresets.CONCERT.copy(category = PresetCategory.SPORT, builtIn = false, favourite = true)
        assertEquals(PresetGroup.NIGHT, PresetGroups.groupOf(storedConcert))
        val storedAction = DefaultPresets.ACTION.copy(category = PresetCategory.NATURAL, builtIn = false)
        assertEquals(PresetGroup.ACTION, PresetGroups.groupOf(storedAction))
    }

    @Test
    fun `the person's own and imported presets are under Mine`() {
        val custom = CameraPreset(id = "user.1", name = "My preset")
        assertEquals(PresetGroup.MINE, PresetGroups.groupOf(custom))
        val importedNight = DefaultPresets.NIGHT.copy(id = "import.night", name = "Imported night", builtIn = false)
        assertEquals(PresetGroup.MINE, PresetGroups.groupOf(importedNight))
        assertEquals(PresetGroup.MINE, PresetGroups.groupOf(PresetCategory.CUSTOM))
    }

    @Test
    fun `every category maps to a group and iPhone style is Everyday`() {
        PresetCategory.entries.forEach { PresetGroups.groupOf(it) }
        assertEquals(PresetGroup.EVERYDAY, PresetGroups.groupOf(PresetCategory.IPHONE_STYLE))
        assertEquals(PresetGroup.ACTION, PresetGroups.groupOf(PresetCategory.SPORT))
    }

    @Test
    fun `the built-ins fill every group but Mine, in display order`() {
        assertEquals(PresetGroup.entries - PresetGroup.MINE, PresetGroups.groupsPresent(DefaultPresets.ALL))
        val withMine = DefaultPresets.ALL + CameraPreset(id = "user.1", name = "Mine")
        assertEquals(PresetGroup.MINE, PresetGroups.groupsPresent(withMine).last())
    }

    @Test
    fun `every look has a group and the grouping lists each look once, Pro last`() {
        Look.entries.forEach { assertTrue(it.name, it.group in LookGroup.entries) }
        val grouped = LookGroup.grouped()
        assertEquals(Look.entries.toSet(), grouped.flatMap { it.second }.toSet())
        assertEquals(Look.entries.size, grouped.sumOf { it.second.size })
        assertEquals(LookGroup.PRO, grouped.last().first)
        assertEquals(listOf(Look.FLAT_LOG), grouped.last().second)
        assertEquals(LookGroup.BW, Look.MONO_RED.group)
        assertEquals(LookGroup.NATURAL, Look.NONE.group)
    }

    @Test
    fun `grouping a subset keeps only the groups present`() {
        val grouped = LookGroup.grouped(listOf(Look.TONED_MONO, Look.NATURAL))
        assertEquals(listOf(LookGroup.NATURAL, LookGroup.BW), grouped.map { it.first })
    }

    @Test
    fun `essentials are twenty-one real presets and every preset is kept`() {
        val ids = DefaultPresets.ALL.map { it.id }
        assertEquals(52, ids.size)
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(21, PresetGroups.ESSENTIAL_IDS.size)
        assertTrue(PresetGroups.ESSENTIAL_IDS.all { it in ids })
        assertTrue(DefaultPresets.ALL.filter { it.id in PresetGroups.ESSENTIAL_IDS }.all { PresetGroups.isEssential(it) })
    }

    @Test
    fun `a favourite or your own preset is always in essentials`() {
        val other = DefaultPresets.ALL.first { it.id !in PresetGroups.ESSENTIAL_IDS }
        assertTrue(PresetGroups.isEssential(other.copy(favourite = true)))
        assertTrue(PresetGroups.isEssential(other.copy(id = "user.mine", builtIn = false)))
    }
}
