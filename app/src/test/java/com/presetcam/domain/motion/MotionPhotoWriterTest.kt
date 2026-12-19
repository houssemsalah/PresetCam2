package com.presetcam.domain.motion

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.ByteArrayOutputStream
import javax.xml.parsers.DocumentBuilderFactory

class MotionPhotoWriterTest {

    private val video = ByteArray(5000) { (it * 7).toByte() }

    private fun segment(marker: Int, payload: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        write(0xFF); write(marker)
        write((payload.size + 2) ushr 8); write((payload.size + 2) and 0xFF)
        write(payload)
    }.toByteArray()

    /** SOI, the given segments, a fake scan and EOI, then [trailer] (a gain map, say). */
    private fun jpeg(vararg segments: ByteArray, trailer: ByteArray = ByteArray(0)): ByteArray = ByteArrayOutputStream().apply {
        write(0xFF); write(0xD8)
        segments.forEach { write(it) }
        write(segment(0xDA, byteArrayOf(1, 2, 3)))
        write(byteArrayOf(0x11, 0x22, 0x33, 0xFF.toByte(), 0x00, 0x44))
        write(0xFF); write(0xD9)
        write(trailer)
    }.toByteArray()

    private fun exif() = segment(0xE1, "Exif\u0000\u0000MM\u0000\u002A\u0000\u0000\u0000\u0008\u0000\u0000".toByteArray(Charsets.ISO_8859_1))

    private fun xmpOf(out: ByteArray): String {
        val seg = MotionPhotoWriter.headerSegments(out).first {
            it.marker == 0xE1 && String(out, it.payloadStart, MotionPhotoWriter.XMP_HEADER.length, Charsets.ISO_8859_1) == MotionPhotoWriter.XMP_HEADER
        }
        return String(out, seg.payloadStart + MotionPhotoWriter.XMP_HEADER.length, seg.payloadLength - MotionPhotoWriter.XMP_HEADER.length, Charsets.UTF_8)
    }

    private fun parse(xmp: String) = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        .newDocumentBuilder().parse(xmp.byteInputStream())

    private fun items(xmp: String): List<Pair<String, String?>> {
        val doc = parse(xmp)
        val list = doc.getElementsByTagNameNS("http://ns.google.com/photos/1.0/container/", "Item")
        return (0 until list.length).map { i ->
            val e = list.item(i) as Element
            val ns = "http://ns.google.com/photos/1.0/container/item/"
            e.getAttributeNS(ns, "Semantic") to e.getAttributeNS(ns, "Length").ifEmpty { null }
        }
    }

    @Test
    fun `plain JPEG gets XMP after EXIF and the video at the end`() {
        val src = jpeg(exif(), segment(0xDB, ByteArray(10)))
        val out = MotionPhotoWriter.write(src, video, 733_000)
        val segs = MotionPhotoWriter.headerSegments(out)
        assertEquals(listOf(0xE1, 0xE1, 0xDB), segs.map { it.marker })
        assertTrue(String(out, segs[0].payloadStart, 4, Charsets.ISO_8859_1) == "Exif")
        val xmp = xmpOf(out)
        val doc = parse(xmp)
        val desc = doc.getElementsByTagNameNS("http://www.w3.org/1999/02/22-rdf-syntax-ns#", "Description").item(0) as Element
        assertEquals("1", desc.getAttributeNS("http://ns.google.com/photos/1.0/camera/", "MotionPhoto"))
        assertEquals("733000", desc.getAttributeNS("http://ns.google.com/photos/1.0/camera/", "MotionPhotoPresentationTimestampUs"))
        assertEquals(listOf("Primary" to "0", "MotionPhoto" to "5000"), items(xmp))
        assertArrayEquals(video, out.copyOfRange(out.size - video.size, out.size))
        // The original image data is untouched.
        val tail = src.copyOfRange(segs.size * 0 + src.size - 12, src.size)
        val outBody = out.copyOfRange(out.size - video.size - 12, out.size - video.size)
        assertArrayEquals(tail, outBody)
    }

