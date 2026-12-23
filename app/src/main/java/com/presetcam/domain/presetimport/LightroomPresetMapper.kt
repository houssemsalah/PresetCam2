package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.CurveChannel
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.PointCurves
import com.presetcam.domain.develop.CurvePoint as DevelopCurvePoint
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.DevelopUniforms
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Turns a [RawPreset] into PresetCam settings. Each Lightroom setting is either applied to the
 * slider with the same meaning, applied with an approximation (and reported), kept for later
 * (tone curve, calibration) or reported as not supported. Nothing is dropped silently, and
 * settings at their neutral value are not reported, because they change nothing.
 */
object LightroomPresetMapper {
    /** Process version 2012+ basic tone settings: their presence means the preset isn't a legacy one. */
    private val MODERN_TONE = listOf("Exposure2012", "Contrast2012", "Highlights2012", "Shadows2012", "Whites2012", "Blacks2012")

    private val LEGACY_TONE = listOf("Exposure", "Contrast", "Brightness", "Shadows", "HighlightRecovery", "FillLight", "Clarity")

    private val WB_FIELDS = listOf("WhiteBalance", "Temperature", "Tint", "IncrementalTemperature", "IncrementalTint")

    private val CURVE_FIELDS = listOf(
        "ToneCurvePV2012", "ToneCurvePV2012Red", "ToneCurvePV2012Green", "ToneCurvePV2012Blue", "ToneCurve",
        "ParametricShadows", "ParametricDarks", "ParametricLights", "ParametricHighlights",
        "ParametricShadowSplit", "ParametricMidtoneSplit", "ParametricHighlightSplit",
    )

    private val CALIBRATION_FIELDS = listOf("ShadowTint", "RedHue", "RedSaturation", "GreenHue", "GreenSaturation", "BlueHue", "BlueSaturation")

    private val SPLIT_TONING = listOf("SplitToningShadowHue", "SplitToningShadowSaturation", "SplitToningHighlightHue", "SplitToningHighlightSaturation", "SplitToningBalance")

    private val HUES = setOf(DevelopParam.GRADE_SHADOW_HUE, DevelopParam.GRADE_MID_HUE, DevelopParam.GRADE_HIGH_HUE, DevelopParam.GRADE_GLOBAL_HUE)

    /**
     * Kelvin of Lightroom's named white balance presets for raw files, with their usual tint.
     * A raw preset's absolute temperature is measured from [DAYLIGHT_KELVIN], where a phone
     * photo's own colour is assumed to sit.
     */
    private val NAMED_WB: Map<String, Pair<Double, Double>> = mapOf(
        "daylight" to (5500.0 to 10.0),
        "cloudy" to (6500.0 to 10.0),
        "shade" to (7500.0 to 10.0),
        "tungsten" to (2850.0 to 0.0),
        "fluorescent" to (3800.0 to 21.0),
        "flash" to (5500.0 to 0.0),
    )
    const val DAYLIGHT_KELVIN: Double = 5500.0
    const val DAYLIGHT_TINT: Double = 10.0

    /** Lightroom's raw tint runs ±150, PresetCam's ±100. */
    const val RAW_TINT_SCALE: Double = 100.0 / 150.0

    fun map(raw: RawPreset, fallbackName: String? = null): PresetImportResult = Mapping(raw).run(fallbackName)

    private class Mapping(val raw: RawPreset) {
        val v: Map<String, String> = raw.values
        val target = LinkedHashMap<DevelopParam, Float>()
        val requested = HashMap<DevelopParam, Pair<String, Double>>()
        val notes = ArrayList<ImportNote>()
        val applied = ArrayList<String>()
        val handled = HashSet<String>()
        var pointCurves = PointCurves.NONE

