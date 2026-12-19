package com.presetcam.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.os.Build
import android.os.Process
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.video.AudioLevel
import com.presetcam.domain.video.AudioMeter
import com.presetcam.domain.video.AudioProcessor
import com.presetcam.domain.video.VoiceIsolator
import com.presetcam.domain.video.WindFilter
import com.presetcam.domain.video.AvSync
import com.presetcam.domain.video.MicChoice
import com.presetcam.domain.video.MicProcessing
import java.io.File
import java.io.IOException
import java.nio.ByteOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How the pro audio path records. Equal configs keep the running input; a change restarts it. */
data class ProAudioConfig(
    val channels: Int,
    val gainDb: Float,
    val lowCut: Boolean,
    val limiter: Boolean,
    val microphone: MicChoice,
    val processing: MicProcessing,
    val aacBitrate: Int,
    /** Wind noise reduction after the gain stage. */
    val windFilter: Boolean = false,
    /** Voice isolation (steady background lowered); adds [VoiceIsolator.LATENCY_FRAMES] of delay, taken off the take's start time. */
    val voiceIsolation: Boolean = false,
)

/** One finished pro audio take, ready to be mixed into the video (see [VideoRemuxer]). */
class ProAudioTake(
    /** AAC in an .m4a container, timestamps from 0 at [startBootNanos]. */
    val file: File,
    /** When the take's first sample was captured, SystemClock.elapsedRealtimeNanos() time base. */
    val startBootNanos: Long,
    /** 1 kHz RMS envelope of the first seconds (before gain), for lining up with the camera's audio. */
    val envelope: FloatArray,
    /** Which input really recorded ("USB-C mic", "Phone mic"...). */
    val inputLabel: String,
)

/** Inputs the phone reports now, for the microphone picker. */
object MicDevices {

    fun available(context: Context): Set<MicChoice> {
        val audio = context.getSystemService(AudioManager::class.java) ?: return setOf(MicChoice.AUTO, MicChoice.PHONE)
        val found = mutableSetOf(MicChoice.AUTO, MicChoice.PHONE)
        audio.getDevices(AudioManager.GET_DEVICES_INPUTS).forEach { device -> choiceOf(device)?.let(found::add) }
        return found
    }

    fun choiceOf(device: AudioDeviceInfo): MicChoice? = when (device.type) {
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> MicChoice.PHONE
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> MicChoice.USB
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> MicChoice.WIRED
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> MicChoice.BLUETOOTH
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && device.type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
            MicChoice.BLUETOOTH
        } else {
            null
        }
    }

    /** The input for [choice]; AUTO prefers USB, then wired, then Bluetooth, then the phone. */
    fun pick(context: Context, choice: MicChoice): AudioDeviceInfo? {
        val audio = context.getSystemService(AudioManager::class.java) ?: return null
        val inputs = audio.getDevices(AudioManager.GET_DEVICES_INPUTS).toList()
        val order = when (choice) {
            MicChoice.AUTO -> listOf(MicChoice.USB, MicChoice.WIRED, MicChoice.BLUETOOTH)
            MicChoice.PHONE -> return null
            else -> listOf(choice)
        }
        for (wanted in order) inputs.firstOrNull { choiceOf(it) == wanted }?.let { return it }
        return null
    }

    fun label(device: AudioDeviceInfo?): String = when (device?.let(::choiceOf)) {
        MicChoice.USB -> "USB-C mic"
        MicChoice.WIRED -> "Wired mic"
        MicChoice.BLUETOOTH -> "Bluetooth mic"
        else -> "Phone mic"
    }
}

/**
 * The pro audio path: its own AudioRecord (any input the phone reports, with or without the
 * phone's processing), gain, 80 Hz low cut and soft limiter, live meters, and AAC encoding to a
 * side file while a video records. CameraX has no gain or input choice, so the video is recorded
 * as usual and the take is mixed in after it stops.
 */
class ProAudioRecorder(private val context: Context, private val diagnostics: DiagnosticsLog) {

    private val _levels = MutableStateFlow<AudioLevel?>(null)
    /** Live meter readings about 20 times a second while the input runs; null when it doesn't. */
    val levels: StateFlow<AudioLevel?> = _levels.asStateFlow()

    private val _input = MutableStateFlow<String?>(null)
    /** Which input is live, e.g. "USB-C mic"; null when stopped. */
    val input: StateFlow<String?> = _input.asStateFlow()

    private val lock = Object()
    private var worker: Thread? = null
    @Volatile private var running = false
    private var config: ProAudioConfig? = null

    // Set by beginTake / read by the audio thread, under [lock].
    private var pendingTake: File? = null
    private var takeResult: ProAudioTake? = null
    private var stopTake = false
    private var bluetoothRouted = false

