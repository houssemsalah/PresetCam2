package com.presetcam.processing

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.SpeedParameters
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.videoedit.QuickVideoEdit
import com.presetcam.ui.gallery.OwnPhotosQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import java.io.File
import kotlin.coroutines.resume

/**
 * Saves a [QuickVideoEdit] as a new video with Media3 Transformer, on the phone's own encoders.
 * The source is only read; the result goes into PresetCam's video folder next to it.
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
class VideoExporter(context: Context, private val diagnostics: DiagnosticsLog) {

    private val app = context.applicationContext

    sealed interface Outcome {
        data class Saved(val uri: Uri) : Outcome
        data class Failed(val reason: String) : Outcome
    }

    suspend fun export(source: Uri, name: String, edit: QuickVideoEdit, progress: (Float) -> Unit = {}): Outcome {
        val folder = File(app.cacheDir, "video-edit").apply { mkdirs() }
        val temp = File(folder, "edit-${System.currentTimeMillis()}.mp4")
        try {
            val error = withContext(Dispatchers.Main) { transform(source, edit, temp, progress) }
            if (error != null) return Outcome.Failed(error)
            val saved = withContext(Dispatchers.IO) { publish(temp, outputName(name)) }
                ?: return Outcome.Failed("The edited video couldn't be saved")
            diagnostics.event(TAG, "Video saved: ${edit.summary()}, ${edit.outputMs} ms")
            return Outcome.Saved(saved)
        } finally {
            temp.delete()
        }
    }

    /** Runs the export on the main looper; null when it finished, else why it didn't. */
    private suspend fun transform(source: Uri, edit: QuickVideoEdit, out: File, progress: (Float) -> Unit): String? = coroutineScope {
        val clip = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(edit.startMs)
            .setEndPositionMs(edit.endMs)
            .build()
        val item = MediaItem.Builder().setUri(source).setClippingConfiguration(clip).build()
        val videoEffects = if (edit.rotation == 0) emptyList() else {
            // Media3 turns counter-clockwise; the editor's rotation is clockwise.
            listOf(ScaleAndRotateTransformation.Builder().setRotationDegrees((360 - edit.rotation).toFloat()).build())
        }
        val builder = EditedMediaItem.Builder(item)
            .setRemoveAudio(edit.muted)
            .setEffects(Effects(emptyList(), videoEffects))
        if (edit.speed != 1f) {
            val speed = edit.speed
            val provider = object : SpeedProvider {
                override fun getSpeed(timeUs: Long): Float = speed
                override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
            }
            builder.setSpeed(SpeedParameters(provider, true))
        }
        val edited = builder.build()
        var transformer: Transformer? = null
        val ticker = launch {
            val holder = ProgressHolder()
            while (true) {
                delay(PROGRESS_MS)
                val t = transformer ?: continue
                if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) progress(holder.progress / 100f)
            }
        }
        try {
            suspendCancellableCoroutine<String?> { cont ->
                val t = Transformer.Builder(app)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (cont.isActive) cont.resume(null)
                        }

                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            diagnostics.warn(TAG, "Video export failed: ${exportException.errorCodeName} ${exportException.message.orEmpty()}")
                            if (cont.isActive) cont.resume(reasonFor(exportException))
                        }
                    })
                    .build()
                transformer = t
                cont.invokeOnCancellation { runCatching { t.cancel() } }
                t.start(edited, out.absolutePath)
            }
        } finally {
            ticker.cancel()
        }
    }

    private fun reasonFor(e: ExportException): String = when (e.errorCode) {
        ExportException.ERROR_CODE_IO_FILE_NOT_FOUND, ExportException.ERROR_CODE_IO_NO_PERMISSION -> "The video can't be read any more"
        ExportException.ERROR_CODE_ENCODER_INIT_FAILED, ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED ->
            "This phone can't encode a video like this one"
        ExportException.ERROR_CODE_DECODER_INIT_FAILED, ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
            "This phone can't decode this video"
        else -> "The video couldn't be saved"
    }

    private fun publish(file: File, name: String): Uri? {
        if (!file.exists() || file.length() == 0L) return null
        val resolver = app.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, OwnPhotosQuery.VIDEO_FOLDER)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val target = runCatching { resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return null
        val ok = runCatching {
            resolver.openOutputStream(target)?.use { output -> file.inputStream().use { it.copyTo(output) } } ?: error("no output")
        }.isSuccess
        if (!ok) {
            runCatching { resolver.delete(target, null, null) }
            return null
        }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        runCatching { resolver.update(target, values, null, null) }
        return target
    }

    companion object {
        private const val TAG = "VideoEdit"
        private const val PROGRESS_MS = 250L

        /** "Trip.mp4" becomes "Trip edited.mp4"; a name with no extension still ends in .mp4. */
        fun outputName(original: String): String {
            val base = original.substringBeforeLast('.', original).ifBlank { "Video" }
            return "$base edited.mp4"
        }
    }
}
