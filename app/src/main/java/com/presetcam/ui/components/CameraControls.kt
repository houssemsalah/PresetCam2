package com.presetcam.ui.components

import android.graphics.Bitmap
import android.hardware.camera2.CaptureResult
import android.net.Uri
import android.util.Size
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.camera.Live3AState
import com.presetcam.domain.ExposureFormat
import com.presetcam.domain.LensMap
import com.presetcam.domain.ZoomStop
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.fingerSpring
import com.presetcam.ui.theme.motionSpring
import com.presetcam.domain.gesture.QuickTakeLock
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * What the shutter's hold is doing, shared with the screen: whether the finger is down after the
 * hold started, how far along the lock track it is (0..1) and whether it reached the lock.
 */
@Stable
class ShutterHoldState {
    var holding by mutableStateOf(false)
        internal set
    var progress by mutableFloatStateOf(0f)
        internal set
    var locked by mutableStateOf(false)
        internal set

    internal fun begin() {
        progress = 0f
        locked = false
        holding = true
    }

    internal fun end() {
        holding = false
        progress = 0f
        locked = false
    }
}

/** One UI-style shutter: white ring, solid white disc for photo, red disc / square for video. */
/** How a press on the shutter went on. A drag that turns the preset ring takes the press away. */
private enum class Press { LIFTED, HELD, TAKEN }

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.awaitPress(): Press =
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { if (waitForUpOrCancellation() != null) Press.LIFTED else Press.TAKEN } ?: Press.HELD

/**
 * The shutter. Tap takes a photo (or starts/stops video); holding it fires [onHoldStart] and
 * [onHoldEnd] on release (burst). [progress] (0..100) draws the vendor processing ring.
 */
