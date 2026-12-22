package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.DevelopSettings
import kotlinx.serialization.Serializable

/** Where a saved style came from. */
@Serializable
enum class StyleSource { LIGHTROOM, CUBE, EDITOR }

/**
 * A look the user brought in (a Lightroom preset or a .cube LUT) or saved from the editor.
 * Every field has a default so older files keep decoding when fields are added.
 *
 * The LUT itself is kept out of this JSON, in a blob next to it ([lutFile], 16-bit, 33³).
 */
@Serializable
data class UserStyle(
    val id: String,
    val name: String,
    val group: StyleGroup = StyleGroup.NATURAL,
    val source: StyleSource = StyleSource.LIGHTROOM,
    val settings: DevelopSettings = DevelopSettings(),
    val toneCurve: ImportedToneCurve = ImportedToneCurve(),
    val calibration: CameraCalibration? = null,
    /** File name of the LUT blob under the styles folder, for [StyleSource.CUBE]. */
    val lutFile: String? = null,
    val lutSize: Int = 0,
    /** Strength the user picked on import (0..1, never above the style as made). */
    val amount: Float = 1f,
    val createdAt: Long = 0L,
    /** Lightroom's preset uuid, when it had one (the strongest duplicate signal). */
    val uuid: String? = null,
    /** SHA-256 of what defines the look (settings and curve, or the quantised LUT). */
    val contentHash: String = "",
    /** The file the style was imported from, for "Imported from …". */
    val sourceFile: String? = null,
    /** One line for the list: "28 settings applied, 1 not applied (Tone curve)". */
    val summary: String = "",
)

/** What a candidate is, compared with the styles already saved. */
enum class DuplicateStatus {
    /** Nothing like it saved. */
    NEW,

    /** Same uuid, or same content: importing it again would add nothing. */
    ALREADY_IMPORTED,

    /** Same name, different look: the user picks Replace, Keep both or Skip. */
    NAME_CLASH,
}

/** What the user chose for a candidate on the review screen. */
enum class ImportChoice { KEEP, KEEP_BOTH, REPLACE, SKIP }

data class DuplicateMatch(val status: DuplicateStatus, val existing: UserStyle? = null)

/** Pure duplicate rules (§B6): never a silent overwrite. */
object DuplicateRules {
    /**
     * Compares a candidate ([name], optional [uuid], [contentHash]) with [existing] styles.
     * A uuid or content match wins over a name match.
     */
    fun decide(name: String, uuid: String?, contentHash: String, existing: List<UserStyle>): DuplicateMatch {
        if (uuid != null) existing.firstOrNull { it.uuid != null && it.uuid.equals(uuid, ignoreCase = true) }?.let {
            return DuplicateMatch(DuplicateStatus.ALREADY_IMPORTED, it)
        }
        if (contentHash.isNotEmpty()) existing.firstOrNull { it.contentHash == contentHash }?.let {
            return DuplicateMatch(DuplicateStatus.ALREADY_IMPORTED, it)
        }
        existing.firstOrNull { sameName(it.name, name) }?.let { return DuplicateMatch(DuplicateStatus.NAME_CLASH, it) }
        return DuplicateMatch(DuplicateStatus.NEW)
    }

    /** The default choice per status: Keep for new, Skip for already imported, Keep both for a clash. */
    fun defaultChoice(status: DuplicateStatus): ImportChoice = when (status) {
        DuplicateStatus.NEW -> ImportChoice.KEEP
        DuplicateStatus.ALREADY_IMPORTED -> ImportChoice.SKIP
        DuplicateStatus.NAME_CLASH -> ImportChoice.KEEP_BOTH
    }

    /** [name], or "name 2", "name 3"… — the first not in [taken] (case-insensitive). */
    fun uniqueName(name: String, taken: Collection<String>): String {
        val lower = taken.mapTo(HashSet()) { it.trim().lowercase() }
        val base = name.trim().ifEmpty { "Imported style" }
        if (base.lowercase() !in lower) return base
        val stem = SUFFIX.find(base)?.let { base.substring(0, it.range.first) } ?: base
        var n = 2
        while ("$stem $n".lowercase() in lower) n++
        return "$stem $n"
    }

    fun sameName(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

    private val SUFFIX = Regex("""\s+\d+$""")
}
