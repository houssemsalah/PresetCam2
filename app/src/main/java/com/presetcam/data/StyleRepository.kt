package com.presetcam.data

import android.content.Context
import com.presetcam.domain.presetimport.CubeLut
import com.presetcam.domain.presetimport.UserStyle
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The styles file: versioned so a later format can migrate it. */
@Serializable
internal data class StyleFile(val version: Int = StyleRepository.FORMAT_VERSION, val styles: List<UserStyle> = emptyList())

/**
 * Saved user styles (imported Lightroom presets and .cube LUTs), in `filesDir/styles/`:
 * `styles.json` for the list and one `lut-<id>.bin` per LUT (16-bit, 33³, ≈ 216 KB).
 *
 * Writes go to a temp file and are renamed into place, so a crash never leaves half a file.
 * A file that can't be read is kept aside as `styles.json.bad` and the list starts empty,
 * rather than losing it on the next save.
 */
class StyleRepository(private val dir: File) {
    constructor(context: Context) : this(File(context.filesDir, DIR))

    private val mutex = Mutex()
    private val _styles = MutableStateFlow<List<UserStyle>>(emptyList())
    private var loaded = false

    /** The saved styles, newest last. Empty until [load] (or any other call) has run. */
    val styles: StateFlow<List<UserStyle>> = _styles.asStateFlow()

    suspend fun load(): List<UserStyle> = mutex.withLock { ensureLoaded() }

    /**
     * Saves [added] (each with its LUT, if any): a style whose id is already saved replaces it
     * (to replace, give the new style the old one's id, so anything pointing at it still works);
     * any other is added.
     */
    suspend fun save(added: List<Pair<UserStyle, CubeLut?>>): List<UserStyle> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = ensureLoaded().toMutableList()
            added.forEach { (style, lut) ->
                val id = style.id
                var stored = style
                if (lut != null) {
                    val file = lutFileName(id)
                    writeAtomically(File(dir, file), lut.toBytes())
                    stored = stored.copy(lutFile = file, lutSize = lut.size)
                }
                val at = current.indexOfFirst { it.id == id }
                if (at >= 0) {
                    val old = current[at]
                    if (old.lutFile != null && old.lutFile != stored.lutFile) File(dir, old.lutFile).delete()
                    current[at] = stored
                } else {
                    current += stored
                }
            }
            persist(current)
            current
        }
    }

    suspend fun delete(id: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = ensureLoaded().toMutableList()
            val gone = current.firstOrNull { it.id == id } ?: return@withContext
            current.remove(gone)
            gone.lutFile?.let { File(dir, it).delete() }
            persist(current)
        }
    }

    suspend fun rename(id: String, name: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = ensureLoaded().map { if (it.id == id) it.copy(name = name) else it }
            persist(current)
        }
    }

    /** The LUT of a [UserStyle] with a lutFile, or null when missing or damaged. */
    suspend fun lut(style: UserStyle): CubeLut? {
        val file = style.lutFile ?: return null
        return withContext(Dispatchers.IO) {
            try {
                CubeLut.fromBytes(File(dir, file).readBytes(), style.name)
            } catch (e: IOException) {
                null
            }
        }
    }

    private suspend fun ensureLoaded(): List<UserStyle> {
        if (loaded) return _styles.value
        val list = withContext(Dispatchers.IO) { read() }
        _styles.value = list
        loaded = true
        return list
    }

    private fun read(): List<UserStyle> {
        val file = File(dir, FILE)
        if (!file.exists()) return emptyList()
        return try {
            JSON.decodeFromString(StyleFile.serializer(), file.readText()).styles
        } catch (e: SerializationException) {
            file.renameTo(File(dir, "$FILE.bad"))
            emptyList()
        } catch (e: IllegalArgumentException) {
            file.renameTo(File(dir, "$FILE.bad"))
            emptyList()
        } catch (e: IOException) {
            emptyList()
        }
    }

    private fun persist(list: List<UserStyle>) {
        writeAtomically(File(dir, FILE), JSON.encodeToString(StyleFile.serializer(), StyleFile(styles = list)).encodeToByteArray())
        _styles.value = list
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        dir.mkdirs()
        val tmp = File(dir, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.delete()
            if (!tmp.renameTo(target)) throw IOException("Could not save ${target.name}")
        }
    }

    companion object {
        const val DIR: String = "styles"
        const val FILE: String = "styles.json"
        const val FORMAT_VERSION: Int = 1

        fun newId(): String = UUID.randomUUID().toString()

        private fun lutFileName(id: String): String = "lut-" + id.filter { it.isLetterOrDigit() || it == '-' } + ".bin"

        internal val JSON = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            encodeDefaults = false
        }

        @Volatile private var instance: StyleRepository? = null

        /** One repository per process (until AppContainer owns it). */
        fun get(context: Context): StyleRepository =
            instance ?: synchronized(this) { instance ?: StyleRepository(context.applicationContext).also { instance = it } }
    }
}
