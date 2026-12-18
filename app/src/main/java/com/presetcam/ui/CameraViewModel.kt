package com.presetcam.ui

import android.net.Uri
import androidx.camera.core.MeteringPoint
import androidx.camera.core.Preview
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.presetcam.AppContainer
import com.presetcam.camera.ActiveSession
import com.presetcam.camera.ApplyResult
import com.presetcam.camera.CameraEngine
import com.presetcam.camera.CaptureOutcome
import com.presetcam.camera.LensFacing
import com.presetcam.camera.Live3AState
import com.presetcam.camera.RecordingState
import com.presetcam.data.AppExtractor
import com.presetcam.data.ConfigTransfer
import com.presetcam.data.PresetRepository
import com.presetcam.data.SavedSession
import com.presetcam.data.SessionStateRepository
import com.presetcam.data.SettingsRepository
import com.presetcam.data.TransferResult
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ExposurePlan
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.Look
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.settings.AssistantSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.presetcam.diagnostics.DiagnosticsCounts
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.data.PresetCodec
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Editable state owned by the ViewModel; everything else in [CameraUiState] is derived. */
private data class EditState(
    val selectedPresetId: String,
    val working: CameraPreset,
    val mode: ShootingMode,
    val facing: LensFacing = LensFacing.BACK,
    val busy: Boolean = false,
    val lastCapture: Uri? = null,
    val message: String? = null,
    val editorOpen: Boolean = false,
    val countdown: Int? = null,
    val captureFlash: Long = 0L,
)

private data class DeviceState(
    val capabilities: CameraCapabilities?,
    val ready: Boolean,
    val hasFront: Boolean,
)

data class CameraUiState(
    val presets: List<CameraPreset>,
    /** Presets that fit the current camera (back/front) and photo-vs-video mode, for the strip. */
    val visiblePresets: List<CameraPreset>,
    val selectedPresetId: String,
    val working: CameraPreset,
    val mode: ShootingMode,
    val availableModes: List<ShootingMode>,
    val isModified: Boolean,
    val plan: ExposurePlan?,
    val capabilities: CameraCapabilities?,
    val assistant: AssistantSettings,
    val active: ActiveSession?,
    val facing: LensFacing,
    val hasFrontCamera: Boolean,
    val busy: Boolean,
    val lastCapture: Uri?,
    val message: String?,
    val editorOpen: Boolean,
    val cameraReady: Boolean,
    val countdown: Int?,
    /** Changes on every successful photo, to drive the capture blink. */
    val captureFlash: Long,
)

/** The inputs of one camera session update; equal values never re-apply. */
private data class SessionRequest(
    val plan: ExposurePlan,
    /** Changes when the GPU filter failed, forcing a rebind without it. */
    val gpuFailures: Int,
    /** Bumped to force a rebind after the viewfinder stopped streaming or a stream was refused. */
    val recovery: Int,
    val facing: LensFacing,
    val assistant: AssistantSettings,
    val capabilities: CameraCapabilities,
)

