package com.presetcam.domain.ai

import kotlin.math.max
import kotlin.math.min

/**
 * One fixed-size window fed to a model. Only the core ([coreX], [coreY], [coreWidth],
 * [coreHeight], in source pixels) is kept; the rest of the window is context so the model sees
 * across the seam. When the image is smaller than the window, [x]/[y] stay at 0 and the reader
 * repeats edge pixels to fill it.
 */
data class Tile(
    val x: Int,
    val y: Int,
    val size: Int,
    val coreX: Int,
    val coreY: Int,
    val coreWidth: Int,
    val coreHeight: Int,
)

/**
 * Covers an image with windows of [tile] pixels whose cores do not overlap and together cover
 * every pixel exactly once. Each window is the core grown by [pad] on every side, slid inward at
 * the image border so it never leaves the image (except on an image smaller than one window).
 * Because a convolutional model's output at a pixel depends only on pixels within its receptive
 * radius, keeping just the cores gives the same result as running the whole image at once
 * whenever [pad] covers that radius.
 */
class TilePlan private constructor(val width: Int, val height: Int, val tile: Int, val pad: Int, val tiles: List<Tile>) {
    companion object {
        fun of(width: Int, height: Int, tile: Int, pad: Int): TilePlan {
            require(width > 0 && height > 0) { "Image must not be empty" }
            val core = tile - 2 * pad
            require(core > 0) { "Padding leaves no core" }
            val xs = starts(width, core)
            val ys = starts(height, core)
            val tiles = ArrayList<Tile>(xs.size * ys.size)
            for (cy in ys) {
                val ch = min(core, height - cy)
                val wy = window(cy, ch, height, tile, pad)
                for (cx in xs) {
                    val cw = min(core, width - cx)
                    val wx = window(cx, cw, width, tile, pad)
                    tiles += Tile(wx, wy, tile, cx, cy, cw, ch)
                }
            }
            return TilePlan(width, height, tile, pad, tiles)
        }

        private fun starts(length: Int, core: Int): List<Int> = (0 until length step core).toList()

        /** Window start: centred on the core with [pad] before it, slid back inside the image. */
        private fun window(coreStart: Int, coreLength: Int, length: Int, tile: Int, pad: Int): Int {
            if (length <= tile) return 0
            val wanted = coreStart - pad
            val start = min(max(0, wanted), length - tile)
            check(coreStart >= start && coreStart + coreLength <= start + tile) { "Core outside its window" }
            return start
        }
    }
}
