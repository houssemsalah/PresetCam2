package com.presetcam.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.PresetIds
import com.presetcam.domain.ShootingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** "Settings to keep": the last selected preset, its live-edited values (zoom, Pro) and the mode. */
data class SavedSession(val selectedPresetId: String, val working: CameraPreset, val mode: ShootingMode)

class SessionStateRepository(private val dataStore: DataStore<Preferences>) {

    val session: Flow<SavedSession?> = dataStore.data.map { prefs ->
        // Ids of renamed built-ins are mapped, so the last selection survives the rename.
        val id = prefs[KEY_SELECTED]?.let(PresetIds::canonical) ?: return@map null
        val working = prefs[KEY_WORKING]?.let { PresetCodec.decodePreset(it) }?.let { it.copy(id = PresetIds.canonical(it.id)) } ?: return@map null
        val mode = prefs[KEY_MODE]?.let { name -> ShootingMode.entries.firstOrNull { it.name == name } } ?: ShootingMode.of(working)
        SavedSession(id, working, mode)
    }

    suspend fun load(): SavedSession? = session.first()

    suspend fun save(session: SavedSession) {
        dataStore.edit { prefs ->
            prefs[KEY_SELECTED] = session.selectedPresetId
            prefs[KEY_WORKING] = PresetCodec.encodePreset(session.working)
            prefs[KEY_MODE] = session.mode.name
        }
    }

    private companion object {
        val KEY_SELECTED: Preferences.Key<String> = stringPreferencesKey("selected_preset_id")
        val KEY_WORKING: Preferences.Key<String> = stringPreferencesKey("working_preset_json")
        val KEY_MODE: Preferences.Key<String> = stringPreferencesKey("shooting_mode")
    }
}
