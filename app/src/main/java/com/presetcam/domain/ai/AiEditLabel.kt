package com.presetcam.domain.ai

/**
 * How a saved photo was made, in the IPTC Digital Source Type terms that Google Photos, Google
 * Search and other apps read to label AI edits ("Edited with AI tools"). PresetCam writes it into
 * every edited copy so an AI edit is never passed off as an untouched photo.
 *
 * Terms: https://cv.iptc.org/newscodes/digitalsourcetype/
 */
enum class DigitalSource(val code: String, val label: String) {
    /** Edits made by the person with ordinary tools (sliders, retouch, crop). */
    HUMAN_EDITS("humanEdits", "Edited with non-AI tools"),

    /** An algorithm corrected the photo without changing what's in it, such as noise reduction. */
    ALGORITHMICALLY_ENHANCED("algorithmicallyEnhanced", "Enhanced with AI, content unchanged"),

    /** A generative model added pixels, such as filling an erased area or inventing fine detail. */
    GENERATIVE_EDIT("compositeWithTrainedAlgorithmicMedia", "Edited with generative AI"),
    ;

    val uri: String get() = "$NAMESPACE$code"

    companion object {
        const val NAMESPACE: String = "http://cv.iptc.org/newscodes/digitalsourcetype/"

        /**
         * The source type for a photo after [tasks] ran on it (plus any ordinary edits). The most
         * telling one wins: a single generative step labels the whole photo.
         */
        fun of(tasks: Collection<ModelTask>): DigitalSource = when {
            tasks.any { it.generative } -> GENERATIVE_EDIT
            tasks.isNotEmpty() -> ALGORITHMICALLY_ENHANCED
            else -> HUMAN_EDITS
        }
    }
}

/**
 * Whether a model adds content of its own. The eraser paints in what it imagines behind the
 * object; the 2x model is a GAN that invents fine texture. Denoise only removes noise.
 */
val ModelTask.generative: Boolean
    get() = when (this) {
        ModelTask.DENOISE -> false
        ModelTask.SUPER_RESOLUTION_2X, ModelTask.SUPER_RESOLUTION_4X, ModelTask.INPAINT -> true
    }

/** One AI step that changed a saved photo: what it was and which model did it. */
data class AiStep(val task: ModelTask, val tool: String, val model: String?)

/** The label written into a saved copy. */
data class AiEditLabel(val source: DigitalSource, val steps: List<AiStep>, val software: String) {
    /** One line for EXIF and the edit report, such as "Edited with generative AI: AI eraser (MI-GAN)". */
    val summary: String
        get() = if (steps.isEmpty()) {
            source.label
        } else {
            source.label + ": " + steps.joinToString(", ") { s -> s.tool + (s.model?.let { " ($it)" } ?: "") }
        }

