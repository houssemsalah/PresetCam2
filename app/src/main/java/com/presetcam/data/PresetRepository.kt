package com.presetcam.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.PresetCompatibility
import com.presetcam.domain.PresetIds
import com.presetcam.domain.sanitized
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import java.util.UUID

/**
 * Stored preset state, version 2: edits of built-ins as overrides (id + changed fields) and the
 * user's own presets in full. Version 1 stored full copies of edited built-ins; those are
 * migrated to overrides on first read.
 */
@Serializable
data class StoredPresets(
    val format: String = FORMAT_ID,
    val version: Int = CURRENT_VERSION,
    val overrides: List<JsonObject> = emptyList(),
    val custom: List<CameraPreset> = emptyList(),
) {
    companion object {
        const val FORMAT_ID: String = "presetcam.store"
        const val CURRENT_VERSION: Int = 2
    }
}

/** Pure merge and update rules, shared by the repository and the tests. */
object PresetStore {
    fun decode(text: String?): StoredPresets {
        if (text.isNullOrBlank()) return StoredPresets()
        val v2 = try {
            PresetCodec.json.decodeFromString(StoredPresets.serializer(), text).takeIf { it.format == StoredPresets.FORMAT_ID }
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
        if (v2 != null) return v2.copy(overrides = v2.overrides.map(PresetOverrides::canonicalized))
        // Version 1: a PresetBundle of full presets.
        return when (val legacy = PresetCodec.decode(text)) {
            is PresetDecodeResult.Success -> fromFullPresets(legacy.presets)
            is PresetDecodeResult.Failure -> StoredPresets()
        }
    }

    fun encode(store: StoredPresets): String = PresetCodec.json.encodeToString(StoredPresets.serializer(), store)

    /** Built-ins with their overrides applied, then the user's presets. */
    fun merge(store: StoredPresets): List<CameraPreset> {
        val overrides = store.overrides.mapNotNull { o -> PresetOverrides.idOf(o)?.let { it to o } }.toMap()
        val builtIns = DefaultPresets.ALL.map { default -> overrides[default.id]?.let { PresetOverrides.apply(default, it) } ?: default }
        val builtInIds = DefaultPresets.ALL.map { it.id }.toSet()
        return builtIns + store.custom.filter { it.id !in builtInIds }.map { it.copy(builtIn = false) }
    }

    /** Stores [preset]: a built-in as its changed fields, a user preset in full. */
    fun save(store: StoredPresets, preset: CameraPreset): StoredPresets {
        val clean = preset.sanitized()
        val default = DefaultPresets.ALL.firstOrNull { it.id == clean.id }
        return if (default != null) {
            val others = store.overrides.filterNot { PresetOverrides.idOf(it) == clean.id }
            store.copy(overrides = others + listOfNotNull(PresetOverrides.diff(default, clean)))
        } else {
            store.copy(custom = store.custom.filterNot { it.id == clean.id } + clean.copy(builtIn = false))
        }
    }

    fun delete(store: StoredPresets, id: String): StoredPresets = store.copy(
        overrides = store.overrides.filterNot { PresetOverrides.idOf(it) == id },
        custom = store.custom.filterNot { it.id == id },
    )

    /** Full presets (from files or version 1 storage): built-in ids become overrides against that version's defaults. */
    fun fromFullPresets(presets: List<CameraPreset>, base: StoredPresets = StoredPresets()): StoredPresets =
        presets.fold(base) { acc, stored ->
            val preset = stored.copy(id = PresetIds.canonical(stored.id))
            if (DefaultPresets.ALL.any { it.id == preset.id }) {
                val others = acc.overrides.filterNot { PresetOverrides.idOf(it) == preset.id }
                acc.copy(overrides = others + listOfNotNull(PresetOverrides.fromLegacyCopy(preset.sanitized())))
            } else {
                save(acc, preset)
            }
        }

    /**
     * Drops imported presets and built-in edits whose settings contradict each other
     * ([PresetCompatibility.conflicts]); returns what is kept and what was refused.
     */
    fun screenImport(presets: List<CameraPreset>, overrides: List<JsonObject>): ScreenedImport {
        val full = PresetCompatibility.screen(presets)
        val refused = full.refused.toMutableList()
        val keptOverrides = overrides.filter { override ->
            val id = PresetOverrides.idOf(override) ?: return@filter true
            val default = DefaultPresets.ALL.firstOrNull { it.id == id } ?: return@filter true
            val applied = PresetOverrides.apply(default, override) ?: return@filter true
            val conflicts = PresetCompatibility.conflicts(applied)
            if (conflicts.isNotEmpty()) refused += PresetCompatibility.Refusal(applied.name, conflicts)
            conflicts.isEmpty()
        }
        return ScreenedImport(full.kept, keptOverrides, refused)
    }

    /** Applies overrides read from a version 2 config file. */
    fun withOverrides(store: StoredPresets, overrides: List<JsonObject>): StoredPresets = overrides.fold(store) { acc, override ->
        val id = PresetOverrides.idOf(override) ?: return@fold acc
        val default = DefaultPresets.ALL.firstOrNull { it.id == id } ?: return@fold acc
        val applied = PresetOverrides.apply(default, override) ?: return@fold acc
        save(acc, applied)
    }
}

class PresetRepository(private val dataStore: DataStore<Preferences>) {

