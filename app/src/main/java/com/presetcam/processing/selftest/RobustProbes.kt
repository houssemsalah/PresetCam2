package com.presetcam.processing.selftest

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.presetcam.camera.DeviceStatus
import com.presetcam.camera.RecordingStopPolicy
import com.presetcam.camera.SmartCameraSettings
import com.presetcam.camera.SmartCameraStore
import com.presetcam.data.PresetCodec
import com.presetcam.data.PresetRepository
import com.presetcam.data.ProVideoRepository
import com.presetcam.data.SavedSession
import com.presetcam.data.SessionStateRepository
import com.presetcam.data.SettingsRepository
import com.presetcam.data.StoreRecovery
import com.presetcam.data.backup.CarePreferences
import com.presetcam.data.backup.CareSettings
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.extras.CameraExtras
import com.presetcam.domain.selftest.DamagedOpen
import com.presetcam.domain.selftest.FullTestPlan
import com.presetcam.domain.selftest.JsonTweak
import com.presetcam.domain.selftest.RoundTrip
import com.presetcam.domain.selftest.SettingsProbe
import com.presetcam.domain.selftest.StorageProbe
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.video.ProVideoSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File

/**
 * The settings stores, each on a throwaway file in the cache, opened the way the app opens its own
 * (same corruption handling, same repository code). Closing the store's scope and opening a new one
 * on the same file is what a restart does to it. The person's real settings are never read or written.
 */
class RobustSettingsProbe(private val context: Context) : SettingsProbe {
    override val stores: List<String> = FullTestPlan.SETTINGS_STORES.map { it.first }

    private val dir: File get() = File(context.cacheDir, "selftest-restart").apply { mkdirs() }

    private fun file(store: String) = File(dir, "$store.preferences_pb")

    /** One open store; [close] waits until DataStore lets go of the file, so the next open is a fresh read. */
    private class Opened(val store: DataStore<Preferences>, private val job: Job) {
        suspend fun close() {
            job.cancel()
            job.join()
        }
    }

    private fun open(store: String): Opened {
        val job = Job()
        val ds = PreferenceDataStoreFactory.create(
            corruptionHandler = StoreRecovery.handler(),
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { file(store) },
        )
        return Opened(ds, job)
    }

    private suspend fun <T> session(store: String, block: suspend (DataStore<Preferences>) -> T): T {
        val o = open(store)
        try {
            return block(o.store)
        } finally {
            o.close()
        }
    }

    override suspend fun roundTrip(store: String): RoundTrip = withContext(Dispatchers.IO) {
        file(store).delete()
        try {
            // What the app holds just after saving is the baseline: a value the app corrects as it
            // saves (a zebra level below the lowest allowed) is the app's choice, not a lost setting.
            val written = session(store) { ds ->
                write(store, ds)
                read(store, ds)
            }
            val read = session(store) { ds -> read(store, ds) }
            RoundTrip(written, read)
        } catch (e: Exception) {
            RoundTrip(null, null, "${e.javaClass.simpleName}: ${e.message}")
        } finally {
            file(store).delete()
        }
    }

    override suspend fun damaged(store: String): DamagedOpen = withContext(Dispatchers.IO) {
        val f = file(store)
        try {
            f.writeBytes(ByteArray(GARBAGE) { (it * 37 + 11).toByte() })
            session(store) { ds -> read(store, ds) }
            DamagedOpen(opened = true)
        } catch (e: Exception) {
            DamagedOpen(opened = false, error = "${e.javaClass.simpleName}: ${e.message}")
        } finally {
            f.delete()
        }
    }

    /** Every field of a serializable settings object changed; when that no longer decodes, only its switches. */
    private fun <T> changed(ser: KSerializer<T>, base: T): T {
        val obj = PresetCodec.json.encodeToJsonElement(ser, base).jsonObject
        val all = JsonTweak.changeEvery(obj).first
        return runCatching { PresetCodec.json.decodeFromJsonElement(ser, all) }.getOrElse {
            val switches = JsonObject(obj.mapValues { (_, v) -> if (v is JsonPrimitive && !v.isString && (v.content == "true" || v.content == "false")) JsonPrimitive(v.content != "true") else v })
            runCatching { PresetCodec.json.decodeFromJsonElement(ser, switches) }.getOrDefault(base)
        }
    }

    private fun <T> json(ser: KSerializer<T>, v: T): JsonObject = PresetCodec.json.encodeToJsonElement(ser, v).jsonObject

