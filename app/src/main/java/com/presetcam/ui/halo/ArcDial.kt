package com.presetcam.ui.halo

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.rememberReduceMotion
import com.presetcam.ui.theme.ringSpring
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The shape of a dial: a circle's upper arc with a mark for the values around the one in use. */
internal data class DialShape(
    val radius: Dp,
    /** Degrees shown each side of the top. */
    val span: Float,
    val degreesPerStop: Float,
    /** Stops from one mark to the next; under 1 draws marks between the stops. */
    val stopsPerTick: Float = 1f,
) {
    companion object {
        /** Around the shutter; [stops] decides how far apart the values sit. */
        fun aroundShutter(stops: Int): DialShape = when {
            stops <= 15 -> DialShape(200.dp, 64f, 8f, 0.5f)
            stops <= 60 -> DialShape(200.dp, 64f, 5f)
            else -> DialShape(200.dp, 64f, 2.5f, 2f)
        }

        /** The editor's wide, flat dial. */
        val EDITOR = DialShape(286.dp, 40f, 0.72f, 3f)
    }
}

/** Where a dial stands. It follows the finger freely and comes to rest on a stop. */
@Stable
internal class DialState(private val scope: CoroutineScope, private val calm: Boolean, start: Int) {
    private val position = Animatable(start.toFloat())
    var dragging by mutableStateOf(false)
        private set
    private var told = start
    private var at = start.toFloat()

    val value: Float get() = position.value

    fun begin() {
        dragging = true
        at = position.value
        told = at.roundToInt()
    }

    /** Moves by [stops]; returns the new stop when one was passed. */
    fun dragBy(stops: Float, count: Int): Int? {
        at = (at + stops).coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
        val target = at
        scope.launch { position.snapTo(target) }
        val stop = target.roundToInt()
        if (stop == told) return null
        told = stop
        return stop
    }

    /** The finger lifted: [flingStops] is how far its speed would carry the dial. */
    fun release(flingStops: Float, count: Int): Int {
        dragging = false
        val stop = (at + flingStops).roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))
        scope.launch { position.animateTo(stop.toFloat(), ringSpring(calm)) }
        return stop
    }

    suspend fun follow(index: Int, jump: Boolean) {
        if (dragging) return
        if (jump) position.snapTo(index.toFloat()) else position.animateTo(index.toFloat(), ringSpring(calm))
    }
}

/** @param key a new key (another setting on the same dial) puts the dial in place without a turn. */
@Composable
internal fun rememberDialState(index: Int, key: Any?): DialState {
    val scope = rememberCoroutineScope()
    val calm = rememberReduceMotion()
    val state = remember(scope, calm) { DialState(scope, calm, index) }
    val lastKey = remember(state) { arrayOf(key) }
    LaunchedEffect(state, index, key) {
        val jump = lastKey[0] != key
        lastKey[0] = key
        state.follow(index, jump)
    }
    return state
}

/** Turns [state] with a sideways drag, one stop per mark, and speaks it as an adjustable value. */
@Composable
internal fun Modifier.dialDrag(
    state: DialState,
    shape: DialShape,
    count: Int,
    label: String,
    value: String,
    enabled: Boolean,
    onStop: (Int) -> Unit,
    onStart: () -> Unit = {},
    onEnd: () -> Unit = {},
): Modifier {
    val stop by rememberUpdatedState(onStop)
    val started by rememberUpdatedState(onStart)
    val ended by rememberUpdatedState(onEnd)
    val stops by rememberUpdatedState(count)
    val pxPerStop = with(LocalDensity.current) { shape.radius.toPx() } * shape.degreesPerStop * RADIANS
    return this
        .draggable(
            state = rememberDraggableState { dx -> state.dragBy(-dx / pxPerStop, stops)?.let(stop) },
            orientation = Orientation.Horizontal,
            enabled = enabled && count > 1,
            onDragStarted = { started(); state.begin() },
            onDragStopped = { velocity ->
                val fling = -velocity / pxPerStop * FLING_SECONDS
                stop(state.release(fling, stops))
                ended()
            },
        )
        .semantics {
            contentDescription = label
            stateDescription = value
            if (count > 1) {
                val last = (count - 1).toFloat()
                progressBarRangeInfo = ProgressBarRangeInfo(state.value.coerceIn(0f, last), 0f..last, (count - 2).coerceAtLeast(0))
                setProgress { target ->
                    if (enabled) {
                        started()
                        stop(target.roundToInt().coerceIn(0, count - 1))
                        ended()
                    }
                    enabled
                }
            }
        }
}

/** The dial's marks. The arc's top touches the top of this drawing, less the room for the value arc. */
@Composable
internal fun ArcDial(state: DialState, shape: DialShape, count: Int, origin: Int, modifier: Modifier = Modifier, enabled: Boolean = true, accent: Color = LocalAccent.current) {
    Canvas(modifier) {
        val radius = shape.radius.toPx()
        val centre = Offset(size.width / 2f, radius + VALUE_ROOM.toPx())
        val at = state.value
        val fade = if (enabled) 1f else 0.4f
        val reach = shape.span / shape.degreesPerStop
        var tick = kotlin.math.ceil((at - reach).coerceAtLeast(0f) / shape.stopsPerTick).toInt()
        while (tick * shape.stopsPerTick <= min(at + reach, count - 1f)) {
            val degrees = (tick * shape.stopsPerTick - at) * shape.degreesPerStop
            val major = tick % MAJOR == 0
            val edge = 1f - abs(degrees) / shape.span * 0.75f
            mark(
                centre, degrees, radius, radius - (if (major) 18.dp else 10.dp).toPx(),
                Color.White.copy(alpha = (if (major) 0.95f else 0.5f) * edge * fade), (if (major) 2.dp else 1.5.dp).toPx(),
            )
            tick++
        }
        val from = ((origin - at) * shape.degreesPerStop).coerceIn(-LIT_SPAN, LIT_SPAN)
        if (abs(from) > 0.5f) {
            val outer = radius + 8.dp.toPx()
            drawArc(
                accent.copy(alpha = fade),
                startAngle = TOP + min(from, 0f),
                sweepAngle = abs(from),
                useCenter = false,
                topLeft = Offset(centre.x - outer, centre.y - outer),
                size = Size(outer * 2, outer * 2),
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        mark(centre, 0f, radius + 10.dp.toPx(), radius - 26.dp.toPx(), accent.copy(alpha = fade), 4.dp.toPx())
    }
}

private fun DrawScope.mark(centre: Offset, degrees: Float, from: Float, to: Float, color: Color, width: Float) {
    val angle = degrees * RADIANS
    val x = sin(angle)
    val y = -cos(angle)
    drawLine(color, Offset(centre.x + from * x, centre.y + from * y), Offset(centre.x + to * x, centre.y + to * y), width, StrokeCap.Round)
}

private const val RADIANS = (PI / 180).toFloat()
private const val TOP = -90f
private const val MAJOR = 5
private const val FLING_SECONDS = 0.12f
private val VALUE_ROOM = 14.dp

/** The lit part stops here, short of what stands beside the shutter. */
private const val LIT_SPAN = 48f