    /** Starts (or restarts with a new [config]) the input. Returns false when the mic can't open. */
    fun start(config: ProAudioConfig): Boolean {
        synchronized(lock) {
            if (running && this.config == config) return true
            if (pendingTake != null || encoderActive) return running // never restart mid-take
        }
        stop()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return false
        val record = open(config) ?: return false
        synchronized(lock) {
            this.config = config
            running = true
        }
        worker = Thread({ loop(record, config) }, "PresetCamProAudio").also { it.start() }
        return true
    }

    fun stop() {
        val thread = synchronized(lock) {
            running = false
            worker.also { worker = null }
        }
        thread?.join(JOIN_TIMEOUT_MS)
        synchronized(lock) { config = null }
        _levels.value = null
        _input.value = null
    }

    /** Starts writing the processed input to [file] (an .m4a). The input must be running. */
    fun beginTake(file: File): Boolean = synchronized(lock) {
        if (!running || pendingTake != null || encoderActive) return false
        takeResult = null
        stopTake = false
        pendingTake = file
        true
    }

    /** Finishes the take and returns it, or null when nothing was written. Blocks briefly. */
    fun endTake(): ProAudioTake? {
        synchronized(lock) {
            if (pendingTake == null && !encoderActive) return takeResult.also { takeResult = null }
            stopTake = true
        }
        val deadline = SystemClock.elapsedRealtime() + END_TAKE_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            synchronized(lock) {
                if (!encoderActive && pendingTake == null) return takeResult.also { takeResult = null }
            }
            Thread.sleep(POLL_MS)
        }
        diagnostics.warn(TAG, "Pro audio take did not finish in time")
        return null
    }

    @Volatile private var encoderActive = false

    @SuppressLint("MissingPermission") // Checked in start().
    private fun open(config: ProAudioConfig): AudioRecord? {
        val channelMask = if (config.channels == 1) AudioFormat.CHANNEL_IN_MONO else AudioFormat.CHANNEL_IN_STEREO
        val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, channelMask, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return null
        val device = MicDevices.pick(context, config.microphone)
        routeBluetooth(device)
        val sources = buildList {
            if (config.processing == MicProcessing.NATURAL && device == null && unprocessedSupported()) add(MediaRecorder.AudioSource.UNPROCESSED)
            if (config.processing == MicProcessing.PHONE) add(MediaRecorder.AudioSource.CAMCORDER)
            add(MediaRecorder.AudioSource.MIC)
        }
        for (source in sources) {
            val record = try {
                AudioRecord.Builder()
                    .setAudioSource(source)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(channelMask)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build(),
                    )
                    .setBufferSizeInBytes(maxOf(minBuffer * 2, SAMPLE_RATE * config.channels * 2 / 5))
                    .build()
            } catch (e: UnsupportedOperationException) {
                null
            } catch (e: IllegalArgumentException) {
                null
            }
            if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
                record?.release()
                continue
            }
            if (device != null && !record.setPreferredDevice(device)) diagnostics.warn(TAG, "Could not route to ${MicDevices.label(device)}")
            try {
                record.startRecording()
            } catch (e: IllegalStateException) {
                record.release()
                continue
            }
            val routed = record.routedDevice ?: device
            _input.value = MicDevices.label(routed)
            diagnostics.event(TAG, "Pro audio input ${MicDevices.label(routed)} source=$source ch=${config.channels}")
            return record
        }
        unrouteBluetooth()
        diagnostics.warn(TAG, "Pro audio input could not open")
        return null
    }

    private fun unprocessedSupported(): Boolean =
        context.getSystemService(AudioManager::class.java)?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"

    /** A Bluetooth mic only records once the phone routes communication audio to it (SCO). */
    @Suppress("DEPRECATION")
    private fun routeBluetooth(device: AudioDeviceInfo?) {
        if (device == null || MicDevices.choiceOf(device) != MicChoice.BLUETOOTH) return
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        bluetoothRouted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val target = audio.availableCommunicationDevices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
            target != null && audio.setCommunicationDevice(target)
        } else {
            audio.startBluetoothSco()
            audio.isBluetoothScoOn = true
            true
        }
    }

    @Suppress("DEPRECATION")
    private fun unrouteBluetooth() {
        if (!bluetoothRouted) return
        bluetoothRouted = false
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audio.clearCommunicationDevice()
        } else {
            audio.isBluetoothScoOn = false
            audio.stopBluetoothSco()
        }
    }

    private fun loop(record: AudioRecord, config: ProAudioConfig) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val channels = config.channels
        val processor = AudioProcessor(channels, SAMPLE_RATE, config.gainDb, config.lowCut, config.limiter)
        val wind = if (config.windFilter) WindFilter(channels, SAMPLE_RATE) else null
        val voice = if (config.voiceIsolation) VoiceIsolator(channels, SAMPLE_RATE) else null
        // The raw copy (used to line the take up with the camera's audio) is delayed by as much as the voice path.
        val rawDelay = if (voice != null) SampleDelay(VoiceIsolator.LATENCY_FRAMES * channels) else null
        val meter = AudioMeter(channels, SAMPLE_RATE)
        val buffer = ShortArray(SAMPLE_RATE / READS_PER_SECOND * channels)
        val raw = ShortArray(buffer.size)
        var framesRead = 0L
        var lastMeterNanos = 0L
        var take: TakeWriter? = null
        val timestamp = AudioTimestamp()
        try {
            while (running) {
                val count = record.read(buffer, 0, buffer.size)
                if (count <= 0) {
                    if (count < 0) {
                        diagnostics.warn(TAG, "Pro audio read failed ($count)")
                        break
                    }
                    continue
                }
                System.arraycopy(buffer, 0, raw, 0, count)
                rawDelay?.process(raw, count)
                processor.process(buffer, count)
                wind?.process(buffer, count)
                voice?.process(buffer, count)
                meter.feed(buffer, count)
                val now = SystemClock.elapsedRealtimeNanos()
                if (now - lastMeterNanos >= METER_INTERVAL_NANOS) {
                    _levels.value = meter.snapshot(now)
                    lastMeterNanos = now
                }

                // Start or stop a take between reads, so it begins on a whole buffer.
                val (file, stopping) = synchronized(lock) { pendingTake to stopTake }
                if (take == null && file != null && !stopping) {
                    take = TakeWriter.open(file, channels, config.aacBitrate, diagnostics)
                    if (take == null) {
                        synchronized(lock) { pendingTake = null }
                    } else {
                        encoderActive = true
                        take.startBootNanos = startOf(record, timestamp, framesRead, now, count / channels) -
                            if (voice != null) VoiceIsolator.LATENCY_FRAMES * NANOS_PER_SECOND / SAMPLE_RATE else 0L
                        take.inputLabel = _input.value ?: "Phone mic"
                    }
                }
                take?.let { writer ->
                    writer.envelope(raw, count, channels)
                    writer.write(buffer, count)
                }
                framesRead += count / channels
                if (take != null && stopping) {
                    val finished = take.finish()
                    take = null
                    synchronized(lock) {
                        takeResult = finished
                        pendingTake = null
                        stopTake = false
                        encoderActive = false
                    }
                } else if (take == null && stopping) {
                    synchronized(lock) {
                        pendingTake = null
                        stopTake = false
                    }
                }
            }
        } finally {
            take?.let { writer ->
                val finished = writer.finish()
                synchronized(lock) {
                    takeResult = finished
                    pendingTake = null
                    stopTake = false
                }
            }
            encoderActive = false
            try {
                record.stop()
            } catch (e: IllegalStateException) {
                // Already stopped.
            }
            record.release()
            unrouteBluetooth()
            _levels.value = null
            _input.value = null
        }
    }

    /**
     * Capture time of the buffer just read: from the input's own timestamp (boot time base) when
     * the phone gives one, else from the read's arrival time minus the buffer length.
     */
    private fun startOf(record: AudioRecord, ts: AudioTimestamp, framesBefore: Long, now: Long, framesInBuffer: Int): Long {
        val ok = try {
            record.getTimestamp(ts, AudioTimestamp.TIMEBASE_BOOTTIME) == AudioRecord.SUCCESS
        } catch (e: IllegalStateException) {
            false
        }
        return if (ok && ts.framePosition > 0) {
            ts.nanoTime - (ts.framePosition - framesBefore) * NANOS_PER_SECOND / SAMPLE_RATE
        } else {
            now - framesInBuffer * NANOS_PER_SECOND / SAMPLE_RATE
        }
    }

    /** AAC encoder and muxer for one take, driven synchronously from the audio thread. */
    private class TakeWriter private constructor(
        private val file: File,
        private val codec: MediaCodec,
        private val muxer: MediaMuxer,
        private val channels: Int,
        private val diagnostics: DiagnosticsLog,
    ) {
        var startBootNanos: Long = 0L
        var inputLabel: String = "Phone mic"
        private var framesQueued = 0L
        private var track = -1
        private var muxing = false
        private var samplesWritten = 0
        private val info = MediaCodec.BufferInfo()
        private val envelopeParts = ArrayList<FloatArray>()
        private var envelopeFrames = 0L
        private var failed = false

        fun envelope(raw: ShortArray, count: Int, channels: Int) {
            if (envelopeFrames >= ENVELOPE_SECONDS * SAMPLE_RATE) return
            envelopeParts += AvSync.envelope(raw, count, channels, SAMPLE_RATE)
            envelopeFrames += count / channels
        }

        fun write(samples: ShortArray, count: Int) {
            if (failed) return
            try {
                var offset = 0
                while (offset < count) {
                    val index = codec.dequeueInputBuffer(DEQUEUE_TIMEOUT_US)
                    if (index < 0) {
                        drain(false)
                        continue
                    }
                    val input = codec.getInputBuffer(index) ?: continue
                    input.clear()
                    input.order(ByteOrder.nativeOrder())
                    val room = input.capacity() / 2 / channels * channels
                    val n = minOf(room, count - offset)
                    for (i in 0 until n) input.putShort(samples[offset + i])
                    val ptsUs = framesQueued * MICROS_PER_SECOND / SAMPLE_RATE
                    codec.queueInputBuffer(index, 0, n * 2, ptsUs, 0)
                    framesQueued += n / channels
                    offset += n
                    drain(false)
                }
            } catch (e: IllegalStateException) {
                failed = true
                diagnostics.error(TAG, "Pro audio encoder failed", e)
            }
        }

        private fun drain(endOfStream: Boolean) {
            while (true) {
                val index = codec.dequeueOutputBuffer(info, if (endOfStream) DEQUEUE_TIMEOUT_US else 0L)
                when {
                    index == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) return
                    index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxing) {
                            track = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxing = true
                        }
                    }
                    index >= 0 -> {
                        val out = codec.getOutputBuffer(index)
                        val config = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                        if (out != null && muxing && !config && info.size > 0) {
                            out.position(info.offset)
                            out.limit(info.offset + info.size)
                            muxer.writeSampleData(track, out, info)
                            samplesWritten++
                        }
                        codec.releaseOutputBuffer(index, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                    }
                }
            }
        }

        fun finish(): ProAudioTake? {
            var ok = !failed
            try {
                if (!failed) {
                    val index = codec.dequeueInputBuffer(END_TIMEOUT_US)
                    if (index >= 0) {
                        val ptsUs = framesQueued * MICROS_PER_SECOND / SAMPLE_RATE
                        codec.queueInputBuffer(index, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        drain(true)
                    }
                }
            } catch (e: IllegalStateException) {
                ok = false
                diagnostics.error(TAG, "Pro audio encoder failed at the end", e)
            }
            try {
                codec.stop()
            } catch (e: IllegalStateException) {
                ok = false
            }
            codec.release()
            try {
                if (muxing) muxer.stop()
            } catch (e: IllegalStateException) {
                ok = false
            }
            muxer.release()
            if (!ok || samplesWritten == 0) {
                file.delete()
                return null
            }
            val total = envelopeParts.sumOf { it.size }
            val envelope = FloatArray(total)
            var at = 0
            for (part in envelopeParts) {
                part.copyInto(envelope, at)
                at += part.size
            }
            return ProAudioTake(file, startBootNanos, envelope, inputLabel)
        }

        companion object {
            fun open(file: File, channels: Int, bitrate: Int, diagnostics: DiagnosticsLog): TakeWriter? {
                val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, channels).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, SAMPLE_RATE / READS_PER_SECOND * channels * 2 * 2)
                }
                var codec: MediaCodec? = null
                return try {
                    codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                    codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    codec.start()
                    val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                    TakeWriter(file, codec, muxer, channels, diagnostics)
                } catch (e: IOException) {
                    diagnostics.error(TAG, "Pro audio take could not start", e)
                    codec?.release()
                    null
                } catch (e: IllegalStateException) {
                    diagnostics.error(TAG, "Pro audio take could not start", e)
                    codec?.release()
                    null
                } catch (e: IllegalArgumentException) {
                    diagnostics.error(TAG, "Pro audio take could not start", e)
                    codec?.release()
                    null
                }
            }
        }
    }

    companion object {
        private const val TAG = "ProAudio"
        const val SAMPLE_RATE: Int = 48_000
        private const val READS_PER_SECOND = 50
        private const val METER_INTERVAL_NANOS = 50_000_000L
        private const val NANOS_PER_SECOND = 1_000_000_000L
        private const val MICROS_PER_SECOND = 1_000_000L
        private const val DEQUEUE_TIMEOUT_US = 5_000L
        private const val END_TIMEOUT_US = 50_000L
        private const val ENVELOPE_SECONDS = 25L
        private const val JOIN_TIMEOUT_MS = 1_500L
        private const val END_TAKE_TIMEOUT_MS = 2_000L
        private const val POLL_MS = 10L
    }
}

/** A fixed delay line for interleaved samples, in place. */
private class SampleDelay(length: Int) {
    private val ring = ShortArray(length)
    private var pos = 0

    fun process(samples: ShortArray, count: Int) {
        if (ring.isEmpty()) return
        for (i in 0 until count) {
            val out = ring[pos]
            ring[pos] = samples[i]
            samples[i] = out
            pos++
            if (pos == ring.size) pos = 0
        }
    }
}
