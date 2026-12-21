package com.presetcam.domain.extract

import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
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
import com.presetcam.domain.PresetCaveats
import com.presetcam.domain.PresetCompatibility
import com.presetcam.domain.SceneMetering
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.planContext
import com.presetcam.domain.probe.DeviceProfile
import com.presetcam.domain.probe.FeatureMatrix
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.look.LookRecipes
import com.presetcam.domain.look.LookSkinRule
import com.presetcam.domain.look.LutBaker
import com.presetcam.domain.settings.SettingsCatalog
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Everything PresetCam is and can do on this phone, in one JSON document: every setting with
 * its value, default, options and the camera control behind it; every preset as stored and the
 * fields the planner changed on this hardware; the real numbers behind every look and filter;
 * the adaptive rules; the camera capabilities per lens; and the hardware probe with its feature
 * matrix (each row says whether the app uses it).
 *
 * The extract can be imported to restore settings and presets: settings are rebuilt from
 * [settings] (key to value) and presets from [presets].preset.
 */
@Serializable
data class AppExtract(
    val format: String = FORMAT_ID,
    val version: Int = CURRENT_VERSION,
    val exportedAtEpochMs: Long,
    val appVersion: String,
    val device: ExtractDevice,
    val settings: List<SettingEntry>,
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
    /** Git commit the build came from ("local" for a build outside CI). */
    val buildCommit: String = "unknown",
    /** SHA-256 of the installed APK, so an extract always names the exact build; null when unreadable. */
    val apkSha256: String? = null,
) {
    companion object {
        const val FORMAT_ID: String = "presetcam.extract"
        const val CURRENT_VERSION: Int = 2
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
    /** True when a preset can override the value (its "options" block). */
    val perPreset: Boolean,
)

/** What the planner decided for the preset on this phone, beyond the preset's own fields. */
@Serializable
data class PlanEntry(
    /** Physical lens id the session locks, or null when the logical camera picks the lens. */
    val lockedLensId: String?,
    val ultraHdr: Boolean,
    val gpuGrade: Boolean,
    val hdrVideo: Boolean,
    val stabilization: String,
    /** 35 mm-equivalent focal length the handheld rule is computed for. */
    val equivalentFocalMm: Float,
    /** PresetCam's own multi-frame merge the shot runs (OFF, SMART, NIGHT, HDR). */
    val multiFrame: String = "OFF",
    /** Frames in that merge (1 for a single shot). */
    val frames: Int = 1,
    /** The look is applied to the saved photo only: VENDOR_PHOTO or ULTRA_HDR; null = live or no look. */
    val afterCaptureGrade: String? = null,
)

@Serializable
data class PresetEntry(
    val preset: CameraPreset,
    val shootingMode: String,
    /** Only the fields the planner changed on this phone (null: none, or that camera is absent). */
    val resolvedChanges: JsonObject?,
    val plan: PlanEntry?,
    /** Sensor values when the preset runs with AE off (from a reference daylight metering). */
    val manualExposure: ManualExposure?,
    /** Tripod presets only: the same values in a night scene ([AppExtractBuilder.NIGHT_REFERENCE_METERING]). */
    val nightExposure: ManualExposure? = null,
    val warnings: List<String>,
    /** Shader parameters of the GPU colour stage (look grade + filter, skin protection applied). */
    val gpuGrade: GradeParams,
    val gpuBlockedReason: String?,
    /** Settings in this preset that exclude each other (refused on import). */
    val conflicts: List<String> = emptyList(),
    /** Limits shown before shooting, such as Moon's expected underexposure reading. */
    val caveats: List<String> = emptyList(),
)

@Serializable
data class LookEntry(
    val id: String,
    val label: String,
    val description: String,
    /** Luminance tone curve sent to the ISP: [input, output] pairs, identical on R, G and B; empty = vendor tone map. */
    val toneCurve: List<List<Float>>,
    /**
     * The shader-stage grade. Looks with a recipe keep their colour in the baked LUT, so this is
     * neutral for them (its skin value is 0 by design); read [lutSkin] for their skin protection.
     */
    val colorGrade: ColorGrade,
    /** Skin protection baked into the look's LUT (0..1); null for Original and Natural (no LUT). */
    val lutSkin: Float? = null,
    /** True when the look's LUT turns colours (white balance, tint, band hue or split toning). */
    val lutShiftsHue: Boolean = false,
    /** Why the look sits below the skin rule's minimum, when it does on purpose. */
    val skinException: String? = null,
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
data class LensEntry(
    val id: String,
    val zoomBase: Float,
    val equivalentFocalMm: Float,
    val aperture: Float,
    val focalLengthMm: Float,
    val minFocusDistanceCm: Float?,
    val isoMin: Int?,
    val isoMax: Int?,
    val exposureMaxNanos: Long?,
    val ois: Boolean,
    val ultraHdrJpeg: Boolean,
)

@Serializable
data class ZoomStopEntry(val zoom: Float, val label: String, val kind: String, val lensZoomBase: Float)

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
    val aperture: Float,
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
    /** LENS stops are a lens's own field of view; CROP stops are in-sensor crops of a lens. */
    val zoomStops: List<ZoomStopEntry>,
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
    val subjectRule: String,
    val videoShutterRule: String,
    val mainSensorIsoGuideline: Int,
    val skinProtectRule: String,
    val exposureWarningStops: Float,
)

@Serializable
data class FeatureEntry(val area: String, val feature: String, val status: String, val appStatus: String, val evidence: String)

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
    val buildCommit: String = "unknown",
    val apkSha256: String? = null,
)

