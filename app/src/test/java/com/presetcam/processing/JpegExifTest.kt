package com.presetcam.processing

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JpegExifTest {
    private fun segment(marker: Int, payload: ByteArray): ByteArray {
        val length = payload.size + 2
        return byteArrayOf(0xFF.toByte(), marker.toByte(), (length shr 8).toByte(), (length and 0xFF).toByte()) + payload
    }

    private val soi = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
    private val sosAndData = byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0x00, 0x02, 0x11, 0x22, 0xFF.toByte(), 0xD9.toByte())
    private val exif = segment(0xE1, byteArrayOf(0x45, 0x78, 0x69, 0x66, 0x00, 0x00, 0x4D, 0x4D, 0x00, 0x2A))
    private val jfif = segment(0xE0, byteArrayOf(0x4A, 0x46, 0x49, 0x46, 0x00))
    private val xmp = segment(0xE1, "http://ns.adobe.com/xap/1.0/\u0000<x/>".toByteArray())
    private val mpf = segment(0xE2, byteArrayOf(0x4D, 0x50, 0x46, 0x00, 0x01))

    @Test
    fun extractsTheExifSegmentNotXmp() {
        val jpeg = soi + jfif + xmp + exif + sosAndData
        assertArrayEquals(exif, JpegExif.extract(jpeg))
    }

    @Test
    fun noExifReturnsNull() {
        assertNull(JpegExif.extract(soi + jfif + sosAndData))
        assertNull(JpegExif.extract(byteArrayOf(1, 2, 3, 4)))
    }

    @Test
    fun insertPutsExifAfterSoiAndKeepsTheRestInOrder() {
        val reencoded = soi + jfif + xmp + mpf + sosAndData
        val result = JpegExif.insert(reencoded, exif)
        assertArrayEquals(soi + exif + jfif + xmp + mpf + sosAndData, result)
        assertEquals(reencoded.size + exif.size, result.size)
    }

    @Test
    fun insertReplacesAnExistingExif() {
        val stale = segment(0xE1, byteArrayOf(0x45, 0x78, 0x69, 0x66, 0x00, 0x00, 0x49, 0x49))
        val result = JpegExif.insert(soi + stale + jfif + sosAndData, exif)
        assertArrayEquals(soi + exif + jfif + sosAndData, result)
    }

    @Test
    fun grainCellsFollowTheShortSide() {
        val (landscapeX, landscapeY) = FilterShaders.grainCells(4000, 3000)
        assertEquals(FilterShaders.GRAIN_CELLS_SHORT_SIDE, landscapeY, 0.001f)
        assertEquals(FilterShaders.GRAIN_CELLS_SHORT_SIDE * 4f / 3f, landscapeX, 0.01f)
        val (portraitX, _) = FilterShaders.grainCells(1080, 1920)
        assertEquals(FilterShaders.GRAIN_CELLS_SHORT_SIDE, portraitX, 0.001f)
    }
}
