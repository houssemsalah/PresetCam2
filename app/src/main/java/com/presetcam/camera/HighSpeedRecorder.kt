package com.presetcam.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraConstrainedHighSpeedCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.MediaCodec
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Range
import android.util.Size
import android.view.Surface
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.motion.SlowMotionEncoder
import java.io.File
import java.util.concurrent.Executor

/**
 * Slow motion through Camera2 directly, for phones where CameraX's high-speed recorder lists no
 * qualities even though the camera offers a constrained high-speed session (the Galaxy S25 Ultra
 * lists fixed 120 and 240 fps at 1080p and 720p, but publishes no high-speed recording profiles,
 * so CameraX can't use them).
 *
 * One constrained high-speed session with two outputs: the viewfinder (a TextureView's surface
 * at the recording size) and a persistent encoder surface. While idle only the viewfinder is fed,
 * at 30 to [Config.fps] fps; while recording both run at [Config.fps]. MediaRecorder captures at
 * [Config.fps] and writes the file for 30 fps playback, so 240 fps plays back eight times slower,
 * like Samsung's own slow motion. No audio (it would play back slowed down too).
 *
 * All camera callbacks run on a private handler thread; the public calls may come from any thread.
 */
class HighSpeedRecorder(private val context: Context, private val diagnostics: DiagnosticsLog) {

    data class Config(
        val cameraId: String,
        val size: Size,
        val fps: Int,
        /** Degrees the sensor image must turn to stand upright in portrait. */
        val orientationHint: Int,
        val zoomRatio: Float,
        /** Exposure compensation in thirds of a stop. */
        val evThirds: Int,
        val torch: Boolean,
    )

    /** What the recorder reports back to the engine; called on the handler thread. */
    interface Listener {
        fun onStreaming(streaming: Boolean)
        fun onRecording(durationNanos: Long?)
        fun onSaved(uri: Uri?)
        fun onError(message: String, error: Throwable?)

        /** Something the user should know about the saved clip (it holds fewer frames than its rate). */
        fun onNote(message: String) = Unit
    }

    private val thread = HandlerThread("PresetCamHighSpeed").apply { start() }
    private val handler = Handler(thread.looper)
    private val executor = Executor { handler.post(it) }
    private val manager = context.getSystemService(CameraManager::class.java)

    private var listener: Listener? = null
    private var config: Config? = null
    private var device: CameraDevice? = null
    private var session: CameraConstrainedHighSpeedCaptureSession? = null
    private var previewSurface: Surface? = null
    private var encoderSurface: Surface? = null
    private var recorder: MediaRecorder? = null
    private var output: ParcelFileDescriptor? = null
    private var outputUri: Uri? = null
    private var recordingStartedAt: Long = 0L
    private var closed = false

    /** Frames the camera completed into the encoder surface during the current recording (R6). */
    private var deliveredFrames: Long = 0L

