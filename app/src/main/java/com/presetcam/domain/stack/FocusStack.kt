package com.presetcam.domain.stack

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

/**
 * Focus stacking: frames focused from near to far, merged so every part comes from the frame
 * where it is sharpest. Frames come one at a time, so only the merged image and small focus maps
 * stay in memory.
 *
 * Each frame is aligned to the first with the tile [Aligner] (focusing changes the framing
 * slightly, "focus breathing", which the per-tile field follows). Sharpness is the local
 * Laplacian energy of luma, smoothed so the choice doesn't flicker between frames on flat areas.
 * Merging is a running soft maximum: a pixel moves towards a new frame by how much sharper that
 * frame is there, which hides seams where two frames are about equally sharp.
 */
class FocusStack(first: ArgbFrame) {
    val width: Int = first.width
    val height: Int = first.height
    private val merged: IntArray = first.pixels.copyOf()
    private val referenceLuma: Plane = first.luma(ALIGN_SCALE)
    /** Best sharpness so far, at [MAP_SCALE]. */
    private val best: Plane = sharpness(first)

    var frames: Int = 1
        private set
    var skipped: Int = 0
        private set

    fun add(frame: ArgbFrame): Boolean {
        if (frame.width != width || frame.height != height) {
            skipped++
            return false
        }
        val field = Aligner.align(referenceLuma, frame.luma(ALIGN_SCALE), ALIGN_SCALE)
        val map = sharpness(frame)
        val mapW = best.width
        val mapH = best.height
        val px = frame.pixels
        var by = 0
        while (by < height) {
            var bx = 0
            while (bx < width) {
                // The warp is smooth: one offset per block keeps it fast without visible steps.
                val dx = field.dxAt(bx + BLOCK / 2f, by + BLOCK / 2f)
                val dy = field.dyAt(bx + BLOCK / 2f, by + BLOCK / 2f)
                val ix = floor(dx).toInt()
                val iy = floor(dy).toInt()
                val fx = dx - ix
                val fy = dy - iy
                for (y in by until min(by + BLOCK, height)) {
                    val sy = (y + iy).coerceIn(0, height - 1)
                    val sy1 = min(sy + 1, height - 1)
                    val my = min(y / MAP_SCALE, mapH - 1)
                    val msy = min(sy / MAP_SCALE, mapH - 1)
                    for (x in bx until min(bx + BLOCK, width)) {
                        val sx = (x + ix).coerceIn(0, width - 1)
                        val mi = my * mapW + min(x / MAP_SCALE, mapW - 1)
                        val s = map.values[msy * mapW + min(sx / MAP_SCALE, mapW - 1)]
                        val b = best.values[mi]
                        val weight = softWeight(s, b)
                        if (weight <= 0.004f) continue
                        val sx1 = min(sx + 1, width - 1)
                        val sample = bilinear(px[sy * width + sx], px[sy * width + sx1], px[sy1 * width + sx], px[sy1 * width + sx1], fx, fy)
                        val i = y * width + x
                        merged[i] = blend(merged[i], sample, weight)
                    }
                }
                bx += BLOCK
            }
            by += BLOCK
        }
        // The map is updated after the frame so every pixel of a block compared against the same best.
        for (i in best.values.indices) {
            val y = i / mapW
            val x = i % mapW
            val fx = (x * MAP_SCALE + field.dxAt(x * MAP_SCALE.toFloat(), y * MAP_SCALE.toFloat())).toInt().coerceIn(0, width - 1)
            val fy = (y * MAP_SCALE + field.dyAt(x * MAP_SCALE.toFloat(), y * MAP_SCALE.toFloat())).toInt().coerceIn(0, height - 1)
            val s = map.values[min(fy / MAP_SCALE, mapH - 1) * mapW + min(fx / MAP_SCALE, mapW - 1)]
            if (s > best.values[i]) best.values[i] = s
        }
        frames++
        return true
    }

    fun result(): ArgbFrame = ArgbFrame(width, height, merged.copyOf())

