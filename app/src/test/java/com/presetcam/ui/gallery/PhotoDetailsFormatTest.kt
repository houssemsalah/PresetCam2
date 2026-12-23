package com.presetcam.ui.gallery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PhotoDetailsFormatTest {
    private val us = Locale.US

    @Test
    fun shutterSpeedsReadLikeACamera() {
        assertEquals("1/250 s", PhotoDetailsFormat.shutter(0.004, us))
        assertEquals("1/30 s", PhotoDetailsFormat.shutter(1.0 / 30, us))
        assertEquals("2.5 s", PhotoDetailsFormat.shutter(2.5, us))
        assertEquals("1 s", PhotoDetailsFormat.shutter(1.0, us))
        assertNull(PhotoDetailsFormat.shutter(0.0, us))
    }

    @Test
    fun focalLengthShowsTheEquivalentOnlyWhenItDiffers() {
        assertEquals("6.3 mm (24 mm equiv.)", PhotoDetailsFormat.focal(6.3, 24, us))
        assertEquals("24 mm", PhotoDetailsFormat.focal(24.0, 24, us))
        assertEquals("5 mm", PhotoDetailsFormat.focal(5.0, null, us))
        assertNull(PhotoDetailsFormat.focal(null, null, us))
    }

    @Test
    fun sizesAndLengths() {
        assertEquals("12 MP", PhotoDetailsFormat.megapixels(4000, 3000))
        assertNull(PhotoDetailsFormat.megapixels(800, 600))
        assertEquals("3.4 MB", PhotoDetailsFormat.fileSize(3_565_158, us))
        assertEquals("12 KB", PhotoDetailsFormat.fileSize(12_000, us))
        assertEquals("1:05", PhotoDetailsFormat.duration(65_400))
        assertEquals("1:00:01", PhotoDetailsFormat.duration(3_601_000))
    }

    @Test
    fun rowsLeaveOutWhatThePhotoDoesNotSay() {
        val bare = PhotoDetails(timeMillis = 0, fileName = "Screenshot.png", sizeBytes = null, width = 0, height = 0, mimeType = "image/png")
        assertEquals(listOf("File", "Type"), PhotoDetailsFormat.rows(bare, us).map { it.label })

        val full = bare.copy(
            fileName = "PC_0001.jpg", sizeBytes = 4_000_000, width = 4080, height = 3060, mimeType = "image/jpeg",
            camera = "samsung SM-S938B", fNumber = 1.7, exposureSeconds = 0.01, iso = 50, focalMm = 6.3, focal35Mm = 24,
            exposureBias = -0.7, flashFired = false, latitude = 36.86, longitude = 10.19,
        )
        val rows = PhotoDetailsFormat.rows(full, us).associate { it.label to it.value }
        assertEquals("ƒ/1.7  ·  1/100 s  ·  ISO 50  ·  6.3 mm (24 mm equiv.)  ·  −0.7 EV", rows["Exposure"])
        assertTrue(rows.getValue("Size").startsWith("12 MP  ·  4080 × 3060"))
        assertEquals("36.86000° N, 10.19000° E", rows["Location"])
        assertEquals("No flash", rows["Settings"])
    }
}
