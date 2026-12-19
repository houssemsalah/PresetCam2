package com.presetcam.domain.inpaint

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Writes a fill made on a smaller copy back into the full-size photo without it looking soft.
 *
 * Inside the hole the result is the upsampled fill plus the fine detail (pixel minus its local
 * mean) of the full-size source pixels the fill was copied from. Around the hole, where the
 * blend only nudged tone, the photo's own pixels stay and only the upsampled tone change is added.
 */
internal object DetailTransfer {
    /** Returns the rectangle of photo pixels written, or null when none changed. */
    fun write(
        pixels: IntArray,
        stride: Int,
        work: IntRect,
        base: InpaintImage,
        out: InpaintImage,
        alpha: FloatArray,
        hole: HoleMask,
        detailSource: IntArray?,
        detailOffset: SourceOffset?,
    ): IntRect? {
        val ww = base.width
        val wh = base.height
        val sx = work.width.toFloat() / ww
        val sy = work.height.toFloat() / wh
        val photoH = pixels.size / stride
        val k = max(1, ceil(max(sx, sy) / 2f).toInt())
        val holeF = FloatArray(ww * wh) { if (hole.hole[it]) 1f else 0f }
        var minX = Int.MAX_VALUE
        var minY = Int.MAX_VALUE
        var maxX = -1
        var maxY = -1
        val sample = FloatArray(3)
        val delta = FloatArray(3)
        for (py in work.top until work.bottom) {
            val wy = ((py - work.top + 0.5f) / sy - 0.5f).coerceIn(0f, (wh - 1).toFloat())
            for (px in work.left until work.right) {
                val wx = ((px - work.left + 0.5f) / sx - 0.5f).coerceIn(0f, (ww - 1).toFloat())
                val a = bilinear1(alpha, ww, wh, wx, wy)
                if (a <= 0f) continue
                val h = bilinear1(holeF, ww, wh, wx, wy)
                val orig = pixels[py * stride + px]
                val o0 = ((orig shr 16) and 0xFF) / 255f
                val o1 = ((orig shr 8) and 0xFF) / 255f
                val o2 = (orig and 0xFF) / 255f
                bilinear3(out.data, ww, wh, wx, wy, sample)
                bilinearDelta(out.data, base.data, ww, wh, wx, wy, delta)
                var r = o0 + delta[0]
                var g = o1 + delta[1]
                var b = o2 + delta[2]
                if (h > 0f) {
                    var dx = 0
                    var dy = 0
                    var haveSource = false
                    if (detailOffset != null) {
                        dx = (detailOffset.dx * sx).roundToInt()
                        dy = (detailOffset.dy * sy).roundToInt()
                        haveSource = true
                    } else if (detailSource != null) {
                        val wi = min(wh - 1, wy.roundToInt()) * ww + min(ww - 1, wx.roundToInt())
                        val s = detailSource[wi]
                        if (s >= 0) {
                            dx = ((s % ww - wi % ww) * sx).roundToInt()
                            dy = ((s / ww - wi / ww) * sy).roundToInt()
                            haveSource = true
                        }
                    }
                    var hr = 0f
                    var hg = 0f
                    var hb = 0f
                    if (haveSource) {
                        val qx = InpaintMath.clampInt(px + dx, 0, stride - 1)
                        val qy = InpaintMath.clampInt(py + dy, 0, photoH - 1)
                        val q = pixels[qy * stride + qx]
                        var mr = 0f
                        var mg = 0f
                        var mb = 0f
                        var n = 0
                        for (yy in max(0, qy - k)..min(photoH - 1, qy + k)) for (xx in max(0, qx - k)..min(stride - 1, qx + k)) {
                            val p = pixels[yy * stride + xx]
                            mr += (p shr 16) and 0xFF
                            mg += (p shr 8) and 0xFF
                            mb += p and 0xFF
                            n++
                        }
                        hr = (((q shr 16) and 0xFF) - mr / n) / 255f
                        hg = (((q shr 8) and 0xFF) - mg / n) / 255f
                        hb = ((q and 0xFF) - mb / n) / 255f
                    }
                    r = r * (1 - h) + (sample[0] + hr) * h
                    g = g * (1 - h) + (sample[1] + hg) * h
                    b = b * (1 - h) + (sample[2] + hb) * h
                }
                val ir = (r.coerceIn(0f, 1f) * 255f).roundToInt()
                val ig = (g.coerceIn(0f, 1f) * 255f).roundToInt()
                val ib = (b.coerceIn(0f, 1f) * 255f).roundToInt()
                pixels[py * stride + px] = (orig and (0xFF shl 24)) or (ir shl 16) or (ig shl 8) or ib
                minX = min(minX, px); maxX = max(maxX, px); minY = min(minY, py); maxY = max(maxY, py)
            }
        }
        return if (maxX < 0) null else IntRect(minX, minY, maxX + 1, maxY + 1)
    }

    private fun bilinear1(v: FloatArray, w: Int, h: Int, x: Float, y: Float): Float {
        val x0 = x.toInt()
        val y0 = y.toInt()
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val tx = x - x0
        val ty = y - y0
        val top = v[y0 * w + x0] * (1 - tx) + v[y0 * w + x1] * tx
        val bot = v[y1 * w + x0] * (1 - tx) + v[y1 * w + x1] * tx
        return top * (1 - ty) + bot * ty
    }

    private fun bilinear3(d: FloatArray, w: Int, h: Int, x: Float, y: Float, out: FloatArray) {
        val x0 = x.toInt()
        val y0 = y.toInt()
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val tx = x - x0
        val ty = y - y0
        for (c in 0 until 3) {
            val top = d[(y0 * w + x0) * 3 + c] * (1 - tx) + d[(y0 * w + x1) * 3 + c] * tx
            val bot = d[(y1 * w + x0) * 3 + c] * (1 - tx) + d[(y1 * w + x1) * 3 + c] * tx
            out[c] = top * (1 - ty) + bot * ty
        }
    }

    private fun bilinearDelta(a: FloatArray, b: FloatArray, w: Int, h: Int, x: Float, y: Float, out: FloatArray) {
        val x0 = x.toInt()
        val y0 = y.toInt()
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val tx = x - x0
        val ty = y - y0
        for (c in 0 until 3) {
            fun d(i: Int) = a[i * 3 + c] - b[i * 3 + c]
            val top = d(y0 * w + x0) * (1 - tx) + d(y0 * w + x1) * tx
            val bot = d(y1 * w + x0) * (1 - tx) + d(y1 * w + x1) * tx
            out[c] = top * (1 - ty) + bot * ty
        }
    }
}
