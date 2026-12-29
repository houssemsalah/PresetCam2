package com.presetcam

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.presetcam.camera.CameraEngine
import com.presetcam.camera.CameraPowerManager
import com.presetcam.camera.CaptureExtras
import com.presetcam.camera.CameraExtrasController
import com.presetcam.camera.DeviceStatus
import com.presetcam.camera.LocationTagger
import com.presetcam.camera.ProVideoController
import com.presetcam.camera.SceneSensors
import com.presetcam.camera.SmartCameraController
import com.presetcam.camera.SmartCameraStore
import com.presetcam.data.AppExtractor
import com.presetcam.data.ConfigTransfer
import com.presetcam.data.PresetRepository
import com.presetcam.data.ProVideoRepository
import com.presetcam.data.SessionStateRepository
import com.presetcam.data.SettingsRepository
import com.presetcam.data.backup.BackupManager
import com.presetcam.data.backup.CarePreferences
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.diagnostics.recorder.CrashRecorder
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.presetStore: DataStore<Preferences> by preferencesDataStore(name = "presets", corruptionHandler = com.presetcam.data.StoreRecovery.handler())
private val Context.sessionStore: DataStore<Preferences> by preferencesDataStore(name = "session", corruptionHandler = com.presetcam.data.StoreRecovery.handler())
private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings", corruptionHandler = com.presetcam.data.StoreRecovery.handler())
private val Context.proVideoStore: DataStore<Preferences> by preferencesDataStore(name = "pro_video", corruptionHandler = com.presetcam.data.StoreRecovery.handler())
private val Context.careStore: DataStore<Preferences> by preferencesDataStore(name = "care", corruptionHandler = com.presetcam.data.StoreRecovery.handler())
private val Context.smartCameraStore: DataStore<Preferences> by preferencesDataStore(name = "smart_camera", corruptionHandler = com.presetcam.data.StoreRecovery.handler())

/** Manual dependency container. Replace with Hilt once there are several feature modules. */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext
    private val startedAt: Long = System.currentTimeMillis()
    val diagnostics: DiagnosticsLog = DiagnosticsLog(context)
    val crashRecorder: CrashRecorder = CrashRecorder.install(context.applicationContext as android.app.Application)
    val presetRepository: PresetRepository = PresetRepository(context.presetStore)
    val sessionStateRepository: SessionStateRepository = SessionStateRepository(context.sessionStore)
    val settingsRepository: SettingsRepository = SettingsRepository(context.settingsStore)
    val cameraEngine: CameraEngine = CameraEngine(context, diagnostics)
    val selfTestFiles: com.presetcam.processing.SelfTestFiles = com.presetcam.processing.SelfTestFiles(context.applicationContext)
    val locationTagger: LocationTagger = LocationTagger(context)
    val sceneSensors: SceneSensors = SceneSensors(context)
    val deviceStatus: DeviceStatus = DeviceStatus(context, androidx.core.content.ContextCompat.getMainExecutor(context))
    val configTransfer: ConfigTransfer = ConfigTransfer(context.contentResolver, presetRepository, settingsRepository, diagnostics)
    val appExtractor: AppExtractor = AppExtractor(context.applicationContext, settingsRepository, diagnostics)
    val proVideoRepository: ProVideoRepository = ProVideoRepository(context.proVideoStore)
    val proVideo: ProVideoController = ProVideoController(context.applicationContext, proVideoRepository, cameraEngine, diagnostics)

    /** Work that outlives every screen (the kept backup, battery care following its setting). */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Photos finishing behind the shutter (merge, look, tags). Owned here, not by the camera screen,
     * so pressing Back while a Night photo merges still saves it. Main thread, as the screen's was.
     */
    val captureQueue: com.presetcam.domain.capture.CaptureQueue =
        com.presetcam.domain.capture.CaptureQueue(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))
    val carePreferences: CarePreferences = CarePreferences(context.careStore)
    val backupManager: BackupManager = BackupManager(
        context.applicationContext, context.contentResolver, presetRepository, settingsRepository, proVideoRepository, carePreferences, diagnostics,
    )
    val powerManager: CameraPowerManager = CameraPowerManager(context.applicationContext, diagnostics)
    val captureExtras: CaptureExtras = CaptureExtras(context, cameraEngine, diagnostics)
    val smartCamera: SmartCameraController = SmartCameraController(SmartCameraStore(context.smartCameraStore), cameraEngine, diagnostics)
    val cameraExtras: CameraExtrasController =
        CameraExtrasController(context.applicationContext, proVideoRepository, cameraEngine, locationTagger, diagnostics)

    /** The full self-test (Settings > Diagnostics); app-wide so a run carries on as the screens change. */
    val fullTest: com.presetcam.processing.selftest.FullTestHub by lazy {
        com.presetcam.processing.selftest.FullTestHub(appContext, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), diagnostics, cameraEngine)
            .also { it.start() }
    }

    /** Battery care follows its switch; the kept backup is refreshed once per app start if something changed. */
    fun startBackgroundCare() {
        // R-051: hold a short foreground service while photos finish, so leaving the app mid-merge keeps them.
        appScope.launch(Dispatchers.Main) {
            var holding = false
            captureQueue.pending.collect { pending ->
                when (com.presetcam.domain.capture.FinishingHold.next(holding, pending)) {
                    com.presetcam.domain.capture.FinishingHold.Action.START,
                    com.presetcam.domain.capture.FinishingHold.Action.UPDATE ->
                        holding = com.presetcam.capture.FinishingPhotosService.hold(appContext, pending) || holding
                    com.presetcam.domain.capture.FinishingHold.Action.STOP -> {
                        com.presetcam.capture.FinishingPhotosService.release(appContext)
                        holding = false
                    }
                    com.presetcam.domain.capture.FinishingHold.Action.NONE -> Unit
                }
            }
        }
        appScope.launch(Dispatchers.IO) {
            val restored = com.presetcam.processing.SafeRewrite.recover(appContext, startedAt)
            if (restored > 0) diagnostics.warn("Storage", "Restored $restored photo(s) a closed app left half written")
        }
        appScope.launch {
            carePreferences.settings.map { it.powerCare }.distinctUntilChanged().collect { powerManager.enabled = it }
        }
        appScope.launch(Dispatchers.IO) {
            delay(AUTO_BACKUP_DELAY_MS)
            try {
                backupManager.refreshAutoBackup()
            } catch (e: IOException) {
                diagnostics.warn("Backup", "Kept backup refresh failed: ${e.message}")
            }
        }
    }

    private companion object {
        /** Lets the camera open first; the copy is small and written in the background. */
        const val AUTO_BACKUP_DELAY_MS = 5_000L
    }
}

class PresetCamApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        CrashRecorder.install(this)
        super.onCreate()
        container = AppContainer(this)
        container.diagnostics.install()
        container.crashRecorder.connect(container.diagnostics)
        container.startBackgroundCare()
    }
}
