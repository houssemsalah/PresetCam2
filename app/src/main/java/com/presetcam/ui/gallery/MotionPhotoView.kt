package com.presetcam.ui.gallery

import androidx.annotation.OptIn
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.presetcam.domain.motion.MotionPhotoReader
import com.presetcam.domain.motion.MotionPhotoWriter
import com.presetcam.ui.components.ThinSlider
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.theme.CamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The video of a motion photo, copied out of the JPEG into the app's cache so a player can open it. */
internal data class MotionClip(val video: File, val photoTimeUs: Long, val durationMs: Long)

/**
 * Motion photos in the gallery: the clip inside a photo (ours, Samsung's and Google's), played
 * while the photo is held, as in Samsung Gallery and on an iPhone, and a key-frame chooser that
 * saves any moment of the clip as a new motion photo.
 */
internal object MotionPhotos {

    /** The clip in the photo at [uri], or null when it is a plain photo. Reads the file once. */
    suspend fun load(context: Context, uri: Uri): MotionClip? = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            val clip = MotionPhotoReader.find(bytes) ?: return@withContext null
            val dir = File(context.cacheDir, "motion").apply { mkdirs() }
            val out = File(dir, "${uri.toString().hashCode().toUInt()}_${bytes.size}.mp4")
            if (!out.exists() || out.length() != clip.length.toLong()) out.writeBytes(bytes.copyOfRange(clip.start, clip.end))
            val duration = MediaMetadataRetriever().run {
                try {
                    setDataSource(out.path)
                    extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } finally {
                    release()
                }
            }
            MotionClip(out, clip.photoTimeUs, duration)
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        } catch (e: RuntimeException) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    /** One frame of the clip at [timeMs], at most [maxEdge] pixels on its longer side. */
    fun frame(clip: MotionClip, timeMs: Long, maxEdge: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(clip.video.path)
            val full = retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST) ?: return null
            val edge = maxOf(full.width, full.height)
            if (edge <= maxEdge) full else Bitmap.createScaledBitmap(full, full.width * maxEdge / edge, full.height * maxEdge / edge, true).also { full.recycle() }
        } catch (e: RuntimeException) {
            null
        } finally {
            retriever.release()
        }
    }

    /**
     * Saves the frame at [timeMs] as a new motion photo next to the original, which is kept as it
     * was. The new photo carries the same clip, with its moment moved to the chosen frame, so it
     * still plays in this gallery, Samsung Gallery and Google Photos. Returns the new photo, or null.
     */
    suspend fun saveKeyFrame(context: Context, clip: MotionClip, timeMs: Long): Uri? = withContext(Dispatchers.IO) {
        val frame = frame(clip, timeMs, Int.MAX_VALUE) ?: return@withContext null
        try {
            val jpeg = java.io.ByteArrayOutputStream().use { stream ->
                frame.compress(Bitmap.CompressFormat.JPEG, KEY_FRAME_QUALITY, stream)
                stream.toByteArray()
            }
            val photo = MotionPhotoWriter.write(jpeg, clip.video.readBytes(), timeMs * 1000L)
            val name = "PC_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + "_KEY.jpg"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCam")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val out = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
            try {
                resolver.openOutputStream(out)?.use { it.write(photo) } ?: throw IOException("Could not write the photo")
            } catch (e: IOException) {
                resolver.delete(out, null, null)
                return@withContext null
            }
            resolver.update(out, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            out
        } catch (e: MotionPhotoWriter.NotAJpeg) {
            null
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        } finally {
            frame.recycle()
        }
    }

    private const val KEY_FRAME_QUALITY = 95
}

