package com.presetcam.domain.presetimport

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Why a file couldn't be imported, for the editor's message. */
enum class ImportFailure {
    EMPTY,
    TOO_LARGE,
    UNKNOWN_FORMAT,
    LUT_FILE,
    NOT_A_DEVELOP_PRESET,
    MALFORMED,
    NO_SETTINGS,
}

/** The outcome of importing one file. */
sealed interface PresetImportOutcome {
    data class Imported(val result: PresetImportResult) : PresetImportOutcome

    data class Failed(val reason: ImportFailure, val message: String) : PresetImportOutcome
}

/**
 * Imports Lightroom develop presets: .xmp (Lightroom Classic 7.3+, Lightroom, Camera Raw, or a
 * photo's sidecar), .lrtemplate (Lightroom Classic 7.2 and older) and DNG files that carry
 * their settings in XMP (Lightroom mobile presets). The format is told from the content, not
 * the file name, so a renamed file still imports.
 *
 * Pure Kotlin with no Android calls: read the file's bytes on a background thread, pass them
 * here, and apply [PresetImportResult.settings] to the photo.
 */
object LightroomPresetImporter {
    /** A preset is a few kilobytes; anything over this isn't a text preset. */
    const val MAX_TEXT_BYTES: Int = 4 * 1024 * 1024

    /** DNG presets carry a photo, so they can be large. */
    const val MAX_DNG_BYTES: Int = 64 * 1024 * 1024

    /** The extensions the file picker should offer. */
    val FILE_EXTENSIONS: List<String> = listOf("xmp", "lrtemplate", "dng")

    fun import(bytes: ByteArray, fileName: String? = null): PresetImportOutcome {
        if (bytes.isEmpty()) return PresetImportOutcome.Failed(ImportFailure.EMPTY, "The file is empty.")
        val fallbackName = fileName?.substringAfterLast('/')?.substringBeforeLast('.')
        return try {
            when {
                isTiff(bytes) -> importDng(bytes, fallbackName)
                bytes.size > MAX_TEXT_BYTES -> PresetImportOutcome.Failed(ImportFailure.TOO_LARGE, "The file is too large to be a Lightroom preset.")
                else -> importText(decodeText(bytes), fallbackName)
            }
        } catch (e: NotDevelopPresetException) {
            PresetImportOutcome.Failed(ImportFailure.NOT_A_DEVELOP_PRESET, e.message ?: "This isn't a develop preset.")
        } catch (e: PresetParseException) {
            PresetImportOutcome.Failed(ImportFailure.MALFORMED, e.message ?: "The file couldn't be read.")
        } catch (e: IndexOutOfBoundsException) {
            // A file cut off mid-way; the parsers check bounds, this is the last line of defence.
            PresetImportOutcome.Failed(ImportFailure.MALFORMED, "The file ends unexpectedly.")
        }
    }

    /** Imports several files, each on its own: one bad file doesn't stop the others. */
    /**
     * Reads at most one byte past [MAX_DNG_BYTES] from [input], so an endless or huge stream
     * can't exhaust memory, then imports it. The caller owns and closes the stream. Works on
     * every Android version (no InputStream.readNBytes, which needs API 33).
     */
    fun import(input: InputStream, fileName: String? = null): PresetImportOutcome {
        val bytes = try {
            readAtMost(input, MAX_DNG_BYTES + 1)
        } catch (e: IOException) {
            return PresetImportOutcome.Failed(ImportFailure.MALFORMED, "The file couldn't be read: ${e.message ?: "read error"}.")
        }
        return import(bytes, fileName)
    }

    fun importAll(files: List<Pair<String?, ByteArray>>): List<PresetImportOutcome> = files.map { (name, bytes) -> import(bytes, name) }

    /** What kind of file [text] is, from its content. */
    fun detect(text: String): PresetFormat? {
        val head = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        return when {
            XMP_MARKERS.any { text.contains(it) } -> PresetFormat.XMP
            LRTEMPLATE_START.containsMatchIn(stripLuaComments(head.take(4096))) -> PresetFormat.LRTEMPLATE
            else -> null
        }
    }

