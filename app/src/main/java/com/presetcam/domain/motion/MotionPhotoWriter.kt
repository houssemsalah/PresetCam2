package com.presetcam.domain.motion

import java.io.ByteArrayOutputStream

/**
 * Turns a JPEG and a short MP4 into a Google Motion Photo (format version 1): the video is
 * appended after the photo, and the photo's XMP says where it is (GCamera:MotionPhoto and a
 * Container:Directory item). Google Photos and other galleries that read the format play it; apps
 * that don't still show the photo, since the video only follows the JPEG's end.
 *
 * Ultra HDR photos already carry a Container:Directory with their gain map: the video is added as
 * the next item, and the MPF offsets that point at the gain map are corrected when the header grows.
 */
object MotionPhotoWriter {

    const val XMP_HEADER = "http://ns.adobe.com/xap/1.0/\u0000"
    private const val NS_CAMERA = "http://ns.google.com/photos/1.0/camera/"
    private const val NS_CONTAINER = "http://ns.google.com/photos/1.0/container/"
    private const val NS_ITEM = "http://ns.google.com/photos/1.0/container/item/"
    private const val NS_RDF = "http://www.w3.org/1999/02/22-rdf-syntax-ns#"

    /** A marker segment before the image data: [start] is the 0xFF of its marker in the file. */
    data class Segment(val marker: Int, val start: Int, val length: Int) {
        /** Bytes of the payload after the two length bytes. */
        val payloadStart: Int get() = start + 4
        val payloadLength: Int get() = length - 2
        val end: Int get() = start + 2 + length
    }

    class NotAJpeg(message: String) : IllegalArgumentException(message)

    fun write(jpeg: ByteArray, mp4: ByteArray, presentationTimestampUs: Long): ByteArray {
        val segments = headerSegments(jpeg)
        val xmpSeg = segments.firstOrNull { it.marker == APP1 && startsWith(jpeg, it.payloadStart, XMP_HEADER) }
        val oldXmp = xmpSeg?.let {
            String(jpeg, it.payloadStart + XMP_HEADER.length, it.payloadLength - XMP_HEADER.length, Charsets.UTF_8)
        }
        val newXmp = if (oldXmp != null) {
            addToXmp(oldXmp, mp4.size, presentationTimestampUs)
        } else {
            freshXmp(mp4.size, presentationTimestampUs)
        }
        val newPayload = (XMP_HEADER + newXmp).toByteArray(Charsets.UTF_8)
        require(newPayload.size + 2 <= MAX_SEGMENT) { "XMP too large for one segment" }
        val newSegment = ByteArrayOutputStream(newPayload.size + 4).apply {
            write(0xFF); write(APP1)
            write((newPayload.size + 2) ushr 8); write((newPayload.size + 2) and 0xFF)
            write(newPayload)
        }.toByteArray()

        // Where the new XMP goes and how many bytes it replaces.
        val insertAt: Int
        val removed: Int
        if (xmpSeg != null) {
            insertAt = xmpSeg.start
            removed = xmpSeg.end - xmpSeg.start
        } else {
            // After APP0 (JFIF) and the EXIF APP1, before anything else.
            val leading = segments.takeWhile { it.marker == APP0 || (it.marker == APP1 && startsWith(jpeg, it.payloadStart, "Exif\u0000\u0000")) }
            insertAt = leading.lastOrNull()?.end ?: 2
            removed = 0
        }
        val delta = newSegment.size - removed
        val out = ByteArrayOutputStream(jpeg.size + delta + mp4.size)
        out.write(jpeg, 0, insertAt)
        out.write(newSegment)
        out.write(jpeg, insertAt + removed, jpeg.size - insertAt - removed)
        val result = out.toByteArray()
        // MPF offsets are counted from the MPF segment itself: they only go stale when the MPF sits
        // after the edit (the gain map moved, the MPF did not move the same amount).
        if (delta != 0) {
            for (seg in segments) {
                if (seg.marker != APP2 || !startsWith(jpeg, seg.payloadStart, "MPF\u0000")) continue
                if (seg.start < insertAt) patchMpf(result, seg.start, delta)
            }
        }
        return result + mp4
    }

