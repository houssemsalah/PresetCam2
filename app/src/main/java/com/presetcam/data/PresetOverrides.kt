package com.presetcam.data

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.PresetIds
import com.presetcam.domain.sanitized
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * Edits of built-in presets are stored as the id plus the fields the user changed, so an app
 * update can still improve every field the user did not touch. Pure, so it is unit tested.
 */
object PresetOverrides {
    private const val ID_KEY: String = "id"
    private const val BUILT_IN_KEY: String = "builtIn"

    /** The top-level fields of [edited] that differ from [default], plus its id; null when nothing differs. */
    fun diff(default: CameraPreset, edited: CameraPreset): JsonObject? {
        val base = toJson(default)
        val next = toJson(edited.copy(id = default.id, builtIn = default.builtIn))
        val changed = next.filter { (key, value) -> key != ID_KEY && key != BUILT_IN_KEY && base[key] != value }
        if (changed.isEmpty()) return null
        return JsonObject(mapOf(ID_KEY to JsonPrimitive(default.id)) + changed)
    }

    /** [default] with the fields of [override] applied; null when the override does not decode. */
    fun apply(default: CameraPreset, override: JsonObject): CameraPreset? {
        val merged = JsonObject(toJson(default) + override.filterKeys { it != ID_KEY && it != BUILT_IN_KEY })
        return try {
            PresetCodec.json.decodeFromJsonElement(CameraPreset.serializer(), merged).sanitized().copy(id = default.id, builtIn = true)
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /** The current id of the built-in an override is for (renamed ids mapped), or null. */
    fun idOf(override: JsonObject): String? =
        (override[ID_KEY] as? JsonPrimitive)?.takeIf { it.isString }?.content?.let(PresetIds::canonical)

    /** [override] with its id rewritten to the current one, so a renamed built-in keeps its edits. */
    fun canonicalized(override: JsonObject): JsonObject {
        val id = idOf(override) ?: return override
        return if ((override[ID_KEY] as? JsonPrimitive)?.content == id) override else JsonObject(override + (ID_KEY to JsonPrimitive(id)))
    }

    /**
     * Turns a full copy of a built-in written by an older version into the user's real edits:
     * the fields that differ from that version's own default. Unknown ids fall back to today's default.
     */
    fun fromLegacyCopy(copy: CameraPreset): JsonObject? {
        val id = PresetIds.canonical(copy.id)
        val current = DefaultPresets.ALL.firstOrNull { it.id == id } ?: return null
        // A renamed built-in is found under the id that release used.
        val legacy = (listOf(id) + PresetIds.legacyIdsOf(id)).firstNotNullOfOrNull { LegacyDefaults.v1[it] }?.copy(id = id) ?: current
        val edits = diff(legacy, copy.copy(id = id)) ?: return null
        return JsonObject(edits)
    }

    private fun toJson(preset: CameraPreset): Map<String, JsonElement> =
        PresetCodec.json.encodeToJsonElement(CameraPreset.serializer(), preset).jsonObject
}

/** Built-ins as version 0.1.0 defined them (resource dumped from that release). */
internal object LegacyDefaults {
    private const val V1_RESOURCE: String = "/presetcam/v1-defaults.json"

    val v1: Map<String, CameraPreset> by lazy {
        val text = LegacyDefaults::class.java.getResourceAsStream(V1_RESOURCE)?.use { it.readBytes().decodeToString() }
            ?: return@lazy emptyMap()
        when (val decoded = PresetCodec.decode(text)) {
            is PresetDecodeResult.Success -> decoded.presets.associateBy { it.id }
            is PresetDecodeResult.Failure -> emptyMap()
        }
    }
}
