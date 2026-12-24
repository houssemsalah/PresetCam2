package com.presetcam.ui.editor

import androidx.compose.ui.unit.dp
import com.presetcam.domain.Look
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.EditorTab
import com.presetcam.domain.edit.EditorTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorSectionsTest {
    @Test
    fun `develop tabs belong to Adjust, Looks wins while open`() {
        EditorSections.adjustTabs.forEach { assertEquals(EditorSection.ADJUST, EditorSections.of(it, looksOpen = false)) }
        assertEquals(EditorSection.PORTRAIT, EditorSections.of(EditorTab.PORTRAIT, looksOpen = false))
        assertEquals(EditorSection.AI, EditorSections.of(EditorTab.AI, looksOpen = false))
        EditorTab.entries.forEach { assertEquals(EditorSection.LOOKS, EditorSections.of(it, looksOpen = true)) }
    }

    @Test
    fun `Adjust goes back to the develop tab used last`() {
        assertEquals(EditorTab.EFFECTS, EditorSections.tabFor(EditorSection.ADJUST, EditorTab.EFFECTS))
        assertEquals(EditorTab.LIGHT, EditorSections.tabFor(EditorSection.ADJUST, EditorTab.PORTRAIT))
        assertEquals(EditorTab.PORTRAIT, EditorSections.tabFor(EditorSection.PORTRAIT, EditorTab.COLOR))
        assertNull(EditorSections.tabFor(EditorSection.LOOKS, EditorTab.LIGHT))
        assertNull(EditorSections.tabFor(EditorSection.CROP, EditorTab.LIGHT))
    }

    @Test
    fun `every portrait tool is in the portrait row once, grouped in order`() {
        val portrait = EditorTools.onTab(EditorTab.PORTRAIT)
        val ordered = EditorSections.portraitOrder(portrait)
        assertEquals(portrait.toSet(), ordered.toSet())
        assertEquals(portrait.size, ordered.size)
        val groups = ordered.map { EditorSections.groupOf(it).ordinal }
        assertEquals(groups.sorted(), groups)
        assertEquals(PortraitGroup.SKIN, EditorSections.groupOf(EditTool.SKIN_SMOOTH))
        assertEquals(PortraitGroup.FACE_SHAPE, EditorSections.groupOf(EditTool.SLIM))
        assertEquals(PortraitGroup.BODY, EditorSections.groupOf(EditTool.BODY_SLIM))
        assertEquals(0, EditorSections.firstIndexOf(PortraitGroup.SKIN, ordered))
        assertEquals(ordered.lastIndex, EditorSections.firstIndexOf(PortraitGroup.BODY, ordered))
    }

    @Test
    fun `no tool sits in two portrait groups`() {
        val all = PortraitGroup.entries.flatMap { it.tools }
        assertEquals(all.size, all.toSet().size)
    }

    @Test
    fun `centring shifts back by half the free space, never forward`() {
        assertEquals(145, EditorSections.centreShiftPx(viewportPx = 360, itemPx = 70))
        assertEquals(0, EditorSections.centreShiftPx(viewportPx = 60, itemPx = 70))
    }

    @Test
    fun `panel height is a share of the screen within limits`() {
        assertEquals(272f, EditorSections.panelHeight(800.dp).value, 0.01f)
        assertEquals(EditorSections.PANEL_MIN, EditorSections.panelHeight(300.dp))
        assertEquals(EditorSections.PANEL_MAX, EditorSections.panelHeight(2000.dp))
    }

    @Test
    fun `a screen of its own gets about half the height`() {
        // Galaxy S25 Ultra at its default size: about 880 dp under the system bars.
        assertEquals(457.6f, EditorSections.panelHeight(880.dp, deep = true).value, 0.01f)
        assertEquals(EditorSections.PANEL_MIN, EditorSections.panelHeight(300.dp, deep = true))
        assertEquals(EditorSections.DEEP_MAX, EditorSections.panelHeight(2000.dp, deep = true))
        assert(EditorSections.panelHeight(880.dp, deep = true) > EditorSections.panelHeight(880.dp))
    }

    @Test
    fun `the AI grid gets a little more room than a first screen`() {
        assertEquals(369.6f, EditorSections.panelHeight(880.dp, grid = true).value, 0.01f)
        assert(EditorSections.panelHeight(880.dp, grid = true) > EditorSections.panelHeight(880.dp))
        assert(EditorSections.panelHeight(880.dp, grid = true) < EditorSections.panelHeight(880.dp, deep = true))
        assertEquals(EditorSections.GRID_MAX, EditorSections.panelHeight(2000.dp, grid = true))
    }

    @Test
    fun `look strength only goes down from full`() {
        assertEquals(1f, EditorLookMath.clamp(1.4f), 0f)
        assertEquals(0f, EditorLookMath.clamp(-0.2f), 0f)
        assertEquals(1f, EditorLookMath.clamp(Float.NaN), 0f)
        assertEquals(60, EditorLookMath.percent(0.6f))
        assertEquals("Warm film 60 %", EditorLookMath.label(LookChoice(Look.WARM_FILM, 0.6f)))
        assertEquals("Warm film", EditorLookMath.label(LookChoice(Look.WARM_FILM, 1f)))
    }

    @Test
    fun `picking a look starts it at full, picking it again keeps its strength`() {
        val warm = LookChoice(Look.WARM_FILM, 0.4f)
        assertEquals(warm, EditorLookMath.pick(warm, Look.WARM_FILM))
        assertEquals(LookChoice(Look.COOL, 1f), EditorLookMath.pick(warm, Look.COOL))
    }

    @Test
    fun `Original changes nothing, a graded look does`() {
        assertFalse(LookChoice(Look.NONE).active)
        assertFalse(LookChoice(Look.WARM_FILM, 0f).active)
        assertTrue(LookChoice(Look.WARM_FILM, 0.5f).active)
        assertTrue(EditorLookMath.changes(Look.MONO_RED))
    }

    @Test
    fun `strength blends each channel from the photo towards the look`() {
        val from = 0xFF000000.toInt() or (100 shl 16) or (50 shl 8) or 200
        val to = 0xFF000000.toInt() or (200 shl 16) or (150 shl 8) or 0
        val half = EditorLookRender.mix(from, to, 0.5f)
        assertEquals(150, (half shr 16) and 0xFF)
        assertEquals(100, (half shr 8) and 0xFF)
        assertEquals(100, half and 0xFF)
        assertEquals(from, EditorLookRender.mix(from, to, 0f))
        assertEquals(to, EditorLookRender.mix(from, to, 1f))
    }

    @Test
    fun `nothing to share without a photo`() {
        assertNull(EditorShare.action(edited = false, source = null, savedCopy = null, canSave = true))
        assertNull(EditorShare.action(edited = true, source = null, savedCopy = null, canSave = true))
    }
}
