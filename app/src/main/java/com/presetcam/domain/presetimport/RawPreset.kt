package com.presetcam.domain.presetimport

import kotlinx.serialization.Serializable

/** The file formats the Lightroom preset importer reads. */
enum class PresetFormat(val label: String) {
    /** A Lightroom Classic 7.3+ / Lightroom (cloud) / Camera Raw preset, or a photo's .xmp sidecar. */
    XMP("Lightroom XMP preset"),

    /** A Lightroom Classic 7.2 or older preset: a Lua table. */
    LRTEMPLATE("Lightroom .lrtemplate preset"),

    /** A DNG that carries its develop settings in an embedded XMP packet (Lightroom mobile presets). */
    DNG("DNG with embedded Lightroom settings"),
}

/** One point of a Lightroom point curve, on Lightroom's 0 to 255 scale. */
@Serializable
data class CurvePoint(val x: Float, val y: Float)

/**
 * A preset as Lightroom wrote it, before any mapping: the same shape whatever file it came from.
 *
 * Scalar settings are kept by their Lightroom (crs) name, as text, exactly as written, so the
 * mapper decides what each one means. Point curves are decoded to points. Settings that are
 * themselves structures (local corrections, a profile's look) are only named in [nested], with
 * the look's name in [lookName], because PresetCam cannot apply them.
 */
data class RawPreset(
    val format: PresetFormat,
    val name: String?,
    val group: String?,
    val uuid: String?,
    val values: Map<String, String>,
    val curves: Map<String, List<CurvePoint>>,
    val nested: Set<String>,
    val lookName: String?,
) {
    /** The setting [field] as a number, or null when it is missing or not a finite number. */
    fun number(field: String): Double? = values[field]?.let(::parseLightroomNumber)

    /** The setting [field] as a switch: Lightroom writes True/False, Lua writes true/false or 1/0. */
    fun flag(field: String): Boolean? = values[field]?.let(::parseLightroomFlag)

    /** True when the preset carries any develop setting at all. */
    val hasSettings: Boolean get() = values.isNotEmpty() || curves.isNotEmpty() || nested.isNotEmpty()
}

/** Lightroom writes numbers as "+0.35", "-12", "5500"; Lua writes 0.35 or 1e-3. */
fun parseLightroomNumber(text: String): Double? {
    val t = text.trim().removePrefix("+")
    if (t.isEmpty()) return null
    val v = t.toDoubleOrNull() ?: return null
    return if (v.isFinite()) v else null
}

fun parseLightroomFlag(text: String): Boolean? = when (text.trim().lowercase()) {
    "true", "1", "yes" -> true
    "false", "0", "no" -> false
    else -> null
}

/**
 * Cleans a point curve as Lightroom would read it: points inside 0 to 255, sorted by input, one
 * point per input. A curve with fewer than two points after that is no curve.
 */
fun cleanCurve(points: List<CurvePoint>): List<CurvePoint> {
    val inRange = points
        .filter { it.x.isFinite() && it.y.isFinite() }
        .map { CurvePoint(it.x.coerceIn(0f, 255f), it.y.coerceIn(0f, 255f)) }
        .sortedBy { it.x }
    val unique = ArrayList<CurvePoint>(inRange.size)
    for (p in inRange) {
        if (unique.isNotEmpty() && kotlin.math.abs(unique.last().x - p.x) < 1e-3f) unique[unique.lastIndex] = p else unique.add(p)
    }
    return if (unique.size >= 2) unique.take(MAX_CURVE_POINTS) else emptyList()
}

/** Lightroom allows 16 points in the editor; files written by other tools can hold more. */
const val MAX_CURVE_POINTS: Int = 64

/** Names the editor shows as the preset's own: trimmed, no control characters, not too long. */
internal fun cleanPresetName(name: String?): String? {
    val cleaned = name
        ?.filter { !it.isISOControl() }
        ?.trim()
        ?.take(MAX_NAME_LENGTH)
    return cleaned?.ifEmpty { null }
}

internal const val MAX_NAME_LENGTH: Int = 60
