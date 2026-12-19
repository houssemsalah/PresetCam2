package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage

/** Small synthetic photos for the mask tests. */
internal object MaskTestImages {
    fun rgb(width: Int, height: Int, colour: (x: Int, y: Int) -> FloatArray): RgbImage {
        val r = Plane(width, height)
        val g = Plane(width, height)
        val b = Plane(width, height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val c = colour(x, y)
                val i = y * width + x
                r.values[i] = c[0]
                g.values[i] = c[1]
                b.values[i] = c[2]
            }
        }
        return RgbImage(r, g, b)
    }

    /** Left half red, right half blue, both mid-bright. */
    fun redBlue(width: Int = 64, height: Int = 32): RgbImage =
        rgb(width, height) { x, _ -> if (x < width / 2) floatArrayOf(0.85f, 0.15f, 0.12f) else floatArrayOf(0.12f, 0.2f, 0.85f) }

    /** A horizontal grey ramp from black to white. */
    fun ramp(width: Int = 101, height: Int = 4): RgbImage =
        rgb(width, height) { x, _ -> val v = x / (width - 1f); floatArrayOf(v, v, v) }

    fun whole(width: Int, height: Int): MaskCanvas = MaskCanvas.wholePhoto(width, height, width, height)

    fun mean(p: Plane, x0: Int, y0: Int, x1: Int, y1: Int): Float {
        var s = 0.0
        var n = 0
        for (y in y0 until y1) for (x in x0 until x1) { s += p[x, y]; n++ }
        return (s / n).toFloat()
    }
}
