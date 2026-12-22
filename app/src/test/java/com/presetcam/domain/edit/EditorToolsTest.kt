package com.presetcam.domain.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R2: every editor tool can be opened from its own tab, and local tools are labelled as such. */
class EditorToolsTest {
    @Test
    fun everyToolIsReachableFromItsTab() {
        for (tool in EditTool.entries) {
            assertTrue("${tool.label} has no tool row on ${tool.tab}", EditorTools.rowShown(tool.tab))
            assertTrue("${tool.label} is missing from the ${tool.tab} row", tool in EditorTools.onTab(tool.tab))
        }
        // Every tool is listed exactly once, on one tab.
        assertEquals(EditTool.entries.size, EditorTab.entries.sumOf { EditorTools.onTab(it).size })
    }

    @Test
    fun localToolsUnderTheSlidersAreLabelled() {
        for (tab in listOf(EditorTab.LIGHT, EditorTab.COLOR, EditorTab.EFFECTS, EditorTab.DETAIL)) {
            assertEquals(EditorTools.LOCAL_TOOLS_TITLE, EditorTools.rowTitle(tab))
        }
        assertNull(EditorTools.rowTitle(EditorTab.PORTRAIT))
        assertNull(EditorTools.rowTitle(EditorTab.AI))
    }
}