class CameraViewModel(
    private val presetRepository: PresetRepository,
    private val sessionRepository: SessionStateRepository,
    private val settingsRepository: SettingsRepository,
    private val transfer: ConfigTransfer,
    private val extractor: AppExtractor,
    private val engine: CameraEngine,
    private val diagnostics: DiagnosticsLog,
) : ViewModel() {

    private val edit = MutableStateFlow(EditState(DefaultPresets.DAILY.id, DefaultPresets.DAILY, ShootingMode.PHOTO))
    private val device = MutableStateFlow(DeviceState(capabilities = null, ready = false, hasFront = false))
    private var timerJob: Job? = null

    val presets: StateFlow<List<CameraPreset>> = presetRepository.presets
        .stateIn(viewModelScope, SharingStarted.Eagerly, DefaultPresets.ALL)

    val assistant: StateFlow<AssistantSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AssistantSettings())

    val live3A: StateFlow<Live3AState> = engine.live3A
    val recording: StateFlow<RecordingState> = engine.recording

    val uiState: StateFlow<CameraUiState> = combine(edit, presets, device, assistant, engine.active) { e, list, d, settings, active ->
        val stored = list.firstOrNull { it.id == e.selectedPresetId }
        val caps = d.capabilities
        val wantVideo = e.mode.isVideo
        val wantFacing = if (e.facing == LensFacing.FRONT) CameraFacing.FRONT else CameraFacing.BACK
        CameraUiState(
            presets = list,
            visiblePresets = list.filter { p ->
                (p.mode == CaptureMode.VIDEO) == wantVideo && p.facing == wantFacing || p.id == e.selectedPresetId
            },
            selectedPresetId = e.selectedPresetId,
            working = e.working,
            mode = e.mode,
            availableModes = ShootingMode.available(caps?.extensions.orEmpty()),
            isModified = stored != null && stored != e.working,
            plan = caps?.let { ExposurePlanner.plan(e.working, it, engine.autoMetering) },
            capabilities = caps,
            assistant = settings,
            active = active,
            facing = e.facing,
            hasFrontCamera = d.hasFront,
            busy = e.busy,
            lastCapture = e.lastCapture,
            message = e.message,
            editorOpen = e.editorOpen,
            cameraReady = d.ready,
            countdown = e.countdown,
            captureFlash = e.captureFlash,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialState())

    init {
        viewModelScope.launch {
            val saved = sessionRepository.load()
            if (saved != null) {
                edit.update { it.copy(selectedPresetId = saved.selectedPresetId, working = saved.working, mode = saved.mode) }
            }
            persistSession()
        }
        viewModelScope.launch {
            try {
                engine.initialize()
                val front = engine.hasCamera(LensFacing.FRONT)
                device.value = DeviceState(engine.capabilities(edit.value.facing), ready = true, hasFront = front)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail("Camera", "Camera unavailable: ${e.message.orEmpty()}", e)
            }
        }
    }

    private fun initialState() = CameraUiState(
        presets = DefaultPresets.ALL,
        visiblePresets = DefaultPresets.ALL.filter { it.mode == CaptureMode.PHOTO && it.facing == CameraFacing.BACK },
        selectedPresetId = DefaultPresets.DAILY.id,
        working = DefaultPresets.DAILY,
        mode = ShootingMode.PHOTO,
        availableModes = ShootingMode.available(emptySet()),
        isModified = false,
        plan = null,
        capabilities = null,
        assistant = AssistantSettings(),
        active = null,
        facing = LensFacing.BACK,
        hasFrontCamera = false,
        busy = false,
        lastCapture = null,
        message = null,
        editorOpen = false,
        cameraReady = false,
        countdown = null,
        captureFlash = 0L,
    )

    @OptIn(FlowPreview::class)
    private suspend fun persistSession() {
        edit.map { SavedSession(it.selectedPresetId, it.working, it.mode) }
            .distinctUntilChanged()
            .drop(1)
            .debounce(PERSIST_DEBOUNCE_MS)
            .collect { sessionRepository.save(it) }
    }

    /**
     * Keeps the camera session in sync while the viewfinder is on screen. Launched from the
     * UI's composition scope so the LifecycleOwner is never retained; leaving the screen
     * releases the camera so the next entry always binds a fresh surface.
     */
    /**
     * Keeps the camera session in step with the UI. [beforeRebind] runs on the main thread right
     * before the camera is rebound (the screen freezes the last frame there to hide the gap).
     */
    suspend fun runSession(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider, beforeRebind: () -> Unit = {}) {
        device.first { it.ready }
        try {
            combine(uiState, engine.gpuFailures, recoveryTick, engine.configFailures) { state, gpuFailures, recovery, refused ->
                val plan = state.plan
                val caps = state.capabilities
                if (plan == null || caps == null) null else SessionRequest(plan, gpuFailures, recovery + refused, state.facing, state.assistant, caps)
            }
                .distinctUntilChanged()
                .collectLatest { request ->
                    if (request == null) return@collectLatest
                    recordState(request)
                    when (val result = engine.apply(owner, surfaceProvider, request.facing, request.plan, request.assistant, request.capabilities, beforeRebind)) {
                        ApplyResult.Applied, ApplyResult.BusyRecording -> Unit
                        is ApplyResult.Rejected -> fail("Camera", result.reason)
                    }
                }
        } finally {
            engine.release()
        }
    }

    private val recoveryTick = MutableStateFlow(0)
    private var lastRecoveryMs = 0L

    /** Why the camera is not streaming, from CameraX's CameraState; null when it is fine. */
    val cameraIssue: StateFlow<String?> = engine.cameraIssue

    /**
     * The viewfinder stopped streaming while the screen is in front: rebind the camera. Rate
     * limited so a camera held by another app is not hammered.
     */
    fun recoverPreview(stalledMs: Long) {
        if (recording.value != RecordingState.Idle || engine.cameraHeldElsewhere) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastRecoveryMs < RECOVERY_MIN_INTERVAL_MS) return
        lastRecoveryMs = now
        diagnostics.warn("CameraViewModel", "Viewfinder stalled for ${stalledMs} ms; rebinding the camera")
        engine.invalidate()
        recoveryTick.update { it + 1 }
    }

    fun selectPreset(id: String) {
        if (recording.value != RecordingState.Idle) return
        val preset = presets.value.firstOrNull { it.id == id } ?: return
        val facing = if (preset.facing == CameraFacing.FRONT && device.value.hasFront) LensFacing.FRONT else LensFacing.BACK
        if (facing != edit.value.facing) device.update { it.copy(capabilities = engine.capabilities(facing)) }
        val extensions = device.value.capabilities?.extensions.orEmpty()
        val mode = ShootingMode.of(preset).takeIf { it in ShootingMode.available(extensions) } ?: ShootingMode.PHOTO
        edit.update { it.copy(selectedPresetId = id, working = mode.applyToIfNeeded(preset), mode = mode, facing = facing) }
    }

    fun setLook(look: Look) = updateWorking { it.copy(look = look) }

    /** GPU filter (saturation, black & white, grain); values apply live without a rebind. */
    fun setFilter(transform: (FilterSettings) -> FilterSettings) = updateWorking { it.copy(filter = transform(it.filter).normalized()) }

    private fun ShootingMode.applyToIfNeeded(preset: CameraPreset): CameraPreset =
        if (ShootingMode.of(preset) == this) preset else applyTo(preset)

    fun setShootingMode(mode: ShootingMode) {
        if (recording.value != RecordingState.Idle || mode == edit.value.mode) return
        cancelTimer()
        edit.update { it.copy(mode = mode, working = mode.applyTo(it.working)) }
    }

    fun updateWorking(transform: (CameraPreset) -> CameraPreset) {
        if (recording.value != RecordingState.Idle) {
            // Mode/format changes would need a rebind mid-recording; only live values may change.
            edit.update { state ->
                val next = transform(state.working)
                val rebinds = next.mode != state.working.mode || next.video != state.working.video ||
                    gpuGraded(next) != gpuGraded(state.working)
                if (rebinds) state else state.copy(working = next)
            }
            return
        }
        edit.update { it.copy(working = transform(it.working)) }
    }

    /** Whether [preset] needs the GPU stage; flipping it rebinds the camera. */
    private fun gpuGraded(preset: CameraPreset): Boolean = !FilterSupport.grade(preset, protectSkin = true).isIdentity

    fun setZoom(zoom: Float) {
        val caps = device.value.capabilities
        val clamped = if (caps != null) zoom.coerceIn(caps.minZoom, caps.maxZoom) else zoom
        updateWorking { it.copy(zoomRatio = clamped) }
    }

    fun resetWorking() {
        val stored = presets.value.firstOrNull { it.id == edit.value.selectedPresetId } ?: return
        edit.update { it.copy(working = stored, mode = ShootingMode.of(stored)) }
    }

    fun switchFacing() {
        if (recording.value != RecordingState.Idle) return
        val next = if (edit.value.facing == LensFacing.BACK) LensFacing.FRONT else LensFacing.BACK
        if (next == LensFacing.FRONT && !device.value.hasFront) return
        val caps = engine.capabilities(next)
        edit.update { state ->
            val zoom = caps?.let { state.working.zoomRatio.coerceIn(it.minZoom, it.maxZoom) } ?: 1f
            state.copy(facing = next, working = state.working.copy(zoomRatio = if (next == LensFacing.FRONT) 1f else zoom))
        }
        device.update { it.copy(capabilities = caps) }
    }

    fun updateAssistant(transform: (AssistantSettings) -> AssistantSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    fun focusAt(point: MeteringPoint) {
        viewModelScope.launch { engine.focusAt(point) }
    }

    fun openEditor() = edit.update { it.copy(editorOpen = true) }

    fun closeEditor() = edit.update { it.copy(editorOpen = false) }

    fun showMessage(text: String) = edit.update { it.copy(message = text) }

    /** Keeps the diagnostics report's "Current state" section in step with the session. */
    private fun recordState(request: SessionRequest) {
        val json = PresetCodec.json
        diagnostics.setState("Current preset (JSON)", json.encodeToString(CameraPreset.serializer(), request.plan.preset))
        diagnostics.setState("Camera Assistant settings (JSON)", json.encodeToString(AssistantSettings.serializer(), request.assistant))
        diagnostics.setState(
            "Session",
            "facing=${request.facing} mode=${edit.value.mode} gpuFailures=${request.gpuFailures}\n" +
                "plan warnings: ${request.plan.warnings.joinToString { it.describe() }.ifEmpty { "none" }}\n" +
                "lenses: ${request.capabilities.lenses.joinToString { "${it.id}=${it.zoomBase}x" }}\n" +
                "zoom ${request.capabilities.minZoom}-${request.capabilities.maxZoom}, extensions ${request.capabilities.extensions}",
        )
    }

    /** Shows [text] and saves it as an error in the diagnostics log. */
    private fun fail(area: String, text: String, error: Throwable? = null) {
        diagnostics.error(area, text, error)
        edit.update { it.copy(message = text) }
    }

    val diagnosticsCounts: StateFlow<DiagnosticsCounts> = diagnostics.counts

    /** Full AI-ready report text (for sharing); runs off the main thread. */
    suspend fun diagnosticsReport(maxChars: Int): String = withContext(Dispatchers.IO) { diagnostics.report(maxChars) }

    fun clearDiagnostics() {
        diagnostics.clear()
        edit.update { it.copy(message = "Diagnostics log cleared") }
    }

    fun dismissMessage() = edit.update { it.copy(message = null) }

    fun saveWorking() {
        viewModelScope.launch {
            presetRepository.save(edit.value.working)
            edit.update { it.copy(message = "Saved “${it.working.name}”") }
        }
    }

    fun saveWorkingAsNew(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val created = presetRepository.saveAsNew(edit.value.working, trimmed)
            edit.update { it.copy(selectedPresetId = created.id, working = created, message = "Created “$trimmed”") }
        }
    }

    fun deletePreset(id: String) {
        viewModelScope.launch {
            val name = presets.value.firstOrNull { it.id == id }?.name.orEmpty()
            presetRepository.delete(id)
            val builtIn = DefaultPresets.ALL.firstOrNull { it.id == id }
            val wasSelected = edit.value.selectedPresetId == id
            when {
                builtIn != null && wasSelected ->
                    edit.update { it.copy(working = builtIn, mode = ShootingMode.of(builtIn), message = "Reset “${builtIn.name}” to default") }
                builtIn != null -> edit.update { it.copy(message = "Reset “${builtIn.name}” to default") }
                wasSelected -> edit.update {
                    it.copy(
                        selectedPresetId = DefaultPresets.DAILY.id,
                        working = DefaultPresets.DAILY,
                        mode = ShootingMode.PHOTO,
                        message = "Deleted “$name”",
                        editorOpen = false,
                    )
                }
                else -> edit.update { it.copy(message = "Deleted “$name”") }
            }
        }
    }

    fun deleteSelected() = deletePreset(edit.value.selectedPresetId)

    fun exportAll(target: Uri) {
        viewModelScope.launch { report(transfer.exportAll(target, presets.value), "Exported") }
    }

    private val _extracting = MutableStateFlow(false)
    val extracting: StateFlow<Boolean> = _extracting.asStateFlow()

    /** Full extract: every setting, preset, look, rule, capability and the hardware probe. */
    fun exportExtract(target: Uri) {
        if (_extracting.value) return
        _extracting.value = true
        viewModelScope.launch {
            try {
                val result = extractor.extract(
                    target = target,
                    presets = presets.value,
                    back = engine.capabilities(LensFacing.BACK),
                    front = engine.capabilities(LensFacing.FRONT),
                    describe = { it.describe() },
                )
                when (result) {
                    is TransferResult.Exported -> edit.update {
                        it.copy(message = "Extracted every feature, setting and ${result.presetCount} presets")
                    }
                    else -> report(result, "Extracted")
                }
            } finally {
                _extracting.value = false
            }
        }
    }

    fun exportPreset(target: Uri, preset: CameraPreset) {
        viewModelScope.launch { report(transfer.exportPreset(target, preset), "Exported “${preset.name}”") }
    }

    fun exportDiagnostics(target: Uri) {
        viewModelScope.launch { report(transfer.exportDiagnostics(target), "Diagnostics saved") }
    }

    fun importConfig(source: Uri, applySettings: Boolean) {
        viewModelScope.launch { report(transfer.import(source, applySettings), "Imported") }
    }

    private fun report(result: TransferResult, verb: String) {
        val text = when (result) {
            is TransferResult.Exported -> if (result.presetCount > 1) "$verb ${result.presetCount} presets and settings" else verb
            is TransferResult.Imported ->
                "$verb ${result.presetCount} preset${if (result.presetCount == 1) "" else "s"}" +
                    if (result.settingsApplied) " and Camera Assistant settings" else ""
            is TransferResult.Failed -> {
                fail("Files", result.message)
                return
            }
        }
        edit.update { it.copy(message = text) }
    }

    /** Shutter press: honours the self-timer for photos; a second press cancels a running countdown. */
    fun shutter(withAudio: Boolean) {
        val state = uiState.value
        val plan = state.plan ?: return
        if (state.countdown != null) {
            cancelTimer()
            return
        }
        if (state.busy) return
        when (plan.preset.mode) {
            CaptureMode.PHOTO -> {
                val seconds = state.assistant.timerSeconds
                timerJob = viewModelScope.launch {
                    for (remaining in seconds downTo 1) {
                        edit.update { it.copy(countdown = remaining) }
                        delay(ONE_SECOND_MS)
                    }
                    edit.update { it.copy(countdown = null, busy = true) }
                    when (val outcome = engine.takePhoto(plan.preset.photoFormat)) {
                        is CaptureOutcome.Saved -> edit.update {
                            it.copy(
                                busy = false,
                                lastCapture = outcome.uris.lastOrNull() ?: it.lastCapture,
                                captureFlash = System.nanoTime(),
                                message = outcome.note ?: it.message,
                            )
                        }
                        is CaptureOutcome.Failed -> {
                            edit.update { it.copy(busy = false) }
                            fail("Capture", outcome.message)
                        }
                    }
                }
            }
            CaptureMode.VIDEO -> {
                if (recording.value is RecordingState.Recording) {
                    engine.stopRecording()
                } else if (!engine.startRecording(withAudio && plan.preset.video.audio)) {
                    fail("Recording", "Recorder is not ready")
                }
            }
        }
    }

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
        edit.update { it.copy(countdown = null, busy = false) }
    }

    override fun onCleared() {
        engine.release()
        super.onCleared()
    }

    companion object {
        private const val PERSIST_DEBOUNCE_MS = 500L
        private const val ONE_SECOND_MS = 1_000L
        private const val RECOVERY_MIN_INTERVAL_MS = 4_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CameraViewModel(
                    container.presetRepository,
                    container.sessionStateRepository,
                    container.settingsRepository,
                    container.configTransfer,
                    container.appExtractor,
                    container.cameraEngine,
                    container.diagnostics,
                )
            }
        }
    }
}
