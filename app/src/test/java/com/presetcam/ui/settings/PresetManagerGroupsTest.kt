package com.presetcam.ui.settings

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.PresetCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetManagerGroupsTest {

    private fun preset(id: String, name: String, category: PresetCategory, favourite: Boolean = false) =
        CameraPreset(id = id, name = name, category = category, favourite = favourite)

    @Test
    fun `groups follow the category order and leave empty categories out`() {
        val groups = PresetManagerGroups.of(
            listOf(preset("a", "Street", PresetCategory.FILM), preset("b", "Soft", PresetCategory.NATURAL)),
            "",
        )
        assertEquals(listOf(PresetCategory.NATURAL, PresetCategory.FILM), groups.map { it.category })
    }

    @Test
    fun `favourites come first inside a group, then by name`() {
        val groups = PresetManagerGroups.of(
            listOf(
                preset("a", "Zebra", PresetCategory.FILM),
                preset("b", "Alpha", PresetCategory.FILM),
                preset("c", "Mid", PresetCategory.FILM, favourite = true),
            ),
            "",
        )
        assertEquals(listOf("Mid", "Alpha", "Zebra"), groups.single().presets.map { it.name })
    }

    @Test
    fun `search matches every word in the name or category, ignoring case`() {
        val list = listOf(
            preset("a", "Warm Portra", PresetCategory.FILM),
            preset("b", "Warm night", PresetCategory.NIGHT),
            preset("c", "Cool", PresetCategory.FILM),
        )
        assertEquals(listOf("Warm Portra"), PresetManagerGroups.of(list, "  warm FILM ").flatMap { g -> g.presets.map { it.name } })
        assertEquals(listOf("Warm night"), PresetManagerGroups.of(list, "night").flatMap { g -> g.presets.map { it.name } })
        assertTrue(PresetManagerGroups.of(list, "nothing like this").isEmpty())
    }

    @Test
    fun `every built-in preset is listed exactly once`() {
        val listed = PresetManagerGroups.of(DefaultPresets.ALL, "").flatMap { it.presets }
        assertEquals(DefaultPresets.ALL.size, listed.size)
        assertEquals(DefaultPresets.ALL.map { it.id }.toSet(), listed.map { it.id }.toSet())
    }
}
