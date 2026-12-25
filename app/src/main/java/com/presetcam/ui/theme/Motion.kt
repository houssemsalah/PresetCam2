package com.presetcam.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * One motion system for the whole app: three durations, two easings and a spring, instead of
 * durations picked per call site. Every helper honours the phone's "Remove animations" setting
 * (animator duration scale 0): the change then happens at once instead of animating.
 *
 * Every animation in the app goes through these (MotionTokensTest checks the sources).
 */
object Motion {
    /** Small state changes: a chip lighting up, a switch, a value label appearing. */
    const val SHORT_MS = 150

    /** Most transitions: a panel or sheet changing content, a slider row opening. */
    const val MEDIUM_MS = 250

    /** Large movements: a sheet sliding up, a screen-to-screen transition. */
    const val LONG_MS = 400

    /** Things that move within the screen and stay on it. */
    val Standard: Easing = FastOutSlowInEasing

    /** Things that arrive (enter the screen): quick start, long gentle settle. */
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Things that leave the screen: gentle start, quick finish. */
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Damping and stiffness of the one spring used for chips, sheets and thumbnails. */
    const val SPRING_DAMPING = 0.85f
    const val SPRING_STIFFNESS = 380f

    /** Values that follow a sensor (a level or a sweep guide): short enough to read as live. */
    const val FOLLOW_MS = 90

    /** The tracking box's glide from one tracker step to the next (steps come about every 33 ms). */
    const val TRACK_GLIDE_MS = 40

    /** A control dragged by the finger: stiff, so it stays under the finger with no visible lag. */
    const val FINGER_STIFFNESS = 2200f

    /** Zoom following a finger slide: critically damped, no wobble, keeps its speed on a new target. */
    const val FINGER_ZOOM_STIFFNESS = 700f

    /** How long the focus square stays before it fades. */
    const val FOCUS_HOLD_MS = 1400

    /** The shutter blink: about as long as the stock camera's. */
    const val BLINK_MS = 260

    /** The focus square shrinking onto the tapped point. */
    const val FOCUS_IN_MS = 220

    /** The focus square fading out after it has held. */
    const val FOCUS_OUT_MS = 600

    /** The preset ring settling under the shutter: quick, with a trace of overshoot, like a detent. */
    const val RING_DAMPING = 0.875f
    const val RING_STIFFNESS = 225f

    /** The light around the photo following a new scene: slow enough to be felt, not watched. */
    const val AMBIENT_MS = 900

    /** A photo flying from the viewfinder into the gallery button. */
    const val FLIGHT_MS = 420

    /** How long the focus ring's light slider waits for a finger before it fades. */
    const val LIGHT_HOLD_MS = 3_000

    /** True when the system's animator duration scale turns animations off. */
    fun animationsOff(animatorScale: Float): Boolean = animatorScale <= 0f

    /** The system's animator duration scale (1 by default; 0 with "Remove animations"). */
    fun animatorScale(context: Context): Float =
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
            .getOrDefault(1f)
}

/** Whether the user asked the phone to remove animations; read once per composition entry. */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { Motion.animationsOff(Motion.animatorScale(context)) }
}

/** A tween on the shared scale, or an immediate change when animations are off. */
@Composable
fun <T> motionTween(
    durationMillis: Int = Motion.MEDIUM_MS,
    easing: Easing = Motion.Standard,
    delayMillis: Int = 0,
): FiniteAnimationSpec<T> = motionTween(rememberReduceMotion(), durationMillis, easing, delayMillis)

/**
 * The same tween for code outside composition (an Animatable driven from a LaunchedEffect), with
 * [reduceMotion] read beforehand. With animations off it changes at once, after the same delay, so
 * something meant to stay on screen for a while still does.
 */
fun <T> motionTween(
    reduceMotion: Boolean,
    durationMillis: Int = Motion.MEDIUM_MS,
    easing: Easing = Motion.Standard,
    delayMillis: Int = 0,
): FiniteAnimationSpec<T> =
    if (reduceMotion) snap(delayMillis) else tween(durationMillis = durationMillis, delayMillis = delayMillis, easing = easing)

/** A spring that keeps a dragged control under the finger, or an immediate change when animations are off. */
@Composable
fun <T> fingerSpring(stiffness: Float = Motion.FINGER_STIFFNESS): FiniteAnimationSpec<T> =
    fingerSpring(rememberReduceMotion(), stiffness)

/** [fingerSpring] for code outside composition, with [reduceMotion] read beforehand. */
fun <T> fingerSpring(reduceMotion: Boolean, stiffness: Float = Motion.FINGER_STIFFNESS): FiniteAnimationSpec<T> =
    if (reduceMotion) snap() else spring(dampingRatio = 1f, stiffness = stiffness)

/** The preset ring's spring for code outside composition, or an immediate change when animations are off. */
fun <T> ringSpring(reduceMotion: Boolean): FiniteAnimationSpec<T> =
    if (reduceMotion) snap() else spring(dampingRatio = Motion.RING_DAMPING, stiffness = Motion.RING_STIFFNESS)

/** The shared spring, or an immediate change when animations are off. */
@Composable
fun <T> motionSpring(): FiniteAnimationSpec<T> =
    if (rememberReduceMotion()) snap() else spring(dampingRatio = Motion.SPRING_DAMPING, stiffness = Motion.SPRING_STIFFNESS)
