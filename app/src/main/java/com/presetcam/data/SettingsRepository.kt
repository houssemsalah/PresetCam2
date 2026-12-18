package com.presetcam.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.presetcam.domain.settings.AssistantSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<AssistantSettings> = dataStore.data.map { prefs ->
        prefs[KEY_ASSISTANT]?.let(::decode) ?: AssistantSettings()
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
    }
}