    @Test
    fun `Ultra HDR XMP keeps its gain map item and MPF offsets still point at the gain map`() {
        val uhdrXmp = """<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.2">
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
        val gainMap = ByteArray(40) { 0x5A }
        val xmpSeg = segment(0xE1, (MotionPhotoWriter.XMP_HEADER + uhdrXmp).toByteArray())
        // MPF before XMP, so a bigger XMP moves the gain map but not the MPF.
        fun mpf(offset: Int): ByteArray {
            val b = ByteArrayOutputStream()
            b.write("MPF\u0000".toByteArray(Charsets.ISO_8859_1))
            // Big-endian TIFF header, IFD at 8 with one entry: MPEntry (0xB002), 2 entries x 16 bytes at 26.
            b.write(byteArrayOf(0x4D, 0x4D, 0x00, 0x2A, 0, 0, 0, 8))
            b.write(byteArrayOf(0, 1))
            b.write(byteArrayOf(0xB0.toByte(), 0x02, 0, 7, 0, 0, 0, 32, 0, 0, 0, 26))
            b.write(byteArrayOf(0, 0, 0, 0))
            // Entry 1 (primary): offset 0. Entry 2 (gain map): offset relative to the TIFF header.
            b.write(byteArrayOf(0x20, 0x03, 0, 0, 0, 0, 0, 100, 0, 0, 0, 0, 0, 0, 0, 0))
            b.write(byteArrayOf(0, 0, 0, 0, 0, 0, 0, 40, (offset ushr 24).toByte(), (offset ushr 16).toByte(), (offset ushr 8).toByte(), offset.toByte(), 0, 0, 0, 0))
            return b.toByteArray()
        }
        // Lay out once to find where the gain map starts, then set the MPF offset to match.
        val probe = jpeg(exif(), segment(0xE2, mpf(0)), xmpSeg, trailer = gainMap)
        val mpfTiff = MotionPhotoWriter.headerSegments(probe).first { it.marker == 0xE2 }.start + 8
        val gainStart = probe.size - gainMap.size
        val src = jpeg(exif(), segment(0xE2, mpf(gainStart - mpfTiff)), xmpSeg, trailer = gainMap)

        val out = MotionPhotoWriter.write(src, video, 1_500_000)
        val xmp = xmpOf(out)
        assertEquals(listOf("Primary" to null, "GainMap" to "40", "MotionPhoto" to "5000"), items(xmp))
        assertTrue(xmp.contains("hdrgm:Version=\"1.0\""))
        // Follow the patched MPF entry to the gain map.
        val seg = MotionPhotoWriter.headerSegments(out).first { it.marker == 0xE2 }
        val tiff = seg.start + 8
        val entry2 = tiff + 26 + 16 + 8
        val off = ((out[entry2].toInt() and 0xFF) shl 24) or ((out[entry2 + 1].toInt() and 0xFF) shl 16) or
            ((out[entry2 + 2].toInt() and 0xFF) shl 8) or (out[entry2 + 3].toInt() and 0xFF)
        assertArrayEquals(gainMap, out.copyOfRange(tiff + off, tiff + off + 40))
        assertArrayEquals(video, out.copyOfRange(out.size - video.size, out.size))
    }

    @Test
    fun `existing XMP without a directory gets one and a self-closing description is opened`() {
        val xmp = """<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"><rdf:Description rdf:about="" xmlns:xmp="http://ns.adobe.com/xap/1.0/" xmp:CreatorTool="PresetCam"/></rdf:RDF></x:xmpmeta>"""
        val out = MotionPhotoWriter.addToXmp(xmp, 1234, 10)
        assertEquals(listOf("Primary" to "0", "MotionPhoto" to "1234"), items(out))
        assertTrue(out.contains("xmp:CreatorTool=\"PresetCam\""))
    }

    @Test
    fun `writing twice replaces the camera fields instead of repeating them`() {
        val once = MotionPhotoWriter.addToXmp(MotionPhotoWriter.freshXmp(10, 1), 20, 2)
        parse(once)
        assertEquals(1, Regex("MotionPhotoPresentationTimestampUs").findAll(once).count())
    }
}
