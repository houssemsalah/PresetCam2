package com.presetcam.domain.extract

import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.ColorGrade
import com.presetcam.domain.DetailTuner
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import com.presetcam.domain.LookCurves
import com.presetcam.domain.ManualExposure
import com.presetcam.domain.PlanWarning
import com.presetcam.domain.SceneMetering
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.probe.DeviceProfile
import com.presetcam.domain.probe.FeatureMatrix
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.SettingsCatalog
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject

/**
 * Everything PresetCam is and can do on this phone, in one JSON document: every setting with
 * its value, default, options and the camera control behind it; every preset as stored and as
 * it resolves on this hardware; the real numbers behind every look and filter; the adaptive
 * rules; the camera capabilities; and the hardware probe with its feature matrix.
 *
 * [assistant] and [presets] use the same shape as the backup file, so the extract can also be
 * imported to restore them.
 */
@Serializable
data class AppExtract(
    val format: String = FORMAT_ID,
    val version: Int = CURRENT_VERSION,
    val exportedAtEpochMs: Long,
    val appVersion: String,
    val device: ExtractDevice,
    val settings: List<SettingEntry>,
    val assistant: AssistantSettings,
    val presets: List<PresetEntry>,
    val looks: List<LookEntry>,
    val filterControls: List<ControlRange>,
    val shootingModes: List<ModeEntry>,
    val cameras: List<CameraEntry>,
    val adaptiveRules: AdaptiveRules,
    val features: List<FeatureEntry>,
    /** Full Camera2 / CameraX probe; null when it could not run (see [errors]). */
    val hardwareProfile: DeviceProfile?,
    val errors: List<String>,
) {
    companion object {
        const val FORMAT_ID: String = "presetcam.extract"
        const val CURRENT_VERSION: Int = 1
    }
}

@Serializable
data class ExtractDevice(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
    val socModel: String?,
)

@Serializable
data class SettingEntry(
    val key: String,
    val value: JsonElement,
    val defaultValue: JsonElement,
    val options: List<String>,
    val control: String,
    /** False when the setting is stored but its feature is not built yet. */
    val active: Boolean,
)

@Serializable
data class PresetEntry(
    val preset: CameraPreset,
    val shootingMode: String,
    /** The preset after validation against this phone's camera; null when that camera is absent. */
    val resolved: CameraPreset?,
    /** Sensor values when the preset runs with AE off (from a reference daylight metering). */
    val manualExposure: ManualExposure?,
    val warnings: List<String>,
    /** Shader parameters of the GPU colour stage (look grade + filter, skin protection applied). */
    val gpuGrade: GradeParams,
    val gpuStageRuns: Boolean,
    val gpuBlockedReason: String?,
)

@Serializable
data class LookEntry(
    val id: String,
    val label: String,
    val description: String,
    /** Luminance tone curve sent to the ISP: [input, output] pairs, identical on R, G and B. */
    val toneCurve: List<List<Float>>,
    val colorGrade: ColorGrade,
)

@Serializable
data class ControlRange(
    val name: String,
    val min: Float,
    val max: Float,
    val neutral: Float,
    val shaderUniform: String,
)

@Serializable
data class ModeEntry(val mode: String, val requiredExtension: String?, val availableBack: Boolean, val availableFront: Boolean)

@Serializable
data class LensEntry(val id: String, val zoomBase: Float, val equivalentFocalMm: Float)

@Serializable
data class CameraEntry(
    val facing: String,
    val manualSensor: Boolean,
    val isoMin: Int?,
    val isoMax: Int?,
    val exposureMinNanos: Long?,
    val exposureMaxNanos: Long?,
    val minFocusDistanceDiopters: Float,
    val manualFocus: Boolean,
    val raw: Boolean,
    val rawPlusJpeg: Boolean,
    val ultraHdrJpeg: Boolean,
    val hlgVideo: Boolean,
    val videoStabilization: Boolean,
    val previewStabilization: Boolean,
    val flash: Boolean,
    val minZoom: Float,
    val maxZoom: Float,
    val equivalentFocalMmAt1x: Float,
    val nativeZoomStops: List<Float>,
    val lenses: List<LensEntry>,
    val extensions: List<String>,
    /** Recording quality -> frame rates it supports. */
    val videoFps: Map<String, List<Int>>,
    val whiteBalancePresets: List<String>?,
)

