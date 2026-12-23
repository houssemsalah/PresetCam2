package com.presetcam.domain.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** R-023: low free space is shown in video too, where a full phone stops the recording. */
class StorageNoteTest {
    private val gb = 1024L * 1024 * 1024

    @Test
    fun lowSpaceIsShownInVideo() {
        assertEquals("0.3 GB free: a long recording may stop early", StorageNote.text(gb * 3 / 10, 40, low = true, video = true, overlay = false))
    }

    @Test
    fun photoNoteIsUnchanged() {
        assertEquals("0.3 GB free · about 40 photos", StorageNote.text(gb * 3 / 10, 40, low = true, video = false, overlay = false))
    }

    @Test
    fun plentyOfSpaceSaysNothingUnlessTheOverlayIsOn() {
        assertNull(StorageNote.text(gb * 50, 9000, low = false, video = true, overlay = false))
        assertEquals("50.0 GB free", StorageNote.text(gb * 50, 9000, low = false, video = true, overlay = true))
    }
}
