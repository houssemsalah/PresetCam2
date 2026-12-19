package com.presetcam.camera

import android.location.Location
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import com.presetcam.domain.video.EncoderSupport
import com.presetcam.domain.video.RecorderPlan
import com.presetcam.domain.video.VideoCodec
import java.io.File

/**
 * What the video recorder is asked for beyond CameraX's defaults. Part of the engine's bind key,
 * so a change rebinds the session while nothing is recording.
 */
data class RecorderSpec(
    /** Target video bitrate in bit/s; 0 = CameraX's own choice for the quality. */
    val videoBitrate: Int = 0,
    /**
     * When recording HLG, show the viewfinder as standard Rec.709 (a monitoring LUT done by the
     * camera's own tone mapper) while the file stays HLG. The engine falls back to an HLG
     * viewfinder when the camera refuses the mix.
     */
    val sdrMonitor: Boolean = false,
) {
    /** The spec without anything a camera may refuse, used as the bind fallback. */
    fun safe(): RecorderSpec = copy(sdrMonitor = false)

    companion object {
        val DEFAULT: RecorderSpec = RecorderSpec()

        fun from(plan: RecorderPlan, sdrMonitor: Boolean): RecorderSpec =
            RecorderSpec(videoBitrate = plan.videoBitrate, sdrMonitor = sdrMonitor)
    }
}

/** Reads the phone's video encoders from MediaCodecList (hardware only, H.264 and HEVC). */
object VideoEncoders {

    fun query(): List<EncoderSupport> {
        val infos = try {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        } catch (e: RuntimeException) {
            return emptyList()
        }
        val found = mutableListOf<EncoderSupport>()
        for (info in infos) {
            if (!info.isEncoder) continue
            for (type in info.supportedTypes) {
                val codec = when {
                    type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) -> VideoCodec.H264
                    type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true) -> VideoCodec.HEVC
                    else -> null
                } ?: continue
                support(info, type, codec)?.let(found::add)
            }
        }
        // Best first: hardware, then the highest bitrate.
        return found.sortedWith(compareByDescending<EncoderSupport> { it.hardware }.thenByDescending { it.maxBitrate })
    }

    private fun support(info: MediaCodecInfo, type: String, codec: VideoCodec): EncoderSupport? = try {
        val caps = info.getCapabilitiesForType(type)
        val video = caps.videoCapabilities ?: return null
        val tenBit = codec == VideoCodec.HEVC && caps.profileLevels.any {
            it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 ||
                it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10
        }
        EncoderSupport(
            codec = codec,
            maxBitrate = video.bitrateRange.upper,
            maxWidth = video.supportedWidths.upper,
            maxHeight = video.supportedHeights.upper,
            tenBit = tenBit,
            hardware = info.isHardwareAccelerated && !info.isSoftwareOnly,
        )
    } catch (e: IllegalArgumentException) {
        null
    }
}

/**
 * Pro video's part in a recording (ProVideoController). The engine calls it on the main thread:
 * [beginProTake] before starting (a non-null file means "record the video there, the pro audio
 * take runs beside it"), then [onStarted], [onAudioAmplitude] with each status update, and
 * [finishProTake] once the file is finalized.
 */
interface RecordingHook {
    /** [withAudio]: the recording has sound at all (mic allowed and the preset records audio). */
    fun beginProTake(cacheDir: File, withAudio: Boolean): File?
    fun onStarted()
    fun onAudioAmplitude(amplitude: Double)
    /** [video] is the cache file when [beginProTake] gave one, else null. */
    fun finishProTake(video: File?, displayName: String, location: Location?)
}
