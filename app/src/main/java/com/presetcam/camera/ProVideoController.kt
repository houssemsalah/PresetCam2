package com.presetcam.camera

import android.content.Context
import android.location.Location
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.presetcam.data.ProVideoRepository
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.VideoQuality
import com.presetcam.domain.video.AudioChannels
import com.presetcam.domain.video.AudioLevel
import com.presetcam.domain.video.AudioMath
import com.presetcam.domain.video.EncoderSupport
import com.presetcam.domain.video.MicChoice
import com.presetcam.domain.video.MicProcessing
import com.presetcam.domain.video.ProVideoSettings
import com.presetcam.domain.video.RecorderPlan
import com.presetcam.domain.video.VideoBitrate
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the camera screen is doing, as far as pro video cares. */
data class ProVideoContext(
    val onScreen: Boolean = false,
    val video: Boolean = false,
    val quality: VideoQuality = VideoQuality.FHD,
    val fps: Int = 30,
    val hlg: Boolean = false,
    val slowMotion: Boolean = false,
    val audioGranted: Boolean = false,
    val recordAudio: Boolean = true,
    /** Plain Video mode (not Pro video): only the wind filter and voice isolation apply there. */
    val plainVideo: Boolean = false,
)

/**
 * Pro video: turns [ProVideoSettings] into the recorder's settings (checked against the phone's
 * encoders), runs the pro audio input for meters and takes, and mixes each take into its video
 * after recording. One per app (AppContainer); the screen feeds it [ProVideoContext].
 */