@Serializable
data class AdaptiveRules(
    val noiseReductionLowMaxIso: Int,
    val noiseReductionMidMaxIso: Int,
    val noiseReductionHysteresis: Float,
    val noiseReductionStableFrames: Int,
    val shutterPriorityIsoCeiling: Int,
    val shutterPriorityMaxSlowdownFactor: Long,
    val motionSlowestShutterNanos: Long,
    val peopleSlowestShutterNanos: Long,
    val handheldRule: String,
    val mainSensorIsoGuideline: Int,
    val skinProtectFloor: Float,
)

@Serializable
data class FeatureEntry(val area: String, val feature: String, val status: String, val evidence: String)

/** Inputs gathered on the device; everything else is derived here, so it is unit tested. */
data class ExtractInputs(
    val exportedAtEpochMs: Long,
    val appVersion: String,
    val device: ExtractDevice,
    val assistant: AssistantSettings,
    val presets: List<CameraPreset>,
    val back: CameraCapabilities?,
    val front: CameraCapabilities?,
    val hardwareProfile: DeviceProfile?,
    val errors: List<String>,
)

object AppExtractBuilder {
    /** Daylight-like metering (ISO 100 at 1/250 s) so manual presets resolve to concrete values. */
    val REFERENCE_METERING: SceneMetering = SceneMetering(iso = 100, shutterNanos = 4_000_000L)
    private const val CURVE_SAMPLES: Int = 17

