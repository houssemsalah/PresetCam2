package com.presetcam.data

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.extract.AppExtract
import com.presetcam.domain.extract.AppExtractBuilder
import com.presetcam.domain.settings.AssistantSettings
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import com.presetcam.domain.sanitized
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Everything PresetCam can export. Version 2 stores changes only: [builtInChanges] holds each
 * edited built-in as its id plus the changed fields (so a later app version can still improve
 * the rest), [presets] holds the user's own presets in full. Version 1 files (every preset in
 * full) still import. The JSON schema is docs/presetcam-config.schema.json.
 */
@Serializable
data class ConfigBundle(
    val format: String = FORMAT_ID,
    val version: Int = CURRENT_VERSION,
    val exportedAtEpochMs: Long,
    val appVersion: String,
    val builtInChanges: List<JsonObject> = emptyList(),
    val presets: List<CameraPreset> = emptyList(),
    val assistant: AssistantSettings? = null,
) {
    companion object {
        const val FORMAT_ID: String = "presetcam.config"
        const val CURRENT_VERSION: Int = 2
    }
}

/**
 * The restorable part of a full extract ("presetcam.extract"); every other field is ignored.
 * Version 1 carried an [assistant] block; version 2 rebuilds it from [settings] (key to value).
 */
@Serializable
private data class ExtractRestore(
    val version: Int,
    val presets: List<ExtractPresetRef>,
    val assistant: AssistantSettings? = null,
    val settings: List<ExtractSettingRef> = emptyList(),
)

@Serializable
private data class ExtractSettingRef(val key: String, val value: JsonElement)

@Serializable
private data class ExtractPresetRef(val preset: CameraPreset)

/**
 * What a file contained, after validation. [presets] are full presets (user presets, or full
 * copies of built-ins from version 1 files); [builtInChanges] are version 2 overrides.
 * [assistant] is null when the file carried none.
 */
data class ImportedConfig(
    val presets: List<CameraPreset>,
    val assistant: AssistantSettings?,
    val builtInChanges: List<JsonObject> = emptyList(),
) {
    val presetCount: Int get() = presets.size + builtInChanges.size
}

sealed interface ConfigDecodeResult {
    data class Success(val config: ImportedConfig) : ConfigDecodeResult
    data class Failure(val message: String) : ConfigDecodeResult
}

/**
 * Reads and writes PresetCam config files. Import accepts every shape we write: a full config
 * ("presetcam.config"), a full extract ("presetcam.extract"), a preset bundle ("presetcam.presets")
 * and a single preset.
 */
object ConfigCodec {
    private val pretty: Json = Json(PresetCodec.json) { prettyPrint = true }

    /** Pretty JSON with float noise (1.3249999) rounded to 3 decimals. */
    fun encode(bundle: ConfigBundle): String =
        pretty.encodeToString(JsonElement.serializer(), JsonRounding.round(PresetCodec.json.encodeToJsonElement(ConfigBundle.serializer(), bundle)))

    /** A single shareable preset; opens straight into the app (see the manifest's intent filters). */
    fun encodePresetFile(preset: CameraPreset): String =
        pretty.encodeToString(JsonElement.serializer(), JsonRounding.round(PresetCodec.json.encodeToJsonElement(PresetBundle.serializer(), PresetBundle(presets = listOf(preset)))))

    fun decode(text: String): ConfigDecodeResult {
        if (text.length > MAX_FILE_CHARS) return ConfigDecodeResult.Failure("File is too large to be a PresetCam config")
        val root: JsonObject = try {
            PresetCodec.json.parseToJsonElement(text).jsonObject
        } catch (e: SerializationException) {
            return ConfigDecodeResult.Failure("Not a JSON file")
        } catch (e: IllegalArgumentException) {
            return ConfigDecodeResult.Failure("Not a JSON object")
        }
        val format = root["format"]?.jsonPrimitive?.contentOrNull
        return when (format) {
            ConfigBundle.FORMAT_ID -> decodeConfig(text)
            AppExtract.FORMAT_ID -> decodeExtract(text)
            PresetBundle.FORMAT_ID -> when (val presets = PresetCodec.decode(text)) {
                is PresetDecodeResult.Success -> ConfigDecodeResult.Success(ImportedConfig(presets.presets.map { it.sanitized() }, null))
                is PresetDecodeResult.Failure -> ConfigDecodeResult.Failure(presets.message)
            }
            null -> PresetCodec.decodePreset(text)
                ?.takeIf { it.id.isNotBlank() && it.name.isNotBlank() }
                ?.let { ConfigDecodeResult.Success(ImportedConfig(listOf(it.sanitized()), null)) }
                ?: ConfigDecodeResult.Failure("Not a PresetCam config, preset bundle or preset")
            else -> ConfigDecodeResult.Failure("Unknown format '$format'")
        }
    }