    val presets: Flow<List<CameraPreset>> = dataStore.data.map { prefs -> PresetStore.merge(read(prefs)) }

    suspend fun save(preset: CameraPreset) = update { PresetStore.save(it, preset) }

    suspend fun saveAsNew(preset: CameraPreset, name: String): CameraPreset {
        val created = preset.copy(
            id = "$USER_PREFIX${UUID.randomUUID()}",
            name = name,
            builtIn = false,
            createdAt = System.currentTimeMillis(),
        )
        save(created)
        return created
    }

    /** Deletes a user preset, or resets an edited built-in to its default. */
    suspend fun delete(id: String) = update { PresetStore.delete(it, id) }

    /** Drops every edit of the built-in presets (user presets are kept). */
    suspend fun resetBuiltIns() = update { it.copy(overrides = emptyList()) }

    /** Replaces everything stored at once (Backup's "replace" restore and its undo). */
    suspend fun replaceStored(store: StoredPresets) = update { store }

    /** What differs from a fresh install: built-in overrides and the user's presets. */
    suspend fun stored(): StoredPresets = read(dataStore.data.first())

    /**
     * Imports full presets (any version) and version 2 overrides in one transaction. Presets
     * whose settings contradict each other are refused and returned, never stored.
     */
    suspend fun importAll(presets: List<CameraPreset>, overrides: List<JsonObject> = emptyList()): List<PresetCompatibility.Refusal> {
        val screened = PresetStore.screenImport(presets, overrides)
        store(screened.presets, screened.overrides)
        return screened.refused
    }

    private suspend fun store(presets: List<CameraPreset>, overrides: List<JsonObject>) = update { current ->
        val renamed = presets.map { imported ->
            val p = imported.copy(id = PresetIds.canonical(imported.id))
            if (DefaultPresets.ALL.any { it.id == p.id } || p.id.startsWith(USER_PREFIX)) p else p.copy(id = USER_PREFIX + p.id)
        }
        PresetStore.withOverrides(PresetStore.fromFullPresets(renamed, current), overrides)
    }

    private suspend fun update(transform: (StoredPresets) -> StoredPresets) {
        dataStore.edit { prefs -> prefs[KEY_PRESETS] = PresetStore.encode(transform(read(prefs))) }
    }

    private fun read(prefs: Preferences): StoredPresets = PresetStore.decode(prefs[KEY_PRESETS])

    companion object {
        /** Every user preset id starts with this; built-ins start with "builtin.". */
        const val USER_PREFIX: String = "user."
        private val KEY_PRESETS: Preferences.Key<String> = stringPreferencesKey("presets_json")
    }
}

/** An import after [PresetStore.screenImport]: what will be stored, and what was refused and why. */
data class ScreenedImport(
    val presets: List<CameraPreset>,
    val overrides: List<JsonObject>,
    val refused: List<PresetCompatibility.Refusal>,
)
