package com.presetcam.domain.motion

/**
 * Finds the video inside a motion photo: Google's format (version 1, with a Container directory,
 * or the older MicroVideo offset) and Samsung's own (the video after a "MotionPhoto_Data" tag in
 * the file's trailer). Used by the gallery to play a motion photo and to pick another key frame.
 */
object MotionPhotoReader {

    /** Where the MP4 sits in the file, and when the photo was taken inside it (-1 when not given). */
    data class Clip(val start: Int, val length: Int, val photoTimeUs: Long) {
        val end: Int get() = start + length
    }

    private val ITEM_TAG = Regex("<[A-Za-z_][\\w.-]*:Item\\b[^>]*>")
    private val SEMANTIC = Regex("[A-Za-z_][\\w.-]*:Semantic=\"([^\"]*)\"")
    private val LENGTH = Regex("[A-Za-z_][\\w.-]*:Length=\"(\\d+)\"")
    private val PADDING = Regex("[A-Za-z_][\\w.-]*:Padding=\"(\\d+)\"")
    private val OFFSET = Regex("[A-Za-z_][\\w.-]*:MicroVideoOffset=\"(\\d+)\"")
    private val TIME = Regex("[A-Za-z_][\\w.-]*:(?:MotionPhoto|MicroVideo)PresentationTimestampUs=\"(-?\\d+)\"")
    private val SAMSUNG_TAG = "MotionPhoto_Data".toByteArray(Charsets.US_ASCII)

    /** The photo's XMP packet, or null when it has none (or the file isn't a JPEG). */
    fun xmp(file: ByteArray): String? = try {
        val header = MotionPhotoWriter.XMP_HEADER
        MotionPhotoWriter.headerSegments(file)
            .firstOrNull { it.marker == 0xE1 && startsWith(file, it.payloadStart, header) }
            ?.let { String(file, it.payloadStart + header.length, it.payloadLength - header.length, Charsets.UTF_8) }
    } catch (e: MotionPhotoWriter.NotAJpeg) {
        null
    }

    /** True when the photo says it carries a video (a quick check from the header alone). */
    fun isMotionPhoto(xmp: String?): Boolean =
        xmp != null && (Regex(":MotionPhoto=\"1\"").containsMatchIn(xmp) || Regex(":MicroVideo=\"1\"").containsMatchIn(xmp))

    /** The video in [file], or null when there is none or it doesn't look like an MP4. */
    fun find(file: ByteArray): Clip? {
        val xmp = xmp(file)
        val time = xmp?.let { TIME.find(it)?.groupValues?.get(1)?.toLongOrNull() } ?: -1L
        fromXmp(xmp, file.size)?.let { (start, length) -> if (looksLikeMp4(file, start)) return Clip(start, length, time) }
        val tag = lastIndexOf(file, SAMSUNG_TAG)
        if (tag >= 0) {
            val start = tag + SAMSUNG_TAG.size
            if (looksLikeMp4(file, start)) return Clip(start, file.size - start, time)
        }
        return null
    }

    /** Start and length of the video from the XMP, counted from the end of a file of [fileSize] bytes. */
    fun fromXmp(xmp: String?, fileSize: Int): Pair<Int, Int>? {
        xmp ?: return null
        // Container directory: items after the primary sit back to back at the end of the file.
        val items = ITEM_TAG.findAll(xmp).map { it.value }.toList()
        val motionIndex = items.indexOfFirst { SEMANTIC.find(it)?.groupValues?.get(1) == "MotionPhoto" }
        if (motionIndex >= 0) {
            var fromEnd = 0L
            for (i in items.indices.reversed()) {
                if (i == 0) break
                val len = LENGTH.find(items[i])?.groupValues?.get(1)?.toLongOrNull() ?: return null
                val pad = PADDING.find(items[i])?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                fromEnd += len + if (i < items.size - 1) pad else 0L
                if (i == motionIndex) {
                    val length = len.toInt()
                    val start = (fileSize - fromEnd).toInt()
                    return if (start in 0 until fileSize && length > 0) start to length else null
                }
            }
        }
        // MicroVideo (format version 0): the video is the last N bytes.
        val offset = OFFSET.find(xmp)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val start = fileSize - offset
        return if (offset > 0 && start > 0) start to offset else null
    }

    /** An MP4 starts with a box whose type is "ftyp". */
    fun looksLikeMp4(file: ByteArray, start: Int): Boolean =
        start >= 0 && start + 8 <= file.size && startsWith(file, start + 4, "ftyp")

    private fun startsWith(data: ByteArray, at: Int, text: String): Boolean {
        if (at < 0 || at + text.length > data.size) return false
        for (i in text.indices) if (data[at + i] != text[i].code.toByte()) return false
        return true
    }

    private fun lastIndexOf(data: ByteArray, needle: ByteArray): Int {
        var i = data.size - needle.size
        while (i >= 0) {
            var ok = true
            for (j in needle.indices) if (data[i + j] != needle[j]) { ok = false; break }
            if (ok) return i
            i--
        }
        return -1
    }
}
