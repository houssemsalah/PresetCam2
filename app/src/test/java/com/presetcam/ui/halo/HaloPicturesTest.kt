package com.presetcam.ui.halo

import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.extras.PresetShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HaloPicturesTest {
    @Test
    fun `every preset has its own photo and no neighbours on the ring share one`() {
        val named = DefaultPresets.ALL.filter { it.id in PresetSamples.named }
        assertEquals(DefaultPresets.ALL.map { it.id }, named.map { it.id })
        val shelf = PresetShelf.DEFAULT_IDS.mapNotNull { id -> DefaultPresets.ALL.firstOrNull { it.id == id } }
        shelf.groupBy { it.mode to it.facing }.values.forEach { ring ->
            assertEquals(ring.size, ring.map(PresetSamples::of).toSet().size)
        }
    }

    @Test
    fun `the ambient light keeps a flat colour's hue and smooths an edge`() {
        val grey = IntArray(36 * 48) { 0xFF808080.toInt() }
        assertTrue(AmbientLight.soften(grey, 36, 48).all { it == 0xFF808080.toInt() })
        val split = IntArray(36 * 48) { if (it % 36 < 18) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val soft = AmbientLight.soften(split, 36, 48)
        val middle = soft[24 * 36 + 18] and 0xFF
        assertTrue("edge is $middle", middle in 90..190)
    }
}
