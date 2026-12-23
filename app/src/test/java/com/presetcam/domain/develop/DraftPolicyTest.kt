package com.presetcam.domain.develop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R-035: texture and grain are judged on the full preview while dragging, like detail. */
class DraftPolicyTest {
    @Test
    fun pixelScaleSlidersKeepTheFullPreview() {
        assertFalse(DraftPolicy.usesDraft(DevelopParam.TEXTURE, false))
        assertFalse(DraftPolicy.usesDraft(DevelopParam.GRAIN, false))
        assertFalse(DraftPolicy.usesDraft(DevelopParam.GRAIN_SIZE, false))
        assertFalse(DraftPolicy.usesDraft(null, false))
    }

    @Test
    fun toneAndColourSlidersUseTheFastCopy() {
        assertTrue(DraftPolicy.usesDraft(DevelopParam.EXPOSURE, false))
        assertTrue(DraftPolicy.usesDraft(DevelopParam.TEMPERATURE, false))
        assertTrue(DraftPolicy.usesDraft(null, true))
    }
}
