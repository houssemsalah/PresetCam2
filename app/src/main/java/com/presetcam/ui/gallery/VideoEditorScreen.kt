package com.presetcam.ui.gallery

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.videoedit.QuickVideoEdit
import com.presetcam.processing.VideoExporter
import com.presetcam.ui.theme.CamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * The gallery's video editor, like Samsung Gallery's and Photos': trim with a strip of frames,
 * speed from 0.25x to 4x with the pitch kept, sound off, and rotate. The preview plays only the
 * trimmed part, at the chosen speed. Saving writes a new video; the original stays as it is.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorScreen(
    item: GalleryItem,
    name: String,
    diagnostics: DiagnosticsLog,
    onClose: () -> Unit,
    onSaved: (Uri, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var edit by remember(item.uri) { mutableStateOf(item.durationMs.takeIf { it > 0L }?.let { QuickVideoEdit(it) }) }
    var frames by remember(item.uri) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var playing by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val exporter = remember { VideoExporter(context, diagnostics) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(item.uri))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    BackHandler(enabled = saving == null) { onClose() }

    // Length (when the gallery didn't have it) and a strip of frames for the trim bar.
    LaunchedEffect(item.uri) {
        val (length, strip) = withContext(Dispatchers.IO) { readFrames(context, item.uri, item.durationMs) }
        if (edit == null && length > 0L) edit = QuickVideoEdit(length)
        frames = strip
    }
    // The preview follows the edit: speed, sound, and looping inside the trim.
    val current = edit
    LaunchedEffect(current?.speed, current?.muted) {
        current ?: return@LaunchedEffect
        player.playbackParameters = PlaybackParameters(current.speed)
        player.volume = if (current.muted) 0f else 1f
    }
    LaunchedEffect(playing) { player.playWhenReady = playing }
    LaunchedEffect(current?.startMs, current?.endMs) {
        val e = current ?: return@LaunchedEffect
        if (player.currentPosition !in e.startMs..e.endMs) player.seekTo(e.startMs)
        while (true) {
            delay(LOOP_CHECK_MS)
            val now = edit ?: break
            if (player.currentPosition >= now.endMs || player.playbackState == Player.STATE_ENDED) {
                player.seekTo(now.startMs)
                if (playing) player.play()
            }
        }
    }

    fun save() {
        val e = edit ?: return
        saving = 0f
        player.pause()
        scope.launch {
            when (val outcome = exporter.export(item.uri, name, e) { saving = it }) {
                is VideoExporter.Outcome.Saved -> {
                    saving = null
                    onSaved(outcome.uri, e.summary())
                }
                is VideoExporter.Outcome.Failed -> {
                    saving = null
                    error = outcome.reason
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, enabled = saving == null) { Icon(Icons.Filled.Close, "Close without saving", tint = Color.White) }
                Text("Edit video", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (current?.changed == true) {
                    TextButton(onClick = { edit = current.reset() }, enabled = saving == null) { Text("Reset", color = Color.White) }
                }
                TextButton(onClick = ::save, enabled = current?.changed == true && saving == null) {
                    Text("Save", color = if (current?.changed == true) CamColors.Accent else CamColors.Secondary, fontWeight = FontWeight.SemiBold)
                }
            }
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().clickable { playing = !playing },
                contentAlignment = Alignment.Center,
            ) {
                val turned = (current?.rotation ?: 0) % 180 != 0
                val fit = if (turned) min(maxWidth / maxHeight, maxHeight / maxWidth) else 1f
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            this.player = player
                        }
                    },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        rotationZ = (current?.rotation ?: 0).toFloat()
                        scaleX = fit
                        scaleY = fit
                    },
                )
                if (!playing) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(CamColors.Scrim), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                }
            }
            if (current != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (playing) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp).clickable { playing = !playing },
                    )
                    Spacer(Modifier.size(12.dp))
                    Text(
                        "${QuickVideoEdit.clock(current.startMs)} – ${QuickVideoEdit.clock(current.endMs)}",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Saved length ${QuickVideoEdit.clock(current.outputMs)}", color = CamColors.Secondary, fontSize = 13.sp)
                }
                TrimBar(current, frames) { edit = it }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickVideoEdit.SPEEDS.forEach { s ->
                        EditorChip(QuickVideoEdit.speedLabel(s), on = current.speed == s) { edit = current.withSpeed(s) }
                    }
                    Spacer(Modifier.size(8.dp))
                    EditorToolChip(
                        if (current.muted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                        if (current.muted) "Sound off" else "Sound on",
                        on = current.muted,
                    ) { edit = current.copy(muted = !current.muted) }
                    EditorToolChip(Icons.Outlined.Rotate90DegreesCw, "Rotate", on = current.rotation != 0) { edit = current.rotated() }
                }
            } else {
                Text("Reading the video…", color = CamColors.Secondary, modifier = Modifier.padding(20.dp))
            }
            error?.let { Text(it, color = CamColors.Record, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
        }
        saving?.let { p ->
            Box(Modifier.fillMaxSize().background(CamColors.Scrim).clickable(enabled = true) {}, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(progress = { p.coerceIn(0f, 1f) }, color = CamColors.Accent)
                    Spacer(Modifier.height(12.dp))
                    Text("Saving ${(p * 100).toInt()} %", color = Color.White)
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrimBar(edit: QuickVideoEdit, frames: List<Bitmap>, onChange: (QuickVideoEdit) -> Unit) {
    val length = edit.durationMs.toFloat()
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 10.dp).clip(RoundedCornerShape(8.dp)).background(CamColors.Card)) {
            frames.forEach { frame ->
                Image(frame.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).height(44.dp))
            }
        }
        RangeSlider(
            value = edit.startMs / length..edit.endMs / length,
            onValueChange = { range ->
                val start = (range.start * length).toLong()
                val end = (range.endInclusive * length).toLong()
                onChange(if (start != edit.startMs) edit.withStart(start) else edit.withEnd(end))
            },
            colors = SliderDefaults.colors(
                thumbColor = CamColors.Accent,
                activeTrackColor = CamColors.Accent.copy(alpha = 0.35f),
                inactiveTrackColor = Color.Black.copy(alpha = 0.55f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun EditorChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) CamColors.Accent else CamColors.Card).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, color = if (on) CamColors.OnAccent else Color.White, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
internal fun EditorToolChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) CamColors.Accent else CamColors.Card).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (on) CamColors.OnAccent else Color.White, modifier = Modifier.size(18.dp))
        Text("  $label", color = if (on) CamColors.OnAccent else Color.White, fontSize = 14.sp)
    }
}

/** The video's length and [FRAME_COUNT] small frames spread over it, for the trim strip. */
private fun readFrames(context: android.content.Context, uri: Uri, knownMs: Long): Pair<Long, List<Bitmap>> {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val length = knownMs.takeIf { it > 0L }
            ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val frames = if (length <= 0L) emptyList() else (0 until FRAME_COUNT).mapNotNull { i ->
            val atUs = (length * 1_000L) * (2 * i + 1) / (2 * FRAME_COUNT)
            runCatching {
                retriever.getScaledFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, FRAME_PX, FRAME_PX)
            }.getOrNull()
        }
        length to frames
    } catch (e: RuntimeException) {
        0L to emptyList()
    } finally {
        runCatching { retriever.release() }
    }
}

private const val FRAME_COUNT = 8
private const val FRAME_PX = 160
private const val LOOP_CHECK_MS = 60L
