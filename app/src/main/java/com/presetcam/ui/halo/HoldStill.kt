package com.presetcam.ui.halo

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import kotlin.math.ceil
import kotlin.math.sqrt

/** Where a burst that gathers light stands: [frame] of [frames] is being taken. */
internal data class HoldProgress(val frame: Int, val frames: Int) {
    /** The share of the light already gathered. */
    val gathered: Float get() = (frame - 1f) / frames

    /** Whole seconds to go at the pace so far, or null before a first frame gave a pace. */
    fun secondsLeft(elapsedMs: Long): Int? {
        val done = frame - 1
        if (done < 1 || elapsedMs <= 0L) return null
        return ceil(elapsedMs / done.toDouble() * (frames - done) / MS_PER_SECOND).toInt().coerceAtLeast(1)
    }

    /** The line under "Hold still". */
    fun line(elapsedMs: Long): String = when (val seconds = secondsLeft(elapsedMs)) {
        null -> "Gathering light, $frames frames"
        1 -> "Gathering light, 1 second left"
        else -> "Gathering light, $seconds seconds left"
    }

    companion object {
        private const val MS_PER_SECOND = 1000.0
        private val FRAMES = Regex("""^Hold still (\d+)/(\d+)$""")

        /** A burst shorter than this is over before a page about it could be read. */
        const val LONG_BURST = 6

        /** Reads the camera's own progress text; null when no burst is being taken. */
        fun parse(text: String?): HoldProgress? {
            val (frame, frames) = text?.let(FRAMES::find)?.destructured ?: return null
            return HoldProgress(frame.toInt(), frames.toInt()).takeIf { it.frames > 0 && it.frame in 1..it.frames }
        }
    }
}

/**
 * Over the photo while light is gathered: how long to hold still, and a dot that strays from the
 * middle when the hand does.
 *
 * @param progress null when the phone's own night mode runs: it does not say how far it is.
 */
@Composable
internal fun HoldStill(progress: HoldProgress?, modifier: Modifier = Modifier) {
    val began by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val line = progress?.line(SystemClock.elapsedRealtime() - began) ?: "Gathering light"
    val sway = rememberSway()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.54f to Color.Transparent, 1f to CamColors.Ink.copy(alpha = 0.8f))))
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 70.dp).clearAndSetSemantics {
                contentDescription = "Hold still. Gathering light"
                liveRegion = LiveRegionMode.Assertive
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Steadiness(sway, Modifier.padding(bottom = 10.dp))
            Text("Hold still", style = HaloType.Display, color = Color.White)
            Text(line, style = HaloType.Body, color = Color.White, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Steadiness(sway: State<Offset>, modifier: Modifier) {
    val accent = LocalAccent.current
    Canvas(modifier.size(60.dp, 36.dp)) {
        val y = size.height / 2
        val dash = 18.dp.toPx()
        drawLine(Color.White, Offset(0f, y), Offset(dash, y), 2.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White, Offset(size.width - dash, y), Offset(size.width, y), 2.dp.toPx(), StrokeCap.Round)
        val reach = 12.dp.toPx()
        drawCircle(accent, 6.dp.toPx(), Offset(size.width / 2 + sway.value.x * reach, y + sway.value.y * reach))
    }
}

/** How far the phone has tilted since this began, -1..1 each way ([FULL_SWAY_DEGREES] is the edge). */
@Composable
private fun rememberSway(): State<Offset> {
    val context = LocalContext.current
    val sway = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (manager == null || sensor == null) return@DisposableEffect onDispose { }
        var start: FloatArray? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = unit(event.values)
                val from = start ?: now.also { start = it }
                val limit = Math.toRadians(FULL_SWAY_DEGREES).toFloat()
                val next = Offset(((now[0] - from[0]) / limit).coerceIn(-1f, 1f), ((now[2] - from[2]) / limit).coerceIn(-1f, 1f))
                sway.value = sway.value + (next - sway.value) * SMOOTHING
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { manager.unregisterListener(listener) }
    }
    return sway
}

private fun unit(v: FloatArray): FloatArray {
    val length = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(0.001f)
    return FloatArray(3) { v[it] / length }
}

private const val FULL_SWAY_DEGREES = 2.0
private const val SMOOTHING = 0.3f