    /** An XMP packet with the IPTC Digital Source Type, the creator tool and the AI steps. */
    fun xmp(): String {
        val tools = steps.joinToString("") { s ->
            "<rdf:li>${escape(s.tool + (s.model?.let { " ($it)" } ?: ""))}</rdf:li>"
        }
        val toolList = if (steps.isEmpty()) "" else "<presetcam:AiTools><rdf:Bag>$tools</rdf:Bag></presetcam:AiTools>"
        return buildString {
            append("<?xpacket begin=\"\uFEFF\" id=\"W5M0MpCehiHzreSzNTczkc9d\"?>")
            append("<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">")
            append("<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">")
            append("<rdf:Description rdf:about=\"\"")
            append(" xmlns:Iptc4xmpExt=\"http://iptc.org/std/Iptc4xmpExt/2008-02-29/\"")
            append(" xmlns:xmp=\"http://ns.adobe.com/xap/1.0/\"")
            append(" xmlns:presetcam=\"https://github.com/houssemsalah/PresetCam2/ns/1.0/\"")
            append(" Iptc4xmpExt:DigitalSourceType=\"").append(escape(source.uri)).append('"')
            append(" xmp:CreatorTool=\"").append(escape(software)).append("\">")
            append(toolList)
            append("</rdf:Description></rdf:RDF></x:xmpmeta>")
            append("<?xpacket end=\"w\"?>")
        }
    }

    private fun escape(text: String): String = buildString {
        text.forEach { c ->
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                else -> if (c.code >= 0x20 || c == '\t') append(c)
            }
        }
    }

    companion object {
        fun of(steps: List<AiStep>, software: String): AiEditLabel =
            AiEditLabel(DigitalSource.of(steps.map { it.task }), steps.distinct(), software)
    }
}

/**
 * Puts an XMP packet into a JPEG as its own APP1 segment, the place every photo app reads XMP
 * from. An XMP segment already there is replaced; nothing else in the file changes.
 */
object JpegXmp {
    private const val SIGNATURE = "http://ns.adobe.com/xap/1.0/\u0000"
    private const val MARKER = 0xFF
    private const val SOI = 0xD8
    private const val APP0 = 0xE0
    private const val APP1 = 0xE1
    private const val APP15 = 0xEF
    private const val MAX_SEGMENT = 65533

    fun insert(jpeg: ByteArray, packet: String): ByteArray {
        require(jpeg.size >= 4 && u(jpeg, 0) == MARKER && u(jpeg, 1) == SOI) { "Not a JPEG" }
        val payload = SIGNATURE.toByteArray(Charsets.ISO_8859_1) + packet.toByteArray(Charsets.UTF_8)
        require(payload.size <= MAX_SEGMENT) { "XMP packet too large for one segment" }

        // Walk the APPn segments at the start; keep all but an existing XMP one, insert ours after them.
        var pos = 2
        val kept = java.io.ByteArrayOutputStream()
        while (pos + 4 <= jpeg.size && u(jpeg, pos) == MARKER) {
            val marker = u(jpeg, pos + 1)
            if (marker !in APP0..APP15) break
            val length = (u(jpeg, pos + 2) shl 8) or u(jpeg, pos + 3)
            val end = pos + 2 + length
            require(length >= 2 && end <= jpeg.size) { "Broken JPEG segment" }
            if (!(marker == APP1 && isXmp(jpeg, pos + 4, length - 2))) kept.write(jpeg, pos, end - pos)
            pos = end
        }
        val out = java.io.ByteArrayOutputStream(jpeg.size + payload.size + 4)
        out.write(jpeg, 0, 2)
        out.write(kept.toByteArray())
        out.write(MARKER)
        out.write(APP1)
        val length = payload.size + 2
        out.write(length shr 8)
        out.write(length and 0xFF)
        out.write(payload)
        out.write(jpeg, pos, jpeg.size - pos)
        return out.toByteArray()
    }

    /** The XMP packet in [jpeg], or null. */
    fun read(jpeg: ByteArray): String? {
        var pos = 2
        while (pos + 4 <= jpeg.size && u(jpeg, pos) == MARKER) {
            val marker = u(jpeg, pos + 1)
            if (marker !in APP0..APP15) return null
            val length = (u(jpeg, pos + 2) shl 8) or u(jpeg, pos + 3)
            if (marker == APP1 && isXmp(jpeg, pos + 4, length - 2)) {
                val start = pos + 4 + SIGNATURE.length
                return String(jpeg, start, pos + 2 + length - start, Charsets.UTF_8)
            }
            pos += 2 + length
        }
        return null
    }

    private fun isXmp(bytes: ByteArray, start: Int, size: Int): Boolean {
        if (size < SIGNATURE.length || start + SIGNATURE.length > bytes.size) return false
        return SIGNATURE.indices.all { bytes[start + it] == SIGNATURE[it].code.toByte() }
    }

    private fun u(bytes: ByteArray, i: Int): Int = bytes[i].toInt() and 0xFF
}
