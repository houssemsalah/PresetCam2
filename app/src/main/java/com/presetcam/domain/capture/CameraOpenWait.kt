package com.presetcam.domain.capture

/**
 * What a capture does while the camera reopens (R9): a request sent to a camera that is not open yet
 * fails with "Camera is closed" and loses a whole burst, so the capture waits for OPEN, polling, up to
 * [timeoutMs], then sends the request anyway (the camera may still take it).
 */
class CameraOpenWait(private val timeoutMs: Long = TIMEOUT_MS) {
    /** One poll's outcome. */
    enum class Step {
        /** Nothing is bound: no camera to wait for; the capture goes on and fails on its own. */
        NO_CAMERA,

        /** The camera is open: send the request. */
        OPEN,

        /** Not open yet: poll again after [POLL_MS]. */
        WAIT,

        /** Waited [timeoutMs] without the camera opening: send the request anyway, with a warning. */
        GIVE_UP,
    }

    /**
     * The step for one poll: [bound] whether a camera is bound, [open] whether its state is OPEN, and
     * [waitedMs] how long the capture has waited so far.
     */
    fun step(bound: Boolean, open: Boolean, waitedMs: Long): Step = when {
        !bound -> Step.NO_CAMERA
        open -> Step.OPEN
        waitedMs > timeoutMs -> Step.GIVE_UP
        else -> Step.WAIT
    }

    /** Whether a finished wait of [waitedMs] is worth an event in the log: only when it actually waited. */
    fun worthLogging(waitedMs: Long): Boolean = waitedMs > 0

    companion object {
        const val TIMEOUT_MS: Long = 4000L
        const val POLL_MS: Long = 50L
    }
}