@Composable
fun ShutterButton(
    isVideo: Boolean,
    isRecording: Boolean,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Int? = null,
    onHoldStart: (() -> Unit)? = null,
    onHoldEnd: () -> Unit = {},
    size: androidx.compose.ui.unit.Dp = 80.dp,
    /** Quick shutter: click fires on touch-down; holding past the long-press time still starts a burst. */
    fireOnPress: Boolean = false,
    /** Read out after the label when holding does something ("Hold for burst"). */
    holdHint: String = "Hold for burst",
    /**
     * Sliding right while holding: the hold keeps going after release (hold-to-record lock, as on
     * the iPhone); [onHoldEnd] is then not called. Set, it also shows the lock target while holding.
     */
    onHoldLock: (() -> Unit)? = null,
    /** While holding: the finger's travel above (positive) or below (negative) where it went down, in px. */
    onHoldDrag: ((travelUpPx: Float) -> Unit)? = null,
    /** Shared with the screen, which fades the side buttons while the shutter is held. */
    holdState: ShutterHoldState? = null,
    /** The zoom shown above the shutter while sliding to zoom ("2.4x"); null hides it. */
    zoomReadout: String? = null,
    /** The ring's colour: the preset in use. */
    ring: Color = Color.White,
    /** The photo disc's width on an 80 dp button; smaller than the ring leaves a gap between them. */
    core: androidx.compose.ui.unit.Dp = 74.dp,
    /** Drawn on the photo disc (the preset's icon); hidden for video, while recording and while busy. */
    glyph: (@Composable () -> Unit)? = null,
    /** Light being gathered (0..1): a wide ring fills around the button while it stays a photo button. */
    gathering: Float? = null,
) {
    val inner by animateColorAsState(
        when {
            isRecording || isVideo -> CamColors.Record
            else -> Color.White
        },
        label = "shutterColor",
    )
    val scale = size / 80.dp
    // A photo shutter is one solid white disc (the ring and disc meet); video keeps the red disc
    // inside the ring, and busy shrinks the disc so the ring shows.
    // QuickTake: while the finger is down and not locked, the disc is a big red record button that
    // follows the finger toward the lock; once locked or lifted it is the usual stop square.
    val quickHold = (onHoldLock != null || onHoldDrag != null) && holdState?.holding == true && holdState.locked.not()
    val innerSize by animateDpAsState(
        when {
            quickHold -> 58.dp
            isRecording -> 30.dp
            gathering != null -> 84.dp / scale
            busy -> 52.dp
            isVideo -> 62.dp
            else -> core
        } * scale,
        label = "shutterSize",
    )
    val corner by animateDpAsState((if (isRecording && !quickHold) 9.dp else 42.dp) * scale, motionSpring(), label = "shutterCorner")
    val label = when {
        isRecording -> "Stop recording"
        isVideo -> "Start recording"
        else -> "Take photo"
    }
    val currentClick by androidx.compose.runtime.rememberUpdatedState(onClick)
    val currentHoldStart by androidx.compose.runtime.rememberUpdatedState(onHoldStart)
    val currentHoldEnd by androidx.compose.runtime.rememberUpdatedState(onHoldEnd)
    val currentEnabled by androidx.compose.runtime.rememberUpdatedState(enabled)
    val currentFireOnPress by androidx.compose.runtime.rememberUpdatedState(fireOnPress)
    val currentHoldLock by androidx.compose.runtime.rememberUpdatedState(onHoldLock)
    val currentHoldDrag by androidx.compose.runtime.rememberUpdatedState(onHoldDrag)
    val currentHoldState by androidx.compose.runtime.rememberUpdatedState(holdState)
    Box(
        modifier = modifier
            .size(size)
            .drawBehind { if (gathering != null) shutterGlow(ring, gathering, GLOW.toPx(), GATHER_RING.toPx(), GATHER_WIDTH.toPx()) }
            // Style A: a plain white 3 dp ring, no colour and no glow.
            .border(if (gathering != null) 0.dp else 3.dp, if (gathering != null) Color.Transparent else ring, CircleShape)
            // Not keyed on enabled: the shot itself makes the button busy, and restarting the input
            // there would drop the gesture, so the burst would never hear the finger lift.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (!currentEnabled) return@awaitEachGesture
                    val hold = currentHoldStart
                    if (currentFireOnPress) {
                        currentClick()
                        if (hold == null) {
                            waitForUpOrCancellation()
                            return@awaitEachGesture
                        }
                        // The first photo is already taken; a long hold carries on as a burst.
                        if (awaitPress() == Press.HELD) {
                            hold()
                            waitForUpOrCancellation()
                            currentHoldEnd()
                        }
                        return@awaitEachGesture
                    }
                    if (hold == null) {
                        if (waitForUpOrCancellation() != null) currentClick()
                        return@awaitEachGesture
                    }
                    val press = awaitPress()
                    if (press == Press.LIFTED) {
                        currentClick()
                    } else if (press == Press.HELD) {
                        hold()
                        val lock = currentHoldLock
                        val drag = currentHoldDrag
                        if (lock == null && drag == null) {
                            waitForUpOrCancellation()
                            currentHoldEnd()
                        } else {
                            val lockDistance = HOLD_LOCK_DISTANCE.toPx() * scale
                            val state = currentHoldState
                            var locked = false
                            state?.begin()
                            try {
                                while (true) {
                                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val dx = change.position.x - down.position.x
                                    currentHoldDrag?.invoke(down.position.y - change.position.y)
                                    if (lock != null) state?.progress = QuickTakeLock.progress(dx, lockDistance)
                                    if (lock != null && !locked && QuickTakeLock.locks(dx, lockDistance)) {
                                        locked = true
                                        state?.locked = true
                                        lock()
                                    }
                                    change.consume()
                                }
                            } finally {
                                state?.end()
                            }
                            if (!locked) currentHoldEnd()
                        }
                    }
                }
            }
            .testTag("shutter")
            .semantics {
                // Changes only when what the button does changes (photo, start, stop), never with
                // the processing ring or the recording time, so TalkBack does not re-read it.
                contentDescription = label + if (onHoldStart != null) ". $holdHint" else ""
                if (busy) stateDescription = "Busy"
                role = Role.Button
                onClick(label) {
                    if (enabled) currentClick()
                    enabled
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (onHoldLock != null && holdState != null) {
            QuickTakeLockTrack(holdState, scale)
        }
        val slide by androidx.compose.animation.core.animateFloatAsState(
            if (quickHold) holdState?.progress ?: 0f else 0f,
            // Stiff while the finger drives it (no visible lag), a soft spring home when it lets go.
            if (quickHold) fingerSpring() else motionSpring(),
            label = "quickTakeSlide",
        )
        Box(
            Modifier
                .graphicsLayer { translationX = slide * HOLD_LOCK_DISTANCE.toPx() * scale }
                .size(innerSize)
                .clip(RoundedCornerShape(corner))
                .background(if (enabled) inner else inner.copy(alpha = 0.4f)),
            contentAlignment = Alignment.Center,
        ) {
            // Style A: nothing inside the shutter.
        }
        if (onHoldLock != null || onHoldDrag != null) {
            QuickTakeZoomReadout(zoomReadout, size)
        }
        if (progress != null) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val stroke = 4.dp.toPx()
                drawArc(
                    color = ring,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0, 100) / 100f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                    size = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                )
            }
        }
    }
}

