package com.presetcam.domain.capture

/**
 * Hold-for-burst decisions (R11). Lifting the finger used to cancel the burst in the middle of a
 * frame, which dropped that frame from the count ("Burst ended after 0 photos" 0.9 s in); now the
 * release only asks the burst to stop after the frame in flight. Every frame after the first skips
 * the focus-first wait: continuous autofocus already holds focus, and the wait cost 418 ms a frame.
 */
object BurstPolicy {
    /**
     * Whether the burst takes another frame: [taken] frames so far, at most [max], and [stopRequested]
     * once the finger has lifted. A stop never interrupts a frame; it is read only between frames.
     */
    fun takeAnother(taken: Int, max: Int, stopRequested: Boolean): Boolean = taken < max && !stopRequested

    /** Whether frame number [taken] + 1 is a later burst frame, so it skips the focus wait. */
    fun isBurstFrame(taken: Int): Boolean = taken > 0

    /** Whether a photo waits for focus first: the setting [focusFirst], never on a later burst frame. */
    fun focusFirst(focusFirst: Boolean, burstFrame: Boolean): Boolean = focusFirst && !burstFrame

    /**
     * The count a burst starts from: 1 when the quick tap as the finger landed already took the first
     * photo ([firstShotTaken]), so the burst follows it instead of being refused as busy; else 0.
     */
    fun startCount(firstShotTaken: Boolean): Int = if (firstShotTaken) 1 else 0
}
