package com.presetcam.domain

/**
 * R-046: the camera's controls sit in fixed spots over the viewfinder (zoom discs, the mode row,
 * the quick bar), so the phone's larger text sizes pushed them off the screen or cut their labels
 * (a Galaxy S25 Ultra at a large display size cut "Under-eye" and "Crop"). Their text keeps the
 * design's size ([MAX]), as Samsung's and Google's camera apps do; every other screen follows the
 * phone's text size up to [SCREEN_MAX] and scrolls or wraps beyond the design.
 */
object CameraTextScale {
    const val MAX: Float = 1f

    /** Settings, the editor, sheets and the gallery. */
    const val SCREEN_MAX: Float = 1.15f

    fun cap(fontScale: Float): Float = fontScale.coerceIn(0.5f, MAX)

    fun capScreen(fontScale: Float): Float = fontScale.coerceIn(0.5f, SCREEN_MAX)
}