object AppExtractBuilder {
    /** Daylight-like metering (ISO 100 at 1/250 s) so manual presets resolve to concrete values. */
    val REFERENCE_METERING: SceneMetering = SceneMetering(iso = 100, shutterNanos = 4_000_000L)
    /** Night street metering (ISO 3200 at 1/15 s) so tripod presets show their long exposure. */
    val NIGHT_REFERENCE_METERING: SceneMetering = SceneMetering(iso = 3_200, shutterNanos = 66_666_667L)
    private const val CURVE_SAMPLES: Int = 17
    private const val CM_PER_METRE: Float = 100f

    private val json: Json = Json {
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun build(inputs: ExtractInputs, describe: (PlanWarning) -> String): AppExtract = AppExtract(
        exportedAtEpochMs = inputs.exportedAtEpochMs,
        appVersion = inputs.appVersion,
        device = inputs.device,
        settings = settings(inputs.assistant),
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
            handheldRule = HANDHELD_RULE,
            subjectRule = "people: exposure time <= 1/125 s; moving subjects: <= 1/250 s; the faster of the subject and handheld limits wins",
            videoShutterRule = "video keeps its shutter in bright light (an ND filter is reported instead); in the dark it may open up to 1/fps",
            mainSensorIsoGuideline = ExposurePlanner.MAIN_SENSOR_ISO_LIMIT,
            skinProtectRule = "Looks: skin protection is baked into each look's LUT (looks[].lutSkin): at least " +
                "${LookSkinRule.MIN_WHEN_HUE_SHIFTS} when the look shifts hues, unless listed in looks[].skinException; " +
                "skin hue may turn at most ${LutBaker.SKIN_MAX_HUE}° and keep ${LutBaker.SKIN_CHROMA_MIN}-${LutBaker.SKIN_CHROMA_MAX} of its colour. " +
                "Filters (presets[].gpuGrade.skinProtect): 0 for neutral, flat and mono; at least ${GradeParams.SKIN_PROTECT_DEFAULT} " +
                "when the filter's warmth or tint shifts hues",
            exposureWarningStops = ExposurePlanner.EXPOSURE_WARNING_STOPS,
        ),
        features = inputs.hardwareProfile?.let { profile ->
            FeatureMatrix.build(profile).map { FeatureEntry(it.area, it.feature, it.status.label, it.appStatus.name, it.evidence) }
        }.orEmpty(),
        hardwareProfile = inputs.hardwareProfile,
        errors = inputs.errors,
        buildCommit = inputs.buildCommit,
        apkSha256 = inputs.apkSha256,
    )

    const val HANDHELD_RULE: String =
        "exposure time <= 1 / (2 x 35 mm-equivalent focal length) unless on a tripod; " +
            "two stops longer for static subjects when the lens reports optical stabilisation on"

    fun encode(extract: AppExtract): String =
        Json(json) { prettyPrint = true }.encodeToString(AppExtract.serializer(), extract)

