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
import androidx.compose.ui.graphics.Color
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
import com.presetcam.ui.theme.CamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** One UI-style shutter: white ring, solid white disc for photo, red disc / square for video. */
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
    /** Sliding left while holding: the hold keeps going after release (hold-to-record lock); [onHoldEnd] is then not called. */
    onHoldLock: (() -> Unit)? = null,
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
    val innerSize by animateDpAsState(
        when {
            isRecording -> 28.dp
            busy -> 52.dp
            isVideo -> 62.dp
            else -> 74.dp
        } * scale,
        label = "shutterSize",
    )
    val corner by animateDpAsState((if (isRecording) 7.dp else 32.dp) * scale, label = "shutterCorner")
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
    Box(
        modifier = modifier
            .size(size)
            .border(3.5.dp * scale, Color.White, CircleShape)
            .clip(CircleShape)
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
                        val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
                        if (up == null) {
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
                    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
                    if (up != null) {
                        currentClick()
                    } else {
                        hold()
                        val lock = currentHoldLock
                        if (lock == null) {
                            waitForUpOrCancellation()
                            currentHoldEnd()
                        } else {
                            val lockDistance = HOLD_LOCK_DISTANCE.toPx()
                            var locked = false
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                if (!locked && down.position.x - change.position.x > lockDistance) {
                                    locked = true
                                    lock()
                                }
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
        Box(
            Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(corner))
                .background(if (enabled) inner else inner.copy(alpha = 0.4f)),
        )
        if (progress != null) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val stroke = 4.dp.toPx()
                drawArc(
                    color = CamColors.Accent,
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

/**
 * One UI zoom pills: small dark circles with the stop number; the active one grows, turns accent
 * and shows the exact current ratio. Labels come from [LensMap.label] (2.74 reads "3").
 */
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
    // Plain numbers over the viewfinder, the one in use in a dark disc with its exact ratio.
    val activeStop = stops.lastOrNull { current >= it.zoom * 0.98f } ?: stops.firstOrNull()
    val turn = LocalIconRotation.current
    Row(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stops.forEach { stop ->
            val active = stop == activeStop
            val exact = abs(stop.zoom - current) <= stop.zoom * 0.02f
            val crop = stop.kind == ZoomStop.Kind.CROP
            val text = if (active && !exact) formatZoom(current) else LensMap.label(stop.zoom) + if (active) "x" else ""
            val size by animateDpAsState(if (active) 40.dp else 34.dp, label = "pill")
            val spoken = "Zoom ${LensMap.label(stop.zoom)}x" +
                if (crop) ", crop of the ${LensMap.label(stop.lensZoomBase)}x lens" else ", lens"
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(if (active) CamColors.RoundButton else Color.Transparent)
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
                Text(
                    text = text,
                    color = when {
                        active -> CamColors.Accent
                        crop -> Color.White.copy(alpha = 0.7f)
                        else -> Color.White
                    },
                    fontSize = if (active) 13.sp else 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.rotateWithPhone(turn),
                )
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
            color = CamColors.Accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .background(CamColors.Pill)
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
                    .padding(end = 8.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(CamColors.PillButton)
                    .clickable(role = Role.Button, onClickLabel = "Close fine zoom", onClick = onClose)
                    .semantics { contentDescription = "Close fine zoom" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(androidx.compose.material.icons.Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            stops.forEach { stop ->
                Text(
                    LensMap.label(stop.zoom),
                    color = if (abs(stop.zoom - current) <= stop.zoom * 0.02f) CamColors.Accent else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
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
                .size(52.dp)
                .align(Alignment.Center)
                .rotateWithPhone(turn)
                .clip(CircleShape)
                .background(CamColors.RoundButton)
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
            val image = bitmap
            if (image != null) {
                Image(image.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(52.dp))
            } else {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        if (finishing > 0) {
            // Photos still merging or getting their look behind the shutter.
            CircularProgressIndicator(
                modifier = Modifier
                    .size(56.dp)
                    .align(Alignment.Center)
                    .clearAndSetSemantics { },
                color = CamColors.Accent,
                strokeWidth = 2.dp,
            )
        }
        if (showEditBadge) {
            Box(
                Modifier
                    .size(20.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(CamColors.Accent)
                    .border(1.5.dp, Color.Black, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, tint = CamColors.OnAccent, modifier = Modifier.size(12.dp))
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
private val HOLD_LOCK_DISTANCE = 56.dp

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
        modifier = modifier.clip(CircleShape).background(CamColors.Pill).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        lenses.forEachIndexed { i, stop ->
            val on = stop == active
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (on) CamColors.Accent else Color.Transparent)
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
                    fontWeight = FontWeight.Bold,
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
