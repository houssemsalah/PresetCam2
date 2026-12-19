package com.presetcam.domain.geometry

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** A point or direction in the image plane, in pixels unless a function says otherwise. */
data class Vec2(val x: Double, val y: Double) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(s: Double) = Vec2(x * s, y * s)
    fun dot(o: Vec2) = x * o.x + y * o.y
    fun cross(o: Vec2) = x * o.y - y * o.x
    val length: Double get() = hypot(x, y)

    companion object {
        val ZERO = Vec2(0.0, 0.0)
    }
}

/** A homogeneous vector or a direction in camera space. */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Double) = Vec3(x * s, y * s, z * s)
    operator fun unaryMinus() = Vec3(-x, -y, -z)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length: Double get() = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val l = length
        return if (l < 1e-300) this else Vec3(x / l, y / l, z / l)
    }

    /** The image point this homogeneous vector names, or null when it lies at infinity. */
    fun toPoint(): Vec2? = if (abs(z) < 1e-12) null else Vec2(x / z, y / z)

    companion object {
        fun point(p: Vec2) = Vec3(p.x, p.y, 1.0)
    }
}

/**
 * A 3×3 matrix in row-major order, in double precision: homographies, camera rotations and
 * intrinsics. `m[r * 3 + c]`.
 */
class Mat3(val m: DoubleArray) {
    init {
        require(m.size == 9) { "Mat3 needs 9 values" }
    }

    operator fun get(r: Int, c: Int): Double = m[r * 3 + c]

    operator fun times(o: Mat3): Mat3 {
        val out = DoubleArray(9)
        for (r in 0 until 3) for (c in 0 until 3) {
            out[r * 3 + c] = m[r * 3] * o.m[c] + m[r * 3 + 1] * o.m[3 + c] + m[r * 3 + 2] * o.m[6 + c]
        }
        return Mat3(out)
    }

    operator fun times(v: Vec3): Vec3 = Vec3(
        m[0] * v.x + m[1] * v.y + m[2] * v.z,
        m[3] * v.x + m[4] * v.y + m[5] * v.z,
        m[6] * v.x + m[7] * v.y + m[8] * v.z,
    )

    /** Maps an image point; null when it goes to infinity (behind the virtual camera). */
    fun apply(p: Vec2): Vec2? = (this * Vec3.point(p)).toPoint()

    /** Like [apply] but also reports points that land behind the camera (w ≤ 0) as null. */
    fun applyFront(p: Vec2): Vec2? {
        val v = this * Vec3.point(p)
        return if (v.z <= 1e-12) null else Vec2(v.x / v.z, v.y / v.z)
    }

