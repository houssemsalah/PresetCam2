package com.presetcam.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.camera.core.ImageProxy
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.gesture.BodyPoint
import com.presetcam.domain.gesture.HandPose
import com.presetcam.domain.gesture.HoldTrigger
import com.presetcam.domain.gesture.PalmGesture
import com.presetcam.domain.gesture.UpperBody
import com.presetcam.domain.gesture.VoiceCommand
import com.presetcam.domain.gesture.VoiceCommands
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

/** What a gesture or a spoken word asks the camera to do. */
enum class GestureTrigger { PALM, VOICE_PHOTO, VOICE_START_VIDEO, VOICE_STOP_VIDEO }

data class GestureUiState(
    val palmActive: Boolean = false,
    /** 0..1 while a raised palm is being held, for the ring on screen. */
    val palmProgress: Float = 0f,
    val voiceListening: Boolean = false,
    /** Set when voice cannot run (no microphone permission, no recogniser on the phone). */
    val voiceProblem: String? = null,
)

/**
 * Hands-free shutter, both opt-in in Settings:
 *  - Palm: hold an open palm up beside your head for about half a second (pose landmarks on small
 *    copies of the viewfinder frames, about seven checks a second).
 *  - Voice: say "cheese", "smile", "capture", "shoot" or "take a picture" (French "ouistiti" and
 *    "souriez" too); in video mode "record" or "start recording". Recognition runs on the phone
 *    when it can.
 */
