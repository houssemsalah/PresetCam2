package com.presetcam.ui.editor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChildSlidersTest {
    @Test
    fun followTheParentWhenNotDragging() {
        assertTrue(ChildSliders.visible(parentUsed = true, draggingParent = false, shownWhenDragStarted = false))
        assertFalse(ChildSliders.visible(parentUsed = false, draggingParent = false, shownWhenDragStarted = true))
    }

    @Test
    fun appearOnlyAfterTheFingerLifts() {
        // Sharpening dragged up from 0: the radius and detail sliders must not push the row away mid-drag.
        assertFalse(ChildSliders.visible(parentUsed = true, draggingParent = true, shownWhenDragStarted = false))
        assertTrue(ChildSliders.visible(parentUsed = true, draggingParent = false, shownWhenDragStarted = false))
    }

    @Test
    fun stayWhileDraggingBackToZero() {
        assertTrue(ChildSliders.visible(parentUsed = false, draggingParent = true, shownWhenDragStarted = true))
        assertFalse(ChildSliders.visible(parentUsed = false, draggingParent = false, shownWhenDragStarted = true))
    }
}
