package com.presetcam.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Horizon lock for video, like the stock cameras' "Horizon lock" / "Action mode": the recording
 * stays level while the phone tilts up to [MAX_ROLL_RADIANS] either way.
 *
 * The GPU stage turns each frame back by the phone's roll and zooms in by a fixed [cropZoom], so
 * the turned frame always covers the picture (a fixed zoom does not "breathe" as the phone tilts).
 * Pure math, so it can be unit tested; the sensor and the GL code live in the camera layer.
 */
object HorizonLock {
    /** The largest tilt that is levelled: 25 degrees, past it the picture turns with the phone. */
    const val MAX_ROLL_RADIANS: Float = (25.0 * PI / 180.0).toFloat()

    /** Below this much sideways gravity (m/s^2) the phone points up or down and the roll is unknown. */
    const val MIN_SIDEWAYS_GRAVITY: Float = 3f

    /** Smoothing per sensor sample (about 50 a second): the level follows within a fraction of a second. */
    const val SMOOTHING: Float = 0.15f

    private const val HALF_PI = PI / 2.0

    /**
     * The phone's roll away from the nearest upright orientation, in radians, positive when it
     * leans clockwise as you look at the screen. [gx] and [gy] are the gravity sensor's values
     * (they point up, away from the ground) on the phone's own axes. Null when the phone lies
     * nearly flat, where the roll can't be read.
     */
    fun rollFromGravity(gx: Float, gy: Float): Float? {
        if (hypot(gx, gy) < MIN_SIDEWAYS_GRAVITY) return null
        // Upright portrait reads (0, g): an "up" angle of 90 degrees. Leaning clockwise by r turns
        // the world's up the other way on the phone's axes, to 90 + r degrees.
        val roll = atan2(gy.toDouble(), gx.toDouble()) - HALF_PI
        // Landscape either way, and upside down, are upright too: keep only the lean from them.
        val quarters = (roll / HALF_PI).roundToInt()
        return (roll - quarters * HALF_PI).toFloat()
    }

    /** The roll the picture is turned by: the lean, at most [MAX_ROLL_RADIANS] either way. */
    fun clampRoll(roll: Float): Float = roll.coerceIn(-MAX_ROLL_RADIANS, MAX_ROLL_RADIANS)

    /**
     * Exponential smoothing that also bridges the jump at 45 degrees (where the nearest upright
     * orientation changes): a sample far from the current level restarts it instead of sliding.
     */
    fun smooth(current: Float, sample: Float): Float =
        if (abs(sample - current) > MAX_ROLL_RADIANS) sample else current + (sample - current) * SMOOTHING

    /**
     * How far the picture is zoomed in so that a frame turned by up to [maxRoll] still covers a
     * [width] x [height] picture: cos + sin x the longer side over the shorter.
     */
    fun cropZoom(width: Int, height: Int, maxRoll: Float = MAX_ROLL_RADIANS): Float {
        val ratio = if (width <= 0 || height <= 0) 1f else max(width.toFloat() / height, height.toFloat() / width)
        val angle = abs(maxRoll)
        return cos(angle) + sin(angle) * ratio
    }

    /**
     * The 4x4 matrix (column-major, as OpenGL takes it) applied to the output's texture
     * coordinates (0..1 on both axes) before the camera's own transform: it turns where each
     * output pixel samples from by [roll] about the centre, in square pixels for a [width] x
     * [height] output, and zooms in by [cropZoom]. Turning the sample points one way turns the
     * picture the other way, which undoes the phone's lean. Writes into [out] and returns it.
     */
    fun levelMatrix(roll: Float, width: Int, height: Int, out: FloatArray = FloatArray(MATRIX_SIZE)): FloatArray {
        require(out.size >= MATRIX_SIZE) { "A 4x4 matrix needs $MATRIX_SIZE values" }
        val aspect = if (width <= 0 || height <= 0) 1f else width.toFloat() / height
        val angle = clampRoll(roll)
        val c = cos(angle)
        val s = sin(angle)
        val k = cropZoom(width, height)
        // In output pixels the turn is [c -s; s c]; back in 0..1 coordinates that is
        // [c, -s/aspect; s*aspect, c], then shrunk by the zoom.
        val a00 = c / k
        val a01 = -s / aspect / k
        val a10 = s * aspect / k
        val a11 = c / k
        // Turn about the centre (0.5, 0.5).
        val b0 = 0.5f - (a00 * 0.5f + a01 * 0.5f)
        val b1 = 0.5f - (a10 * 0.5f + a11 * 0.5f)
        out.fill(0f, 0, MATRIX_SIZE)
        out[0] = a00
        out[1] = a10
        out[4] = a01
        out[5] = a11
        out[10] = 1f
        out[12] = b0
        out[13] = b1
        out[15] = 1f
        return out
    }

    /** Where [levelMatrix] sends the output point ([x], [y]): handy for tests and the crop guide. */
    fun apply(matrix: FloatArray, x: Float, y: Float): Pair<Float, Float> =
        (matrix[0] * x + matrix[4] * y + matrix[12]) to (matrix[1] * x + matrix[5] * y + matrix[13])

    const val MATRIX_SIZE: Int = 16
}
