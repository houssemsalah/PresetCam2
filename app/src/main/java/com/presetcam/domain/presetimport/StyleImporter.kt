package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.DevelopSettings

/** A style parsed from one file, ready for review; nothing is saved yet. */
class StyleCandidate(
    val fileName: String,
    val name: String,
    val group: StyleGroup,
    val source: StyleSource,
    val settings: DevelopSettings,
    val toneCurve: ImportedToneCurve,
    val calibration: CameraCalibration?,
    /** The LUT at storage size, for [StyleSource.CUBE]. */
    val lut: CubeLut?,
    val uuid: String?,
    val contentHash: String,
    val summary: String,
    /** The full Lightroom result (for settingsAt and the "not applied" list), when there is one. */
    val lightroom: PresetImportResult?,
) {
    /** Settings at [amount] (0..1; reducing only, as the review slider does). */
    fun settingsAt(amount: Float): DevelopSettings = lightroom?.settingsAt(amount.coerceIn(0f, 1f)) ?: settings
}

/** What one picked file turned into. */
sealed interface ImportItem {
    val fileName: String

    data class Style(val candidate: StyleCandidate) : ImportItem {
        override val fileName: String get() = candidate.fileName
    }

    /** A PresetCam camera-preset file (.json); handed to ConfigTransfer as it is today. */
    data class PresetCamFile(override val fileName: String, val text: String) : ImportItem

    data class Failed(override val fileName: String, val reason: String) : ImportItem
}

/** A candidate and how it compares with what is saved (and with earlier files in the batch). */
data class ReviewItem(val candidate: StyleCandidate, val match: DuplicateMatch, val choice: ImportChoice)

/**
 * The import pipeline, pure: bytes in, candidates out. A .zip is unpacked (one level), a .cube
 * goes to [CubeLutParser], .json to PresetCam's own format, everything else to
 * [LightroomPresetImporter]. One bad file never stops the batch.
 */
object StyleImporter {
    fun parseAll(sources: List<ImportSource>): List<ImportItem> = sources.flatMap { parse(it) }

    fun parse(source: ImportSource, allowArchive: Boolean = true): List<ImportItem> =
        try {
            parseUnguarded(source, allowArchive)
        } catch (e: OutOfMemoryError) {
            listOf(ImportItem.Failed(source.name, "The file is too large to read."))
        } catch (e: Exception) {
            // A parser fault in one file (an unexpected format, a platform XML quirk) is that
            // file's failure, never the batch's or the app's.
            listOf(ImportItem.Failed(source.name, "Couldn't read this file (${e.message ?: e.javaClass.simpleName})."))
        }

    private fun parseUnguarded(source: ImportSource, allowArchive: Boolean): List<ImportItem> {
        val name = source.name
        val bytes = source.bytes
        if (bytes.isEmpty()) return listOf(ImportItem.Failed(name, "The file is empty."))
        val ext = name.substringAfterLast('/').substringAfterLast('.', "").lowercase()
        if (ImportArchive.isZip(bytes) || ext == "zip") {
            if (!allowArchive) return listOf(ImportItem.Failed(name, "Archives inside archives aren't opened."))
            val archive = ImportArchive.extract(bytes)
            val items = mutableListOf<ImportItem>()
            archive.entries.forEach { items += parse(ImportSource("${leaf(name)}/${it.name}", it.bytes), allowArchive = false) }
            archive.skipped.forEach { items += ImportItem.Failed("${leaf(name)}/${it.name}", it.reason) }
            if (archive.error != null) items += ImportItem.Failed(name, archive.error)
            if (items.isEmpty()) items += ImportItem.Failed(name, "The archive has no presets or LUTs.")
            return items
        }
        if (ext == "cube" || CubeLutParser.looksLikeCube(head(bytes))) return listOf(parseCube(name, bytes))
        if (ext == "json") {
            if (bytes.size > LightroomPresetImporter.MAX_TEXT_BYTES) return listOf(ImportItem.Failed(name, "The file is larger than 4 MB."))
            return listOf(ImportItem.PresetCamFile(name, bytes.decodeToString()))
        }
        return when (val outcome = LightroomPresetImporter.import(bytes, leaf(name))) {
            is PresetImportOutcome.Imported -> listOf(ImportItem.Style(fromLightroom(name, outcome.result)))
            is PresetImportOutcome.Failed ->
                if (outcome.reason == ImportFailure.LUT_FILE) listOf(parseCube(name, bytes)) else listOf(ImportItem.Failed(name, outcome.message))
        }
    }

