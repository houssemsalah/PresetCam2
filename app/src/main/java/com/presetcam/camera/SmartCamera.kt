package com.presetcam.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.Build
import android.os.SystemClock
import androidx.core.graphics.scale
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.scene.FaceBox
import com.presetcam.domain.scene.FaceHint
import com.presetcam.domain.scene.GroupPlan
import com.presetcam.domain.scene.GroupPortrait
import com.presetcam.domain.scene.GroupReading
import com.presetcam.domain.scene.GroupStatus
import com.presetcam.domain.scene.LensGeometry
import com.presetcam.domain.scene.LumaFrame
import com.presetcam.domain.scene.MeteringMath
import com.presetcam.domain.scene.SceneLabelHit
import com.presetcam.domain.scene.SceneRecognizer
import com.presetcam.domain.scene.SceneTaxonomy
import com.presetcam.domain.scene.SensorRect
import com.presetcam.domain.scene.SmartScene
import com.presetcam.domain.scene.Subject
import com.presetcam.domain.scene.SubjectMatch
import com.presetcam.domain.scene.TemplateTracker
import com.presetcam.domain.scene.TrackBox
import com.presetcam.domain.scene.TrackState
import com.presetcam.domain.scene.shiftFrom
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The three smart camera features; each can be turned off in Settings. */
data class SmartCameraSettings(
    val tapToTrack: Boolean = true,
    val sceneSuggestions: Boolean = true,
    val groupPortrait: Boolean = true,
)

/** Smart camera settings, in their own store so the shared settings model and its schema stay as they are. */
class SmartCameraStore(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<SmartCameraSettings> = dataStore.data.map { prefs ->
        SmartCameraSettings(
            tapToTrack = prefs[TAP_TO_TRACK] ?: true,
            sceneSuggestions = prefs[SCENE_SUGGESTIONS] ?: true,
            groupPortrait = prefs[GROUP_PORTRAIT] ?: true,
        )
    }

    suspend fun update(transform: (SmartCameraSettings) -> SmartCameraSettings) {
        dataStore.edit { prefs ->
            val current = SmartCameraSettings(
                tapToTrack = prefs[TAP_TO_TRACK] ?: true,
                sceneSuggestions = prefs[SCENE_SUGGESTIONS] ?: true,
                groupPortrait = prefs[GROUP_PORTRAIT] ?: true,
            )
            val next = transform(current)
            prefs[TAP_TO_TRACK] = next.tapToTrack
            prefs[SCENE_SUGGESTIONS] = next.sceneSuggestions
            prefs[GROUP_PORTRAIT] = next.groupPortrait
        }
    }

    private companion object {
        val TAP_TO_TRACK: Preferences.Key<Boolean> = booleanPreferencesKey("tap_to_track")
        val SCENE_SUGGESTIONS: Preferences.Key<Boolean> = booleanPreferencesKey("scene_suggestions")
        val GROUP_PORTRAIT: Preferences.Key<Boolean> = booleanPreferencesKey("group_portrait")
    }
}

/** Camera facts the smart camera needs to place metering regions and judge face distances. */
data class SmartMeteringCaps(
    val activeArray: SensorRect,
    val maxAfRegions: Int,
    val maxAeRegions: Int,
    /** The camera offers face-priority metering, tuned by the maker for faces. */
    val facePriority: Boolean,
    val lens: LensGeometry,
)

/** One camera reading for the smart camera, a few times a second. */
data class SensorFrame(
    val crop: SensorRect?,
    val zoomRatio: Float,
    val faces: List<FaceBox>,
    val focusDiopters: Float?,
    val focalMm: Float?,
    val aperture: Float?,
    val afState: Int?,
) {
    val afSettled: Boolean
        get() = afState == CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED || afState == CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED

    companion object {
        fun from(result: TotalCaptureResult): SensorFrame {
            val crop = result.get(CaptureResult.SCALER_CROP_REGION)?.let { SensorRect(it.left, it.top, it.right, it.bottom) }
            val zoom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) result.get(CaptureResult.CONTROL_ZOOM_RATIO) ?: 1f else 1f
            val faces = result.get(CaptureResult.STATISTICS_FACES)?.map { face ->
                FaceBox(SensorRect(face.bounds.left, face.bounds.top, face.bounds.right, face.bounds.bottom), face.score)
            }.orEmpty()
            return SensorFrame(
                crop = crop,
                zoomRatio = zoom,
                faces = faces,
                focusDiopters = result.get(CaptureResult.LENS_FOCUS_DISTANCE),
                focalMm = result.get(CaptureResult.LENS_FOCAL_LENGTH),
                aperture = result.get(CaptureResult.LENS_APERTURE),
                afState = result.get(CaptureResult.CONTROL_AF_STATE),
            )
        }
    }
}

