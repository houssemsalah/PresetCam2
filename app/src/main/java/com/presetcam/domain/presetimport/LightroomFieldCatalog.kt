package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.DevelopParam

/** The Lightroom panel a setting belongs to, for grouping the import report. */
enum class LightroomPanel(val label: String) {
    BASIC("Basic"),
    WHITE_BALANCE("White balance"),
    PRESENCE("Presence"),
    TONE_CURVE("Tone curve"),
    COLOR_MIXER("Colour mixer"),
    BLACK_WHITE("Black & white"),
    COLOR_GRADING("Colour grading"),
    DETAIL("Detail"),
    EFFECTS("Effects"),
    CALIBRATION("Calibration"),
    PROFILE("Profile"),
    LENS("Lens corrections"),
    GEOMETRY("Geometry"),
    CROP("Crop"),
    LOCAL("Masks and local edits"),
    HDR("HDR"),
    LEGACY("Older process versions"),
    METADATA("Preset details"),
}

/** How PresetCam handles a Lightroom setting today. */
enum class FieldSupport {
    /** Applied to a PresetCam slider with the same meaning and range. */
    MAPPED,

    /** Applied, but PresetCam's version differs (scale, method or mode), so the look is close, not exact. */
    APPROXIMATE,

    /** PresetCam has no such control yet; the importer keeps the values so a later engine can apply them. */
    KEPT,

    /** PresetCam has no such control and nothing is kept. */
    MISSING,

    /** Describes the preset (name, version, flags); nothing to apply. */
    METADATA,
}

/** How much a setting PresetCam can't apply changes a typical preset's look. */
enum class Impact { LOW, HIGH }

/**
 * One Lightroom setting: its crs name, panel, PresetCam slider if any, and its neutral value,
 * so a setting left at neutral is never reported as missing.
 */
data class LightroomField(
    val name: String,
    val panel: LightroomPanel,
    val support: FieldSupport,
    val param: DevelopParam? = null,
    /** The value that changes nothing, as a number; null when [neutralText] decides or any value matters. */
    val neutral: Double? = null,
    /** Values (lower case) that change nothing, for text settings. */
    val neutralText: Set<String> = emptySet(),
    val impact: Impact = Impact.LOW,
    val note: String = "",
) {
    /** True when [value] (as Lightroom wrote it) leaves the photo unchanged. */
    fun isNeutral(value: String): Boolean {
        val t = value.trim()
        if (t.isEmpty()) return true
        if (t.lowercase() in neutralText) return true
        val n = neutral ?: return false
        val v = parseLightroomNumber(t) ?: parseLightroomFlag(t)?.let { if (it) 1.0 else 0.0 } ?: return false
        return kotlin.math.abs(v - n) < 1e-6
    }
}

/**
 * Every Lightroom / Camera Raw develop setting the importer knows, with how PresetCam handles
 * it. This is also the list of what PresetCam's editor still lacks compared with Lightroom:
 * see [missingInPresetCam].
 */
object LightroomFieldCatalog {
    private val list = ArrayList<LightroomField>()

    private fun mapped(name: String, panel: LightroomPanel, param: DevelopParam, neutral: Double = param.default.toDouble()) {
        list.add(LightroomField(name, panel, FieldSupport.MAPPED, param, neutral))
    }

    private fun approx(name: String, panel: LightroomPanel, param: DevelopParam?, neutral: Double?, note: String, neutralText: Set<String> = emptySet()) {
        list.add(LightroomField(name, panel, FieldSupport.APPROXIMATE, param, neutral, neutralText, Impact.LOW, note))
    }

    private fun kept(name: String, panel: LightroomPanel, neutral: Double, impact: Impact, note: String) {
        list.add(LightroomField(name, panel, FieldSupport.KEPT, null, neutral, emptySet(), impact, note))
    }

    private fun missing(name: String, panel: LightroomPanel, neutral: Double? = null, impact: Impact = Impact.LOW, note: String, neutralText: Set<String> = emptySet()) {
        list.add(LightroomField(name, panel, FieldSupport.MISSING, null, neutral, neutralText, impact, note))
    }

    private fun meta(vararg names: String) {
        names.forEach { list.add(LightroomField(it, LightroomPanel.METADATA, FieldSupport.METADATA)) }
    }

    private val COLOURS = listOf("Red", "Orange", "Yellow", "Green", "Aqua", "Blue", "Purple", "Magenta")

