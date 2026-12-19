package com.presetcam.domain.geometry

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Which part of the crop box the user is dragging. */
enum class CropHandle { TOP_LEFT, TOP, TOP_RIGHT, RIGHT, BOTTOM_RIGHT, BOTTOM, BOTTOM_LEFT, LEFT }

/**
 * Crop box logic in frame pixels: the largest crop of a shape that fits the picture after
 * straighten and perspective, keeping the box inside while it is dragged or resized, and the
 * straighten-by-drawing-a-line tool. Pure geometry: the editor turns touches into calls.
 */
class CropSolver(private val transform: GeometryTransform) {
    private val frameW = transform.frameWidth.toDouble()
    private val frameH = transform.frameHeight.toDouble()
    private val frame = RectD(0.0, 0.0, frameW, frameH)
    private val outline: Polygon = transform.outline()
    private val constrain = transform.settings.constrainCrop

    /** Smallest crop side, in frame pixels. */
    val minSide: Double = max(32.0, min(frameW, frameH) * 0.02)

    /** True when [r] is a crop the settings allow (inside the frame, and inside the picture when constrained). */
    fun fits(r: RectD): Boolean {
        if (r.left < -EPS || r.top < -EPS || r.right > frameW + EPS || r.bottom > frameH + EPS) return false
        return !constrain || outline.containsRect(r)
    }

    /** Width ÷ height for [preset], using the turned photo's own shape for Original; null for Free. */
    fun ratioOf(preset: AspectPreset): Double? = preset.ratio(frameW, frameH)

    /**
     * The largest crop with width ÷ height = [ratio] (null keeps [current]'s shape) centred as
     * near [center] as the picture allows. When it cannot grow at [center], the centre is nudged
     * toward the room that is left, so a straightened photo keeps as much as Lightroom keeps.
     */
    fun largest(ratio: Double?, center: Vec2 = transform.pictureCenterInFrame(), current: RectD? = null): RectD {
        val a = ratio ?: current?.let { it.width / it.height } ?: (frameW / frameH)
        var c = Vec2(center.x.coerceIn(0.0, frameW), center.y.coerceIn(0.0, frameH))
        var best = growAt(c, a)
        // A few rounds of pattern search on the centre: move where the box can grow more.
        var step = min(frameW, frameH) * 0.05
        repeat(40) {
            var improved = false
            for ((dx, dy) in DIRECTIONS) {
                val nc = Vec2(c.x + dx * step, c.y + dy * step)
                val r = growAt(nc, a)
                if (r.width > best.width * (1 + 1e-6) && pullsTowards(nc, center, c)) {
                    best = r; c = nc; improved = true
                }
            }
            if (!improved) step /= 2
            if (step < 0.25) return best
        }
        return best
    }

    /** Only accept a centre move that is worth it: it must not drift far from where the user wanted it. */
    private fun pullsTowards(candidate: Vec2, wanted: Vec2, current: Vec2): Boolean {
        val limit = min(frameW, frameH) * 0.25
        return (candidate - wanted).length <= max(limit, (current - wanted).length)
    }

    /** Largest box of shape [a] centred exactly at [c] (binary search on its size). */
    private fun growAt(c: Vec2, a: Double): RectD {
        var lo = 0.0
        var hi = max(frameW, frameH) * 2
        // Width w, height w / a.
        repeat(50) {
            val mid = (lo + hi) / 2
            if (fits(RectD.centered(c.x, c.y, mid, mid / a))) lo = mid else hi = mid
        }
        return RectD.centered(c.x, c.y, lo, lo / a)
    }

    /** [r] made valid: shrunk about its centre (keeping its shape) and pulled inside if needed. */
    fun constrained(r: RectD): RectD {
        if (fits(r)) return r
        val a = r.width / r.height
        val inside = largest(a, Vec2(r.centerX, r.centerY))
        return if (inside.width <= r.width) inside else RectD.centered(inside.centerX, inside.centerY, r.width, r.height).let { if (fits(it)) it else inside }
    }

    /** Moves the crop by ([dx], [dy]) as far as it can go without leaving the picture. */
    fun moved(r: RectD, dx: Double, dy: Double): RectD {
        fun at(t: Double) = RectD(r.left + dx * t, r.top + dy * t, r.right + dx * t, r.bottom + dy * t)
        if (fits(at(1.0))) return at(1.0)
        if (!fits(r)) return constrained(at(1.0))
        // Slide along each axis separately so the box glides along an edge instead of sticking.
        var out = r
        for ((ax, ay) in listOf(dx to 0.0, 0.0 to dy)) {
            var lo = 0.0
            var hi = 1.0
            repeat(30) {
                val mid = (lo + hi) / 2
                val cand = RectD(out.left + ax * mid, out.top + ay * mid, out.right + ax * mid, out.bottom + ay * mid)
                if (fits(cand)) lo = mid else hi = mid
            }
            out = RectD(out.left + ax * lo, out.top + ay * lo, out.right + ax * lo, out.bottom + ay * lo)
        }
        return out
    }

