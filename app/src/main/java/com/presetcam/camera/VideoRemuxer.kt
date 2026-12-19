package com.presetcam.camera

import android.content.ContentResolver
import android.content.ContentValues
import android.location.Location
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.provider.MediaStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.video.AvSync
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Mixes a pro audio take into the video CameraX recorded: the video track is copied untouched
 * and the camera's own audio track is replaced by the take, lined up by cross-correlating the
 * take with the camera's audio (falling back to the two clocks, plus the user's manual offset).
 * The result goes to Movies/PresetCam like any other video.
 */
class VideoRemuxer(private val resolver: ContentResolver, private val diagnostics: DiagnosticsLog) {

    /** What happened, for the log and the user. */
    data class Result(val uri: Uri?, val offsetMs: Long, val synced: Boolean, val note: String)

    fun mix(
        video: File,
        take: ProAudioTake,
        videoStartBootNanos: Long,
        manualOffsetMs: Int,
        displayName: String,
        location: Location?,
    ): Result {
        val clockUs = AvSync.clockOffsetUs(videoStartBootNanos, take.startBootNanos, manualOffsetMs)
        val reference = try {
            cameraEnvelope(video)
        } catch (e: IOException) {
            null
        } catch (e: IllegalStateException) {
            null
        }
        val match = reference?.let { AvSync.match(it, take.envelope) }
        val offsetUs = AvSync.chooseOffsetUs(clockUs, match, manualOffsetMs)
        val synced = match?.reliable == true && offsetUs != clockUs
        diagnostics.event(
            TAG,
            "Mixing pro audio: clock ${clockUs / 1000} ms, match ${match?.lagMs ?: "-"} ms (score ${match?.score ?: "-"}), using ${offsetUs / 1000} ms",
        )
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/PresetCam")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return Result(null, 0, false, "Could not create the video file")
        return try {
            resolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                write(MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4), video, take.file, offsetUs, location)
            } ?: throw IOException("No file descriptor")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            Result(uri, offsetUs / 1000, synced, if (synced) "Audio lined up by sound" else "Audio lined up by clock")
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            diagnostics.error(TAG, "Mixing pro audio failed", e)
            Result(null, 0, false, "Mixing failed: ${e.message}")
        } catch (e: IllegalStateException) {
            resolver.delete(uri, null, null)
            diagnostics.error(TAG, "Mixing pro audio failed", e)
            Result(null, 0, false, "Mixing failed: ${e.message}")
        } catch (e: IllegalArgumentException) {
            resolver.delete(uri, null, null)
            diagnostics.error(TAG, "Mixing pro audio failed", e)
            Result(null, 0, false, "Mixing failed: ${e.message}")
        }
    }

    /** Copies [video] into MediaStore as it is (the camera's own audio), when mixing failed. */
    fun keepAsIs(video: File, displayName: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/PresetCam")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out -> video.inputStream().use { it.copyTo(out) } } ?: throw IOException("No stream")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            uri
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            diagnostics.error(TAG, "Saving the recording failed", e)
            null
        }
    }

    private fun write(muxer: MediaMuxer, video: File, audio: File, offsetUs: Long, location: Location?) {
        val videoIn = MediaExtractor().apply { setDataSource(video.absolutePath) }
        val audioIn = MediaExtractor().apply { setDataSource(audio.absolutePath) }
        try {
            val videoTrack = (0 until videoIn.trackCount).firstOrNull { mime(videoIn, it).startsWith("video/") }
                ?: throw IOException("No video track")
            val audioTrack = (0 until audioIn.trackCount).firstOrNull { mime(audioIn, it).startsWith("audio/") }
                ?: throw IOException("No audio track in the take")
            val videoFormat = videoIn.getTrackFormat(videoTrack)
            val audioFormat = audioIn.getTrackFormat(audioTrack)
            if (videoFormat.containsKey(MediaFormat.KEY_ROTATION)) muxer.setOrientationHint(videoFormat.getInteger(MediaFormat.KEY_ROTATION))
            location?.let { muxer.setLocation(it.latitude.toFloat(), it.longitude.toFloat()) }
            val outVideo = muxer.addTrack(videoFormat)
            val outAudio = muxer.addTrack(audioFormat)
            muxer.start()
            videoIn.selectTrack(videoTrack)
            audioIn.selectTrack(audioTrack)
            val buffer = ByteBuffer.allocateDirect(maxOf(size(videoFormat), size(audioFormat), MIN_BUFFER))
            val info = MediaCodec.BufferInfo()
            var videoEndUs = 0L
            while (true) {
                val n = videoIn.readSampleData(buffer, 0)
                if (n < 0) break
                info.set(0, n, videoIn.sampleTime, toCodecFlags(videoIn.sampleFlags))
                videoEndUs = maxOf(videoEndUs, videoIn.sampleTime)
                muxer.writeSampleData(outVideo, buffer, info)
                videoIn.advance()
            }
            // Audio time t in the take is video time t + offset: drop what came before the video
            // started, and stop at the video's end.
            while (true) {
                val n = audioIn.readSampleData(buffer, 0)
                if (n < 0) break
                val pts = audioIn.sampleTime + offsetUs
                if (pts > videoEndUs + END_SLACK_US) break
                if (pts >= 0) {
                    info.set(0, n, pts, toCodecFlags(audioIn.sampleFlags))
                    muxer.writeSampleData(outAudio, buffer, info)
                }
                audioIn.advance()
            }
            muxer.stop()
        } finally {
            muxer.release()
            videoIn.release()
            audioIn.release()
        }
    }

    /** 1 kHz envelope of the first seconds of the camera's own audio track, decoded to PCM. */
    private fun cameraEnvelope(video: File): FloatArray? {
        val extractor = MediaExtractor().apply { setDataSource(video.absolutePath) }
        try {
            val track = (0 until extractor.trackCount).firstOrNull { mime(extractor, it).startsWith("audio/") } ?: return null
            val format = extractor.getTrackFormat(track)
            val rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            extractor.selectTrack(track)
            val decoder = MediaCodec.createDecoderByType(mime(extractor, track))
            val parts = ArrayList<FloatArray>()
            var frames = 0L
            try {
                decoder.configure(format, null, null, 0)
                decoder.start()
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var pcm = ShortArray(0)
                while (frames < ENVELOPE_SECONDS * rate) {
                    if (!inputDone) {
                        val index = decoder.dequeueInputBuffer(TIMEOUT_US)
                        if (index >= 0) {
                            val input = decoder.getInputBuffer(index) ?: continue
                            val n = extractor.readSampleData(input, 0)
                            if (n < 0) {
                                decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(index, 0, n, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val out = decoder.dequeueOutputBuffer(info, TIMEOUT_US)
                    if (out >= 0) {
                        val data = decoder.getOutputBuffer(out)
                        if (data != null && info.size > 0) {
                            data.position(info.offset)
                            data.limit(info.offset + info.size)
                            val shorts = data.order(ByteOrder.nativeOrder()).asShortBuffer()
                            val count = shorts.remaining()
                            if (pcm.size < count) pcm = ShortArray(count)
                            shorts.get(pcm, 0, count)
                            parts += AvSync.envelope(pcm, count, channels, rate)
                            frames += count / channels
                        }
                        decoder.releaseOutputBuffer(out, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    } else if (inputDone && out == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        break
                    }
                }
            } finally {
                try {
                    decoder.stop()
                } catch (e: IllegalStateException) {
                    // Never started.
                }
                decoder.release()
            }
            val envelope = FloatArray(parts.sumOf { it.size })
            var at = 0
            for (part in parts) {
                part.copyInto(envelope, at)
                at += part.size
            }
            return envelope
        } finally {
            extractor.release()
        }
    }

    private fun mime(extractor: MediaExtractor, track: Int): String =
        extractor.getTrackFormat(track).getString(MediaFormat.KEY_MIME).orEmpty()

    private fun size(format: MediaFormat): Int =
        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0

    @Suppress("DEPRECATION")
    private fun toCodecFlags(extractorFlags: Int): Int {
        var flags = 0
        if (extractorFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        return flags
    }

    private companion object {
        const val TAG = "VideoRemuxer"
        const val MIN_BUFFER = 8 * 1024 * 1024
        const val END_SLACK_US = 50_000L
        const val ENVELOPE_SECONDS = 25L
        const val TIMEOUT_US = 10_000L
    }
}
