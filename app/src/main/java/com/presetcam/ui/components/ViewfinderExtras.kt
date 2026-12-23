package com.presetcam.ui.components

import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.Histogram
import androidx.compose.ui.graphics.StrokeCap
import com.presetcam.ui.theme.Accents
import com.presetcam.ui.theme.CamColors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * Roll of the phone in degrees from the gravity sensor (0 = level in portrait), or null when the
 * phone has no gravity or accelerometer sensor. Listens only while composed.
 */
@Composable
fun rememberRollDegrees(enabled: Boolean): Float? {
    val context = LocalContext.current
    var roll by remember { mutableStateOf<Float?>(null) }
    DisposableEffect(enabled) {
        if (!enabled) {
            roll = null
            return@DisposableEffect onDispose { }
        }
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (manager == null || sensor == null) return@DisposableEffect onDispose { }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                // Portrait: gravity along +y. The angle of (x, y) from that axis is the roll.
                val angle = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
                val previous = roll
                roll = if (previous == null) angle else previous + (angle - previous) * SMOOTHING
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }
    return roll
}

private const val SMOOTHING: Float = 0.25f
private const val LEVEL_TOLERANCE_DEGREES: Float = 1f

/** Horizon level: a line that takes [levelColor] when the phone is within 1° of level. */
@Composable
fun LevelIndicator(rollDegrees: Float?, modifier: Modifier = Modifier, levelColor: Color = Accents.Mint) {
    val roll = rollDegrees ?: return
    val level = abs(roll) <= LEVEL_TOLERANCE_DEGREES
    Box(
        modifier.fillMaxSize().semantics {
            // Level is shown by colour; the state says it in words too.
            contentDescription = "Horizon level"
            stateDescription = if (level) "Level" else "Tilted ${abs(roll).roundToInt()} degrees"
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.width(148.dp).height(24.dp)) {
            val stroke = 2.dp.toPx()
            val y = size.height / 2
            val half = 50.dp.toPx()
            val middle = size.width / 2
            // Off level, two short marks show where the line should come to rest.
            if (!level) {
                val mark = 14.dp.toPx()
                drawLine(Color.White.copy(alpha = 0.6f), Offset(0f, y), Offset(mark, y), stroke, StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.6f), Offset(size.width - mark, y), Offset(size.width, y), stroke, StrokeCap.Round)
            }
            rotate(if (level) 0f else -roll) {
                drawLine(if (level) levelColor else Color.White, Offset(middle - half, y), Offset(middle + half, y), stroke, StrokeCap.Round)
            }
        }
    }
}

/** Live luminance histogram, with clipping warnings when highlights or shadows pile up. */
@Composable
fun HistogramView(histogram: Histogram?, modifier: Modifier = Modifier) {
    val data = histogram ?: return
    val warn = when {
        data.clippedHighlights > Histogram.WARN_SHARE -> "Highlights clipping"
        data.clippedShadows > Histogram.WARN_SHARE -> "Shadows clipping"
        else -> null
    }
    Box(
        modifier
            .width(122.dp)
            .height(64.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CamColors.Glass)
            .border(1.dp, CamColors.GlassLine, RoundedCornerShape(20.dp))
            .semantics { contentDescription = "Histogram" + (warn?.let { ". $it" } ?: "") },
    ) {
        Canvas(Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 10.dp)) {
            val bars = HistogramBars.of(data.bins, HISTOGRAM_BARS)
            val step = size.width / HISTOGRAM_BARS
            val width = step * 0.8f
            val round = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx())
            bars.forEachIndexed { i, value ->
                // The bars at the end where detail is being lost turn coral, as well as being said.
                val lost = (i >= HISTOGRAM_BARS - LOST_BARS && data.clippedHighlights > Histogram.WARN_SHARE) ||
                    (i < LOST_BARS && data.clippedShadows > Histogram.WARN_SHARE)
                val h = maxOf(size.height * value, 2.dp.toPx())
                val color = if (lost) Accents.Coral else Color.White.copy(alpha = 0.6f + 0.4f * i / HISTOGRAM_BARS)
                drawRoundRect(color, Offset(i * step, size.height - h), androidx.compose.ui.geometry.Size(width, h), round)
            }
        }
    }
}

/** A histogram's many bins gathered into a few bars, the tallest reaching the top. */
internal object HistogramBars {
    fun of(bins: List<Float>, count: Int): List<Float> {
        if (bins.isEmpty()) return List(count) { 0f }
        val bars = List(count) { i ->
            val from = i * bins.size / count
            val to = maxOf(from + 1, (i + 1) * bins.size / count)
            var peak = 0f
            for (b in from until minOf(to, bins.size)) peak = maxOf(peak, bins[b])
            peak
        }
        val top = bars.max()
        return if (top <= 0f) bars else bars.map { it / top }
    }
}

private const val HISTOGRAM_BARS = 21
private const val LOST_BARS = 2

/**
 * Safe zones for 9:16 social video: the top and bottom bands and the right column where Reels,
 * Shorts and TikTok draw their own buttons and captions. Keep faces and text inside the box.
 */
