package com.presetcam.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickLabelsTest {

    @Test
    fun captureTypesReadShortInThePill() {
        assertEquals("Single", QuickLabels.short("Single"))
        assertEquals("Smart", QuickLabels.short("Smart"))
        assertEquals("HDR", QuickLabels.short("HDR merge"))
        assertEquals("Night", QuickLabels.short("Phone Night"))
        assertEquals("Stack", QuickLabels.short("Night stack"))
        // Pro's longer names keep their first word.
        assertEquals("Exposure", QuickLabels.short("Exposure bracket"))
    }
}
