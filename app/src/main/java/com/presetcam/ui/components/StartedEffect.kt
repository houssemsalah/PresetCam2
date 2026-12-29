package com.presetcam.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CoroutineScope

/**
 * A [LaunchedEffect] that runs [block] only while the screen is started: it is cancelled the moment
 * the screen stops (another screen on top, the app in the background) and starts again from the
 * top when the screen is back.
 *
 * The camera screen's timers (histogram, Smart Auto, tracking, the looks strip...) kept asking for
 * viewfinder copies after the screen stopped, and the window could not stop until they were done
 * (supervisor L10, Dec 29). Every timer that samples the viewfinder runs in one of these.
 */
@Composable
fun StartedEffect(vararg keys: Any?, block: suspend CoroutineScope.() -> Unit) {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, *keys) { owner.repeatOnLifecycle(Lifecycle.State.STARTED, block) }
}
