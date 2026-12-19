package com.presetcam.domain.videoedit

/**
 * Where and how to draw the incoming clip over the outgoing one during an overlapping transition.
 * The same numbers drive the live preview and Media3's compositor at export, so both match.
 *
 * Translations are in normalised device coordinates (-1..1 is the full frame width or height),
 * the space Media3's OverlaySettings uses.
 */
data class OverlayParams(
    /** Opacity of the incoming clip, 0..1. */
    val incomingAlpha: Float = 1f,
    /** Opacity of the outgoing clip, 0..1. */
    val outgoingAlpha: Float = 1f,
    val incomingTranslateX: Float = 0f,
    val incomingTranslateY: Float = 0f,
    val outgoingTranslateX: Float = 0f,
    val outgoingTranslateY: Float = 0f,
    val incomingScale: Float = 1f,
    /**
     * For wipes: the share of the frame, 0..1, already showing the incoming clip, measured from
     * the side the wipe starts on. Null for other transitions. Needs a mask shader at export.
     */
    val wipeFraction: Float? = null,
    val wipeFromLeft: Boolean = true,
)

object TransitionMath {
    /** Smoothstep: starts and ends gently, as phone editors do. */
    fun ease(linear: Float): Float {
        val t = linear.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Draw settings at eased [progress] (0 = all outgoing, 1 = all incoming). */
    fun overlay(type: TransitionType, progress: Float): OverlayParams {
        val p = progress.coerceIn(0f, 1f)
        return when (type) {
            TransitionType.CROSSFADE -> OverlayParams(incomingAlpha = p)
            // Slides push the old clip out as the new one comes in; SLIDE_LEFT moves content left.
            TransitionType.SLIDE_LEFT -> OverlayParams(incomingTranslateX = 2f * (1f - p), outgoingTranslateX = -2f * p)
            TransitionType.SLIDE_RIGHT -> OverlayParams(incomingTranslateX = -2f * (1f - p), outgoingTranslateX = 2f * p)
            TransitionType.SLIDE_UP -> OverlayParams(incomingTranslateY = -2f * (1f - p), outgoingTranslateY = 2f * p)
            TransitionType.SLIDE_DOWN -> OverlayParams(incomingTranslateY = 2f * (1f - p), outgoingTranslateY = -2f * p)
            TransitionType.WIPE_LEFT -> OverlayParams(wipeFraction = p, wipeFromLeft = false)
            TransitionType.WIPE_RIGHT -> OverlayParams(wipeFraction = p, wipeFromLeft = true)
            // The new clip grows from 80% while fading in.
            TransitionType.ZOOM_IN -> OverlayParams(incomingAlpha = p, incomingScale = 0.8f + 0.2f * p)
            // Dips never overlap; listed so the when is complete.
            TransitionType.FADE_THROUGH_BLACK, TransitionType.FADE_THROUGH_WHITE -> OverlayParams(incomingAlpha = p)
        }
    }

    /** True when the change is a fade in opacity (with or without movement). */
    fun fades(type: TransitionType): Boolean = when (type) {
        TransitionType.CROSSFADE, TransitionType.ZOOM_IN,
        TransitionType.FADE_THROUGH_BLACK, TransitionType.FADE_THROUGH_WHITE -> true
        else -> false
    }

    /** True when Media3's built-in overlay settings (alpha, position, scale) can draw it at export. */
    fun drawnByCompositor(type: TransitionType): Boolean = when (type) {
        TransitionType.WIPE_LEFT, TransitionType.WIPE_RIGHT -> false
        else -> true
    }
}
