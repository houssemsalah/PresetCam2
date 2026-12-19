package com.presetcam.data.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** What a backup holds, written first in the file so a restore can say what it will bring back. */
@Serializable
data class BackupManifest(
    val format: String = FORMAT_ID,
    val version: Int = CURRENT_VERSION,
    val createdAtEpochMs: Long,
    val appVersion: String,
    val presets: Int = 0,
    val edits: Int = 0,
    val settings: Boolean = false,
    val proVideo: Boolean = false,
    val session: Boolean = false,
) {
    companion object {
        const val FORMAT_ID: String = "presetcam.backup"
        const val CURRENT_VERSION: Int = 1
    }
}

/**
 * The parts of a backup, each as the JSON its own store already reads and writes: [config] is a
 * "presetcam.config" file (presets and Camera Assistant settings), [edits] maps EditStore keys to
 * photo documents. A null part was not in the backup.
 */
data class BackupContents(
    val manifest: BackupManifest,
    val config: String? = null,
    val proVideo: String? = null,
    val session: String? = null,
    val care: String? = null,
    val edits: Map<String, String> = emptyMap(),
)

sealed interface BackupReadResult {
    data class Success(val contents: BackupContents) : BackupReadResult
    data class Failure(val message: String) : BackupReadResult
}

/**
 * A PresetCam backup is a zip of small JSON files:
 *
 *     manifest.json, config.json, pro-video.json, session.json, care.json, edits/<key>.json
 *
 * Reading is defensive because a backup can come from anywhere (a cloud drive, a chat): only
 * those names are read, an edit key must be 32 lowercase hex characters (so nothing can be
 * written outside the edits folder), and entry, total and count limits stop a zip bomb.
 * Unknown entries are skipped, so a newer app's backup still restores what this one knows.
 */
object BackupArchive {
    const val MIME_TYPE: String = "application/zip"
    const val FILE_EXTENSION: String = "pcbackup"

    private const val MANIFEST = "manifest.json"
    private const val CONFIG = "config.json"
    private const val PRO_VIDEO = "pro-video.json"
    private const val SESSION = "session.json"
    private const val CARE = "care.json"
    private const val EDITS_DIR = "edits/"
    private const val JSON_SUFFIX = ".json"
    private val EDIT_KEY = Regex("[0-9a-f]{32}")

    const val MAX_ENTRY_BYTES: Int = 4_000_000
    const val MAX_TOTAL_BYTES: Long = 64L * 1024 * 1024
    const val MAX_EDITS: Int = 2_000
    private const val MAX_ENTRIES: Int = MAX_EDITS + 32
    private const val CHUNK_BYTES: Int = 16_384

    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun isEditKey(key: String): Boolean = EDIT_KEY.matches(key)

    @Throws(IOException::class)
    fun write(contents: BackupContents, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            zip.setLevel(java.util.zip.Deflater.BEST_COMPRESSION)
            fun put(name: String, text: String) {
                val entry = ZipEntry(name).apply { time = contents.manifest.createdAtEpochMs }
                zip.putNextEntry(entry)
                zip.write(text.encodeToByteArray())
                zip.closeEntry()
            }
            put(MANIFEST, json.encodeToString(BackupManifest.serializer(), contents.manifest))
            contents.config?.let { put(CONFIG, it) }
            contents.proVideo?.let { put(PRO_VIDEO, it) }
            contents.session?.let { put(SESSION, it) }
            contents.care?.let { put(CARE, it) }
            contents.edits.toSortedMap().forEach { (key, text) ->
                require(isEditKey(key)) { "Bad edit key" }
                put("$EDITS_DIR$key$JSON_SUFFIX", text)
            }
        }
    }

    fun toBytes(contents: BackupContents): ByteArray = ByteArrayOutputStream().also { write(contents, it) }.toByteArray()

    fun read(input: InputStream): BackupReadResult {
        var manifest: BackupManifest? = null
        var config: String? = null
        var proVideo: String? = null
        var session: String? = null
        var care: String? = null
        val edits = LinkedHashMap<String, String>()
        var total = 0L
        var entries = 0
        try {
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries++
                    if (entries > MAX_ENTRIES) return BackupReadResult.Failure("The backup has too many files")
                    if (entry.isDirectory) continue
                    val name = entry.name
                    val editKey = name.takeIf { it.startsWith(EDITS_DIR) && it.endsWith(JSON_SUFFIX) }
                        ?.removePrefix(EDITS_DIR)?.removeSuffix(JSON_SUFFIX)
                    val wanted = name in setOf(MANIFEST, CONFIG, PRO_VIDEO, SESSION, CARE) || (editKey != null && isEditKey(editKey))
                    if (!wanted) continue
                    val text = readEntry(zip) ?: return BackupReadResult.Failure("A file in the backup is too large")
                    total += text.length
                    if (total > MAX_TOTAL_BYTES) return BackupReadResult.Failure("The backup is too large")
                    when {
                        name == MANIFEST -> manifest = decodeManifest(text) ?: return BackupReadResult.Failure("The backup's description is damaged")
                        name == CONFIG -> config = text
                        name == PRO_VIDEO -> proVideo = text
                        name == SESSION -> session = text
                        name == CARE -> care = text
                        editKey != null -> {
                            if (edits.size >= MAX_EDITS) return BackupReadResult.Failure("The backup has too many photo edits")
                            edits[editKey] = text
                        }
                    }
                }
            }
        } catch (e: ZipException) {
            return BackupReadResult.Failure("Not a PresetCam backup (the file isn't a zip)")
        } catch (e: IOException) {
            return BackupReadResult.Failure("Could not read the backup: ${e.message.orEmpty()}")
        }
        val m = manifest ?: return BackupReadResult.Failure("Not a PresetCam backup")
        if (m.format != BackupManifest.FORMAT_ID) return BackupReadResult.Failure("Not a PresetCam backup")
        if (m.version > BackupManifest.CURRENT_VERSION) {
            return BackupReadResult.Failure("This backup was made by a newer PresetCam. Update the app to restore it")
        }
        return BackupReadResult.Success(BackupContents(m, config, proVideo, session, care, edits))
    }

    /**
     * A digest of everything except the time the backup was made: equal when nothing changed, so
     * "keep the backup up to date" only rewrites the file after a real change.
     */
    fun fingerprint(contents: BackupContents): String {
        val digest = MessageDigest.getInstance("SHA-256")
        fun add(label: String, text: String?) {
            digest.update(label.encodeToByteArray())
            digest.update(0)
            digest.update((text ?: "\u0000null").encodeToByteArray())
            digest.update(0)
        }
        add(CONFIG, contents.config?.let(::withoutExportTime))
        add(PRO_VIDEO, contents.proVideo)
        add(SESSION, contents.session)
        add(CARE, contents.care)
        contents.edits.toSortedMap().forEach { (key, text) -> add(key, text) }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** The config file carries its own export time; it must not count as a change. */
    private fun withoutExportTime(config: String): String = config.replace(Regex("\"exportedAtEpochMs\"\\s*:\\s*\\d+"), "")

    private fun decodeManifest(text: String): BackupManifest? = try {
        json.decodeFromString(BackupManifest.serializer(), text)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun readEntry(zip: ZipInputStream): String? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(CHUNK_BYTES)
        while (true) {
            val n = zip.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > MAX_ENTRY_BYTES) return null
        }
        return out.toByteArray().decodeToString()
    }
}
