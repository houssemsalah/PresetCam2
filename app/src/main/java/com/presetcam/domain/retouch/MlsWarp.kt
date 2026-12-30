package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One control point of a warp: the content at [from] ends up at [to]. An anchor has from == to. */
data class Handle(val from: Pt, val to: Pt) {
    companion object {
        fun anchor(p: Pt): Handle = Handle(p, p)
    }
}

/**
 * Landmark-driven image warping with similarity Moving Least Squares (Schaefer, McPhail and
 * Warren, "Image Deformation Using Moving Least Squares", SIGGRAPH 2006). Each point of the
 * result is mapped back to the photo by the best similarity transform (rotation, uniform scale,
 * shift) of the handles, weighted by how near they are. Similarity maps keep local shapes (an eye
 * stays an eye, a nostril stays round), which is why face apps use them for reshaping.
 *
 * The map is backward (result -> photo, the handles reversed), so every result pixel is sampled
 * exactly once with no holes. It is solved on a coarse grid and interpolated, so a full-size crop
 * costs a few milliseconds of maths plus one bilinear sample per pixel.
 */
object MlsWarp {
    /** Where each result pixel samples the photo, solved on a grid every [step] pixels. */
    class Field internal constructor(
        val width: Int,
        val height: Int,
        val step: Int,
        private val gw: Int,
        private val gh: Int,
        private val dx: FloatArray,
        private val dy: FloatArray,
    ) {
        /** Largest movement anywhere in the field, in pixels. */
        val maxMove: Float = dx.indices.maxOfOrNull { sqrt(dx[it] * dx[it] + dy[it] * dy[it]) } ?: 0f

        val isIdentity: Boolean get() = maxMove < MIN_MOVE

        /** The photo position the result pixel ([x], [y]) takes its colour from. */
        fun source(x: Float, y: Float): Pt {
            val d = displacement(x, y)
            return Pt(x + d.x, y + d.y)
        }

        /** Backward displacement at ([x], [y]), bilinear on the grid. */
        fun displacement(x: Float, y: Float): Pt {
            val gx = (x / step).coerceIn(0f, gw - 1f)
            val gy = (y / step).coerceIn(0f, gh - 1f)
            val x0 = min(gw - 2, floor(gx).toInt()).coerceAtLeast(0)
            val y0 = min(gh - 2, floor(gy).toInt()).coerceAtLeast(0)
            val fx = gx - x0
            val fy = gy - y0
            val i = y0 * gw + x0
            fun lerp(a: FloatArray): Float {
                val top = a[i] + (a[i + 1] - a[i]) * fx
                val bottom = a[i + gw] + (a[i + gw + 1] - a[i + gw]) * fx
                return top + (bottom - top) * fy
            }
            return Pt(lerp(dx), lerp(dy))
        }
    }

    /**
     * A warp of a [width] x [height] crop that moves every [Handle.from] to [Handle.to]. Anchors
     * are added along the crop's border, and the movement fades to nothing over [fadeMargin]
     * pixels from it, so the crop blends back into the photo without a seam.
     */
    fun field(width: Int, height: Int, handles: List<Handle>, step: Int, fadeMargin: Float): Field {
        require(width >= 2 && height >= 2) { "Crop too small to warp" }
        val s = step.coerceAtLeast(2)
        val gw = ceil((width - 1f) / s).toInt() + 2
        val gh = ceil((height - 1f) / s).toInt() + 2
        val all = handles + borderAnchors(width, height)
        // Backward: the result positions are the MLS "p" points, the photo positions the "q" points.
        val px = FloatArray(all.size) { all[it].to.x }
        val py = FloatArray(all.size) { all[it].to.y }
        val qx = FloatArray(all.size) { all[it].from.x }
        val qy = FloatArray(all.size) { all[it].from.y }
        val dx = FloatArray(gw * gh)
        val dy = FloatArray(gw * gh)
        val w = FloatArray(all.size)
        val margin = fadeMargin.coerceAtLeast(1f)
        for (j in 0 until gh) {
            for (i in 0 until gw) {
                val vx = min(i * s, width - 1).toFloat()
                val vy = min(j * s, height - 1).toFloat()
                val edge = min(min(vx, width - 1 - vx), min(vy, height - 1 - vy))
                val fade = Raster.smoothstep(0f, margin, edge)
                if (fade <= 0f) continue
                val src = solve(vx, vy, px, py, qx, qy, w)
                dx[j * gw + i] = (src.x - vx) * fade
                dy[j * gw + i] = (src.y - vy) * fade
            }
        }
        return Field(width, height, s, gw, gh, dx, dy)
    }

