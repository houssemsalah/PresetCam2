package com.presetcam.domain.selftest

/**
 * The self-test portrait's face, cut out and enlarged [SCALE] times so it is about 370 px wide,
 * like a face in a phone photo, for the beauty cases. Only the face and a margin are enlarged:
 * the whole sample at 4x is 2048 x 2048 (48 MB as floats per copy) and ran the unit tests out of
 * memory, and on the phone it costs time for skin that no case looks at.
 *
 * Shares of the 512 px sample ([ToolCases.SampleFace]) map to staged pixels with [x] and [y].
 */
object FaceStage {
    const val SCALE = 4

    /** Size of the sample the shares are measured on. */
    const val SAMPLE = 512

    /** The cut-out, in pixels of the sample: the face box with a margin of about a third of its size. */
    const val X0 = 143
    const val Y0 = 25
    const val X1 = 328
    const val Y1 = 231

    /** Extra sample pixels around the cut-out, so the enlargement has real neighbours at its edges. */
    private const val PAD = 2

    fun of(portrait: Picture): Picture {
        // The shares are measured on the 512 px sample; any other picture is brought to that size first.
        val sample = if (portrait.w == SAMPLE && portrait.h == SAMPLE) portrait else resized(portrait, SAMPLE, SAMPLE)
        val padded = crop(sample, X0 - PAD, Y0 - PAD, X1 + PAD, Y1 + PAD)
        val big = AcneCase.enlarged(padded, SCALE)
        val m = PAD * SCALE
        return crop(big, m, m, big.w - m, big.h - m).let { Picture("${portrait.name}_face_x$SCALE", it.px, it.w, it.h) }
    }

    /** A share of the sample's width, as an x in a staged picture. */
    fun x(share: Float): Float = (share * SAMPLE - X0) * SCALE

    /** A share of the sample's height, as a y in a staged picture. */
    fun y(share: Float): Float = (share * SAMPLE - Y0) * SCALE

    /** The sample face's width in a staged picture. */
    val faceWidth: Float get() = (ToolCases.SampleFace.RIGHT - ToolCases.SampleFace.LEFT) * SAMPLE * SCALE

    /** Bilinear resize, pixel centres aligned. */
    private fun resized(p: Picture, w: Int, h: Int): Picture {
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val sy = ((y + 0.5f) * p.h / h - 0.5f).coerceIn(0f, p.h - 1f)
            val y0 = sy.toInt()
            val y1 = minOf(y0 + 1, p.h - 1)
            val fy = sy - y0
            for (x in 0 until w) {
                val sx = ((x + 0.5f) * p.w / w - 0.5f).coerceIn(0f, p.w - 1f)
                val x0 = sx.toInt()
                val x1 = minOf(x0 + 1, p.w - 1)
                val fx = sx - x0
                var c = 0xFF shl 24
                for (shift in intArrayOf(16, 8, 0)) {
                    fun at(xx: Int, yy: Int) = p.px[yy * p.w + xx] shr shift and 0xFF
                    val top = at(x0, y0) + (at(x1, y0) - at(x0, y0)) * fx
                    val bottom = at(x0, y1) + (at(x1, y1) - at(x0, y1)) * fx
                    c = c or ((top + (bottom - top) * fy + 0.5f).toInt().coerceIn(0, 255) shl shift)
                }
                out[y * w + x] = c
            }
        }
        return Picture(p.name, out, w, h)
    }

    private fun crop(p: Picture, left: Int, top: Int, right: Int, bottom: Int): Picture {
        val l = left.coerceIn(0, p.w)
        val t = top.coerceIn(0, p.h)
        val w = right.coerceIn(l, p.w) - l
        val h = bottom.coerceIn(t, p.h) - t
        return Picture(p.name, IntArray(w * h) { i -> p.px[(t + i / w) * p.w + l + i % w] }, w, h)
    }
}
