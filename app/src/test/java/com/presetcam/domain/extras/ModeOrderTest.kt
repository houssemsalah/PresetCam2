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

    /** Every mode on the strip: the old default, before MORE. */
    private val open = CameraExtras(hiddenModes = emptySet())

    @Test
    fun `no settings keep the built-in order`() {
        val strip = ModeOrder.apply(all, open)
        assertEquals(listOf(VIDEO, PHOTO, PORTRAIT, PRO), strip.take(4))
        assertEquals("the rest follow as declared", all - strip.take(4).toSet(), strip.drop(4))
    }

    @Test
    fun `moving a mode changes the strip and keeps every mode`() {
        val start = ModeOrder.apply(all, open)
        val moved = ModeOrder.move(open, PHOTO, -1)
        val strip = ModeOrder.apply(all, moved)
        assertEquals(all.size, strip.size)
        assertTrue(start.indexOf(VIDEO) < start.indexOf(PHOTO))
        assertEquals(strip.indexOf(PHOTO) + 1, strip.indexOf(VIDEO))
    }

    @Test
    fun `moving past the ends does nothing`() {
        val first = ModeOrder.full(CameraExtras()).first()
        assertEquals(CameraExtras(), ModeOrder.move(CameraExtras(), first, -1))
    }

    @Test
    fun `hidden modes leave the strip but photo and video stay`() {
        var extras = ModeOrder.toggle(open, BEAUTY)
        extras = ModeOrder.toggle(extras, PHOTO)
        val strip = ModeOrder.apply(all, extras)
        assertTrue(BEAUTY !in strip)
        assertTrue(PHOTO in strip && VIDEO in strip)
    }

    @Test
    fun `the current mode stays visible even when hidden`() {
        val extras = ModeOrder.toggle(open, PRO)
        assertTrue(PRO in ModeOrder.apply(all, extras, current = PRO))
    }

    @Test
    fun `modes the camera lacks are not added by the order`() {
        val available = listOf(BEAUTY, AUTO, PHOTO, VIDEO, PRO, PRO_VIDEO)
        val extras = open.copy(modeOrder = listOf(NIGHT.name, VIDEO.name, PORTRAIT.name, PHOTO.name))
        val strip = ModeOrder.apply(available, extras)
        assertEquals(listOf(VIDEO, PHOTO, PRO, BEAUTY, AUTO, PRO_VIDEO), strip)
    }

    @Test
    fun `normalizing never hides photo or video`() {
        val extras = CameraExtras(hiddenModes = setOf(PHOTO.name, VIDEO.name, PRO.name)).normalized()
        assertEquals(setOf(PRO.name), extras.hiddenModes)
    }

    @Test
    fun `out of the box the strip is video photo portrait pro and the rest wait in more`() {
        assertEquals(listOf(VIDEO, PHOTO, PORTRAIT, PRO), ModeOrder.apply(all, CameraExtras()))
        assertEquals(listOf(NIGHT, BEAUTY, AUTO, PRO_VIDEO, ShootingMode.SLOW_MOTION, ShootingMode.PANORAMA, ShootingMode.RAW_HDR), ModeOrder.more(all, CameraExtras()))
        assertTrue(PHOTO !in ModeOrder.more(all, CameraExtras()))
    }

    @Test
    fun `adding a mode from more puts it on the strip`() {
        val extras = ModeOrder.toggle(CameraExtras(), NIGHT)
        assertTrue(NIGHT in ModeOrder.apply(all, extras))
        assertTrue(NIGHT !in ModeOrder.more(all, extras))
        assertEquals(CameraExtras().hiddenModes, ModeOrder.reset(extras).hiddenModes)
    }

    @Test
    fun `more lists only modes this camera has`() {
        assertEquals(listOf(AUTO), ModeOrder.more(listOf(AUTO, PHOTO, VIDEO, PRO), CameraExtras()))
    }

    private val hiddenBefore = setOf("NIGHT", "BEAUTY", "AUTO", "PRO", "PRO_VIDEO", "PANORAMA", "SLOW_MOTION")

    @Test
    fun `settings saved with the old default move to the new one`() {
        val stored = CameraExtras(hiddenModes = hiddenBefore).normalized()
        assertEquals(listOf(VIDEO, PHOTO, PORTRAIT, PRO), ModeOrder.apply(all, stored))
    }

    @Test
    fun `a strip the user arranged is left as it is`() {
        val reordered = CameraExtras(modeOrder = listOf(PHOTO.name, VIDEO.name), hiddenModes = hiddenBefore)
        assertEquals(reordered, reordered.normalized())
        val chosen = CameraExtras(hiddenModes = hiddenBefore - "NIGHT")
        assertEquals(chosen, chosen.normalized())
    }

    @Test
    fun `hiding modes one by one down to the old default is not undone`() {
        val target = hiddenBefore
        var extras = open
        target.forEach { extras = ModeOrder.toggle(extras, ShootingMode.valueOf(it)) }
        assertEquals(target, extras.normalized().hiddenModes)
    }
}