    private fun smartJson(s: SmartCameraSettings) = buildJsonObject {
        put("tapToTrack", s.tapToTrack)
        put("sceneSuggestions", s.sceneSuggestions)
        put("groupPortrait", s.groupPortrait)
    }

    private val sessionPreset get() = DefaultPresets.ALL.getOrElse(SESSION_PRESET) { DefaultPresets.ALL.last() }

    private fun sessionJson(s: SavedSession?) = buildJsonObject {
        put("selected", s?.selectedPresetId)
        put("mode", s?.mode?.name)
        s?.let { put("working", PresetCodec.json.parseToJsonElement(PresetCodec.encodePreset(it.working))) }
    }

    /** Writes changed settings as the app would; returns what was written. */
    private suspend fun write(store: String, ds: DataStore<Preferences>): JsonObject = when (store) {
        "settings" -> {
            val repo = SettingsRepository(ds)
            // As at app start: the first read runs the stored-settings migrations.
            val start = repo.settings.first()
            val want = changed(AssistantSettings.serializer(), start)
            repo.replace(want)
            json(AssistantSettings.serializer(), want)
        }
        "session" -> {
            val repo = SessionStateRepository(ds)
            val p = sessionPreset
            val s = SavedSession(p.id, p.copy(zoomRatio = SESSION_ZOOM), ShootingMode.PRO)
            repo.save(s)
            sessionJson(s)
        }
        "pro_video" -> {
            val repo = ProVideoRepository(ds)
            val v = changed(ProVideoSettings.serializer(), repo.settings.first())
            val e = changed(CameraExtras.serializer(), repo.extras.first())
            repo.update { v }
            repo.updateExtras { e }
            buildJsonObject { put("video", json(ProVideoSettings.serializer(), v)); put("extras", json(CameraExtras.serializer(), e)) }
        }
        "smart_camera" -> {
            val repo = SmartCameraStore(ds)
            val s = repo.settings.first().let { SmartCameraSettings(tapToTrack = !it.tapToTrack, sceneSuggestions = !it.sceneSuggestions, groupPortrait = !it.groupPortrait) }
            repo.update { s }
            smartJson(s)
        }
        "care" -> {
            val repo = CarePreferences(ds)
            val c = changed(CareSettings.serializer(), repo.current())
            repo.update { c }
            json(CareSettings.serializer(), c)
        }
        "presets" -> {
            val repo = PresetRepository(ds)
            val made = repo.saveAsNew(sessionPreset.copy(zoomRatio = SESSION_ZOOM), PRESET_NAME)
            buildJsonObject { put("preset", PresetCodec.json.parseToJsonElement(PresetCodec.encodePreset(made))) }
        }
        else -> error("Unknown store $store")
    }

    /** Reads the store back as the app would after a restart. */
    private suspend fun read(store: String, ds: DataStore<Preferences>): JsonObject = when (store) {
        "settings" -> json(AssistantSettings.serializer(), SettingsRepository(ds).settings.first())
        "session" -> sessionJson(SessionStateRepository(ds).load())
        "pro_video" -> ProVideoRepository(ds).let { r ->
            buildJsonObject { put("video", json(ProVideoSettings.serializer(), r.settings.first())); put("extras", json(CameraExtras.serializer(), r.extras.first())) }
        }
        "smart_camera" -> smartJson(SmartCameraStore(ds).settings.first())
        "care" -> json(CareSettings.serializer(), CarePreferences(ds).current())
        "presets" -> {
            val mine = PresetRepository(ds).presets.first().firstOrNull { it.name == PRESET_NAME }
            buildJsonObject { mine?.let { put("preset", PresetCodec.json.parseToJsonElement(PresetCodec.encodePreset(it))) } }
        }
        else -> error("Unknown store $store")
    }

    private companion object {
        const val GARBAGE = 64
        const val SESSION_PRESET = 8 // Video 4K30 (index 7 before Original came first)
        const val SESSION_ZOOM = 2f
        const val PRESET_NAME = "Self-test restart check"
    }
}

/** Free space, the app's temporary files and the app's own storage messages. */
class RobustStorageProbe(private val context: Context) : StorageProbe {
    override fun freeBytes(): Long? = runCatching { StatFs(Environment.getExternalStorageDirectory().path).availableBytes }.getOrNull()

    override fun tempBytes(): Long? = runCatching {
        listOfNotNull(context.cacheDir, context.externalCacheDir).sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
    }.getOrNull()

    override fun bytesPerPhoto(): Long = DeviceStatus.bytesPerShot(PhotoFormat.JPEG)

    override fun recordingMessage(code: Int, saved: Boolean): String? = RecordingStopPolicy.finalizeMessage(code, saved)
}