/** The soft light around the shutter in its ring's colour and, while light is gathered, the ring that fills. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.shutterGlow(color: Color, gathering: Float?, reach: Float, ringSize: Float, ringWidth: Float) {
    val radius = if (gathering != null) ringSize / 2 else size.minDimension / 2
    val outer = radius + reach
    drawCircle(
        androidx.compose.ui.graphics.Brush.radialGradient(
            0f to color.copy(alpha = 0f),
            radius / outer * 0.98f to color.copy(alpha = 0f),
            radius / outer to color.copy(alpha = 0.22f),
            1f to color.copy(alpha = 0f),
            center = center,
            radius = outer,
        ),
        outer,
    )
    if (gathering == null) return
    val corner = androidx.compose.ui.geometry.Offset(center.x - (ringSize - ringWidth) / 2, center.y - (ringSize - ringWidth) / 2)
    val box = androidx.compose.ui.geometry.Size(ringSize - ringWidth, ringSize - ringWidth)
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(ringWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, corner, box, style = stroke)
    if (gathering > 0f) drawArc(color, -90f, 360f * gathering.coerceAtMost(1f), false, corner, box, style = stroke)
}

private val GLOW = 34.dp
private val GATHER_RING = 120.dp
private val GATHER_WIDTH = 7.dp

/**
 * Style A: the zoom row has no background. The stop in use is a white pill with near-black text;
 * the others are white text with the photo shadow, over the viewfinder's soft bottom shade
 * ([VIEWFINDER_EDGE_SHADE]), which keeps them at 4.5:1 over a white sky (ZoomPillContrastTest).
 */
internal const val ZOOM_CROP_TEXT_ALPHA = 0.9f

/** How dark the viewfinder's bottom edge gets behind the zoom row and the preset name. */
internal const val VIEWFINDER_EDGE_SHADE = 0.6f

