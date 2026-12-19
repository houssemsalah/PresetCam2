package com.presetcam.domain.extras

import kotlin.math.ceil

/**
 * Time-lapse timing. The camera records ordinary 30 fps video; afterwards every Nth frame is kept
 * and played at 30 fps, so the result is N times faster with full-quality, sharp frames.
 */
object TimeLapsePlan {
    const val MIN_SPEED: Int = 2
    const val MAX_SPEED: Int = 600
    const val OUTPUT_FPS: Int = 30

    /** Auto aims at a clip of about this length, so a short walk and an hour of clouds both end up watchable. */
    const val AUTO_TARGET_SECONDS: Double = 20.0

    /** Auto never goes slower than this; below it the clip only looks like a slightly fast video. */
    const val AUTO_MIN_SPEED: Int = 4

    private val AUTO_STEPS = listOf(4, 5, 8, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 300, 450, 600)

    /** The speed-up for a recording of [recordedSeconds]; [chosen] 0 means automatic. */
    fun speedFor(recordedSeconds: Double, chosen: Int): Int {
        if (chosen > 0) return chosen.coerceIn(MIN_SPEED, MAX_SPEED)
        val wanted = ceil(recordedSeconds / AUTO_TARGET_SECONDS).toInt()
        return AUTO_STEPS.firstOrNull { it >= wanted } ?: MAX_SPEED
    }

    /** Length of the finished clip in seconds. */
    fun outputSeconds(recordedSeconds: Double, speed: Int): Double = recordedSeconds / speed

    /** A short label for the viewfinder: "Auto" or "15x". */
    fun label(chosen: Int): String = if (chosen <= 0) "Auto" else "${chosen}x"
}

/**
 * Picks which recorded frames go into the time-lapse, by timestamp, so dropped or irregular camera
 * frames don't change the speed. [offer] returns the frame's presentation time in the output in
 * microseconds, or null when the frame is skipped.
 */
class TimeLapseSampler(speed: Int, outputFps: Int = TimeLapsePlan.OUTPUT_FPS) {
    private val outputStepUs: Long = 1_000_000L / outputFps
    private val inputStepUs: Long = outputStepUs * speed
    private var firstUs: Long = Long.MIN_VALUE
    private var nextUs: Long = 0L
    private var kept: Long = 0L

    val keptFrames: Long get() = kept

    fun offer(ptsUs: Long): Long? {
        if (firstUs == Long.MIN_VALUE) {
            firstUs = ptsUs
            nextUs = ptsUs
        }
        // Half a frame of slack keeps a frame that arrives a little early instead of skipping a whole interval.
        if (ptsUs + outputStepUs / 2 < nextUs) return null
        val out = kept * outputStepUs
        kept++
        nextUs += inputStepUs
        // After a long gap in the input, start counting again from this frame instead of bursting.
        if (nextUs < ptsUs) nextUs = ptsUs + inputStepUs
        return out
    }
}