        fun run(fallbackName: String?): PresetImportResult {
            mapLegacyTone()
            mapWhiteBalance()
            mapGrayscale()
            val curve = mapCurves()
            val calibration = mapCalibration()
            mapRest()
            mapSplitToningBlending()
            mapNested()

            val settings = DevelopSettings().with(target).with(pointCurves)
            reportClamped(settings)
            return PresetImportResult(
                name = raw.name ?: cleanPresetName(fallbackName) ?: DEFAULT_NAME,
                group = raw.group,
                uuid = raw.uuid,
                format = raw.format,
                settings = settings,
                toneCurve = curve,
                calibration = calibration,
                profileLook = raw.lookName,
                appliedFields = applied.distinct(),
                notes = notes.sortedWith(compareByDescending<ImportNote> { it.impact }.thenBy { it.panel?.ordinal ?: Int.MAX_VALUE }),
            )
        }

        fun note(field: String, value: String, kind: NoteKind, message: String, impact: Impact? = null) {
            val f = LightroomFieldCatalog[field]
            notes.add(ImportNote(field, value, kind, f?.panel, impact ?: f?.impact ?: Impact.LOW, message.ifEmpty { f?.note.orEmpty() }))
        }

        fun put(param: DevelopParam, value: Double, field: String) {
            val v = if (param in HUES) ((value % 360.0) + 360.0) % 360.0 else value
            target[param] = v.toFloat()
            requested[param] = field to v
        }

        /** Lightroom 3 and older (process version 2010 and 2003) presets: their tone sliders differ. */
        fun mapLegacyTone() {
            handled.addAll(LEGACY_TONE)
            val legacyOnly = MODERN_TONE.none { it in v }
            for (field in LEGACY_TONE) {
                val text = v[field] ?: continue
                val info = LightroomFieldCatalog[field] ?: continue
                if (info.isNeutral(text)) continue
                val n = raw.number(field) ?: continue
                val newer = when (field) {
                    "Exposure" -> "Exposure2012"
                    "Clarity" -> "Clarity2012"
                    else -> null
                }
                val use = if (newer != null) newer !in v else legacyOnly
                if (!use) {
                    note(field, text, NoteKind.NOT_SUPPORTED, "A setting from an older Lightroom; ignored because the preset also has the newer one.")
                    continue
                }
                when (field) {
                    "Exposure" -> addTo(DevelopParam.EXPOSURE, n, field)
                    "Brightness" -> addTo(DevelopParam.EXPOSURE, (n - 50.0) / 100.0 * LEGACY_BRIGHTNESS_EV, field)
                    "Contrast" -> put(DevelopParam.CONTRAST, (n - 25.0) * LEGACY_CONTRAST_SCALE, field)
                    "Shadows" -> put(DevelopParam.BLACKS, -(n - 5.0) * LEGACY_BLACKS_SCALE, field)
                    "HighlightRecovery" -> put(DevelopParam.HIGHLIGHTS, -n, field)
                    "FillLight" -> put(DevelopParam.SHADOWS, n, field)
                    "Clarity" -> put(DevelopParam.CLARITY, n, field)
                }
                note(field, text, NoteKind.APPROXIMATED, info.note)
            }
        }

        fun addTo(param: DevelopParam, delta: Double, field: String) {
            put(param, (target[param]?.toDouble() ?: 0.0) + delta, field)
        }

        fun mapWhiteBalance() {
            handled.addAll(WB_FIELDS)
            val mode = v["WhiteBalance"]?.trim()
            val modeKey = mode?.lowercase()
            val incTemp = raw.number("IncrementalTemperature")
            val incTint = raw.number("IncrementalTint")
            if (incTemp != null || incTint != null) {
                if (incTemp != null && incTemp != 0.0) {
                    put(DevelopParam.TEMPERATURE, incTemp, "IncrementalTemperature")
                    note("IncrementalTemperature", v.getValue("IncrementalTemperature"), NoteKind.APPROXIMATED, "")
                }
                if (incTint != null && incTint != 0.0) {
                    put(DevelopParam.TINT, incTint, "IncrementalTint")
                    note("IncrementalTint", v.getValue("IncrementalTint"), NoteKind.APPROXIMATED, "")
                }
                return
            }
            when {
                modeKey == null || modeKey == "as shot" -> {
                    // Without a mode, a Kelvin value still says what the preset wants.
                    if (modeKey == null) absoluteWhiteBalance(raw.number("Temperature"), raw.number("Tint"), "Temperature")
                }
                modeKey == "auto" -> note("WhiteBalance", mode, NoteKind.NOT_SUPPORTED, "Auto white balance isn't run when a preset is applied; use the editor's Auto.")
                modeKey == "custom" -> absoluteWhiteBalance(raw.number("Temperature"), raw.number("Tint"), "Temperature")
                modeKey in NAMED_WB -> {
                    val (k, t) = NAMED_WB.getValue(modeKey)
                    absoluteWhiteBalance(raw.number("Temperature") ?: k, raw.number("Tint") ?: t, "WhiteBalance")
                }
                else -> note("WhiteBalance", mode, NoteKind.UNKNOWN, "Unknown white balance '$mode'; left as shot.")
            }
        }

