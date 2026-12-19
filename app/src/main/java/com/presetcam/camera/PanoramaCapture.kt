package com.presetcam.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.camera.core.ImageProxy
import androidx.exifinterface.media.ExifInterface
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.panorama.ArgbImage
import com.presetcam.domain.panorama.Nv21Source
import com.presetcam.domain.panorama.Orientation
import com.presetcam.domain.panorama.PanoShot
import com.presetcam.domain.panorama.PanoramaStitcher
import com.presetcam.domain.panorama.SweepDirection
import com.presetcam.domain.panorama.SweepGuide
import com.presetcam.domain.panorama.SweepPhase
import com.presetcam.domain.panorama.SweepState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Where a panorama stands, for the guide overlay. */
sealed interface PanoramaPhase {
    /** Panorama mode is open; the shutter starts a sweep. */
    data object Ready : PanoramaPhase
    data object Sweeping : PanoramaPhase
    data class Stitching(val progress: Float) : PanoramaPhase
    data class Saved(val uri: Uri) : PanoramaPhase
    data class Failed(val message: String) : PanoramaPhase
}

data class PanoramaUiState(
    val armed: Boolean = false,
    val phase: PanoramaPhase = PanoramaPhase.Ready,
    val guide: SweepState = SweepState(),
    /** Live level before and during the sweep (radians). */
    val pitchRad: Float = 0f,
    val rollRad: Float = 0f,
    /** The panorama so far as a small strip, for the progress bar. */
    val strip: Bitmap? = null,
    /** Share of the strip the longest sweep would fill (so the bar shows how far there is to go). */
    val stripFill: Float = 0f,
)

/**
 * Guided panorama: reads the phone's orientation from the game rotation vector (gyroscope and
 * accelerometer, no compass, so it does not jump near metal), takes viewfinder frames from the
 * frame tap whenever the [SweepGuide] says the phone has turned far enough, and stitches them on
 * the phone with [PanoramaStitcher]. Frames come from the viewfinder stream, so a sweep never
 * waits on the photo pipeline and keeps a steady rhythm.
 */
