package com.presetcam.domain.extras

import com.presetcam.domain.ShootingMode
import com.presetcam.domain.ShootingMode.AUTO
import com.presetcam.domain.ShootingMode.BEAUTY
import com.presetcam.domain.ShootingMode.NIGHT
import com.presetcam.domain.ShootingMode.PHOTO
import com.presetcam.domain.ShootingMode.PORTRAIT
import com.presetcam.domain.ShootingMode.PRO
import com.presetcam.domain.ShootingMode.PRO_VIDEO
import com.presetcam.domain.ShootingMode.VIDEO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeOrderTest {
    private val all = ShootingMode.entries.toList()

    @Test
    fun `no settings keep the built-in order`() {
        assertEquals(all, ModeOrder.apply(all, CameraExtras()))
    }

    @Test
    fun `moving a mode changes the strip and keeps every mode`() {
        val moved = ModeOrder.move(CameraExtras(), VIDEO, -1)
        val strip = ModeOrder.apply(all, moved)
        assertEquals(all.size, strip.size)
        assertEquals(strip.indexOf(VIDEO) + 1, strip.indexOf(PHOTO))
        assertTrue(strip.indexOf(VIDEO) < strip.indexOf(PHOTO))
    }

    @Test
    fun `moving past the ends does nothing`() {
        val first = ModeOrder.full(CameraExtras()).first()
        assertEquals(CameraExtras(), ModeOrder.move(CameraExtras(), first, -1))
    }

    @Test
    fun `hidden modes leave the strip but photo and video stay`() {
        var extras = ModeOrder.toggle(CameraExtras(), BEAUTY)
        extras = ModeOrder.toggle(extras, PHOTO)
        val strip = ModeOrder.apply(all, extras)
        assertTrue(BEAUTY !in strip)
        assertTrue(PHOTO in strip && VIDEO in strip)
    }

    @Test
    fun `the current mode stays visible even when hidden`() {
        val extras = ModeOrder.toggle(CameraExtras(), PRO)
        assertTrue(PRO in ModeOrder.apply(all, extras, current = PRO))
    }

    @Test
    fun `modes the camera lacks are not added by the order`() {
        val available = listOf(BEAUTY, AUTO, PHOTO, VIDEO, PRO, PRO_VIDEO)
        val extras = CameraExtras(modeOrder = listOf(NIGHT.name, VIDEO.name, PORTRAIT.name, PHOTO.name))
        val strip = ModeOrder.apply(available, extras)
        assertEquals(listOf(VIDEO, PHOTO, BEAUTY, AUTO, PRO, PRO_VIDEO), strip)
    }

    @Test
    fun `normalizing never hides photo or video`() {
        val extras = CameraExtras(hiddenModes = setOf(PHOTO.name, VIDEO.name, PRO.name)).normalized()
        assertEquals(setOf(PRO.name), extras.hiddenModes)
    }
}
