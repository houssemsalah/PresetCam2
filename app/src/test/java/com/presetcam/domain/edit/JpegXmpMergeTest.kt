package com.presetcam.domain.edit

import com.presetcam.domain.CaptureReadback
import com.presetcam.domain.hdr.GainMapDetector
import com.presetcam.domain.motion.MotionPhotoWriter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.xml.parsers.DocumentBuilderFactory

/** One XMP packet per file: our fields join an Ultra HDR or motion photo packet instead of being skipped or put second. */
class JpegXmpMergeTest {

    private val header = MotionPhotoWriter.XMP_HEADER

    private fun segment(marker: Int, payload: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        write(0xFF); write(marker)
        write((payload.size + 2) ushr 8); write((payload.size + 2) and 0xFF)
        write(payload)
    }.toByteArray()

    private fun jpeg(vararg segments: ByteArray, trailer: ByteArray = ByteArray(0)): ByteArray = ByteArrayOutputStream().apply {
        write(0xFF); write(0xD8)
        segments.forEach { write(it) }
        write(segment(0xDA, byteArrayOf(1, 2, 3)))
        write(byteArrayOf(0x11, 0x22, 0x33, 0xFF.toByte(), 0x00, 0x44))
        write(0xFF); write(0xD9)
        write(trailer)
    }.toByteArray()

    private fun exif() = segment(0xE1, "Exif\u0000\u0000MM\u0000\u002A\u0000\u0000\u0000\u0008\u0000\u0000".toByteArray(Charsets.ISO_8859_1))

    private val ultraHdrXmp = """<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.2">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description xmlns:Container="http://ns.google.com/photos/1.0/container/" xmlns:Item="http://ns.google.com/photos/1.0/container/item/" xmlns:hdrgm="http://ns.adobe.com/hdr-gain-map/1.0/" hdrgm:Version="1.0">
      <Container:Directory>
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource"><Container:Item Item:Semantic="Primary" Item:Mime="image/jpeg"/></rdf:li>
          <rdf:li rdf:parseType="Resource"><Container:Item Item:Semantic="GainMap" Item:Mime="image/jpeg" Item:Length="40"/></rdf:li>
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>"""

    private fun xmpSegments(out: ByteArray) = MotionPhotoWriter.headerSegments(out).filter {
        it.marker == 0xE1 && String(out, it.payloadStart, header.length, Charsets.ISO_8859_1) == header
    }

    private fun xmpOf(out: ByteArray): String {
        val seg = xmpSegments(out).single()
        return String(out, seg.payloadStart + header.length, seg.payloadLength - header.length, Charsets.UTF_8)
    }

    private fun parses(xmp: String) {
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
            .parse(xmp.byteInputStream())
    }

    /** MPF with two entries, the second at [offset] from the MPF TIFF header (big-endian). */
    private fun mpf(offset: Int): ByteArray = ByteArrayOutputStream().apply {
        write("MPF\u0000".toByteArray(Charsets.ISO_8859_1))
        write(byteArrayOf(0x4D, 0x4D, 0x00, 0x2A, 0, 0, 0, 8))
        write(byteArrayOf(0, 1))
        write(byteArrayOf(0xB0.toByte(), 0x02, 0, 7, 0, 0, 0, 32, 0, 0, 0, 26))
        write(byteArrayOf(0, 0, 0, 0))
        write(byteArrayOf(0x20, 0x03, 0, 0, 0, 0, 0, 100, 0, 0, 0, 0, 0, 0, 0, 0))
        write(byteArrayOf(0, 0, 0, 0, 0, 0, 0, 40, (offset ushr 24).toByte(), (offset ushr 16).toByte(), (offset ushr 8).toByte(), offset.toByte(), 0, 0, 0, 0))
    }.toByteArray()

    private fun mpfTarget(out: ByteArray): Int {
        val seg = MotionPhotoWriter.headerSegments(out).first { it.marker == 0xE2 }
        val tiff = seg.start + 8
        val p = tiff + 26 + 16 + 8
        return tiff + (((out[p].toInt() and 0xFF) shl 24) or ((out[p + 1].toInt() and 0xFF) shl 16) or
            ((out[p + 2].toInt() and 0xFF) shl 8) or (out[p + 3].toInt() and 0xFF))
    }