    private fun importText(text: String, fallbackName: String?): PresetImportOutcome {
        val raw = when (detect(text)) {
            PresetFormat.XMP, PresetFormat.DNG -> XmpPresetParser.parse(text)
            PresetFormat.LRTEMPLATE -> LrTemplateParser.parse(text)
            null -> return if (looksLikeCube(text)) {
                PresetImportOutcome.Failed(ImportFailure.LUT_FILE, "This is a .cube LUT, not a Lightroom preset; import it as a LUT.")
            } else {
                PresetImportOutcome.Failed(ImportFailure.UNKNOWN_FORMAT, "This isn't a Lightroom preset (.xmp or .lrtemplate).")
            }
        }
        return finish(raw, fallbackName)
    }

    private fun importDng(bytes: ByteArray, fallbackName: String?): PresetImportOutcome {
        if (bytes.size > MAX_DNG_BYTES) return PresetImportOutcome.Failed(ImportFailure.TOO_LARGE, "The DNG is too large to read as a preset.")
        val packet = extractXmpPacket(bytes)
            ?: return PresetImportOutcome.Failed(ImportFailure.NO_SETTINGS, "This image has no Lightroom settings in it.")
        return finish(XmpPresetParser.parse(packet, PresetFormat.DNG), fallbackName)
    }

    private fun finish(raw: RawPreset, fallbackName: String?): PresetImportOutcome {
        if (!raw.hasSettings) return PresetImportOutcome.Failed(ImportFailure.NO_SETTINGS, "The preset has no develop settings.")
        return PresetImportOutcome.Imported(LightroomPresetMapper.map(raw, fallbackName))
    }

    /**
     * The XMP packet inside a DNG (or any TIFF or JPEG): XMP is stored as plain UTF-8 between
     * `<x:xmpmeta` and `</x:xmpmeta>`, so it can be found without parsing the image's structure.
     */
    internal fun extractXmpPacket(bytes: ByteArray): String? {
        val latin = String(bytes, StandardCharsets.ISO_8859_1)
        val start = latin.indexOf("<x:xmpmeta")
        if (start < 0) return null
        val endTag = "</x:xmpmeta>"
        val end = latin.indexOf(endTag, start)
        if (end < 0) return null
        val slice = bytes.copyOfRange(start, end + endTag.length)
        return decodeText(slice)
    }

    /** UTF-8 by default; UTF-16 when the file starts with its byte-order mark. */
    internal fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        val offset = if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) 3 else 0
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(java.nio.ByteBuffer.wrap(bytes, offset, bytes.size - offset)).toString()
        } catch (e: CharacterCodingException) {
            // Old Windows presets are sometimes Latin-1; every byte is valid there.
            String(bytes, offset, bytes.size - offset, StandardCharsets.ISO_8859_1)
        }
    }

    private fun isTiff(bytes: ByteArray): Boolean = bytes.size >= 4 &&
        ((bytes[0] == 'I'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 42.toByte() && bytes[3] == 0.toByte()) ||
            (bytes[0] == 'M'.code.toByte() && bytes[1] == 'M'.code.toByte() && bytes[2] == 0.toByte() && bytes[3] == 42.toByte()))

    private fun looksLikeCube(text: String): Boolean = CUBE_MARKER.containsMatchIn(text.take(8192))

    private fun stripLuaComments(text: String): String = text.lineSequence().filterNot { it.trimStart().startsWith("--") }.joinToString("\n")

    private val XMP_MARKERS = listOf("<x:xmpmeta", "<rdf:RDF", XmpPresetParser.CRS_NS)
    private val LRTEMPLATE_START = Regex("^\\s*(?:[A-Za-z_][A-Za-z0-9_]*\\s*=\\s*|return\\s+)?\\{")
    private val CUBE_MARKER = Regex("^\\s*LUT_(?:3D|1D)_SIZE\\s+\\d+", RegexOption.MULTILINE)
}

internal fun readAtMost(input: InputStream, limit: Int): ByteArray {
    val out = ByteArrayOutputStream(minOf(limit, READ_CHUNK))
    val buffer = ByteArray(READ_CHUNK)
    var total = 0
    while (total < limit) {
        val n = input.read(buffer, 0, minOf(buffer.size, limit - total))
        if (n < 0) break
        out.write(buffer, 0, n)
        total += n
    }
    return out.toByteArray()
}

private const val READ_CHUNK = 64 * 1024
