package com.presetcam.camera

import android.content.Context
import android.graphics.Bitmap
import android.location.Location
import android.net.Uri
import com.presetcam.data.ProVideoRepository
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.extras.CameraExtras
import com.presetcam.domain.extras.VideoKind
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Where the camera screen is, as far as the extras care. */
data class ExtrasContext(
    /** Video mode (not pro video or slow motion), where time-lapse and dual recording apply. */
    val videoKinds: Boolean = false,
    /** A photo mode, where hold-to-record and multiple exposure apply. */
    val photo: Boolean = false,
)

/** A multiple exposure in progress: shots taken so far, how many make one, and a small preview of the blend. */
data class MultiExposureState(val taken: Int, val total: Int, val preview: Bitmap?, val working: Boolean = false)

/**
 * The camera extras: the preset shelf and mode order (settings only), hold-to-record, time-lapse,
 * dual recording, steadier selfie video, auto frame rate, photos while recording and multiple
 * exposure. Turns the settings into the engine's [VideoExtrasSpec], speeds time-lapses up after
 * they stop and blends multiple exposures.
 */
class CameraExtrasController(
    private val context: Context,
    private val repository: ProVideoRepository,
    private val engine: CameraEngine,
    private val locationTagger: LocationTagger,
    private val diagnostics: DiagnosticsLog,
) : VideoExtrasHook {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val timeLapseWriter = TimeLapseWriter(context.contentResolver, diagnostics)
    private val multiWriter = MultiExposureWriter(context.contentResolver, diagnostics)
    private val multiLock = Mutex()

    val extras: StateFlow<CameraExtras> = repository.extras
        .stateIn(scope, SharingStarted.Eagerly, CameraExtras())

    private val screen = MutableStateFlow(ExtrasContext())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** One-line results for the camera screen ("Time-lapse saved at 30x (0:20)"). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _savedUris = MutableSharedFlow<Uri>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** Files the extras saved (time-lapses, blends, photos while recording), for the gallery thumbnail. */
    val savedUris: SharedFlow<Uri> = _savedUris.asSharedFlow()

    private val _processing = MutableStateFlow<String?>(null)
    /** What is being made in the background ("Making the time-lapse"), or null. */
    val processing: StateFlow<String?> = _processing.asStateFlow()

    private val _multi = MutableStateFlow<MultiExposureState?>(null)
    /** The multiple exposure in progress, or null when it is off. */
    val multi: StateFlow<MultiExposureState?> = _multi.asStateFlow()

    /** True while a video started by holding the shutter in photo mode is recording. */
    val quickTake: StateFlow<Boolean> = engine.quickTake

    /** Files this controller saved itself (blends, time-lapses, stills); never blended into a new set. */
    private val ownSaves = mutableSetOf<Uri>()

    /** Shots already blended, so a thumbnail update for the same photo is not counted twice. */
    private val blended = mutableSetOf<Uri>()
    private var baseline: Uri? = null

    init {
        engine.extrasHook = this
        scope.launch {
            combine(extras, screen) { e, c -> specFor(e, c) }
                .distinctUntilChanged()
                .collect { engine.setVideoExtras(it) }
        }
        scope.launch {
            combine(extras, screen) { e, c -> (e.multiExposure && c.photo) to e.multiExposureShots }
                .distinctUntilChanged()
                .collect { (on, shots) ->
                    if (!on) {
                        multiLock.withLock { withContext(Dispatchers.Default) { multiWriter.clear() } }
                        blended.clear()
                        _multi.value = null
                    } else if (_multi.value == null || _multi.value?.total != shots) {
                        _multi.value = MultiExposureState(taken = multiWriter.count, total = shots, preview = _multi.value?.preview)
                    }
                }
        }
    }

    fun setContext(context: ExtrasContext) {
        screen.value = context
    }

    fun update(transform: (CameraExtras) -> CameraExtras) {
        scope.launch { repository.updateExtras(transform) }
    }

    private fun specFor(e: CameraExtras, c: ExtrasContext): VideoExtrasSpec = VideoExtrasSpec(
        timeLapse = c.videoKinds && e.videoKind == VideoKind.TIME_LAPSE,
        dual = if (c.videoKinds && e.videoKind == VideoKind.DUAL) DualSpec(e.dualLayout, e.dualFrontMain) else null,
        steadySelfie = e.steadySelfie,
        autoFrameRate = e.autoFrameRate,
        horizonLock = e.horizonLock,
        snapshots = e.photosWhileRecording && !(c.videoKinds && e.videoKind != VideoKind.NORMAL),
    )

    // Hold the shutter to record ------------------------------------------------------------

    fun startQuickTake(withAudio: Boolean, locationTags: Boolean, sound: Boolean) {
        scope.launch {
            val location = if (locationTags) locationTagger.current() else null
            if (!engine.startQuickTake(withAudio, location, sound)) _messages.tryEmit("Couldn't start a video from photo mode")
        }
    }

    /** [source] is a tap ([ShutterSource.BUTTON]) or the finger lifted after the hold ([ShutterSource.HOLD_RELEASE]). */
    fun stopQuickTake(sound: Boolean, source: ShutterSource = ShutterSource.BUTTON) {
        scope.launch { engine.stopQuickTake(sound, source) }
    }

    // Photos while recording -----------------------------------------------------------------

    fun takeSnapshot(locationTags: Boolean, sound: Boolean) {
        scope.launch {
            val location = if (locationTags) locationTagger.current() else null
            when (val outcome = engine.takeVideoSnapshot(location, sound)) {
                is CaptureOutcome.Saved -> outcome.uris.lastOrNull()?.let { emitSaved(it) }
                is CaptureOutcome.Failed -> _messages.tryEmit(outcome.message)
            }
        }
    }

    // Time-lapse -----------------------------------------------------------------------------

    override fun finishTimeLapse(video: File, displayName: String, location: Location?) {
        val speed = extras.value.timeLapseSpeed
        scope.launch {
            _processing.value = "Making the time-lapse"
            val result = withContext(Dispatchers.IO) {
                try {
                    timeLapseWriter.write(video, speed, displayName, location)
                } finally {
                    video.delete()
                }
            }
            _processing.value = null
            result.uri?.let { emitSaved(it) }
            _messages.tryEmit(result.note)
        }
    }

    // Multiple exposure ----------------------------------------------------------------------

    /** Starts counting from here: [current] (the gallery thumbnail now) is not part of the blend. */
    fun armMultiExposure(current: Uri?) {
        baseline = current
    }

    /** A photo was saved while multiple exposure is on: blend it in, and save once the set is complete. */
    fun offerExposure(uri: Uri) {
        val state = _multi.value ?: return
        if (uri == baseline || uri in blended || uri in ownSaves) return
        val type = context.contentResolver.getType(uri)
        if (type != null && type != "image/jpeg") {
            _messages.tryEmit("Multiple exposure works with JPEG photos")
            return
        }
        blended += uri
        val mode = extras.value.multiExposureBlend
        scope.launch {
            _multi.value = state.copy(working = true)
            val (taken, preview, saved) = multiLock.withLock {
                withContext(Dispatchers.Default) {
                    val ok = multiWriter.add(uri, mode)
                    if (!ok) {
                        Triple(multiWriter.count, multiWriter.preview(PREVIEW_SIDE), null)
                    } else if (multiWriter.count >= state.total) {
                        Triple(0, null, multiWriter.save() ?: Uri.EMPTY)
                    } else {
                        Triple(multiWriter.count, multiWriter.preview(PREVIEW_SIDE), null)
                    }
                }
            }
            val current = _multi.value ?: return@launch
            _multi.value = current.copy(taken = taken, preview = preview, working = false)
            when {
                saved == null -> Unit
                saved == Uri.EMPTY -> _messages.tryEmit("The multiple exposure couldn't be saved")
                else -> {
                    emitSaved(saved)
                    _messages.tryEmit("Multiple exposure saved (${state.total} shots)")
                    blended.clear()
                }
            }
        }
    }

    /** Saves what is blended so far (at least two shots) and starts a new set. */
    fun finishMultiExposure() {
        scope.launch {
            val saved = multiLock.withLock {
                withContext(Dispatchers.Default) {
                    if (multiWriter.count >= 2) {
                        multiWriter.save()
                    } else {
                        multiWriter.clear()
                        null
                    }
                }
            }
            blended.clear()
            _multi.value = _multi.value?.copy(taken = 0, preview = null, working = false)
            saved?.let {
                emitSaved(it)
                _messages.tryEmit("Multiple exposure saved")
            }
        }
    }

    /** Drops the shots blended so far. */
    fun discardMultiExposure() {
        scope.launch {
            multiLock.withLock { withContext(Dispatchers.Default) { multiWriter.clear() } }
            blended.clear()
            _multi.value = _multi.value?.copy(taken = 0, preview = null, working = false)
        }
    }

    private fun emitSaved(uri: Uri) {
        ownSaves += uri
        _savedUris.tryEmit(uri)
    }

    private companion object {
        const val PREVIEW_SIDE = 720
    }
}
