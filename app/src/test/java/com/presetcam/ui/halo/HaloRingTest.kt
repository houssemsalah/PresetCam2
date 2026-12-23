package com.presetcam.ui.halo

import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.extras.CameraExtras
import com.presetcam.domain.extras.PresetShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HaloRingTest {
    private val photo = DefaultPresets.ALL.filter { it.mode == CaptureMode.PHOTO && it.facing == CameraFacing.BACK }
    private val shelf = PresetShelf.shelf(photo, CameraExtras(), keepId = null)

    @Test
    fun `turning to any preset keeps the ring on screen`() {
        val ring = HaloRing.presets(shelf, selectedId = null)
        assertTrue(ring.size >= 10)
        ring.forEach { assertTrue(it.name, HaloRing.shows(HaloRing.screenMode(ShootingMode.of(it), proChosen = false))) }
    }

    @Test
    fun `the dials come up only when Pro was chosen`() {
        assertEquals(ShootingMode.PHOTO, HaloRing.screenMode(ShootingMode.PRO, proChosen = false))
        assertEquals(ShootingMode.VIDEO, HaloRing.screenMode(ShootingMode.PRO_VIDEO, proChosen = false))
        assertEquals(ShootingMode.PRO, HaloRing.screenMode(ShootingMode.PRO, proChosen = true))
        assertEquals(ShootingMode.NIGHT, HaloRing.screenMode(ShootingMode.NIGHT, proChosen = false))
        assertFalse(HaloRing.shows(ShootingMode.PRO))
    }

    @Test
    fun `the preset in use is always on the ring`() {
        assertTrue(HaloRing.presets(shelf, DefaultPresets.DAYLIGHT_RAW.id).any { it.id == DefaultPresets.DAYLIGHT_RAW.id })
    }

    @Test
    fun `out of the box the ring holds colour, pets and black and white`() {
        val ids = HaloRing.presets(shelf, selectedId = null).map { it.id }
        assertTrue(ids.containsAll(listOf("builtin.daily", "builtin.golden_hour", "builtin.food", "builtin.kids_pets", "builtin.mono_street")))
        assertEquals("no doubles", ids.size, ids.toSet().size)
    }

    @Test
    fun `every built-in preset has a line to show`() {
        DefaultPresets.ALL.forEach { assertTrue(it.id, PresetStyles.of(it).line.isNotBlank()) }
    }
}
