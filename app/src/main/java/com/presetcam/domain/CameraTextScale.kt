package com.presetcam.domain

/**
 * R-046: the camera's controls sit in fixed spots over the viewfinder (zoom discs, the mode row,
 * the quick bar), so the phone's largest text sizes clipped them. Their text follows the phone's
 * size up to [MAX], as camera apps commonly do; screens that scroll (settings, the editor) keep
 * the full size.
 */
object CameraTextScale {
    const val MAX: Float = 1.3f

    fun cap(fontScale: Float): Float = fontScale.coerceIn(0.5f, MAX)
}