class PanoramaCapture(
    private val context: Context,
    private val hub: FrameHub,
    private val diagnostics: DiagnosticsLog,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(PanoramaUiState())
    val state: StateFlow<PanoramaUiState> = _state.asStateFlow()

    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val lock = Any()
    private val history = ArrayDeque<Pair<Long, Orientation>>()
    private var guide: SweepGuide? = null
    private val shots = ArrayList<PanoShot>()
    private val thumbs = ArrayList<Bitmap>()
    private var focalPx = 0f
    private var pendingStart = false
    private var sweeping = false
    private var listening = false
    private val rotation = FloatArray(9)

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            SensorManager.getRotationMatrixFromVector(rotation, event.values)
            val o = orientationOf(rotation)
            synchronized(lock) {
                history.addLast(event.timestamp to o)
                while (history.size > HISTORY) history.removeFirst()
            }
            if (!sweeping) _state.update { it.copy(pitchRad = o.pitch, rollRad = o.roll) }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val sink = FrameSink { image -> onFrame(image) }

    /** Panorama mode opened or closed: starts or stops the level readout. */
    fun setArmed(armed: Boolean) {
        if (armed == _state.value.armed) return
        if (armed) {
            val sensor = sensors.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            listening = sensor != null && sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            if (!listening) diagnostics.warn(TAG, "No rotation sensor; panorama guide unavailable")
            _state.update { PanoramaUiState(armed = true) }
        } else {
            cancel()
            if (listening) sensors.unregisterListener(listener)
            listening = false
            _state.update { PanoramaUiState(armed = false) }
        }
    }

    val isBusy: Boolean get() = _state.value.phase.let { it is PanoramaPhase.Sweeping || it is PanoramaPhase.Stitching }

    /**
     * The shutter in Panorama mode: starts a sweep, or ends the one under way and stitches it.
     * [equivalentFocalMm] is the 35 mm-equivalent focal length the frames are taken at.
     */
    fun shutter(equivalentFocalMm: Float, frameTapBound: Boolean): String? {
        val phase = _state.value.phase
        return when {
            phase is PanoramaPhase.Stitching -> null
            phase is PanoramaPhase.Sweeping -> {
                finish()
                null
            }
            !listening -> "Panorama needs the phone's motion sensors, which this phone does not report"
            !frameTapBound -> "Panorama is not available with this camera setup; try the main lens"
            else -> {
                start(equivalentFocalMm)
                null
            }
        }
    }

    private fun start(equivalentFocalMm: Float) {
        synchronized(lock) {
            shots.clear()
            thumbs.clear()
            guide = null
            focalPx = 0f
            pendingStart = true
            sweeping = true
            this.equivalentFocalMm = equivalentFocalMm
        }
        hub.add(sink)
        _state.update { it.copy(phase = PanoramaPhase.Sweeping, guide = SweepState(), strip = null, stripFill = 0f) }
        diagnostics.event(TAG, "Sweep started at ${"%.1f".format(equivalentFocalMm)} mm")
    }

    private var equivalentFocalMm = 0f

    /** Leaves a sweep without saving (mode change, app in background). */
    fun cancel() {
        hub.remove(sink)
        synchronized(lock) {
            sweeping = false
            pendingStart = false
            guide = null
            shots.clear()
            thumbs.clear()
        }
        if (_state.value.phase is PanoramaPhase.Sweeping) _state.update { it.copy(phase = PanoramaPhase.Ready, guide = SweepState(), strip = null) }
    }

    private fun onFrame(image: ImageProxy) {
        var finished = false
        synchronized(lock) {
            if (!sweeping) return
            val o = orientationAt(image.imageInfo.timestamp) ?: return
            val rot = image.imageInfo.rotationDegrees
            val uprightW = if (rot % 180 == 0) image.width else image.height
            val uprightH = if (rot % 180 == 0) image.height else image.width
            if (pendingStart) {
                pendingStart = false
                // Focal length in frame pixels from the 35 mm equivalent (43.27 mm diagonal).
                val diag = sqrt((uprightW * uprightW + uprightH * uprightH).toFloat())
                focalPx = equivalentFocalMm * diag / FULL_FRAME_DIAGONAL_MM
                val fov = 2f * atan(uprightW / 2f / focalPx)
                guide = SweepGuide(fov).also { g -> if (g.start(o, image.imageInfo.timestamp)) keep(image, o) }
            } else {
                val g = guide ?: return
                if (g.update(o, image.imageInfo.timestamp)) keep(image, o)
            }
            val g = guide ?: return
            finished = g.state.phase == SweepPhase.DONE
            _state.update {
                it.copy(guide = g.state, pitchRad = o.pitch, rollRad = o.roll)
            }
        }
        if (finished) scope.launch(Dispatchers.Main) { finish() }
    }

    private fun keep(image: ImageProxy, o: Orientation) {
        val nv21 = image.toNv21()
        val source = Nv21Source(nv21, image.width, image.height, image.imageInfo.rotationDegrees)
        shots += PanoShot(source, o.yaw, o.pitch, o.roll)
        thumbs += thumbnail(source)
        val direction = guide?.state?.direction
        _state.update { it.copy(strip = strip(direction), stripFill = stripFill()) }
    }

    private fun finish() {
        hub.remove(sink)
        val taken: List<PanoShot>
        val focal: Float
        synchronized(lock) {
            if (!sweeping) return
            sweeping = false
            guide?.finish()
            taken = shots.toList()
            focal = focalPx
            shots.clear()
        }
        if (taken.size < SweepGuide.MIN_FRAMES) {
            _state.update { it.copy(phase = PanoramaPhase.Failed("Turn the phone slowly to one side to take a panorama"), strip = null) }
            return
        }
        _state.update { it.copy(phase = PanoramaPhase.Stitching(0f)) }
        scope.launch {
            val started = System.currentTimeMillis()
            val outcome = try {
                val result = withContext(Dispatchers.Default) {
                    PanoramaStitcher.stitch(taken, focal) { p -> _state.update { s -> s.copy(phase = PanoramaPhase.Stitching(p)) } }
                }
                diagnostics.event(TAG, "Stitched ${result.report} in ${System.currentTimeMillis() - started} ms")
                val uri = withContext(Dispatchers.IO) { save(result.image) }
                PanoramaPhase.Saved(uri)
            } catch (e: OutOfMemoryError) {
                diagnostics.error(TAG, "Out of memory while stitching ${taken.size} frames", e)
                PanoramaPhase.Failed("Not enough memory for this panorama. Try a shorter sweep.")
            } catch (e: IllegalArgumentException) {
                diagnostics.error(TAG, "Stitch failed", e)
                PanoramaPhase.Failed("Couldn't join these frames. Keep the phone level and turn a little slower.")
            } catch (e: java.io.IOException) {
                diagnostics.error(TAG, "Saving the panorama failed", e)
                PanoramaPhase.Failed("Couldn't save the panorama")
            }
            _state.update { it.copy(phase = outcome, guide = SweepState(), strip = if (outcome is PanoramaPhase.Saved) it.strip else null) }
        }
    }

    /** After a result was shown: back to ready. */
    fun acknowledge() {
        val phase = _state.value.phase
        if (phase is PanoramaPhase.Saved || phase is PanoramaPhase.Failed) {
            _state.update { it.copy(phase = PanoramaPhase.Ready, strip = null, stripFill = 0f) }
        }
    }

    private fun orientationAt(frameTs: Long): Orientation? {
        if (history.isEmpty()) return null
        val latest = history.last()
        // Some cameras use another clock than the sensors; then the newest reading is the best guess.
        if (kotlin.math.abs(frameTs - latest.first) > CLOCK_MISMATCH_NS) return latest.second
        return history.minByOrNull { kotlin.math.abs(it.first - frameTs) }?.second
    }

    private fun thumbnail(src: Nv21Source): Bitmap {
        val h = THUMB_HEIGHT
        val w = (h * src.width / src.height.toFloat()).roundToInt().coerceAtLeast(1)
        val px = IntArray(w * h)
        val sx = (src.width - 1f) / (w - 1).coerceAtLeast(1)
        val sy = (src.height - 1f) / (h - 1)
        for (y in 0 until h) for (x in 0 until w) px[y * w + x] = src.sample(x * sx, y * sy) or OPAQUE
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    /** Thumbnails laid side by side with the sweep's overlap, newest at the sweep's leading end. */
    private fun strip(direction: SweepDirection?): Bitmap? {
        if (thumbs.isEmpty()) return null
        val tw = thumbs[0].width
        val step = (tw * (1f - SweepGuide.DEFAULT_OVERLAP)).roundToInt().coerceAtLeast(1)
        val width = tw + step * (thumbs.size - 1)
        val out = Bitmap.createBitmap(width, THUMB_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val left = direction == SweepDirection.LEFT
        thumbs.forEachIndexed { i, t ->
            val x = if (left) width - tw - i * step else i * step
            canvas.drawBitmap(t, x.toFloat(), 0f, null)
        }
        return out
    }

    private fun stripFill(): Float {
        val g = guide ?: return 0f
        return (g.state.frames.toFloat() / SweepGuide.DEFAULT_MAX_FRAMES).coerceIn(0f, 1f)
    }

    private fun save(image: ArgbImage): Uri {
        val bitmap = Bitmap.createBitmap(image.pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
        val name = "PANO_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCam")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw java.io.IOException("The gallery refused the panorama")
        try {
            resolver.openOutputStream(uri)?.use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out) }
                ?: throw java.io.IOException("No output stream")
            resolver.openFileDescriptor(uri, "rw")?.use { fd ->
                val exif = ExifInterface(fd.fileDescriptor)
                val now = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date())
                exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, now)
                exif.setAttribute(ExifInterface.TAG_DATETIME, now)
                exif.setAttribute(ExifInterface.TAG_MAKE, Build.MANUFACTURER)
                exif.setAttribute(ExifInterface.TAG_MODEL, Build.MODEL)
                exif.setAttribute(ExifInterface.TAG_SOFTWARE, "PresetCam Panorama")
                exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
                exif.saveAttributes()
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: java.io.IOException) {
            resolver.delete(uri, null, null)
            throw e
        } finally {
            bitmap.recycle()
        }
        return uri
    }

    companion object {
        private const val TAG = "Panorama"
        private const val HISTORY = 64
        private const val CLOCK_MISMATCH_NS = 500_000_000L
        private const val FULL_FRAME_DIAGONAL_MM = 43.27f
        private const val THUMB_HEIGHT = 96
        private const val JPEG_QUALITY = 95
        private const val OPAQUE = 0xFF000000.toInt()

        /**
         * Yaw, pitch and roll of the back camera from a rotation matrix (device to world, row-major):
         * the camera looks along the device's -Z axis, the frame's "up" is the device's +Y axis.
         */
        fun orientationOf(r: FloatArray): Orientation {
            val fx = -r[2]
            val fy = -r[5]
            val fz = -r[8]
            val yaw = atan2(fx, fy)
            val pitch = asin(fz.coerceIn(-1f, 1f))
            val roll = atan2(r[6], r[7])
            return Orientation(yaw, pitch, roll)
        }
    }
}
