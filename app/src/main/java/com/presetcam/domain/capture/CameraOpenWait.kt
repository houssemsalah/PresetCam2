package com.presetcam.domain.capture

/**
 * What a capture does while the camera reopens (R9): a request sent to a camera that is not open yet
 * fails with "Camera is closed" and loses a whole burst, so the capture waits for OPEN, polling, up to
 * [timeoutMs], then sends the request anyway (the camera may still take it), unless the camera reports
 * an error (R-073).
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

    /**
     * Whether to send the request after the wait: always once [open], and after a give-up too, unless
     * the camera [reportsError]: a request sent to a camera stopped on a refused configuration is never
     * answered and blocks the rebind that would fix it (R-073).
     */
    fun sendAfterGiveUp(open: Boolean, reportsError: Boolean): Boolean = open || !reportsError

    /** Whether a finished wait of [waitedMs] is worth an event in the log: only when it actually waited. */
    fun worthLogging(waitedMs: Long): Boolean = waitedMs > 0

    companion object {
        const val TIMEOUT_MS: Long = 4000L
        const val POLL_MS: Long = 50L
    }
}