/** Where the smart camera points focus and exposure instead of the camera's own choice. */
sealed interface MeteringOverride {
    /** Follow a tracked subject: continuous focus and exposure on [region]. */
    data class Track(val region: SensorRect) : MeteringOverride

    /** A group: exposure on every face; focus on the faces, or held at [pinDiopters]. */
    data class Group(
        val afRegion: SensorRect,
        val aeRegions: List<SensorRect>,
        val pinDiopters: Float?,
        val facePriority: Boolean,
    ) : MeteringOverride
}

/** What the camera screen is doing, as far as the smart camera cares. */
data class SmartContext(
    val onScreen: Boolean = false,
    val photo: Boolean = false,
    val video: Boolean = false,
    val recording: Boolean = false,
    /** Pro photo or pro video: the photographer is in charge, so no suggestions. */
    val pro: Boolean = false,
    /** Smart Auto already picks settings for the scene, so no suggestions. */
    val smartAuto: Boolean = false,
    val backCamera: Boolean = true,
    val presetId: String = "",
    /** Focus is automatic (manual or infinity focus leaves the lens alone). */
    val focusAuto: Boolean = true,
    /** A vendor extension or slow-motion session: metering can't be steered. */
    val restrictedSession: Boolean = false,
    val busy: Boolean = false,
    /** Ids of presets that exist, so a suggestion never points at a deleted one. */
    val presetIds: Set<String> = emptySet(),
)

/** The tracking box on screen, normalised to the viewfinder. */
data class TrackingUi(val box: TrackBox, val state: TrackState, val confident: Boolean)

/** A group the camera is looking after, for the chip. */
data class GroupUi(val faces: Int, val status: GroupStatus)

/**
 * Smart camera (ledger 7.13): tap to track, scene suggestions and group portraits.
 *
 * Nothing here opens a camera stream: tracking and labelling read viewfinder bitmaps (as Smart
 * Auto and the histogram already do), faces come from the camera's own detector in each capture
 * result, and focus and exposure are steered through Camera2 metering regions on the running
 * session ([CameraEngine.setMeteringOverride]). So every capture path, look and extension stays
 * exactly as it was.
 *
 * - Tap to track: a tap on a subject starts a template tracker on ~160 px wide frames ten times
 *   a second; continuous autofocus and exposure follow the box. Tap the box to stop, tap
 *   elsewhere to pick another subject. A hidden subject keeps the last focus while the whole
 *   frame is searched for about three seconds.
 * - Scene suggestions: about once a second an on-device ML Kit labeller and the face detector
 *   classify the scene; a steady result offers the matching preset on a chip. Never applied on
 *   its own.
 * - Group portraits: two or more faces get face-priority exposure, and focus held between the
 *   nearest and farthest face when they are spread in depth (see [GroupPortrait]).
 */
