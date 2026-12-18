package com.presetcam.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Keeps docs/presetcam-config.schema.json in step with the code. The schema is generated from the
 * serialization descriptors of [ConfigBundle]; run `./gradlew testDebugUnitTest -PwriteSchema=true`
 * to rewrite the file after a format change.
 */
class ConfigSchemaTest {

    @Test
    fun `committed schema matches the config format`() {
        val generated = SchemaGenerator.generate(ConfigBundle.serializer().descriptor)
        val text = PRETTY.encodeToString(JsonElement.serializer(), generated) + "\n"
        val file = schemaFile()
        if (System.getProperty(WRITE_PROPERTY) == "true") file.writeText(text)
        assertEquals("Run ./gradlew testDebugUnitTest -PwriteSchema=true to update ${file.path}", text, file.readText())
    }

    private fun schemaFile(): File =
        listOf(File("../docs/$SCHEMA_NAME"), File("docs/$SCHEMA_NAME")).firstOrNull { it.parentFile?.isDirectory == true }
            ?: File("../docs/$SCHEMA_NAME")

    private companion object {
        const val SCHEMA_NAME: String = "presetcam-config.schema.json"
        const val WRITE_PROPERTY: String = "presetcam.writeSchema"
        val PRETTY: Json = Json { prettyPrint = true }
    }
}

/** JSON Schema (draft 2020-12) from a kotlinx.serialization descriptor tree. */
@OptIn(ExperimentalSerializationApi::class)
private object SchemaGenerator {
    private const val DISCRIMINATOR: String = "type"
    private const val JSON_OBJECT: String = "kotlinx.serialization.json.JsonObject"

    fun generate(root: SerialDescriptor): JsonObject {
        val defs = sortedMapOf<String, JsonElement>()
        val body = objectSchema(root, defs)
        return JsonObject(
            linkedMapOf(
                "\$schema" to JsonPrimitive("https://json-schema.org/draft/2020-12/schema"),
                "\$id" to JsonPrimitive("https://github.com/houssemsalah/PresetCam2/docs/presetcam-config.schema.json"),
                "title" to JsonPrimitive("PresetCam config file (presetcam.config, version ${ConfigBundle.CURRENT_VERSION})"),
                "description" to JsonPrimitive(
                    "Written by Settings > Backup & restore > Export. builtInChanges holds only the fields changed on a " +
                        "built-in preset (plus its id); presets holds the user's own presets in full. Imported values are " +
                        "clamped to documented limits and checked again against the camera's real capabilities.",
                ),
            ) + body.toMap() + mapOf("\$defs" to JsonObject(defs)),
        )
    }

    private fun objectSchema(d: SerialDescriptor, defs: MutableMap<String, JsonElement>): JsonObject {
        val properties = linkedMapOf<String, JsonElement>()
        val required = mutableListOf<JsonElement>()
        for (i in 0 until d.elementsCount) {
            val name = d.getElementName(i)
            properties[name] = schemaOf(d.getElementDescriptor(i), defs)
            if (!d.isElementOptional(i)) required += JsonPrimitive(name)
        }
        val map = linkedMapOf<String, JsonElement>("type" to JsonPrimitive("object"), "properties" to JsonObject(properties))
        if (required.isNotEmpty()) map["required"] = JsonArray(required)
        return JsonObject(map)
    }

    private fun schemaOf(d: SerialDescriptor, defs: MutableMap<String, JsonElement>): JsonElement {
        val base = baseSchema(d, defs)
        return if (d.isNullable) JsonObject(mapOf("anyOf" to JsonArray(listOf(base, JsonObject(mapOf("type" to JsonPrimitive("null"))))))) else base
    }

    private fun baseSchema(d: SerialDescriptor, defs: MutableMap<String, JsonElement>): JsonElement {
        val serialName = d.serialName.removeSuffix("?")
        if (serialName == JSON_OBJECT) return JsonObject(mapOf("type" to JsonPrimitive("object")))
        return when (val kind: SerialKind = d.kind) {
            PrimitiveKind.STRING, PrimitiveKind.CHAR -> type("string")
            PrimitiveKind.BOOLEAN -> type("boolean")
            PrimitiveKind.INT, PrimitiveKind.LONG, PrimitiveKind.SHORT, PrimitiveKind.BYTE -> type("integer")
            PrimitiveKind.FLOAT, PrimitiveKind.DOUBLE -> type("number")
            StructureKind.LIST -> JsonObject(mapOf("type" to JsonPrimitive("array"), "items" to schemaOf(d.getElementDescriptor(0), defs)))
            else -> {
                val key = serialName.substringAfterLast('.')
                if (key !in defs) {
                    defs[key] = JsonObject(emptyMap()) // reserve, breaks cycles
                    defs[key] = when (kind) {
                        SerialKind.ENUM -> JsonObject(
                            mapOf("type" to JsonPrimitive("string"), "enum" to JsonArray((0 until d.elementsCount).map { JsonPrimitive(d.getElementName(it)) })),
                        )
                        PolymorphicKind.SEALED -> sealedSchema(d, defs)
                        else -> objectSchema(d, defs)
                    }
                }
                JsonObject(mapOf("\$ref" to JsonPrimitive("#/\$defs/$key")))
            }
        }
    }

    /** Sealed classes are written with a "type" field naming the subclass. */
    private fun sealedSchema(d: SerialDescriptor, defs: MutableMap<String, JsonElement>): JsonObject {
        val subclasses = d.getElementDescriptor(1)
        val variants = (0 until subclasses.elementsCount).map { i ->
            val sub = subclasses.getElementDescriptor(i)
            val body = objectSchema(sub, defs)
            val properties = linkedMapOf<String, JsonElement>(DISCRIMINATOR to JsonObject(mapOf("const" to JsonPrimitive(subclasses.getElementName(i)))))
            properties.putAll((body["properties"] as JsonObject).toMap())
            val required = listOf(JsonPrimitive(DISCRIMINATOR)) + ((body["required"] as? JsonArray)?.toList() ?: emptyList())
            JsonObject(mapOf("type" to JsonPrimitive("object"), "properties" to JsonObject(properties), "required" to JsonArray(required)))
        }
        return JsonObject(mapOf("oneOf" to JsonArray(variants)))
    }

    private fun type(name: String): JsonObject = JsonObject(mapOf("type" to JsonPrimitive(name)))
}
