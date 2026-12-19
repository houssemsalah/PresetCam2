package com.presetcam.ai

import android.content.Context
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.AcceptedModel
import com.presetcam.domain.ai.ManifestCheck
import com.presetcam.domain.ai.ModelManifestReader
import com.presetcam.domain.upscale.CompatibilityReport
import com.presetcam.domain.upscale.MalformedModel
import com.presetcam.domain.upscale.ModelBytes
import com.presetcam.domain.upscale.OpCompatibility
import com.presetcam.domain.upscale.TfliteModelScanner
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Downloads models on demand into the app's private storage. Nothing is bundled in the APK.
 *
 * The manifest and every model file are fetched over https from GitHub only. A model is written
 * to a temporary file, its SHA-256 compared with the manifest, and only then renamed into place,
 * so a cut connection or a tampered file never ends up being run. Interrupted downloads resume.
 */
class ModelStore(context: Context, private val diagnostics: DiagnosticsLog) {
    private val dir: File = File(context.noBackupFilesDir, "models").apply { mkdirs() }
    private val manifestCache: File = File(dir, "manifest.json")

    /** The latest manifest, or the copy from the last successful fetch when offline. */
    suspend fun manifest(refresh: Boolean): ManifestResult = withContext(Dispatchers.IO) {
        val fetched = if (refresh || !manifestCache.exists()) runCatching { fetchText(MANIFEST_URL) } else null
        val text = fetched?.getOrNull()?.also { manifestCache.writeText(it) } ?: manifestCache.takeIf { it.exists() }?.readText()
        when {
            text != null -> runCatching { ModelManifestReader.parse(text) }.fold(
                onSuccess = { ManifestResult.Ready(it, fromCache = fetched?.isSuccess != true) },
                onFailure = {
                    diagnostics.warn(TAG, "Unreadable model list: ${it.message}")
                    ManifestResult.Offline("the model list could not be read")
                },
            )
            fetched?.exceptionOrNull() is NotPublishedError -> ManifestResult.NotPublished
            else -> ManifestResult.Offline(fetched?.exceptionOrNull()?.message ?: "No connection")
        }
    }

    fun file(model: AcceptedModel): File = File(dir, "${model.spec.id}-${model.spec.version}.tflite")

    /** Where an installed model will run, read from the file without loading it. */
    fun compatibility(model: AcceptedModel): CompatibilityReport = compatibility(file(model))

    private fun compatibility(file: File): CompatibilityReport = try {
        RandomAccessFile(file, "r").use { raf ->
            val map: MappedByteBuffer = raf.channel.map(FileChannel.MapMode.READ_ONLY, 0, raf.length())
            OpCompatibility.check(TfliteModelScanner.scan(object : ModelBytes {
                override val size: Int = map.capacity()

                override fun u8(position: Int): Int = map.get(position).toInt() and 0xFF
            }))
        }
    } catch (e: MalformedModel) {
        throw IOException("Not a valid model file: ${e.message}")
    }

    fun isInstalled(model: AcceptedModel): Boolean = file(model).let { it.exists() && it.length() == model.spec.sizeBytes }

    fun delete(model: AcceptedModel) {
        file(model).delete()
        partial(model).delete()
    }

    /** Bytes used by downloaded models. */
    fun usedBytes(): Long = dir.listFiles()?.filter { it.extension == "tflite" }?.sumOf { it.length() } ?: 0L

