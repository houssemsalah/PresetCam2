package com.presetcam.ui.halo

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sign

/** Where one preset of the ring sits: offsets from the shutter's centre and size in dp, and opacity. */
internal data class OrbPlace(val x: Float, val y: Float, val size: Float, val alpha: Float)

/**
 * The geometry and the feel of the preset ring around the shutter, free of any UI so it can be
 * tested. A position is a number of steps along the ring; it grows without limit while the ring
 * wraps, so turning past the last preset arrives at the first without a jump.
 */
internal object HaloMath {
    /** Finger travel that turns the ring by one preset. */
    const val STEP_DP = 92f

    /** Presets further than this many steps from the shutter are out of sight. */
    const val REACH = 3.5f

    /** A drag at least this long always moves on by one preset, however slow it was. */
    const val MIN_DRAG_DP = 30f

    /** One turn never travels further than this many presets. */
    const val MAX_TURN = 4

    private const val FLING_SECONDS = 0.16f
    private const val MAX_VELOCITY = 14f

    /** Under the shutter the preset is shown by the shutter itself, so its picture fades out. */
    private const val CENTRE_FADE = 2.4f

    private val DISTANCE = floatArrayOf(0f, 1f, 2f, 3f, 3.5f)
    private val X = floatArrayOf(0f, 92f, 150f, 194f, 226f)
    private val Y = floatArrayOf(0f, 6f, 19f, 36f, 48f)
    private val SIZE = floatArrayOf(76f, 58f, 46f, 36f, 26f)
    private val ALPHA = floatArrayOf(1f, 1f, 0.88f, 0.6f, 0f)

    /** The place [distance] steps from the shutter (negative: to its left). */
    fun place(distance: Float): OrbPlace {
        val d = abs(distance)
        val alpha = if (d >= REACH) 0f else minOf(sample(ALPHA, d), (d * CENTRE_FADE).coerceIn(0f, 1f))
        return OrbPlace(sample(X, d) * sign(distance), sample(Y, d), sample(SIZE, d), alpha)
    }

    /** Steps from [position] to preset [index] by the shorter way round a ring of [count]. */
    fun distance(index: Int, position: Float, count: Int): Float {
        if (count <= 0) return 0f
        val raw = (index - position).mod(count.toFloat())
        return if (raw > count / 2f) raw - count else raw
    }

    /** The preset under the shutter at [position], or -1 for an empty ring. */
    fun indexAt(position: Float, count: Int): Int = if (count <= 0) -1 else position.roundToInt().mod(count)

    /** How far [position] is from resting on a preset: 0 at rest, up to half a step either way. */
    fun offCentre(position: Float): Float = position - floor(position + 0.5f)

    /** The position nearest to [position] at which preset [index] is under the shutter. */
    fun nearest(index: Int, position: Float, count: Int): Float =
        position.roundToInt() + distance(index, position.roundToInt().toFloat(), count)

    /**
     * Where the ring comes to rest when the finger lifts: the drag carried on for a moment at the
     * finger's speed. [velocity] is in steps per second, [draggedDp] the finger's total travel.
     */
    fun settle(start: Float, position: Float, velocity: Float, draggedDp: Float): Float {
        val from = start.roundToInt()
        var target = (position + velocity * FLING_SECONDS).roundToInt()
        if (target == from && abs(draggedDp) > MIN_DRAG_DP) target = from - sign(draggedDp).toInt()
        return target.coerceIn(from - MAX_TURN, from + MAX_TURN).toFloat()
    }

    /** The speed handed to the settling spring, so a hard fling does not overshoot by presets. */
    fun springVelocity(velocity: Float): Float = velocity.coerceIn(-MAX_VELOCITY, MAX_VELOCITY)

    private fun sample(table: FloatArray, distance: Float): Float {
        for (i in 1 until DISTANCE.size) {
            if (distance <= DISTANCE[i]) {
                val t = (distance - DISTANCE[i - 1]) / (DISTANCE[i] - DISTANCE[i - 1])
                return table[i - 1] + (table[i] - table[i - 1]) * t
            }
        }
        return table.last()
    }
}

/** The light slider that appears beside the focus ring after a tap. */
internal object LightSlide {
    /**
     * Finger travel for one full stop. It matches the sun's own travel on the slider beside the
     * focus ring, so the sun stays under the finger (R 1.23.12): at 110 dp the finger ran four
     * times further than the sun moved, and the slider felt slow and heavy.
     */
    const val DP_PER_EV = 46f
    const val MAX_EV_THIRDS = 6
    private const val THIRDS = 3

    /** Exposure compensation (in thirds of a stop) after sliding [upDp] from [startThirds]. */
    fun thirds(startThirds: Int, upDp: Float): Int =
        (startThirds + upDp / DP_PER_EV * THIRDS).roundToInt()
            .coerceIn(minOf(-MAX_EV_THIRDS, startThirds), maxOf(MAX_EV_THIRDS, startThirds))

    /** "+0.7" or "−1.0"; "0.0" for none. */
    fun label(thirds: Int): String {
        val tenths = (abs(thirds) * 10f / THIRDS).roundToInt()
        val sign = if (thirds > 0) "+" else if (thirds < 0) "\u2212" else ""
        return "$sign${tenths / 10}.${tenths % 10}"
    }
}