    /** Similarity MLS at one point: the photo position for the result point ([vx], [vy]). */
    private fun solve(vx: Float, vy: Float, px: FloatArray, py: FloatArray, qx: FloatArray, qy: FloatArray, w: FloatArray): Pt {
        var sw = 0f
        var psx = 0f
        var psy = 0f
        var qsx = 0f
        var qsy = 0f
        for (k in px.indices) {
            val ex = px[k] - vx
            val ey = py[k] - vy
            val d2 = ex * ex + ey * ey
            if (d2 < 1e-6f) return Pt(qx[k], qy[k])
            val wk = 1f / d2
            w[k] = wk
            sw += wk
            psx += wk * px[k]
            psy += wk * py[k]
            qsx += wk * qx[k]
            qsy += wk * qy[k]
        }
        psx /= sw
        psy /= sw
        qsx /= sw
        qsy /= sw
        // Complex form: M = sum w q^ conj(p^) / sum w |p^|^2, f(v) = M (v - p*) + q*.
        var mr = 0f
        var mi = 0f
        var mu = 0f
        for (k in px.indices) {
            val ax = px[k] - psx
            val ay = py[k] - psy
            val bx = qx[k] - qsx
            val by = qy[k] - qsy
            mr += w[k] * (bx * ax + by * ay)
            mi += w[k] * (by * ax - bx * ay)
            mu += w[k] * (ax * ax + ay * ay)
        }
        if (mu < 1e-9f) return Pt(vx + (qsx - psx), vy + (qsy - psy))
        mr /= mu
        mi /= mu
        val rx = vx - psx
        val ry = vy - psy
        return Pt(mr * rx - mi * ry + qsx, mi * rx + mr * ry + qsy)
    }

    /** A field from any smooth backward displacement [at] (result pixel -> photo offset). */
    fun sampled(width: Int, height: Int, step: Int, at: (Float, Float) -> Pt): Field {
        val s = max(1, step)
        val gw = ceil((width - 1f) / s).toInt() + 2
        val gh = ceil((height - 1f) / s).toInt() + 2
        val dx = FloatArray(gw * gh)
        val dy = FloatArray(gw * gh)
        for (j in 0 until gh) for (i in 0 until gw) {
            val d = at((i * s).toFloat(), (j * s).toFloat())
            dx[j * gw + i] = d.x
            dy[j * gw + i] = d.y
        }
        return Field(width, height, s, gw, gh, dx, dy)
    }

    private fun borderAnchors(width: Int, height: Int): List<Handle> {
        val out = mutableListOf<Handle>()
        val n = BORDER_ANCHORS
        for (k in 0..n) {
            val t = k / n.toFloat()
            out += Handle.anchor(Pt(t * (width - 1), 0f))
            out += Handle.anchor(Pt(t * (width - 1), height - 1f))
            if (k in 1 until n) {
                out += Handle.anchor(Pt(0f, t * (height - 1)))
                out += Handle.anchor(Pt(width - 1f, t * (height - 1)))
            }
        }
        return out
    }

    /** Grid spacing for a face [faceWidth] pixels wide: fine enough that the grid never shows. */
    fun stepFor(faceWidth: Float): Int = max(2, (faceWidth / GRID_PER_FACE).roundToInt())

    const val MIN_MOVE: Float = 0.05f
    private const val BORDER_ANCHORS = 6
    private const val GRID_PER_FACE = 64f
}

