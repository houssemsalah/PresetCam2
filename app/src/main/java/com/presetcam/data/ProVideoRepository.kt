package com.presetcam.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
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

    private fun decode(text: String): ProVideoSettings? = try {
        PresetCodec.json.decodeFromString(ProVideoSettings.serializer(), text)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private companion object {
        val KEY: Preferences.Key<String> = stringPreferencesKey("pro_video_json")
    }
}
