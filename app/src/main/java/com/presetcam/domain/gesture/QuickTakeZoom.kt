package com.presetcam.domain.gesture

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sign

/**
 * Zoom for an iPhone-style QuickTake: while the shutter is held for a video, sliding the finger up
 * zooms in and sliding it down zooms out.
 *
 * - Travel maps to zoom on a log scale, so each centimetre multiplies the zoom by the same factor
 *   and the zoom speed feels even from 1x to 10x.
 * - A dead zone keeps a resting or wobbling finger from zooming, and a sideways slide toward the
 *   lock never zooms by accident.
 * - The first stretch of travel eases in, so the zoom starts gently instead of jumping.
 * - Each lens stop (0.6x, 1x, 2x, 5x...) has a soft detent: the zoom rests exactly on the stop for
 *   a few millimetres of travel, then carries on with no jump. [stopReached] reports the moment the
 *   zoom lands on a stop or an end, for a haptic tick.
 *
 * Pure maths: the shutter feeds finger travel in pixels, the screen turns it into the camera zoom.
 */
class QuickTakeZoom(
    startZoom: Float,
    minZoom: Float,
    maxZoom: Float,
    /** Travel up, past the dead zone, that reaches the top of the range. */
    private val upRangePx: Float,
    /** Travel down, past the dead zone, that reaches the bottom of the range (the finger starts low, so less room). */
    private val downRangePx: Float,
    private val deadZonePx: Float,
    stops: List<Float> = emptyList(),
) {
    val start: Float
    val min: Float
    val max: Float
    private val stops: List<Float>

    init {
        require(upRangePx > 0f && downRangePx > 0f && deadZonePx >= 0f) { "Ranges must be positive" }
        val lo = minZoom.coerceAtLeast(MIN_ZOOM_FLOOR)
        // A 100x "space zoom" over one swipe is unusable in a hand-held video, so the slide stops at MAX_ZOOM.
        val hi = maxZoom.coerceAtMost(MAX_ZOOM).coerceAtLeast(lo)
        start = startZoom.coerceIn(lo, hi)
        min = lo
        max = hi
        this.stops = stops.filter { it > min && it < max }.distinct().sorted()
    }

    private val lnStart = ln(start)
    private val lnMin = ln(min)
    private val lnMax = ln(max)

    /** The zoom for a finger [travelUpPx] above (positive) or below (negative) where the hold started. */
    fun zoomFor(travelUpPx: Float): Float {
        val beyond = abs(travelUpPx) - deadZonePx
        if (beyond <= 0f || travelUpPx == 0f) return start
        val up = travelUpPx > 0f
        val fraction = ease((beyond / if (up) upRangePx else downRangePx).coerceIn(0f, 1f))
        if (fraction >= 1f) return if (up) max else min
        val target = if (up) lnStart + fraction * (lnMax - lnStart) else lnStart + fraction * (lnMin - lnStart)
        // Landing exactly on the stop (not on exp(ln(stop)), which rounds) lets stopReached match it.
        resting(target)?.let { return it }
        return exp(detent(target)).coerceIn(min, max)
    }

    /**
     * The stop (or end of the range) the zoom has just landed on, moving from [previous] to [next];
     * null when it landed on nothing new. Each landing ticks once, however long the finger rests there.
     */
    fun stopReached(previous: Float, next: Float): Float? {
        if (next == previous) return null
        if (next >= max && previous < max) return max
        if (next <= min && previous > min) return min
        return stops.firstOrNull { it == next && previous != it }
    }

    /** The stop whose flat middle [logZoom] is in, if any. */
    private fun resting(logZoom: Float): Float? =
        stops.firstOrNull { abs(ln(it) - logZoom) <= DETENT_LOG_WIDTH / 2f }

    /** Pulls a log-zoom near a stop onto it, staying continuous so leaving the detent never jumps. */
    private fun detent(logZoom: Float): Float {
        val nearest = stops.minByOrNull { abs(ln(it) - logZoom) } ?: return logZoom
        val stop = ln(nearest)
        val d = logZoom - stop
        val half = DETENT_LOG_WIDTH / 2f
        return when {
            abs(d) >= DETENT_LOG_WIDTH -> logZoom
            abs(d) <= half -> stop
            // Between half and the full width the zoom catches up twice as fast, ending where it would have been.
            else -> stop + sign(d) * (abs(d) - half) * 2f
        }
    }

    /**
     * Quadratic ease-in over the first [EASE_IN] of the travel, linear after it, scaled so 1 still
     * reaches 1. Continuous in value and in slope, so the zoom never lurches.
     */
    private fun ease(f: Float): Float {
        val raw = if (f < EASE_IN) f * f / (2f * EASE_IN) else f - EASE_IN / 2f
        return raw / (1f - EASE_IN / 2f)
    }

    companion object {
        /** The slide's ceiling: about where hand-held 1080p video still looks like a picture. */
        const val MAX_ZOOM = 30f

        private const val MIN_ZOOM_FLOOR = 0.1f

        /** Width of a lens stop's pull, in natural-log units (0.07 is about 7% of the zoom). */
        const val DETENT_LOG_WIDTH = 0.07f

        /** Share of the travel that eases in. */
        const val EASE_IN = 0.12f
    }
}

/**
 * The QuickTake lock: sliding right while holding pulls the record disc toward the lock, and the
 * video keeps going after the finger lifts once the disc reaches it.
 */
object QuickTakeLock {
    /** How far along the track the disc sits, 0 at the shutter and 1 on the lock. Sliding left does nothing. */
    fun progress(dxPx: Float, lockDistancePx: Float): Float =
        if (lockDistancePx <= 0f) 0f else (dxPx / lockDistancePx).coerceIn(0f, 1f)

    fun locks(dxPx: Float, lockDistancePx: Float): Boolean = lockDistancePx > 0f && dxPx >= lockDistancePx
}