        fun absoluteWhiteBalance(kelvin: Double?, tint: Double?, field: String) {
            if (kelvin != null && kelvin in 1500.0..50000.0) {
                val temp = presetCamTemperature(kelvin)
                if (abs(temp) >= 0.5) put(DevelopParam.TEMPERATURE, temp, field)
                note(field, "${kelvin.toInt()} K", NoteKind.APPROXIMATED, "A raw white balance (${kelvin.toInt()} K) is applied as a shift from daylight; how it looks depends on the photo.")
            }
            if (tint != null) {
                val t = (tint - DAYLIGHT_TINT) * RAW_TINT_SCALE
                if (abs(t) >= 0.5) {
                    put(DevelopParam.TINT, t, "Tint")
                    note("Tint", formatLuaNumber(tint), NoteKind.APPROXIMATED, "")
                }
            }
        }

        fun mapGrayscale() {
            handled.add("ConvertToGrayscale")
            handled.add("Treatment")
            val gray = raw.flag("ConvertToGrayscale")
            if (gray == true) {
                put(DevelopParam.BW, 1.0, "ConvertToGrayscale")
                applied.add("ConvertToGrayscale")
            } else if (gray == null && v["Treatment"]?.trim()?.lowercase()?.startsWith("black") == true) {
                put(DevelopParam.BW, 1.0, "Treatment")
                note("Treatment", v.getValue("Treatment"), NoteKind.APPROXIMATED, "")
            }
        }

