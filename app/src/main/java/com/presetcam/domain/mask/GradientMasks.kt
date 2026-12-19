package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Linear and radial gradients, evaluated per pixel straight from their geometry: no memory
 * beyond the output, exact at any zoom, and identical on every tile.
 */
object GradientMasks {
    /**
     * Linear gradient: 1 on the start side of [MaskShape.LinearGradient.start], 0 past
     * [MaskShape.LinearGradient.end], a smoothstep between (smooth at both ends, so no visible
     * band where the effect starts or stops).
     */
    fun linear(shape: MaskShape.LinearGradient, target: MaskTarget): Plane {
        val out = Plane(target.width, target.height)
        val dx = shape.end.x - shape.start.x
        val dy = shape.end.y - shape.start.y
        val len2 = dx * dx + dy * dy
        val v = out.values
        if (len2 < 1e-6f) {
            // Start and end on the same spot: a hard edge, perpendicular to nothing. Treat as empty.
            return out
        }
        for (y in 0 until target.height) {
            val py = target.photoY(y) - shape.start.y
            val row = y * target.width
            for (x in 0 until target.width) {
                val px = target.photoX(x) - shape.start.x
                val t = (px * dx + py * dy) / len2
                v[row + x] = 1f - Raster.smoothstep(0f, 1f, t)
            }
        }
        return out
    }

    /** Radial gradient: 1 inside the ellipse's hard core, 0 outside, smooth over the feather band. */
    fun radial(shape: MaskShape.RadialGradient, target: MaskTarget): Plane {
        val out = Plane(target.width, target.height)
        if (shape.radiusX <= 0f || shape.radiusY <= 0f) return out
        val rad = shape.angleDegrees * PI.toFloat() / 180f
        val c = cos(rad)
        val s = sin(rad)
        // At least one output pixel of soft edge, so a 0 feather is still anti-aliased.
        val minBand = 1f / (minOf(shape.radiusX, shape.radiusY) * target.frame.scale)
        val band = max(shape.feather.coerceIn(0f, 1f), minBand).coerceAtMost(1f)
        val inner = 1f - band
        val v = out.values
        for (y in 0 until target.height) {
            val qy = target.photoY(y) - shape.center.y
            val row = y * target.width
            for (x in 0 until target.width) {
                val qx = target.photoX(x) - shape.center.x
                // Rotate into the ellipse's own axes (angle is clockwise on screen, y down).
                val ux = (qx * c + qy * s) / shape.radiusX
                val uy = (-qx * s + qy * c) / shape.radiusY
                val d = sqrt(ux * ux + uy * uy)
                v[row + x] = if (d >= 1f) 0f else 1f - Raster.smoothstep(inner, 1f, d)
            }
        }
        return out
    }
}
