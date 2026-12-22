package com.presetcam.domain.hdr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GainMapDetectorTest {
    private fun jpegWith(text: String): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + text.toByteArray(Charsets.US_ASCII) + byteArrayOf(0xFF.toByte(), 0xD9.toByte())

    @Test
    fun findsTheUltraHdrXmpAndTheIsoMarker() {
        assertTrue(GainMapDetector.present(jpegWith("<x xmlns:hdrgm=\"http://ns.adobe.com/hdr-gain-map/1.0/\" hdrgm:Version=\"1.0\"/>")))
        assertTrue(GainMapDetector.present(jpegWith("urn:iso:std:iso:ts:21496:-1")))
        assertFalse(GainMapDetector.present(jpegWith("<x:xmpmeta>plain photo</x:xmpmeta>")))
    }

    @Test
    fun indexOfHandlesEdges() {
        val data = "aab".toByteArray()
        assertEquals(1, GainMapDetector.indexOf(data, "ab".toByteArray()))
        assertEquals(-1, GainMapDetector.indexOf(data, "abc".toByteArray()))
        assertEquals(-1, GainMapDetector.indexOf(data, ByteArray(0)))
    }
}
