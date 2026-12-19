package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import org.junit.Assert.assertEquals
import org.junit.Test

class MaskOverlayTest {
    private val mask = Plane(3, 1, floatArrayOf(0f, 0.5f, 1f))

    @Test
    fun overlayAlphaFollowsTheMask() {
        val px = MaskOverlay.argb(mask, 0xFF112233.toInt(), maxAlpha = 1f)
        assertEquals(0x00112233, px[0])
        assertEquals(128, px[1] ushr 24)
        assertEquals(0xFF112233.toInt(), px[2])
    }

    @Test
    fun greyscaleShowsTheMaskInBlackAndWhite() {
        val px = MaskOverlay.greyscale(mask)
        assertEquals(0xFF000000.toInt(), px[0])
        assertEquals(0xFFFFFFFF.toInt(), px[2])
    }

    @Test
    fun blendMixesOriginalAndEdited() {
        val base = MaskTestImages.rgb(3, 1) { _, _ -> floatArrayOf(0f, 0f, 0f) }
        val edited = MaskTestImages.rgb(3, 1) { _, _ -> floatArrayOf(1f, 0.5f, 0.2f) }
        MaskBlend.applyInPlace(base, edited, mask)
        assertEquals(0f, base.r[0, 0], 1e-6f)
        assertEquals(0.5f, base.r[1, 0], 1e-6f)
        assertEquals(0.25f, base.g[1, 0], 1e-6f)
        assertEquals(0.2f, base.b[2, 0], 1e-6f)
    }
}
