package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PresetStripTest {

    private fun preset(n: Int, favourite: Boolean) = CameraPreset(id = "user.$n", name = "P$n", favourite = favourite)

    @Test
    fun `the strip shows every favourite, with no limit`() {
        val visible = (1..12).map { preset(it, favourite = true) } + preset(13, favourite = false)
        val entries = PresetStrip.entries(visible, selectedId = "user.1")
        assertEquals((1..12).map { "user.$it" }, entries.map { it.preset.id })
        assertEquals(true, entries.all { it.starred })
    }

    @Test
    fun `a selected preset that isn't a favourite comes first, unstarred`() {
        val visible = listOf(preset(1, true), preset(2, false), preset(3, true))
        val entries = PresetStrip.entries(visible, selectedId = "user.2")
        assertEquals(listOf("user.2", "user.1", "user.3"), entries.map { it.preset.id })
        assertEquals(listOf(false, true, true), entries.map { it.starred })
    }

    @Test
    fun `a selection outside the visible presets adds nothing`() {
        val visible = listOf(preset(1, true))
        assertEquals(listOf("user.1"), PresetStrip.entries(visible, selectedId = "user.99").map { it.preset.id })
        assertEquals(emptyList<String>(), PresetStrip.entries(listOf(preset(2, false)), selectedId = null).map { it.preset.id })
    }
}