/** Room each side of a zoom number before its disc starts to widen. */
private val ZOOM_TEXT_INSET = 5.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ZoomPills(
    stops: List<ZoomStop>,
    current: Float,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier,
    /** Long press on any stop: the fine zoom ruler. */
    onLongPress: (() -> Unit)? = null,
) {
    // No background (style A); the stop in use is a white pill with its exact ratio.
    val activeStop = stops.lastOrNull { current >= it.zoom * 0.98f } ?: stops.firstOrNull()
    val turn = LocalIconRotation.current
    Row(
        modifier = modifier.padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stops.forEach { stop ->
            val active = stop == activeStop
            val exact = abs(stop.zoom - current) <= stop.zoom * 0.02f
            val crop = stop.kind == ZoomStop.Kind.CROP
            val text = if (active && !exact) formatZoom(current) else LensMap.label(stop.zoom) + if (active) "x" else ""
            val spoken = "Zoom ${LensMap.label(stop.zoom)}x" +
                if (crop) ", crop of the ${LensMap.label(stop.lensZoomBase)}x lens" else ", lens"
            // The tap area is 48 x 48 dp (the phone run measured 42 x 34); the pill drawn inside it
            // keeps its 34 dp look.
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 48.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = spoken,
                        onLongClickLabel = if (onLongPress != null) "Fine zoom" else null,
                        onLongClick = onLongPress,
                    ) { onSelect(stop.zoom) }
                    .semantics {
                        contentDescription = spoken
                        selected = active
                    },
                contentAlignment = Alignment.Center,
            ) {
              Box(
                // Widens when large phone text needs the room (R-046).
                Modifier
                    .height(34.dp)
                    .widthIn(min = 42.dp)
                    .clip(CircleShape)
                    .background(if (active) Color.White else Color.Transparent)
                    .padding(horizontal = ZOOM_TEXT_INSET),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                    text = text,
                    color = when {
                        active -> CamColors.OnAccent
                        crop -> Color.White.copy(alpha = ZOOM_CROP_TEXT_ALPHA)
                        else -> Color.White
                    },
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = if (active) null else com.presetcam.ui.halo.PhotoShadow),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.rotateWithPhone(turn),
                )
              }
            }
        }
    }
}

/**
 * Fine zoom: a dark pill with a tick ruler under a fixed accent needle. Dragging left zooms in,
 * on a log scale (each [ZoomRulerMath.DP_PER_DOUBLING] doubles the zoom); the ratio reads above
 * and the lens stops below jump straight to a stop. × closes it.
 */
