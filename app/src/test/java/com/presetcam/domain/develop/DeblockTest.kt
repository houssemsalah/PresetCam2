package com.presetcam.domain.develop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * JPEG block smoothing ahead of Dehaze (1.23.26 review, DEV-MIX-07: a heavily compressed sky
 * broke into tiles at Dehaze +100). The fixture is a hazy sky gradient over a band of texture,
 * saved as a JPEG at quality 0.3 the way a messaging app recompresses a photo, then decoded.
 *
 * Blockiness is the gradient-corrected step across the 8-pixel block edges in the sky, less the
 * same step measured inside the blocks (what the sky's own noise gives anywhere). 1.23.28
 * results: the grid is found at its own phase from any crop; a photo never compressed shows
 * none; a quality-95 JPEG shows a faint one, and smoothing it moves the photo by 0.17 levels on
 * average; at quality 0.3 smoothing takes blockiness from 0.50 to 0.07 levels before Dehaze and
 * from 1.36 to 0.12 after Dehaze +100; the texture band moves by 0.03 levels on average.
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

    private fun jpeg(src: IntArray, quality: Float): IntArray {
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        img.setRGB(0, 0, w, h, src, 0, w)
        val bytes = ByteArrayOutputStream()
        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        ImageIO.createImageOutputStream(bytes).use { out ->
            writer.output = out
            val p = writer.defaultWriteParam
            p.compressionMode = ImageWriteParam.MODE_EXPLICIT
            p.compressionQuality = quality
            writer.write(null, IIOImage(img, null, null), p)
        }
        writer.dispose()
        val back = ImageIO.read(ByteArrayInputStream(bytes.toByteArray()))
        return back.getRGB(0, 0, w, h, null, 0, w)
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
