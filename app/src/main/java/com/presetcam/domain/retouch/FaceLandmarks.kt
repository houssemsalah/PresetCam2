package com.presetcam.domain.retouch

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A point in image pixels. */
data class Pt(val x: Float, val y: Float) {
    operator fun plus(o: Pt): Pt = Pt(x + o.x, y + o.y)
    operator fun minus(o: Pt): Pt = Pt(x - o.x, y - o.y)
    operator fun times(k: Float): Pt = Pt(x * k, y * k)
    fun length(): Float = hypot(x, y)
}

/** Axis-aligned box in image pixels. */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val center: Pt get() = Pt((left + right) / 2f, (top + bottom) / 2f)

    companion object {
        fun around(points: List<Pt>): Box = Box(
            points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y },
        )
    }
}

/**
 * The face outlines the retoucher needs, in image pixels. The detector gives contours only for
 * the most prominent face; other faces have [contours] null and get skin-only retouching inside
 * their [bounds].
 */
data class FaceLandmarks(val bounds: Box, val contours: FaceContours?) {
    fun translated(dx: Float, dy: Float): FaceLandmarks = FaceLandmarks(
        Box(bounds.left + dx, bounds.top + dy, bounds.right + dx, bounds.bottom + dy),
        contours?.translated(dx, dy),
    )

    /** The same face in an image scaled by [k] (pixel coordinates multiplied by [k]). */
    fun scaled(k: Float): FaceLandmarks = FaceLandmarks(
        Box(bounds.left * k, bounds.top * k, bounds.right * k, bounds.bottom * k),
        contours?.scaled(k),
    )
}

/**
 * Contour polylines as the detector reports them. Their point order is not relied on: every
 * outline is re-ordered here ([ordered]) so a mirrored or rotated photo still gives valid polygons.
 */
data class FaceContours(
    val oval: List<Pt>,
    val leftEye: List<Pt>,
    val rightEye: List<Pt>,
    val leftBrowTop: List<Pt>,
    val leftBrowBottom: List<Pt>,
    val rightBrowTop: List<Pt>,
    val rightBrowBottom: List<Pt>,
    val upperLipTop: List<Pt>,
    val upperLipBottom: List<Pt>,
    val lowerLipTop: List<Pt>,
    val lowerLipBottom: List<Pt>,
    /** Nose bridge, top to tip, when the detector gives it; reshaping estimates it otherwise. */
    val noseBridge: List<Pt> = emptyList(),
    /** Nose base: left wing, bottom centre, right wing (order not relied on). */
    val noseBottom: List<Pt> = emptyList(),
) {
    val isComplete: Boolean
        get() = oval.size >= MIN_LOOP && leftEye.size >= MIN_LOOP && rightEye.size >= MIN_LOOP &&
            upperLipTop.size >= 2 && lowerLipBottom.size >= 2 && upperLipBottom.size >= 2 && lowerLipTop.size >= 2

    val leftEyeCenter: Pt get() = centroid(leftEye)
    val rightEyeCenter: Pt get() = centroid(rightEye)

    /** Unit vector from one eye to the other: the face's horizontal axis, whatever its roll. */
    val axis: Pt
        get() {
            val d = rightEyeCenter - leftEyeCenter
            val len = d.length()
            return if (len < 1e-3f) Pt(1f, 0f) else d * (1f / len)
        }

    /** Width of the face along [axis]. */
    val faceWidth: Float
        get() {
            val a = axis
            val proj = oval.map { it.x * a.x + it.y * a.y }
            return (proj.max() - proj.min()).coerceAtLeast(1f)
        }

    fun ovalPolygon(): List<Pt> = loop(oval)
    fun leftEyePolygon(): List<Pt> = loop(leftEye)
    fun rightEyePolygon(): List<Pt> = loop(rightEye)
    fun leftBrowPolygon(): List<Pt> = band(leftBrowTop, leftBrowBottom)
    fun rightBrowPolygon(): List<Pt> = band(rightBrowTop, rightBrowBottom)
    fun lipsPolygon(): List<Pt> = band(upperLipTop, lowerLipBottom)
    fun mouthPolygon(): List<Pt> = band(upperLipBottom, lowerLipTop)

    fun translated(dx: Float, dy: Float): FaceContours {
        fun List<Pt>.t(): List<Pt> = map { Pt(it.x + dx, it.y + dy) }
        return FaceContours(
            oval.t(), leftEye.t(), rightEye.t(), leftBrowTop.t(), leftBrowBottom.t(), rightBrowTop.t(),
            rightBrowBottom.t(), upperLipTop.t(), upperLipBottom.t(), lowerLipTop.t(), lowerLipBottom.t(),
            noseBridge.t(), noseBottom.t(),
        )
    }

    /** The same outlines in an image scaled by [k]. */
    fun scaled(k: Float): FaceContours {
        fun List<Pt>.s(): List<Pt> = map { Pt(it.x * k, it.y * k) }
        return FaceContours(
            oval.s(), leftEye.s(), rightEye.s(), leftBrowTop.s(), leftBrowBottom.s(), rightBrowTop.s(),
            rightBrowBottom.s(), upperLipTop.s(), upperLipBottom.s(), lowerLipTop.s(), lowerLipBottom.s(),
            noseBridge.s(), noseBottom.s(),
        )
    }

    /** A closed outline ordered by angle around its centroid. */
    private fun loop(points: List<Pt>): List<Pt> = ordered(points)

    /** Upper edge left to right, then lower edge right to left, along the face axis. */
    private fun band(upper: List<Pt>, lower: List<Pt>): List<Pt> {
        val a = axis
        val top = upper.sortedBy { it.x * a.x + it.y * a.y }
        val bottom = lower.sortedByDescending { it.x * a.x + it.y * a.y }
        return top + bottom
    }

    companion object {
        private const val MIN_LOOP = 3

        fun centroid(points: List<Pt>): Pt =
            if (points.isEmpty()) Pt(0f, 0f) else Pt(points.sumOf { it.x.toDouble() }.toFloat() / points.size, points.sumOf { it.y.toDouble() }.toFloat() / points.size)

        fun ordered(points: List<Pt>): List<Pt> {
            val c = centroid(points)
            return points.sortedBy { atan2(it.y - c.y, it.x - c.x) }
        }

        /** [polygon] scaled by [factor] about its centroid (factor > 1 grows it). */
        fun scaled(polygon: List<Pt>, factor: Float): List<Pt> {
            val c = centroid(polygon)
            return polygon.map { c + (it - c) * factor }
        }

        /** Points of an ellipse, for faces without contours and for the under-eye areas. */
        fun ellipse(center: Pt, rx: Float, ry: Float, angle: Float, steps: Int = 32): List<Pt> {
            val ca = cos(angle)
            val sa = sin(angle)
            return (0 until steps).map { i ->
                val t = (2.0 * Math.PI * i / steps).toFloat()
                val x = rx * cos(t)
                val y = ry * sin(t)
                Pt(center.x + x * ca - y * sa, center.y + x * sa + y * ca)
            }
        }
    }
}
