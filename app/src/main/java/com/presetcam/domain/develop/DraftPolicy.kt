package com.presetcam.domain.develop

/**
 * R-035: while a slider moves, the editor draws a screen-size copy so the photo follows the
 * finger. Sliders whose whole effect is pixel-scale detail (the Detail group, Texture and grain)
 * would show something different on that copy than when the finger lifts, so they keep the full
 * preview while dragging, as Lightroom does for its detail panel.
 */
object DraftPolicy {
    private val PIXEL_SCALE = setOf(DevelopParam.TEXTURE, DevelopParam.GRAIN, DevelopParam.GRAIN_SIZE, DevelopParam.GRAIN_ROUGHNESS)

    fun usesDraft(dragging: DevelopParam?, curveDragging: Boolean): Boolean = when {
        curveDragging -> true
        dragging == null -> false
        else -> dragging.group != DevelopGroup.DETAIL && dragging !in PIXEL_SCALE
    }
}
