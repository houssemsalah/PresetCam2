package com.presetcam.domain.probe

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive

/**
 * Everything the Camera Lab probe reads from the phone. Serialised as the JSON export and
 * turned into FEATURE_MATRIX.md by [FeatureMatrix]. Values are copied verbatim from Camera2 /
 * CameraX; names use the Camera2 constant suffixes (e.g. "MANUAL_SENSOR", "HLG10").
 */
@Serializable
data class DeviceProfile(
    val schemaVersion: Int = SCHEMA_VERSION,
    val manufacturer: String,
    val model: String,
    val device: String,
    val socModel: String?,
    val androidRelease: String,
    val sdkInt: Int,
    val sdkIntFull: Int?,
    val securityPatch: String,
    val probedAtEpochMs: Long,
    val cameras: List<CameraProfile>,
    /** Sets of camera ids that may stream at the same time (CameraManager.getConcurrentCameraIds). */
    val concurrentCameraIdSets: List<List<String>>,
    val cameraX: List<CameraXProfile>,
    val errors: List<String> = emptyList(),
    /** Camera ids that answer when asked directly but are not in the public camera list. */
    val hiddenCameras: List<HiddenCamera> = emptyList(),
    /** Per public camera id: characteristics keys outside the "android." namespace (vendor tags). */
    val vendorCharacteristicKeys: Map<String, List<String>> = emptyMap(),
    /** Per public camera id: capture-request keys outside the "android." namespace. */
    val vendorRequestKeys: Map<String, List<String>> = emptyMap(),
) {
    companion object {
        const val SCHEMA_VERSION: Int = 3
    }
}

/** A camera id outside the public list, what it describes and whether this app may open it. */
@Serializable
data class HiddenCamera(
    val id: String,
    val profile: CameraProfile?,
    val opens: Boolean,
    val error: String? = null,
)

@Serializable
data class PxSize(val width: Int, val height: Int) {
    val megapixels: Double get() = width.toDouble() * height / 1_000_000.0
    override fun toString(): String = "${width}x$height"
}

@Serializable
data class CameraProfile(
    val id: String,
    /** Non-null when this entry is a physical sensor reached through a logical camera. */
    val logicalParentId: String? = null,
    val facing: String,
    val hardwareLevel: String,
    val capabilities: List<String>,
    val physicalIds: List<String> = emptyList(),
    val focalLengthsMm: List<Float> = emptyList(),
    val apertures: List<Float> = emptyList(),
    val sensorWidthMm: Float? = null,
    val sensorHeightMm: Float? = null,
    val equivalentFocalMm: Float? = null,
    val pixelArray: PxSize? = null,
    /** SENSOR_INFO_PIXEL_ARRAY_SIZE_MAXIMUM_RESOLUTION (ultra-high-resolution sensor mode). */
    val maxResolutionPixelArray: PxSize? = null,
    val maxJpegSize: PxSize? = null,
    val maxResolutionJpegSize: PxSize? = null,
    /** Every JPEG size the stream map lists for apps, largest first. */
    val jpegSizes: List<PxSize> = emptyList(),
    /** JPEG sizes from getHighResolutionOutputSizes (slower than 20 fps), largest first. */
    val highResolutionJpegSizes: List<PxSize> = emptyList(),
    val rawSizes: List<PxSize> = emptyList(),
    val maxResolutionRawSizes: List<PxSize> = emptyList(),
    val isoMin: Int? = null,
    val isoMax: Int? = null,
    val exposureMinNs: Long? = null,
    val exposureMaxNs: Long? = null,
    val minFocusDistanceDiopters: Float? = null,
    val zoomRatioMin: Float? = null,
    val zoomRatioMax: Float? = null,
    val opticalStabilization: List<String> = emptyList(),
    val videoStabilization: List<String> = emptyList(),
    val tonemapModes: List<String> = emptyList(),
    val colorCorrectionModes: List<String> = emptyList(),
    val colorTemperatureMin: Int? = null,
    val colorTemperatureMax: Int? = null,
    val aeFpsRanges: List<String> = emptyList(),
    val outputFormats: List<String> = emptyList(),
    /** Max fps per MediaRecorder-compatible size, from getOutputMinFrameDuration. */
    val videoMaxFps: List<SizeFps> = emptyList(),
    val highSpeedVideo: List<HighSpeedConfig> = emptyList(),
    val dynamicRangeProfiles: List<String> = emptyList(),
    val recommendedTenBitProfile: String? = null,
    val colorSpaces: List<String> = emptyList(),
    val streamUseCases: List<String> = emptyList(),
    val flashAvailable: Boolean = false,
    val camera2Extensions: List<Camera2ExtensionProfile> = emptyList(),
    /** Vendor quirks spotted while probing, in plain words. */
    val notes: List<String> = emptyList(),
)