    /**
     * Drags [handle] of [r] to [p] (frame pixels). The opposite corner or edge stays put; with a
     * [ratio] the box keeps its shape. The result never gets smaller than [minSide] and, when
     * constrained, stops at the picture's edge.
     */
    fun resized(r: RectD, handle: CropHandle, p: Vec2, ratio: Double?): RectD {
        val wanted = rawResize(r, handle, p, ratio)
        if (fits(wanted)) return wanted
        // Shrink back toward the original box until it fits.
        var lo = 0.0
        var hi = 1.0
        repeat(30) {
            val mid = (lo + hi) / 2
            if (fits(lerp(r, wanted, mid))) lo = mid else hi = mid
        }
        return if (fits(r)) lerp(r, wanted, lo) else constrained(wanted)
    }

    private fun lerp(a: RectD, b: RectD, t: Double) = RectD(
        a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t, a.right + (b.right - a.right) * t, a.bottom + (b.bottom - a.bottom) * t,
    )

    private fun rawResize(r: RectD, handle: CropHandle, p: Vec2, ratio: Double?): RectD {
        val m = minSide
        return when (handle) {
            CropHandle.TOP_LEFT, CropHandle.TOP_RIGHT, CropHandle.BOTTOM_LEFT, CropHandle.BOTTOM_RIGHT -> {
                val ax = if (handle == CropHandle.TOP_LEFT || handle == CropHandle.BOTTOM_LEFT) r.right else r.left
                val ay = if (handle == CropHandle.TOP_LEFT || handle == CropHandle.TOP_RIGHT) r.bottom else r.top
                val sxSign = if (ax == r.right) -1.0 else 1.0
                val sySign = if (ay == r.bottom) -1.0 else 1.0
                var w = max(m, (p.x - ax) * sxSign)
                var h = max(m, (p.y - ay) * sySign)
                if (ratio != null) {
                    // Follow whichever side the finger pulled further, in the box's own shape.
                    if (w / h > ratio) h = w / ratio else w = h * ratio
                    if (h < m) { h = m; w = m * ratio }
                    if (w < m) { w = m; h = m / ratio }
                }
                val l = if (sxSign > 0) ax else ax - w
                val t = if (sySign > 0) ay else ay - h
                RectD(l, t, l + w, t + h)
            }
            CropHandle.LEFT, CropHandle.RIGHT -> {
                val w = max(m, if (handle == CropHandle.RIGHT) p.x - r.left else r.right - p.x)
                val l = if (handle == CropHandle.RIGHT) r.left else r.right - w
                if (ratio == null) RectD(l, r.top, l + w, r.bottom) else {
                    val h = w / ratio
                    RectD(l, r.centerY - h / 2, l + w, r.centerY + h / 2)
                }
            }
            CropHandle.TOP, CropHandle.BOTTOM -> {
                val h = max(m, if (handle == CropHandle.BOTTOM) p.y - r.top else r.bottom - p.y)
                val t = if (handle == CropHandle.BOTTOM) r.top else r.bottom - h
                if (ratio == null) RectD(r.left, t, r.right, t + h) else {
                    val w = h * ratio
                    RectD(r.centerX - w / 2, t, r.centerX + w / 2, t + h)
                }
            }
        }
    }

    companion object {
        private const val EPS = 1e-6
        private val DIRECTIONS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1)

        /**
         * Settings with the crop refitted after straighten, perspective, Upright, a lens change or
         * an aspect change: the largest crop of the chosen shape, as Lightroom does when
         * "Constrain crop" is on. A Free crop keeps its current shape.
         */
        fun refit(settings: GeometrySettings, sourceWidth: Int, sourceHeight: Int, lens: LensModel = LensModel.identity(sourceWidth, sourceHeight)): GeometrySettings {
            // Without "Constrain crop" an untouched crop simply stays the whole frame.
            if (!settings.constrainCrop && settings.aspectPreset == AspectPreset.FREE && settings.crop.isFull) return settings
            val t = GeometryTransform(sourceWidth, sourceHeight, settings, lens)
            val solver = CropSolver(t)
            val current = t.cropRect
            val ratio = solver.ratioOf(settings.aspectPreset)
            val keepShape = settings.aspectPreset == AspectPreset.FREE && !settings.crop.isFull
            val target = when {
                ratio != null -> solver.largest(ratio)
                keepShape -> solver.largest(null, current = current)
                else -> solver.largest(t.frameWidth.toDouble() / t.frameHeight)
            }
            return settings.copy(crop = CropRect.fromPixels(target, t.frameWidth.toDouble(), t.frameHeight.toDouble()))
        }

