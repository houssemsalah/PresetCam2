package com.presetcam.domain.panorama

import kotlin.math.abs

/** Phone orientation in radians: yaw turns left and right, pitch tilts up and down, roll turns the screen. */
data class Orientation(val yaw: Float, val pitch: Float, val roll: Float)

enum class SweepDirection { RIGHT, LEFT }

/** One short instruction for the person holding the phone; NONE when all is well. */
enum class SweepHint { NONE, START_TURNING, SLOW_DOWN, TILT_UP, TILT_DOWN, KEEP_LEVEL, WRONG_WAY }

enum class SweepPhase { IDLE, SWEEPING, DONE }

/** What the panorama guide shows: progress, where the next frame is, and what to fix. */
data class SweepState(
    val phase: SweepPhase = SweepPhase.IDLE,
    val direction: SweepDirection? = null,
    val frames: Int = 0,
    /** Share of the longest allowed sweep already covered (0..1). */
    val progress: Float = 0f,
    /** How far the phone still has to turn for the next frame (radians, positive = keep going). */
    val toNextRad: Float = 0f,
    /** Tilt away from the starting height (radians, positive = phone points higher). */
    val pitchErrorRad: Float = 0f,
    val rollRad: Float = 0f,
    val hint: SweepHint = SweepHint.NONE,
    /** Turning speed (radians per second), smoothed. */
    val speedRadPerSec: Float = 0f,
)

/**
 * Turns orientation readings into "take a frame now" decisions for a guided panorama, the way
 * the stock camera apps do it: the person only turns the phone, and a frame is taken each time
 * it has turned far enough for the next frame to overlap the last by [overlap]. A frame waits
 * while the phone is turning too fast or tilted, unless waiting longer would leave too little
 * overlap to stitch. Pure logic, so it is tested on the JVM.
 */
class SweepGuide(
    /** Horizontal field of view of one frame (radians). */
    private val frameFovRad: Float,
    private val overlap: Float = DEFAULT_OVERLAP,
    private val maxSweepRad: Float = Math.toRadians(DEFAULT_MAX_SWEEP_DEGREES).toFloat(),
    private val maxFrames: Int = DEFAULT_MAX_FRAMES,
) {
    init {
        require(frameFovRad > 0f) { "Field of view must be positive" }
        require(overlap in 0.1f..0.8f) { "Overlap out of range" }
    }

    /** Turn between frames. */
    val stepRad: Float = frameFovRad * (1f - overlap)

    var state: SweepState = SweepState()
        private set

    private var startYaw = 0f
    private var startPitch = 0f
    private var lastCaptured = 0f
    private var lastYaw = 0f
    private var lastTime = 0L
    private var speed = 0f
    private var travelled = 0f

    /** Starts a sweep; the first frame is taken straight away (returns true). */
    fun start(o: Orientation, timeNanos: Long): Boolean {
        startYaw = o.yaw
        startPitch = o.pitch
        lastCaptured = 0f
        lastYaw = o.yaw
        lastTime = timeNanos
        speed = 0f
        travelled = 0f
        state = SweepState(
            phase = SweepPhase.SWEEPING,
            frames = 1,
            toNextRad = stepRad,
            rollRad = o.roll,
            hint = SweepHint.START_TURNING,
        )
        return true
    }

    /** Feeds one reading; returns true when a frame should be taken now. */
    fun update(o: Orientation, timeNanos: Long): Boolean {
        if (state.phase != SweepPhase.SWEEPING) return false
        val dt = (timeNanos - lastTime) / 1e9f
        val turned = PanoramaStitcher.wrap(o.yaw - lastYaw)
        if (dt > 0f) {
            val instant = abs(turned) / dt
            speed += (instant - speed) * (dt / (dt + SPEED_SMOOTHING_SEC))
        }
        lastYaw = o.yaw
        lastTime = timeNanos
        // Unwrapped yaw since the start, so sweeps past 180° keep counting.
        travelled += turned

        var direction = state.direction
        if (direction == null && abs(travelled) > stepRad * DIRECTION_LOCK) {
            direction = if (travelled > 0f) SweepDirection.RIGHT else SweepDirection.LEFT
        }
        val sign = if (direction == SweepDirection.LEFT) -1f else 1f
        val along = if (direction == null) abs(travelled) else travelled * sign
        val pitchError = o.pitch - startPitch
        val target = lastCaptured + stepRad
        val toNext = target - along

        val tilted = abs(pitchError) > MAX_PITCH_ERROR
        val rolled = abs(o.roll) > MAX_ROLL
        val fast = speed > MAX_SPEED
        val backwards = direction != null && along < lastCaptured - stepRad * WRONG_WAY_SHARE
        val hint = when {
            backwards -> SweepHint.WRONG_WAY
            tilted && pitchError > 0f -> SweepHint.TILT_DOWN
            tilted -> SweepHint.TILT_UP
            rolled -> SweepHint.KEEP_LEVEL
            fast -> SweepHint.SLOW_DOWN
            direction == null -> SweepHint.START_TURNING
            else -> SweepHint.NONE
        }

        var capture = false
        if (direction != null && toNext <= 0f) {
            val calm = !tilted && !rolled && !fast
            // Waiting any longer would leave less overlap than stitching needs.
            val lastChance = -toNext >= frameFovRad * (overlap - MIN_OVERLAP)
            // A badly tilted frame would only cut the panorama's height; skip it and keep waiting.
            val unusable = abs(pitchError) > MAX_PITCH_ERROR * 2f
            if (calm || (lastChance && !unusable)) {
                capture = true
                lastCaptured = along
            }
        }
        val frames = state.frames + if (capture) 1 else 0
        val covered = along.coerceAtLeast(0f)
        val done = frames >= maxFrames || (capture && lastCaptured + stepRad > maxSweepRad)
        state = SweepState(
            phase = if (done) SweepPhase.DONE else SweepPhase.SWEEPING,
            direction = direction,
            frames = frames,
            progress = (covered / maxSweepRad).coerceIn(0f, 1f),
            toNextRad = if (capture) stepRad else toNext,
            pitchErrorRad = pitchError,
            rollRad = o.roll,
            hint = if (capture) SweepHint.NONE else hint,
            speedRadPerSec = speed,
        )
        return capture
    }

    /** Ends the sweep early (second shutter press). True when there is enough to stitch. */
    fun finish(): Boolean {
        val enough = state.frames >= MIN_FRAMES
        state = state.copy(phase = SweepPhase.DONE, hint = SweepHint.NONE)
        return enough
    }

    fun reset() {
        state = SweepState()
    }

    companion object {
        const val DEFAULT_OVERLAP = 0.45f
        const val DEFAULT_MAX_SWEEP_DEGREES = 300.0
        const val DEFAULT_MAX_FRAMES = 16
        const val MIN_FRAMES = 2
        /** Overlap below which matching gets unreliable. */
        private const val MIN_OVERLAP = 0.22f
        private const val DIRECTION_LOCK = 0.25f
        private const val WRONG_WAY_SHARE = 0.5f
        private val MAX_PITCH_ERROR = Math.toRadians(6.0).toFloat()
        private val MAX_ROLL = Math.toRadians(12.0).toFloat()
        private val MAX_SPEED = Math.toRadians(40.0).toFloat()
        private const val SPEED_SMOOTHING_SEC = 0.15f
    }
}
