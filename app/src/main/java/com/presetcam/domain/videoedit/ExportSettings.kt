package com.presetcam.domain.videoedit

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Output height of the short side, as phone editors name it. */
@Serializable
enum class ExportResolution(val shortSide: Int) {
    SD_480(480),
    HD_720(720),
    FHD_1080(1080),
    QHD_1440(1440),
    UHD_2160(2160),
}

@Serializable
enum class VideoCodec(val mimeType: String) {
    H264("video/avc"),
    HEVC("video/hevc"),
}

/** What to do with HLG or PQ clips. */
@Serializable
enum class HdrMode {
    /** Keep HDR when every source is HDR and the codec is HEVC; otherwise tone-map to SDR. */
    AUTO,
    KEEP_HDR,
    TONE_MAP_TO_SDR,
}

/** Choices on the export sheet. */
@Serializable
data class ExportSettings(
    val resolution: ExportResolution = ExportResolution.FHD_1080,
    val frameRate: Int = 30,
    val codec: VideoCodec = VideoCodec.HEVC,
    /** Null picks a bitrate from the size, frame rate and codec ([ExportMath.autoBitrate]). */
    val videoBitrate: Int? = null,
    val audioBitrate: Int = 192_000,
    val audioSampleRate: Int = 48_000,
    val hdrMode: HdrMode = HdrMode.AUTO,
) {
    init {
        require(frameRate in SUPPORTED_FRAME_RATES) { "frame rate $frameRate is not offered" }
    }

    companion object {
        val SUPPORTED_FRAME_RATES: Set<Int> = setOf(24, 25, 30, 50, 60)
    }
}

/** Pixel size of the finished video. Both sides are even, as encoders require. */
data class OutputSize(val width: Int, val height: Int) {
    val pixels: Long get() = width.toLong() * height
}

object ExportMath {
    /**
     * Bits per pixel per frame for a clean phone export. HEVC needs about 60% of H.264 for the
     * same look. 1080p30 comes to about 12 Mbit/s in H.264 and 7.5 Mbit/s in HEVC, near what
     * phone gallery editors use.
     */
    private const val H264_BITS_PER_PIXEL = 0.19
    private const val HEVC_BITS_PER_PIXEL = 0.12

    fun autoBitrate(size: OutputSize, frameRate: Int, codec: VideoCodec): Int {
        val bpp = if (codec == VideoCodec.HEVC) HEVC_BITS_PER_PIXEL else H264_BITS_PER_PIXEL
        return (size.pixels * frameRate * bpp).roundToLong().coerceIn(1_000_000L, 120_000_000L).toInt()
    }

    /**
     * Size of the finished video. ORIGINAL takes the shape of the first clip, as shown (after its
     * rotation); a timeline with no clips with a known size falls back to 16:9.
     */
    fun outputSize(timeline: Timeline, resolution: ExportResolution): OutputSize {
        val (wr, hr) = when (timeline.canvas) {
            CanvasAspect.ORIGINAL -> {
                val first = timeline.clips.firstNotNullOfOrNull { c ->
                    timeline.source(c.sourceId)?.takeIf { it.displayWidth > 0 && it.displayHeight > 0 }
                }
                if (first == null) 16 to 9 else first.displayWidth to first.displayHeight
            }
            else -> timeline.canvas.widthRatio to timeline.canvas.heightRatio
        }
        val short = resolution.shortSide
        return if (wr >= hr) {
            OutputSize(even(short * wr.toDouble() / hr), short)
        } else {
            OutputSize(short, even(short * hr.toDouble() / wr))
        }
    }

    /** Expected file size in bytes (video and audio streams plus about 1% for the container). */
    fun estimatedBytes(durationUs: Long, videoBitrate: Int, audioBitrate: Int): Long {
        val seconds = durationUs.toDouble() / Us.PER_SECOND
        return ((videoBitrate.toLong() + audioBitrate) * seconds / 8 * 1.01).roundToLong()
    }

    private fun even(v: Double): Int {
        val r = v.roundToInt()
        return if (r % 2 == 0) r else r + 1
    }
}