@Composable
fun SafeZoneGuides(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize().semantics { contentDescription = "Social video safe zone" }) {
        val shade = Color.Black.copy(alpha = 0.28f)
        val top = size.height * SAFE_TOP
        val bottom = size.height * (1f - SAFE_BOTTOM)
        val right = size.width * (1f - SAFE_RIGHT)
        drawRect(shade, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width, top))
        drawRect(shade, topLeft = Offset(0f, bottom), size = androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
        drawRect(shade, topLeft = Offset(right, top), size = androidx.compose.ui.geometry.Size(size.width - right, bottom - top))
        drawRect(
            Color.White.copy(alpha = 0.6f),
            topLeft = Offset(size.width * SAFE_LEFT, top),
            size = androidx.compose.ui.geometry.Size(right - size.width * SAFE_LEFT, bottom - top),
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))),
        )
    }
}

private const val SAFE_TOP: Float = 0.14f
private const val SAFE_BOTTOM: Float = 0.20f
private const val SAFE_RIGHT: Float = 0.14f
private const val SAFE_LEFT: Float = 0.05f

/** One line of what the camera is really doing: lens, ISO, shutter, aperture, and any limit hit. */
@Composable
fun StatusLine(text: String, limit: String?, modifier: Modifier = Modifier) {
    Text(
        text + (limit?.let { "  ·  $it" } ?: ""),
        color = if (limit != null) CamColors.Accent else Color.White,
        fontSize = 11.sp,
        // Two lines at large font sizes instead of cutting the limit off.
        maxLines = 2,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = modifier
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(CamColors.Scrim)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        // No live region: the line follows live ISO and shutter many times a second, and TalkBack
        // re-announced every change. It is read when focused.
    )
}

/** A chip that does something while held (e.g. show the image without the look) and undoes it on release. */
@Composable
fun HoldChip(label: String, onHold: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(onHold)
    Text(
        label,
        color = Color.White,
        fontSize = 12.sp,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CamColors.Scrim)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    current(true)
                    waitForUpOrCancellation()
                    current(false)
                }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = "$label. Touch and hold" },
    )
}

/**
 * Hold-to-compare for the camera: hold "Normal camera" to see the phone's own camera (no look,
 * filter, retouch, exposure or white balance change), hold "Preset only" to see the preset
 * without your changes; let go for the photo as it will be taken. While one is held, a label
 * says which view is showing, so it's always clear what is applied.
 */
@Composable
fun CompareChips(
    current: com.presetcam.domain.CameraCompare,
    presetAvailable: Boolean,
    onCompare: (com.presetcam.domain.CameraCompare) -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.Row(
        modifier,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (current == com.presetcam.domain.CameraCompare.NONE) "Hold to compare" else "Showing: ${current.label}",
            color = if (current == com.presetcam.domain.CameraCompare.NONE) Color.White.copy(alpha = 0.7f) else Color.White,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (current == com.presetcam.domain.CameraCompare.NONE) Color.Transparent else CamColors.Scrim)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
        HoldChip(com.presetcam.domain.CameraCompare.NORMAL.label, onHold = { on ->
            onCompare(if (on) com.presetcam.domain.CameraCompare.NORMAL else com.presetcam.domain.CameraCompare.NONE)
        })
        if (presetAvailable) {
            HoldChip(com.presetcam.domain.CameraCompare.PRESET.label, onHold = { on ->
                onCompare(if (on) com.presetcam.domain.CameraCompare.PRESET else com.presetcam.domain.CameraCompare.NONE)
            })
        }
    }
}

/**
 * A second shutter the user can drag anywhere over the viewfinder, for one-handed shooting.
 * Its position is kept for the life of the screen.
 */
@Composable
fun FloatingShutter(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    var offsetX by remember { mutableFloatStateOf(Float.NaN) }
    var offsetY by remember { mutableFloatStateOf(Float.NaN) }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        val sizePx = with(density) { FLOATING_SIZE.toPx() }
        val maxX = constraints.maxWidth - sizePx
        val maxY = constraints.maxHeight - sizePx
        if (offsetX.isNaN()) {
            offsetX = maxX - with(density) { 24.dp.toPx() }
            offsetY = maxY * 0.6f
        }
        Box(
            Modifier
                .absoluteOffset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        offsetX = (offsetX + drag.x).coerceIn(0f, maxX)
                        offsetY = (offsetY + drag.y).coerceIn(0f, maxY)
                    }
                },
        ) {
            ShutterButton(isVideo = false, isRecording = false, enabled = enabled, busy = false, onClick = onClick, size = FLOATING_SIZE)
        }
    }
}

private val FLOATING_SIZE = 56.dp

/** The vendor extension's quick preview of the photo it is still processing, with its progress. */
@Composable
fun PostviewBadge(bitmap: Bitmap?, progress: Int?, modifier: Modifier = Modifier) {
    if (bitmap == null && progress == null) return
    Box(
        modifier
            .size(88.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CamColors.Scrim)
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .semantics { contentDescription = "Processing photo" + (progress?.let { ", $it percent" } ?: "") },
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (progress != null) {
            Text("$progress%", color = Color.White, fontSize = 14.sp, modifier = Modifier.background(CamColors.Scrim).padding(4.dp))
        }
    }
}
