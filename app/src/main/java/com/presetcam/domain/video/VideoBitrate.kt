package com.presetcam.domain.video

import kotlin.math.roundToInt

/** What the phone's encoders report for one codec (from MediaCodecList, see camera/VideoSettings.kt). */
data class EncoderSupport(
    val codec: VideoCodec,
    /** Highest bitrate the hardware encoder accepts, bit/s. */
    val maxBitrate: Int,
    /** Largest frame the encoder takes. */
    val maxWidth: Int,
    val maxHeight: Int,
    /** 10-bit HEVC Main10 (needed for HLG). */
    val tenBit: Boolean,
    val hardware: Boolean,
)

/** What the recorder will be asked for, after every choice was checked against the phone. */
data class RecorderPlan(
    /** android.media.MediaFormat MIME type, or null for CameraX's default. */
    val videoMime: String?,
    /** Target bitrate in bit/s, or 0 for CameraX's default. */
    val videoBitrate: Int,
    val audioChannels: Int,
    /** AAC bitrate in bit/s, or 0 for CameraX's default. */
    val audioBitrate: Int,
    /** Why a choice was changed (e.g. "HEVC isn't available, recording H.264"); empty when none. */
    val notes: List<String>,
) {
    val codecLabel: String
        get() = when (videoMime) {
            MIME_HEVC -> "HEVC"
            MIME_AVC -> "H.264"
            else -> "Auto"
        }

    companion object {
        const val MIME_AVC: String = "video/avc"
        const val MIME_HEVC: String = "video/hevc"
        val DEFAULT: RecorderPlan = RecorderPlan(null, 0, 2, 0, emptyList())
    }
}

/**
 * Bitrate choices. Reference figures are close to what Samsung's camera writes in "High bitrate"
 * mode for H.264 and are scaled by resolution and frame rate; HEVC needs about 60% for the same
 * quality, but pro users pick HEVC for headroom, so its HIGH/MAX levels are not reduced.
 */
object VideoBitrate {
    /** H.264 reference at 1080p30, bit/s (Samsung "Standard" is about 17 Mbit/s). */
    private const val REF_1080P30: Double = 20_000_000.0
    private const val REF_PIXELS: Double = 1920.0 * 1080.0
    private const val REF_FPS: Double = 30.0
    private const val HEVC_STANDARD_FACTOR: Double = 0.6
    private const val HIGH_FACTOR: Double = 2.0
    private const val MAX_FACTOR: Double = 3.0
    /** Floor so tiny streams are never starved. */
    private const val MIN_BITRATE: Int = 2_000_000

    /**
     * Bitrate for [level] at [width] x [height] and [fps], capped by [encoderMax] (0 = unknown).
     * Returns 0 for AUTO (the phone's own tuning).
     */
    fun target(level: BitrateLevel, codec: VideoCodec, width: Int, height: Int, fps: Int, encoderMax: Int): Int {
        if (level == BitrateLevel.AUTO) return 0
        val pixels = width.toDouble() * height
        // Bitrate grows slower than pixel count and frame rate (more redundancy at higher rates).
        val scale = Math.pow(pixels / REF_PIXELS, 0.85) * Math.pow(fps / REF_FPS, 0.75)
        val base = REF_1080P30 * scale
        val factor = when (level) {
            BitrateLevel.STANDARD -> if (codec == VideoCodec.HEVC) HEVC_STANDARD_FACTOR else 1.0
            BitrateLevel.HIGH -> HIGH_FACTOR
            BitrateLevel.MAX -> MAX_FACTOR
            BitrateLevel.AUTO -> 1.0
        }
        val wanted = (base * factor).roundToInt().coerceAtLeast(MIN_BITRATE)
        return if (encoderMax > 0) minOf(wanted, encoderMax) else wanted
    }

    /** "45 Mbit/s" style label. */
    fun label(bitsPerSecond: Int): String =
        if (bitsPerSecond <= 0) "Auto" else "${(bitsPerSecond / 1_000_000.0).roundToInt()} Mbit/s"

