package com.presetcam.processing

/**
 * Moves the EXIF block from one JPEG to another without decoding either, so a re-encoded
 * photo keeps its orientation, capture settings, date and location.
 *
 * The EXIF segment goes straight after SOI. Everything after it (including an Ultra HDR MPF
 * segment and its gain map) moves by the same amount, so relative offsets stay valid.
 */
object JpegExif {
    private const val MARKER: Int = 0xFF
    private const val SOI: Int = 0xD8
    private const val SOS: Int = 0xDA
    private const val EOI: Int = 0xD9
    private const val APP1: Int = 0xE1
    private val EXIF_HEADER: ByteArray = byteArrayOf(0x45, 0x78, 0x69, 0x66, 0x00, 0x00) // "Exif\0\0"

    /** The whole APP1 Exif segment (marker, length and payload) of [jpeg], or null. */
    fun extract(jpeg: ByteArray): ByteArray? {
        if (!isJpeg(jpeg)) return null
        var index = 2
        while (index + 4 <= jpeg.size) {
            if (u8(jpeg, index) != MARKER) return null
            val marker = u8(jpeg, index + 1)
            if (marker == SOS || marker == EOI) return null
            val length = (u8(jpeg, index + 2) shl 8) or u8(jpeg, index + 3)
            if (length < 2 || index + 2 + length > jpeg.size) return null
            if (marker == APP1 && length >= 2 + EXIF_HEADER.size && hasExifHeader(jpeg, index + 4)) {
                return jpeg.copyOfRange(index, index + 2 + length)
            }
            index += 2 + length
        }
        return null
    }

    /** [target] with [exifSegment] inserted after SOI; any EXIF already in [target] is kept out. */
    fun insert(target: ByteArray, exifSegment: ByteArray): ByteArray {
        require(isJpeg(target)) { "Target is not a JPEG" }
        require(exifSegment.size >= 4 && u8(exifSegment, 0) == MARKER && u8(exifSegment, 1) == APP1) { "Not an APP1 segment" }
        val withoutExif = remove(target)
        return withoutExif.copyOfRange(0, 2) + exifSegment + withoutExif.copyOfRange(2, withoutExif.size)
    }

    private fun remove(jpeg: ByteArray): ByteArray {
        val existing = extract(jpeg) ?: return jpeg
        val start = indexOf(jpeg, existing)
        return if (start < 0) jpeg else jpeg.copyOfRange(0, start) + jpeg.copyOfRange(start + existing.size, jpeg.size)
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }

    private fun isJpeg(bytes: ByteArray): Boolean = bytes.size >= 4 && u8(bytes, 0) == MARKER && u8(bytes, 1) == SOI

    private fun hasExifHeader(bytes: ByteArray, at: Int): Boolean =
        EXIF_HEADER.indices.all { bytes[at + it] == EXIF_HEADER[it] }

    private fun u8(bytes: ByteArray, at: Int): Int = bytes[at].toInt() and 0xFF
}