@Serializable
data class SizeFps(val size: PxSize, val maxFps: Int)

@Serializable
data class HighSpeedConfig(val size: PxSize, val fpsRanges: List<String>) {
    val maxFps: Int get() = fpsRanges.mapNotNull { it.substringAfter('-', "").toIntOrNull() }.maxOrNull() ?: 0
}

@Serializable
data class Camera2ExtensionProfile(
    val name: String,
    val maxJpegSize: PxSize? = null,
    val postviewAvailable: Boolean? = null,
    val captureProgressAvailable: Boolean? = null,
    val requestKeys: List<String> = emptyList(),
)

/** What CameraX itself sees for each camera it enumerates. */
@Serializable
data class CameraXProfile(
    val cameraId: String,
    val facing: String,
    val extensions: List<String>,
    val supportedQualities: List<String>,
    val hlg10Qualities: List<String>,
    val supportedDynamicRanges: List<DynamicRangeEntry>,
    val featureGroups: List<FeatureGroupResult>,
)

@Serializable(with = DynamicRangeEntrySerializer::class)
data class DynamicRangeEntry(val encoding: String, val bitDepth: Int)

/**
 * Writes `{"encoding":"HLG","bitDepth":10}`. Also reads the schema-1 form, where the probe stored
 * CameraX's `toString()` (`"DynamicRange@7c20f51{encoding=HLG, bitDepth=10}"`), so profiles
 * recorded by older builds still load.
 */
object DynamicRangeEntrySerializer : KSerializer<DynamicRangeEntry> {
    @Serializable
    @SerialName("DynamicRangeEntry")
    private data class Surrogate(val encoding: String, val bitDepth: Int)

    private val legacy: Regex = Regex("""encoding=([A-Za-z0-9_]+),\s*bitDepth=(\d+)""")

    override val descriptor: SerialDescriptor = Surrogate.serializer().descriptor

    override fun serialize(encoder: Encoder, value: DynamicRangeEntry) {
        encoder.encodeSerializableValue(Surrogate.serializer(), Surrogate(value.encoding, value.bitDepth))
    }

    override fun deserialize(decoder: Decoder): DynamicRangeEntry {
        val json = decoder as? JsonDecoder
            ?: return Surrogate.serializer().deserialize(decoder).let { DynamicRangeEntry(it.encoding, it.bitDepth) }
        return when (val element = json.decodeJsonElement()) {
            is JsonPrimitive -> {
                val match = legacy.find(element.content)
                    ?: throw SerializationException("Unrecognised dynamic range: ${element.content}")
                DynamicRangeEntry(match.groupValues[1], match.groupValues[2].toInt())
            }
            else -> json.json.decodeFromJsonElement(Surrogate.serializer(), element).let { DynamicRangeEntry(it.encoding, it.bitDepth) }
        }
    }
}

@Serializable
data class FeatureGroupResult(val features: List<String>, val supported: Boolean?, val note: String? = null)