/**
 * Background Lock: a reshape moves the person and never the wall behind them, so door frames,
 * tiles and horizons stay straight while a face or waist is slimmed.
 *
 * The warped photo is laid over the unwarped one through the warped [subject] mask. Where the
 * person got smaller, the strip they used to cover is filled with the background just beside it,
 * mirrored across their old outline, which keeps the background's own texture and lines instead
 * of a smear. With no subject mask the whole crop is warped, the way older face apps did it.
 */
object BackgroundLock {
    private const val ROWS_PER_BAND = 16

    /** Warps [image] in place by [field]; [subject] is 0..1 person coverage of the unwarped crop. */
    fun warp(image: RgbImage, field: MlsWarp.Field, subject: Plane?) {
        require(field.width == image.width && field.height == image.height) { "Field and image sizes differ" }
        if (field.isIdentity) return
        val w = image.width
        val h = image.height
        val src = image.channels.map { it.copy() }
        val reach = max(4, (field.maxMove * 3f).roundToInt() + EDGE_PAD)
        val edge = subject?.let { EdgeIndex(it, reach) }
        val calm = subject?.let { BackgroundTone(src, it, max(3, (field.maxMove * CALM_SPAN).roundToInt())) }
        // Rows are independent (each writes only its own pixels and reads the copied source), so
        // bands of rows run on all cores; the result is the same as one pass.
        val bands = (h + ROWS_PER_BAND - 1) / ROWS_PER_BAND
        java.util.stream.IntStream.range(0, bands).parallel().forEach { band ->
            val moved = Sharp()
            val back = Sharp()
            for (y in band * ROWS_PER_BAND until min(h, (band + 1) * ROWS_PER_BAND)) {
                for (x in 0 until w) {
                    val i = y * w + x
                    val d = field.displacement(x.toFloat(), y.toFloat())
                    if (abs(d.x) < MlsWarp.MIN_MOVE && abs(d.y) < MlsWarp.MIN_MOVE) continue
                    val sx = x + d.x
                    val sy = y + d.y
                    if (subject == null || edge == null) {
                        moved.at(sx, sy, w, h)
                        for (c in 0 until 3) image.channels[c].values[i] = moved.read(src[c])
                        continue
                    }
                    val m = subject.values[i]
                    val mw = subject.sample(sx, sy)
                    if (m < SUBJECT_MIN && mw < SUBJECT_MIN) continue
                    // Background seen here once the person has moved: the original pixel if it was
                    // background, otherwise the background mirrored across the old outline.
                    var bx = x.toFloat()
                    var by = y.toFloat()
                    val revealed = mw < SUBJECT_FULL && m >= 0.5f
                    if (revealed) {
                        val mirror = edge.mirror(x.toFloat(), y.toFloat(), subject)
                        bx = mirror.x
                        by = mirror.y
                    }
                    if (mw > 0f) moved.at(sx, sy, w, h)
                    if (mw < SUBJECT_FULL) back.at(bx, by, w, h)
                    for (c in 0 until 3) {
                        val warped = if (mw > 0f) moved.read(src[c]) else 0f
                        val behind = when {
                            mw >= SUBJECT_FULL -> 0f
                            revealed && calm != null -> calm.fill(c, bx, by, back.read(src[c]))
                            else -> back.read(src[c])
                        }
                        image.channels[c].values[i] = warped * mw + behind * (1f - mw)
                    }
                }
            }
        }
    }

    /**
     * Lanczos-3 sampling, kept within the four nearest pixels so edges get no halo. A bilinear
     * sample averages neighbours wherever the move is fractional, which is almost everywhere in
     * a warp: on photo-like detail it was 23-31% off the exact shifted image, and every reshape
     * tool softened the face it moved (Head 50 looked out of focus next to the original). This
     * sample is 5-6% off; Catmull-Rom was 9-11%. The weights depend only on where the point
     * falls between pixels, so they come from a table and are shared by the three channels.
     */
    internal class Sharp {
        private val wx = FloatArray(6)
        private val wy = FloatArray(6)
        private var ix = 0
        private var iy = 0
        private var exact = false

