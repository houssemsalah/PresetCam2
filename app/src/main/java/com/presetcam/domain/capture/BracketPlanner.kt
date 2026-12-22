package com.presetcam.domain.capture

import com.presetcam.domain.ManualExposure
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** ISO × exposure time: the light an exposure gathers, up to a constant. */
val ManualExposure.product: Double get() = iso.toDouble() * shutterNanos

/** Stops brighter (positive) or darker (negative) than [other]. */
fun ManualExposure.stopsFrom(other: ManualExposure): Float = (ln(product / other.product) / ln(2.0)).toFloat()

/** A bracket frame: the exposure to set and how many stops it really is from the metered one. */
data class BracketFrame(val exposure: ManualExposure, val ev: Float)

/** What the sensor (and the user's limits) allow. */
data class ExposureLimits(
    val isoRange: IntRange,
    val exposureNanosRange: LongRange,
    /**
     * The slowest shutter a frame may get when it has to be brighter than the metered one (hand
     * shake). The metered shutter itself is always allowed.
     */
    val slowestNanos: Long,
) {
    init {
        require(!isoRange.isEmpty() && !exposureNanosRange.isEmpty()) { "Empty sensor ranges" }
    }
}

/**
 * Plans exposure brackets as manual exposures computed from the metered one, so the camera never
 * has to wait for auto exposure to settle between frames (the old way set exposure compensation
 * and waited for the camera to converge before each frame). Each frame changes the shutter first,
 * which keeps noise the same, then ISO when the shutter reaches the sensor's or the hand's limit.
 * The stops each frame really got are returned, so the merge weights them truthfully when a limit
 * cut a step short.
 */
object BracketPlanner {

    /** Handheld: a brighter frame's shutter stops at 1/20 s unless the metered one is already slower. */
    const val HANDHELD_SLOWEST_NANOS: Long = 50_000_000L

    /** On a tripod a brighter frame may run to a quarter second. */
    const val TRIPOD_SLOWEST_NANOS: Long = 250_000_000L

    /** AEB brackets, 1 stop apart, metered frame first (lowest shutter lag, the reference). */
    fun aebStops(frames: Int, step: Float = 1f): List<Float> {
        require(frames >= 1 && frames % 2 == 1) { "AEB takes an odd number of frames" }
        val out = mutableListOf(0f)
        for (n in 1..frames / 2) {
            out += -n * step
            out += n * step
        }
        return out
    }

    fun plan(metered: ManualExposure, stops: List<Float>, limits: ExposureLimits): List<BracketFrame> =
        stops.map { frame(metered, it, limits) }

    fun frame(metered: ManualExposure, stops: Float, limits: ExposureLimits): BracketFrame {
        val base = clampToSensor(metered, limits)
        val target = base.product * Math.pow(2.0, stops.toDouble())
        val shortest = limits.exposureNanosRange.first
        val longest = minOf(limits.exposureNanosRange.last, maxOf(limits.slowestNanos, base.shutterNanos))
        val time = (target / base.iso).roundToLong().coerceIn(shortest, maxOf(shortest, longest))
        val iso = (target / time).roundToInt().coerceIn(limits.isoRange.first, limits.isoRange.last)
        val exposure = ManualExposure(iso, time)
        return BracketFrame(exposure, exposure.stopsFrom(metered))
    }

    /**
     * Auto ISO limits for one shot: when the metered ISO is above [maxIso] the shutter gets slower
     * to make up, but never slower than [ExposureLimits.slowestNanos], and whatever is left makes the
     * photo darker rather than noisier. When the metered shutter is slower than
     * [ExposureLimits.slowestNanos], ISO rises instead, up to [maxIso]. Null when the metered exposure
     * already fits. Both limits always hold: a metered shutter slower than the limit is shortened even
     * when ISO is also capped (R4b: ISO 343 at 30 ms with a 200 cap and 1/125 s limit kept 30 ms).
     */
    fun limitAutoIso(metered: ManualExposure, maxIso: Int?, limits: ExposureLimits): ManualExposure? {
        val isoCap = (maxIso ?: limits.isoRange.last).coerceIn(limits.isoRange.first, limits.isoRange.last)
        val slowest = limits.slowestNanos.coerceIn(limits.exposureNanosRange.first, limits.exposureNanosRange.last)
        if (metered.iso <= isoCap && metered.shutterNanos <= slowest) return null
        val target = metered.product
        return if (metered.iso > isoCap) {
            val time = (target / isoCap).roundToLong().coerceIn(limits.exposureNanosRange.first, slowest)
            ManualExposure(isoCap, time)
        } else {
            val iso = (target / slowest).roundToInt().coerceIn(limits.isoRange.first, isoCap)
            ManualExposure(iso, slowest)
        }
    }

    /** Long exposure handheld: frames up to 1/10 s, so gaps between frames stay short. */
    const val LONG_HANDHELD_NANOS: Long = 100_000_000L

    /** Astro gets at most this much brightening after the stack (stops): more would show noise. */
    const val ASTRO_MAX_GAIN_STOPS: Float = 2f

    /**
     * Long exposure and light trails: each frame as long as [longestNanos] allows without getting
     * brighter than the metered exposure (ISO goes down instead), so moving light leaves a
     * continuous streak rather than dots. Never shorter than the metered shutter.
     */
    fun stretch(metered: ManualExposure, longestNanos: Long, limits: ExposureLimits): ManualExposure {
        val base = clampToSensor(metered, limits)
        val longest = longestNanos.coerceIn(limits.exposureNanosRange.first, limits.exposureNanosRange.last)
        val wanted = (base.product / limits.isoRange.first).roundToLong()
        val time = wanted.coerceIn(base.shutterNanos, maxOf(base.shutterNanos, longest))
        val iso = (base.product / time).roundToInt().coerceIn(limits.isoRange.first, limits.isoRange.last)
        return ManualExposure(iso, time)
    }

    /**
     * Astro: the longest frame the sensor allows and the ISO the metered brightness needs, capped
     * at the sensor's top ISO. On a dark sky that is still darker than metered: the stack averages
     * the noise away and [astroGainStops] says how much it may brighten afterwards.
     */
    fun astro(metered: ManualExposure, limits: ExposureLimits): ManualExposure {
        val time = limits.exposureNanosRange.last
        val iso = (metered.product / time).roundToInt().coerceIn(limits.isoRange.first, limits.isoRange.last)
        return ManualExposure(iso, time)
    }

    /** Stops an astro stack may be brightened by: what the frames lacked, up to [ASTRO_MAX_GAIN_STOPS]. */
    fun astroGainStops(frame: ManualExposure, metered: ManualExposure): Float =
        (-frame.stopsFrom(metered)).coerceIn(0f, ASTRO_MAX_GAIN_STOPS)

    /** Same as [astroGainStops] for a frame already marked with its stops from the metered exposure. */
    fun astroGainFromEv(ev: Float): Float = (-ev).coerceIn(0f, ASTRO_MAX_GAIN_STOPS)

    private fun clampToSensor(e: ManualExposure, limits: ExposureLimits) = ManualExposure(
        e.iso.coerceIn(limits.isoRange.first, limits.isoRange.last),
        e.shutterNanos.coerceIn(limits.exposureNanosRange.first, limits.exposureNanosRange.last),
    )
}
