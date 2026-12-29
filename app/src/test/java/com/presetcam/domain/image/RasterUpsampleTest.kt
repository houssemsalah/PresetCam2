package com.presetcam.domain.image

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random

/** [Raster.upsample] works out its taps once per column; the result must be [Plane.sample]'s, bit for bit. */
class RasterUpsampleTest {
    @Test
    fun upsampleIsBilinearSamplingExactly() {
        val rnd = Random(5)
        for ((sw, sh, w, h) in listOf(listOf(7, 5, 14, 10), listOf(13, 9, 40, 27), listOf(64, 48, 128, 96), listOf(30, 20, 61, 41), listOf(1, 1, 5, 3))) {
            val src = Plane(sw, sh, FloatArray(sw * sh) { rnd.nextFloat() })
            val up = Raster.upsample(src, w, h)
            val sx = sw.toFloat() / w
            val sy = sh.toFloat() / h
            for (y in 0 until h) for (x in 0 until w) {
                val want = src.sample((x + 0.5f) * sx - 0.5f, (y + 0.5f) * sy - 0.5f)
                assertEquals("$sw x $sh to $w x $h at $x,$y", want.toRawBits(), up.values[y * w + x].toRawBits())
            }
        }
    }
}