    init {
        val b = LightroomPanel.BASIC
        mapped("Exposure2012", b, DevelopParam.EXPOSURE)
        mapped("Contrast2012", b, DevelopParam.CONTRAST)
        mapped("Highlights2012", b, DevelopParam.HIGHLIGHTS)
        mapped("Shadows2012", b, DevelopParam.SHADOWS)
        mapped("Whites2012", b, DevelopParam.WHITES)
        mapped("Blacks2012", b, DevelopParam.BLACKS)
        missing("AutoTone", b, 0.0, Impact.LOW, "Auto tone isn't run when a preset is applied; use the editor's Auto.")
        missing("AutoExposure", b, 0.0, note = "Auto settings from old process versions aren't run.")
        missing("AutoContrast", b, 0.0, note = "Auto settings from old process versions aren't run.")
        missing("AutoBrightness", b, 0.0, note = "Auto settings from old process versions aren't run.")
        missing("AutoShadows", b, 0.0, note = "Auto settings from old process versions aren't run.")

        val wb = LightroomPanel.WHITE_BALANCE
        approx("WhiteBalance", wb, null, null, "Named white balance presets are converted to a temperature and tint.", setOf("as shot"))
        approx("Temperature", wb, DevelopParam.TEMPERATURE, null, "A raw preset's Kelvin value is turned into PresetCam's relative temperature, measured from daylight.")
        approx("Tint", wb, DevelopParam.TINT, null, "A raw preset's tint is scaled to PresetCam's range.")
        approx("IncrementalTemperature", wb, DevelopParam.TEMPERATURE, 0.0, "Lightroom's and PresetCam's JPEG temperature scales are close, not identical.")
        approx("IncrementalTint", wb, DevelopParam.TINT, 0.0, "Lightroom's and PresetCam's JPEG tint scales are close, not identical.")

        val p = LightroomPanel.PRESENCE
        mapped("Texture", p, DevelopParam.TEXTURE)
        mapped("Clarity2012", p, DevelopParam.CLARITY)
        mapped("Dehaze", p, DevelopParam.DEHAZE)
        mapped("Vibrance", p, DevelopParam.VIBRANCE)
        mapped("Saturation", p, DevelopParam.SATURATION)

        val tc = LightroomPanel.TONE_CURVE
        val curveNote = "Applied as PresetCam's own point curve; Lightroom's spline can differ very slightly."
        listOf("ToneCurvePV2012", "ToneCurvePV2012Red", "ToneCurvePV2012Green", "ToneCurvePV2012Blue").forEach {
            approx(it, tc, null, null, curveNote)
        }
        mapped("ParametricHighlights", tc, DevelopParam.CURVE_HIGHLIGHTS)
        mapped("ParametricLights", tc, DevelopParam.CURVE_LIGHTS)
        mapped("ParametricDarks", tc, DevelopParam.CURVE_DARKS)
        mapped("ParametricShadows", tc, DevelopParam.CURVE_SHADOWS)
        mapped("ParametricShadowSplit", tc, DevelopParam.CURVE_SPLIT_SHADOWS)
        mapped("ParametricMidtoneSplit", tc, DevelopParam.CURVE_SPLIT_MIDTONES)
        mapped("ParametricHighlightSplit", tc, DevelopParam.CURVE_SPLIT_HIGHLIGHTS)
        approx("ToneCurve", LightroomPanel.LEGACY, null, null, "An old process version's curve, applied as the master curve when the preset has no newer one.")
        meta("ToneCurveName", "ToneCurveName2012")

        val mix = LightroomPanel.COLOR_MIXER
        COLOURS.forEach { c ->
            mapped("HueAdjustment$c", mix, DevelopParam.valueOf("MIX_${c.uppercase()}_HUE"))
            mapped("SaturationAdjustment$c", mix, DevelopParam.valueOf("MIX_${c.uppercase()}_SAT"))
            mapped("LuminanceAdjustment$c", mix, DevelopParam.valueOf("MIX_${c.uppercase()}_LUM"))
        }
        missing("PointColors", mix, impact = Impact.HIGH, note = "Lightroom's Point colour isn't in PresetCam yet.")

        val bw = LightroomPanel.BLACK_WHITE
        mapped("ConvertToGrayscale", bw, DevelopParam.BW, 0.0)
        COLOURS.forEach { c -> mapped("GrayMixer$c", bw, DevelopParam.valueOf("BW_${c.uppercase()}")) }
        meta("AutoGrayscaleMix")
        approx("Treatment", bw, DevelopParam.BW, null, "An old way of switching to black and white.", setOf("color", "colour"))

        val cg = LightroomPanel.COLOR_GRADING
        mapped("SplitToningShadowHue", cg, DevelopParam.GRADE_SHADOW_HUE)
        mapped("SplitToningShadowSaturation", cg, DevelopParam.GRADE_SHADOW_SAT)
        mapped("SplitToningHighlightHue", cg, DevelopParam.GRADE_HIGH_HUE)
        mapped("SplitToningHighlightSaturation", cg, DevelopParam.GRADE_HIGH_SAT)
        mapped("SplitToningBalance", cg, DevelopParam.GRADE_BALANCE)
        mapped("ColorGradeMidtoneHue", cg, DevelopParam.GRADE_MID_HUE)
        mapped("ColorGradeMidtoneSat", cg, DevelopParam.GRADE_MID_SAT)
        mapped("ColorGradeShadowLum", cg, DevelopParam.GRADE_SHADOW_LUM)
        mapped("ColorGradeMidtoneLum", cg, DevelopParam.GRADE_MID_LUM)
        mapped("ColorGradeHighlightLum", cg, DevelopParam.GRADE_HIGH_LUM)
        mapped("ColorGradeGlobalHue", cg, DevelopParam.GRADE_GLOBAL_HUE)
        mapped("ColorGradeGlobalSat", cg, DevelopParam.GRADE_GLOBAL_SAT)
        mapped("ColorGradeGlobalLum", cg, DevelopParam.GRADE_GLOBAL_LUM)
        mapped("ColorGradeBlending", cg, DevelopParam.GRADE_BLENDING)

        val d = LightroomPanel.DETAIL
        mapped("Sharpness", d, DevelopParam.SHARPENING)
        mapped("SharpenRadius", d, DevelopParam.SHARPEN_RADIUS)
        mapped("SharpenDetail", d, DevelopParam.SHARPEN_DETAIL)
        mapped("SharpenEdgeMasking", d, DevelopParam.SHARPEN_MASKING)
        mapped("LuminanceSmoothing", d, DevelopParam.NOISE_REDUCTION)
        mapped("LuminanceNoiseReductionDetail", d, DevelopParam.NOISE_DETAIL)
        mapped("ColorNoiseReduction", d, DevelopParam.COLOR_NOISE)
        mapped("ColorNoiseReductionDetail", d, DevelopParam.COLOR_NOISE_DETAIL)
        missing("LuminanceNoiseReductionContrast", d, 0.0, note = "PresetCam's noise reduction has no Contrast slider.")
        missing("ColorNoiseReductionSmoothness", d, 50.0, note = "PresetCam's colour noise reduction has no Smoothness slider.")
        missing("EnhanceDenoise", d, 0.0, note = "AI Denoise runs on raw files in Lightroom; use the editor's AI denoise.")
        missing("EnhanceDetails", d, 0.0, note = "Raw Details runs on raw files only.")
        missing("EnhanceSuperResolution", d, 0.0, note = "Super Resolution isn't part of a preset in PresetCam.")

        val fx = LightroomPanel.EFFECTS
        mapped("PostCropVignetteAmount", fx, DevelopParam.VIGNETTE)
        mapped("PostCropVignetteMidpoint", fx, DevelopParam.VIGNETTE_MIDPOINT)
        mapped("PostCropVignetteFeather", fx, DevelopParam.VIGNETTE_FEATHER)
        mapped("PostCropVignetteRoundness", fx, DevelopParam.VIGNETTE_ROUNDNESS)
        mapped("PostCropVignetteHighlightContrast", fx, DevelopParam.VIGNETTE_HIGHLIGHTS)
        approx("PostCropVignetteStyle", fx, null, 1.0, "PresetCam's vignette works like Lightroom's Highlight priority style.")
        mapped("GrainAmount", fx, DevelopParam.GRAIN)
        mapped("GrainSize", fx, DevelopParam.GRAIN_SIZE)
        mapped("GrainFrequency", fx, DevelopParam.GRAIN_ROUGHNESS)
        meta("GrainSeed")

        val cal = LightroomPanel.CALIBRATION
        mapped("RedHue", cal, DevelopParam.CAL_RED_HUE)
        mapped("RedSaturation", cal, DevelopParam.CAL_RED_SAT)
        mapped("GreenHue", cal, DevelopParam.CAL_GREEN_HUE)
        mapped("GreenSaturation", cal, DevelopParam.CAL_GREEN_SAT)
        mapped("BlueHue", cal, DevelopParam.CAL_BLUE_HUE)
        mapped("BlueSaturation", cal, DevelopParam.CAL_BLUE_SAT)
        kept("ShadowTint", cal, 0.0, Impact.LOW, "PresetCam has no shadow tint yet; the value is kept with the import.")

        val pr = LightroomPanel.PROFILE
        missing("CameraProfile", pr, impact = Impact.LOW, note = "Lightroom profiles aren't in PresetCam; the photo's own colour is used.", neutralText = setOf("embedded", "adobe standard", "adobe color", "camera standard"))
        missing("Look", pr, impact = Impact.HIGH, note = "This preset uses a Lightroom creative profile; its colour look isn't applied.")
        missing("LookTable", pr, impact = Impact.HIGH, note = "A profile's colour table isn't applied.")
        missing("RGBTable", pr, impact = Impact.HIGH, note = "A profile's colour lookup table isn't applied.")
        missing("RGBTables", pr, impact = Impact.HIGH, note = "A profile's colour lookup tables aren't applied.")
        meta("CameraProfileDigest", "ProfileName", "RequiresRGBTables")

        val lens = LightroomPanel.LENS
        val lensNote = "Lens corrections depend on the camera and lens, so PresetCam doesn't take them from presets."
        missing("LensProfileEnable", lens, 0.0, note = lensNote)
        missing("AutoLateralCA", lens, 0.0, note = lensNote)
        missing("LensManualDistortionAmount", lens, 0.0, note = lensNote)
        missing("VignetteAmount", lens, 0.0, note = "Lens vignetting correction isn't applied; the Effects vignette is.")
        missing("DefringePurpleAmount", lens, 0.0, note = lensNote)
        missing("DefringeGreenAmount", lens, 0.0, note = lensNote)
        missing("ChromaticAberrationR", lens, 0.0, note = lensNote)
        missing("ChromaticAberrationB", lens, 0.0, note = lensNote)
        meta(
            "LensProfileSetup", "LensProfileName", "LensProfileFilename", "LensProfileDigest", "LensProfileIsEmbedded",
            "LensProfileDistortionScale", "LensProfileVignettingScale", "LensProfileChromaticAberrationScale",
            "VignetteMidpoint", "DefringePurpleHueLo", "DefringePurpleHueHi", "DefringeGreenHueLo", "DefringeGreenHueHi",
        )

        val geo = LightroomPanel.GEOMETRY
        val geoNote = "Geometry fixes depend on the photo, so PresetCam doesn't take them from presets."
        missing("PerspectiveUpright", geo, 0.0, note = geoNote)
        missing("PerspectiveVertical", geo, 0.0, note = geoNote)
        missing("PerspectiveHorizontal", geo, 0.0, note = geoNote)
        missing("PerspectiveRotate", geo, 0.0, note = geoNote)
        missing("PerspectiveScale", geo, 100.0, note = geoNote)
        missing("PerspectiveAspect", geo, 0.0, note = geoNote)
        missing("PerspectiveX", geo, 0.0, note = geoNote)
        missing("PerspectiveY", geo, 0.0, note = geoNote)
        meta("UprightVersion", "UprightCenterMode", "UprightCenterNormX", "UprightCenterNormY", "UprightFocalMode", "UprightFocalLength35mm", "UprightPreview", "UprightTransformCount", "UprightDependentDigest", "UprightFourSegmentsCount", "UprightTransform_0", "UprightTransform_1", "UprightTransform_2", "UprightTransform_3", "UprightTransform_4", "UprightTransform_5", "UprightGuidedDependentDigest", "UprightGuidedInfo")

        val crop = LightroomPanel.CROP
        val cropNote = "A crop belongs to one photo, so PresetCam doesn't take it from presets."
        missing("HasCrop", crop, 0.0, note = cropNote)
        missing("CropTop", crop, 0.0, note = cropNote)
        missing("CropLeft", crop, 0.0, note = cropNote)
        missing("CropBottom", crop, 1.0, note = cropNote)
        missing("CropRight", crop, 1.0, note = cropNote)
        missing("CropAngle", crop, 0.0, note = cropNote)
        meta("CropConstrainToWarp", "CropConstrainToUnitSquare", "CropUnit", "CropWidth", "CropHeight")

        val local = LightroomPanel.LOCAL
        listOf("MaskGroupBasedCorrections", "PaintBasedCorrections", "GradientBasedCorrections", "CircularGradientBasedCorrections").forEach {
            missing(it, local, impact = Impact.HIGH, note = "Masks and local edits from Lightroom aren't imported yet.")
        }
        missing("RetouchAreas", local, note = "Healing spots belong to one photo.")
        missing("RetouchInfo", local, note = "Healing spots belong to one photo.")
        missing("RedEyeInfo", local, note = "Red eye fixes belong to one photo.")
        missing("LensBlur", local, impact = Impact.HIGH, note = "Lightroom's Lens Blur isn't part of an imported preset.")

        val hdr = LightroomPanel.HDR
        missing("HDREditMode", hdr, 0.0, note = "Lightroom's HDR editing isn't in PresetCam yet.")
        missing("HDRMaxValue", hdr, note = "Lightroom's HDR editing isn't in PresetCam yet.")
        listOf("SDRBrightness", "SDRContrast", "SDRClarity", "SDRHighlights", "SDRShadows", "SDRWhites").forEach { missing(it, hdr, 0.0, note = "HDR-to-SDR settings aren't in PresetCam yet.") }
        missing("SDRBlend", hdr, note = "HDR-to-SDR settings aren't in PresetCam yet.")

        val legacy = LightroomPanel.LEGACY
        approx("Exposure", legacy, DevelopParam.EXPOSURE, 0.0, "Exposure from Lightroom 3 or older.")
        approx("Contrast", legacy, DevelopParam.CONTRAST, 25.0, "Contrast from Lightroom 3 or older, rescaled.")
        approx("Brightness", legacy, DevelopParam.EXPOSURE, 50.0, "Brightness from Lightroom 3 or older, folded into exposure.")
        approx("Shadows", legacy, DevelopParam.BLACKS, 5.0, "Blacks from Lightroom 3 or older (it was called Shadows), rescaled.")
        approx("HighlightRecovery", legacy, DevelopParam.HIGHLIGHTS, 0.0, "Recovery from Lightroom 3 or older, as negative Highlights.")
        approx("FillLight", legacy, DevelopParam.SHADOWS, 0.0, "Fill light from Lightroom 3 or older, as Shadows.")
        approx("Clarity", legacy, DevelopParam.CLARITY, 0.0, "Clarity from Lightroom 3 or older.")

        meta(
            "Version", "ProcessVersion", "HasSettings", "AlreadyApplied", "PresetType", "Cluster", "Name", "ShortName", "SortName",
            "Group", "UUID", "Copyright", "ContactInfo", "Description", "SupportsAmount", "SupportsAmount2", "SupportsColor",
            "SupportsMonochrome", "SupportsHighDynamicRange", "SupportsNormalDynamicRange", "SupportsSceneReferredProfiles",
            "SupportsOutputReferredProfiles", "CameraModelRestriction", "AutoWhiteVersion", "RawFileName", "Orientation",
            "OverrideLookVignette", "ToneMapStrength", "ConvertToGrayscaleVersion", "LookName", "Amount", "PresetAmount",
        )
        // Lightroom Classic's panel switches: they say which panels the preset was saved with.
        meta(
            "EnableCalibration", "EnableCircularGradientBasedCorrections", "EnableColorAdjustments", "EnableDetail",
            "EnableEffects", "EnableGradientBasedCorrections", "EnableGrayscaleMix", "EnableLensCorrections",
            "EnableMaskGroupBasedCorrections", "EnablePaintBasedCorrections", "EnableRedEye", "EnableRetouch",
            "EnableSplitToning", "EnableToneCurve", "EnableTransform",
        )
    }

    private val byName: Map<String, LightroomField> = list.associateBy { it.name }

    val fields: List<LightroomField> get() = list

    operator fun get(name: String): LightroomField? = byName[name]

    /** Settings Lightroom has that PresetCam can't apply yet, grouped by panel. */
    fun missingInPresetCam(): Map<LightroomPanel, List<LightroomField>> =
        list.filter { it.support == FieldSupport.KEPT || it.support == FieldSupport.MISSING }.groupBy { it.panel }

    /** The missing list as Markdown, for the docs and the hand-back. */
    fun missingAsMarkdown(): String = buildString {
        appendLine("# Lightroom settings PresetCam can't apply yet")
        appendLine()
        appendLine("KEPT: the importer stores the values, so a later engine can apply them. MISSING: not stored.")
        for ((panel, fields) in missingInPresetCam()) {
            appendLine()
            appendLine("## ${panel.label}")
            for (f in fields) appendLine("- `${f.name}` (${f.support.name.lowercase()}, ${f.impact.name.lowercase()} impact): ${f.note}")
        }
    }
}
