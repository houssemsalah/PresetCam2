package com.presetcam.domain.scene

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A rectangle in the camera's active-array (sensor) pixel coordinates. */
data class SensorRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val area: Long get() = width.toLong() * height
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val isEmpty: Boolean get() = width <= 0 || height <= 0

    fun union(other: SensorRect): SensorRect =
        SensorRect(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))

    fun clampTo(bounds: SensorRect): SensorRect = SensorRect(
        left.coerceIn(bounds.left, bounds.right),
        top.coerceIn(bounds.top, bounds.bottom),
        right.coerceIn(bounds.left, bounds.right),
        bottom.coerceIn(bounds.top, bounds.bottom),
    )

    /** Grown by [fraction] of its size on every side, kept inside [bounds]. */
    fun expand(fraction: Float, bounds: SensorRect): SensorRect {
        val dx = (width * fraction).roundToInt()
        val dy = (height * fraction).roundToInt()
        return SensorRect(left - dx, top - dy, right + dx, bottom + dy).clampTo(bounds)
    }
}

/**
 * Maps viewfinder positions to Camera2 metering regions the way CameraX does for tap to focus.
 *
 * PreviewView's MeteringPointFactory gives points normalised to the preview buffer (in sensor
 * orientation). CameraX places them in the current crop region after trimming the crop to the
 * buffer's aspect ratio, centred; this does the same so a tracked box lands exactly where
 * CameraX would have put a tap.
 */
object MeteringMath {
    /** [crop] trimmed to [bufferAspect] (width / height, sensor orientation), centred. */
    fun fovAdjusted(crop: SensorRect, bufferAspect: Float): SensorRect {
        if (crop.isEmpty || bufferAspect <= 0f) return crop
        val cropAspect = crop.width.toFloat() / crop.height
        return if (cropAspect > bufferAspect) {
            val w = (crop.height * bufferAspect).roundToInt()
            val left = crop.left + (crop.width - w) / 2
            SensorRect(left, crop.top, left + w, crop.bottom)
        } else {
            val h = (crop.width / bufferAspect).roundToInt()
            val top = crop.top + (crop.height - h) / 2
            SensorRect(crop.left, top, crop.right, top + h)
        }
    }

    /**
     * The sensor rectangle covering normalised buffer points [xs]/[ys] (e.g. a box's corners,
     * which may arrive rotated or mirrored), at least [minFraction] of the crop's shorter side.
     */
    fun region(xs: FloatArray, ys: FloatArray, crop: SensorRect, bufferAspect: Float, minFraction: Float = MIN_REGION): SensorRect {
        require(xs.size == ys.size && xs.isNotEmpty())
        val fov = fovAdjusted(crop, bufferAspect)
        val minX = xs.minOrNull()!!.coerceIn(0f, 1f)
        val maxX = xs.maxOrNull()!!.coerceIn(0f, 1f)
        val minY = ys.minOrNull()!!.coerceIn(0f, 1f)
        val maxY = ys.maxOrNull()!!.coerceIn(0f, 1f)
        var left = fov.left + minX * fov.width
        var right = fov.left + maxX * fov.width
        var top = fov.top + minY * fov.height
        var bottom = fov.top + maxY * fov.height
        val minSide = min(fov.width, fov.height) * minFraction
        if (right - left < minSide) {
            val c = (left + right) / 2f
            left = c - minSide / 2f
            right = c + minSide / 2f
        }
        if (bottom - top < minSide) {
            val c = (top + bottom) / 2f
            top = c - minSide / 2f
            bottom = c + minSide / 2f
        }
        // Slide a grown box back inside rather than cutting it, so an edge subject keeps its size.
        val shiftX = max(fov.left - left, 0f) - max(right - fov.right, 0f)
        val shiftY = max(fov.top - top, 0f) - max(bottom - fov.bottom, 0f)
        left += shiftX
        right += shiftX
        top += shiftY
        bottom += shiftY
        return SensorRect(left.roundToInt(), top.roundToInt(), right.roundToInt(), bottom.roundToInt()).clampTo(fov)
    }

    /**
     * Regions for several subjects when the camera takes at most [maxRegions]: the largest ones
     * each get their own, or one rectangle covers them all when only one is allowed.
     */
    fun regionsFor(subjects: List<SensorRect>, maxRegions: Int, bounds: SensorRect, grow: Float = 0.1f): List<SensorRect> {
        if (subjects.isEmpty() || maxRegions <= 0) return emptyList()
        if (maxRegions == 1 || subjects.size == 1) {
            return listOf(subjects.reduce { a, b -> a.union(b) }.expand(grow, bounds))
        }
        return subjects.sortedByDescending { it.area }.take(maxRegions).map { it.expand(grow, bounds) }
    }

    const val MIN_REGION: Float = 0.05f
}
