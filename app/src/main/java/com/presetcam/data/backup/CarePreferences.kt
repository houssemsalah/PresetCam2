package com.presetcam.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.presetcam.data.PresetCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable

/**
 * Settings of Backup, sharing and battery. [powerCare] is the battery and heat manager (on by
 * default); the rest tracks backups. [autoBackupUri] is the file the user picked for "Keep a
 * backup up to date" (a Storage Access Framework address with a kept permission), refreshed when
 * the app starts and something changed since the last copy ([lastFingerprint]).
 */
@Serializable
data class CareSettings(
    val powerCare: Boolean = true,
    val autoBackupUri: String? = null,
    val autoBackupName: String? = null,
    val lastBackupMs: Long = 0L,
    val lastAutoBackupMs: Long = 0L,
    val lastFingerprint: String? = null,
    val lastAutoError: String? = null,
) {
    /** Only the part that belongs in a backup; file addresses and history stay on this phone. */
    fun portable(): CareSettings = CareSettings(powerCare = powerCare)
}

class CarePreferences(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<CareSettings> = dataStore.data.map { prefs -> prefs[KEY]?.let(::decode) ?: CareSettings() }

    suspend fun current(): CareSettings = settings.first()

    suspend fun update(transform: (CareSettings) -> CareSettings) {
        dataStore.edit { prefs ->
            val current = prefs[KEY]?.let(::decode) ?: CareSettings()
            prefs[KEY] = encode(transform(current))
        }
    }

    companion object {
        private val KEY: Preferences.Key<String> = stringPreferencesKey("care_json")

        fun encode(settings: CareSettings): String = PresetCodec.json.encodeToString(CareSettings.serializer(), settings)

        fun decode(text: String): CareSettings? = try {
            PresetCodec.json.decodeFromString(CareSettings.serializer(), text)
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}
