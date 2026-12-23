package com.presetcam.domain.gesture

/**
 * R-047: a pinch ticks once as it passes a lens stop (0.6, 1, 3, 5x), the way the stock camera
 * marks each lens under the fingers. Null when no stop lies between [previous] and [next].
 */
object ZoomTick {
    fun crossed(previous: Float, next: Float, stops: List<Float>): Float? = when {
        next > previous -> stops.firstOrNull { previous < it && next >= it }
        next < previous -> stops.lastOrNull { previous > it && next <= it }
        else -> null
    }
}