    /** Marker segments from SOI up to SOS (exclusive). */
    fun headerSegments(jpeg: ByteArray): List<Segment> {
        if (jpeg.size < 4 || u8(jpeg, 0) != 0xFF || u8(jpeg, 1) != SOI) throw NotAJpeg("Not a JPEG")
        val out = ArrayList<Segment>()
        var p = 2
        while (p + 4 <= jpeg.size) {
            if (u8(jpeg, p) != 0xFF) throw NotAJpeg("Broken marker at $p")
            var marker = u8(jpeg, p + 1)
            while (marker == 0xFF && p + 2 < jpeg.size) { p++; marker = u8(jpeg, p + 1) }
            if (marker == SOS || marker == EOI) break
            val len = (u8(jpeg, p + 2) shl 8) or u8(jpeg, p + 3)
            if (len < 2 || p + 2 + len > jpeg.size) throw NotAJpeg("Bad segment length at $p")
            out += Segment(marker, p, len)
            p += 2 + len
        }
        return out
    }

    /** XMP for a JPEG that had none. */
    fun freshXmp(videoLength: Int, presentationUs: Long): String =
        "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\" x:xmptk=\"PresetCam\">" +
            "<rdf:RDF xmlns:rdf=\"$NS_RDF\">" +
            "<rdf:Description rdf:about=\"\" xmlns:GCamera=\"$NS_CAMERA\" xmlns:Container=\"$NS_CONTAINER\" xmlns:Item=\"$NS_ITEM\" " +
            cameraAttributes("GCamera", presentationUs) + ">" +
            "<Container:Directory><rdf:Seq>" +
            "<rdf:li rdf:parseType=\"Resource\"><Container:Item Item:Mime=\"image/jpeg\" Item:Semantic=\"Primary\" Item:Length=\"0\" Item:Padding=\"0\"/></rdf:li>" +
            videoItem("Container", "Item", videoLength) +
            "</rdf:Seq></Container:Directory>" +
            "</rdf:Description></rdf:RDF></x:xmpmeta>"

    /** Adds the motion photo fields to existing XMP (for example Ultra HDR's), keeping everything in it. */
    fun addToXmp(xmp: String, videoLength: Int, presentationUs: Long): String {
        val descStart = xmp.indexOf("<rdf:Description")
        if (descStart < 0) {
            // No description to extend: replace the packet's content with a fresh one.
            return freshXmp(videoLength, presentationUs)
        }
        val tagEnd = xmp.indexOf('>', descStart)
        require(tagEnd > 0) { "Unclosed rdf:Description" }
        val selfClosing = xmp[tagEnd - 1] == '/'
        val openTag = xmp.substring(descStart, if (selfClosing) tagEnd - 1 else tagEnd)

        val camera = prefixFor(xmp, NS_CAMERA) ?: "GCamera"
        val container = prefixFor(xmp, NS_CONTAINER) ?: "Container"
        val item = prefixFor(xmp, NS_ITEM) ?: "Item"
        val decls = StringBuilder()
        if (!openTag.contains("=\"$NS_CAMERA\"")) decls.append(" xmlns:$camera=\"$NS_CAMERA\"")
        if (!openTag.contains("=\"$NS_CONTAINER\"") && prefixFor(xmp, NS_CONTAINER) == null) decls.append(" xmlns:$container=\"$NS_CONTAINER\"")
        if (!openTag.contains("=\"$NS_ITEM\"") && prefixFor(xmp, NS_ITEM) == null) decls.append(" xmlns:$item=\"$NS_ITEM\"")
        val cleanedTag = removeAttributes(openTag, camera, listOf("MotionPhoto", "MotionPhotoVersion", "MotionPhotoPresentationTimestampUs", "MicroVideo", "MicroVideoVersion", "MicroVideoOffset", "MicroVideoPresentationTimestampUs"))
        val newOpen = cleanedTag + decls + " " + cameraAttributes(camera, presentationUs)

        val bodyStart = tagEnd + 1
        val body: String
        val after: String
        if (selfClosing) {
            body = ""
            after = xmp.substring(bodyStart)
        } else {
            val close = xmp.indexOf("</rdf:Description>", bodyStart)
            require(close > 0) { "Unclosed rdf:Description" }
            body = xmp.substring(bodyStart, close)
            after = xmp.substring(close + "</rdf:Description>".length)
        }
        val dirOpen = "<$container:Directory>"
        val dirIndex = body.indexOf(dirOpen)
        val newBody = if (dirIndex >= 0) {
            val seqClose = body.indexOf("</rdf:Seq>", dirIndex)
            require(seqClose > 0) { "Container directory without a list" }
            body.substring(0, seqClose) + videoItem(container, item, videoLength) + body.substring(seqClose)
        } else {
            body + "$dirOpen<rdf:Seq>" +
                "<rdf:li rdf:parseType=\"Resource\"><$container:Item $item:Mime=\"image/jpeg\" $item:Semantic=\"Primary\" $item:Length=\"0\" $item:Padding=\"0\"/></rdf:li>" +
                videoItem(container, item, videoLength) +
                "</rdf:Seq></$container:Directory>"
        }
        return xmp.substring(0, descStart) + newOpen + ">" + newBody + "</rdf:Description>" + after
    }

