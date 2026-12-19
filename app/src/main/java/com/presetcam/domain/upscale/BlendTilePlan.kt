package com.presetcam.domain.upscale

import kotlin.math.PI
import kotlin.math.cos

/**
 * One model window along one axis, in source pixels.
 *
 * @property window first pixel the model reads; the window is always `tile` pixels long (pixels
 *   past the image edge repeat the edge, which only happens on an image shorter than one tile).
 * @property keepStart first pixel of the model's output that is used.
 * @property keepEnd one past the last pixel used.
 * @property blendBefore pixels at the start of the kept part shared with the previous window and
 *   cross-faded with it; 0 for the first window.
 * @property blendAfter pixels at the end shared with the next window; 0 for the last.
 */
data class Span(val window: Int, val keepStart: Int, val keepEnd: Int, val blendBefore: Int, val blendAfter: Int) {
    val keepLength: Int get() = keepEnd - keepStart
}

/**
 * Lays model windows along one axis. Two things hide tile seams:
 * - [pad] pixels at each inner edge of a window are thrown away. A convolutional model's output
 *   there is wrong because it saw padding instead of the photo.
 * - The kept parts of neighbouring windows overlap by [overlap] pixels and are cross-faded with a
 *   raised-cosine ramp. This removes the seams that discarding alone cannot: models with global
 *   pooling or attention (NAFNet's channel attention, transformer windows) and GANs give slightly
 *   different colours in two windows even for the same pixel, which shows as a hard line.
 *
 * The ramps of the two windows at a pixel always add up to exactly 1, so a model that returns its
 * input unchanged gives back the photo exactly, and no pixel is darkened or brightened.
 */
object BlendAxis {
    fun spans(length: Int, tile: Int, pad: Int, overlap: Int): List<Span> {
        require(length > 0) { "Image must not be empty" }
        require(tile > 0 && pad >= 0 && overlap >= 0) { "Tile $tile, pad $pad, overlap $overlap" }
        if (length <= tile) return listOf(Span(0, 0, length, 0, 0))
        val step = tile - 2 * pad - overlap
        require(step > overlap) { "Tile $tile is too small for padding $pad and overlap $overlap" }
        val starts = ArrayList<Int>()
        var w = 0
        while (w + tile < length) {
            starts += w
            w += step
        }
        starts += length - tile
        val spans = ArrayList<Span>(starts.size)
        var previousEnd = 0
        starts.forEachIndexed { i, start ->
            val last = i == starts.lastIndex
            val keepStart = if (i == 0) 0 else previousEnd - overlap
            val keepEnd = if (last) length else start + tile - pad
            spans += Span(start, keepStart, keepEnd, if (i == 0) 0 else overlap, if (last) 0 else overlap)
            previousEnd = keepEnd
        }
        return spans
    }

    /**
     * Weight of each output pixel of [span]'s kept part at output scale [scale]: 1 in the middle,
     * rising over [Span.blendBefore] and falling over [Span.blendAfter].
     */
    fun weights(span: Span, scale: Int): FloatArray {
        val n = span.keepLength * scale
        val w = FloatArray(n) { 1f }
        val before = span.blendBefore * scale
        for (i in 0 until before) w[i] = rise((i + 0.5f) / before)
        val after = span.blendAfter * scale
        for (i in 0 until after) w[n - after + i] *= 1f - rise((i + 0.5f) / after)
        return w
    }

    /** Raised cosine from 0 to 1 over t in 0..1; rise(t) + rise(1 - t) == 1. */
    fun rise(t: Float): Float = (0.5 - 0.5 * cos(PI * t)).toFloat()
}

/** Windows covering a whole image: [columns] across, [rows] down, every pair crossed. */
data class BlendTilePlan(val width: Int, val height: Int, val tile: Int, val pad: Int, val overlap: Int) {
    val columns: List<Span> = BlendAxis.spans(width, tile, pad, overlap)
    val rows: List<Span> = BlendAxis.spans(height, tile, pad, overlap)

    val tiles: Int get() = columns.size * rows.size

    companion object {
        /**
         * The overlap PresetCam uses for a model: an eighth of its tile, at least 8 pixels, and small
         * enough to leave each window a useful core.
         */
        fun defaultOverlap(tile: Int, pad: Int): Int {
            val wanted = maxOf(8, tile / 8)
            val limit = (tile - 2 * pad - 1) / 2
            return minOf(wanted, limit).coerceAtLeast(0)
        }
    }
}