    /** Counts each high-speed frame the camera completes while recording (each request is one frame). */
    private val frameCounter = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(session: CameraCaptureSession, request: android.hardware.camera2.CaptureRequest, result: android.hardware.camera2.TotalCaptureResult) {
            deliveredFrames++
        }
    }

    /** Encoder per size and rate, chosen once ([videoEncoderFor]). */
    private val encoders = mutableMapOf<Pair<Size, Int>, Int>()

    /**
     * Opens the camera and starts the viewfinder on [texture]. Calling it again with another
     * texture or config reopens. Needs the CAMERA permission, which the viewfinder already holds.
     */
    fun open(config: Config, texture: SurfaceTexture, listener: Listener) = handler.post {
        closeInternal()
        closed = false
        this.listener = listener
        this.config = config
        texture.setDefaultBufferSize(config.size.width, config.size.height)
        previewSurface = Surface(texture)
        openCamera(config)
    }

    /** Zoom, exposure compensation and torch while the session runs. */
    fun updateControls(zoomRatio: Float, evThirds: Int, torch: Boolean) = handler.post {
        val current = config ?: return@post
        if (current.zoomRatio == zoomRatio && current.evThirds == evThirds && current.torch == torch) return@post
        config = current.copy(zoomRatio = zoomRatio, evThirds = evThirds, torch = torch)
        repeat(recording = recorder != null)
    }

    /** Starts writing a slow-motion MP4 to Movies/PresetCam; false if the session isn't running. */
    fun start(onResult: (Boolean) -> Unit) = handler.post {
        val started = startInternal()
        onResult(started)
    }

    /** Stops the file and publishes it; the listener hears [Listener.onSaved]. */
    fun stop() = handler.post { stopInternal(publish = true) }

    /** Stops everything and frees the camera. */
    fun close() = handler.post {
        closeInternal()
        closed = true
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(config: Config) {
        try {
            manager.openCamera(
                config.cameraId,
                executor,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        if (closed || this@HighSpeedRecorder.config != config) {
                            camera.close()
                            return
                        }
                        device = camera
                        createSession(camera, config)
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        if (device === camera) device = null
                        listener?.onStreaming(false)
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        if (device === camera) device = null
                        listener?.onStreaming(false)
                        listener?.onError("The camera stopped slow motion (error $error)", null)
                    }
                },
            )
        } catch (e: Exception) {
            listener?.onError("Slow motion couldn't open the camera", e)
        }
    }

    private fun createSession(camera: CameraDevice, config: Config) {
        val preview = previewSurface ?: return
        val encoder = encoderSurface ?: prepareEncoderSurface(config).also { encoderSurface = it } ?: run {
            listener?.onError("Slow motion couldn't set up the video encoder", null)
            return
        }
        val callback = object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(configured: CameraCaptureSession) {
                if (closed) {
                    configured.close()
                    return
                }
                session = configured as CameraConstrainedHighSpeedCaptureSession
                repeat(recording = false)
                listener?.onStreaming(true)
                diagnostics.event(TAG, "High-speed session ${config.size.width}x${config.size.height}@${config.fps} on camera ${config.cameraId}")
            }

            override fun onConfigureFailed(failed: CameraCaptureSession) {
                listener?.onError("The camera refused slow motion at ${config.fps} fps", null)
            }
        }
        try {
            val outputs = listOf(OutputConfiguration(preview), OutputConfiguration(encoder))
            camera.createCaptureSession(
                SessionConfiguration(SessionConfiguration.SESSION_HIGH_SPEED, outputs, executor, callback),
            )
        } catch (e: Exception) {
            listener?.onError("The camera refused slow motion at ${config.fps} fps", e)
        }
    }

    /**
     * The encoder's persistent input surface has to be configured once by a prepared recorder
     * before the camera can stream into it (the camera reads its size and format at session start).
     */
    private fun prepareEncoderSurface(config: Config): Surface? {
        val surface = MediaCodec.createPersistentInputSurface()
        val scratch = File(context.cacheDir, "highspeed-prepare.mp4")
        return try {
            newRecorder(config, surface).apply {
                setOutputFile(scratch.absolutePath)
                prepare()
                release()
            }
            scratch.delete()
            surface
        } catch (e: Exception) {
            diagnostics.error(TAG, "Encoder surface setup failed", e)
            surface.release()
            scratch.delete()
            null
        }
    }

    private fun newRecorder(config: Config, surface: Surface): MediaRecorder =
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()).apply {
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setVideoEncoder(videoEncoderFor(config.size, config.fps))
            setVideoSize(config.size.width, config.size.height)
            setVideoEncodingBitRate(bitrateFor(config.size))
            // Captured at the sensor rate, written for 30 fps playback: a slow-motion file.
            setCaptureRate(config.fps.toDouble())
            setVideoFrameRate(PLAYBACK_FPS)
            setOrientationHint(config.orientationHint)
            setInputSurface(surface)
        }

    /**
     * An encoder that says it can take [size] at [fps] in real time: H.264 first, then HEVC. 1080p at
     * 240 fps is beyond many H.264 encoders, and an encoder that cannot keep up drops frames (R6: FHD240
     * clips held about 97 frames per captured second). The choice is [SlowMotionEncoder.choose]; this
     * reads each encoder's performance points (Android 10+) and declared size and rate support for it.
     */
    private fun videoEncoderFor(size: Size, fps: Int): Int = encoders.getOrPut(size to fps) {
        val caps = SlowMotionEncoder.Codec.entries.flatMap { encoderCaps(it.mime, size, fps) }
        val chosen = SlowMotionEncoder.choose(caps)
        if (chosen == null) {
            diagnostics.warn(TAG, "No encoder declares ${size.width}x${size.height}@$fps; using H.264 (frames may drop)")
            MediaRecorder.VideoEncoder.H264
        } else {
            diagnostics.event(TAG, "Slow motion encoder ${chosen.mime} for ${size.width}x${size.height}@$fps")
            when (chosen) {
                SlowMotionEncoder.Codec.H264 -> MediaRecorder.VideoEncoder.H264
                SlowMotionEncoder.Codec.HEVC -> MediaRecorder.VideoEncoder.HEVC
            }
        }
    }

    /** What every [mime] encoder says about [size] at [fps]; none when the codec list can't be read for it. */
    private fun encoderCaps(mime: String, size: Size, fps: Int): List<SlowMotionEncoder.Caps> = try {
        android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { it.isEncoder && it.supportedTypes.any { t -> t.equals(mime, ignoreCase = true) } }
            .mapNotNull { info ->
                val video = info.getCapabilitiesForType(mime).videoCapabilities ?: return@mapNotNull null
                val points = video.supportedPerformancePoints
                val covers = if (points.isNullOrEmpty()) {
                    null
                } else {
                    points.any { it.covers(android.media.MediaCodecInfo.VideoCapabilities.PerformancePoint(size.width, size.height, fps)) }
                }
                SlowMotionEncoder.Caps(
                    mime = mime,
                    performancePointCovers = covers,
                    declaresSizeAndRate = covers == null && video.areSizeAndRateSupported(size.width, size.height, fps.toDouble()),
                )
            }
    } catch (e: IllegalArgumentException) {
        emptyList()
    }

    private fun repeat(recording: Boolean) {
        val camera = device ?: return
        val current = session ?: return
        val config = config ?: return
        val preview = previewSurface ?: return
        try {
            val template = if (recording) CameraDevice.TEMPLATE_RECORD else CameraDevice.TEMPLATE_PREVIEW
            val request = camera.createCaptureRequest(template).apply {
                addTarget(preview)
                if (recording) encoderSurface?.let { addTarget(it) }
                // Idle: let the viewfinder run from 30 fps to save power; recording: fixed rate.
                val lower = if (recording) config.fps else idleLowerFps(config)
                set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(lower, config.fps))
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, evIndex(config))
                set(CaptureRequest.FLASH_MODE, if (config.torch) CameraMetadata.FLASH_MODE_TORCH else CameraMetadata.FLASH_MODE_OFF)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) set(CaptureRequest.CONTROL_ZOOM_RATIO, config.zoomRatio)
            }.build()
            current.setRepeatingBurst(current.createHighSpeedRequestList(request), if (recording) frameCounter else null, handler)
        } catch (e: Exception) {
            listener?.onError("Slow motion stopped streaming", e)
        }
    }

    private fun evIndex(config: Config): Int {
        if (config.evThirds == 0) return 0
        return try {
            val chars = manager.getCameraCharacteristics(config.cameraId)
            val step = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: return 0
            val range = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE) ?: return 0
            kotlin.math.round((config.evThirds / 3f) / step).toInt().coerceIn(range.lower, range.upper)
        } catch (e: Exception) {
            0
        }
    }

    private fun idleLowerFps(config: Config): Int {
        val ranges = try {
            manager.getCameraCharacteristics(config.cameraId).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getHighSpeedVideoFpsRangesFor(config.size).orEmpty()
        } catch (e: Exception) {
            emptyArray()
        }
        return if (ranges.any { it.lower == PLAYBACK_FPS && it.upper == config.fps }) PLAYBACK_FPS else config.fps
    }

    private fun startInternal(): Boolean {
        val config = config ?: return false
        val encoder = encoderSurface ?: return false
        if (session == null || recorder != null) return false
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "PC_SLOMO_${System.currentTimeMillis()}")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/PresetCam")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            val fd = resolver.openFileDescriptor(uri, "w") ?: error("No file for $uri")
            val next = newRecorder(config, encoder).apply {
                setOutputFile(fd.fileDescriptor)
                prepare()
            }
            outputUri = uri
            output = fd
            recorder = next
            deliveredFrames = 0L
            repeat(recording = true)
            next.start()
            recordingStartedAt = SystemClock.elapsedRealtimeNanos()
            listener?.onRecording(0L)
            handler.postDelayed(progressTick, PROGRESS_MS)
            diagnostics.event(TAG, "Slow motion recording at ${config.fps} fps")
            true
        } catch (e: Exception) {
            diagnostics.error(TAG, "Slow motion recording failed to start", e)
            recorder?.release()
            recorder = null
            output?.close()
            output = null
            outputUri = null
            resolver.delete(uri, null, null)
            repeat(recording = false)
            false
        }
    }

    private val progressTick: Runnable = object : Runnable {
        override fun run() {
            if (recorder == null) return
            listener?.onRecording(SystemClock.elapsedRealtimeNanos() - recordingStartedAt)
            handler.postDelayed(this, PROGRESS_MS)
        }
    }

    private fun stopInternal(publish: Boolean) {
        val active = recorder ?: return
        handler.removeCallbacks(progressTick)
        val wallNanos = SystemClock.elapsedRealtimeNanos() - recordingStartedAt
        val delivered = deliveredFrames
        // Feed only the viewfinder before the encoder stops, so no frame is sent to a stopped recorder.
        repeat(recording = false)
        val ok = try {
            active.stop()
            true
        } catch (e: RuntimeException) {
            // stop() throws when no frame was recorded (stopped straight after starting).
            diagnostics.event(TAG, "Slow motion stopped before any frame", e)
            false
        }
        active.release()
        recorder = null
        output?.close()
        output = null
        val uri = outputUri
        outputUri = null
        val resolver = context.contentResolver
        if (uri != null) {
            if (ok && publish) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                diagnostics.event(TAG, "Slow motion saved $uri")
                config?.let { readBack(uri, it.fps, wallNanos, delivered) }
            } else {
                resolver.delete(uri, null, null)
            }
        }
        listener?.onRecording(null)
        listener?.onSaved(if (ok && publish) uri else null)
    }

    /**
     * Where frames went missing, if they did: the camera's completed frames per second of recording
     * against the encoded samples in the file. A clip under [MIN_FRAME_SHARE] of its rate is reported.
     */
    private fun readBack(uri: Uri, fps: Int, wallNanos: Long, delivered: Long) {
        val seconds = wallNanos / 1e9
        if (seconds <= 0.5) return
        val encoded = try {
            android.media.MediaMetadataRetriever().run {
                try {
                    setDataSource(context, uri)
                    extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toLongOrNull()
                } finally {
                    release()
                }
            }
        } catch (e: RuntimeException) {
            diagnostics.warn(TAG, "Slow motion read-back failed: ${e.message.orEmpty()}")
            null
        }
        val cameraRate = delivered / seconds
        val encodedRate = encoded?.let { it / seconds }
        diagnostics.event(
            TAG,
            String.format(
                java.util.Locale.US,
                "Slow motion read-back: %.1f s, camera %d frames (%.1f fps), file %s frames (%s fps) of %d fps",
                seconds, delivered, cameraRate, encoded?.toString() ?: "?", encodedRate?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "?", fps,
            ),
        )
        val rate = encodedRate ?: cameraRate
        if (rate < fps * MIN_FRAME_SHARE) {
            val where = if (cameraRate < fps * MIN_FRAME_SHARE) "the camera delivered" else "the encoder kept"
            listener?.onNote(String.format(java.util.Locale.US, "Slow motion: %s about %.0f of %d frames per second", where, if (where.startsWith("the camera")) cameraRate else rate, fps))
        }
    }

    private fun closeInternal() {
        stopInternal(publish = true)
        try {
            session?.close()
        } catch (e: Exception) {
            diagnostics.event(TAG, "High-speed session close", e)
        }
        session = null
        device?.close()
        device = null
        previewSurface?.release()
        previewSurface = null
        encoderSurface?.release()
        encoderSurface = null
        if (config != null) listener?.onStreaming(false)
        config = null
    }

    companion object {
        private const val TAG = "HighSpeed"
        private const val PLAYBACK_FPS = 30
        private const val PROGRESS_MS = 500L
        /** A clip with fewer than this share of its frame rate is reported as short of frames. */
        private const val MIN_FRAME_SHARE = 0.9

        /** Slow-motion files encode every captured frame, so they need more than a normal clip. */
        fun bitrateFor(size: Size): Int = if (size.height >= 1080) 40_000_000 else 20_000_000

        /**
         * The camera to run slow motion on: the first camera facing [facing] whose high-speed list
         * has [height]p 16:9 at [fps], and the matching size. Null when there is none.
         */
        fun find(manager: CameraManager, facing: LensFacing, height: Int, fps: Int): Pair<String, Size>? {
            val wanted = if (facing == LensFacing.FRONT) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            for (id in manager.cameraIdList) {
                val chars = try {
                    manager.getCameraCharacteristics(id)
                } catch (e: Exception) {
                    continue
                }
                if (chars.get(CameraCharacteristics.LENS_FACING) != wanted) continue
                val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: continue
                if (CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_CONSTRAINED_HIGH_SPEED_VIDEO !in capabilities) continue
                val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: continue
                val size = map.highSpeedVideoSizes.orEmpty().firstOrNull { it.height == height && it.width * 9 == it.height * 16 } ?: continue
                if (map.getHighSpeedVideoFpsRangesFor(size).any { it.upper == fps }) return id to size
            }
            return null
        }

        /** Portrait orientation hint for a camera: the sensor's own rotation. */
        fun orientationHint(manager: CameraManager, cameraId: String): Int =
            manager.getCameraCharacteristics(cameraId).get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
    }
}