    fun transpose(): Mat3 = Mat3(doubleArrayOf(m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]))

    fun determinant(): Double =
        m[0] * (m[4] * m[8] - m[5] * m[7]) - m[1] * (m[3] * m[8] - m[5] * m[6]) + m[2] * (m[3] * m[7] - m[4] * m[6])

    fun inverse(): Mat3 {
        val det = determinant()
        require(abs(det) > 1e-300) { "Matrix is singular" }
        val d = 1.0 / det
        return Mat3(
            doubleArrayOf(
                (m[4] * m[8] - m[5] * m[7]) * d, (m[2] * m[7] - m[1] * m[8]) * d, (m[1] * m[5] - m[2] * m[4]) * d,
                (m[5] * m[6] - m[3] * m[8]) * d, (m[0] * m[8] - m[2] * m[6]) * d, (m[2] * m[3] - m[0] * m[5]) * d,
                (m[3] * m[7] - m[4] * m[6]) * d, (m[1] * m[6] - m[0] * m[7]) * d, (m[0] * m[4] - m[1] * m[3]) * d,
            ),
        )
    }

    /** Scales so the bottom-right entry is 1 (when it can be), which keeps homographies comparable. */
    fun normalized(): Mat3 {
        val s = m[8]
        if (abs(s) < 1e-15) return this
        return Mat3(DoubleArray(9) { m[it] / s })
    }

    /** Column-major floats for `glUniformMatrix3fv(..., transpose = false, ...)`. */
    fun toGlColumnMajor(): FloatArray = floatArrayOf(
        m[0].toFloat(), m[3].toFloat(), m[6].toFloat(),
        m[1].toFloat(), m[4].toFloat(), m[7].toFloat(),
        m[2].toFloat(), m[5].toFloat(), m[8].toFloat(),
    )

    override fun equals(other: Any?): Boolean = other is Mat3 && other.m.contentEquals(m)
    override fun hashCode(): Int = m.contentHashCode()
    override fun toString(): String = m.joinToString(prefix = "Mat3[", postfix = "]") { "%.6g".format(it) }

    companion object {
        val IDENTITY = Mat3(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0))

        fun translate(tx: Double, ty: Double) = Mat3(doubleArrayOf(1.0, 0.0, tx, 0.0, 1.0, ty, 0.0, 0.0, 1.0))
        fun scale(sx: Double, sy: Double) = Mat3(doubleArrayOf(sx, 0.0, 0.0, 0.0, sy, 0.0, 0.0, 0.0, 1.0))

        /** Rotation about the camera's x axis (tilting up and down), [a] in radians. */
        fun rotX(a: Double): Mat3 {
            val c = cos(a)
            val s = sin(a)
            return Mat3(doubleArrayOf(1.0, 0.0, 0.0, 0.0, c, -s, 0.0, s, c))
        }

        /** Rotation about the camera's y axis (turning left and right), [a] in radians. */
        fun rotY(a: Double): Mat3 {
            val c = cos(a)
            val s = sin(a)
            return Mat3(doubleArrayOf(c, 0.0, s, 0.0, 1.0, 0.0, -s, 0.0, c))
        }

        /** Rotation about the optical axis (roll); with y pointing down, positive turns clockwise on screen. */
        fun rotZ(a: Double): Mat3 {
            val c = cos(a)
            val s = sin(a)
            return Mat3(doubleArrayOf(c, -s, 0.0, s, c, 0.0, 0.0, 0.0, 1.0))
        }

        /** Rotation by [angle] radians about the unit [axis] (Rodrigues). */
        fun axisAngle(axis: Vec3, angle: Double): Mat3 {
            val a = axis.normalized()
            val c = cos(angle)
            val s = sin(angle)
            val t = 1 - c
            return Mat3(
                doubleArrayOf(
                    t * a.x * a.x + c, t * a.x * a.y - s * a.z, t * a.x * a.z + s * a.y,
                    t * a.x * a.y + s * a.z, t * a.y * a.y + c, t * a.y * a.z - s * a.x,
                    t * a.x * a.z - s * a.y, t * a.y * a.z + s * a.x, t * a.z * a.z + c,
                ),
            )
        }

        /**
         * The homography that maps the four [from] points onto the four [to] points (direct linear
         * transform, solved exactly with partial-pivot elimination). Null when three points are collinear.
         */
        fun fromQuad(from: List<Vec2>, to: List<Vec2>): Mat3? {
            require(from.size == 4 && to.size == 4) { "A homography needs four point pairs" }
            val a = Array(8) { DoubleArray(9) }
            for (i in 0 until 4) {
                val (x, y) = from[i]
                val (u, v) = to[i]
                a[2 * i] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, u)
                a[2 * i + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, v)
            }
            val h = LinearSolve.solve(a) ?: return null
            return Mat3(doubleArrayOf(h[0], h[1], h[2], h[3], h[4], h[5], h[6], h[7], 1.0))
        }
    }
}

/** Small dense solvers used by the geometry code. */
internal object LinearSolve {
    /** Solves an n×(n+1) augmented system in place; null when it is singular. */
    fun solve(aug: Array<DoubleArray>): DoubleArray? {
        val n = aug.size
        for (col in 0 until n) {
            var piv = col
            for (r in col + 1 until n) if (abs(aug[r][col]) > abs(aug[piv][col])) piv = r
            if (abs(aug[piv][col]) < 1e-12) return null
            val tmp = aug[piv]; aug[piv] = aug[col]; aug[col] = tmp
            for (r in 0 until n) {
                if (r == col) continue
                val f = aug[r][col] / aug[col][col]
                if (f == 0.0) continue
                for (c in col..n) aug[r][c] -= f * aug[col][c]
            }
        }
        return DoubleArray(n) { aug[it][n] / aug[it][it] }
    }

