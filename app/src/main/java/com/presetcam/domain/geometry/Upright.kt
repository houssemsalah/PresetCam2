package com.presetcam.domain.geometry

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** What Upright decided for one mode: the virtual camera rotation, in degrees. */
data class UprightResult(
    val mode: UprightMode,
    val pitch: Double,
    val yaw: Double,
    val roll: Double,
    /** 0..1: how much line evidence backs this result. */
    val confidence: Double,
    /** True when the mode could not be done as asked and a gentler one was used (Vertical → Level). */
    val fellBack: Boolean = false,
    val note: String = "",
) {
    val isNoChange: Boolean get() = abs(pitch) < 0.05 && abs(yaw) < 0.05 && abs(roll) < 0.05

    /**
     * Settings with this result applied: Upright angles stored, straighten cleared (Upright
     * levels the photo itself), perspective sliders kept as the user's extra tweak.
     */
    fun applyTo(s: GeometrySettings): GeometrySettings = s.copy(
        upright = mode,
        uprightPitch = pitch.toFloat(),
        uprightYaw = yaw.toFloat(),
        uprightRoll = roll.toFloat(),
        straighten = 0f,
    ).clamped()
}

/**
 * Upright: finds the vertical and horizontal vanishing points from straight edges and turns the
 * virtual camera so verticals stand straight (and, for Full, horizontals run level), like
 * Lightroom's Upright and the iPhone/Samsung auto-perspective.
 *
 * Works in camera space: every segment defines the plane through the camera centre that
 * contains it; a vanishing direction is the direction lying in all those planes (smallest
 * eigenvector of Σ w n nᵀ), found robustly with RANSAC.
 */