        fun mapCurves(): ImportedToneCurve {
            handled.addAll(CURVE_FIELDS)
            val masterPoints = raw.curves["ToneCurvePV2012"] ?: raw.curves["ToneCurve"].takeIf { MODERN_TONE.none { it in v } }
            val curve = ImportedToneCurve(
                parametric = ParametricCurve(
                    shadows = raw.number("ParametricShadows")?.toFloat() ?: 0f,
                    darks = raw.number("ParametricDarks")?.toFloat() ?: 0f,
                    lights = raw.number("ParametricLights")?.toFloat() ?: 0f,
                    highlights = raw.number("ParametricHighlights")?.toFloat() ?: 0f,
                    shadowSplit = raw.number("ParametricShadowSplit")?.toFloat() ?: ParametricCurve.DEFAULT_SHADOW_SPLIT,
                    midtoneSplit = raw.number("ParametricMidtoneSplit")?.toFloat() ?: ParametricCurve.DEFAULT_MIDTONE_SPLIT,
                    highlightSplit = raw.number("ParametricHighlightSplit")?.toFloat() ?: ParametricCurve.DEFAULT_HIGHLIGHT_SPLIT,
                ),
                master = PointCurve(masterPoints.orEmpty()),
                red = PointCurve(raw.curves["ToneCurvePV2012Red"].orEmpty()),
                green = PointCurve(raw.curves["ToneCurvePV2012Green"].orEmpty()),
                blue = PointCurve(raw.curves["ToneCurvePV2012Blue"].orEmpty()),
            )
            // The editor has Lightroom's curves now: the parametric sliders map one to one and the
            // point curves become PresetCam's own (0..255 to 0..1).
            val p = curve.parametric
            put(DevelopParam.CURVE_HIGHLIGHTS, p.highlights.toDouble(), "ParametricHighlights")
            put(DevelopParam.CURVE_LIGHTS, p.lights.toDouble(), "ParametricLights")
            put(DevelopParam.CURVE_DARKS, p.darks.toDouble(), "ParametricDarks")
            put(DevelopParam.CURVE_SHADOWS, p.shadows.toDouble(), "ParametricShadows")
            put(DevelopParam.CURVE_SPLIT_SHADOWS, p.shadowSplit.toDouble(), "ParametricShadowSplit")
            put(DevelopParam.CURVE_SPLIT_MIDTONES, p.midtoneSplit.toDouble(), "ParametricMidtoneSplit")
            put(DevelopParam.CURVE_SPLIT_HIGHLIGHTS, p.highlightSplit.toDouble(), "ParametricHighlightSplit")
            if (!p.isIdentity) applied.add("ParametricShadows")
            fun points(c: PointCurve) = if (c.isIdentity) emptyList() else c.points.map { DevelopCurvePoint(it.x / 255f, it.y / 255f) }
            pointCurves = PointCurves.NONE
                .with(CurveChannel.MASTER, points(curve.master))
                .with(CurveChannel.RED, points(curve.red))
                .with(CurveChannel.GREEN, points(curve.green))
                .with(CurveChannel.BLUE, points(curve.blue))
            val pv = if (raw.curves["ToneCurvePV2012"] != null) "ToneCurvePV2012" else "ToneCurve"
            if (!curve.master.isIdentity) applied.add(pv)
            if (!curve.red.isIdentity) applied.add("ToneCurvePV2012Red")
            if (!curve.green.isIdentity) applied.add("ToneCurvePV2012Green")
            if (!curve.blue.isIdentity) applied.add("ToneCurvePV2012Blue")
            return curve
        }

        fun mapCalibration(): CameraCalibration {
            handled.addAll(CALIBRATION_FIELDS)
            fun n(field: String): Float = raw.number(field)?.toFloat()?.coerceIn(-100f, 100f) ?: 0f
            val c = CameraCalibration(n("ShadowTint"), n("RedHue"), n("RedSaturation"), n("GreenHue"), n("GreenSaturation"), n("BlueHue"), n("BlueSaturation"))
            for (field in CALIBRATION_FIELDS) {
                val text = v[field] ?: continue
                val entry = LightroomFieldCatalog[field] ?: continue
                if (entry.isNeutral(text)) continue
                // The primaries go to the Calibration sliders; Shadow tint is only kept.
                val param = entry.param
                if (param != null) {
                    put(param, n(field).toDouble(), field)
                    applied.add(field)
                } else {
                    note(field, text, NoteKind.KEPT, "")
                }
            }
            return c
        }

        fun mapRest() {
            for ((name, text) in v) {
                if (name in handled) continue
                val field = LightroomFieldCatalog[name]
                if (field == null) {
                    if (!looksNeutral(text)) note(name, text, NoteKind.UNKNOWN, "PresetCam doesn't know this Lightroom setting.")
                    continue
                }
                when (field.support) {
                    FieldSupport.METADATA -> Unit
                    FieldSupport.MAPPED -> {
                        val param = field.param ?: continue
                        val number = raw.number(name) ?: raw.flag(name)?.let { if (it) 1.0 else 0.0 }
                        if (number == null) {
                            note(name, text, NoteKind.UNKNOWN, "The value isn't a number.")
                        } else {
                            put(param, number, name)
                            applied.add(name)
                        }
                    }
                    FieldSupport.APPROXIMATE -> {
                        if (field.isNeutral(text)) continue
                        val param = field.param
                        val number = raw.number(name)
                        if (param != null && number != null) put(param, number, name)
                        note(name, text, NoteKind.APPROXIMATED, field.note)
                    }
                    FieldSupport.KEPT, FieldSupport.MISSING -> {
                        if (!field.isNeutral(text)) note(name, text, NoteKind.NOT_SUPPORTED, field.note)
                    }
                }
            }
        }