@Composable
fun ZoomRuler(
    stops: List<ZoomStop>,
    current: Float,
    minZoom: Float,
    maxZoom: Float,
    onZoom: (Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val pxPerDoubling = with(density) { ZoomRulerMath.DP_PER_DOUBLING.dp.toPx() }
    val latest by androidx.compose.runtime.rememberUpdatedState(current)
    val zoomTo by androidx.compose.runtime.rememberUpdatedState(onZoom)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            formatZoom(current).replace("x", " x"),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = com.presetcam.ui.halo.PhotoShadow),
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(48.dp)
                // Style A: no pill behind the ruler; the photo's lower edge is shaded instead.
                .testTag("zoom_ruler")
                .semantics {
                    contentDescription = "Fine zoom, ${formatZoom(current)}"
                    stateDescription = formatZoom(current)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 20.dp, end = 8.dp)
                    .pointerInput(minZoom, maxZoom) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            var zoom = latest
                            var last = down.position.x
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                zoom = ZoomRulerMath.dragged(zoom, change.position.x - last, pxPerDoubling, minZoom, maxZoom)
                                last = change.position.x
                                change.consume()
                                zoomTo(zoom)
                            }
                        }
                    },
            ) {
                val centre = size.width / 2f
                val mid = size.height / 2f
                val here = ZoomRulerMath.log2(current)
                // A tick every tenth of a doubling; taller at whole lens stops.
                val step = 0.1f
                val first = kotlin.math.floor((here - centre / pxPerDoubling) / step).toInt()
                val last = kotlin.math.ceil((here + centre / pxPerDoubling) / step).toInt()
                val stopLogs = stops.map { ZoomRulerMath.log2(it.zoom) }
                for (i in first..last) {
                    val at = i * step
                    val zoomAt = ZoomRulerMath.pow2(at)
                    if (zoomAt < minZoom * 0.999f || zoomAt > maxZoom * 1.001f) continue
                    val x = centre + (at - here) * pxPerDoubling
                    val major = stopLogs.any { abs(it - at) < step / 2 }
                    val h = if (major) size.height * 0.46f else size.height * 0.26f
                    drawLine(
                        color = Color.White.copy(alpha = if (major) 0.95f else 0.55f),
                        start = androidx.compose.ui.geometry.Offset(x, mid - h / 2),
                        end = androidx.compose.ui.geometry.Offset(x, mid + h / 2),
                        strokeWidth = if (major) 2.5f else 1.6f,
                    )
                }
                drawLine(
                    color = CamColors.Accent,
                    start = androidx.compose.ui.geometry.Offset(centre, mid - size.height * 0.34f),
                    end = androidx.compose.ui.geometry.Offset(centre, mid + size.height * 0.34f),
                    strokeWidth = 5f,
                )
            }
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Close fine zoom", onClick = onClose)
                    .semantics { contentDescription = "Close fine zoom" },
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(Duo.X, size = 28.dp)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            stops.forEach { stop ->
                Text(
                    LensMap.label(stop.zoom),
                    color = if (abs(stop.zoom - current) <= stop.zoom * 0.02f) CamColors.OnAccent else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(
                        shadow = if (abs(stop.zoom - current) <= stop.zoom * 0.02f) null else com.presetcam.ui.halo.PhotoShadow,
                    ),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (abs(stop.zoom - current) <= stop.zoom * 0.02f) Color.White else Color.Transparent)
                        .clickable(role = Role.Button, onClickLabel = "Zoom ${LensMap.label(stop.zoom)}x") { onZoom(stop.zoom) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** The ruler's scale: zoom is spaced by doublings, so 1x to 2x is as wide as 5x to 10x. */
internal object ZoomRulerMath {
    const val DP_PER_DOUBLING = 110f

    fun log2(zoom: Float): Float = (kotlin.math.ln(zoom.toDouble()) / kotlin.math.ln(2.0)).toFloat()
    fun pow2(value: Float): Float = Math.pow(2.0, value.toDouble()).toFloat()

    /** Zoom after dragging [dx] px (left = negative = closer), kept in [min]..[max]. */
    fun dragged(zoom: Float, dx: Float, pxPerDoubling: Float, min: Float, max: Float): Float =
        pow2(log2(zoom) - dx / pxPerDoubling).coerceIn(min, max)
}

fun formatZoom(zoom: Float): String = if (abs(zoom - zoom.roundToInt()) < 0.05f) {
    "${zoom.roundToInt()}x"
} else {
    String.format(Locale.US, "%.1fx", zoom)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryThumbnail(
    uri: Uri?,
    onLongClick: (() -> Unit)? = null,
    showEditBadge: Boolean = false,
    finishing: Int = 0,
    /** A picture of a photo still being merged; shown over [uri]'s thumbnail until it is saved. */
    preview: Bitmap? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        bitmap = uri?.let {
            withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.loadThumbnail(it, Size(160, 160), null)
                } catch (e: IOException) {
                    null
                }
            }
        }
    }
    val turn = LocalIconRotation.current
    Box(modifier.size(56.dp)) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .align(Alignment.Center)
                .rotateWithPhone(turn)
                .clip(CircleShape)
                // Style A: a photo gets a white border; with no photo yet, only the bare icon.
                .then(if (preview != null || bitmap != null) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = if (onLongClick != null) "Open in the phone's gallery" else null,
                    onLongClick = onLongClick,
                )
                .testTag("thumbnail")
                .semantics {
                    // One node with a fixed name; the photos still finishing are its state, so the
                    // spinner beside it never takes focus or re-announces.
                    contentDescription = if (uri != null) "Gallery, last capture" else "Gallery"
                    if (finishing > 0) stateDescription = if (finishing == 1) "Finishing 1 photo" else "Finishing $finishing photos"
                },
            contentAlignment = Alignment.Center,
        ) {
            val image = preview ?: bitmap
            if (image != null) {
                Image(image.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).padding(2.dp).clip(CircleShape))
            } else {
                DuoIcon(Duo.ImageSquare, size = 28.dp)
            }
        }
        if (finishing > 0) {
            // Photos still merging or getting their look behind the shutter.
            CircularProgressIndicator(
                modifier = Modifier
                    .size(56.dp)
                    .align(Alignment.Center)
                    .clearAndSetSemantics { },
                color = LocalAccent.current,
                strokeWidth = 2.dp,
            )
        }
        if (showEditBadge) {
            Box(
                Modifier
                    .size(20.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.5.dp, Color.Black, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(Duo.PencilSimple, tint = CamColors.OnAccent, accent = CamColors.OnAccent, size = 12.dp)
            }
        }
    }
}

