package com.presetcam.domain.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPhotoReaderTest {

    private fun jpeg(): ByteArray = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xDA.toByte(), 0, 4, 1, 2, 0xFF.toByte(), 0xD9.toByte())

    private fun mp4(size: Int): ByteArray = ByteArray(size).also {
        it[3] = 24; "ftyp".forEachIndexed { i, c -> it[4 + i] = c.code.toByte() }
    }

    @Test
    fun `finds the video PresetCam writes`() {
        val video = mp4(300)
        val file = MotionPhotoWriter.write(jpeg(), video, 750_000L)
        val xmp = MotionPhotoReader.xmp(file)
        assertTrue(MotionPhotoReader.isMotionPhoto(xmp))
        val clip = MotionPhotoReader.find(file)!!
        assertEquals(file.size - 300, clip.start)
        assertEquals(300, clip.length)
        assertEquals(750_000L, clip.photoTimeUs)
    }

    @Test
    fun `reads the older MicroVideo offset`() {
        val xmp = "<rdf:Description GCamera:MicroVideo=\"1\" GCamera:MicroVideoOffset=\"120\" GCamera:MicroVideoPresentationTimestampUs=\"5\"/>"
        assertEquals(880 to 120, MotionPhotoReader.fromXmp(xmp, 1000))
    }

    @Test
    fun `finds Samsung's own trailer`() {
        val file = jpeg() + "MotionPhoto_Data".toByteArray() + mp4(64)
        val clip = MotionPhotoReader.find(file)!!
        assertEquals(64, clip.length)
        assertEquals(file.size - 64, clip.start)
    }

    @Test
    fun `a plain photo has no video`() {
        assertNull(MotionPhotoReader.find(jpeg()))
        assertNull(MotionPhotoReader.find(ByteArray(10)))
    }
}
