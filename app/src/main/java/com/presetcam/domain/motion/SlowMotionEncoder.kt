package com.presetcam.domain.motion

/**
 * Which video encoder records a slow-motion clip (R6). 1080p at 240 fps is beyond many H.264
 * encoders, and an encoder that cannot keep up drops frames (FHD240 clips held about 97 frames per
 * captured second). H.264 is taken when one of its encoders says it can take the size at the rate in
 * real time, then HEVC; with neither, H.264 anyway (the caller warns that frames may drop).
 *
 * Pure: the camera code reads each encoder's capabilities for the wanted size and rate into [Caps].
 */
object SlowMotionEncoder {
    enum class Codec(val mime: String) { H264(MIME_AVC), HEVC(MIME_HEVC) }

    /**
     * One encoder's answer for the wanted size and rate. [performancePointCovers] is whether one of its
     * performance points (Android 10+) covers it, or null when it lists none; then [declaresSizeAndRate],
     * its declared size and rate support, decides.
     */
    data class Caps(val mime: String, val performancePointCovers: Boolean?, val declaresSizeAndRate: Boolean) {
        val handles: Boolean get() = performancePointCovers ?: declaresSizeAndRate
    }

    /** The codec to record with, or null when no encoder declares the size and rate (H.264 is used then). */
    fun choose(encoders: List<Caps>): Codec? =
        Codec.entries.firstOrNull { codec -> encoders.any { it.mime.equals(codec.mime, ignoreCase = true) && it.handles } }

    const val MIME_AVC: String = "video/avc"
    const val MIME_HEVC: String = "video/hevc"
}
