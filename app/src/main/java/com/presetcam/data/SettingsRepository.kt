package com.presetcam.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.presetcam.domain.settings.AssistantSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.SerializationException

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<AssistantSettings> = dataStore.data
        .onStart { migrate() }
        .map { prefs -> prefs[KEY_ASSISTANT]?.let(::decode) ?: AssistantSettings() }

    /**
     * One-time changes to stored settings. v1: the shutter sound became off by default, so
     * installs that stored the old default (on) are switched off once; a later choice is kept.
     */
    private suspend fun migrate() {
        dataStore.edit { prefs ->
            if (prefs[KEY_SHUTTER_SOUND_OFF_V1] == true) return@edit
            prefs[KEY_ASSISTANT]?.let(::decode)?.let { stored ->
                prefs[KEY_ASSISTANT] = PresetCodec.json.encodeToString(AssistantSettings.serializer(), stored.copy(shutterSound = false, recordingSounds = false))
            }
            prefs[KEY_SHUTTER_SOUND_OFF_V1] = true
        }
    }

    suspend fun update(transform: (AssistantSettings) -> AssistantSettings) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_ASSISTANT]?.let(::decode) ?: AssistantSettings()
            prefs[KEY_ASSISTANT] = PresetCodec.json.encodeToString(AssistantSettings.serializer(), transform(current))
        }
    }

    suspend fun replace(settings: AssistantSettings) = update { settings }

    private fun decode(text: String): AssistantSettings? = try {
        PresetCodec.json.decodeFromString(AssistantSettings.serializer(), text)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private companion object {
        val KEY_ASSISTANT: Preferences.Key<String> = stringPreferencesKey("assistant_json")
        val KEY_SHUTTER_SOUND_OFF_V1: Preferences.Key<Boolean> = booleanPreferencesKey("migration_shutter_sound_off_v1")
    }
}