    fun fromLightroom(fileName: String, r: PresetImportResult): StyleCandidate = StyleCandidate(
        fileName = fileName,
        name = r.name.ifBlank { baseName(fileName) },
        group = StyleCategorizer.infer(r),
        source = StyleSource.LIGHTROOM,
        settings = r.settings,
        toneCurve = r.toneCurve,
        calibration = r.calibration,
        lut = null,
        uuid = r.uuid,
        contentHash = settingsHash(r.settings, r.toneCurve),
        summary = r.summaryLine(),
        lightroom = r,
    )

    private fun parseCube(fileName: String, bytes: ByteArray): ImportItem =
        when (val parsed = CubeLutParser.parse(bytes, leaf(fileName))) {
            is CubeParseResult.Failed -> ImportItem.Failed(fileName, parsed.message)
            is CubeParseResult.Ok -> {
                val lut = parsed.lut.resample(CubeLut.STORAGE_SIZE)
                val name = parsed.lut.title ?: baseName(fileName)
                ImportItem.Style(
                    StyleCandidate(
                        fileName = fileName,
                        name = name,
                        group = StyleCategorizer.fromLut(lut, name),
                        source = StyleSource.CUBE,
                        settings = DevelopSettings(),
                        toneCurve = ImportedToneCurve(),
                        calibration = null,
                        lut = lut,
                        uuid = null,
                        contentHash = lut.contentHash(),
                        summary = "3D LUT, ${parsed.lut.size}³" + if (parsed.lut.size != CubeLut.STORAGE_SIZE) " (stored at ${CubeLut.STORAGE_SIZE}³)" else "",
                        lightroom = null,
                    ),
                )
            }
        }

    /**
     * Compares each candidate with [existing] and with earlier candidates of the same batch, and
     * picks a default choice (never a silent overwrite).
     */
    fun review(candidates: List<StyleCandidate>, existing: List<UserStyle>): List<ReviewItem> {
        val earlier = mutableListOf<UserStyle>()
        return candidates.mapIndexed { i, c ->
            val vsSaved = DuplicateRules.decide(c.name, c.uuid, c.contentHash, existing)
            val match = if (vsSaved.status != DuplicateStatus.NEW) {
                vsSaved
            } else {
                val inBatch = DuplicateRules.decide(c.name, c.uuid, c.contentHash, earlier)
                // A name clash with another file of the same batch isn't a conflict: it becomes "name 2" on save.
                if (inBatch.status == DuplicateStatus.ALREADY_IMPORTED) inBatch else vsSaved
            }
            earlier += UserStyle(id = "batch-$i", name = c.name, uuid = c.uuid, contentHash = c.contentHash)
            ReviewItem(c, match, DuplicateRules.defaultChoice(match.status))
        }
    }

    /** A stable hash of what a Lightroom style does (sorted settings plus curve). */
    fun settingsHash(settings: DevelopSettings, curve: ImportedToneCurve): String {
        val sb = StringBuilder()
        settings.values.entries.sortedBy { it.key.name }.forEach { (p, v) ->
            if (v != p.default) sb.append(p.name).append('=').append(v).append(';')
        }
        if (!curve.isIdentity) sb.append(curve.toString())
        return ContentHash.of(sb.toString().encodeToByteArray())
    }

    /** "Warm Film 02.xmp" → "Warm Film 02"; also drops archive folders. */
    fun baseName(fileName: String): String = leaf(fileName).substringBeforeLast('.').ifBlank { "Imported style" }

    private fun leaf(path: String): String = path.substringAfterLast('/').substringAfterLast('\\')

    private fun head(bytes: ByteArray): String = bytes.copyOf(minOf(bytes.size, 8192)).decodeToString()
}
