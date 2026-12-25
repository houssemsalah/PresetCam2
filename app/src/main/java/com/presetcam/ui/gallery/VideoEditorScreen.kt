package com.presetcam.ui.gallery

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.Duo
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.media3.common.VideoSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.videoedit.QuickVideoEdit
import com.presetcam.processing.VideoExporter
import com.presetcam.ui.theme.CamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.media3.common.PlaybackException
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.Look
import com.presetcam.domain.LookGroup
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.videoedit.VideoAspect
import com.presetcam.domain.videoedit.VideoFinish
import com.presetcam.domain.videoedit.VideoGrade
import com.presetcam.domain.videoedit.VideoGradeBaker
import com.presetcam.processing.ClipJoiner
import com.presetcam.processing.VideoEffects
import com.presetcam.ui.editor.StripTool
import com.presetcam.ui.editor.ToolStrip
import com.presetcam.ui.editor.ValueRuler
import com.presetcam.ui.editor.icon
import com.presetcam.ui.editor.signed
import kotlin.math.roundToInt

/**
 * The gallery's video editor, like Samsung Gallery's and Photos': trim with a strip of frames,
 * speed from 0.25x to 4x with the pitch kept, sound off and rotate, and (R 1.23.15) the photo
 * editor's tools for the picture: every look with its strength, Light, Colour and a crop to a
 * shape. The preview plays only the trimmed part, at the chosen speed, with the look and crop
 * as they will be saved. Saving writes a new video; the original stays as it is.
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
    var tab by remember { mutableStateOf(VideoTab.TRIM) }
    // An HDR clip: the preview maps its tones down, as the saved video does.
    var hdr by remember(item.uri) { mutableStateOf(false) }
    // Held: the clip as it was, for the before/after compare.
    var showOriginal by remember { mutableStateOf(false) }
    var videoView by remember { mutableStateOf<GradedVideoView?>(null) }
    var clipAspect by remember(item.uri) { mutableFloatStateOf(9f / 16f) }
    val exporter = remember { VideoExporter(context, diagnostics) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(item.uri))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(failure: PlaybackException) {
                diagnostics.warn(TAG, "Video preview failed: ${failure.errorCodeName}")
                error = "This video can't play here, but it can still be saved with your edits."
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val turned = videoSize.unappliedRotationDegrees == 90 || videoSize.unappliedRotationDegrees == 270
                val w = (videoSize.width * videoSize.pixelWidthHeightRatio).toInt()
                videoView?.setVideoSize(if (turned) videoSize.height else w, if (turned) w else videoSize.height)
                clipAspect = if (videoSize.height > 0) {
                    if (turned) videoSize.height.toFloat() / w.coerceAtLeast(1) else w.toFloat() / videoSize.height
                } else {
                    clipAspect
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    BackHandler(enabled = saving == null) { onClose() }

    // Length (when the gallery didn't have it) and a strip of frames for the trim bar.
    LaunchedEffect(item.uri) {
        val (length, strip) = withContext(Dispatchers.IO) { readFrames(context, item.uri, item.durationMs) }
        if (edit == null && length > 0L) edit = QuickVideoEdit(length)
        // The live look runs on 8-bit frames, so an HDR clip previews without it; the saved
        // video is tone-mapped and graded.
        if (withContext(Dispatchers.IO) { ClipJoiner.probe(context, 0L, item.uri)?.hdr == true }) hdr = true
        frames = strip
    }
    // The preview follows the edit: speed, sound, and looping inside the trim.
    val current = edit
    LaunchedEffect(current?.speed, current?.muted) {
        current ?: return@LaunchedEffect
        player.playbackParameters = PlaybackParameters(current.speed)
        player.volume = if (current.muted) 0f else 1f
    }
    // Look, light, colour, crop and rotation. Restarting on every change waits out a drag, so the
    // LUT is baked and the pipeline rebuilt only once the slider rests for a moment.
    // The preview draws the grade itself, so a change shows on the next frame; the LUT is baked off
    // the main thread and only the newest one is sent.
    LaunchedEffect(current?.grade, videoView) {
        val e = current ?: return@LaunchedEffect
        val view = videoView ?: return@LaunchedEffect
        delay(PREVIEW_SETTLE_MS)
        val cube = withContext(Dispatchers.Default) { runCatching { VideoEffects.cube(e.grade) }.getOrNull() }
        view.setCube(cube)
    }
    LaunchedEffect(current?.aspect, current?.rotation, videoView) {
        val e = current ?: return@LaunchedEffect
        videoView?.setGeometry(e.rotation, e.aspect.ratio)
    }
    // Sharpen, vignette and grain are plain shader values, so they follow the finger with no wait.
    LaunchedEffect(current?.grade, videoView) {
        val e = current ?: return@LaunchedEffect
        videoView?.setFinish(VideoFinish.uniforms(e.grade))
    }
    LaunchedEffect(hdr, videoView) { videoView?.setHdr(hdr) }
    LaunchedEffect(showOriginal, videoView) { videoView?.setShowOriginal(showOriginal) }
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
                IconButton(onClick = onClose, enabled = saving == null) { DuoIcon(Duo.X, Modifier.semantics { contentDescription = "Close without saving" }) }
                Text("Edit video", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (current?.changed == true) {
                    Box(
                        Modifier.clip(CircleShape)
                            .pointerInput(Unit) {
                                detectTapGestures(onPress = {
                                    showOriginal = true
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        showOriginal = false
                                    }
                                })
                            }
                            .semantics { contentDescription = "Hold to see the original video" }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(if (showOriginal) "Original" else "Compare", color = Color.White)
                    }
                    TextButton(onClick = { edit = current.reset() }, enabled = saving == null) { Text("Reset", color = Color.White) }
                }
                TextButton(onClick = ::save, enabled = current?.changed == true && saving == null) {
                    Text("Save", color = if (current?.changed == true) CamColors.Accent else CamColors.Secondary, fontWeight = FontWeight.SemiBold)
                }
            }
            Box(
                Modifier.weight(1f).fillMaxWidth().clickable { playing = !playing },
                contentAlignment = Alignment.Center,
            ) {
                val shown = current?.let { outputAspect(clipAspect, it.rotation, if (showOriginal) null else it.aspect.ratio) } ?: clipAspect
                AndroidView(
                    factory = { ctx ->
                        GradedVideoView(ctx).apply {
                            onSurface = { surface -> if (surface != null) player.setVideoSurface(surface) else player.clearVideoSurface() }
                            videoView = this
                        }
                    },
                    onRelease = { view ->
                        player.clearVideoSurface()
                        if (videoView === view) videoView = null
                    },
                    modifier = Modifier.aspectRatio(shown.coerceIn(0.2f, 5f)),
                )
                if (!playing) {
                    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                        DuoIcon(Duo.Play, Modifier.semantics { contentDescription = "Play" }, size = 36.dp)
                    }
                }
            }
            if (current != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).clickable { playing = !playing }
                            .semantics { contentDescription = if (playing) "Pause" else "Play" },
                        contentAlignment = Alignment.Center,
                    ) {
                        DuoIcon(if (playing) Duo.Pause else Duo.Play, size = 28.dp)
                    }
                    Spacer(Modifier.size(12.dp))
                    Text(
                        "${QuickVideoEdit.clock(current.startMs)} – ${QuickVideoEdit.clock(current.endMs)}",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Saved length ${QuickVideoEdit.clock(current.outputMs)}", color = CamColors.Secondary, fontSize = 13.sp)
                }
                if (hdr && !current.grade.isIdentity) {
                    Text(
                        "HDR video: it's saved as standard video so the look shows the same everywhere.",
                        color = CamColors.Secondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
                Box(Modifier.fillMaxWidth().heightIn(min = TOOL_AREA_MIN)) {
                    when (tab) {
                        VideoTab.TRIM -> TrimTools(current, frames) { edit = it }
                        VideoTab.LOOKS -> LookTools(current, frames) { edit = it }
                        VideoTab.LIGHT -> SliderTools(current, LIGHT_TOOLS) { edit = it }
                        VideoTab.COLOUR -> SliderTools(current, COLOUR_TOOLS) { edit = it }
                        VideoTab.DETAIL -> SliderTools(current, DETAIL_TOOLS) { edit = it }
                        VideoTab.CROP -> CropTools(current) { edit = it }
                    }
                }
                VideoTabs(tab, current) { tab = it }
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

/** The editor's tool groups, in the photo editor's order with Trim first. */
private enum class VideoTab(val label: String) { TRIM("Trim"), LOOKS("Looks"), LIGHT("Light"), COLOUR("Colour"), DETAIL("Detail"), CROP("Crop") }

