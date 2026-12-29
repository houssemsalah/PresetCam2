package com.presetcam.domain

/**
 * Whether the lens has finished focusing since the camera last started, changed lens or changed
 * autofocus mode, read from the camera's own per-frame report (IQ6).
 *
 * The 1.23.24 Architecture 0.6x photo (PRE-SHOT-11) was fired 564 ms after the ultra-wide's first
 * frame, right after its options were re-applied, with nothing waiting for focus: the whole frame
 * came out defocused, near and far alike. The ultra-wide focuses down to 5 cm (20 dioptres), so a
 * lens caught mid-scan is far from a sharp landscape. The same preset was sharp when the shutter
 * happened to come 711 ms and 1110 ms after the first frame. This gate replaces luck with the
 * camera's report: the shutter waits until continuous autofocus says the lens has settled.
 *
 * Pure state machine fed once per preview frame; the engine owns the waiting and the fallback scan.
 * The values are the Camera2 constants (CONTROL_AF_MODE_*, CONTROL_AF_STATE_*), repeated here so the
 * domain layer and its tests stay free of Android.
 */
class FocusReadiness {

    private var afMode: Int? = null
    private var framesSinceReset: Int = 0
    private var settledInactiveFrames: Int = 0
    private var ready: Boolean = false
    private var lensId: String? = null
    private var lastState: Int? = null

    /** The camera (re)started streaming or was rebound: nothing about focus is known yet. */
    fun reset() {
        afMode = null
        framesSinceReset = 0
        settledInactiveFrames = 0
        ready = false
        lensId = null
        lastState = null
    }

    /**
     * One frame's report: the AF mode in force, the AF state, whether the lens is moving
     * (LENS_STATE MOVING) and which physical lens produced it. A change of lens or mode starts over.
     */
    fun onFrame(afMode: Int?, afState: Int?, lensMoving: Boolean, lensId: String? = null) {
        if (framesSinceReset > 0 && (afMode != this.afMode || (lensId != null && this.lensId != null && lensId != this.lensId))) {
            reset()
        }
        this.afMode = afMode
        lastState = afState
        if (lensId != null) this.lensId = lensId
        framesSinceReset++
        ready = when {
            afMode == null || afState == null -> true
            afMode == AF_MODE_OFF || afMode == AF_MODE_EDOF -> !lensMoving
            afMode == AF_MODE_AUTO || afMode == AF_MODE_MACRO -> !(afState == AF_STATE_ACTIVE_SCAN || lensMoving)
            else -> continuous(afState, lensMoving)
        }
    }

    /** One line for the diagnostics log: mode, state, frames since the reset, ready or not. */
    fun summary(): String = "afMode=$afMode afState=$lastState lens=${lensId ?: "?"} frames=$framesSinceReset ready=${isReady()}"

    /** True when a photo taken now gets a lens that has finished focusing. */
    fun isReady(): Boolean = framesSinceReset > 0 && ready

    /**
     * Continuous AF: settled once it reports focused or unfocused with the lens still. INACTIVE is
     * what a camera reports before its first scan; it counts only after [INACTIVE_SETTLED_FRAMES]
     * still frames, so a camera that never scans (fixed scene, some HALs) can't hold the shutter.
     */
    private fun continuous(afState: Int, lensMoving: Boolean): Boolean {
        if (lensMoving) {
            settledInactiveFrames = 0
            return false
        }
        return when (afState) {
            AF_STATE_PASSIVE_FOCUSED, AF_STATE_FOCUSED_LOCKED, AF_STATE_NOT_FOCUSED_LOCKED, AF_STATE_PASSIVE_UNFOCUSED -> true
            AF_STATE_INACTIVE -> ++settledInactiveFrames >= INACTIVE_SETTLED_FRAMES
            else -> {
                settledInactiveFrames = 0
                false
            }
        }
    }

    companion object {
        const val AF_MODE_OFF: Int = 0
        const val AF_MODE_AUTO: Int = 1
        const val AF_MODE_MACRO: Int = 2
        const val AF_MODE_CONTINUOUS_VIDEO: Int = 3
        const val AF_MODE_CONTINUOUS_PICTURE: Int = 4
        const val AF_MODE_EDOF: Int = 5

        const val AF_STATE_INACTIVE: Int = 0
        const val AF_STATE_PASSIVE_SCAN: Int = 1
        const val AF_STATE_PASSIVE_FOCUSED: Int = 2
        const val AF_STATE_ACTIVE_SCAN: Int = 3
        const val AF_STATE_FOCUSED_LOCKED: Int = 4
        const val AF_STATE_NOT_FOCUSED_LOCKED: Int = 5
        const val AF_STATE_PASSIVE_UNFOCUSED: Int = 6

        /**
         * About a second at 30 fps of a still lens that never started a scan. Longer than the 564 ms
         * PRE-SHOT-11 waited: a HAL that reports INACTIVE for its first frames, before its first
         * passive scan, must not count as settled at the moment that photo was blurred.
         */
        const val INACTIVE_SETTLED_FRAMES: Int = 30
    }
}