class GestureShutter(
    private val context: Context,
    private val hub: FrameHub,
    private val diagnostics: DiagnosticsLog,
) {
    private val _state = MutableStateFlow(GestureUiState())
    val state: StateFlow<GestureUiState> = _state.asStateFlow()

    private val _triggers = MutableSharedFlow<GestureTrigger>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val triggers: SharedFlow<GestureTrigger> = _triggers

    private var palmWanted = false
    private var voiceWanted = false
    private var videoMode = false
    private var recording = false
    private var resumed = true

    // ---- Palm ----------------------------------------------------------------------------------

    private val hold = HoldTrigger()
    private val inFlight = AtomicBoolean(false)
    private var lastCheckMs = 0L
    private var pose: PoseDetector? = null
    private val palmSink = FrameSink { image -> checkPalm(image) }
    private var palmRegistered = false

    // ---- Voice ---------------------------------------------------------------------------------

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private var lastVoiceTriggerMs = 0L

    /** Called whenever the settings, the mode or recording change. Main thread. */
    fun configure(palm: Boolean, voice: Boolean, videoMode: Boolean, recording: Boolean) {
        palmWanted = palm
        voiceWanted = voice
        this.videoMode = videoMode
        this.recording = recording
        refresh()
    }

    /** The camera screen is on screen (resumed); nothing listens or watches otherwise. Main thread. */
    fun setResumed(resumed: Boolean) {
        this.resumed = resumed
        refresh()
    }

    private fun refresh() {
        val palmOn = palmWanted && resumed && !recording && !videoMode
        if (palmOn != palmRegistered) {
            palmRegistered = palmOn
            if (palmOn) hub.add(palmSink) else {
                hub.remove(palmSink)
                hold.reset()
            }
        }
        // The video recorder holds the microphone, so voice pauses while recording.
        val voiceOn = voiceWanted && resumed && !recording
        if (voiceOn) startVoice() else stopVoice()
        _state.update { it.copy(palmActive = palmOn, palmProgress = if (palmOn) it.palmProgress else 0f) }
    }

    private fun checkPalm(image: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastCheckMs < PALM_INTERVAL_MS || !inFlight.compareAndSet(false, true)) return
        lastCheckMs = now
        val factor = maxOf(1, maxOf(image.width, image.height) / PALM_SIDE)
        val small = downscaledNv21(image, factor)
        val w = image.width / factor and 1.inv()
        val h = image.height / factor and 1.inv()
        val input = InputImage.fromByteArray(small, w, h, image.imageInfo.rotationDegrees, InputImage.IMAGE_FORMAT_NV21)
        val detector = pose ?: PoseDetection.getClient(
            PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build(),
        ).also { pose = it }
        detector.process(input)
            .addOnSuccessListener { found -> onPose(found, SystemClock.elapsedRealtime()) }
            .addOnFailureListener { e -> diagnostics.event(TAG, "Pose check failed", e) }
            .addOnCompleteListener { inFlight.set(false) }
    }

    private fun onPose(found: Pose, now: Long) {
        if (!palmRegistered) return
        val raised = PalmGesture.isRaised(found.toUpperBody())
        if (hold.update(raised, now)) {
            diagnostics.event(TAG, "Palm shutter")
            _triggers.tryEmit(GestureTrigger.PALM)
        }
        _state.update { it.copy(palmProgress = hold.progress) }
    }

    // ---- Voice ---------------------------------------------------------------------------------

    private fun startVoice() {
        if (listening) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _state.update { it.copy(voiceListening = false, voiceProblem = "Voice shutter needs microphone access") }
            return
        }
        val r = recognizer ?: createRecognizer()?.also { recognizer = it }
        if (r == null) {
            _state.update { it.copy(voiceListening = false, voiceProblem = "This phone has no speech recogniser for the voice shutter") }
            return
        }
        listening = true
        _state.update { it.copy(voiceListening = true, voiceProblem = null) }
        listen()
    }

    private fun stopVoice() {
        if (!listening && recognizer == null) return
        listening = false
        main.removeCallbacksAndMessages(null)
        recognizer?.let {
            it.cancel()
            it.destroy()
        }
        recognizer = null
        _state.update { it.copy(voiceListening = false) }
    }

    private fun createRecognizer(): SpeechRecognizer? {
        var onDevice = false
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            onDevice = true
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            return null
        }
        diagnostics.event(TAG, "Voice shutter recogniser: ${if (onDevice) "on-device" else "system"}")
        r.setRecognitionListener(listener)
        return r
    }

    private fun listen() {
        if (!listening) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        try {
            recognizer?.startListening(intent)
        } catch (e: SecurityException) {
            diagnostics.error(TAG, "Voice shutter refused", e)
            stopVoice()
        }
    }

    private fun relisten(delayMs: Long) {
        if (!listening) return
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ listen() }, delayMs)
    }

    private fun heard(results: Bundle?) {
        val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - lastVoiceTriggerMs < VOICE_COOLDOWN_MS) return
        val command = texts.firstNotNullOfOrNull { VoiceCommands.match(it, videoMode, recording) } ?: return
        lastVoiceTriggerMs = now
        diagnostics.event(TAG, "Voice shutter: $command")
        _triggers.tryEmit(
            when (command) {
                VoiceCommand.TAKE_PHOTO -> GestureTrigger.VOICE_PHOTO
                VoiceCommand.START_VIDEO -> GestureTrigger.VOICE_START_VIDEO
                VoiceCommand.STOP_VIDEO -> GestureTrigger.VOICE_STOP_VIDEO
            },
        )
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
        override fun onPartialResults(partialResults: Bundle?) = heard(partialResults)
        override fun onResults(results: Bundle?) {
            heard(results)
            relisten(RESTART_MS)
        }

        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    _state.update { it.copy(voiceProblem = "Voice shutter needs microphone access") }
                    stopVoice()
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> relisten(BUSY_RESTART_MS)
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> relisten(NETWORK_RESTART_MS)
                else -> relisten(RESTART_MS)
            }
        }
    }

    fun close() {
        hub.remove(palmSink)
        palmRegistered = false
        main.post { stopVoice() }
        pose?.close()
        pose = null
    }

    companion object {
        private const val TAG = "Gestures"
        private const val PALM_INTERVAL_MS = 140L
        private const val PALM_SIDE = 480
        private const val RESTART_MS = 150L
        private const val BUSY_RESTART_MS = 600L
        private const val NETWORK_RESTART_MS = 3_000L
        private const val VOICE_COOLDOWN_MS = 2_500L

        private fun Pose.point(type: Int): BodyPoint? =
            getPoseLandmark(type)?.let { BodyPoint(it.position.x, it.position.y, it.inFrameLikelihood) }

        private fun Pose.toUpperBody() = UpperBody(
            nose = point(PoseLandmark.NOSE),
            leftEye = point(PoseLandmark.LEFT_EYE),
            rightEye = point(PoseLandmark.RIGHT_EYE),
            leftShoulder = point(PoseLandmark.LEFT_SHOULDER),
            rightShoulder = point(PoseLandmark.RIGHT_SHOULDER),
            left = HandPose(
                point(PoseLandmark.LEFT_WRIST), point(PoseLandmark.LEFT_INDEX), point(PoseLandmark.LEFT_PINKY),
                point(PoseLandmark.LEFT_THUMB), point(PoseLandmark.LEFT_ELBOW),
            ),
            right = HandPose(
                point(PoseLandmark.RIGHT_WRIST), point(PoseLandmark.RIGHT_INDEX), point(PoseLandmark.RIGHT_PINKY),
                point(PoseLandmark.RIGHT_THUMB), point(PoseLandmark.RIGHT_ELBOW),
            ),
        )

        /** Every [factor]th pixel of a YUV_420_888 frame as NV21 (even width and height). */
        internal fun downscaledNv21(image: ImageProxy, factor: Int): ByteArray {
            val w = image.width / factor and 1.inv()
            val h = image.height / factor and 1.inv()
            val out = ByteArray(w * h * 3 / 2)
            val y = image.planes[0]
            val yb = y.buffer
            var o = 0
            for (r in 0 until h) {
                val row = r * factor * y.rowStride
                for (c in 0 until w) out[o++] = yb.get(row + c * factor * y.pixelStride)
            }
            val u = image.planes[1]
            val v = image.planes[2]
            val ub = u.buffer
            val vb = v.buffer
            for (r in 0 until h / 2) {
                val srcRow = r * factor
                for (c in 0 until w / 2) {
                    val srcCol = c * factor
                    out[o++] = vb.get(srcRow * v.rowStride + srcCol * v.pixelStride)
                    out[o++] = ub.get(srcRow * u.rowStride + srcCol * u.pixelStride)
                }
            }
            return out
        }
    }
}