    /** Size of one minute of video and audio at these bitrates, in MB. */
    fun megabytesPerMinute(videoBitrate: Int, audioBitrate: Int): Int =
        (((videoBitrate + audioBitrate).toLong() * 60L) / 8L / 1_000_000L).toInt()

    /**
     * Turns the user's choices into what the recorder is asked for. [hlg] forces HEVC, since
     * 10-bit HLG is only written as HEVC Main10. [encoders] lists the codecs the phone reports.
     */
    fun plan(
        settings: ProVideoSettings,
        width: Int,
        height: Int,
        fps: Int,
        hlg: Boolean,
        encoders: List<EncoderSupport>,
    ): RecorderPlan {
        val notes = mutableListOf<String>()
        val hevc = encoders.firstOrNull { it.codec == VideoCodec.HEVC && it.hardware && fits(it, width, height) }
        val avc = encoders.firstOrNull { it.codec == VideoCodec.H264 && it.hardware && fits(it, width, height) }
        val codec: VideoCodec = when {
            hlg -> {
                if (settings.codec == VideoCodec.H264) notes += "HLG 10-bit is always HEVC, so H.264 isn't used"
                VideoCodec.HEVC
            }
            settings.codec == VideoCodec.HEVC && hevc == null -> {
                notes += "This phone has no hardware HEVC encoder for this size, recording H.264"
                VideoCodec.H264
            }
            settings.codec == VideoCodec.H264 && avc == null -> {
                notes += "No hardware H.264 encoder for this size, using the phone's default"
                VideoCodec.AUTO
            }
            else -> settings.codec
        }
        val mime = when (codec) {
            VideoCodec.AUTO -> null
            VideoCodec.H264 -> RecorderPlan.MIME_AVC
            // HLG already makes CameraX pick HEVC; only name it when the user asked for HEVC.
            VideoCodec.HEVC -> if (hlg && settings.codec != VideoCodec.HEVC) null else RecorderPlan.MIME_HEVC
        }
        val encoder = when (codec) {
            VideoCodec.HEVC -> hevc
            VideoCodec.H264 -> avc
            VideoCodec.AUTO -> if (hlg) hevc else avc
        }
        val effectiveCodec = if (codec == VideoCodec.AUTO && hlg) VideoCodec.HEVC else codec
        val bitrate = target(settings.bitrate, effectiveCodec, width, height, fps, encoder?.maxBitrate ?: 0)
        if (settings.bitrate != BitrateLevel.AUTO && encoder != null) {
            val uncapped = target(settings.bitrate, effectiveCodec, width, height, fps, 0)
            if (uncapped > encoder.maxBitrate) notes += "Capped at ${label(encoder.maxBitrate)}, the encoder's limit"
        }
        val norm = settings.normalized()
        return RecorderPlan(
            videoMime = mime,
            videoBitrate = bitrate,
            audioChannels = norm.audioChannels.count,
            audioBitrate = norm.audioBitrateKbps * 1000,
            notes = notes,
        )
    }

    private fun fits(e: EncoderSupport, width: Int, height: Int): Boolean {
        val long = maxOf(width, height)
        val short = minOf(width, height)
        return (e.maxWidth <= 0 || maxOf(e.maxWidth, e.maxHeight) >= long) && (e.maxHeight <= 0 || minOf(e.maxWidth, e.maxHeight) >= short)
    }

    /** Pixel size CameraX records for each quality on this phone (16:9 landscape). */
    fun sizeOf(quality: com.presetcam.domain.VideoQuality): Pair<Int, Int> = when (quality) {
        com.presetcam.domain.VideoQuality.SD -> 720 to 480
        com.presetcam.domain.VideoQuality.HD -> 1280 to 720
        com.presetcam.domain.VideoQuality.FHD -> 1920 to 1080
        com.presetcam.domain.VideoQuality.UHD -> 3840 to 2160
    }
}
