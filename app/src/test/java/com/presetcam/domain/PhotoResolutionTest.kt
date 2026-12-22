package com.presetcam.domain

import com.presetcam.domain.settings.PhotoAspect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoResolutionTest {
    /** JPEG sizes the S25 Ultra's logical rear camera lists for apps (largest is 4080x3060). */
    private val s25 = listOf(
        PhotoSize(4080, 3060), PhotoSize(4080, 2296), PhotoSize(3264, 2448), PhotoSize(3060, 3060),
        PhotoSize(2560, 1440), PhotoSize(2304, 1728), PhotoSize(1920, 1080), PhotoSize(1440, 1080), PhotoSize(640, 480),
    )

    @Test
    fun `choices follow the stream ratio and skip thumbnails`() {
        assertEquals(listOf(12, 8, 4), PhotoResolutions.choices(s25, PhotoAspect.RATIO_4_3).map { it.megapixels })
        assertEquals(listOf(9, 4, 2), PhotoResolutions.choices(s25, PhotoAspect.RATIO_16_9).map { it.megapixels })
        // 1:1 and 3:2 are crops of the 4:3 stream.
        assertEquals(PhotoResolutions.choices(s25, PhotoAspect.RATIO_4_3), PhotoResolutions.choices(s25, PhotoAspect.RATIO_1_1))
    }

    @Test
    fun `largest is the default and missing counts fall back to the next smaller size`() {
        assertEquals(PhotoSize(4080, 3060), PhotoResolutions.pick(s25, PhotoAspect.RATIO_4_3, PhotoResolutions.LARGEST))
        assertEquals(PhotoSize(3264, 2448), PhotoResolutions.pick(s25, PhotoAspect.RATIO_4_3, 8))
        // A 50 MP setting from another phone gives the largest size this one has.
        assertEquals(PhotoSize(4080, 3060), PhotoResolutions.pick(s25, PhotoAspect.RATIO_4_3, 50))
        assertEquals(PhotoSize(2304, 1728), PhotoResolutions.pick(s25, PhotoAspect.RATIO_4_3, 3))
    }

    @Test
    fun `high-resolution sizes are offered when the driver lists them`() {
        val withHigh = s25 + PhotoSize(8160, 6120, highResolution = true)
        val top = PhotoResolutions.choices(withHigh, PhotoAspect.RATIO_4_3).first()
        assertEquals(50, top.megapixels)
        assertEquals(true, top.highResolution)
        assertEquals("50 MP", PhotoResolutions.label(top))
    }

    @Test
    fun `no listed sizes means no choice`() {
        assertNull(PhotoResolutions.pick(emptyList(), PhotoAspect.RATIO_4_3, PhotoResolutions.LARGEST))
    }

    @Test
    fun `crops are labelled with the megapixels really saved`() {
        val stream = PhotoSize(4080, 3060)
        // C06: "12M" at 1:1 saved 3060x3060 (9.4 MP); 3:2 saved 4080x2720.
        assertEquals(PhotoSize(3060, 3060), PhotoResolutions.saved(stream, PhotoAspect.RATIO_1_1))
        assertEquals("9 MP", PhotoResolutions.label(stream, PhotoAspect.RATIO_1_1))
        assertEquals(PhotoSize(4080, 2720), PhotoResolutions.saved(stream, PhotoAspect.RATIO_3_2))
        assertEquals(stream, PhotoResolutions.saved(stream, PhotoAspect.RATIO_4_3))
        assertEquals(PhotoSize(3060, 4080), PhotoResolutions.saved(PhotoSize(3060, 4080), PhotoAspect.RATIO_4_3))
    }

    @Test
    fun `a larger bound stream is scaled down to the picked size`() {
        // C06: 10 MP picked, the session bound the full 12.5 MP stream: scale 3648/4080.
        assertEquals(3648f / 4080f, PhotoResolutions.downscale(PhotoSize(3648, 2736), PhotoSize(4080, 3060))!!, 1e-6f)
        assertNull(PhotoResolutions.downscale(PhotoSize(4080, 3060), PhotoSize(4080, 3060)))
        assertNull(PhotoResolutions.downscale(PhotoSize(3648, 2736), PhotoSize(1920, 1440)))
        assertNull(PhotoResolutions.downscale(null, PhotoSize(4080, 3060)))
    }
}
