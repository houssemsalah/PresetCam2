package com.presetcam.camera

import android.content.ContentResolver
import android.content.ContentValues
import android.location.Location
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.provider.MediaStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.extras.TimeLapsePlan
import com.presetcam.domain.extras.TimeLapseSampler
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt

/**
 * Turns a full-speed recording into a time-lapse: the decoder renders only the frames the
 * [TimeLapseSampler] keeps straight into the encoder's input surface, with their new timestamps,
 * so the result plays at 30 fps and the picture is decoded and encoded once, at full size. The
 * speed is the user's, or picked from the length (TimeLapsePlan.speedFor). Saved to
 * Movies/PresetCam like any other video.
 */
class TimeLapseWriter(private val resolver: ContentResolver, private val diagnostics: DiagnosticsLog) {

    data class Result(val uri: Uri?, val speed: Int, val seconds: Double, val note: String)

    fun write(source: File, chosenSpeed: Int, displayName: String, location: Location?): Result {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(source.absolutePath)
        } catch (e: IOException) {
            extractor.release()
            diagnostics.error(TAG, "Time-lapse source unreadable", e)
            return Result(null, 0, 0.0, "The recording could not be read")
        }
        val track = (0 until extractor.trackCount).firstOrNull { index ->
            extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        }
        if (track == null) {
            extractor.release()
            return Result(null, 0, 0.0, "The recording has no video")
        }
        extractor.selectTrack(track)
        val input = extractor.getTrackFormat(track)
        val mime = input.getString(MediaFormat.KEY_MIME) ?: MediaFormat.MIMETYPE_VIDEO_AVC
        val width = input.getInteger(MediaFormat.KEY_WIDTH)
        val height = input.getInteger(MediaFormat.KEY_HEIGHT)
        val rotation = if (input.containsKey(MediaFormat.KEY_ROTATION)) input.getInteger(MediaFormat.KEY_ROTATION) else 0
        val durationUs = if (input.containsKey(MediaFormat.KEY_DURATION)) input.getLong(MediaFormat.KEY_DURATION) else 0L
        val recordedSeconds = durationUs / MICROS_PER_SECOND
        val speed = TimeLapsePlan.speedFor(recordedSeconds, chosenSpeed)

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/PresetCam")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            extractor.release()
            return Result(null, speed, 0.0, "Could not create the video file")
        }
        return try {
            val kept = resolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                val muxer = MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                muxer.setOrientationHint(rotation)
                location?.let { muxer.setLocation(it.latitude.toFloat(), it.longitude.toFloat()) }
                try {
                    transcode(extractor, input, mime, width, height, speed, muxer)
                } finally {
                    try {
                        muxer.release()
                    } catch (e: IllegalStateException) {
                        diagnostics.warn(TAG, "Muxer release: ${e.message.orEmpty()}")
                    }
                }
            } ?: throw IOException("No file descriptor")
            if (kept < MIN_FRAMES) {
                resolver.delete(uri, null, null)
                Result(null, speed, 0.0, "The time-lapse was too short to save; record a little longer")
            } else {
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                val seconds = kept / TimeLapsePlan.OUTPUT_FPS.toDouble()
                diagnostics.event(TAG, "Time-lapse saved $uri: ${width}x$height, ${speed}x, $kept frames from ${String.format(java.util.Locale.US, "%.1f", recordedSeconds)} s")
                Result(uri, speed, seconds, "Time-lapse saved at ${speed}x (${formatSeconds(seconds)})")
            }
        } catch (e: IOException) {
            fail(uri, e)
        } catch (e: IllegalStateException) {
            fail(uri, e)
        } catch (e: IllegalArgumentException) {
            fail(uri, e)
        } finally {
            extractor.release()
        }
    }

    private fun fail(uri: Uri, e: Exception): Result {
        resolver.delete(uri, null, null)
        diagnostics.error(TAG, "Time-lapse failed", e)
        return Result(null, 0, 0.0, "The time-lapse could not be made: ${e.message.orEmpty()}")
    }

    /** Decodes [extractor]'s selected track and encodes the kept frames to [muxer]; returns the frames written. */
    private fun transcode(
        extractor: MediaExtractor,
        input: MediaFormat,
        mime: String,
        width: Int,
        height: Int,
        speed: Int,
        muxer: MediaMuxer,
    ): Long {
        val output = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateFor(width, height))
            setInteger(MediaFormat.KEY_FRAME_RATE, TimeLapsePlan.OUTPUT_FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var decoder: MediaCodec? = null
        try {
            encoder.configure(output, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = encoder.createInputSurface()
            encoder.start()
            val dec = MediaCodec.createDecoderByType(mime)
            decoder = dec
            dec.configure(input, surface, null, 0)
            dec.start()

            val sampler = TimeLapseSampler(speed)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var decodeDone = false
            var encodeDone = false
            var track = -1
            var written = 0L
            while (!encodeDone) {
                if (!inputDone) {
                    val index = dec.dequeueInputBuffer(TIMEOUT_US)
                    if (index >= 0) {
                        val buffer = dec.getInputBuffer(index) ?: throw IllegalStateException("No decoder input buffer")
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            dec.queueInputBuffer(index, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            dec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                if (!decodeDone) {
                    val index = dec.dequeueOutputBuffer(info, TIMEOUT_US)
                    if (index >= 0) {
                        val end = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        val outUs = if (info.size > 0) sampler.offer(info.presentationTimeUs) else null
                        if (outUs != null) {
                            dec.releaseOutputBuffer(index, outUs * NANOS_PER_MICRO)
                        } else {
                            dec.releaseOutputBuffer(index, false)
                        }
                        if (end) {
                            encoder.signalEndOfInputStream()
                            decodeDone = true
                        }
                    }
                }
                var out = encoder.dequeueOutputBuffer(info, if (decodeDone) TIMEOUT_US else 0L)
                while (out != MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        track = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                    } else if (out >= 0) {
                        val buffer = encoder.getOutputBuffer(out) ?: throw IllegalStateException("No encoder output buffer")
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                        if (info.size > 0 && track >= 0) {
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            muxer.writeSampleData(track, buffer, info)
                            written++
                        }
                        encoder.releaseOutputBuffer(out, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            encodeDone = true
                            break
                        }
                    }
                    out = encoder.dequeueOutputBuffer(info, 0L)
                }
            }
            if (track >= 0) muxer.stop()
            surface.release()
            return written
        } finally {
            decoder?.let {
                try {
                    it.stop()
                } catch (e: IllegalStateException) {
                    diagnostics.warn(TAG, "Decoder stop: ${e.message.orEmpty()}")
                }
                it.release()
            }
            try {
                encoder.stop()
            } catch (e: IllegalStateException) {
                diagnostics.warn(TAG, "Encoder stop: ${e.message.orEmpty()}")
            }
            encoder.release()
        }
    }

    companion object {
        private const val TAG = "TimeLapse"
        private const val TIMEOUT_US = 10_000L
        private const val NANOS_PER_MICRO = 1_000L
        private const val MICROS_PER_SECOND = 1_000_000.0
        private const val MIN_FRAMES = 3L
        /** Every output frame is new, so time-lapses need more bits per pixel than live video. */
        private const val BITS_PER_PIXEL = 0.2
        private const val MIN_BITRATE = 8_000_000
        private const val MAX_BITRATE = 60_000_000

        fun bitrateFor(width: Int, height: Int): Int =
            (width.toDouble() * height * TimeLapsePlan.OUTPUT_FPS * BITS_PER_PIXEL).roundToInt().coerceIn(MIN_BITRATE, MAX_BITRATE)

        fun formatSeconds(seconds: Double): String {
            val total = seconds.roundToInt().coerceAtLeast(1)
            return if (total < 60) "$total s" else "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
        }
    }
}
