package com.presetcam.domain.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiTimeEstimateTest {
    @Test
    fun theWholePhotoTakesThePreviewsPacePerTile() {
        // 130 preview tiles in 14.3 s is 110 ms a tile; 475 tiles for 12 MP is 52.25 s.
        assertEquals(52_250L, AiTimeEstimate.fullPhotoMs(14_300, 130, 475))
    }

    @Test
    fun noPaceNoEstimate() {
        assertNull(AiTimeEstimate.fullPhotoMs(0, 130, 475))
        assertNull(AiTimeEstimate.fullPhotoMs(14_300, 0, 475))
    }

    @Test
    fun durationsRoundUp() {
        assertEquals("a few seconds", AiTimeEstimate.duration(4_000))
        assertEquals("about 55 s", AiTimeEstimate.duration(52_250))
        assertEquals("about 5 min", AiTimeEstimate.duration(296_000))
    }

    @Test
    fun theNoteSaysWhenTheWorkHappens() {
        assertEquals(
            "The whole photo takes about 55 s on this phone. It starts when you tap Apply and goes on while you edit",
            AiTimeEstimate.note(52_250, background = true),
        )
        assertEquals("The whole photo takes about 2 min on this phone, when you save", AiTimeEstimate.note(70_000, background = false))
    }
}