/** Live sensor values from capture results — what the camera is actually doing, not what we asked. */
@Composable
fun Live3AOverlay(state: Live3AState, modifier: Modifier = Modifier) {
    val iso = state.iso?.let { "ISO $it" } ?: "ISO –"
    val shutter = state.exposureNanos?.takeIf { it > 0 }?.let { ExposureFormat.shutter(it) } ?: "–"
    val focus = state.focusDistanceDiopters?.let {
        if (it <= 0f) "∞" else String.format(Locale.US, "%.2fm", 1f / it)
    } ?: "–"
    val focal = state.focalLengthMm?.let { String.format(Locale.US, "%.1fmm", it) } ?: "–"
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text("$iso  $shutter  F $focus  $focal", color = Color.White, fontSize = 11.sp)
        Text(
            "AE ${aeName(state.aeState)}  AF ${afName(state.afState)}  AWB ${awbName(state.awbState)}",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 10.sp,
        )
    }
}

private fun aeName(state: Int?): String = when (state) {
    null -> "–"
    CaptureResult.CONTROL_AE_STATE_INACTIVE -> "inactive"
    CaptureResult.CONTROL_AE_STATE_SEARCHING -> "search"
    CaptureResult.CONTROL_AE_STATE_CONVERGED -> "converged"
    CaptureResult.CONTROL_AE_STATE_LOCKED -> "locked"
    CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED -> "flash"
    CaptureResult.CONTROL_AE_STATE_PRECAPTURE -> "precapture"
    else -> state.toString()
}

private fun afName(state: Int?): String = when (state) {
    null -> "–"
    CaptureResult.CONTROL_AF_STATE_INACTIVE -> "inactive"
    CaptureResult.CONTROL_AF_STATE_PASSIVE_SCAN, CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN -> "scan"
    CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED -> "focused"
    CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED -> "locked"
    CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED -> "miss"
    CaptureResult.CONTROL_AF_STATE_PASSIVE_UNFOCUSED -> "unfocused"
    else -> state.toString()
}

private fun awbName(state: Int?): String = when (state) {
    null -> "–"
    CaptureResult.CONTROL_AWB_STATE_INACTIVE -> "inactive"
    CaptureResult.CONTROL_AWB_STATE_SEARCHING -> "search"
    CaptureResult.CONTROL_AWB_STATE_CONVERGED -> "converged"
    CaptureResult.CONTROL_AWB_STATE_LOCKED -> "locked"
    else -> state.toString()
}

/** How far left to slide a held shutter to lock hold-to-record. */
/**
 * The QuickTake lock, to the right of the shutter while it is held: a faint glass track from the
 * shutter to a round lock target that fills in as the record disc reaches it, then turns white
 * with a closed padlock. Springs in when the hold starts and away when it ends.
 */
@Composable
private fun QuickTakeLockTrack(state: ShutterHoldState, scale: Float) {
    val shown by androidx.compose.animation.core.animateFloatAsState(if (state.holding) 1f else 0f, motionSpring(), label = "lockShown")
    if (shown <= 0.01f) return
    val distance = HOLD_LOCK_DISTANCE * scale
    val target = LOCK_TARGET_SIZE * scale
    val reach = state.progress
    val lockFill by animateColorAsState(
        when {
            state.locked -> Color.White
            reach > 0.85f -> Color.White.copy(alpha = 0.45f)
            else -> CamColors.Pill
        },
        label = "lockFill",
    )
    val turn = LocalIconRotation.current
    // The track runs from the shutter's centre to the target's, under the ring and the disc.
    Box(
        Modifier
            .absoluteOffset(x = distance / 2)
            .requiredWidth(distance + target)
            .requiredHeight(target)
            .graphicsLayer { alpha = shown * 0.9f }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f)),
    )
    Box(
        Modifier
            .absoluteOffset(x = distance)
            .requiredSize(target)
            .graphicsLayer {
                alpha = shown
                val pop = if (state.locked) 1.12f else 1f + 0.08f * reach
                scaleX = shown * pop
                scaleY = shown * pop
            }
            .clip(CircleShape)
            .background(lockFill),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (state.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
            contentDescription = null,
            tint = if (state.locked) Color.Black else Color.White,
            modifier = Modifier.size(20.dp * scale).rotateWithPhone(turn),
        )
    }
}

