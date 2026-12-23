package com.presetcam.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R-020: 4K that came out as 1440p because of the photo stream is caught. */
class VideoBindPlanTest {
    @Test
    fun fourKAsFourteenFortyIsNotDelivered() {
        assertFalse(VideoBindPlan.deliversQuality(VideoQuality.UHD, 2560, 1440))
        assertTrue(VideoBindPlan.deliversQuality(VideoQuality.UHD, 3840, 2160))
    }

    @Test
    fun portraitSizesAndUnknownSizesCount() {
        assertTrue(VideoBindPlan.deliversQuality(VideoQuality.FHD, 1080, 1920))
        assertTrue(VideoBindPlan.deliversQuality(VideoQuality.UHD, null, null))
        assertFalse(VideoBindPlan.deliversQuality(VideoQuality.FHD, 1280, 720))
    }
}