    companion object {
        const val ALIGN_SCALE: Int = 4
        const val MAP_SCALE: Int = 2
        private const val BLOCK: Int = 16
        private const val SMOOTH_RADIUS: Int = 4
        private const val OPAQUE: Int = -0x1000000

        /** Local sharpness: |Laplacian| of luma at half resolution, box-smoothed. */
        fun sharpness(frame: ArgbFrame): Plane {
            val luma = frame.luma(MAP_SCALE)
            val w = luma.width
            val h = luma.height
            val v = luma.values
            val lap = Plane(w, h)
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val i = y * w + x
                    lap.values[i] = abs(4f * v[i] - v[i - 1] - v[i + 1] - v[i - w] - v[i + w])
                }
            }
            return Raster.softBlur(lap, SMOOTH_RADIUS)
        }

        /** Share of a new sample: 0 when it is no sharper, rising to 1 when it is much sharper. */
        fun softWeight(candidate: Float, best: Float): Float {
            if (candidate <= best) return 0f
            val c2 = candidate * candidate
            val c4 = c2 * c2
            val b2 = best * best
            val b4 = b2 * b2
            val share = c4 / (c4 + b4 + 1e-12f)
            // Map share 0.5..1 to 0..1: equally sharp frames leave the pixel as it is.
            return ((share - 0.5f) * 2f).coerceIn(0f, 1f)
        }

        private fun blend(a: Int, b: Int, t: Float): Int {
            val r = ((a shr 16) and 0xFF) + (((b shr 16) and 0xFF) - ((a shr 16) and 0xFF)) * t
            val g = ((a shr 8) and 0xFF) + (((b shr 8) and 0xFF) - ((a shr 8) and 0xFF)) * t
            val bl = (a and 0xFF) + ((b and 0xFF) - (a and 0xFF)) * t
            return OPAQUE or ((r + 0.5f).toInt().coerceIn(0, 255) shl 16) or
                ((g + 0.5f).toInt().coerceIn(0, 255) shl 8) or (bl + 0.5f).toInt().coerceIn(0, 255)
        }

        private fun bilinear(a: Int, b: Int, c: Int, d: Int, fx: Float, fy: Float): Int {
            fun ch(shift: Int): Int {
                val top = ((a shr shift) and 0xFF) * (1f - fx) + ((b shr shift) and 0xFF) * fx
                val bottom = ((c shr shift) and 0xFF) * (1f - fx) + ((d shr shift) and 0xFF) * fx
                return (top * (1f - fy) + bottom * fy + 0.5f).toInt().coerceIn(0, 255)
            }
            return OPAQUE or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
    }
}

/** Where the lens goes for each frame of a focus stack, in diopters (1 / metres; 0 = infinity). */
object FocusSweep {
    /** The nearest the sweep starts when the lens was at infinity: 0.5 m. */
    const val DEFAULT_NEAR_DIOPTERS: Float = 2f

    /**
     * [frames] steps from the focused distance (the nearest subject the user tapped) out to
     * infinity, evenly spaced in diopters, where depth of field is roughly even. A lens already
     * near infinity sweeps from [DEFAULT_NEAR_DIOPTERS]. Never nearer than the lens can focus.
     */
    fun distances(focusedDiopters: Float?, minFocusDiopters: Float, frames: Int): List<Float> {
        require(frames >= 2) { "A focus stack needs at least 2 frames" }
        require(minFocusDiopters > 0f) { "The lens has no adjustable focus" }
        val focused = focusedDiopters ?: 0f
        val near = (if (focused < MIN_START_DIOPTERS) DEFAULT_NEAR_DIOPTERS else focused).coerceAtMost(minFocusDiopters)
        return List(frames) { n -> near * (1f - n / (frames - 1f)) }
    }

    /** A sweep that starts closer than 0.5 diopters (2 m) has nothing to stack: start nearer. */
    private const val MIN_START_DIOPTERS: Float = 0.5f
}
