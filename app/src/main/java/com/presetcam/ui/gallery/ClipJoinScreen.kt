package com.presetcam.ui.gallery

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.videoedit.ClipJoin
import com.presetcam.domain.videoedit.JoinClip
import com.presetcam.domain.videoedit.JoinTransition
import com.presetcam.domain.videoedit.QuickVideoEdit
import com.presetcam.processing.ClipInfo
import com.presetcam.processing.ClipJoiner
import com.presetcam.processing.VideoExporter
import com.presetcam.ui.theme.CamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Joins the videos chosen in the gallery into one, like Samsung Gallery's Studio and iMovie's
 * simple timeline: put the clips in order, pick a cut or a dip through black or white and how
 * long it takes, fade the start and end, keep or drop the sound. The preview plays the clips in
 * order with the dips drawn over them, so it looks like the saved video. The clips are only read.
 */
@OptIn(UnstableApi::class)
@Composable
fun ClipJoinScreen(
    items: List<GalleryItem>,
    diagnostics: DiagnosticsLog,
    onClose: () -> Unit,
    onSaved: (Uri, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val joiner = remember { ClipJoiner(context, diagnostics) }
    var clips by remember { mutableStateOf<List<ClipInfo>?>(null) }
    var thumbs by remember { mutableStateOf<Map<Long, Bitmap>>(emptyMap()) }
    var skipped by remember { mutableIntStateOf(0) }
    var plan by remember { mutableStateOf(ClipJoin(emptyList())) }
    var playing by remember { mutableStateOf(true) }
    var nowIndex by remember { mutableIntStateOf(0) }
    var dip by remember { mutableFloatStateOf(0f) }
    var saving by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    BackHandler(enabled = saving == null) { onClose() }

    // Read each clip's length and size once, and a small frame for its row.
    LaunchedEffect(items) {
        val videos = items.filter { it.isVideo }.take(ClipJoin.MAX_CLIPS)
        val (read, frames) = withContext(Dispatchers.IO) {
            val infos = videos.mapNotNull { ClipJoiner.probe(context, it.id, it.uri) }
            infos to infos.mapNotNull { info -> thumbnail(context, info.uri)?.let { info.id to it } }.toMap()
        }
        skipped = items.size - read.size
        clips = read
        thumbs = frames
        plan = ClipJoin(read.map { JoinClip(it.id, it.durationUs) })
    }

    // The playlist follows the order; the sound follows the switch.
    val order = plan.clips.map { it.id }
    LaunchedEffect(order) {
        val byId = clips.orEmpty().associateBy { it.id }
        val list = order.mapNotNull { byId[it] }
        if (list.isEmpty()) return@LaunchedEffect
        player.setMediaItems(list.map { MediaItem.fromUri(it.uri) })
        player.prepare()
    }
    LaunchedEffect(playing) { player.playWhenReady = playing }
    // Draws the dips over the preview and dips the sound with them.
    LaunchedEffect(plan) {
        while (true) {
            val index = player.currentMediaItemIndex.coerceIn(0, (plan.clips.size - 1).coerceAtLeast(0))
            nowIndex = index
            val clip = plan.clips.getOrNull(index)
            val v = if (clip == null) 1f else {
                ClipJoin.visibility(player.currentPosition * 1_000L, clip.durationUs, plan.fadeInUs(index), plan.fadeOutUs(index))
            }
            dip = 1f - v
            player.volume = if (plan.sound) v else 0f
            delay(PREVIEW_TICK_MS)
        }
    }

    fun save() {
        val list = clips ?: return
        val byId = list.associateBy { it.id }
        val ordered = plan.clips.mapNotNull { byId[it.id] }
        saving = 0f
        error = null
        player.pause()
        scope.launch {
            when (val outcome = joiner.join(ordered, plan) { saving = it }) {
                is VideoExporter.Outcome.Saved -> {
                    saving = null
                    onSaved(outcome.uri, plan.summary())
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
                Text("Join videos", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = ::save, enabled = plan.canJoin && saving == null) {
                    Text("Save", color = if (plan.canJoin) CamColors.Accent else CamColors.Secondary, fontWeight = FontWeight.SemiBold)
                }
            }
            Box(
                Modifier.weight(1f).fillMaxWidth().clickable { playing = !playing },
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            this.player = player
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                if (dip > 0f) {
                    val color = if (plan.dipColor > 0.5f) Color.White else Color.Black
                    Box(Modifier.fillMaxSize().background(color.copy(alpha = dip.coerceIn(0f, 1f))))
                }
                if (!playing) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(CamColors.Scrim), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                }
            }
            val list = clips
            if (list == null) {
                Text("Reading the videos…", color = CamColors.Secondary, modifier = Modifier.padding(20.dp))
            } else {
                Text(
                    if (plan.clips.isEmpty()) "None of these videos could be read" else plan.summary(),
                    color = Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                if (skipped > 0) {
                    Text(
                        if (skipped == 1) "1 item was left out: only videos can be joined" else "$skipped items were left out: only videos can be joined",
                        color = CamColors.Secondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 220.dp).padding(horizontal = 12.dp)) {
                    itemsIndexed(plan.clips, key = { _, c -> c.id }) { index, clip ->
                        ClipRow(
                            index = index,
                            count = plan.clips.size,
                            durationUs = clip.durationUs,
                            thumb = thumbs[clip.id],
                            current = index == nowIndex,
                            onPlay = { player.seekTo(index, 0L); playing = true },
                            onUp = { plan = plan.moved(index, index - 1) },
                            onDown = { plan = plan.moved(index, index + 1) },
                            onRemove = { plan = plan.removed(index) },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    JoinTransition.entries.forEach { t ->
                        EditorChip(t.label, on = plan.transition == t) { plan = plan.copy(transition = t) }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (plan.transition != JoinTransition.CUT) {
                        ClipJoin.LENGTHS_US.forEach { us ->
                            EditorChip(ClipJoin.lengthLabel(us), on = plan.transitionUs == us) { plan = plan.copy(transitionUs = us) }
                        }
                        Spacer(Modifier.size(8.dp))
                    }
                    EditorToolChip(Icons.Outlined.Gradient, "Fade in and out", on = plan.fadeEnds) { plan = plan.copy(fadeEnds = !plan.fadeEnds) }
                    EditorToolChip(
                        if (plan.sound) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                        if (plan.sound) "Sound on" else "Sound off",
                        on = !plan.sound,
                    ) { plan = plan.copy(sound = !plan.sound) }
                }
                if (plan.clips.size == 1) {
                    Text("Add at least one more video to join", color = CamColors.Secondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
            error?.let { Text(it, color = CamColors.Record, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
        }
        saving?.let { p ->
            Box(Modifier.fillMaxSize().background(CamColors.Scrim).clickable(enabled = true) {}, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(progress = { p.coerceIn(0f, 1f) }, color = CamColors.Accent)
                    Spacer(Modifier.height(12.dp))
                    Text("Joining ${(p * 100).toInt()} %", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ClipRow(
    index: Int,
    count: Int,
    durationUs: Long,
    thumb: Bitmap?,
    current: Boolean,
    onPlay: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CamColors.Card)
            .border(1.dp, if (current) CamColors.Accent else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onPlay)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 64.dp, height = 40.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black)) {
            thumb?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text("Clip ${index + 1}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(QuickVideoEdit.clock(durationUs / 1_000L), color = CamColors.Secondary, fontSize = 12.sp)
        }
        IconButton(onClick = onUp, enabled = index > 0) {
            Icon(Icons.Filled.KeyboardArrowUp, "Move clip ${index + 1} earlier", tint = if (index > 0) Color.White else CamColors.Secondary)
        }
        IconButton(onClick = onDown, enabled = index < count - 1) {
            Icon(Icons.Filled.KeyboardArrowDown, "Move clip ${index + 1} later", tint = if (index < count - 1) Color.White else CamColors.Secondary)
        }
        IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, "Leave clip ${index + 1} out", tint = Color.White) }
    }
}

private fun thumbnail(context: android.content.Context, uri: Uri): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, THUMB_PX, THUMB_PX)
    } catch (e: RuntimeException) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private const val THUMB_PX = 160
private const val PREVIEW_TICK_MS = 33L
