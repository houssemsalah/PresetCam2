package com.presetcam.domain.selftest

import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.Pt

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

    /**
     * Outlines of the staged face, from shares measured on the 512 px sample (on the phone ML Kit
     * gives them). Shared by the unit tests and the device tests that compare the viewfinder with
     * the saved photo.
     */
    fun contours(): FaceContours {
        val f = ToolCases.SampleFace
        val w = (SAMPLE * SCALE).toFloat()
        val h = w
        fun p(x: Float, y: Float) = Pt(x(x), y(y))
        fun line(a: Pt, b: Pt, n: Int) = (0 until n).map { i -> a + (b - a) * (i / (n - 1f)) }
        val eyeRx = 0.5f * f.EYE_WIDTH * w
        val eyeRy = 0.2f * f.EYE_WIDTH * w
        return FaceContours(
            oval = FaceContours.ellipse(p((f.LEFT + f.RIGHT) / 2, (f.TOP + f.BOTTOM) / 2), (f.RIGHT - f.LEFT) / 2 * w, (f.BOTTOM - f.TOP) / 2 * h, 0f, 36),
            leftEye = FaceContours.ellipse(p(f.LEFT_EYE_X, f.LEFT_EYE_Y), eyeRx, eyeRy, 0f, 16),
            rightEye = FaceContours.ellipse(p(f.RIGHT_EYE_X, f.RIGHT_EYE_Y), eyeRx, eyeRy, 0f, 16),
            leftBrowTop = line(p(0.378f, 0.170f), p(0.418f, 0.168f), 5),
            leftBrowBottom = line(p(0.378f, 0.176f), p(0.418f, 0.174f), 5),
            rightBrowTop = line(p(0.462f, 0.172f), p(0.505f, 0.176f), 5),
            rightBrowBottom = line(p(0.462f, 0.178f), p(0.505f, 0.182f), 5),
            upperLipTop = line(p(0.400f, 0.273f), p(0.470f, 0.273f), 11),
            upperLipBottom = line(p(0.404f, 0.280f), p(0.466f, 0.280f), 9),
            lowerLipTop = line(p(0.404f, 0.290f), p(0.466f, 0.290f), 9),
            lowerLipBottom = line(p(0.400f, 0.298f), p(0.470f, 0.298f), 9),
        )
    }

    /** The staged face's box and outlines. */
    fun landmarks(): FaceLandmarks {
        val f = ToolCases.SampleFace
        return FaceLandmarks(Box(x(f.LEFT), y(f.TOP), x(f.RIGHT), y(f.BOTTOM)), contours())
    }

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
