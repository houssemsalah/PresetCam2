package com.presetcam.domain.ai

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiEditLabelTest {
    @Test
    fun theMostTellingStepLabelsThePhoto() {
        assertEquals(DigitalSource.HUMAN_EDITS, DigitalSource.of(emptyList()))
        assertEquals(DigitalSource.ALGORITHMICALLY_ENHANCED, DigitalSource.of(listOf(ModelTask.DENOISE)))
        assertEquals(DigitalSource.GENERATIVE_EDIT, DigitalSource.of(listOf(ModelTask.DENOISE, ModelTask.INPAINT)))
        assertEquals(DigitalSource.GENERATIVE_EDIT, DigitalSource.of(listOf(ModelTask.SUPER_RESOLUTION_2X)))
    }

    @Test
    fun xmpCarriesTheIptcTermAndTheTools() {
        val label = AiEditLabel.of(listOf(AiStep(ModelTask.INPAINT, "AI eraser", "MI-GAN object eraser")), "PresetCam editor")
        val xmp = label.xmp()
        assertTrue(xmp.contains("Iptc4xmpExt:DigitalSourceType=\"http://cv.iptc.org/newscodes/digitalsourcetype/compositeWithTrainedAlgorithmicMedia\""))
        assertTrue(xmp.contains("xmp:CreatorTool=\"PresetCam editor\""))
        assertTrue(xmp.contains("<rdf:li>AI eraser (MI-GAN object eraser)</rdf:li>"))
        assertEquals("Edited with generative AI: AI eraser (MI-GAN object eraser)", label.summary)
    }

    @Test
    fun textIsEscaped() {
        val xmp = AiEditLabel.of(listOf(AiStep(ModelTask.DENOISE, "A<b>&\"c", null)), "x").xmp()
        assertTrue(xmp.contains("A&lt;b&gt;&amp;&quot;c"))
    }

    private fun jpeg(vararg segments: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        out.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte()))
        segments.forEach { out.write(it) }
        out.write(byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0, 4, 1, 2, 9, 9, 0xFF.toByte(), 0xD9.toByte()))
        return out.toByteArray()
    }

    private fun segment(marker: Int, body: ByteArray): ByteArray {
        val length = body.size + 2
        return byteArrayOf(0xFF.toByte(), marker.toByte(), (length shr 8).toByte(), (length and 0xFF).toByte()) + body
    }

    @Test
    fun xmpGoesAfterExifAndImageDataIsUntouched() {
        val exif = segment(0xE1, "Exif\u0000\u0000abc".toByteArray(Charsets.ISO_8859_1))
        val source = jpeg(exif)
        val out = JpegXmp.insert(source, "<x/>")
        assertEquals("<x/>", JpegXmp.read(out))
        assertArrayEquals(exif, out.copyOfRange(2, 2 + exif.size))
        assertArrayEquals(source.copyOfRange(2 + exif.size, source.size), out.copyOfRange(out.size - (source.size - 2 - exif.size), out.size))
    }

    @Test
    fun anExistingXmpPacketIsReplaced() {
        val old = segment(0xE1, "http://ns.adobe.com/xap/1.0/\u0000<old/>".toByteArray(Charsets.ISO_8859_1))
        val out = JpegXmp.insert(jpeg(old), "<new/>")
        assertEquals("<new/>", JpegXmp.read(out))
        assertEquals(1, Regex("xap/1.0/").findAll(String(out, Charsets.ISO_8859_1)).count())
        assertNull(JpegXmp.read(jpeg()))
    }
}
