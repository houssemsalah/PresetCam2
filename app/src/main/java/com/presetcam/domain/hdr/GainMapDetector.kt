package com.presetcam.domain.hdr

/**
 * Whether a saved JPEG carries an Ultra HDR gain map, read from its bytes: the gain-map XMP namespace
 * (Adobe's `hdrgm`, which Android's Ultra HDR writes) or the ISO 21496-1 gain-map marker. Used by the
 * capture read-back to record what the file really is (R7: at a locked 1x/3x the app promised a plain
 * JPEG, but the camera's own file already had a gain map).
 */
object GainMapDetector {
    private val MARKERS: List<ByteArray> = listOf(
        "http://ns.adobe.com/hdr-gain-map/1.0/",
        "hdrgm:Version",
        "urn:iso:std:iso:ts:21496:-1",
    ).map { it.toByteArray(Charsets.US_ASCII) }

    fun present(jpeg: ByteArray): Boolean = MARKERS.any { indexOf(jpeg, it) >= 0 }

    internal fun indexOf(data: ByteArray, pattern: ByteArray): Int {
        if (pattern.isEmpty() || data.size < pattern.size) return -1
        val first = pattern[0]
        val last = data.size - pattern.size
        var i = 0
        outer@ while (i <= last) {
            if (data[i] != first) {
                i++
                continue
            }
            for (k in 1 until pattern.size) {
                if (data[i + k] != pattern[k]) {
                    i++
                    continue@outer
                }
            }
            return i
        }
        return -1
    }
}
