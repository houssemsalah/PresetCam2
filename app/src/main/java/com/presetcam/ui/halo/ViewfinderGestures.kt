package com.presetcam.ui.halo

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** What the finger can do on the live photo. Each is optional to handle; the screen decides by its state. */
internal interface ViewfinderActions {
    /** The focus ring was just placed: a vertical drag moves the light instead of opening presets. */
    val lightReady: Boolean

    fun tap(at: Offset)

    /** Held still: true while held, false when the finger lifts. */
    fun hold(on: Boolean)
    fun pinch(factor: Float)

    /** Two fingers went down (true) or the last one lifted (false). */
    fun pinching(on: Boolean)
    fun turnStart()
    fun turn(dx: Float)
    fun turnEnd(velocity: Float)
    fun lightStart()

    /** Total travel since the drag began, up positive, in px. */
    fun light(upPx: Float)
    fun swipeUp()
}

/**
 * One finger: tap, hold still, sideways to turn the presets, up for all presets (or the light, just
 * after a tap). Two fingers: zoom. The first clear direction decides, and it never changes mid-drag.
 */
@Composable
internal fun Modifier.viewfinderGestures(actions: ViewfinderActions): Modifier {
    val current by rememberUpdatedState(actions)
    return pointerInput(Unit) {
        val slop = SLOP.toPx()
        val swipe = SWIPE.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val speed = VelocityTracker()
            var kind = Drag.UNDECIDED
            var travel = Offset.Zero
            try {
                while (true) {
                    val event = nextOrHeld(waiting = kind == Drag.UNDECIDED, since = down.uptimeMillis)
                    if (event == null) {
                        kind = Drag.HELD
                        current.hold(true)
                        continue
                    }
                    if (event.changes.none { it.pressed }) break
                    if (event.changes.count { it.pressed } >= 2) {
                        if (kind == Drag.TURN) current.turnEnd(0f)
                        if (kind == Drag.HELD) current.hold(false)
                        if (kind != Drag.PINCH) current.pinching(true)
                        kind = Drag.PINCH
                        event.calculateZoom().let { if (it != 1f) current.pinch(it) }
                        event.changes.forEach { it.consume() }
                        continue
                    }
                    val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                    speed.addPointerInputChange(change)
                    val step = change.positionChange()
                    travel += step
                    if (kind == Drag.UNDECIDED && travel.getDistance() > slop) {
                        kind = when {
                            abs(travel.x) > abs(travel.y) -> Drag.TURN
                            current.lightReady -> Drag.LIGHT
                            else -> Drag.VERTICAL
                        }
                        if (kind == Drag.TURN) current.turnStart()
                        if (kind == Drag.LIGHT) current.lightStart()
                    }
                    when (kind) {
                        Drag.TURN -> current.turn(step.x)
                        Drag.LIGHT -> current.light(-travel.y)
                        else -> Unit
                    }
                }
                when (kind) {
                    Drag.UNDECIDED -> current.tap(down.position)
                    Drag.VERTICAL -> if (travel.y < -swipe) current.swipeUp()
                    else -> Unit
                }
            } finally {
                // Also when the gesture is cancelled (a dialog, a call), so nothing stays stuck on.
                if (kind == Drag.TURN) current.turnEnd(speed.calculateVelocity().x)
                if (kind == Drag.HELD) current.hold(false)
                if (kind == Drag.PINCH) current.pinching(false)
            }
        }
    }
}

private enum class Drag { UNDECIDED, HELD, TURN, LIGHT, VERTICAL, PINCH }

/** The next event, or null when the finger rested long enough to count as held. */
private suspend fun AwaitPointerEventScope.nextOrHeld(waiting: Boolean, since: Long): PointerEvent? {
    if (!waiting) return awaitPointerEvent()
    val left = HOLD_MS - (android.os.SystemClock.uptimeMillis() - since)
    if (left <= 0) return null
    return withTimeoutOrNull(left) { awaitPointerEvent() }
}

private const val HOLD_MS = 340L
private val SLOP = 10.dp
private val SWIPE = 48.dp

/** [ViewfinderActions] with handlers the camera screen fills in, so one object lives across recompositions. */
internal class PhotoActions : ViewfinderActions {
    override var lightReady: Boolean = false
    var onTap: (Offset) -> Unit = {}
    var onHold: (Boolean) -> Unit = {}
    var onPinch: (Float) -> Unit = {}
    var onPinching: (Boolean) -> Unit = {}
    var onTurnStart: () -> Unit = {}
    var onTurn: (Float) -> Unit = {}
    var onTurnEnd: (Float) -> Unit = {}
    var onLightStart: () -> Unit = {}
    var onLight: (Float) -> Unit = {}
    var onSwipeUp: () -> Unit = {}

    /** Sideways travel of the current drag, for a swipe that changes the mode. */
    var modeTravel: Float = 0f

    /** The light when the current slide began, in thirds of a stop. */
    var lightFrom: Int = 0

    override fun tap(at: Offset) = onTap(at)
    override fun hold(on: Boolean) = onHold(on)
    override fun pinch(factor: Float) = onPinch(factor)
    override fun pinching(on: Boolean) = onPinching(on)
    override fun turnStart() = onTurnStart()
    override fun turn(dx: Float) = onTurn(dx)
    override fun turnEnd(velocity: Float) = onTurnEnd(velocity)
    override fun lightStart() = onLightStart()
    override fun light(upPx: Float) = onLight(upPx)
    override fun swipeUp() = onSwipeUp()
}
