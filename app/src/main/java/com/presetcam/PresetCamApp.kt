package com.presetcam

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.presetcam.camera.CameraEngine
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
import com.presetcam.diagnostics.DiagnosticsLog

private val Context.presetStore: DataStore<Preferences> by preferencesDataStore(name = "presets")
private val Context.sessionStore: DataStore<Preferences> by preferencesDataStore(name = "session")
private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")
private val Context.proVideoStore: DataStore<Preferences> by preferencesDataStore(name = "pro_video")
private val Context.smartCameraStore: DataStore<Preferences> by preferencesDataStore(name = "smart_camera")

/** Manual dependency container. Replace with Hilt once there are several feature modules. */
class AppContainer(context: Context) {
    val diagnostics: DiagnosticsLog = DiagnosticsLog(context)
    val presetRepository: PresetRepository = PresetRepository(context.presetStore)
    val sessionStateRepository: SessionStateRepository = SessionStateRepository(context.sessionStore)
    val settingsRepository: SettingsRepository = SettingsRepository(context.settingsStore)
    val cameraEngine: CameraEngine = CameraEngine(context, diagnostics)
    val locationTagger: LocationTagger = LocationTagger(context)
    val sceneSensors: SceneSensors = SceneSensors(context)
    val deviceStatus: DeviceStatus = DeviceStatus(context, androidx.core.content.ContextCompat.getMainExecutor(context))
    val configTransfer: ConfigTransfer = ConfigTransfer(context.contentResolver, presetRepository, settingsRepository, diagnostics)
    val appExtractor: AppExtractor = AppExtractor(context.applicationContext, settingsRepository, diagnostics)
    val proVideoRepository: ProVideoRepository = ProVideoRepository(context.proVideoStore)
    val proVideo: ProVideoController = ProVideoController(context.applicationContext, proVideoRepository, cameraEngine, diagnostics)
    val smartCamera: SmartCameraController = SmartCameraController(SmartCameraStore(context.smartCameraStore), cameraEngine, diagnostics)
}

class PresetCamApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.diagnostics.install()
    }
}