@Composable
private fun VideoTabs(selected: VideoTab, edit: QuickVideoEdit, onSelect: (VideoTab) -> Unit) {
    // Six tabs: they share the width evenly and scroll on a narrow screen rather than squeeze.
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        VideoTab.entries.forEach { t ->
            val changed = when (t) {
                VideoTab.TRIM -> edit.trimmed || edit.speed != 1f || edit.muted || edit.rotation != 0
                VideoTab.LOOKS -> edit.grade.lookOn
                VideoTab.LIGHT -> edit.grade.lightOn
                VideoTab.COLOUR -> edit.grade.colourOn
                VideoTab.DETAIL -> edit.grade.detailOn
                VideoTab.CROP -> edit.aspect != VideoAspect.ORIGINAL
            }
            Box(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50))
                    .background(if (t == selected) CamColors.Accent else Color.Transparent)
                    .clickable { onSelect(t) }
                    .semantics { contentDescription = t.label + if (changed) ", changed" else "" }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    t.label + if (changed && t != selected) " •" else "",
                    color = if (t == selected) CamColors.OnAccent else Color.White,
                    fontSize = 14.sp,
                    fontWeight = if (t == selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrimTools(current: QuickVideoEdit, frames: List<Bitmap>, onChange: (QuickVideoEdit) -> Unit) {
    Column {
        TrimBar(current, frames) { onChange(it) }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuickVideoEdit.SPEEDS.forEach { s ->
                EditorChip(QuickVideoEdit.speedLabel(s), on = current.speed == s) { onChange(current.withSpeed(s)) }
            }
            Spacer(Modifier.size(8.dp))
            EditorToolChip(
                if (current.muted) Duo.SpeakerSlash else Duo.SpeakerHigh,
                if (current.muted) "Sound off" else "Sound on",
                on = current.muted,
            ) { onChange(current.copy(muted = !current.muted)) }
            EditorToolChip(Duo.ArrowsClockwise, "Rotate", on = current.rotation != 0) { onChange(current.rotated()) }
        }
    }
}

/**
 * Every look of the photo editor, each drawn on a frame of this video, then the look's strength.
 * Tapping the chosen look again turns it off.
 */
@Composable
private fun LookTools(current: QuickVideoEdit, frames: List<Bitmap>, onChange: (QuickVideoEdit) -> Unit) {
    val sample = frames.getOrNull(frames.size / 2)
    var thumbs by remember(sample) { mutableStateOf<Map<Look, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(sample) {
        // A frame from an HDR clip can come back in a 10-bit or hardware format that can't be read
        // pixel by pixel; it is copied to a plain one first, and a frame that can't be read only
        // leaves the thumbnails empty (it took the editor down in 1.23.15).
        val frame = sample?.let { f ->
            withContext(Dispatchers.Default) {
                runCatching { if (f.config == Bitmap.Config.ARGB_8888) f else f.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
            }
        } ?: return@LaunchedEffect
        val w = frame.width
        val h = frame.height
        val base = IntArray(w * h)
        if (withContext(Dispatchers.Default) { runCatching { frame.getPixels(base, 0, w, 0, 0, w, h) }.isFailure }) return@LaunchedEffect
        // A few at a time, so the first looks show while the rest are still being drawn and the
        // row isn't rebuilt once per look.
        VIDEO_LOOKS.chunked(LOOK_THUMB_BATCH).forEach { batch ->
            val drawn = withContext(Dispatchers.Default) {
                batch.associateWith { look ->
                    val px = base.copyOf()
                    VideoGradeBaker.grade(px, w, h, VideoGrade(look = look))
                    Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
                }
            }
            thumbs = thumbs + drawn
        }
    }
    val grade = current.grade
    Column {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            items(VIDEO_LOOKS, key = { it.name }) { look ->
                val on = grade.look == look
                Column(
                    Modifier.width(LOOK_THUMB).clickable {
                        val next = if (on && look != Look.NONE) Look.NONE else look
                        onChange(current.copy(grade = grade.copy(look = next, strength = if (next == grade.look) grade.strength else 1f)))
                    }.semantics(mergeDescendants = true) {
                        contentDescription = look.label
                        selected = on
                        role = Role.RadioButton
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(LOOK_THUMB).clip(RoundedCornerShape(12.dp)).background(CamColors.Card)
                            .then(if (on) Modifier.border(2.dp, CamColors.Accent, RoundedCornerShape(12.dp)) else Modifier),
                    ) {
                        thumbs[look]?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                    }
                    Text(
                        look.label,
                        color = if (on) Color.White else CamColors.Secondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        if (grade.lookOn) {
            var local by remember(grade.look) { mutableFloatStateOf(grade.strength * 100f) }
            ValueRuler(
                label = "${grade.look.label} strength",
                valueText = "${local.roundToInt()}",
                value = local,
                low = 0f,
                high = FilterSettings.MAX_INTENSITY * 100f,
                default = 100f,
                snap = { it.roundToInt().toFloat() },
                enabled = true,
                onStart = {},
                onMove = {
                    local = it
                    onChange(current.copy(grade = grade.copy(strength = it / 100f)))
                },
                onEnd = {},
                onReset = {
                    local = 100f
                    onChange(current.copy(grade = grade.copy(strength = 1f)))
                },
                onType = null,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** One slider of the Light or Colour group: the photo editor's tool it matches and its value in the grade. */
private class GradeSlider(
    val tool: EditTool,
    val get: (VideoGrade) -> Float,
    val set: (VideoGrade, Float) -> VideoGrade,
)

private val LIGHT_TOOLS = listOf(
    GradeSlider(EditTool.EXPOSURE, { it.exposure }) { g, v -> g.copy(exposure = v) },
    GradeSlider(EditTool.BRIGHTNESS, { it.brightness }) { g, v -> g.copy(brightness = v) },
    GradeSlider(EditTool.CONTRAST, { it.contrast }) { g, v -> g.copy(contrast = v) },
    GradeSlider(EditTool.HIGHLIGHTS, { it.highlights }) { g, v -> g.copy(highlights = v) },
    GradeSlider(EditTool.SHADOWS, { it.shadows }) { g, v -> g.copy(shadows = v) },
    GradeSlider(EditTool.WHITES, { it.whites }) { g, v -> g.copy(whites = v) },
    GradeSlider(EditTool.BLACKS, { it.blacks }) { g, v -> g.copy(blacks = v) },
)

private val COLOUR_TOOLS = listOf(
    GradeSlider(EditTool.WARMTH, { it.warmth }) { g, v -> g.copy(warmth = v) },
    GradeSlider(EditTool.TINT, { it.tint }) { g, v -> g.copy(tint = v) },
    GradeSlider(EditTool.SATURATION, { it.saturation }) { g, v -> g.copy(saturation = v) },
    GradeSlider(EditTool.VIBRANCE, { it.vibrance }) { g, v -> g.copy(vibrance = v) },
)

/** Sharpen and grain run 0 to 100, vignette -100 (darker corners) to +100, as in the photo editor. */
private val DETAIL_TOOLS = listOf(
    GradeSlider(EditTool.SHARPEN, { it.sharpen }) { g, v -> g.copy(sharpen = v) },
    GradeSlider(EditTool.VIGNETTE, { it.vignette }) { g, v -> g.copy(vignette = v) },
    GradeSlider(EditTool.GRAIN, { it.grain }) { g, v -> g.copy(grain = v) },
)

/** The photo editor's tool row and ruler: pick a tool, drag its value (-100 to +100, or 0 to 100 for one-way tools). */
@Composable
private fun SliderTools(current: QuickVideoEdit, sliders: List<GradeSlider>, onChange: (QuickVideoEdit) -> Unit) {
    var selected by remember(sliders) { mutableStateOf(sliders.first().tool) }
    val slider = sliders.first { it.tool == selected }
    val grade = current.grade
    Column(Modifier.padding(top = 8.dp)) {
        ToolStrip(
            sliders.map { s ->
                val v = (s.get(grade) * 100f).roundToInt()
                StripTool(
                    key = s.tool.name,
                    icon = s.tool.icon(),
                    label = s.tool.label,
                    value = if (v == 0) null else if (s.tool.bipolar) signed("$v", v.toFloat()) else "$v",
                    selected = s.tool == selected,
                    changed = v != 0,
                    onClick = { selected = s.tool },
                )
            },
        )
        var local by remember(selected, grade) { mutableFloatStateOf(slider.get(grade) * 100f) }
        val shown = local.roundToInt()
        ValueRuler(
            label = slider.tool.label,
            valueText = if (slider.tool.bipolar) signed("$shown", shown.toFloat()) else "$shown",
            value = local,
            low = if (slider.tool.bipolar) -100f else 0f,
            high = 100f,
            default = 0f,
            snap = { it.roundToInt().toFloat() },
            enabled = true,
            onStart = {},
            onMove = {
                local = it
                onChange(current.copy(grade = slider.set(grade, it / 100f)))
            },
            onEnd = {},
            onReset = {
                local = 0f
                onChange(current.copy(grade = slider.set(grade, 0f)))
            },
            onType = null,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun CropTools(current: QuickVideoEdit, onChange: (QuickVideoEdit) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("Shape of the saved video, cropped from the centre", color = CamColors.Secondary, fontSize = 13.sp)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VideoAspect.entries.forEach { a ->
                EditorChip(a.label, on = current.aspect == a) { onChange(current.copy(aspect = a)) }
            }
            Spacer(Modifier.size(8.dp))
            EditorToolChip(Duo.ArrowsClockwise, "Rotate", on = current.rotation != 0) { onChange(current.rotated()) }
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
internal fun EditorToolChip(icon: Duo, label: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50)).background(if (on) CamColors.Accent else CamColors.Card).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoIcon(icon, tint = if (on) CamColors.OnAccent else Color.White, size = 18.dp)
        Text("  $label", color = if (on) CamColors.OnAccent else Color.White, fontSize = 14.sp)
    }
}

/** Width / height of the saved picture: the clip's, turned by [rotation], then cropped to [shape]. */
private fun outputAspect(clip: Float, rotation: Int, shape: Float?): Float {
    val turned = if (rotation % 180 != 0) 1f / clip else clip
    return shape ?: turned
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
private const val TAG = "VideoEdit"
/** How long a slider has to rest before the preview's look is rebuilt. */
private const val PREVIEW_SETTLE_MS = 90L
private val TOOL_AREA_MIN = 150.dp
private val LOOK_THUMB = 64.dp
private const val LOOK_THUMB_BATCH = 8
/** Every look the photo editor offers, Original first. */
private val VIDEO_LOOKS: List<Look> = listOf(Look.NONE) + LookGroup.grouped().flatMap { it.second }.filter { it != Look.NONE }
