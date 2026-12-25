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
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.videoedit.QuickVideoEdit
import com.presetcam.ui.gallery.OwnPhotosQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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
            val error = try {
                withContext(Dispatchers.Main) { transform(source, edit, temp, progress) }
            } catch (e: RuntimeException) {
                // A setup the Media3 version refuses must end as a message, never close the app.
                diagnostics.warn(TAG, "Video export couldn't be set up: ${e.javaClass.simpleName} ${e.message.orEmpty()}")
                "The video couldn't be saved"
            }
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
    private suspend fun transform(source: Uri, edit: QuickVideoEdit, out: File, progress: (Float) -> Unit): String? {
        val clip = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(edit.startMs)
            .setEndPositionMs(edit.endMs)
            .build()
        val item = MediaItem.Builder().setUri(source).setClippingConfiguration(clip).build()
        val cube = withContext(Dispatchers.Default) { VideoEffects.cube(edit.grade) }
        val videoEffects = VideoEffects.of(edit, cube)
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
        val sequence = if (edit.muted) {
            EditedMediaItemSequence.withVideoFrom(listOf(edited))
        } else {
            // A sequence declared with an audio track gives a video with no sound track silence.
            // (Media3 1.11 throws if the old force-audio switch is set on top: every save with
            // sound closed the app, R 1.23.23.)
            EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_VIDEO))
                .addItem(edited)
                .build()
        }
        // Media3's effects work on standard video: an HDR video with a look, a crop or a turn is saved
        // as standard video, its tones mapped down first (a crop alone on HDR failed before, R 1.23.16).
        val composition = Composition.Builder(sequence)
            .apply { if (videoEffects.isNotEmpty()) setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL) }
            .build()
        return runTransformer(app, diagnostics, TAG, progress) { it.start(composition, out.absolutePath) }
    }

    internal fun publish(file: File, name: String): Uri? {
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

        /** "Trip.mp4" becomes "Trip edited.mp4"; a name with no extension still ends in .mp4. */
        fun outputName(original: String): String {
            val base = original.substringBeforeLast('.', original).ifBlank { "Video" }
            return "$base edited.mp4"
        }
    }
}
