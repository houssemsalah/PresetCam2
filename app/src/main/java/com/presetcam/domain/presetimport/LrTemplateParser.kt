package com.presetcam.domain.presetimport

/**
 * Reads a Lightroom Classic .lrtemplate develop preset:
 *
 * ```
 * s = {
 *     id = "6D5B...", internalName = "Warm film", title = ZSTR "$$$/Presets/Warm=Warm film",
 *     type = "Develop",
 *     value = { settings = { Exposure2012 = 0.35, ToneCurvePV2012 = { 0, 0, 255, 255 } }, uuid = "6D5B..." },
 *     version = 0,
 * }
 * ```
 *
 * The settings use the same names as XMP, so both formats end up in the same [RawPreset].
 */
object LrTemplateParser {
    fun parse(text: String): RawPreset {
        val root = LuaTableParser.parseDocument(text)
        val type = root.string("type")
        if (type != null && !type.equals("Develop", ignoreCase = true)) {
            throw NotDevelopPresetException("This is a Lightroom $type preset, not a develop preset.")
        }
        val value = root.table("value")
        val settings = value?.table("settings")
            ?: root.table("settings")
            ?: throw PresetParseException("The .lrtemplate has no develop settings.")

        val values = LinkedHashMap<String, String>()
        val curves = LinkedHashMap<String, List<CurvePoint>>()
        val nested = LinkedHashSet<String>()
        var lookName: String? = null

        for ((name, v) in settings.fields) {
            when (v) {
                is LuaValue.Num -> values[name] = formatLuaNumber(v.value)
                is LuaValue.Str -> values[name] = v.value
                is LuaValue.Bool -> values[name] = if (v.value) "True" else "False"
                is LuaValue.Nil -> Unit
                is LuaValue.Table -> when {
                    XmpPresetParser.isCurveField(name) -> curves[name] = cleanCurve(flatPoints(v))
                    name == "Look" -> {
                        nested.add(name)
                        lookName = v.string("Name")
                    }
                    else -> nested.add(name)
                }
            }
        }

        return RawPreset(
            format = PresetFormat.LRTEMPLATE,
            name = cleanPresetName(root.string("internalName") ?: root.string("title")?.let(::translatedText)),
            group = null,
            uuid = (value?.string("uuid") ?: root.string("id"))?.trim()?.ifEmpty { null },
            values = values,
            curves = curves.filterValues { it.isNotEmpty() },
            nested = nested,
            lookName = cleanPresetName(lookName),
        )
    }

    /** A .lrtemplate curve is a flat list: x1, y1, x2, y2, ... */
    private fun flatPoints(table: LuaValue.Table): List<CurvePoint> {
        val numbers = table.array.mapNotNull { (it as? LuaValue.Num)?.value?.toFloat() }
        return (0 until numbers.size / 2).map { CurvePoint(numbers[2 * it], numbers[2 * it + 1]) }
    }

    /** ZSTR texts are "$$$/Key/Path=Shown text"; the shown text is the part after the first '='. */
    internal fun translatedText(text: String): String = if (text.startsWith("$$$/") && '=' in text) text.substringAfter('=') else text
}

/** The file is a Lightroom preset, but for export, import, metadata or something else. */
class NotDevelopPresetException(message: String) : Exception(message)