        /**
         * Straighten by drawing along something that should be level or upright: [a] and [b] in
         * frame pixels of the picture as shown with [settings]. Returns the new straighten angle
         * (nearest of horizontal or vertical), within ±45°.
         */
        fun straightenFromLine(settings: GeometrySettings, sourceWidth: Int, sourceHeight: Int, a: Vec2, b: Vec2, lens: LensModel = LensModel.identity(sourceWidth, sourceHeight)): Float {
            val t0 = GeometryTransform(sourceWidth, sourceHeight, settings, lens)
            // The line in the picture itself, then re-measured after each correction (two rounds
            // are enough even with perspective applied).
            val sa = t0.frameToSource(a.x, a.y) ?: return settings.straighten
            val sb = t0.frameToSource(b.x, b.y) ?: return settings.straighten
            var s = settings.straighten.toDouble()
            repeat(3) {
                val t = GeometryTransform(sourceWidth, sourceHeight, settings.copy(straighten = s.toFloat()), lens)
                val fa = t.sourceToFrame(sa.x, sa.y) ?: return s.toFloat()
                val fb = t.sourceToFrame(sb.x, sb.y) ?: return s.toFloat()
                val ang = atan2(fb.y - fa.y, fb.x - fa.x) / DEG
                // Distance to the nearest multiple of 90°.
                val off = ang - (ang / 90.0).roundToInt() * 90.0
                if (abs(off) < 1e-4) return s.coerceIn(-45.0, 45.0).toFloat()
                s -= off
            }
            return s.coerceIn(-45.0, 45.0).toFloat()
        }
    }
}

/** Guide lines drawn over the crop box. */
enum class CropOverlay(val label: String) { THIRDS("Thirds"), GRID("Grid"), GOLDEN("Golden ratio"), DIAGONAL("Diagonal"), TRIANGLE("Triangle"), NONE("None") }

object CropGuides {
    private const val PHI = 1.6180339887498949

    /** Segments in crop-normalised coordinates (0..1), [w] × [h] being the crop's size for the shapes that need it. */
    fun lines(overlay: CropOverlay, w: Double = 1.0, h: Double = 1.0, gridCount: Int = 8): List<Pair<Vec2, Vec2>> = when (overlay) {
        CropOverlay.NONE -> emptyList()
        CropOverlay.THIRDS -> grid(listOf(1.0 / 3, 2.0 / 3))
        CropOverlay.GRID -> grid((1 until gridCount).map { it.toDouble() / gridCount })
        CropOverlay.GOLDEN -> {
            val a = 1 / (1 + PHI)
            grid(listOf(a, 1 - a))
        }
        CropOverlay.DIAGONAL -> {
            // 45° lines from each corner (Lightroom's "diagonal"), in the crop's own proportions.
            val s = min(w, h)
            val dx = s / w
            val dy = s / h
            listOf(
                Vec2(0.0, 0.0) to Vec2(dx, dy), Vec2(1.0, 0.0) to Vec2(1 - dx, dy),
                Vec2(0.0, 1.0) to Vec2(dx, 1 - dy), Vec2(1.0, 1.0) to Vec2(1 - dx, 1 - dy),
            )
        }
        CropOverlay.TRIANGLE -> {
            // Main diagonal plus perpendiculars from the other two corners.
            val d = Vec2(w, h)
            val len2 = d.dot(d)
            fun foot(p: Vec2): Vec2 { val t = p.dot(d) / len2; return Vec2(d.x * t / w, d.y * t / h) }
            listOf(Vec2(0.0, 0.0) to Vec2(1.0, 1.0), Vec2(1.0, 0.0) to foot(Vec2(w, 0.0)), Vec2(0.0, 1.0) to foot(Vec2(0.0, h)))
        }
    }

    private fun grid(at: List<Double>): List<Pair<Vec2, Vec2>> =
        at.map { Vec2(it, 0.0) to Vec2(it, 1.0) } + at.map { Vec2(0.0, it) to Vec2(1.0, it) }
}
