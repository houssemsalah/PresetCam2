package com.presetcam.domain.edit

import com.presetcam.domain.ai.BlendWeight
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.Box
import kotlin.math.sqrt

/**
 * A soft mask made of ellipses around faces, evaluated per pixel so it costs no memory at any
 * photo size. Inside an ellipse the value is 1, falling to 0 over [FEATHER] of its radius.
 */
class RegionMask(private val faces: List<Box>, private val target: MaskTarget) {
    fun at(x: Float, y: Float): Float {
        if (target == MaskTarget.WHOLE_PHOTO) return 1f
        var inside = 0f
        for (b in faces) {
            val rx = b.width * GROW / 2f
            val ry = b.height * GROW / 2f
            if (rx <= 0f || ry <= 0f) continue
            val dx = (x - b.center.x) / rx
            val dy = (y - b.center.y) / ry
            val d = sqrt(dx * dx + dy * dy)
            val v = 1f - Raster.smoothstep(1f - FEATHER, 1f, d)
            if (v > inside) inside = v
        }
        return if (target == MaskTarget.FACES) inside else 1f - inside
    }

    /** The mask times [intensity], as the tiled runner wants it. */
    fun weight(intensity: Float): BlendWeight = BlendWeight { x, y -> intensity * at(x, y) }

    companion object {
        private const val GROW = 1.3f
        private const val FEATHER = 0.25f
    }
}