        /** Places the sample at ([x], [y]) in a [w] by [h] picture. */
        fun at(x: Float, y: Float, w: Int, h: Int) {
            val cx = x.coerceIn(0f, (w - 1).toFloat())
            val cy = y.coerceIn(0f, (h - 1).toFloat())
            ix = cx.toInt()
            iy = cy.toInt()
            val fx = cx - ix
            val fy = cy - iy
            exact = fx < 1e-4f && fy < 1e-4f
            if (exact) return
            weights(fx, wx)
            weights(fy, wy)
        }

        fun read(p: Plane): Float {
            val w = p.width
            val h = p.height
            val v = p.values
            if (exact) return v[iy * w + ix]
            var sum = 0f
            if (ix >= 2 && iy >= 2 && ix + 3 < w && iy + 3 < h) {
                var row = (iy - 2) * w + ix - 2
                for (j in 0 until 6) {
                    sum += wy[j] * (wx[0] * v[row] + wx[1] * v[row + 1] + wx[2] * v[row + 2] +
                        wx[3] * v[row + 3] + wx[4] * v[row + 4] + wx[5] * v[row + 5])
                    row += w
                }
            } else {
                for (j in 0 until 6) {
                    val yy = (iy + j - 2).coerceIn(0, h - 1) * w
                    var row = 0f
                    for (k in 0 until 6) row += wx[k] * v[yy + (ix + k - 2).coerceIn(0, w - 1)]
                    sum += wy[j] * row
                }
            }
            val x1 = min(ix + 1, w - 1)
            val y1 = min(iy + 1, h - 1)
            val a = v[iy * w + ix]
            val b = v[iy * w + x1]
            val c = v[y1 * w + ix]
            val d = v[y1 * w + x1]
            return sum.coerceIn(min(min(a, b), min(c, d)), max(max(a, b), max(c, d)))
        }

        private fun weights(f: Float, out: FloatArray) {
            val pos = f * STEPS
            val i = pos.toInt().coerceAtMost(STEPS - 1)
            val t = pos - i
            var total = 0f
            for (k in 0 until 6) {
                val a = TABLE[k * (STEPS + 1) + i]
                val wt = a + (TABLE[k * (STEPS + 1) + i + 1] - a) * t
                out[k] = wt
                total += wt
            }
            val inv = 1f / total
            for (k in 0 until 6) out[k] *= inv
        }

        companion object {
            private const val STEPS = 256

            /** Tap k's weight (k = 0..5 for offsets -2..3) at fractions 0, 1/256 .. 1. */
            private val TABLE = FloatArray(6 * (STEPS + 1)).also { t ->
                for (k in 0 until 6) for (i in 0..STEPS) t[k * (STEPS + 1) + i] = lanczos3(k - 2 - i / STEPS.toFloat())
            }

            private fun lanczos3(d: Float): Float {
                val x = abs(d)
                if (x < 1e-6f) return 1f
                if (x >= 3f) return 0f
                val px = Math.PI.toFloat() * x
                return 3f * kotlin.math.sin(px) * kotlin.math.sin(px / 3f) / (px * px)
            }
        }
    }

    /**
     * Distance inside the subject to its outline, and the outward direction, both smooth: the
     * mirror point moves continuously from pixel to pixel, so the filled strip has no steps.
     */
    private class EdgeIndex(subject: Plane, reach: Int) {
        private val width = subject.width
        private val height = subject.height
        private val inside: Plane
        private val smooth: Plane

