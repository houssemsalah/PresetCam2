package com.presetcam.processing

import android.content.Context
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.videoedit.ClipJoin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** What the joiner needs to know about one clip, read once when the join screen opens. */
data class ClipInfo(
    val id: Long,
    val uri: Uri,
    val durationUs: Long,
    /** Upright size, after the clip's rotation. */
    val width: Int,
    val height: Int,
    val hdr: Boolean,
)

/**
 * Joins clips into one new video with Media3 Transformer, on the phone's own encoders: one
 * sequence, each clip fitted into the first clip's frame (portrait and landscape clips both show
 * whole), with the dips and sound fades of a [ClipJoin]. The clips are only read.
 */
@OptIn(UnstableApi::class)
class ClipJoiner(context: Context, private val diagnostics: DiagnosticsLog) {

    private val app = context.applicationContext
    private val publisher = VideoExporter(app, diagnostics)

    suspend fun join(clips: List<ClipInfo>, plan: ClipJoin, progress: (Float) -> Unit = {}): VideoExporter.Outcome {
        if (clips.size < ClipJoin.MIN_CLIPS) return VideoExporter.Outcome.Failed("Pick at least two videos to join")
        val folder = File(app.cacheDir, "video-edit").apply { mkdirs() }
        val temp = File(folder, "join-${System.currentTimeMillis()}.mp4")
        try {
            val error = try {
                val composition = composition(clips, plan)
                withContext(Dispatchers.Main) {
                    runTransformer(app, diagnostics, TAG, progress) { it.start(composition, temp.absolutePath) }
                }
            } catch (e: RuntimeException) {
                // A setup the Media3 version refuses must end as a message, never close the app.
                diagnostics.warn(TAG, "Join couldn't be set up: ${e.javaClass.simpleName} ${e.message.orEmpty()}")
                "The videos couldn't be joined"
            }
            if (error != null) return VideoExporter.Outcome.Failed(error)
            val saved = withContext(Dispatchers.IO) { publisher.publish(temp, outputName(System.currentTimeMillis())) }
                ?: return VideoExporter.Outcome.Failed("The joined video couldn't be saved")
            diagnostics.event(TAG, "Joined video saved: ${plan.summary()}")
            return VideoExporter.Outcome.Saved(saved)
        } finally {
            temp.delete()
        }
    }

    private fun composition(clips: List<ClipInfo>, plan: ClipJoin): Composition {
        val (width, height) = outputSize(clips.first())
        val items = clips.mapIndexed { index, clip ->
            val fadeIn = plan.fadeInUs(index)
            val fadeOut = plan.fadeOutUs(index)
            val video = buildList {
                add(Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT))
                if (fadeIn > 0L || fadeOut > 0L) add(DipToColor(clip.durationUs, fadeIn, fadeOut, plan.dipColor))
            }
            val audio = if (plan.sound && (fadeIn > 0L || fadeOut > 0L)) {
                listOf(EdgeFadeAudio(clip.durationUs, fadeIn, fadeOut))
            } else {
                emptyList()
            }
            EditedMediaItem.Builder(MediaItem.fromUri(clip.uri))
                .setRemoveAudio(!plan.sound)
                .setEffects(Effects(audio, video))
                .build()
        }
        val sequence = if (plan.sound) {
            // Clips with no sound track get silence, so every clip keeps its place: the declared
            // audio track does that (Media3 1.11 throws if the old force-audio switch is set too).
            EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_VIDEO))
                .addItems(items)
                .build()
        } else {
            EditedMediaItemSequence.withVideoFrom(items)
        }
        val builder = Composition.Builder(sequence)
        // HDR and SDR clips can't share one stream; when they're mixed, all of it goes to SDR.
        if (clips.any { it.hdr } && !clips.all { it.hdr }) {
            builder.setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
        }
        return builder.build()
    }

    companion object {
        private const val TAG = "ClipJoin"

        /** The longest side of a joined video; 4K clips stay 4K. */
        private const val MAX_SIDE = 3840

        /** The first clip's upright size, capped at [MAX_SIDE] and rounded to even numbers for the encoder. */
        fun outputSize(first: ClipInfo): Pair<Int, Int> {
            val w = first.width.coerceAtLeast(2)
            val h = first.height.coerceAtLeast(2)
            val scale = minOf(1f, MAX_SIDE.toFloat() / max(w, h))
            fun even(v: Float) = (((v * scale).roundToInt()) / 2 * 2).coerceAtLeast(2)
            return even(w.toFloat()) to even(h.toFloat())
        }

        /** "PresetCam join 20261223_041500.mp4". */
        fun outputName(atMillis: Long): String {
            val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date(atMillis))
            return "Lumora join $stamp.mp4"
        }

        /** Reads a clip's length, upright size and whether it is HDR; null when it can't be read. */
        fun probe(context: Context, id: Long, uri: Uri): ClipInfo? {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(context, uri)
                fun key(k: Int) = retriever.extractMetadata(k)
                val ms = key(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: return null
                if (ms <= 0L) return null
                val w = key(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
                val h = key(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
                val rotation = key(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val turned = rotation % 180 != 0
                val hdr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val transfer = key(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull()
                    transfer == MediaFormat.COLOR_TRANSFER_ST2084 || transfer == MediaFormat.COLOR_TRANSFER_HLG
                } else {
                    false
                }
                ClipInfo(
                    id = id,
                    uri = uri,
                    durationUs = ms * 1_000L,
                    width = if (turned) h else w,
                    height = if (turned) w else h,
                    hdr = hdr,
                )
            } catch (e: RuntimeException) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
