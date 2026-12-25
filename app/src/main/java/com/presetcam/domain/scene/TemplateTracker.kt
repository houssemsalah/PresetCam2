package com.presetcam.domain.scene

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A small grey copy of a viewfinder frame: luma 0..1, row by row. */
class LumaFrame(val width: Int, val height: Int, val data: FloatArray) {
    init {
        require(width > 1 && height > 1 && data.size == width * height) { "Bad frame ${width}x$height (${data.size})" }
    }

    /** Bilinear sample at pixel coordinates (pixel centres sit at .5), clamped to the edges. */
    fun sample(x: Float, y: Float): Float {
        val fx = (x - 0.5f).coerceIn(0f, (width - 1).toFloat())
        val fy = (y - 0.5f).coerceIn(0f, (height - 1).toFloat())
        val x0 = fx.toInt().coerceAtMost(width - 2)
        val y0 = fy.toInt().coerceAtMost(height - 2)
        val ax = fx - x0
        val ay = fy - y0
        val i = y0 * width + x0
        val top = data[i] + (data[i + 1] - data[i]) * ax
        val bottom = data[i + width] + (data[i + width + 1] - data[i + width]) * ax
        return top + (bottom - top) * ay
    }

    companion object {
        /** Rec. 709 luma from ARGB pixels (as Bitmap.getPixels returns them). */
        fun fromArgb(pixels: IntArray, width: Int, height: Int): LumaFrame {
            val out = FloatArray(width * height)
            for (i in out.indices) {
                val p = pixels[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                out[i] = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            }
            return LumaFrame(width, height, out)
        }
    }
}

/** A tracked region in normalised frame coordinates (0..1): centre and size. */
data class TrackBox(val cx: Float, val cy: Float, val w: Float, val h: Float) {
    val left: Float get() = cx - w / 2f
    val top: Float get() = cy - h / 2f
    val right: Float get() = cx + w / 2f
    val bottom: Float get() = cy + h / 2f
}

enum class TrackState {
    /** The subject was found in this frame. */
    TRACKING,

    /** The subject is hidden or left the frame; the whole frame is being searched. */
    SEARCHING,

    /** Not found for too long (or never started): tracking should end. */
    LOST,
}

/**
 * [confident] is true when the match is good enough to move focus and exposure; a weaker match
 * keeps the box on screen but leaves the metering where it was, so a brief occlusion never pulls
 * focus to the background.
 */
data class TrackResult(val box: TrackBox, val score: Float, val state: TrackState, val confident: Boolean)

/**
 * Follows a tapped subject from frame to frame by normalised cross-correlation of a small
 * template (24 x 24 samples of the tapped box) on low-resolution viewfinder frames.
 *
 * Each frame: a coarse-to-fine search around a constant-velocity prediction, then two scale
 * tries so the box grows or shrinks as the subject comes closer or moves away. Good matches
 * refresh the template slowly (people turn, pets change pose); the first template is kept as an
 * anchor and a refresh that no longer resembles it is refused, so the box can't drift onto the
 * background. When matches stay poor the subject is treated as hidden: the box holds still and
 * the whole frame is searched for the subject's return, until [Config.searchFrames] pass.
 *
 * Works on any frame size; costs well under a millisecond per frame at 160 px wide apart from the
 * whole-frame search. Not thread-safe: feed it from one coroutine.
 */
class TemplateTracker(private val config: Config = Config()) {

