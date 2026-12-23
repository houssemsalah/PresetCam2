package com.presetcam.domain.edit

/**
 * What an edited copy contains beyond tone and colour changes (spec B-28), written into the saved
 * JPEG as XMP so any viewer can tell: content the AI made up ([generated]: the eraser fills),
 * detail an AI model reconstructed ([reconstructed]: AI upscale), shapes that were moved
 * ([reshaped]: face and body reshaping) and AI processing that only removes noise ([aiProcessed]).
 */
data class EditProvenance(
    val generated: Boolean,
    val reconstructed: Boolean,
    val reshaped: Boolean,
    val aiProcessed: Boolean,
    val tools: List<String>,
) {
    /** True when the photo shows something the camera did not record. */
    val altersContent: Boolean get() = generated || reconstructed || reshaped

    /** The XMP packet (UTF-8 text) for the saved JPEG. */
    fun xmp(): String {
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val toolList = tools.joinToString(", ", transform = ::esc)
        return buildString {
            // An empty "begin" is allowed by the XMP spec and avoids a byte-order mark in the source.
            append("<?xpacket begin=\"\" id=\"W5M0MpCehiHzreSzNTczkc9d\"?>")
            append("<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">")
            append("<rdf:Description rdf:about=\"\" xmlns:presetcam=\"").append(NS).append("\" xmlns:xmp=\"http://ns.adobe.com/xap/1.0/\"")
            append(" xmp:CreatorTool=\"PresetCam editor\"")
            append(" presetcam:Generated=\"").append(generated).append('"')
            append(" presetcam:Reconstructed=\"").append(reconstructed).append('"')
            append(" presetcam:Reshaped=\"").append(reshaped).append('"')
            append(" presetcam:AiProcessed=\"").append(aiProcessed).append('"')
            append(" presetcam:Tools=\"").append(toolList).append("\"/>")
            append("</rdf:RDF></x:xmpmeta><?xpacket end=\"w\"?>")
        }
    }

    companion object {
        const val NS: String = "https://github.com/houssemsalah/PresetCam2/ns/edit/1.0/"

        /** Provenance of an edit made of [tools] (only those actually applied). */
        fun of(tools: List<EditTool>): EditProvenance = EditProvenance(
            generated = EditTool.AI_ERASE in tools || EditTool.REMOVE in tools,
            reconstructed = tools.any { (it.modelTask?.scale ?: 1) > 1 },
            reshaped = tools.any { it.kind == ToolKind.RESHAPE || it == EditTool.BODY_SLIM },
            aiProcessed = tools.any { it.kind == ToolKind.AI },
            tools = tools.map { it.label }.distinct(),
        )
    }
}

/** Puts an XMP packet into a JPEG as its own APP1 segment, after the JFIF and EXIF segments. */
object JpegXmp {
    private const val HEADER: String = "http://ns.adobe.com/xap/1.0/\u0000"
    private const val MAX_SEGMENT: Int = 65_533

    /** True when [jpeg] already has an XMP segment (Ultra HDR and motion photos keep theirs there). */
    fun hasXmp(jpeg: ByteArray): Boolean {
        if (jpeg.size < 4 || u8(jpeg, 0) != 0xFF || u8(jpeg, 1) != 0xD8) return false
        var pos = 2
        while (pos + 4 <= jpeg.size && u8(jpeg, pos) == 0xFF) {
            val marker = u8(jpeg, pos + 1)
            if (marker == SOS || marker == EOI) return false
            val length = (u8(jpeg, pos + 2) shl 8) or u8(jpeg, pos + 3)
            if (length < 2) return false
            if (marker == APP1 && startsWith(jpeg, pos + 4, HEADER)) return true
            pos += 2 + length
        }
        return false
    }

    /** [jpeg] with [xmp] added; an XMP segment already in [jpeg] is replaced. Unchanged when not a JPEG. */
    fun insert(jpeg: ByteArray, xmp: String): ByteArray {
        if (jpeg.size < 4 || u8(jpeg, 0) != 0xFF || u8(jpeg, 1) != 0xD8) return jpeg
        val payload = HEADER.encodeToByteArray() + xmp.encodeToByteArray()
        require(payload.size <= MAX_SEGMENT) { "XMP packet too large for one segment" }
        // Walk the header segments: keep APP0 and EXIF APP1 first, drop an old XMP APP1.
        var pos = 2
        var insertAt = 2
        val dropped = mutableListOf<IntRange>()
        while (pos + 4 <= jpeg.size && u8(jpeg, pos) == 0xFF) {
            val marker = u8(jpeg, pos + 1)
            if (marker == SOS || marker == EOI) break
            val length = (u8(jpeg, pos + 2) shl 8) or u8(jpeg, pos + 3)
            val end = pos + 2 + length
            if (length < 2 || end > jpeg.size) break
            val isXmp = marker == APP1 && startsWith(jpeg, pos + 4, HEADER)
            val isExif = marker == APP1 && startsWith(jpeg, pos + 4, "Exif\u0000\u0000")
            if (isXmp) dropped += pos until end
            if (marker == APP0 || isExif) insertAt = maxOf(insertAt, end)
            pos = end
        }
        val out = java.io.ByteArrayOutputStream(jpeg.size + payload.size + 4)
        var i = 0
        fun copyUpTo(limit: Int) {
            while (i < limit) {
                val skip = dropped.firstOrNull { i in it }
                if (skip != null) {
                    i = skip.last + 1
                } else {
                    out.write(jpeg[i].toInt())
                    i++
                }
            }
        }
        copyUpTo(insertAt)
        val len = payload.size + 2
        out.write(0xFF)
        out.write(APP1)
        out.write(len shr 8)
        out.write(len and 0xFF)
        out.write(payload)
        copyUpTo(jpeg.size)
        return out.toByteArray()
    }

    /**
     * [jpeg] with [xmp] added as a second XMP segment right after the first, which stays as it is.
     * For Ultra HDR files: their first XMP points viewers to the gain map, and the multi-picture
     * index after it counts from its own position, so nothing after the new segment moves for it.
     */
    fun append(jpeg: ByteArray, xmp: String): ByteArray {
        if (jpeg.size < 4 || u8(jpeg, 0) != 0xFF || u8(jpeg, 1) != 0xD8) return jpeg
        val payload = HEADER.encodeToByteArray() + xmp.encodeToByteArray()
        require(payload.size <= MAX_SEGMENT) { "XMP packet too large for one segment" }
        var pos = 2
        var after = -1
        while (pos + 4 <= jpeg.size && u8(jpeg, pos) == 0xFF) {
            val marker = u8(jpeg, pos + 1)
            if (marker == SOS || marker == EOI) break
            val length = (u8(jpeg, pos + 2) shl 8) or u8(jpeg, pos + 3)
            val end = pos + 2 + length
            if (length < 2 || end > jpeg.size) break
            if (marker == APP1 && startsWith(jpeg, pos + 4, HEADER)) {
                after = end
                break
            }
            pos = end
        }
        if (after < 0) return insert(jpeg, xmp)
        val len = payload.size + 2
        val out = java.io.ByteArrayOutputStream(jpeg.size + len + 2)
        out.write(jpeg, 0, after)
        out.write(0xFF)
        out.write(APP1)
        out.write(len shr 8)
        out.write(len and 0xFF)
        out.write(payload)
        out.write(jpeg, after, jpeg.size - after)
        return out.toByteArray()
    }

    /**
     * [jpeg] with the descriptions of [xmp] merged into the XMP segment it already has, so the file
     * keeps one XMP packet (the standard allows only one; readers that stop at the first never see a
     * second). An earlier PresetCam description in the same namespace as one of [xmp]'s is replaced, so
     * writing twice does not repeat fields. Everything else in the old packet (an Ultra HDR file's
     * gain map directory, a motion photo's video item) stays. A multi-picture index before the
     * segment is patched for the size change. With no XMP yet this is [insert]; when either packet
     * has no rdf:RDF, or the merged packet would not fit one segment, it falls back to [append].
     */
    fun merge(jpeg: ByteArray, xmp: String): ByteArray {
        if (jpeg.size < 4 || u8(jpeg, 0) != 0xFF || u8(jpeg, 1) != 0xD8) return jpeg
        val segments = try {
            com.presetcam.domain.motion.MotionPhotoWriter.headerSegments(jpeg)
        } catch (e: com.presetcam.domain.motion.MotionPhotoWriter.NotAJpeg) {
            return jpeg
        }
        val seg = segments.firstOrNull { it.marker == APP1 && startsWith(jpeg, it.payloadStart, HEADER) }
            ?: return insert(jpeg, xmp)
        val old = String(jpeg, seg.payloadStart + HEADER.length, seg.payloadLength - HEADER.length, Charsets.UTF_8)
        val merged = mergePackets(old, xmp) ?: return append(jpeg, xmp)
        val payload = HEADER.encodeToByteArray() + merged.encodeToByteArray()
        if (payload.size > MAX_SEGMENT) return append(jpeg, xmp)
        val len = payload.size + 2
        val out = java.io.ByteArrayOutputStream(jpeg.size + payload.size)
        out.write(jpeg, 0, seg.start)
        out.write(0xFF)
        out.write(APP1)
        out.write(len shr 8)
        out.write(len and 0xFF)
        out.write(payload)
        out.write(jpeg, seg.end, jpeg.size - seg.end)
        val result = out.toByteArray()
        val delta = (len + 2) - (seg.end - seg.start)
        if (delta != 0) {
            segments.filter { it.marker == APP2 && it.start < seg.start && startsWith(jpeg, it.payloadStart, "MPF\u0000") }
                .forEach { com.presetcam.domain.motion.MotionPhotoWriter.patchMpf(result, it.start, delta) }
        }
        return result
    }

    /** [old] with [incoming]'s descriptions in its rdf:RDF, or null when either has no rdf:RDF. */
    internal fun mergePackets(old: String, incoming: String): String? {
        val inOpen = incoming.indexOf("<rdf:RDF")
        val inOpenEnd = if (inOpen < 0) -1 else incoming.indexOf('>', inOpen)
        val inClose = incoming.lastIndexOf("</rdf:RDF>")
        if (inOpenEnd < 0 || inClose < inOpenEnd) return null
        val body = incoming.substring(inOpenEnd + 1, inClose).trim()
        val oldOpen = old.indexOf("<rdf:RDF")
        val oldClose = old.lastIndexOf("</rdf:RDF>")
        if (oldOpen < 0 || oldClose < oldOpen) return null
        val namespaces = Regex("""xmlns:[A-Za-z0-9_.-]+="([^"]*)"""").findAll(body).map { it.groupValues[1] }
            .filter { it.startsWith(OWN_NS) }.toSet()
        var kept = old
        for (range in topDescriptions(old, oldOpen, oldClose).asReversed()) {
            val openTagEnd = old.indexOf('>', range.first)
            val openTag = old.substring(range.first, openTagEnd + 1)
            val declares = Regex("""xmlns:[A-Za-z0-9_.-]+="([^"]*)"""").findAll(openTag).map { it.groupValues[1] }
            if (declares.any { it in namespaces }) kept = kept.removeRange(range)
        }
        val close = kept.lastIndexOf("</rdf:RDF>")
        return kept.substring(0, close).trimEnd() + "\n    " + body + "\n  " + kept.substring(close)
    }

    /** Index ranges of the rdf:Description elements directly inside rdf:RDF. */
    private fun topDescriptions(xmp: String, rdfOpen: Int, rdfClose: Int): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var at = xmp.indexOf("<rdf:Description", rdfOpen)
        while (at in 0 until rdfClose) {
            val tagEnd = xmp.indexOf('>', at)
            if (tagEnd < 0) break
            var end: Int
            if (xmp[tagEnd - 1] == '/') {
                end = tagEnd + 1
            } else {
                // Find the matching close, counting nested descriptions.
                var depth = 1
                var p = tagEnd + 1
                end = -1
                while (depth > 0) {
                    val nextOpen = xmp.indexOf("<rdf:Description", p)
                    val nextClose = xmp.indexOf("</rdf:Description>", p)
                    if (nextClose < 0) break
                    if (nextOpen in 0 until nextClose) {
                        val e = xmp.indexOf('>', nextOpen)
                        if (e < 0) break
                        if (xmp[e - 1] != '/') depth++
                        p = e + 1
                    } else {
                        depth--
                        p = nextClose + "</rdf:Description>".length
                    }
                }
                if (depth == 0) end = p
            }
            if (end < 0) break
            out += at until end
            at = xmp.indexOf("<rdf:Description", end)
        }
        return out
    }

    private fun startsWith(data: ByteArray, at: Int, text: String): Boolean {
        if (at + text.length > data.size) return false
        for (k in text.indices) if (data[at + k] != text[k].code.toByte()) return false
        return true
    }

    private fun u8(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF

    private const val APP0 = 0xE0
    private const val APP1 = 0xE1
    private const val APP2 = 0xE2
    /** Namespaces PresetCam writes; only descriptions in these are replaced, never another writer's. */
    private const val OWN_NS = "https://github.com/houssemsalah/PresetCam2/ns/"
    private const val SOS = 0xDA
    private const val EOI = 0xD9
}