/**
 * The zoom ratio in a glass pill above the shutter while the finger slides to zoom, like the
 * iPhone's QuickTake readout. Fades in and out; the text turns with the phone.
 */
@Composable
private fun QuickTakeZoomReadout(text: String?, shutterSize: androidx.compose.ui.unit.Dp) {
    // Keeps the last ratio on screen while the pill fades out (a plain holder: no recomposition).
    val held = remember { arrayOf("") }
    if (text != null) held[0] = text
    val last = held[0]
    val shown by androidx.compose.animation.core.animateFloatAsState(if (text != null) 1f else 0f, motionSpring(), label = "zoomReadout")
    if (shown <= 0.01f) return
    val turn = LocalIconRotation.current
    Box(
        Modifier
            .offset(y = -(shutterSize / 2 + READOUT_GAP))
            .wrapContentSize(unbounded = true)
            .graphicsLayer {
                alpha = shown
                scaleX = 0.85f + 0.15f * shown
                scaleY = 0.85f + 0.15f * shown
            }
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .semantics { contentDescription = "Zoom $last" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            last,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = com.presetcam.ui.halo.PhotoShadow),
            maxLines = 1,
            modifier = Modifier.rotateWithPhone(turn),
        )
    }
}

private val LOCK_TARGET_SIZE = 44.dp

/** From the shutter's edge up to the zoom readout's centre. */
private val READOUT_GAP = 72.dp

/** From the shutter's centre to the lock target's centre, for an 80 dp shutter. */
private val HOLD_LOCK_DISTANCE = 80.dp

/**
 * Pro lenses as the stock Expert RAW names them, in one dark pill: UW (ultra wide), W (main),
 * T and ST (telephotos, nearest first). Only the real lenses: crops are left to pinch and the ruler.
 */
@Composable
fun LensPills(stops: List<ZoomStop>, current: Float, onSelect: (Float) -> Unit, modifier: Modifier = Modifier) {
    val lenses = stops.filter { it.kind == ZoomStop.Kind.LENS }
    if (lenses.size < 2) return
    val names = LensNames.of(lenses.map { it.zoom })
    val active = lenses.lastOrNull { current >= it.zoom * 0.98f } ?: lenses.first()
    val turn = LocalIconRotation.current
    Row(
        modifier = modifier.padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        lenses.forEachIndexed { i, stop ->
            val on = stop == active
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable(role = Role.Button, onClickLabel = "Zoom ${LensMap.label(stop.zoom)}x") { onSelect(stop.zoom) }
                    .semantics {
                        contentDescription = "${names[i]} lens, zoom ${LensMap.label(stop.zoom)}x"
                        selected = on
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    names[i],
                    color = if (on) CamColors.OnAccent else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = if (on) null else com.presetcam.ui.halo.PhotoShadow),
                    modifier = Modifier.rotateWithPhone(turn),
                )
            }
        }
    }
}

/** Expert RAW lens names for lens zooms in order: UW below 1x, W at 1x, then T, ST, ST2… */
internal object LensNames {
    fun of(zooms: List<Float>): List<String> {
        var teles = 0
        return zooms.map { z ->
            when {
                z < 0.95f -> "UW"
                z < 1.5f -> "W"
                else -> when (teles++) {
                    0 -> "T"
                    1 -> "ST"
                    else -> "ST$teles"
                }
            }
        }
    }
}