    private val capture = """<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">""" +
        """<rdf:Description rdf:about="" xmlns:pcc="${CaptureReadback.NS}" pcc:PresetId="classic" pcc:Zoom="3.0"/></rdf:RDF></x:xmpmeta>"""

    @Test
    fun `ultra hdr file gets the capture record in its one packet and keeps its gain map directory`() {
        val gainMap = ByteArray(40) { 0x5A }
        val src = jpeg(exif(), segment(0xE1, (header + ultraHdrXmp).toByteArray()), segment(0xE2, mpf(0)), trailer = gainMap)
        val out = JpegXmp.merge(src, capture)
        val xmp = xmpOf(out)
        parses(xmp)
        assertTrue(xmp.contains("hdrgm:Version=\"1.0\""))
        assertTrue(xmp.contains("Item:Semantic=\"GainMap\""))
        assertTrue(xmp.contains("pcc:PresetId=\"classic\""))
        assertTrue(GainMapDetector.present(out))
        assertArrayEquals(gainMap, out.copyOfRange(out.size - 40, out.size))
    }

    @Test
    fun `an mpf index before the xmp still points at the gain map after the packet grows`() {
        val gainMap = ByteArray(40) { 0x5A }
        val xmpSeg = segment(0xE1, (header + ultraHdrXmp).toByteArray())
        val probe = jpeg(exif(), segment(0xE2, mpf(0)), xmpSeg, trailer = gainMap)
        val mpfTiff = MotionPhotoWriter.headerSegments(probe).first { it.marker == 0xE2 }.start + 8
        val src = jpeg(exif(), segment(0xE2, mpf(probe.size - gainMap.size - mpfTiff)), xmpSeg, trailer = gainMap)
        assertEquals(src.size - gainMap.size, mpfTarget(src))
        val out = JpegXmp.merge(src, capture)
        assertTrue(out.size > src.size)
        assertArrayEquals(gainMap, out.copyOfRange(mpfTarget(out), mpfTarget(out) + 40))
    }

    @Test
    fun `merging twice replaces our description instead of repeating it`() {
        val src = jpeg(exif(), segment(0xE1, (header + ultraHdrXmp).toByteArray()))
        val once = JpegXmp.merge(src, capture)
        val twice = JpegXmp.merge(once, capture.replace("classic", "film"))
        val xmp = xmpOf(twice)
        parses(xmp)
        assertEquals(1, Regex("pcc:PresetId").findAll(xmp).count())
        assertTrue(xmp.contains("pcc:PresetId=\"film\""))
        assertTrue(xmp.contains("hdrgm:Version=\"1.0\""))
    }

    @Test
    fun `an edit record joins a capture record without removing it`() {
        val src = JpegXmp.merge(jpeg(exif(), segment(0xE1, (header + ultraHdrXmp).toByteArray())), capture)
        val edit = EditProvenance.of(listOf(EditTool.EXPOSURE)).xmp()
        val xmp = xmpOf(JpegXmp.merge(src, edit))
        parses(xmp)
        assertTrue(xmp.contains("pcc:PresetId=\"classic\""))
        assertTrue(xmp.contains("hdrgm:Version=\"1.0\""))
        assertTrue(xmp.contains(EditProvenance.NS))
    }

    @Test
    fun `a plain jpeg without xmp gets the packet inserted`() {
        val src = jpeg(exif())
        assertArrayEquals(JpegXmp.insert(src, capture), JpegXmp.merge(src, capture))
    }

    @Test
    fun `an old packet without rdf falls back to a second segment so nothing is lost`() {
        val src = jpeg(exif(), segment(0xE1, (header + "<gainmap/>").toByteArray()))
        val out = JpegXmp.merge(src, capture)
        assertEquals(2, xmpSegments(out).size)
    }
}
