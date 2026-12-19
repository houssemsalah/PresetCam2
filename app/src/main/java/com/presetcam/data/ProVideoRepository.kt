package com.presetcam.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.presetcam.domain.extras.CameraExtras
import com.presetcam.domain.video.ProVideoSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException

/** Pro video and monitoring settings, in their own store so the shared settings model stays as it is. */
class ProVideoRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<ProVideoSettings> = dataStore.data
        .map { prefs -> prefs[KEY]?.let(::decode)?.normalized() ?: ProVideoSettings() }

    suspend fun update(transform: (ProVideoSettings) -> ProVideoSettings) {
        dataStore.edit { prefs ->
            val current = prefs[KEY]?.let(::decode) ?: ProVideoSettings()
            prefs[KEY] = PresetCodec.json.encodeToString(ProVideoSettings.serializer(), transform(current).normalized())
        }
    }

    /** Camera and video extras (preset shelf, mode order, hold-to-record, time-lapse, dual, multi-exposure). */
    val extras: Flow<CameraExtras> = dataStore.data
        .map { prefs -> prefs[EXTRAS_KEY]?.let(::decodeExtras)?.normalized() ?: CameraExtras() }

    suspend fun updateExtras(transform: (CameraExtras) -> CameraExtras) {
        dataStore.edit { prefs ->
            val current = prefs[EXTRAS_KEY]?.let(::decodeExtras) ?: CameraExtras()
            prefs[EXTRAS_KEY] = PresetCodec.json.encodeToString(CameraExtras.serializer(), transform(current).normalized())
        }
    }

    private fun decodeExtras(text: String): CameraExtras? = try {
        PresetCodec.json.decodeFromString(CameraExtras.serializer(), text)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun decode(text: String): ProVideoSettings? = try {
        PresetCodec.json.decodeFromString(ProVideoSettings.serializer(), text)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private companion object {
        val KEY: Preferences.Key<String> = stringPreferencesKey("pro_video_json")
        val EXTRAS_KEY: Preferences.Key<String> = stringPreferencesKey("camera_extras_json")
    }
}
