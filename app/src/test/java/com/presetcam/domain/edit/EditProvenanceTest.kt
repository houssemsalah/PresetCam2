package com.presetcam.domain.edit

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditProvenanceTest {
    @Test
    fun `the eraser is generated content, upscale is reconstructed, reshaping is reshaped`() {
        val p = EditProvenance.of(listOf(EditTool.AI_ERASE, EditTool.AI_UPSCALE_2X, EditTool.SLIM, EditTool.EXPOSURE))
        assertTrue(p.generated)
        assertTrue(p.reconstructed)
        assertTrue(p.reshaped)
        assertTrue(p.aiProcessed)
        assertTrue(p.altersContent)
        val tone = EditProvenance.of(listOf(EditTool.EXPOSURE, EditTool.AI_DENOISE))
        assertFalse(tone.altersContent)
        assertTrue(tone.aiProcessed)
        assertTrue(p.xmp().contains("presetcam:Generated=\"true\""))
    }

    private fun segment(marker: Int, payload: ByteArray): ByteArray {
        val len = payload.size + 2
        return byteArrayOf(0xFF.toByte(), marker.toByte(), (len shr 8).toByte(), (len and 0xFF).toByte()) + payload
    }

    @Test
    fun `xmp goes after jfif and exif, and an old xmp segment is replaced`() {
        val soi = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
        val app0 = segment(0xE0, "JFIF\u0000xx".encodeToByteArray())
        val exif = segment(0xE1, "Exif\u0000\u0000abc".encodeToByteArray())
        val oldXmp = segment(0xE1, "http://ns.adobe.com/xap/1.0/\u0000<old/>".encodeToByteArray())
        val dqt = segment(0xDB, byteArrayOf(1, 2, 3))
        val rest = byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0, 2, 9, 9, 0xFF.toByte(), 0xD9.toByte())
        val jpeg = soi + app0 + exif + oldXmp + dqt + rest
        val out = JpegXmp.insert(jpeg, "<new/>")
        val expected = soi + app0 + exif + segment(0xE1, "http://ns.adobe.com/xap/1.0/\u0000<new/>".encodeToByteArray()) + dqt + rest
        assertArrayEquals(expected, out)
    }

    @Test
    fun `non jpeg data is left alone`() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
        assertEquals(png.toList(), JpegXmp.insert(png, "<x/>").toList())
    }
}
