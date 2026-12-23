package com.presetcam.processing

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class JpegExifThumbnailTest {
    private val soi = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
    private val image = byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0x00, 0x02, 0x11, 0x22, 0xFF.toByte(), 0xD9.toByte())

    /** An APP1 Exif segment: IFD0 with one entry, linked to an IFD1 holding a thumbnail. */
    private fun exifWithThumbnail(little: Boolean): ByteArray {
        val tiff = ArrayList<Byte>()
        fun u16(v: Int) = if (little) listOf(v, v shr 8) else listOf(v shr 8, v)
        fun u32(v: Int) = if (little) listOf(v, v shr 8, v shr 16, v shr 24) else listOf(v shr 24, v shr 16, v shr 8, v)
        fun put(values: List<Int>) = values.forEach { tiff.add(it.toByte()) }
        put(if (little) listOf(0x49, 0x49) else listOf(0x4D, 0x4D))
        put(u16(0x2A))
        put(u32(8))
        // IFD0 at 8: Orientation = 6, then the link to IFD1 at 26.
        put(u16(1))
        put(u16(0x0112)); put(u16(3)); put(u32(1)); put(u16(6)); put(u16(0))
        put(u32(26))
        // IFD1 at 26: JPEGInterchangeFormat = 44, length 4; then the thumbnail bytes.
        put(u16(1))
        put(u16(0x0201)); put(u16(4)); put(u32(1)); put(u32(44))
        put(u32(0))
        put(listOf(0xFF, 0xD8, 0xFF, 0xD9))
        val payload = byteArrayOf(0x45, 0x78, 0x69, 0x66, 0x00, 0x00) + tiff.toByteArray()
        val length = payload.size + 2
        return byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), (length and 0xFF).toByte()) + payload
    }

    private fun linkOf(segment: ByteArray): List<Byte> = segment.copyOfRange(10 + 8 + 2 + 12, 10 + 8 + 2 + 12 + 4).toList()

    @Test
    fun theOldThumbnailIsUnlinkedInBothByteOrders() {
        for (little in listOf(true, false)) {
            val exif = exifWithThumbnail(little)
            val result = JpegExif.insert(soi + image, exif)
            val inserted = result.copyOfRange(2, 2 + exif.size)
            assertEquals("little=$little", listOf<Byte>(0, 0, 0, 0), linkOf(inserted))
            // Everything else, the orientation included, is byte for byte the same.
            val expected = exif.copyOf().also { for (i in 0 until 4) it[32 + i] = 0 }
            assertArrayEquals("little=$little", expected, inserted)
            assertArrayEquals(image, result.copyOfRange(2 + exif.size, result.size))
        }
    }

    @Test
    fun aSegmentWithoutThumbnailOrTooShortIsLeftAlone() {
        val exif = exifWithThumbnail(little = true)
        val unlinked = JpegExif.withoutThumbnail(exif)
        assertArrayEquals(unlinked, JpegExif.withoutThumbnail(unlinked))
        val short = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0x00, 0x0A, 0x45, 0x78, 0x69, 0x66, 0x00, 0x00, 0x49, 0x49)
        assertArrayEquals(short, JpegExif.withoutThumbnail(short))
    }
}