    private fun decodeConfig(text: String): ConfigDecodeResult {
        val bundle = try {
            PresetCodec.importJson.decodeFromString(ConfigBundle.serializer(), text)
        } catch (e: SerializationException) {
            return ConfigDecodeResult.Failure("Config file is damaged: ${e.message.orEmpty()}")
        } catch (e: IllegalArgumentException) {
            return ConfigDecodeResult.Failure("Config file is invalid: ${e.message.orEmpty()}")
        }
        if (bundle.version > ConfigBundle.CURRENT_VERSION) {
            return ConfigDecodeResult.Failure("Config version ${bundle.version} is newer than this app supports (${ConfigBundle.CURRENT_VERSION})")
        }
        if (bundle.presets.any { it.id.isBlank() || it.name.isBlank() }) {
            return ConfigDecodeResult.Failure("Every preset needs a non-empty id and name")
        }
        val changes = bundle.builtInChanges.filter { PresetOverrides.idOf(it) != null }
        return ConfigDecodeResult.Success(ImportedConfig(bundle.presets.map { it.sanitized() }, bundle.assistant, changes))
    }

    private fun decodeExtract(text: String): ConfigDecodeResult {
        val restore = try {
            PresetCodec.importJson.decodeFromString(ExtractRestore.serializer(), text)
        } catch (e: SerializationException) {
            return ConfigDecodeResult.Failure("Extract file is damaged: ${e.message.orEmpty()}")
        } catch (e: IllegalArgumentException) {
            return ConfigDecodeResult.Failure("Extract file is invalid: ${e.message.orEmpty()}")
        }
        if (restore.version > AppExtract.CURRENT_VERSION) {
            return ConfigDecodeResult.Failure("Extract version ${restore.version} is newer than this app supports")
        }
        val presets = restore.presets.map { it.preset.sanitized() }
        if (presets.any { it.id.isBlank() || it.name.isBlank() }) {
            return ConfigDecodeResult.Failure("Every preset needs a non-empty id and name")
        }
        val assistant = restore.assistant ?: restore.settings.takeIf { it.isNotEmpty() }?.let { entries ->
            try {
                AppExtractBuilder.settingsFrom(entries.associate { it.key to it.value }, PresetCodec.importJson)
            } catch (e: SerializationException) {
                return ConfigDecodeResult.Failure("Extract settings are damaged: ${e.message.orEmpty()}")
            } catch (e: IllegalArgumentException) {
                return ConfigDecodeResult.Failure("Extract settings are invalid: ${e.message.orEmpty()}")
            }
        }
        return ConfigDecodeResult.Success(ImportedConfig(presets, assistant))
    }

    private const val MAX_FILE_CHARS: Int = 4_000_000
}

/** Rounds every non-integer JSON number to [DECIMALS] places, leaving integers and text alone. */
object JsonRounding {
    private const val DECIMALS: Int = 3

    fun round(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> JsonObject(element.mapValues { round(it.value) })
        is kotlinx.serialization.json.JsonArray -> kotlinx.serialization.json.JsonArray(element.map { round(it) })
        is kotlinx.serialization.json.JsonPrimitive -> roundPrimitive(element)
        else -> element
    }

    private fun roundPrimitive(p: kotlinx.serialization.json.JsonPrimitive): JsonElement {
        if (p.isString) return p
        val text = p.content
        if (!text.contains('.') && !text.contains('e') && !text.contains('E')) return p
        val value = text.toDoubleOrNull() ?: return p
        if (!value.isFinite()) return p
        val rounded = java.math.BigDecimal(value).setScale(DECIMALS, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
        return kotlinx.serialization.json.JsonPrimitive(rounded.toDouble())
    }
}
