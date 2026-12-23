package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.CurveChannel
import com.presetcam.domain.develop.CurvePoint as DevelopCurvePoint
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.PointCurves
import com.presetcam.domain.develop.DevelopSettings
import kotlinx.serialization.Serializable

/**
 * Lightroom's Calibration panel: the shadows tint and the hue and saturation of the three
 * primaries, -100 to +100 each. PresetCam has no Calibration panel yet, so these are kept for a
 * later engine; film-look presets lean on them heavily.
 */
@Serializable
data class CameraCalibration(
    val shadowTint: Float = 0f,
    val redHue: Float = 0f,
    val redSaturation: Float = 0f,
    val greenHue: Float = 0f,
    val greenSaturation: Float = 0f,
    val blueHue: Float = 0f,
    val blueSaturation: Float = 0f,
) {
    val isNeutral: Boolean get() = this == NEUTRAL

    companion object {
        val NEUTRAL: CameraCalibration = CameraCalibration()
    }
}

/** What happened to one Lightroom setting during the import. */
enum class NoteKind(val label: String) {
    /** Applied, but PresetCam's control works a little differently, so the result is close, not exact. */
    APPROXIMATED("Approximated"),

    /** Kept with the import for a later PresetCam feature, not applied to the photo yet. */
    KEPT("Kept, not applied yet"),

    /** PresetCam can't apply it. */
    NOT_SUPPORTED("Not in PresetCam"),

    /** A setting the importer doesn't know (a newer Lightroom, or another tool). */
    UNKNOWN("Unknown setting"),
}

/** One line of the import report: a Lightroom setting that didn't map exactly. */
data class ImportNote(
    val field: String,
    val value: String,
    val kind: NoteKind,
    val panel: LightroomPanel?,
    val impact: Impact,
    val message: String,
)

/**
 * A Lightroom preset turned into PresetCam terms: the slider [settings] to apply, the
 * [toneCurve] and [calibration] PresetCam can't apply yet (kept so nothing is lost), and a report
 * of every setting that didn't map exactly, most important first. Settings left at their neutral
 * value are never reported.
 */
data class PresetImportResult(
    val name: String,
    val group: String?,
    val uuid: String?,
    val format: PresetFormat,
    val settings: DevelopSettings,
    val toneCurve: ImportedToneCurve,
    val calibration: CameraCalibration,
    /** The Lightroom creative profile the preset relies on, if any (its look isn't applied). */
    val profileLook: String?,
    /** Lightroom names of the settings applied exactly. */
    val appliedFields: List<String>,
    val notes: List<ImportNote>,
) {
    val approximated: List<ImportNote> get() = notes.filter { it.kind == NoteKind.APPROXIMATED }
    val notApplied: List<ImportNote> get() = notes.filter { it.kind != NoteKind.APPROXIMATED }

    /** True when something that shapes the look (a curve, calibration, a profile, masks) can't be applied yet. */
    val missesImportantParts: Boolean get() = notApplied.any { it.impact == Impact.HIGH }

    /** Panels with settings PresetCam couldn't apply, for a one-line warning in the editor. */
    val missingPanels: List<LightroomPanel> get() = notApplied.mapNotNull { it.panel }.distinct()

    /** A one-line summary for the editor: "28 settings applied, 2 approximated, 1 not applied (Tone curve)". */
    fun summaryLine(): String {
        val applied = appliedFields.size + approximated.size
        val parts = mutableListOf("$applied ${if (applied == 1) "setting" else "settings"} applied")
        if (approximated.isNotEmpty()) parts += "${approximated.size} approximated"
        val missing = notApplied
        if (missing.isNotEmpty()) {
            val panels = missingPanels.joinToString(", ") { it.label }
            parts += "${missing.size} not applied" + if (panels.isNotEmpty()) " ($panels)" else ""
        }
        return parts.joinToString(", ")
    }

    /**
     * The settings at [amount] of their strength (0 to 2, 1 is the preset as made), as
     * Lightroom's preset Amount slider does: each slider moves the same share of the way from its
     * default. Hues and switches keep their values, because half a hue means nothing.
     */
    fun settingsAt(amount: Float): DevelopSettings {
        val a = amount.coerceIn(0f, MAX_AMOUNT)
        if (a == 1f) return settings
        val scaled = settings.values.mapValues { (p, v) -> if (p in UNSCALED) v else p.default + (v - p.default) * a }
        // The point curves move toward the straight line by the same amount, and the profile stays.
        fun soften(points: List<DevelopCurvePoint>) = points.map { DevelopCurvePoint(it.x, (it.x + (it.y - it.x) * a).coerceIn(0f, 1f)) }
        val c = settings.curve
        val curve = PointCurves.NONE
            .with(CurveChannel.MASTER, soften(c.master))
            .with(CurveChannel.RED, soften(c.red))
            .with(CurveChannel.GREEN, soften(c.green))
            .with(CurveChannel.BLUE, soften(c.blue))
        return DevelopSettings(profile = settings.profile).with(scaled).with(curve)
    }

    companion object {
        const val MAX_AMOUNT: Float = 2f

        /** Settings whose value is a choice, not a strength. */
        val UNSCALED: Set<DevelopParam> = setOf(
            DevelopParam.BW,
            DevelopParam.GRADE_SHADOW_HUE,
            DevelopParam.GRADE_MID_HUE,
            DevelopParam.GRADE_HIGH_HUE,
            DevelopParam.GRADE_GLOBAL_HUE,
            DevelopParam.GRADE_BLENDING,
            DevelopParam.GRADE_BALANCE,
            DevelopParam.CURVE_SPLIT_SHADOWS,
            DevelopParam.CURVE_SPLIT_MIDTONES,
            DevelopParam.CURVE_SPLIT_HIGHLIGHTS,
            DevelopParam.VIGNETTE_MIDPOINT,
            DevelopParam.VIGNETTE_FEATHER,
            DevelopParam.VIGNETTE_ROUNDNESS,
            DevelopParam.GRAIN_SIZE,
            DevelopParam.GRAIN_ROUGHNESS,
            DevelopParam.SHARPEN_RADIUS,
            DevelopParam.SHARPEN_DETAIL,
            DevelopParam.SHARPEN_MASKING,
            DevelopParam.NOISE_DETAIL,
            DevelopParam.COLOR_NOISE_DETAIL,
        )
    }
}
