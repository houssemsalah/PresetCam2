package com.presetcam.domain.presetimport

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/** One file to import: its display name (path inside an archive, or the picked file's name) and its bytes. */
class ImportSource(val name: String, val bytes: ByteArray)

/** A file that wasn't imported, with a reason the user can read. */
data class SkippedFile(val name: String, val reason: String)

class ArchiveResult(val entries: List<ImportSource>, val skipped: List<SkippedFile>, val error: String? = null)

/**
 * Reads a .zip of presets safely: never writes to disk, rejects entries that climb out of the
 * archive (`../`, absolute paths, drive letters), caps the number of entries and the total size
 * (zip bombs), and skips macOS metadata and hidden files.
 */
object ImportArchive {
    const val MAX_ENTRIES: Int = 500
    const val MAX_TOTAL_BYTES: Long = 64L * 1024 * 1024

    /** Extensions worth reading from an archive; anything else is skipped quietly. */
    val IMPORTABLE_EXTENSIONS: Set<String> = setOf("xmp", "lrtemplate", "dng", "cube", "json")

    fun isZip(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() && bytes[2] == 3.toByte() && bytes[3] == 4.toByte()

    fun extract(bytes: ByteArray): ArchiveResult = extract(ByteArrayInputStream(bytes))

    fun extract(input: InputStream): ArchiveResult {
        val entries = mutableListOf<ImportSource>()
        val skipped = mutableListOf<SkippedFile>()
        var total = 0L
        var seen = 0
        try {
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    seen++
                    if (seen > MAX_ENTRIES) {
                        return ArchiveResult(entries, skipped, "The archive has more than $MAX_ENTRIES files; only the first $MAX_ENTRIES were read.")
                    }
                    val name = entry.name
                    if (entry.isDirectory) continue
                    if (!isSafePath(name)) {
                        skipped += SkippedFile(name, "Unsafe path inside the archive")
                        continue
                    }
                    val leaf = name.substringAfterLast('/')
                    if (name.startsWith("__MACOSX/") || leaf.startsWith(".")) continue
                    val ext = leaf.substringAfterLast('.', "").lowercase()
                    if (ext !in IMPORTABLE_EXTENSIONS) {
                        skipped += SkippedFile(name, "Not a preset or LUT")
                        continue
                    }
                    val limit = if (ext == "dng") LightroomPresetImporter.MAX_DNG_BYTES else CubeLutParser.MAX_BYTES
                    val room = MAX_TOTAL_BYTES - total
                    val data = readEntry(zip, minOf(limit.toLong(), room))
                    if (data == null) {
                        if (room < limit) return ArchiveResult(entries, skipped + SkippedFile(name, "Archive is larger than 64 MB unpacked"), "The archive unpacks to more than 64 MB; the rest was skipped.")
                        skipped += SkippedFile(name, "File is too large")
                        continue
                    }
                    total += data.size
                    entries += ImportSource(name, data)
                }
            }
        } catch (e: ZipException) {
            return ArchiveResult(entries, skipped, "The archive is damaged: ${e.message.orEmpty()}")
        } catch (e: IOException) {
            return ArchiveResult(entries, skipped, "Could not read the archive: ${e.message.orEmpty()}")
        } catch (e: IllegalArgumentException) {
            // ZipInputStream throws this for names in an unexpected charset.
            return ArchiveResult(entries, skipped, "The archive has file names that can't be read.")
        }
        return ArchiveResult(entries, skipped)
    }

    /** False for absolute paths, drive letters, backslash paths and any `..` segment. */
    fun isSafePath(name: String): Boolean {
        if (name.isEmpty() || name.length > 512) return false
        if (name.startsWith("/") || name.startsWith("\\")) return false
        if (name.contains('\u0000')) return false
        if (name.length >= 2 && name[1] == ':') return false
        val segments = name.replace('\\', '/').split('/')
        return segments.none { it == ".." }
    }

    /** Reads at most [limit] bytes of the current entry; null when the entry is larger. */
    private fun readEntry(zip: ZipInputStream, limit: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var read = 0L
        while (true) {
            val n = zip.read(buf)
            if (n < 0) break
            read += n
            if (read > limit) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
