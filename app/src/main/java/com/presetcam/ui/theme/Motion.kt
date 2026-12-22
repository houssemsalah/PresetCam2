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
 * Call sites still using their own tween()/spring() move over to these as their screens are
 * reworked; new code should use them from the start.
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
fun <T> motionTween(durationMillis: Int = Motion.MEDIUM_MS, easing: Easing = Motion.Standard): FiniteAnimationSpec<T> =
    if (rememberReduceMotion()) snap() else tween(durationMillis = durationMillis, easing = easing)

/** The shared spring, or an immediate change when animations are off. */
@Composable
fun <T> motionSpring(): FiniteAnimationSpec<T> =
    if (rememberReduceMotion()) snap() else spring(dampingRatio = Motion.SPRING_DAMPING, stiffness = Motion.SPRING_STIFFNESS)