        /**
         * Split toning from before Lightroom 10 had no Blending slider; Lightroom opens such
         * presets with Blending at 100, so the colours spread across the whole tonal range.
         */
        fun mapSplitToningBlending() {
            if ("ColorGradeBlending" in v) return
            val used = SPLIT_TONING.any { f -> v[f]?.let { LightroomFieldCatalog[f]?.isNeutral(it) == false } == true }
            if (!used) return
            put(DevelopParam.GRADE_BLENDING, LEGACY_SPLIT_TONING_BLENDING, "ColorGradeBlending")
            notes.add(
                ImportNote(
                    "ColorGradeBlending",
                    formatLuaNumber(LEGACY_SPLIT_TONING_BLENDING),
                    NoteKind.APPROXIMATED,
                    LightroomPanel.COLOR_GRADING,
                    Impact.LOW,
                    "Split toning from an older Lightroom; Blending is set to 100 as Lightroom does.",
                ),
            )
        }

        fun mapNested() {
            for (name in raw.nested) {
                val field = LightroomFieldCatalog[name]
                val value = if (name == "Look") raw.lookName ?: "unnamed profile" else "present"
                when {
                    field == null -> note(name, value, NoteKind.UNKNOWN, "PresetCam doesn't know this Lightroom setting.")
                    field.support == FieldSupport.METADATA -> Unit
                    name == "Look" -> note(name, value, NoteKind.NOT_SUPPORTED, "This preset uses the Lightroom profile '$value'; its colour look isn't applied.", Impact.HIGH)
                    else -> note(name, value, NoteKind.NOT_SUPPORTED, field.note)
                }
            }
        }

        /** Settings whose value was outside PresetCam's range and got clamped. */
        fun reportClamped(settings: DevelopSettings) {
            for ((param, entry) in requested) {
                val (field, wanted) = entry
                val got = settings[param].toDouble()
                if (param in HUES || param == DevelopParam.BW) continue
                if (abs(got - wanted) > maxOf(param.step.toDouble(), 0.5) + 1e-6) {
                    notes.add(
                        ImportNote(
                            field,
                            formatLuaNumber(wanted),
                            NoteKind.APPROXIMATED,
                            LightroomFieldCatalog[field]?.panel,
                            Impact.LOW,
                            "Outside PresetCam's ${DevelopSettings.fullLabel(param)} range; set to ${param.format(got.toFloat())}.",
                        ),
                    )
                }
            }
        }

        /** An unknown setting at 0, empty or off almost always changes nothing, so it isn't reported. */
        fun looksNeutral(text: String): Boolean {
            val t = text.trim()
            return t.isEmpty() || parseLightroomNumber(t) == 0.0 || parseLightroomFlag(t) == false
        }
    }

    /**
     * PresetCam's temperature slider (-100 to 100) for a raw preset's Kelvin value: the mired
     * shift from daylight, run back through the slider curve the editor uses
     * ([DevelopUniforms.miredShift]: mired = K · t · (0.35 + 0.65 |t|), t = slider / 100, K the
     * warm or cool range). A higher Kelvin value warms the photo, as in Lightroom.
     */
    fun presetCamTemperature(kelvin: Double): Double {
        val mired = 1e6 / DAYLIGHT_KELVIN - 1e6 / kelvin
        val range = if (mired < 0.0) DevelopUniforms.WB_MIRED_COOL.toDouble() else DevelopUniforms.WB_MIRED_WARM.toDouble()
        val m = (abs(mired) / range).coerceAtMost(1.0)
        val t = (-0.35 + sqrt(0.35 * 0.35 + 4 * 0.65 * m)) / (2 * 0.65)
        return sign(mired) * t.coerceIn(0.0, 1.0) * 100.0
    }

    const val DEFAULT_NAME: String = "Imported preset"
    const val LEGACY_BRIGHTNESS_EV: Double = 0.5
    const val LEGACY_CONTRAST_SCALE: Double = 0.8
    const val LEGACY_BLACKS_SCALE: Double = 1.0
    const val LEGACY_SPLIT_TONING_BLENDING: Double = 100.0
}
