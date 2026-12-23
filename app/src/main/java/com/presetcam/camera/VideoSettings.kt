package com.presetcam.camera

import android.location.Location
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import com.presetcam.domain.extras.DualLayout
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
    /** Video MIME type (video/avc or video/hevc), or null for CameraX's choice (H.264 for SDR, HEVC for HLG). */
    val videoMime: String? = null,
    /**
     * When recording HLG, show the viewfinder as standard Rec.709 (a monitoring LUT done by the
     * camera's own tone mapper) while the file stays HLG. The engine falls back to an HLG
     * viewfinder when the camera refuses the mix.
     */
    val sdrMonitor: Boolean = false,
    /** Camera extras for the recording: time-lapse, dual cameras, selfie stabilisation, auto frame rate, photos. */
    val extras: VideoExtrasSpec = VideoExtrasSpec(),
) {
    /** The spec without anything a camera may refuse, used as the bind fallback. */
    fun safe(): RecorderSpec = copy(sdrMonitor = false, videoMime = null, extras = extras.safe())

    companion object {
        val DEFAULT: RecorderSpec = RecorderSpec()

        fun from(plan: RecorderPlan, sdrMonitor: Boolean): RecorderSpec =
            RecorderSpec(videoBitrate = plan.videoBitrate, videoMime = plan.videoMime, sdrMonitor = sdrMonitor)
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

/**
 * The camera extras that change how the video session is built (CameraExtrasController sets them).
 * Part of [RecorderSpec], so of the bind key: a change rebinds a video session that isn't recording.
 */
data class VideoExtrasSpec(
    /** Record for a time-lapse: no sound, a lower capture rate, sped up after it stops. */
    val timeLapse: Boolean = false,
    /** Back and front cameras composed into one video; null for a normal recording. */
    val dual: DualSpec? = null,
    /** Turn on video stabilisation for the front camera when the camera offers it. */
    val steadySelfie: Boolean = false,
    /**
     * Let auto exposure halve the frame rate in low light (30 -> 15, 60 -> 30), as the stock
     * cameras' Auto FPS does: brighter, cleaner video in the dark, full rate in good light.
     */
    val autoFrameRate: Boolean = false,
    /** Keep the recording level when the phone tilts (GPU turn and crop, back camera only). */
    val horizonLock: Boolean = false,
    /** Add a photo stream beside the recording, for photos while recording. */
    val snapshots: Boolean = false,
) {
    /** Without the parts a camera may refuse, for the bind fallback. */
    fun safe(): VideoExtrasSpec = copy(dual = null, snapshots = false, steadySelfie = false)
}

data class DualSpec(val layout: DualLayout, val frontMain: Boolean)

/**
 * The camera extras' part in a recording (CameraExtrasController), called on the main thread.
 * [finishTimeLapse] gets the full-speed cache file once it is finalized and turns it into the
 * time-lapse in the gallery.
 */
interface VideoExtrasHook {
    fun finishTimeLapse(video: File, displayName: String, location: Location?)
}
