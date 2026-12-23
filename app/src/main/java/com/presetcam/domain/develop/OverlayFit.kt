package com.presetcam.domain.develop

import kotlin.math.abs

/**
 * Whether a look graded from one preview can stay on screen over the next (R-036). The editor
 * keeps the last graded picture while the next one is made, so the look doesn't flash off during
 * a drag; that is only right while both pictures frame the same photo. After a crop, a turn or a
 * straighten the old one would sit misaligned over the new frame, so it has to go.
 */
object OverlayFit {

    /** Relative difference in aspect ratio still taken as the same frame: a draft copy rounds its size. */
    const val TOLERANCE = 0.01f

    fun sameFrame(oldWidth: Int, oldHeight: Int, newWidth: Int, newHeight: Int): Boolean {
        if (oldWidth <= 0 || oldHeight <= 0 || newWidth <= 0 || newHeight <= 0) return false
        val a = oldWidth.toFloat() / oldHeight
        val b = newWidth.toFloat() / newHeight
        return abs(a - b) / b <= TOLERANCE
    }
}