class ProVideoController(
    private val context: Context,
    private val repository: ProVideoRepository,
    private val engine: CameraEngine,
    private val diagnostics: DiagnosticsLog,
) : RecordingHook {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audio = ProAudioRecorder(context.applicationContext, diagnostics)
    private val remuxer = VideoRemuxer(context.contentResolver, diagnostics)

    val settings: StateFlow<ProVideoSettings> = repository.settings
        .stateIn(scope, SharingStarted.Eagerly, ProVideoSettings())

    private val screen = MutableStateFlow(ProVideoContext())
    private val encoders = MutableStateFlow<List<EncoderSupport>>(emptyList())

    private val _mics = MutableStateFlow(setOf(MicChoice.AUTO, MicChoice.PHONE))
    /** Microphones the phone reports now (external ones appear when plugged in or paired). */
    val microphones: StateFlow<Set<MicChoice>> = _mics.asStateFlow()

    /** The recorder's settings for the current mode, with notes on anything the phone changed. */
    val plan: StateFlow<RecorderPlan> = combine(settings, screen, encoders) { s, c, enc ->
        val (w, h) = VideoBitrate.sizeOf(c.quality)
        VideoBitrate.plan(s, w, h, c.fps, c.hlg, enc)
    }.stateIn(scope, SharingStarted.Eagerly, RecorderPlan.DEFAULT)

    private val amplitudeLevel = MutableStateFlow<AudioLevel?>(null)

    /** Live audio meter: the pro input when it runs, else the camera recorder's own level while recording. */
    val levels: StateFlow<AudioLevel?> = combine(audio.levels, amplitudeLevel) { pro, camera -> pro ?: camera }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** The live input's name ("USB-C mic"), when the pro input runs. */
    val input: StateFlow<String?> = audio.input

    private val _saving = MutableStateFlow(false)
    /** True while a pro audio take is being mixed into its video. */
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _lastNote = MutableStateFlow<String?>(null)
    /** One line about the last mixed recording ("Audio lined up by sound"), or a failure. */
    val lastNote: StateFlow<String?> = _lastNote.asStateFlow()

    @Volatile private var recording = false
    @Volatile private var proTake = false
    @Volatile private var videoStartNanos = 0L
    private var cameraHold = AudioLevel.SILENCE_DB
    private var cameraHoldSince = 0L

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refreshMics()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refreshMics()
    }

    init {
        engine.recordingHook = this
        scope.launch { encoders.value = withContext(Dispatchers.IO) { VideoEncoders.query() } }
        context.getSystemService(AudioManager::class.java)?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        refreshMics()
        scope.launch {
            combine(settings, screen, plan) { s, c, p -> Triple(s, c, p) }
                .distinctUntilChanged()
                .collect { (s, c, p) -> apply(s, c, p) }
        }
    }

    fun update(transform: (ProVideoSettings) -> ProVideoSettings) {
        scope.launch { repository.update(transform) }
    }

    fun setContext(value: ProVideoContext) {
        screen.value = value
    }

    private fun refreshMics() {
        _mics.value = MicDevices.available(context)
    }

    /** True when PresetCam's own audio path records the video's sound: pro audio, or wind filter / voice isolation. */
    private fun ownAudio(s: ProVideoSettings, c: ProVideoContext): Boolean =
        !c.slowMotion && ((c.video && s.proAudio) || ((c.video || c.plainVideo) && s.audioCleanup))

    private fun apply(s: ProVideoSettings, c: ProVideoContext, p: RecorderPlan) {
        engine.setRecorderSpec(
            if (c.video && !c.slowMotion) RecorderSpec.from(p, sdrMonitor = c.hlg && s.rec709Monitor) else RecorderSpec.DEFAULT,
        )
        val meters = c.video && !c.slowMotion && s.audioMeters
        val wantInput = c.onScreen && c.audioGranted && c.recordAudio && (ownAudio(s, c) || meters) && !(recording && !proTake)
        if (wantInput) {
            if (recording) return // keep the running take's input as it is
            val pro = c.video && s.proAudio
            val started = audio.start(
                ProAudioConfig(
                    channels = if (pro) s.audioChannels.count else AudioChannels.STEREO.count,
                    gainDb = if (pro) s.gainDb.toFloat() else 0f,
                    lowCut = pro && s.lowCut,
                    // Plain video keeps a safety limiter like the phone's own recorder.
                    limiter = if (pro) s.limiter else true,
                    microphone = if (pro) s.microphone else if (c.plainVideo) MicChoice.AUTO else MicChoice.PHONE,
                    processing = if (c.video) s.micProcessing else MicProcessing.PHONE,
                    aacBitrate = s.audioBitrateKbps * 1000,
                    windFilter = s.windFilter,
                    voiceIsolation = s.voiceIsolation,
                ),
            )
            if (!started) diagnostics.warn(TAG, "Audio input could not start")
        } else if (!(recording && proTake)) {
            audio.stop()
        }
    }

    // --- RecordingHook (called by CameraEngine on the main thread) ----------------------------

    override fun beginProTake(cacheDir: File, withAudio: Boolean): File? {
        val s = settings.value
        val c = screen.value
        if (!withAudio || !ownAudio(s, c)) {
            // The camera records its own audio; the meter input would compete with it.
            recording = true
            proTake = false
            audio.stop()
            return null
        }
        val take = File(cacheDir, "take_${System.currentTimeMillis()}.m4a")
        if (audio.levels.value == null) apply(s, c.copy(onScreen = true), plan.value)
        recording = true
        proTake = audio.beginTake(take)
        if (!proTake) {
            diagnostics.warn(TAG, "Pro audio take could not start; recording the camera's audio")
            return null
        }
        return File(cacheDir, "video_${System.currentTimeMillis()}.mp4")
    }

    override fun onStarted() {
        videoStartNanos = SystemClock.elapsedRealtimeNanos()
    }

    override fun onAudioAmplitude(amplitude: Double) {
        if (proTake) return
        val now = SystemClock.elapsedRealtimeNanos()
        val db = AudioMath.gainToDb(amplitude.toFloat())
        if (db >= cameraHold || now - cameraHoldSince > HOLD_NANOS) {
            cameraHold = db
            cameraHoldSince = now
        }
        val reading = floatArrayOf(db)
        amplitudeLevel.value = AudioLevel(reading, reading.copyOf(), floatArrayOf(cameraHold), db >= CLIP_DB)
    }

    override fun finishProTake(video: File?, displayName: String, location: Location?) {
        val wasPro = proTake
        recording = false
        proTake = false
        amplitudeLevel.value = null
        val startNanos = videoStartNanos
        if (!wasPro || video == null) {
            apply(settings.value, screen.value, plan.value)
            return
        }
        _saving.value = true
        scope.launch {
            val take = withContext(Dispatchers.IO) { audio.endTake() }
            val note = withContext(Dispatchers.IO) {
                when {
                    !video.exists() || video.length() == 0L -> "Recording failed"
                    take == null -> {
                        remuxer.keepAsIs(video, displayName)
                        "Pro audio failed, kept the camera's audio"
                    }
                    else -> {
                        val result = remuxer.mix(video, take, startNanos, settings.value.audioOffsetMs, displayName, location)
                        if (result.uri == null) {
                            remuxer.keepAsIs(video, displayName)
                            "Mixing failed, kept the camera's audio"
                        } else {
                            "${take.inputLabel}: ${result.note}"
                        }
                    }
                }.also {
                    video.delete()
                    take?.file?.delete()
                }
            }
            diagnostics.event(TAG, note)
            _lastNote.value = note
            _saving.value = false
            apply(settings.value, screen.value, plan.value)
        }
    }

    private companion object {
        const val TAG = "ProVideo"
        const val HOLD_NANOS = 1_500_000_000L
        const val CLIP_DB = -0.5f
    }
}
