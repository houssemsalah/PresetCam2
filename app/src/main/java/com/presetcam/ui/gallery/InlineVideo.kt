package com.presetcam.ui.gallery

import androidx.annotation.OptIn
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.material3.Text
import com.presetcam.domain.videoedit.QuickVideoEdit
import com.presetcam.ui.components.ThinSlider
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import kotlinx.coroutines.delay

/**
 * The gallery's own video player, in place of handing the file to another app: the video plays
 * where its poster was, with play and pause, a seek bar with the time, sound on and off and full
 * screen. A tap on the picture shows or hides the controls, as in the stock gallery; they hide by
 * themselves a few seconds into playback. The player stops and lets go of the file as soon as the
 * page is swiped away ([active] false), so a swipe never leaves sound playing on another page.
 *
 * The picture's view takes no touches (no built-in controller), so a sideways swipe still reaches
 * the pager and moves to the next photo.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun InlineVideoPlayer(
    uri: Uri,
    active: Boolean,
    fullScreen: Boolean,
    onFullScreen: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }

    var playing by remember(uri) { mutableStateOf(true) }
    var muted by remember(uri) { mutableStateOf(false) }
    var position by remember(uri) { mutableLongStateOf(0L) }
    var length by remember(uri) { mutableLongStateOf(0L) }
    var dragging by remember(uri) { mutableStateOf<Float?>(null) }
    var controls by remember(uri) { mutableStateOf(true) }
    var lastTouch by remember(uri) { mutableLongStateOf(System.currentTimeMillis()) }

    // Swiped to another page, or the viewer is going away: stop at once.
    LaunchedEffect(active) {
        if (!active) {
            player.pause()
            onClose()
        }
    }
    LaunchedEffect(playing) { player.playWhenReady = playing }
    LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }

    // The clock and the end of the video, read a few times a second while it plays.
    LaunchedEffect(player) {
        while (true) {
            if (player.duration > 0L) length = player.duration
            if (dragging == null) position = player.currentPosition.coerceAtLeast(0L)
            if (player.playbackState == Player.STATE_ENDED && playing) {
                playing = false
                controls = true
                player.seekTo(0L)
            }
            if (playing && controls && dragging == null && System.currentTimeMillis() - lastTouch > CONTROLS_HIDE_MS) controls = false
            delay(POSITION_TICK_MS)
        }
    }

    fun touched() {
        lastTouch = System.currentTimeMillis()
        controls = true
    }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    isClickable = false
                    isFocusable = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    this.player = player
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        // Tapping the picture shows or hides the controls; it never stops a sideways swipe.
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = if (controls) "Hide video controls" else "Show video controls",
                ) {
                    if (controls) controls = false else touched()
                },
        )
        AnimatedVisibility(controls || !playing, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.Center)) {
            Box(
                Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(role = Role.Button) {
                        touched()
                        playing = !playing
                    }
                    .semantics { contentDescription = if (playing) "Pause" else "Play" },
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(if (playing) Duo.Pause else Duo.Play, size = 36.dp)
            }
        }
        AnimatedVisibility(controls || !playing, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                    .then(if (fullScreen) Modifier.navigationBarsPadding() else Modifier)
                    .padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val shownMs = dragging?.let { (it * length).toLong() } ?: position
                Text(QuickVideoEdit.clock(shownMs), color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
                ThinSlider(
                    value = dragging ?: if (length > 0L) (position.toFloat() / length).coerceIn(0f, 1f) else 0f,
                    onValueChange = {
                        touched()
                        dragging = it
                    },
                    onValueChangeFinished = {
                        dragging?.let { f ->
                            val to = (f * length).toLong()
                            player.seekTo(to)
                            position = to
                        }
                        dragging = null
                    },
                    valueRange = 0f..1f,
                    enabled = length > 0L,
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "Video position"
                            stateDescription = "${QuickVideoEdit.clock(shownMs)} of ${QuickVideoEdit.clock(length)}"
                        },
                )
                Text(QuickVideoEdit.clock(length), color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
                Spacer(Modifier.width(2.dp))
                ControlButton(if (muted) Duo.SpeakerSlash else Duo.SpeakerHigh, if (muted) "Turn sound on" else "Turn sound off") {
                    touched()
                    muted = !muted
                }
                ControlButton(if (fullScreen) Duo.ArrowsIn else Duo.ArrowsOut, if (fullScreen) "Leave full screen" else "Full screen") {
                    touched()
                    onFullScreen(!fullScreen)
                }
            }
        }
    }
}

@Composable
private fun ControlButton(icon: Duo, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        DuoIcon(icon, size = 24.dp)
    }
}

private const val POSITION_TICK_MS = 200L
private const val CONTROLS_HIDE_MS = 3_000L