/**
 * The clip of a motion photo playing over the photo while it is held ([playing]). It starts from
 * the beginning each time, with sound, and stops where it is when the finger lifts.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun MotionPlayback(clip: MotionClip, playing: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(clip.video) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(clip.video)))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(playing) {
        if (playing) {
            player.seekTo(0L)
            player.play()
        } else {
            player.pause()
        }
    }
    if (playing) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    isClickable = false
                    isFocusable = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    this.player = player
                }
            },
            modifier = modifier.fillMaxSize(),
        )
    }
}

/**
 * Pick another moment of a motion photo: a slider over the clip with the frame shown large, then
 * "Save as new photo". The original stays as it is.
 */
@Composable
internal fun KeyFrameChooser(clip: MotionClip, onClose: () -> Unit, onSaved: (Uri) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val startMs = if (clip.photoTimeUs >= 0L) clip.photoTimeUs / 1000L else clip.durationMs / 2L
    var at by remember(clip.video) { mutableFloatStateOf(if (clip.durationMs > 0L) (startMs.toFloat() / clip.durationMs).coerceIn(0f, 1f) else 0f) }
    var preview by remember(clip.video) { mutableStateOf<Bitmap?>(null) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val atMs = (at * clip.durationMs).toLong()
    LaunchedEffect(atMs / FRAME_STEP_MS) {
        preview = withContext(Dispatchers.IO) { MotionPhotos.frame(clip, atMs, PREVIEW_EDGE) } ?: preview
    }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable(enabled = true, onClickLabel = null) {}) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = "Close" },
                    contentAlignment = Alignment.Center,
                ) { DuoIcon(Duo.X, size = 24.dp) }
                Text("Choose key frame", color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                val shown = preview
                if (shown != null) {
                    Image(
                        remember(shown) { shown.asImageBitmap() },
                        contentDescription = "Frame at ${atMs} milliseconds",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                    )
                } else {
                    CircularProgressIndicator(color = Color.White)
                }
            }
            Text(
                if (clip.photoTimeUs >= 0L && kotlin.math.abs(atMs - startMs) < FRAME_STEP_MS) "The moment you took" else "%.1f s".format(Locale.US, atMs / 1000f),
                color = CamColors.Secondary,
                fontSize = 14.sp,
            )
            ThinSlider(
                value = at,
                onValueChange = { at = it },
                valueRange = 0f..1f,
                enabled = !saving && clip.durationMs > 0L,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .semantics {
                        contentDescription = "Key frame"
                        stateDescription = "%.1f seconds".format(Locale.US, atMs / 1000f)
                    },
            )
            if (failed) Text("Couldn't save this frame", color = CamColors.Record, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .padding(bottom = 16.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White)
                    .clickable(enabled = !saving, role = Role.Button) {
                        saving = true
                        failed = false
                        scope.launch {
                            val saved = MotionPhotos.saveKeyFrame(context, clip, atMs)
                            saving = false
                            if (saved != null) onSaved(saved) else failed = true
                        }
                    }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (saving) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(20.dp))
                else Text("Save as new photo", color = Color.Black, fontSize = 16.sp)
            }
        }
    }
}

/**
 * The mark on a motion photo, top left: "Motion" plays the clip (as holding the photo does) and
 * the frame button opens the key-frame chooser. Both are plain to find, unlike a hidden gesture.
 */
@Composable
internal fun MotionBadge(modifier: Modifier, onPlay: () -> Unit, onKeyFrame: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(CamColors.Glass),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = "Play motion photo", onClick = onPlay)
                .padding(start = 12.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DuoIcon(Duo.Play, size = 18.dp)
            Spacer(Modifier.width(6.dp))
            Text("Motion", color = Color.White, fontSize = 14.sp)
        }
        Box(
            Modifier
                .size(48.dp)
                .clickable(role = Role.Button, onClick = onKeyFrame)
                .semantics { contentDescription = "Choose key frame" },
            contentAlignment = Alignment.Center,
        ) {
            DuoIcon(Duo.FrameCorners, size = 20.dp)
        }
    }
}

private const val PREVIEW_EDGE = 1440
private const val FRAME_STEP_MS = 33L
