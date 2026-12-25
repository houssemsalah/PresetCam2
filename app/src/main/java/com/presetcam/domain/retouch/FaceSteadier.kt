package com.presetcam.domain.retouch

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max

/**
 * Keeps live face points steady (R 1.23.25). The viewfinder finds the eyes and mouth on a small
 * frame 20 to 30 times a second, and each answer is a pixel or two off, about 2% of the eye
 * distance. The old tracker measured the face's speed from the last two raw answers and carried
 * the points up to 160 ms ahead along it, which multiplied that noise five times: on his S25 the
 * Under-eye area wobbled on a still face.
 *
 * This is a 1€ filter (Casiez, Roussel and Vogel, CHI 2012) over the six coordinates, with the
 * speed shared by the whole face and measured in eye distances per second, so a close selfie and a
 * small face behave the same. Still, it smooths hard (about 1 Hz); moving, its cutoff rises with the
 * speed, so the points keep up. The speed it reports is itself smoothed, and below
 * [PREDICT_FROM] eye distances per second it reports none, so a still face is never pushed around.
 */
class FaceSteadier(
    private val minCutoffHz: Float = MIN_CUTOFF_HZ,
    private val beta: Float = BETA,
    private val speedCutoffHz: Float = SPEED_CUTOFF_HZ,
) {
    private var value: FloatArray? = null
    private var lastRaw: FloatArray? = null
    private val rate = FloatArray(COORDS)
    private var lastMs: Long = 0L

    /** The face's speed in eye distances per second, smoothed. */
    var speed: Float = 0f
        private set

    fun reset() {
        value = null
        lastRaw = null
        rate.fill(0f)
        speed = 0f
    }

    /**
     * Takes one detection: [points] is eyeL.x, eyeL.y, eyeR.x, eyeR.y, mouth.x, mouth.y, read at
     * [atMs]. Returns the steadied points in the same order.
     */
    fun update(points: FloatArray, atMs: Long): FloatArray {
        require(points.size == COORDS)
        val last = value
        if (last == null || atMs <= lastMs) {
            if (last == null) {
                value = points.copyOf()
                lastRaw = points.copyOf()
                rate.fill(0f)
                speed = 0f
            }
            lastMs = max(lastMs, atMs)
            return (value ?: points).copyOf()
        }
        val dt = ((atMs - lastMs) / 1000f).coerceIn(MIN_DT_S, MAX_DT_S)
        lastMs = atMs
        val eyeD = max(hypot(points[2] - points[0], points[3] - points[1]), 1e-4f)
        // The speed from one raw answer to the next (not to the smoothed point, which lags and
        // would make a steady movement look faster than it is).
        val prevRaw = lastRaw ?: last
        val aRate = alpha(speedCutoffHz, dt)
        for (i in 0 until COORDS) {
            val raw = (points[i] - prevRaw[i]) / dt
            rate[i] += aRate * (raw - rate[i])
        }
        lastRaw = points.copyOf()
        var fastest = 0f
        for (p in 0 until COORDS / 2) fastest = max(fastest, hypot(rate[2 * p], rate[2 * p + 1]))
        speed = fastest / eyeD
        // Detection noise alone reads as up to about half an eye distance a second; only speed
        // beyond that opens the filter, so a still face stays smoothed hard.
        val a = alpha(minCutoffHz + beta * max(0f, speed - NOISE_SPEED), dt)
        val out = FloatArray(COORDS) { i -> last[i] + a * (points[i] - last[i]) }
        value = out
        return out.copyOf()
    }

    /**
     * How far each coordinate moves per millisecond, for carrying the points forward to the frame
     * being drawn; zero while the face is still or nearly so.
     */
    fun velocityPerMs(): FloatArray {
        val gate = smoothstep(PREDICT_FROM, PREDICT_FULL, speed)
        return FloatArray(COORDS) { i -> rate[i] / 1000f * gate }
    }

    private fun alpha(cutoffHz: Float, dt: Float): Float {
        val tau = 1f / (2f * PI.toFloat() * cutoffHz)
        return 1f / (1f + tau / dt)
    }

    private fun smoothstep(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    companion object {
        const val COORDS = 6
        /** Cutoff for a still face: noise of a pixel or two is averaged over about a third of a second. */
        const val MIN_CUTOFF_HZ = 1.0f
        /** Added cutoff per eye distance per second of movement. */
        const val BETA = 2.5f
        const val SPEED_CUTOFF_HZ = 1.0f
        /** Speed (eye distances per second) that detection noise alone shows on a still face. */
        const val NOISE_SPEED = 0.6f
        /** Below this speed (eye distances per second) the points are not carried forward at all. */
        const val PREDICT_FROM = 0.8f
        const val PREDICT_FULL = 1.8f
        private const val MIN_DT_S = 0.005f
        private const val MAX_DT_S = 0.5f
    }
}