    data class Config(
        /** Template samples per side. */
        val grid: Int = 24,
        /** Below this a match counts as a miss. */
        val acceptScore: Float = 0.55f,
        /** At or above this the match moves focus and exposure. */
        val confidentScore: Float = 0.7f,
        /** At or above this the template takes in a little of the new look. */
        val refreshScore: Float = 0.82f,
        /** Share of the new patch blended into the template on a refresh. */
        val refreshRate: Float = 0.12f,
        /** A refreshed template must still match the first one at least this well. */
        val anchorFloor: Float = 0.45f,
        /** Consecutive misses before the whole frame is searched (about a quarter second at 30 frames a second). */
        val missesBeforeSearch: Int = 8,
        /** A match found by the whole-frame search must reach this to resume tracking. */
        val reacquireScore: Float = 0.72f,
        /** Whole-frame searches before giving up (about three seconds at 30 frames a second). */
        val searchFrames: Int = 90,
        /** Templates flatter than this (luma standard deviation) can't be tracked: sky, a wall. */
        val minContrast: Float = 0.03f,
        /** Box size limits as a share of the frame width. */
        val minBox: Float = 0.06f,
        val maxBox: Float = 0.6f,
    )

    private val n = config.grid * config.grid
    private var template = FloatArray(n)
    private var anchor = FloatArray(n)
    private val scratch = FloatArray(n)

    private var frameW = 0
    private var frameH = 0
    private var cx = 0f
    private var cy = 0f
    private var size = 0f // box side in pixels (square in pixels)
    private var vx = 0f
    private var vy = 0f
    private var misses = 0
    private var searches = 0

    var state: TrackState = TrackState.LOST
        private set

    val isActive: Boolean get() = state != TrackState.LOST

    /**
     * Starts on [box] (its width sets the size; the box is square in pixels). Returns false, and
     * stays inactive, when the region has too little detail to follow.
     */
    fun start(frame: LumaFrame, box: TrackBox): Boolean {
        frameW = frame.width
        frameH = frame.height
        size = (box.w * frame.width).coerceIn(config.minBox * frame.width, config.maxBox * frame.width)
        cx = (box.cx * frame.width).coerceIn(size / 2f, frame.width - size / 2f)
        cy = (box.cy * frame.height).coerceIn(size / 2f, frame.height - size / 2f)
        val contrast = extract(frame, cx, cy, size, template)
        if (contrast < config.minContrast) {
            state = TrackState.LOST
            return false
        }
        template.copyInto(anchor)
        vx = 0f
        vy = 0f
        misses = 0
        searches = 0
        state = TrackState.TRACKING
        return true
    }

    fun stop() {
        state = TrackState.LOST
    }

    /**
     * Moves the box onto [box] (where the object detector sees the subject) and takes a fresh
     * template there, so a drifting or lost track snaps back onto the subject and the box takes
     * its size. Returns false, changing nothing, when the frame changed shape or the spot is flat.
     */
    fun reanchor(frame: LumaFrame, box: TrackBox): Boolean {
        if (state == TrackState.LOST || frame.width != frameW || frame.height != frameH) return false
        val s = sqrt(box.w * frameW * box.h * frameH).coerceIn(config.minBox * frameW, config.maxBox * frameW)
        val x = clampX(box.cx * frameW, s)
        val y = clampY(box.cy * frameH, s)
        if (extract(frame, x, y, s, scratch) < config.minContrast) return false
        scratch.copyInto(template)
        scratch.copyInto(anchor)
        cx = x
        cy = y
        size = s
        vx *= 0.5f
        vy *= 0.5f
        misses = 0
        searches = 0
        state = TrackState.TRACKING
        return true
    }

    /** The box as it stands, in normalised coordinates. */
    fun box(): TrackBox = TrackBox(cx / frameW, cy / frameH, size / frameW, size / frameH)

    fun update(frame: LumaFrame): TrackResult {
        if (state == TrackState.LOST) return TrackResult(box(), 0f, TrackState.LOST, confident = false)
        if (frame.width != frameW || frame.height != frameH) {
            // The viewfinder changed shape (aspect or rotation): the old coordinates mean nothing.
            state = TrackState.LOST
            return TrackResult(box(), 0f, TrackState.LOST, confident = false)
        }
        return if (state == TrackState.SEARCHING) search(frame) else follow(frame)
    }