    /** Rebuilds the settings object from extract entries (key to value); unknown keys are ignored. */
    fun settingsFrom(entries: Map<String, JsonElement>, decoder: Json): AssistantSettings =
        decoder.decodeFromJsonElement(AssistantSettings.serializer(), JsonObject(entries))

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
                perPreset = spec?.perPreset ?: false,
            )
        }
    }

    private fun preset(preset: CameraPreset, inputs: ExtractInputs, describe: (PlanWarning) -> String): PresetEntry {
        val caps = if (preset.facing == CameraFacing.FRONT) inputs.front else inputs.back
        val context = inputs.assistant.planContext()
        val aperture = caps?.let { it.mainLens?.aperture?.takeIf { a -> a > 0f } ?: it.aperture }
        val plan = caps?.let { ExposurePlanner.plan(preset, it, REFERENCE_METERING.copy(aperture = aperture ?: 0f), context) }
        val night = caps?.takeIf { preset.onTripod }?.let {
            ExposurePlanner.plan(preset, it, NIGHT_REFERENCE_METERING.copy(aperture = aperture ?: 0f), context).manual
        }
        return PresetEntry(
            preset = preset,
            shootingMode = ShootingMode.of(preset).name,
            resolvedChanges = plan?.let { changes(preset, it.preset) },
            plan = plan?.let {
                PlanEntry(
                    lockedLensId = it.lens?.id,
                    ultraHdr = it.ultraHdr,
                    gpuGrade = it.gpuGrade,
                    hdrVideo = it.hdrVideo,
                    stabilization = it.stabilization.name,
                    equivalentFocalMm = it.equivalentFocalMm,
                    multiFrame = it.multiFrame.name,
                    frames = it.multiFrame.frames(it.preset.onTripod),
                    afterCaptureGrade = it.afterCaptureGrade?.name,
                )
            },
            manualExposure = plan?.manual,
            nightExposure = night,
            warnings = plan?.warnings?.map(describe) ?: listOf("No ${preset.facing.name.lowercase()} camera on this phone"),
            gpuGrade = FilterSupport.grade(preset, context.protectSkin),
            gpuBlockedReason = FilterSupport.blockReason(preset, plan?.hdrVideo ?: false, context.gradeVendorPhotos),
            conflicts = PresetCompatibility.conflicts(preset).map { it.text },
            caveats = PresetCaveats.of(preset, caps),
        )
    }

    /** The top-level fields of [resolved] that differ from [preset]; null when none do. */
    private fun changes(preset: CameraPreset, resolved: CameraPreset): JsonObject? {
        val before = json.encodeToJsonElement(CameraPreset.serializer(), preset).jsonObject
        val after = json.encodeToJsonElement(CameraPreset.serializer(), resolved).jsonObject
        val changed = after.filter { (key, value) -> before[key] != value }
        return if (changed.isEmpty()) null else JsonObject(changed)
    }

    private fun look(look: Look): LookEntry {
        val curve = LookCurves.of(look)
        val sampled = if (look != Look.NONE) LookCurves.sample(curve.green, CURVE_SAMPLES) else FloatArray(0)
        val recipe = LookRecipes.of(look)
        return LookEntry(
            id = look.name,
            label = look.label,
            description = look.description,
            toneCurve = (0 until sampled.size / 2).map { i -> listOf(sampled[i * 2], sampled[i * 2 + 1]) },
            colorGrade = look.grade,
            lutSkin = recipe?.let { if (it.mono != null) 0f else it.skin },
            lutShiftsHue = recipe?.shiftsHue ?: false,
            skinException = LookSkinRule.exceptions[look],
        )
    }

    private fun filterControls(): List<ControlRange> = listOf(
        ControlRange("intensity", 0f, FilterSettings.MAX_INTENSITY, 1f, "look LUT strength (uLutStrength, skin capped at 1) and scales every uniform"),
        ControlRange("warmth", -1f, 1f, 0f, "uGains (red up, blue down)"),
        ControlRange("tint", -1f, 1f, 0f, "uGains (green)"),
        ControlRange("saturation", FilterSettings.MIN_SATURATION, FilterSettings.MAX_SATURATION, FilterSettings.NEUTRAL_SATURATION, "uSaturation"),
        ControlRange("vibrance", -1f, 1f, 0f, "uVibrance"),
        ControlRange("monochrome", 0f, 1f, 0f, "uMono (channel weights in uMonoWeights, from the mono colour filter)"),
        ControlRange("grain", 0f, FilterSettings.MAX_GRAIN, 0f, "uGrain (luminance only, new pattern every frame)"),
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
        aperture = caps.aperture,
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
        zoomStops = caps.zoomStops.map {
            ZoomStopEntry(it.zoom, com.presetcam.domain.LensMap.label(it.zoom) + "x", it.kind.name, it.lensZoomBase)
        },
        lenses = caps.lenses.map {
            LensEntry(
                id = it.id,
                zoomBase = it.zoomBase,
                equivalentFocalMm = it.equivalentFocalMm,
                aperture = it.aperture,
                focalLengthMm = it.focalLengthMm,
                minFocusDistanceCm = it.minFocusDiopters.takeIf { d -> d > 0f }?.let { d -> CM_PER_METRE / d },
                isoMin = it.isoRange?.first,
                isoMax = it.isoRange?.last,
                exposureMaxNanos = it.exposureTimeRangeNs?.last,
                ois = it.hasOis,
                ultraHdrJpeg = it.supportsUltraHdr,
            )
        },
        extensions = caps.extensions.map { it.name }.sorted(),
        videoFps = caps.videoFps.entries.sortedBy { it.key.ordinal }.associate { (q, fps) -> q.name to fps.sorted() },
        whiteBalancePresets = caps.awbPresets?.map { it.name }?.sorted(),
    )
}
