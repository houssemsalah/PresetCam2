package com.presetcam.domain.develop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * JPEG block smoothing ahead of Dehaze (1.23.26 review, DEV-MIX-07: a heavily compressed sky
 * broke into tiles at Dehaze +100). The fixture is a hazy sky gradient over a band of texture,
 * put through a baseline JPEG round trip at quality 30 the way a messaging app recompresses a
 * photo (written out below: unit tests run without a JPEG codec).
 *
 * Blockiness is the gradient-corrected step across the 8-pixel block edges in the sky, less the
 * same step measured inside the blocks (what the sky's own noise gives anywhere). 1.23.28
 * results: the grid is found at its own phase from any crop; a photo never compressed shows
 * none; a quality-95 JPEG shows a faint one, and smoothing it moves the photo by 0.12 levels on
 * average; at quality 30 smoothing takes blockiness from 0.53 to 0.08 levels before Dehaze and
 * from 1.71 to 0.16 after Dehaze +100; the texture band moves by 0.03 levels on average.
 */
class DeblockTest {
    private val w = 512
    private val h = 384
    private val skyRows = 0 until 240
    private val textureRows = 288 until 384

    private fun hash(x: Int, y: Int, s: Int): Float {
        var n = x * 374761393 + y * 668265263 + s * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        return (((n xor (n ushr 16)) and 0xFFFF) + 0.5f) / 65536f
    }

    private fun gauss(x: Int, y: Int, c: Int) = (sqrt(-2.0 * ln(hash(x, y, c * 2).toDouble())) * cos(6.2831853 * hash(x, y, c * 2 + 1))).toFloat()

    /** The scene before compression: sky gradient, a soft horizon, then coarse texture. */
    private fun scene(): IntArray = IntArray(w * h) { i ->
        val x = i % w
        val y = i / w
        val rgb = when {
            y < 260 -> {
                val t = y / 260f
                val s = x / w.toFloat()
                floatArrayOf(150f + 35f * t + 8f * s, 168f + 28f * t + 5f * s, 200f + 12f * t)
            }
            else -> {
                val v = 90f + 40f * hash(x / 3, y / 3, 7) + 20f * hash(x, y, 9)
                floatArrayOf(v, v * 0.95f, v * 0.8f)
            }
        }
        var o = 0xFF shl 24
        for ((c, shift) in intArrayOf(16, 8, 0).withIndex()) o = o or ((rgb[c] + 0.8f * gauss(x, y, c)).roundToInt().coerceIn(0, 255) shl shift)
        o
    }

    /**
     * A baseline JPEG round trip written out here (unit tests run without a JPEG codec): BT.601
     * YCbCr, 8x8 DCT, the standard luma and chroma tables scaled by the IJG quality formula,
     * rounding, and back. Chroma is kept at full size, so the only grid is the 8-pixel one.
     */
    private fun jpeg(src: IntArray, quality: Float): IntArray {
        val q = (quality * 100f).roundToInt().coerceIn(1, 100)
        val scale = if (q < 50) 5000 / q else 200 - 2 * q
        fun table(base: IntArray) = IntArray(64) { ((base[it] * scale + 50) / 100).coerceIn(1, 255) }
        val tables = arrayOf(table(LUMA_TABLE), table(CHROMA_TABLE), table(CHROMA_TABLE))
        val cosTable = Array(8) { x -> DoubleArray(8) { u -> cos((2 * x + 1) * u * Math.PI / 16) * (if (u == 0) sqrt(0.125) else 0.5) } }
        val planes = Array(3) { DoubleArray(w * h) }
        for (i in src.indices) {
            val r = ((src[i] shr 16) and 255).toDouble()
            val g = ((src[i] shr 8) and 255).toDouble()
            val b = (src[i] and 255).toDouble()
            planes[0][i] = 0.299 * r + 0.587 * g + 0.114 * b - 128
            planes[1][i] = -0.168736 * r - 0.331264 * g + 0.5 * b
            planes[2][i] = 0.5 * r - 0.418688 * g - 0.081312 * b
        }
        val block = DoubleArray(64)
        val coef = DoubleArray(64)
        for ((c, plane) in planes.withIndex()) for (by in 0 until h / 8) for (bx in 0 until w / 8) {
            for (y in 0 until 8) for (x in 0 until 8) block[y * 8 + x] = plane[(by * 8 + y) * w + bx * 8 + x]
            for (v in 0 until 8) for (u in 0 until 8) {
                var sum = 0.0
                for (y in 0 until 8) for (x in 0 until 8) sum += block[y * 8 + x] * cosTable[x][u] * cosTable[y][v]
                val step = tables[c][v * 8 + u]
                coef[v * 8 + u] = Math.round(sum / step) * step.toDouble()
            }
            for (y in 0 until 8) for (x in 0 until 8) {
                var sum = 0.0
                for (v in 0 until 8) for (u in 0 until 8) sum += coef[v * 8 + u] * cosTable[x][u] * cosTable[y][v]
                plane[(by * 8 + y) * w + bx * 8 + x] = sum
            }
        }
        return IntArray(w * h) { i ->
            val yy = planes[0][i] + 128
            val cb = planes[1][i]
            val cr = planes[2][i]
            val r = (yy + 1.402 * cr).roundToInt().coerceIn(0, 255)
            val g = (yy - 0.344136 * cb - 0.714136 * cr).roundToInt().coerceIn(0, 255)
            val b = (yy + 1.772 * cb).roundToInt().coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    private companion object {
        /** The JPEG standard's example quantisation tables (Annex K), row by row. */
        val LUMA_TABLE = intArrayOf(
            16, 11, 10, 16, 24, 40, 51, 61, 12, 12, 14, 19, 26, 58, 60, 55,
            14, 13, 16, 24, 40, 57, 69, 56, 14, 17, 22, 29, 51, 87, 80, 62,
            18, 22, 37, 56, 68, 109, 103, 77, 24, 35, 55, 64, 81, 104, 113, 92,
            49, 64, 78, 87, 103, 121, 120, 101, 72, 92, 95, 98, 112, 100, 103, 99,
        )
        val CHROMA_TABLE = intArrayOf(
            17, 18, 24, 47, 99, 99, 99, 99, 18, 21, 26, 66, 99, 99, 99, 99,
            24, 26, 56, 99, 99, 99, 99, 99, 47, 66, 99, 99, 99, 99, 99, 99,
            99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99,
            99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99,
        )
    }

    private fun luma(c: Int) = 0.2126 * ((c shr 16) and 255) + 0.7152 * ((c shr 8) and 255) + 0.0722 * (c and 255)

    /** Mean gradient-corrected step at block edges (x ≡ 0 mod 8) less inside blocks (x ≡ 4), both axes, sky only. */
    private fun blockiness(px: IntArray): Double {
        fun step(a: Int, b: Int, c: Int, d: Int): Double {
            val la = luma(px[a]); val lb = luma(px[b]); val lc = luma(px[c]); val ld = luma(px[d])
            return abs((lc - lb) - ((lb - la) + (ld - lc)) / 2)
        }
        var edge = 0.0
        var inside = 0.0
        var n = 0
        for (y in skyRows.first + 8 until skyRows.last - 8) for (x in 8 until w - 8) {
            val i = y * w + x
            if (x % 8 == 0) edge += step(i - 2, i - 1, i, i + 1)
            if (x % 8 == 4) inside += step(i - 2, i - 1, i, i + 1)
            if (y % 8 == 0) edge += step(i - 2 * w, i - w, i, i + w)
            if (y % 8 == 4) inside += step(i - 2 * w, i - w, i, i + w)
            if (x % 8 == 0) n++
        }
        return (edge - inside) / (2.0 * n)
    }

    private fun deblocked(px: IntArray, grid: BlockGrid): IntArray {
        val n = px.size
        val r = FloatArray(n) { ((px[it] shr 16) and 255) / 255f }
        val g = FloatArray(n) { ((px[it] shr 8) and 255) / 255f }
        val b = FloatArray(n) { (px[it] and 255) / 255f }
        Deblock.apply(r, g, b, w, h, 0, 0, grid)
        return IntArray(n) {
            (0xFF shl 24) or ((r[it] * 255f).roundToInt().coerceIn(0, 255) shl 16) or
                ((g[it] * 255f).roundToInt().coerceIn(0, 255) shl 8) or (b[it] * 255f).roundToInt().coerceIn(0, 255)
        }
    }

    private fun develop(px: IntArray, blocks: BlockGrid?): IntArray {
        val u = DevelopUniforms(DevelopSettings.DEFAULT.with(DevelopParam.DEHAZE, 100f), DevelopFrame(1f, w.toFloat(), h.toFloat(), blocks = blocks))
        val out = IntArray(px.size)
        DevelopCpu.develop(px, w, h, 0, 0, u, DevelopAnalysis.of(px, w, h), out)
        return out
    }

    @Test
    fun theGridIsFoundAtItsOwnPhaseFromAnyCrop() {
        val px = jpeg(scene(), 0.3f)
        assertEquals(BlockGrid(0, 0), BlockGrid.detect(px, w, h))
        val cw = w - 3
        val ch = h - 5
        val crop = IntArray(cw * ch) { px[(it / cw + 5) * w + it % cw + 3] }
        assertEquals("crop at its photo position", BlockGrid(0, 0), BlockGrid.detect(crop, cw, ch, 3, 5))
        assertEquals("crop as its own image", BlockGrid(5, 3), BlockGrid.detect(crop, cw, ch))
    }

    @Test
    fun aPhotoNeverCompressedShowsNoGridAndACameraJpegIsBarelyTouched() {
        assertNull("never compressed", BlockGrid.detect(scene(), w, h))
        val camera = jpeg(scene(), 0.95f)
        val grid = BlockGrid.detect(camera, w, h)
        if (grid != null) {
            // A faint grid may still be found; smoothing must then leave the photo as it is.
            val out = deblocked(camera, grid)
            val moved = camera.indices.sumOf { abs(luma(out[it]) - luma(camera[it])) } / camera.size
            println("DEBLOCK q95 grid $grid moved ${"%.3f".format(moved)}")
            assertTrue("a camera JPEG moves by $moved levels", moved < 0.3)
        }
    }

    @Test
    fun blockStepsInASkyAreSmoothedBeforeAndAfterDehaze() {
        val px = jpeg(scene(), 0.3f)
        val grid = BlockGrid.detect(px, w, h)!!
        val before = blockiness(px)
        val after = blockiness(deblocked(px, grid))
        val hazed = blockiness(develop(px, null))
        val hazedSmoothed = blockiness(develop(px, grid))
        println("DEBLOCK raw ${"%.3f".format(before)} -> ${"%.3f".format(after)}; dehaze ${"%.3f".format(hazed)} -> ${"%.3f".format(hazedSmoothed)}")
        assertTrue("the JPEG has blocks to smooth: $before", before > 0.15)
        assertTrue("raw blockiness $before -> $after", after <= before * 0.4)
        assertTrue("after Dehaze $hazed -> $hazedSmoothed", hazedSmoothed <= hazed * 0.4)
    }

    @Test
    fun textureIsLeftAlone() {
        val px = jpeg(scene(), 0.3f)
        val out = deblocked(px, BlockGrid.detect(px, w, h)!!)
        var moved = 0.0
        var n = 0
        for (y in textureRows) for (x in 0 until w) {
            moved += abs(luma(out[y * w + x]) - luma(px[y * w + x]))
            n++
        }
        println("DEBLOCK texture moved ${"%.3f".format(moved / n)}")
        assertTrue("texture moved by ${moved / n} levels", moved / n < 0.5)
    }

    @Test
    fun smoothingIsOffWithoutDehazeOrAwayFromFullSize() {
        val grid = BlockGrid(0, 0)
        val off = DevelopUniforms(DevelopSettings.DEFAULT, DevelopFrame(1f, w.toFloat(), h.toFloat(), blocks = grid))
        val small = DevelopUniforms(DevelopSettings.DEFAULT.with(DevelopParam.DEHAZE, 100f), DevelopFrame(0.5f, w.toFloat(), h.toFloat(), blocks = grid))
        val on = DevelopUniforms(DevelopSettings.DEFAULT.with(DevelopParam.DEHAZE, 100f), DevelopFrame(1f, w.toFloat(), h.toFloat(), blocks = grid))
        assertTrue(!off.deblock && !small.deblock && on.deblock)
        assertTrue("pad covers the smoothing's reach", on.pad >= off.pad + Deblock.REACH)
    }
}