    private fun cameraAttributes(prefix: String, presentationUs: Long): String =
        "$prefix:MotionPhoto=\"1\" $prefix:MotionPhotoVersion=\"1\" $prefix:MotionPhotoPresentationTimestampUs=\"$presentationUs\""

    private fun videoItem(container: String, item: String, length: Int): String =
        "<rdf:li rdf:parseType=\"Resource\"><$container:Item $item:Mime=\"video/mp4\" $item:Semantic=\"MotionPhoto\" $item:Length=\"$length\" $item:Padding=\"0\"/></rdf:li>"

    private fun prefixFor(xmp: String, ns: String): String? =
        Regex("xmlns:([A-Za-z_][\\w.-]*)=\"" + Regex.escape(ns) + "\"").find(xmp)?.groupValues?.get(1)

    private fun removeAttributes(tag: String, prefix: String, names: List<String>): String {
        var out = tag
        for (n in names) out = out.replace(Regex("\\s+" + Regex.escape("$prefix:$n") + "=\"[^\"]*\""), "")
        return out
    }

    /** Adds [delta] to every non-zero image offset in the MP index of the MPF segment at [segStart]. */
    internal fun patchMpf(data: ByteArray, segStart: Int, delta: Int) {
        val tiff = segStart + 4 + 4 // marker(2) + length(2) + "MPF\0"
        val little = when {
            u8(data, tiff) == 0x49 && u8(data, tiff + 1) == 0x49 -> true
            u8(data, tiff) == 0x4D && u8(data, tiff + 1) == 0x4D -> false
            else -> return
        }
        fun r16(p: Int) = if (little) u8(data, p) or (u8(data, p + 1) shl 8) else (u8(data, p) shl 8) or u8(data, p + 1)
        fun r32(p: Int): Long = if (little) {
            (u8(data, p).toLong()) or (u8(data, p + 1).toLong() shl 8) or (u8(data, p + 2).toLong() shl 16) or (u8(data, p + 3).toLong() shl 24)
        } else {
            (u8(data, p).toLong() shl 24) or (u8(data, p + 1).toLong() shl 16) or (u8(data, p + 2).toLong() shl 8) or u8(data, p + 3).toLong()
        }
        fun w32(p: Int, v: Long) {
            if (little) {
                data[p] = v.toByte(); data[p + 1] = (v shr 8).toByte(); data[p + 2] = (v shr 16).toByte(); data[p + 3] = (v shr 24).toByte()
            } else {
                data[p] = (v shr 24).toByte(); data[p + 1] = (v shr 16).toByte(); data[p + 2] = (v shr 8).toByte(); data[p + 3] = v.toByte()
            }
        }
        val ifd = tiff + r32(tiff + 4).toInt()
        val count = r16(ifd)
        var entriesAt = -1
        var entriesCount = 0
        for (i in 0 until count) {
            val e = ifd + 2 + i * 12
            if (r16(e) == MP_ENTRY_TAG) {
                entriesCount = (r32(e + 4) / 16).toInt()
                entriesAt = tiff + r32(e + 8).toInt()
            }
        }
        if (entriesAt < 0) return
        for (i in 0 until entriesCount) {
            val offsetPos = entriesAt + i * 16 + 8
            val offset = r32(offsetPos)
            if (offset != 0L) w32(offsetPos, offset + delta)
        }
    }

    private fun startsWith(data: ByteArray, at: Int, text: String): Boolean {
        if (at + text.length > data.size) return false
        for (i in text.indices) if (data[at + i] != text[i].code.toByte()) return false
        return true
    }

    private fun u8(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF

    private const val SOI = 0xD8
    private const val EOI = 0xD9
    private const val SOS = 0xDA
    private const val APP0 = 0xE0
    private const val APP1 = 0xE1
    private const val APP2 = 0xE2
    private const val MAX_SEGMENT = 65535
    private const val MP_ENTRY_TAG = 0xB002
}
