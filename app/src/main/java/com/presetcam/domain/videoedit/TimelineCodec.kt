package com.presetcam.domain.videoedit

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Saves and opens video projects as JSON, so an edit can be picked up later. */
object TimelineCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        prettyPrint = false
    }

    sealed interface Decoded {
        data class Ok(val timeline: Timeline) : Decoded

        /** Saved by a newer version of the app; open it after updating. */
        data class TooNew(val formatVersion: Int) : Decoded

        data class Broken(val message: String) : Decoded
    }

    fun encode(timeline: Timeline): String = json.encodeToString(Timeline.serializer(), timeline)

    fun decode(text: String): Decoded {
        return try {
            val version = json.parseToJsonElement(text).jsonObject["formatVersion"]?.jsonPrimitive?.int ?: Timeline.FORMAT_VERSION
            if (version > Timeline.FORMAT_VERSION) return Decoded.TooNew(version)
            Decoded.Ok(TimelineEditor.normalise(json.decodeFromString(Timeline.serializer(), text)))
        } catch (e: SerializationException) {
            Decoded.Broken(e.message ?: "not a project file")
        } catch (e: IllegalArgumentException) {
            Decoded.Broken(e.message ?: "not a project file")
        }
    }
}
