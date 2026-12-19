package com.presetcam.domain.gesture

import kotlin.math.abs
import kotlin.math.hypot

/** A body landmark in upright image pixels (y grows downwards). */
data class BodyPoint(val x: Float, val y: Float, val likelihood: Float) {
    val visible: Boolean get() = likelihood >= MIN_LIKELIHOOD

    companion object {
        const val MIN_LIKELIHOOD = 0.5f
    }
}

/** The landmarks one hand needs, from a pose. Any of them may be missing. */
data class HandPose(
    val wrist: BodyPoint?,
    val index: BodyPoint?,
    val pinky: BodyPoint?,
    val thumb: BodyPoint?,
    val elbow: BodyPoint?,
)

/** The upper-body landmarks a raised palm is judged against. */
data class UpperBody(
    val nose: BodyPoint?,
    val leftEye: BodyPoint?,
    val rightEye: BodyPoint?,
    val leftShoulder: BodyPoint?,
    val rightShoulder: BodyPoint?,
    val left: HandPose,
    val right: HandPose,
)

/**
 * "Show your palm" like Samsung's and Pixel's palm shutter: an open hand held up beside the head,
 * fingers up. Judged from pose landmarks, scaled by the body so it works near and far.
 */
object PalmGesture {

    fun isRaised(body: UpperBody): Boolean = handRaised(body, body.left) || handRaised(body, body.right)

    internal fun handRaised(body: UpperBody, hand: HandPose): Boolean {
        val wrist = hand.wrist?.takeIf { it.visible } ?: return false
        val index = hand.index?.takeIf { it.visible } ?: return false
        val pinky = hand.pinky?.takeIf { it.visible } ?: return false
        val scale = bodyScale(body) ?: return false
        // Fingers above the wrist: the hand points up, not out or down.
        val fingersUp = index.y < wrist.y - 0.12f * scale && pinky.y < wrist.y - 0.08f * scale
        if (!fingersUp) return false
        // Open hand facing the camera: index and pinky spread apart, not a fist or a side view.
        val spread = abs(index.x - pinky.x)
        if (spread < 0.10f * scale) return false
        // Forearm upright when the elbow is seen (rules out a hand on the chest pointing up).
        hand.elbow?.takeIf { it.visible }?.let { if (it.y < wrist.y + 0.25f * scale) return false }
        // Raised: wrist up near the head, above the shoulders.
        val shoulderY = shoulderLine(body)
        val headY = body.nose?.takeIf { it.visible }?.y
        return when {
            shoulderY != null -> wrist.y < shoulderY - 0.15f * scale
            headY != null -> wrist.y < headY + 0.9f * scale
            else -> false
        }
    }

    /** Shoulder width when both are seen, else a multiple of the eye distance. */
    internal fun bodyScale(body: UpperBody): Float? {
        val ls = body.leftShoulder?.takeIf { it.visible }
        val rs = body.rightShoulder?.takeIf { it.visible }
        if (ls != null && rs != null) {
            val w = hypot(ls.x - rs.x, ls.y - rs.y)
            if (w > 1f) return w
        }
        val le = body.leftEye?.takeIf { it.visible }
        val re = body.rightEye?.takeIf { it.visible }
        if (le != null && re != null) {
            val d = hypot(le.x - re.x, le.y - re.y)
            if (d > 1f) return d * EYES_TO_SHOULDERS
        }
        return null
    }

    private fun shoulderLine(body: UpperBody): Float? {
        val ys = listOfNotNull(body.leftShoulder?.takeIf { it.visible }?.y, body.rightShoulder?.takeIf { it.visible }?.y)
        return if (ys.isEmpty()) null else ys.minOrNull()
    }

    private const val EYES_TO_SHOULDERS = 6f
}

/**
 * Fires once a gesture has been held for [holdMs] without a gap longer than [gapMs], then waits
 * [cooldownMs] and for the gesture to drop before it can fire again (no repeat shots).
 */
class HoldTrigger(
    private val holdMs: Long = 600,
    private val gapMs: Long = 350,
    private val cooldownMs: Long = 3_000,
) {
    private var since = -1L
    private var lastSeen = -1L
    private var firedAt = Long.MIN_VALUE / 2
    private var needRelease = false

    /** 0..1 while the hold builds up, for a ring on screen. */
    var progress: Float = 0f
        private set

    fun update(seen: Boolean, nowMs: Long): Boolean {
        if (!seen) {
            if (lastSeen >= 0 && nowMs - lastSeen > gapMs) {
                since = -1
                needRelease = false
                progress = 0f
            }
            return false
        }
        lastSeen = nowMs
        if (needRelease || nowMs - firedAt < cooldownMs) {
            progress = 0f
            return false
        }
        if (since < 0) since = nowMs
        progress = ((nowMs - since).toFloat() / holdMs).coerceIn(0f, 1f)
        if (nowMs - since >= holdMs) {
            firedAt = nowMs
            since = -1
            needRelease = true
            progress = 0f
            return true
        }
        return false
    }

    fun reset() {
        since = -1
        lastSeen = -1
        needRelease = false
        progress = 0f
    }
}