    private fun follow(frame: LumaFrame): TrackResult {
        val px = clampX(cx + vx)
        val py = clampY(cy + vy)
        val radius = max(size * 0.6f, 6f)
        val step = max(1f, radius / 6f)
        var best = Match(px, py, size, -2f)
        var dy = -radius
        while (dy <= radius + 0.01f) {
            var dx = -radius
            while (dx <= radius + 0.01f) {
                best = better(best, frame, px + dx, py + dy, size, template)
                dx += step
            }
            dy += step
        }
        // Refine around the coarse winner at one-pixel steps.
        if (step > 1f) {
            val ox = best.x
            val oy = best.y
            val r = step.roundToInt()
            for (fy in -r..r) for (fx in -r..r) {
                if (fx == 0 && fy == 0) continue
                best = better(best, frame, ox + fx, oy + fy, size, template)
            }
        }
        // The subject coming closer or moving away: try a slightly larger and smaller box.
        for (scale in SCALES) {
            val s = (best.size * scale).coerceIn(config.minBox * frameW, config.maxBox * frameW)
            val candidate = score(frame, best.x, best.y, s, template)
            if (candidate > best.score + SCALE_MARGIN) best = Match(best.x, best.y, s, candidate)
        }

        if (best.score < config.acceptScore) {
            misses++
            vx *= 0.5f
            vy *= 0.5f
            if (misses >= config.missesBeforeSearch) {
                state = TrackState.SEARCHING
                searches = 0
            }
            return TrackResult(box(), best.score, state, confident = false)
        }

        val nvx = best.x - cx
        val nvy = best.y - cy
        val maxV = size
        vx = (VELOCITY_KEEP * vx + (1 - VELOCITY_KEEP) * nvx).coerceIn(-maxV, maxV)
        vy = (VELOCITY_KEEP * vy + (1 - VELOCITY_KEEP) * nvy).coerceIn(-maxV, maxV)
        cx = clampX(best.x)
        cy = clampY(best.y)
        size = best.size
        misses = 0
        if (best.score >= config.refreshScore) refresh(frame)
        return TrackResult(box(), best.score, TrackState.TRACKING, confident = best.score >= config.confidentScore)
    }

    /** Whole-frame search for a hidden subject, with both the current and the first template. */
    private fun search(frame: LumaFrame): TrackResult {
        searches++
        val step = max(2f, size / 6f)
        // Keep the few best coarse spots and refine each: a textured subject's peak is narrower
        // than the coarse step, so the single best coarse spot is often the wrong one.
        val top = ArrayList<Match>(SEARCH_KEEP + 1)
        var y = size / 2f
        while (y <= frameH - size / 2f + 0.01f) {
            var x = size / 2f
            while (x <= frameW - size / 2f + 0.01f) {
                val v = max(score(frame, x, y, size, template), score(frame, x, y, size, anchor))
                if (top.size < SEARCH_KEEP || v > top.last().score) {
                    top.add(Match(x, y, size, v))
                    top.sortByDescending { it.score }
                    if (top.size > SEARCH_KEEP) top.removeAt(top.size - 1)
                }
                x += step
            }
            y += step
        }
        var best = Match(cx, cy, size, -2f)
        val r = (step / 2f).roundToInt().coerceAtLeast(1)
        for (spot in top) {
            for (fy in -r..r) for (fx in -r..r) {
                best = better(best, frame, spot.x + fx, spot.y + fy, size, template)
                best = better(best, frame, spot.x + fx, spot.y + fy, size, anchor)
            }
        }
        if (best.score >= config.reacquireScore) {
            cx = clampX(best.x)
            cy = clampY(best.y)
            vx = 0f
            vy = 0f
            misses = 0
            state = TrackState.TRACKING
            return TrackResult(box(), best.score, TrackState.TRACKING, confident = true)
        }
        if (searches >= config.searchFrames) state = TrackState.LOST
        return TrackResult(box(), best.score, state, confident = false)
    }