    private val json: Json = Json {
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun build(inputs: ExtractInputs, describe: (PlanWarning) -> String): AppExtract = AppExtract(
        exportedAtEpochMs = inputs.exportedAtEpochMs,
        appVersion = inputs.appVersion,
        device = inputs.device,
        settings = settings(inputs.assistant),
        assistant = inputs.assistant,
        presets = inputs.presets.map { preset(it, inputs, describe) },
        looks = Look.entries.map(::look),
        filterControls = filterControls(),
        shootingModes = ShootingMode.entries.map { mode ->
            ModeEntry(
                mode = mode.name,
                requiredExtension = mode.requiredExtension?.name,
                availableBack = inputs.back?.let { mode in ShootingMode.available(it.extensions) } ?: false,
                availableFront = inputs.front?.let { mode in ShootingMode.available(it.extensions) } ?: false,
            )
        },
        cameras = listOfNotNull(inputs.back?.let { camera("BACK", it) }, inputs.front?.let { camera("FRONT", it) }),
        adaptiveRules = AdaptiveRules(
            noiseReductionLowMaxIso = DetailTuner.LOW_MAX_ISO,
            noiseReductionMidMaxIso = DetailTuner.MID_MAX_ISO,
            noiseReductionHysteresis = DetailTuner.HYSTERESIS,
            noiseReductionStableFrames = DetailTuner.STABLE_FRAMES,
            shutterPriorityIsoCeiling = ExposurePlanner.ADAPTIVE_ISO_CEILING,
            shutterPriorityMaxSlowdownFactor = ExposurePlanner.ADAPTIVE_MAX_SLOWDOWN,
            motionSlowestShutterNanos = ExposurePlanner.ADAPTIVE_MOTION_LIMIT_NANOS,
            peopleSlowestShutterNanos = ExposurePlanner.PEOPLE_MIN_SHUTTER_NANOS,
            handheldRule = "shutter >= 1 / (2 x 35 mm-equivalent focal length) unless on a tripod",
            mainSensorIsoGuideline = ExposurePlanner.MAIN_SENSOR_ISO_LIMIT,
            skinProtectFloor = GradeParams.SKIN_PROTECT_DEFAULT,
        ),
        features = inputs.hardwareProfile?.let { profile ->
            FeatureMatrix.build(profile).map { FeatureEntry(it.area, it.feature, it.status.label, it.evidence) }
        }.orEmpty(),
        hardwareProfile = inputs.hardwareProfile,
        errors = inputs.errors,
    )

    fun encode(extract: AppExtract): String =
        Json(json) { prettyPrint = true }.encodeToString(AppExtract.serializer(), extract)

    private fun settings(current: AssistantSettings): List<SettingEntry> {
        val values = json.encodeToJsonElement(AssistantSettings.serializer(), current).jsonObject
        val defaults = json.encodeToJsonElement(AssistantSettings.serializer(), AssistantSettings()).jsonObject
        return values.map { (key, value) ->
            val spec = SettingsCatalog.specs[key]
            SettingEntry(
                key = key,
                value = value,
                defaultValue = defaults[key] ?: JsonNull,
                options = spec?.options.orEmpty(),
                control = spec?.control ?: "Undocumented setting",
                active = spec?.active ?: false,
            )
        }
    }

    private fun preset(preset: CameraPreset, inputs: ExtractInputs, describe: (PlanWarning) -> String): PresetEntry {
        val caps = if (preset.facing == CameraFacing.FRONT) inputs.front else inputs.back
        val plan = caps?.let { ExposurePlanner.plan(preset, it, REFERENCE_METERING) }
        val protect = inputs.assistant.protectSkinTones
        val hlg = preset.mode == CaptureMode.VIDEO && inputs.assistant.hdrVideo && caps?.supportsHlgVideo == true
        return PresetEntry(
            preset = preset,
            shootingMode = ShootingMode.of(preset).name,
            resolved = plan?.preset,
            manualExposure = plan?.manual,
            warnings = plan?.warnings?.map(describe) ?: listOf("No ${preset.facing.name.lowercase()} camera on this phone"),
            gpuGrade = FilterSupport.grade(preset, protect),
            gpuStageRuns = FilterSupport.active(preset, hlg, protect),
            gpuBlockedReason = FilterSupport.blockReason(preset, hlg),
        )
    }

    private fun look(look: Look): LookEntry {
        val sampled = LookCurves.sample(LookCurves.of(look).green, CURVE_SAMPLES)
        return LookEntry(
            id = look.name,
            label = look.label,
            description = look.description,
            toneCurve = (0 until CURVE_SAMPLES).map { i -> listOf(sampled[i * 2], sampled[i * 2 + 1]) },
            colorGrade = look.grade,
        )
    }

    private fun filterControls(): List<ControlRange> = listOf(
        ControlRange("intensity", 0f, 1f, 1f, "scales every uniform"),
        ControlRange("warmth", -1f, 1f, 0f, "uGains (red up, blue down)"),
        ControlRange("tint", -1f, 1f, 0f, "uGains (green)"),
        ControlRange("saturation", FilterSettings.MIN_SATURATION, FilterSettings.MAX_SATURATION, FilterSettings.NEUTRAL_SATURATION, "uSaturation"),
        ControlRange("vibrance", -1f, 1f, 0f, "uVibrance"),
        ControlRange("monochrome", 0f, 1f, 0f, "uMono"),
        ControlRange("grain", 0f, FilterSettings.MAX_GRAIN, 0f, "uGrain"),
    )

    private fun camera(facing: String, caps: CameraCapabilities): CameraEntry = CameraEntry(
        facing = facing,
        manualSensor = caps.supportsManualSensor,
        isoMin = caps.isoRange?.first,
        isoMax = caps.isoRange?.last,
        exposureMinNanos = caps.exposureTimeRangeNs?.first,
        exposureMaxNanos = caps.exposureTimeRangeNs?.last,
        minFocusDistanceDiopters = caps.minFocusDistanceDiopters,
        manualFocus = caps.supportsManualFocus,
        raw = caps.supportsRaw,
        rawPlusJpeg = caps.supportsRawPlusJpeg,
        ultraHdrJpeg = caps.supportsUltraHdr,
        hlgVideo = caps.supportsHlgVideo,
        videoStabilization = caps.supportsVideoStabilization,
        previewStabilization = caps.supportsPreviewStabilization,
        flash = caps.hasFlash,
        minZoom = caps.minZoom,
        maxZoom = caps.maxZoom,
        equivalentFocalMmAt1x = caps.equivalentFocalMmAt1x,
        nativeZoomStops = caps.nativeZoomStops,
        lenses = caps.lenses.map { LensEntry(it.id, it.zoomBase, it.equivalentFocalMm) },
        extensions = caps.extensions.map { it.name }.sorted(),
        videoFps = caps.videoFps.entries.sortedBy { it.key.ordinal }.associate { (q, fps) -> q.name to fps.sorted() },
        whiteBalancePresets = caps.awbPresets?.map { it.name }?.sorted(),
    )
}