    suspend fun download(model: AcceptedModel, progress: (Long, Long) -> Unit) = withContext(Dispatchers.IO) {
        val target = file(model)
        if (isInstalled(model)) return@withContext
        val temp = partial(model)
        var redirects = 0
        var url = model.spec.url
        while (true) {
            val host = ModelManifestReader.hostOf(url)
            if (host == null || host !in ModelManifestReader.allowedHosts) throw IOException("Refused download from $host")
            val offset = if (temp.exists()) temp.length() else 0L
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                if (offset > 0) setRequestProperty("Range", "bytes=$offset-")
            }
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    url = connection.getHeaderField("Location") ?: throw IOException("Redirect without a location")
                    if (++redirects > MAX_REDIRECTS) throw IOException("Too many redirects")
                    continue
                }
                val append = code == HttpURLConnection.HTTP_PARTIAL
                if (!append && code != HttpURLConnection.HTTP_OK) throw IOException("Download failed: HTTP $code")
                val start = if (append) offset else 0L
                if (start + connection.contentLengthLong.coerceAtLeast(0) > model.spec.sizeBytes) throw IOException("File is larger than the manifest says")
                connection.inputStream.use { input -> copy(input, temp, append, start, model.spec.sizeBytes, progress) }
                break
            } finally {
                connection.disconnect()
            }
        }
        if (temp.length() != model.spec.sizeBytes) throw IOException("Download incomplete: ${temp.length()} of ${model.spec.sizeBytes} bytes")
        val digest = sha256(temp)
        if (digest != model.spec.sha256) {
            temp.delete()
            throw IOException("Checksum does not match the manifest; the file was deleted")
        }
        // Refuse a model this LiteRT cannot load before it is installed, with the reason, rather
        // than failing later with "Didn't find op for builtin opcode".
        val report = compatibility(temp)
        if (!report.loads) {
            temp.delete()
            diagnostics.warn(TAG, "${model.spec.id}: ${report.summary}")
            throw IOException("This model doesn't run on this version of the AI runtime: ${report.summary}")
        }
        if (!temp.renameTo(target)) throw IOException("Could not store the model")
        diagnostics.event(TAG, "Installed ${model.spec.id} ${model.spec.version} (${model.spec.sizeBytes} bytes, ${model.licence.spdx})")
    }

    private suspend fun copy(input: InputStream, temp: File, append: Boolean, start: Long, total: Long, progress: (Long, Long) -> Unit) {
        val buffer = ByteArray(BUFFER)
        var written = start
        java.io.FileOutputStream(temp, append).use { out ->
            while (true) {
                coroutineContext.ensureActive()
                val n = input.read(buffer)
                if (n < 0) break
                written += n
                if (written > total) throw IOException("File is larger than the manifest says")
                out.write(buffer, 0, n)
                progress(written, total)
            }
        }
    }

    private fun partial(model: AcceptedModel): File = File(dir, "${model.spec.id}-${model.spec.version}.part")

    private fun fetchText(start: String): String {
        var url = start
        repeat(MAX_REDIRECTS) {
            val host = ModelManifestReader.hostOf(url)
            if (host == null || host !in ModelManifestReader.allowedHosts) throw IOException("Refused manifest from $host")
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
            }
            try {
                when (val code = connection.responseCode) {
                    in 300..399 -> url = connection.getHeaderField("Location") ?: throw IOException("Redirect without a location")
                    HttpURLConnection.HTTP_OK -> {
                        val bytes = connection.inputStream.use { it.readNBytesCompat(MAX_MANIFEST_BYTES) }
                        return bytes.toString(Charsets.UTF_8)
                    }
                    HttpURLConnection.HTTP_NOT_FOUND -> throw NotPublishedError()
                    else -> throw IOException("Manifest: HTTP $code")
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    private fun InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > limit) throw IOException("Manifest is too large")
        }
        return out.toByteArray()
    }

    private class NotPublishedError : IOException("Not published yet")

    sealed interface ManifestResult {
        data class Ready(val check: ManifestCheck, val fromCache: Boolean) : ManifestResult
        data object NotPublished : ManifestResult
        data class Offline(val reason: String) : ManifestResult
    }

    companion object {
        /**
         * Where the model list lives: the "models" release of the public PresetCam2 repository, which
         * holds only commercially licensed models converted for LiteRT.
         */
        const val MANIFEST_URL: String = "https://github.com/houssemsalah/PresetCam2/releases/download/models/manifest.json"
        private const val TAG = "Models"
        private const val TIMEOUT_MS = 20_000
        private const val MAX_REDIRECTS = 5
        private const val BUFFER = 64 * 1024
        private const val MAX_MANIFEST_BYTES = 256 * 1024

        fun sha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(BUFFER)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    md.update(buffer, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