    private fun refresh(frame: LumaFrame) {
        extract(frame, cx, cy, size, scratch)
        val keep = 1f - config.refreshRate
        for (i in 0 until n) scratch[i] = keep * template[i] + config.refreshRate * scratch[i]
        normalise(scratch)
        if (dot(scratch, anchor) >= config.anchorFloor) scratch.copyInto(template)
    }

    private data class Match(val x: Float, val y: Float, val size: Float, val score: Float)

    private fun better(best: Match, frame: LumaFrame, x: Float, y: Float, s: Float, t: FloatArray): Match {
        val cxClamped = clampX(x, s)
        val cyClamped = clampY(y, s)
        val v = score(frame, cxClamped, cyClamped, s, t)
        return if (v > best.score) Match(cxClamped, cyClamped, s, v) else best
    }

    /** Normalised cross-correlation of [t] with the patch at (x, y), side [s]: -1..1. */
    private fun score(frame: LumaFrame, x: Float, y: Float, s: Float, t: FloatArray): Float {
        val g = config.grid
        val cell = s / g
        val x0 = x - s / 2f + cell / 2f
        val y0 = y - s / 2f + cell / 2f
        var sum = 0f
        var sumSq = 0f
        var cross = 0f
        var k = 0
        for (j in 0 until g) {
            val sy = y0 + j * cell
            for (i in 0 until g) {
                val v = frame.sample(x0 + i * cell, sy)
                sum += v
                sumSq += v * v
                cross += v * t[k]
                k++
            }
        }
        // t is zero-mean with unit norm, so sum(t * (v - mean)) == sum(t * v).
        val variance = sumSq - sum * sum / n
        if (variance <= FLAT_VARIANCE) return 0f
        return cross / sqrt(variance)
    }

    /** Samples the patch into [out] as a zero-mean, unit-norm vector; returns its luma standard deviation. */
    private fun extract(frame: LumaFrame, x: Float, y: Float, s: Float, out: FloatArray): Float {
        val g = config.grid
        val cell = s / g
        val x0 = x - s / 2f + cell / 2f
        val y0 = y - s / 2f + cell / 2f
        var k = 0
        for (j in 0 until g) for (i in 0 until g) {
            out[k++] = frame.sample(x0 + i * cell, y0 + j * cell)
        }
        val mean = out.average().toFloat()
        var sq = 0f
        for (i in 0 until n) {
            out[i] -= mean
            sq += out[i] * out[i]
        }
        val std = sqrt(sq / n)
        normalise(out)
        return std
    }

    private fun normalise(v: FloatArray) {
        val mean = v.average().toFloat()
        var sq = 0f
        for (i in v.indices) {
            v[i] -= mean
            sq += v[i] * v[i]
        }
        val norm = sqrt(sq)
        if (norm > 0f) for (i in v.indices) v[i] /= norm
    }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }

    private fun clampX(x: Float, s: Float = size): Float = x.coerceIn(min(s / 2f, frameW / 2f), max(frameW - s / 2f, frameW / 2f))

    private fun clampY(y: Float, s: Float = size): Float = y.coerceIn(min(s / 2f, frameH / 2f), max(frameH - s / 2f, frameH / 2f))

    private companion object {
        val SCALES = floatArrayOf(0.92f, 1.08f)
        const val SCALE_MARGIN = 0.015f
        const val VELOCITY_KEEP = 0.6f
        const val FLAT_VARIANCE = 1e-6f
        const val SEARCH_KEEP = 6
    }
}

/** Distance between two boxes' centres as a share of the larger box (for "did it move enough"). */
fun TrackBox.shiftFrom(other: TrackBox): Float {
    val d = max(abs(cx - other.cx) / max(w, other.w), abs(cy - other.cy) / max(h, other.h))
    val scale = abs(w - other.w) / max(w, other.w)
    return max(d, scale)
}