class UprightAnalysis private constructor(
    val frameWidth: Int,
    val frameHeight: Int,
    val focalPixels: Double,
    /** Segments in turned pixels (lens corrected) that the analysis used. */
    val segments: List<LineSegment>,
    /** Vertical vanishing direction in camera space (y down), or null when the photo has too few verticals. */
    val vertical: Vec3?,
    val verticalSupport: Double,
    /** Main horizontal vanishing direction, at right angles to [vertical] when that is known. */
    val horizontal: Vec3?,
    val horizontalSupport: Double,
    /** Roll from the level lines alone (degrees), and how strongly they agree. */
    val levelRoll: Double?,
    val levelSupport: Double,
) {
    /** The result for [mode] (Guided needs [guidedResult] instead). */
    fun resultFor(mode: UprightMode): UprightResult = when (mode) {
        UprightMode.OFF -> UprightResult(mode, 0.0, 0.0, 0.0, 1.0)
        UprightMode.LEVEL -> level()
        UprightMode.VERTICAL -> vertical(full = false)
        UprightMode.FULL -> vertical(full = true)
        UprightMode.AUTO -> auto()
        UprightMode.GUIDED -> UprightResult(mode, 0.0, 0.0, 0.0, 0.0, note = "Draw guides")
    }

    private fun level(): UprightResult {
        val roll = levelRoll
        if (roll != null && levelSupport >= MIN_LEVEL_SUPPORT) return UprightResult(UprightMode.LEVEL, 0.0, 0.0, roll, conf(levelSupport))
        // No clear level lines: use the vertical vanishing point's roll if there is one.
        val v = vertical
        if (v != null && verticalSupport >= MIN_VP_SUPPORT) {
            val (r, _) = rollPitchFor(v)
            return UprightResult(UprightMode.LEVEL, 0.0, 0.0, r, conf(verticalSupport))
        }
        return UprightResult(UprightMode.LEVEL, 0.0, 0.0, 0.0, 0.0, note = "No straight lines found")
    }

    private fun vertical(full: Boolean): UprightResult {
        val mode = if (full) UprightMode.FULL else UprightMode.VERTICAL
        val v = vertical
        if (v == null || verticalSupport < MIN_VP_SUPPORT) {
            val l = level()
            return l.copy(mode = mode, fellBack = true, note = "Not enough vertical lines; levelled only")
        }
        val (roll, pitch) = rollPitchFor(v)
        var yaw = 0.0
        var c = conf(verticalSupport)
        var note = ""
        if (full) {
            val h = horizontal
            if (h != null && horizontalSupport >= MIN_VP_SUPPORT) {
                yaw = yawFor(h, roll, pitch)
                c = min(c, conf(horizontalSupport))
            } else {
                note = "Not enough horizontal lines; verticals only"
            }
        }
        return UprightResult(mode, clampAngle(pitch), clampAngle(yaw), roll.coerceIn(-45.0, 45.0), c, note = note)
    }

    /**
     * Auto: level, plus most of the vertical correction. Fully parallel verticals on a tall
     * building look top-heavy, so strong tilts are only partly corrected (as photographers and
     * Lightroom's Auto do); small tilts are fixed completely. No sideways correction.
     */
    private fun auto(): UprightResult {
        val v = vertical
        if (v == null || verticalSupport < MIN_VP_SUPPORT) return level().copy(mode = UprightMode.AUTO)
        val (roll, pitch) = rollPitchFor(v)
        val p = abs(pitch)
        val damped = if (p <= AUTO_FULL_BELOW) p else min(AUTO_MAX, AUTO_FULL_BELOW + (p - AUTO_FULL_BELOW) * AUTO_SLOPE)
        return UprightResult(UprightMode.AUTO, damped * sign(pitch), 0.0, roll, conf(verticalSupport))
    }

    private fun conf(support: Double) = (support / (MIN_VP_SUPPORT * 4)).coerceIn(0.0, 1.0)

    /**
     * Focal length (35 mm equivalent) implied by two vanishing points at right angles, when both
     * are well inside the picture's reach; null otherwise. Useful when EXIF has no focal length.
     */
    fun estimatedFocal35mm(): Double? {
        val v = vertical ?: return null
        val h = horizontal ?: return null
        if (abs(v.z) < 1e-3 || abs(h.z) < 1e-3) return null
        val f = focalPixels
        val v1 = Vec2(v.x / v.z * f, v.y / v.z * f)
        val v2 = Vec2(h.x / h.z * f, h.y / h.z * f)
        val f2 = -v1.dot(v2)
        if (f2 <= 0) return null
        val fp = sqrt(f2)
        val f35 = fp / hypot(frameWidth.toDouble(), frameHeight.toDouble()) * GeometryTransform.FULL_FRAME_DIAGONAL_MM
        return f35.takeIf { it in 10.0..250.0 }
    }

    companion object {
        /** Total segment length (as a fraction of the frame's width + height) needed to trust a vanishing point. */
        const val MIN_VP_SUPPORT = 0.35
        const val MIN_LEVEL_SUPPORT = 0.2
        const val AUTO_FULL_BELOW = 8.0
        const val AUTO_SLOPE = 0.6
        const val AUTO_MAX = 22.0

        private const val VERTICAL_CLASS_DEG = 30.0
        private const val HORIZONTAL_CLASS_DEG = 30.0
        private const val INLIER_DEG = 1.0

        /**
         * Analyses a photo: [luma] is a grey version of the photo as stored ([lumaWidth] ×
         * [lumaHeight], any size, usually a ~1200 px preview); the photo itself is
         * [sourceWidth] × [sourceHeight]. Lines are measured after lens correction and the
         * quarter turns/flips in [settings], but before any perspective or straighten.
         */
        fun analyze(
            luma: FloatArray,
            lumaWidth: Int,
            lumaHeight: Int,
            sourceWidth: Int,
            sourceHeight: Int,
            settings: GeometrySettings,
            lens: LensModel = LensModel.identity(sourceWidth, sourceHeight),
        ): UprightAnalysis {
            val raw = LineSegmentDetector.detect(luma, lumaWidth, lumaHeight)
            val sx = sourceWidth.toDouble() / lumaWidth
            val sy = sourceHeight.toDouble() / lumaHeight
            val measure = GeometrySettings(
                quarterTurns = settings.quarterTurns, flipHorizontal = settings.flipHorizontal, flipVertical = settings.flipVertical,
                focal35mm = settings.focal35mm, lens = settings.lens,
            )
            val base = GeometryTransform(sourceWidth, sourceHeight, measure, lens)
            val turned = raw.mapNotNull { seg -> seg.map { p -> base.sourceToTurned(p.x * sx, p.y * sy) } }
            return fromSegments(turned, base.frameWidth, base.frameHeight, base.focalPixels)
        }

        /** The analysis for segments already in turned pixels of a [width] × [height] frame. */
        fun fromSegments(segments: List<LineSegment>, width: Int, height: Int, focalPixels: Double): UprightAnalysis {
            val cx = width / 2.0
            val cy = height / 2.0
            val norm = (width + height).toDouble()
            val lines = segments.filter { it.length > 1.0 }.map { s ->
                val a = Vec3((s.x1 - cx) / focalPixels, (s.y1 - cy) / focalPixels, 1.0)
                val b = Vec3((s.x2 - cx) / focalPixels, (s.y2 - cy) / focalPixels, 1.0)
                CamLine(s, a.cross(b).normalized(), s.length / norm)
            }
            val vCand = lines.filter { abs(it.seg.angle - 90.0) < VERTICAL_CLASS_DEG }
            val hCand = lines.filter { it.seg.angle < HORIZONTAL_CLASS_DEG || it.seg.angle > 180 - HORIZONTAL_CLASS_DEG }

            val vFit = fitDirection(vCand, null) { d -> abs(d.y) >= 0.6 }
            val vDir = vFit?.first?.let { if (it.y < 0) -it else it }
            val hFit = fitDirection(hCand, vDir.takeIf { (vFit?.second ?: 0.0) >= MIN_VP_SUPPORT }) { d -> abs(d.x) >= 0.5 }
            val hDir = hFit?.first?.let { if (it.x < 0) -it else it }
            val (lr, ls) = levelFrom(vCand, hCand, width, height)
            return UprightAnalysis(width, height, focalPixels, segments, vDir, vFit?.second ?: 0.0, hDir, hFit?.second ?: 0.0, lr, ls)
        }

        /**
         * Guided Upright from 1–4 lines the user drew (normalised 0..1 coordinates of the turned,
         * lens-corrected photo). Two verticals fix the verticals; two horizontals fix the
         * horizontals; a single line only levels.
         */
        fun guided(guides: List<GuideLine>, width: Int, height: Int, focalPixels: Double): UprightResult {
            val segs = guides.map { LineSegment(it.x1 * width.toDouble(), it.y1 * height.toDouble(), it.x2 * width.toDouble(), it.y2 * height.toDouble()) }
                .filter { it.length > 2.0 }
            if (segs.isEmpty()) return UprightResult(UprightMode.GUIDED, 0.0, 0.0, 0.0, 0.0, note = "Draw guides")
            val cx = width / 2.0
            val cy = height / 2.0
            fun n(s: LineSegment): Vec3 = Vec3((s.x1 - cx) / focalPixels, (s.y1 - cy) / focalPixels, 1.0)
                .cross(Vec3((s.x2 - cx) / focalPixels, (s.y2 - cy) / focalPixels, 1.0)).normalized()
            val verts = segs.filter { abs(it.angle - 90.0) < 45.0 }
            val hors = segs.filter { abs(it.angle - 90.0) >= 45.0 }
            var roll = 0.0
            var pitch = 0.0
            var yaw = 0.0
            var vDir: Vec3? = null
            if (verts.size >= 2) {
                vDir = n(verts[0]).cross(n(verts[1])).normalized().let { if (it.y < 0) -it else it }
                val (r, p) = rollPitchFor(vDir)
                roll = r; pitch = p
            } else if (verts.size == 1) {
                roll = 90.0 - verts[0].angle
            }
            if (hors.size >= 2 || (hors.size == 1 && vDir != null)) {
                val hDir = if (vDir != null) {
                    if (hors.size >= 2) {
                        // Least squares direction at right angles to the verticals.
                        fitPerpendicular(hors.map { CamLine(it, n(it), 1.0) }, vDir)
                    } else n(hors[0]).cross(vDir).normalized()
                } else n(hors[0]).cross(n(hors[1])).normalized()
                val h = if (hDir.x < 0) -hDir else hDir
                if (vDir == null) {
                    // Horizontals alone: level them and remove the sideways turn.
                    roll = -atan2(h.y, h.x) / DEG
                    yaw = atan2(h.z, hypot(h.x, h.y)) / DEG
                } else {
                    yaw = yawFor(h, roll, pitch)
                }
            } else if (hors.size == 1 && vDir == null && verts.isEmpty()) {
                val a = hors[0].angle
                roll = -(if (a > 90) a - 180 else a)
            }
            return UprightResult(UprightMode.GUIDED, clampAngle(pitch), clampAngle(yaw), roll.coerceIn(-45.0, 45.0), 1.0)
        }

        private data class CamLine(val seg: LineSegment, val n: Vec3, val w: Double)

        /** Roll then pitch (degrees) that turn vanishing direction [d] straight down the y axis. */
        internal fun rollPitchFor(d: Vec3): Pair<Double, Double> {
            val v = if (d.y < 0) -d else d
            val roll = atan2(v.x, v.y)
            val pitch = atan2(-v.z, hypot(v.x, v.y))
            return roll / DEG to pitch / DEG
        }

        /** Yaw (degrees) that brings horizontal direction [h] onto the x axis after [roll] and [pitch]. */
        internal fun yawFor(h: Vec3, roll: Double, pitch: Double): Double {
            var hp = Mat3.rotX(pitch * DEG) * (Mat3.rotZ(roll * DEG) * h)
            if (hp.x < 0) hp = -hp
            return -atan2(-hp.z, hp.x) / DEG
        }

        private fun clampAngle(a: Double) = a.coerceIn(-GeometrySettings.MAX_UPRIGHT_DEG.toDouble(), GeometrySettings.MAX_UPRIGHT_DEG.toDouble())

        /**
         * RANSAC for a direction lying in the planes of [lines]; when [perpendicularTo] is given
         * the direction is also kept at right angles to it. Returns the direction and its support
         * (summed weight of agreeing lines), or null.
         */
        private fun fitDirection(lines: List<CamLine>, perpendicularTo: Vec3?, plausible: (Vec3) -> Boolean): Pair<Vec3, Double>? {
            if (lines.size < 2 && perpendicularTo == null) return null
            if (lines.isEmpty()) return null
            val thr = sin(INLIER_DEG * DEG)
            val rnd = Random(0x5EED)
            val cumulative = DoubleArray(lines.size)
            var acc = 0.0
            for (i in lines.indices) { acc += lines[i].w; cumulative[i] = acc }
            fun pick(): Int {
                val r = rnd.nextDouble() * acc
                var lo = 0
                var hi = lines.lastIndex
                while (lo < hi) { val m = (lo + hi) / 2; if (cumulative[m] < r) lo = m + 1 else hi = m }
                return lo
            }
            var best: Vec3? = null
            var bestScore = 0.0
            val iterations = if (perpendicularTo != null) min(300, lines.size * 3) else 600
            repeat(iterations) {
                val d = if (perpendicularTo != null) {
                    lines[pick()].n.cross(perpendicularTo).normalized()
                } else {
                    val i = pick()
                    var j = pick()
                    var guard = 0
                    while (j == i && guard++ < 10) j = pick()
                    if (i == j) return@repeat
                    lines[i].n.cross(lines[j].n)
                }
                if (d.length < 1e-9) return@repeat
                val dn = d.normalized()
                if (!plausible(dn)) return@repeat
                var score = 0.0
                for (l in lines) if (abs(l.n.dot(dn)) < thr) score += l.w
                if (score > bestScore) { bestScore = score; best = dn }
            }
            var d = best ?: return null
            // Refine on inliers (twice: the inlier set can change once).
            repeat(2) {
                val inl = lines.filter { abs(it.n.dot(d)) < thr * 2 }
                if (inl.size < 2 && perpendicularTo == null) return@repeat
                if (inl.isEmpty()) return@repeat
                d = if (perpendicularTo != null) fitPerpendicular(inl, perpendicularTo) else smallestEigen(inl)
                if (!plausible(d)) d = best!!
            }
            val inliers = lines.filter { abs(it.n.dot(d)) < thr }
            val support = inliers.sumOf { it.w }
            // Lines must come from different directions in camera space, or the point is guesswork.
            if (perpendicularTo == null) {
                var spread = 0.0
                for (a in inliers) for (b in inliers) spread = max(spread, asin(min(1.0, a.n.cross(b.n).length)))
                if (spread < 2 * DEG) return null
            }
            return d to support
        }

        private fun smallestEigen(lines: List<CamLine>): Vec3 {
            val m = DoubleArray(9)
            for (l in lines) {
                val n = l.n
                val w = l.w
                m[0] += w * n.x * n.x; m[1] += w * n.x * n.y; m[2] += w * n.x * n.z
                m[4] += w * n.y * n.y; m[5] += w * n.y * n.z; m[8] += w * n.z * n.z
            }
            m[3] = m[1]; m[6] = m[2]; m[7] = m[5]
            return LinearSolve.symmetricEigen3(m).second[0]
        }

        /** Direction at right angles to [p] that best lies in all line planes (2×2 eigenproblem). */
        private fun fitPerpendicular(lines: List<CamLine>, p: Vec3): Vec3 {
            val pn = p.normalized()
            val seed = if (abs(pn.x) < 0.9) Vec3(1.0, 0.0, 0.0) else Vec3(0.0, 0.0, 1.0)
            val e1 = seed.minus(pn * seed.dot(pn)).normalized()
            val e2 = pn.cross(e1).normalized()
            var a = 0.0
            var b = 0.0
            var c = 0.0
            for (l in lines) {
                val u = l.n.dot(e1)
                val v = l.n.dot(e2)
                a += l.w * u * u; b += l.w * u * v; c += l.w * v * v
            }
            // Minimise [cos t, sin t] Q [cos t, sin t]ᵀ with Q = [[a, b], [b, c]].
            val t = 0.5 * atan2(2 * b, a - c) + Math.PI / 2
            return (e1 * kotlin.math.cos(t) + e2 * kotlin.math.sin(t)).normalized()
        }

        /**
         * Roll from line angles alone: a weighted mode of how far near-verticals lean from 90°
         * and near-horizontals from 0°. Lines near the middle count more, because perspective
         * tilts lines near the edges even in a level photo.
         */
        private fun levelFrom(vs: List<CamLine>, hs: List<CamLine>, width: Int, height: Int): Pair<Double?, Double> {
            val devs = ArrayList<Pair<Double, Double>>()
            for (l in vs) {
                val off = abs(l.seg.midX - width / 2.0) / (width / 2.0)
                devs += (l.seg.angle - 90.0) to l.w * (1 - off).coerceAtLeast(0.0).let { it * it }
            }
            for (l in hs) {
                val a = l.seg.angle.let { if (it > 90) it - 180 else it }
                val off = abs(l.seg.midY - height / 2.0) / (height / 2.0)
                devs += a to l.w * (1 - off).coerceAtLeast(0.0).let { it * it }
            }
            if (devs.isEmpty()) return null to 0.0
            // Kernel density mode, 0.05° steps, σ = 0.4°.
            var bestA = 0.0
            var bestD = -1.0
            var a = -30.0
            val inv = 1 / (2 * 0.4 * 0.4)
            while (a <= 30.0) {
                var d = 0.0
                for ((x, w) in devs) { val e = x - a; if (abs(e) < 2.0) d += w * exp(-e * e * inv) }
                if (d > bestD) { bestD = d; bestA = a }
                a += 0.05
            }
            // Refine as the weighted mean of nearby deviations.
            var sw = 0.0
            var sa = 0.0
            for ((x, w) in devs) if (abs(x - bestA) < 0.8) { sw += w; sa += w * x }
            if (sw <= 0) return null to 0.0
            return -(sa / sw) to sw
        }
    }
}