class SmartCameraController(
    private val store: SmartCameraStore,
    private val engine: CameraEngine,
    private val diagnostics: DiagnosticsLog,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val trackLock = Mutex()
    private val tracker = TemplateTracker()
    private val finder = SubjectFinder()
    // What the object detector last said about the tracked subject (guarded by trackLock).
    private var trackedId: Int? = null
    private var subjectSize: Pair<Float, Float>? = null
    @Volatile private var finderBusy = false
    // Bumped on every start and stop, so a detection that finishes late can't touch a newer track.
    @Volatile private var trackGen = 0
    private val groupPortrait = GroupPortrait()
    private val recognizer = SceneRecognizer()
    private val labeler: ImageLabeler by lazy {
        ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(LABEL_FLOOR).build())
    }

    val settings: StateFlow<SmartCameraSettings> = store.settings.stateIn(scope, SharingStarted.Eagerly, SmartCameraSettings())

    private val screen = MutableStateFlow(SmartContext())

    private val _tracking = MutableStateFlow<TrackingUi?>(null)
    val tracking: StateFlow<TrackingUi?> = _tracking.asStateFlow()

    private val _group = MutableStateFlow<GroupUi?>(null)
    val group: StateFlow<GroupUi?> = _group.asStateFlow()

    private val _scene = MutableStateFlow<SmartScene?>(null)
    /** The scene whose preset is on offer; null when nothing is. */
    val scene: StateFlow<SmartScene?> = _scene.asStateFlow()

    private var caps: SmartMeteringCaps? = null
    private var capsEpoch = -1
    private var lastTrackRegion: TrackBox? = null
    private var lastTrackMeterAt = 0L
    private var appliedGroup: GroupPlan? = null
    private var groupAppliedAt = 0L
    private var groupPausedUntil = 0L
    private var groupInFlight = false

    init {
        scope.launch {
            engine.meteringEpoch.collect {
                // A new session dropped any override: start over without touching the camera.
                trackLock.withLock { tracker.stop() }
                _tracking.value = null
                resetGroup()
            }
        }
        scope.launch { engine.sensorFrame.collect { frame -> if (frame != null) onSensorFrame(frame) } }
    }

    fun setContext(context: SmartContext) {
        val before = screen.value
        screen.value = context
        if (!canTrack(context) && _tracking.value != null) stopTracking()
        if (!canGroup(context) && appliedGroup != null) clearGroup()
        if (!canSuggest(context) || before.backCamera != context.backCamera || before.presetId != context.presetId) {
            recognizer.clear()
            _scene.value = null
        }
    }

    fun updateSettings(transform: (SmartCameraSettings) -> SmartCameraSettings) {
        scope.launch { store.update(transform) }
    }

    // ---------------------------------------------------------------- tap to track

    /** Whether a viewfinder tap should go to [onTap] instead of plain tap to focus. */
    val wantsTaps: Boolean get() = settings.value.tapToTrack && canTrack(screen.value)

    /**
     * A tap at ([x], [y]) on a viewfinder of [viewWidth] x [viewHeight] px. [frame] is the
     * viewfinder bitmap; [toBuffer] maps view pixels to the preview buffer (PreviewView's metering
     * point factory; call on the main thread). Returns true when the tap was handled (tracking
     * started, or the tracking box was tapped to stop); false means "do a normal tap focus".
     */
    suspend fun onTap(frame: Bitmap?, x: Float, y: Float, viewWidth: Int, viewHeight: Int, toBuffer: (Float, Float) -> PointF?): Boolean {
        noteManualFocus()
        if (frame == null || viewWidth <= 0 || viewHeight <= 0 || !wantsTaps) {
            frame?.recycle()
            return false
        }
        val nx = x / viewWidth
        val ny = y / viewHeight
        val current = _tracking.value
        if (current != null && nx in current.box.left..current.box.right && ny in current.box.top..current.box.bottom) {
            frame.recycle()
            stopTracking()
            return true
        }
        val luma = withContext(Dispatchers.Default) { toLuma(frame, recycle = false) }
        val box = TrackBox(nx, ny, START_BOX, START_BOX * luma.width / luma.height)
        val gen = ++trackGen
        val started = trackLock.withLock {
            trackedId = null
            subjectSize = null
            withContext(Dispatchers.Default) { tracker.start(luma, box) }
        }
        if (!started) {
            // Too little detail to follow (sky, a plain wall): an ordinary tap focus is right.
            frame.recycle()
            if (current != null) stopTracking()
            return false
        }
        val trackBox = tracker.box()
        val override = trackOverride(trackBox, viewWidth, viewHeight, toBuffer)
        val epoch = engine.meteringEpoch.value
        if (override == null || !engine.setMeteringOverride(override, epoch, waitForLock = true)) {
            frame.recycle()
            trackLock.withLock { tracker.stop() }
            _tracking.value = null
            return false
        }
        lastTrackRegion = trackBox
        lastTrackMeterAt = SystemClock.elapsedRealtime()
        _tracking.value = TrackingUi(trackBox, TrackState.TRACKING, confident = true)
        // The box starts at once on the tapped spot; the object detector then fits it to the whole
        // subject under the finger (R 1.23.14), without holding up the tap.
        finderBusy = true
        scope.launch {
            try {
                val subject = SubjectMatch.at(finder.find(frame), nx, ny)
                if (subject != null) {
                    trackLock.withLock {
                        if (tracker.isActive && trackGen == gen) {
                            trackedId = subject.id
                            subjectSize = subject.box.w to subject.box.h
                            withContext(Dispatchers.Default) { tracker.reanchor(luma, subject.box) }
                        }
                    }
                }
            } finally {
                frame.recycle()
                finderBusy = false
            }
        }
        diagnostics.event(TAG, "Tracking started at ${"%.2f".format(nx)}, ${"%.2f".format(ny)}")
        return true
    }

    /** One viewfinder frame while tracking (up to about 30 a second). Recycles [frame]. */
    suspend fun onTrackingFrame(frame: Bitmap, viewWidth: Int, viewHeight: Int, toBuffer: (Float, Float) -> PointF?) {
        if (_tracking.value == null) {
            frame.recycle()
            return
        }
        val luma = withContext(Dispatchers.Default) { toLuma(frame, recycle = false) }
        val result = trackLock.withLock {
            if (!tracker.isActive) {
                frame.recycle()
                return
            }
            withContext(Dispatchers.Default) { tracker.update(luma) }
        }
        // The object detector checks the track whenever it is free (it runs beside the fast
        // template tracker, which moves the box every frame): it keeps the box on the subject as it
        // turns, changes size or walks behind something, and fits the box to it (R 1.23.14).
        if (result.state != TrackState.LOST && !finderBusy) {
            finderBusy = true
            val gen = trackGen
            scope.launch {
                try {
                    val subjects = finder.find(frame)
                    trackLock.withLock { if (trackGen == gen) withContext(Dispatchers.Default) { followSubject(subjects, luma) } }
                } finally {
                    frame.recycle()
                    finderBusy = false
                }
            }
        } else {
            frame.recycle()
        }
        if (result.state == TrackState.LOST) {
            diagnostics.event(TAG, "Tracking lost")
            stopTracking()
            return
        }
        val shown = shownBox(result.box)
        _tracking.value = TrackingUi(shown, result.state, result.confident)
        if (!result.confident) return
        val now = SystemClock.elapsedRealtime()
        val previous = lastTrackRegion
        val moved = previous == null || shown.shiftFrom(previous) >= METER_SHIFT
        if (!moved && now - lastTrackMeterAt < METER_REFRESH_MS) return
        val override = trackOverride(shown, viewWidth, viewHeight, toBuffer) ?: return
        // Skip this update rather than wait if the camera is busy; the next frame tries again.
        if (engine.setMeteringOverride(override, engine.meteringEpoch.value, waitForLock = false)) {
            lastTrackRegion = shown
            lastTrackMeterAt = now
        }
    }

    /** The tracker's box at the subject's own size when the detector knows it. Call under [trackLock] or accept a stale size. */
    private fun shownBox(box: TrackBox): TrackBox = subjectSize?.let { (w, h) -> TrackBox(box.cx, box.cy, w, h) } ?: box

    /** Puts the track back on the subject the detector sees (call under [trackLock]). */
    private fun followSubject(subjects: List<Subject>, luma: LumaFrame) {
        if (!tracker.isActive) return
        val current = tracker.box()
        val subject = SubjectMatch.follow(subjects, trackedId, shownBox(current)) ?: return
        trackedId = subject.id ?: trackedId
        val oldSize = subjectSize
        subjectSize = subject.box.w to subject.box.h
        val off = kotlin.math.hypot(subject.box.cx - current.cx, subject.box.cy - current.cy)
        val sizeNow = kotlin.math.sqrt(subject.box.w * subject.box.h)
        val sizeWas = oldSize?.let { kotlin.math.sqrt(it.first * it.second) } ?: sizeNow
        val drifted = off > REANCHOR_SHIFT * maxOf(current.w, current.h)
        val resized = sizeNow > sizeWas * RESIZE_RATIO || sizeNow < sizeWas / RESIZE_RATIO
        if (tracker.state == TrackState.SEARCHING || drifted || resized) tracker.reanchor(luma, subject.box)
    }

    fun stopTracking() {
        if (_tracking.value == null && !tracker.isActive) return
        _tracking.value = null
        lastTrackRegion = null
        trackGen++
        scope.launch {
            trackLock.withLock {
                tracker.stop()
                trackedId = null
                subjectSize = null
            }
            engine.setMeteringOverride(null, engine.meteringEpoch.value, waitForLock = true)
        }
    }

    private fun canTrack(c: SmartContext): Boolean = c.onScreen && (c.photo || c.video) && c.focusAuto && !c.restrictedSession

    private fun trackOverride(box: TrackBox, viewWidth: Int, viewHeight: Int, toBuffer: (Float, Float) -> PointF?): MeteringOverride.Track? {
        val crop = engine.sensorFrame.value?.crop ?: capsNow()?.activeArray ?: return null
        val aspect = engine.previewBufferAspect() ?: return null
        val xs = FloatArray(4)
        val ys = FloatArray(4)
        val corners = arrayOf(box.left to box.top, box.right to box.top, box.left to box.bottom, box.right to box.bottom)
        for ((i, c) in corners.withIndex()) {
            val p = toBuffer(c.first.coerceIn(0f, 1f) * viewWidth, c.second.coerceIn(0f, 1f) * viewHeight) ?: return null
            // PreviewView answers (2, 2) while it has no transform yet.
            if (p.x !in -0.5f..1.5f || p.y !in -0.5f..1.5f) return null
            xs[i] = p.x
            ys[i] = p.y
        }
        return MeteringOverride.Track(MeteringMath.region(xs, ys, crop, aspect))
    }

    // ---------------------------------------------------------------- group portraits

    private fun canGroup(c: SmartContext): Boolean =
        settings.value.groupPortrait && c.onScreen && c.photo && c.focusAuto && !c.restrictedSession && !c.busy

    fun noteManualFocus() {
        groupPausedUntil = SystemClock.elapsedRealtime() + GROUP_PAUSE_AFTER_TAP_MS
        if (appliedGroup != null) clearGroup()
    }

    private fun onSensorFrame(frame: SensorFrame) {
        val c = screen.value
        if (!canGroup(c) || _tracking.value != null || SystemClock.elapsedRealtime() < groupPausedUntil) {
            if (appliedGroup != null) clearGroup()
            return
        }
        val k = capsNow() ?: return
        val reading = GroupReading(frame.faces, frame.zoomRatio, frame.focalMm, frame.aperture, frame.focusDiopters, frame.afSettled)
        val plan = groupPortrait.update(reading, k.lens, k.maxAeRegions, frame.crop ?: k.activeArray)
        if (plan == null) {
            if (appliedGroup != null) clearGroup()
            return
        }
        _group.value = GroupUi(plan.faceCount, plan.status)
        val now = SystemClock.elapsedRealtime()
        val previous = appliedGroup
        val changed = previous == null ||
            previous.pinDiopters != plan.pinDiopters ||
            previous.faceCount != plan.faceCount ||
            regionMoved(previous.afRegion, plan.afRegion) ||
            now - groupAppliedAt > GROUP_REFRESH_MS
        if (!changed || groupInFlight) return
        val override = MeteringOverride.Group(plan.afRegion, plan.aeRegions, plan.pinDiopters, k.facePriority)
        groupInFlight = true
        scope.launch {
            try {
                if (engine.setMeteringOverride(override, engine.meteringEpoch.value, waitForLock = false) && _group.value != null) {
                    if (previous == null) diagnostics.event(TAG, "Group portrait: ${plan.faceCount} faces, ${plan.status}")
                    appliedGroup = plan
                    groupAppliedAt = now
                }
            } finally {
                groupInFlight = false
            }
        }
    }

    private fun regionMoved(a: SensorRect, b: SensorRect): Boolean {
        val size = maxOf(a.width, b.width, 1)
        return abs(a.centerX - b.centerX) > size * 0.15f || abs(a.centerY - b.centerY) > size * 0.15f || abs(a.width - b.width) > size * 0.2f
    }

    private fun clearGroup() {
        val wasApplied = appliedGroup != null
        resetGroup()
        if (wasApplied && _tracking.value == null) {
            scope.launch { engine.setMeteringOverride(null, engine.meteringEpoch.value, waitForLock = true) }
        }
    }

    private fun resetGroup() {
        groupPortrait.reset()
        appliedGroup = null
        _group.value = null
    }

    // ---------------------------------------------------------------- scene suggestions

    /** Whether the screen should sample frames for [onSceneFrame]. */
    fun canSuggest(c: SmartContext = screen.value): Boolean =
        settings.value.sceneSuggestions && c.onScreen && c.photo && c.backCamera && !c.pro && !c.smartAuto && !c.recording && !c.busy

    /** One viewfinder frame for scene recognition (about once a second). Recycles [frame]. */
    suspend fun onSceneFrame(frame: Bitmap) {
        val small = withContext(Dispatchers.Default) {
            val w = SCENE_WIDTH
            val h = (frame.height * w / frame.width.toFloat()).toInt().coerceAtLeast(1)
            val s = frame.scale(w, h, filter = true)
            if (s !== frame) frame.recycle()
            s
        }
        val labels = label(small)
        small.recycle()
        val c = screen.value
        if (!canSuggest(c)) return
        val sensor = engine.sensorFrame.value
        val width = (sensor?.crop?.width ?: capsNow()?.activeArray?.width ?: 0).coerceAtLeast(1)
        val faces = sensor?.faces.orEmpty().filter { it.score >= GroupPortrait.MIN_SCORE }
        val hint = FaceHint(faces.size, faces.maxOfOrNull { it.rect.width.toFloat() / width } ?: 0f)
        val scene = SceneTaxonomy.classify(labels, hint)?.takeIf { it.presetId in c.presetIds && !it.fits(c.presetId) }
        _scene.value = recognizer.offer(scene, SystemClock.elapsedRealtime())
    }

    /** The photographer took the suggestion (the screen selects the preset). */
    fun acceptScene() {
        recognizer.accept(SystemClock.elapsedRealtime())
        _scene.value = null
    }

    fun dismissScene() {
        recognizer.dismiss(SystemClock.elapsedRealtime())
        _scene.value = null
    }

    private suspend fun label(bitmap: Bitmap): List<SceneLabelHit> {
        // Making the labeler loads ML Kit's model: 411 ms of the main thread at start-up (R-063).
        val client = withContext(Dispatchers.Default) { labeler }
        // process() reads ML Kit's files on the calling thread: four disk reads on the main
        // thread per scene check, caught by MainThreadStrictModeTest. The result still arrives on main.
        return withContext(Dispatchers.Default) { suspendCancellableCoroutine { cont -> labelWith(client, bitmap, cont) } }
    }

    private fun labelWith(client: ImageLabeler, bitmap: Bitmap, cont: CancellableContinuation<List<SceneLabelHit>>) {
        client.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { labels -> if (cont.isActive) cont.resume(labels.map { SceneLabelHit(it.text, it.confidence) }) }
            .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
    }

    // ---------------------------------------------------------------- shared

    private fun capsNow(): SmartMeteringCaps? {
        val epoch = engine.meteringEpoch.value
        if (capsEpoch != epoch || caps == null) {
            caps = engine.smartMeteringCaps()
            capsEpoch = epoch
        }
        return caps
    }

    /** A small grey copy of [frame] for the tracker; recycles [frame] unless [recycle] is false. */
    private fun toLuma(frame: Bitmap, recycle: Boolean = true): LumaFrame {
        val w = TRACK_WIDTH
        val h = (frame.height * w / frame.width.toFloat()).toInt().coerceAtLeast(2)
        val small = frame.scale(w, h, filter = true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        if (small !== frame) small.recycle()
        if (recycle) frame.recycle()
        return LumaFrame.fromArgb(pixels, w, h)
    }

    private companion object {
        const val TAG = "SmartCamera"
        const val TRACK_WIDTH = 160
        /** The detector moves the track when it sits this many box sizes away from the subject. */
        const val REANCHOR_SHIFT = 0.3f
        /** ... or when the subject's size changed by more than this factor. */
        const val RESIZE_RATIO = 1.25f
        const val SCENE_WIDTH = 320
        /** Tapped box side as a share of the viewfinder width. */
        const val START_BOX = 0.16f
        /** Move the metering region when the box moved this share of its size... */
        const val METER_SHIFT = 0.12f
        /** ...or at least this often while the subject is matched. */
        const val METER_REFRESH_MS = 1_000L
        const val GROUP_REFRESH_MS = 2_000L
        /** A tap hands focus to the photographer for a while, as the camera's own tap focus does. */
        const val GROUP_PAUSE_AFTER_TAP_MS = 6_000L
        const val LABEL_FLOOR = 0.5f
    }
}