    /**
     * Eigen decomposition of a symmetric 3×3 matrix by Jacobi rotations. Returns eigenvalues in
     * ascending order with their unit eigenvectors.
     */
    fun symmetricEigen3(s: DoubleArray): Pair<DoubleArray, Array<Vec3>> {
        val a = s.copyOf()
        val v = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        repeat(50) {
            var off = abs(a[1]) + abs(a[2]) + abs(a[5])
            if (off < 1e-18) return@repeat
            for ((p, q) in listOf(0 to 1, 0 to 2, 1 to 2)) {
                val apq = a[p * 3 + q]
                if (abs(apq) < 1e-20) continue
                val app = a[p * 3 + p]
                val aqq = a[q * 3 + q]
                val theta = (aqq - app) / (2 * apq)
                val t = (if (theta >= 0) 1.0 else -1.0) / (abs(theta) + sqrt(theta * theta + 1))
                val c = 1 / sqrt(t * t + 1)
                val sn = t * c
                // Rotate rows and columns p, q of a.
                for (k in 0 until 3) {
                    val akp = a[k * 3 + p]
                    val akq = a[k * 3 + q]
                    a[k * 3 + p] = c * akp - sn * akq
                    a[k * 3 + q] = sn * akp + c * akq
                }
                for (k in 0 until 3) {
                    val apk = a[p * 3 + k]
                    val aqk = a[q * 3 + k]
                    a[p * 3 + k] = c * apk - sn * aqk
                    a[q * 3 + k] = sn * apk + c * aqk
                }
                for (k in 0 until 3) {
                    val vkp = v[k * 3 + p]
                    val vkq = v[k * 3 + q]
                    v[k * 3 + p] = c * vkp - sn * vkq
                    v[k * 3 + q] = sn * vkp + c * vkq
                }
                off = abs(a[1]) + abs(a[2]) + abs(a[5])
            }
        }
        val idx = listOf(0, 1, 2).sortedBy { a[it * 3 + it] }
        val values = DoubleArray(3) { a[idx[it] * 3 + idx[it]] }
        val vectors = Array(3) { i -> val c = idx[i]; Vec3(v[c], v[3 + c], v[6 + c]).normalized() }
        return values to vectors
    }
}

/** An axis-aligned rectangle in pixels or normalised units. */
data class RectD(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    val width: Double get() = right - left
    val height: Double get() = bottom - top
    val centerX: Double get() = (left + right) / 2
    val centerY: Double get() = (top + bottom) / 2
    val corners: List<Vec2> get() = listOf(Vec2(left, top), Vec2(right, top), Vec2(right, bottom), Vec2(left, bottom))

    fun contains(p: Vec2) = p.x in left..right && p.y in top..bottom

    companion object {
        fun centered(cx: Double, cy: Double, w: Double, h: Double) = RectD(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
    }
}

/** A closed polygon; used for the outline of the transformed photo. */
class Polygon(val points: List<Vec2>) {
    init {
        require(points.size >= 3) { "A polygon needs at least three points" }
    }

    /** Even-odd point-in-polygon test; points on the boundary count as inside. */
    fun contains(p: Vec2, eps: Double = 1e-9): Boolean {
        var inside = false
        var j = points.lastIndex
        for (i in points.indices) {
            val a = points[i]
            val b = points[j]
            if (distanceToSegment(p, a, b) <= eps) return true
            if ((a.y > p.y) != (b.y > p.y)) {
                val xCross = (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x
                if (p.x < xCross) inside = !inside
            }
            j = i
        }
        return inside
    }

    /** True when the whole rectangle lies inside (corners inside and no outline edge cuts through it). */
    fun containsRect(r: RectD, eps: Double = 1e-7): Boolean {
        if (r.corners.any { !contains(it, eps) }) return false
        val inner = RectD(r.left + eps, r.top + eps, r.right - eps, r.bottom - eps)
        if (inner.width <= 0 || inner.height <= 0) return true
        var j = points.lastIndex
        for (i in points.indices) {
            if (segmentHitsRect(points[j], points[i], inner)) return false
            j = i
        }
        return true
    }

    val bounds: RectD
        get() = RectD(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })

    companion object {
        fun distanceToSegment(p: Vec2, a: Vec2, b: Vec2): Double {
            val ab = b - a
            val len2 = ab.dot(ab)
            if (len2 < 1e-24) return (p - a).length
            val t = ((p - a).dot(ab) / len2).coerceIn(0.0, 1.0)
            return (p - (a + ab * t)).length
        }

        /** Liang–Barsky: does segment ab pass through the open rectangle [r]? */
        fun segmentHitsRect(a: Vec2, b: Vec2, r: RectD): Boolean {
            var t0 = 0.0
            var t1 = 1.0
            val dx = b.x - a.x
            val dy = b.y - a.y
            val p = doubleArrayOf(-dx, dx, -dy, dy)
            val q = doubleArrayOf(a.x - r.left, r.right - a.x, a.y - r.top, r.bottom - a.y)
            for (i in 0 until 4) {
                if (abs(p[i]) < 1e-15) {
                    if (q[i] < 0) return false
                } else {
                    val t = q[i] / p[i]
                    if (p[i] < 0) {
                        if (t > t1) return false
                        if (t > t0) t0 = t
                    } else {
                        if (t < t0) return false
                        if (t < t1) t1 = t
                    }
                }
            }
            return t1 - t0 > 1e-12
        }
    }
}

internal const val DEG = Math.PI / 180.0