        init {
            val w = width
            val h = height
            val far = (reach + 4).toFloat()
            val d = FloatArray(w * h) { i -> if (subject.values[i] >= 0.5f) far else 0f }
            // Two-pass chamfer distance (1, sqrt 2), capped at the reach the warp needs.
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                if (d[i] == 0f) continue
                var v = d[i]
                if (x > 0) v = min(v, d[i - 1] + 1f)
                if (y > 0) {
                    v = min(v, d[i - w] + 1f)
                    if (x > 0) v = min(v, d[i - w - 1] + DIAG)
                    if (x < w - 1) v = min(v, d[i - w + 1] + DIAG)
                }
                d[i] = v
            }
            for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) {
                val i = y * w + x
                if (d[i] == 0f) continue
                var v = d[i]
                if (x < w - 1) v = min(v, d[i + 1] + 1f)
                if (y < h - 1) {
                    v = min(v, d[i + w] + 1f)
                    if (x < w - 1) v = min(v, d[i + w + 1] + DIAG)
                    if (x > 0) v = min(v, d[i + w - 1] + DIAG)
                }
                d[i] = v
            }
            // The outline sits half a pixel outside the last inside pixel.
            for (i in d.indices) if (d[i] > 0f) d[i] -= 0.5f
            inside = Plane(w, h, d)
            // Outward directions from a wider smoothing than the outline's own pixel steps, so
            // neighbouring strip pixels mirror from neighbouring places and the strip has no tears.
            smooth = Raster.boxBlur(inside, max(SMOOTH_RADIUS, reach / 4))
        }

        /** ([x], [y]) mirrored across the old outline into the background beside it. */
        fun mirror(x: Float, y: Float, subject: Plane): Pt {
            val ix = x.toInt().coerceIn(0, width - 1)
            val iy = y.toInt().coerceIn(0, height - 1)
            val dist = inside[ix, iy]
            var nx = smooth[max(0, ix - 1), iy] - smooth[min(width - 1, ix + 1), iy]
            var ny = smooth[ix, max(0, iy - 1)] - smooth[ix, min(height - 1, iy + 1)]
            val g = sqrt(nx * nx + ny * ny)
            if (g < 1e-5f) return Pt(x, y)
            nx /= g
            ny /= g
            var step = 2f * dist + MIRROR_GAP
            repeat(MIRROR_TRIES) {
                val mx = (x + nx * step).coerceIn(0f, width - 1f)
                val my = (y + ny * step).coerceIn(0f, height - 1f)
                if (subject.sample(mx, my) < 0.5f) return Pt(mx, my)
                step += dist + MIRROR_GAP
            }
            return Pt((x + nx * step).coerceIn(0f, width - 1f), (y + ny * step).coerceIn(0f, height - 1f))
        }
    }

    /**
     * The background's own colour, blurred over background pixels only. A mirrored strip keeps
     * the background's grain but only part of its strong edges, so an object right beside the
     * person (a door frame, a knob, a strap) is not printed a second time, reversed, in the strip.
     */
    private class BackgroundTone(src: List<Plane>, subject: Plane, radius: Int) {
        private val weight: Plane = Raster.softBlur(Plane(subject.width, subject.height, FloatArray(subject.size) { (1f - subject.values[it]).coerceIn(0f, 1f) }), radius)
        private val tone: List<Plane> = src.map { channel ->
            val held = Plane(channel.width, channel.height, FloatArray(channel.size) { channel.values[it] * (1f - subject.values[it]).coerceIn(0f, 1f) })
            Raster.softBlur(held, radius)
        }

        /** The strip colour for channel [c] at the mirror point, from the mirrored [sample]. */
        fun fill(c: Int, x: Float, y: Float, sample: Float): Float {
            val wt = weight.sample(x, y)
            if (wt < CALM_MIN_WEIGHT) return sample
            val base = tone[c].sample(x, y) / wt
            return base + (sample - base) * CALM_DETAIL
        }
    }

    private const val CALM_SPAN = 1.5f
    private const val CALM_DETAIL = 0.5f
    private const val CALM_MIN_WEIGHT = 0.05f
    private const val SUBJECT_MIN = 0.004f
    private const val SUBJECT_FULL = 0.996f
    private const val EDGE_PAD = 6
    private const val SMOOTH_RADIUS = 2
    private const val DIAG = 1.4142135f
    private const val MIRROR_GAP = 1.5f
    private const val MIRROR_TRIES = 3
}
