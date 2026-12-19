package com.presetcam.domain.stack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Multi-frame zoom on synthetic handheld bursts with known ground truth. Each frame integrates an
 * analytic scene over its pixels (like a sensor), at a sub-pixel offset, with noise and 8-bit
 * rounding. The merge must resolve detail a single frame cannot, without ghosts, and must not
 * claim extra detail when the frames did not move.
 */
class SuperResZoomTest {
    private val size = 256

    /** Analytic scene in frame-pixel coordinates (0..1 linear-ish value). */
    private fun interface Scene {
        fun at(x: Double, y: Double): Double
    }

    /** Zone plate over a gentle texture: frequency rises from 0 at the centre to ~0.8 cycles/pixel at the crop edge. */
    private val zonePlate = Scene { x, y ->
        val cx = size / 2.0
        val cy = size / 2.0
        val dx = x - cx
        val dy = y - cy
        val r2 = dx * dx + dy * dy
        val k = 0.8 / 64.0
        val texture = 0.08 * sin(x * 0.11) * sin(y * 0.09) + 0.05 * sin(x * 0.043 + y * 0.067)
        val plate = if (r2 < 70.0 * 70.0) 0.28 * cos(PI * k * r2) else 0.0
        0.5 + texture + plate
    }

    /** Broad-spectrum texture (fabric, foliage, print): 48 gratings up to 0.7 cycles per pixel, weaker as they get finer. */
    private val texture: Scene = run {
        val r = Random(42)
        val n = 48
        val fx = DoubleArray(n)
        val fy = DoubleArray(n)
        val amp = DoubleArray(n)
        val phase = DoubleArray(n)
        for (k in 0 until n) {
            val f = 0.02 + r.nextDouble() * 0.68
            val a = r.nextDouble() * PI
            fx[k] = 2 * PI * f * cos(a)
            fy[k] = 2 * PI * f * sin(a)
            amp[k] = 0.06 / (1 + 3 * f)
            phase[k] = r.nextDouble() * 2 * PI
        }
        Scene { x, y ->
            var v = 0.5
            for (k in 0 until n) v += amp[k] * sin(fx[k] * x + fy[k] * y + phase[k])
            v
        }
    }

    /** A slanted edge (5 degrees) through the centre, on gentle texture for alignment. */
    private val slantedEdge = Scene { x, y ->
        val cx = size / 2.0
        val cy = size / 2.0
        val angle = 5.0 * PI / 180.0
        val d = (x - cx) * cos(angle) + (y - cy) * sin(angle)
        val texture = 0.06 * sin(x * 0.13) * sin(y * 0.11) + 0.04 * sin(x * 0.37 + y * 0.29)
        val edge = if (abs(x - cx) < 40 && abs(y - cy) < 40) (if (d > 0) 0.25 else -0.25) else 0.0
        0.5 + texture + edge
    }

    /** One frame: [scene] shifted by (sx, sy), integrated over each pixel (4x4 samples), noisy, 8-bit. */
    private fun render(scene: Scene, sx: Double, sy: Double, noise: Double, seed: Int, square: Pair<Int, Int>? = null): ArgbFrame {
        val random = Random(seed)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                var s = 0.0
                for (j in 0 until SS) for (i in 0 until SS) {
                    s += scene.at(x + (i + 0.5) / SS + sx, y + (j + 0.5) / SS + sy)
                }
                var v = s / (SS * SS)
                if (square != null && x in square.first until square.first + 30 && y in square.second until square.second + 30) v = 0.05
                v += gaussian(random) * noise
                val c = (v * 255 + 0.5).toInt().coerceIn(0, 255)
                pixels[y * size + x] = -0x1000000 or (c shl 16) or (c shl 8) or c
            }
        }
        return ArgbFrame(size, size, pixels)
    }

    private fun gaussian(r: Random): Double {
        var s = 0.0
        repeat(4) { s += r.nextDouble() }
        return (s - 2.0) * sqrt(3.0)
    }

    /** Ground truth at the merge's output grid: the scene integrated over each output pixel. */
    private fun truth(scene: Scene, zoom: SuperResZoom, width: Int, height: Int, scale: Float): FloatArray {
        val out = FloatArray(width * height)
        val px = 1.0 / scale
        for (y in 0 until height) for (x in 0 until width) {
            var s = 0.0
            for (j in 0 until SS) for (i in 0 until SS) {
                s += scene.at(zoom.cropX + (x + (i + 0.5) / SS) * px, zoom.cropY + (y + (j + 0.5) / SS) * px)
            }
            out[y * width + x] = (s / (SS * SS) * 255).toFloat()
        }
        return out
    }

    /** The plain digital zoom: the reference's crop enlarged bilinearly to the same size. */
    private fun cropZoom(frame: ArgbFrame, zoom: SuperResZoom, width: Int, height: Int, scale: Float): FloatArray {
        val out = FloatArray(width * height)
        for (y in 0 until height) for (x in 0 until width) {
            val fx = (zoom.cropX + (x + 0.5) / scale - 0.5).coerceIn(0.0, size - 1.0)
            val fy = (zoom.cropY + (y + 0.5) / scale - 0.5).coerceIn(0.0, size - 1.0)
            val x0 = floor(fx).toInt()
            val y0 = floor(fy).toInt()
            val x1 = minOf(x0 + 1, size - 1)
            val y1 = minOf(y0 + 1, size - 1)
            val tx = fx - x0
            val ty = fy - y0
            fun v(xx: Int, yy: Int) = (frame.pixels[yy * size + xx] and 0xFF).toDouble()
            out[y * width + x] = ((v(x0, y0) * (1 - tx) + v(x1, y0) * tx) * (1 - ty) + (v(x0, y1) * (1 - tx) + v(x1, y1) * tx) * ty).toFloat()
        }
        return out
    }

    private fun gray(frame: ArgbFrame) = FloatArray(frame.pixels.size) { (frame.pixels[it] and 0xFF).toFloat() }

    private fun psnr(a: FloatArray, b: FloatArray, border: Int, width: Int): Double {
        var sum = 0.0
        var n = 0
        val height = a.size / width
        for (y in border until height - border) for (x in border until width - border) {
            val d = a[y * width + x] - b[y * width + x]
            sum += d * d
            n++
        }
        return 10 * log10(255.0 * 255.0 / (sum / n))
    }

    private fun burst(scene: Scene, shifts: List<Pair<Double, Double>>, noise: Double, square: List<Pair<Int, Int>?>? = null) =
        shifts.mapIndexed { i, (sx, sy) -> render(scene, sx, sy, noise, 100 + i, square?.get(i)) }

    private fun handheldShifts(seed: Int, n: Int = ZoomMerge.FRAMES): List<Pair<Double, Double>> {
        val r = Random(seed)
        return List(n) { if (it == 0) 0.0 to 0.0 else (r.nextDouble() * 4 - 2) to (r.nextDouble() * 4 - 2) }
    }

    private fun merge(frames: List<ArgbFrame>, factor: Float, sharpen: Float = 0f): Pair<SuperResZoom, SuperResZoom.Result> {
        val zoom = SuperResZoom(frames[0], factor)
        zoom.accumulateReference(0, zoom.outHeight)
        for (frame in frames.drop(1)) {
            val prepared = zoom.prepare(frame)
            zoom.accumulate(frame, prepared, 0, zoom.outHeight / 2)
            zoom.accumulate(frame, prepared, zoom.outHeight / 2, zoom.outHeight)
            zoom.frameDone(prepared)
        }
        return zoom to zoom.result(sharpen)
    }

    @Test
    fun `handheld burst resolves detail a crop cannot`() {
        val frames = burst(texture, handheldShifts(7), noise = 1.5 / 255)
        val (zoom, result) = merge(frames, 2f)
        assertEquals(2f, result.scale, 0.001f)
        assertEquals(zoom.cropWidth * 2, result.frame.width)
        val truth = truth(texture, zoom, result.frame.width, result.frame.height, result.scale)
        val merged = psnr(gray(result.frame), truth, 8, result.frame.width)
        val crop = psnr(cropZoom(frames[0], zoom, result.frame.width, result.frame.height, result.scale), truth, 8, result.frame.width)
        for ((i, f) in frames.withIndex().drop(1)) {
            val pr = zoom.prepare(f)
            val (sx, sy) = handheldShifts(7)[i]
            var e = 0.0
            var m = 0.0
            for (k in pr.field.dx.indices) { e = maxOf(e, abs(pr.field.dx[k] + sx), abs(pr.field.dy[k] + sy)); m += abs(pr.field.dx[k] + sx) + abs(pr.field.dy[k] + sy) }
            println("mean err %.3f tiles %d".format(m / (2 * pr.field.dx.size), pr.field.dx.size))
            println("frame $i shift %.3f %.3f field0 %.3f %.3f maxerr %.3f acc %.2f".format(sx, sy, pr.field.dx[pr.field.dx.size / 2], pr.field.dy[pr.field.dy.size / 2], e, pr.accepted))
        }
        run {
            val w = result.frame.width
            val g = gray(result.frame)
            val c = cropZoom(frames[0], zoom, w, result.frame.height, result.scale)
            val row = result.frame.height / 2
            println("w $w h ${result.frame.height} crop ${zoom.cropX},${zoom.cropY} ${zoom.cropWidth}")
            println("truth " + (100 until 156 step 4).joinToString { "%.0f".format(truth[row * w + it]) })
            println("crop  " + (100 until 156 step 4).joinToString { "%.0f".format(c[row * w + it]) })
            println("merge " + (100 until 156 step 4).joinToString { "%.0f".format(g[row * w + it]) })
            println("truth0 " + (0 until 40 step 4).joinToString { "%.0f".format(truth[row * w + it]) })
            println("merge0 " + (0 until 40 step 4).joinToString { "%.0f".format(g[row * w + it]) })
        }
        println("texture: merged %.2f dB, crop %.2f dB, coverage %.2f, gain %.2f".format(merged, crop, result.coverage, result.detailGain))
        assertTrue("merged $merged dB vs crop $crop dB", merged > crop + 2.0)
        assertTrue(result.coverage >= ZoomMerge.FULL_COVERAGE)
        assertTrue(result.detailGain > 1.3f)
    }

    @Test
    fun `merge sharpens a slanted edge beyond the crop`() {
        val frames = burst(slantedEdge, handheldShifts(11), noise = 1.0 / 255)
        val (zoom, result) = merge(frames, 2f)
        val crop = cropZoom(frames[0], zoom, result.frame.width, result.frame.height, result.scale)
        val mergedMtf = Mtf.mtf50(gray(result.frame), result.frame.width, result.frame.height, 5.0, result.scale.toDouble())
        val cropMtf = Mtf.mtf50(crop, result.frame.width, result.frame.height, 5.0, result.scale.toDouble())
        println("slanted edge MTF50 (cycles per frame pixel): merged %.3f, crop %.3f, ratio %.2f, estimate %.2f".format(mergedMtf, cropMtf, mergedMtf / cropMtf, result.detailGain))
        assertTrue("merged $mergedMtf vs crop $cropMtf", mergedMtf > cropMtf * 1.2)
        // The note's estimate must not claim more than the measured gain.
        assertTrue("estimate ${result.detailGain} vs measured ${mergedMtf / cropMtf}", result.detailGain <= mergedMtf / cropMtf + 0.1)
    }

    @Test
    fun `a moving subject does not ghost`() {
        val squares = listOf(null, 40 to 120, 60 to 120, 80 to 120, 100 to 120, 120 to 120, 140 to 120, 160 to 120)
        val frames = burst(zonePlate, handheldShifts(3), noise = 1.5 / 255, square = squares)
        val (zoom, result) = merge(frames, 2f)
        // Where the square passed in other frames but not in the reference, the output must stay scene-bright.
        var dark = 0
        var checked = 0
        val w = result.frame.width
        for (y in 0 until result.frame.height) for (x in 0 until w) {
            val fx = zoom.cropX + x / result.scale
            val fy = zoom.cropY + y / result.scale
            if (fx !in 100.0..185.0 || fy !in 125.0..145.0) continue
            checked++
            if ((result.frame.pixels[y * w + x] and 0xFF) < 70) dark++
        }
        println("ghost check: $dark of $checked pixels dark, acceptance %.2f".format(result.acceptance))
        assertTrue(checked > 500)
        assertTrue("$dark dark pixels", dark < checked / 100)
    }

    @Test
    fun `a still burst is not passed off as extra detail`() {
        val shifts = List(ZoomMerge.FRAMES) { 0.0 to 0.0 }
        val frames = burst(zonePlate, shifts, noise = 1.5 / 255)
        val (zoom, result) = merge(frames, 2f)
        assertEquals(1f, result.scale, 0.001f)
        assertEquals(zoom.cropWidth, result.frame.width)
        assertEquals(1f, result.detailGain, 0.001f)
        val note = ZoomMerge.note(20f, result.frames, result, result.frame.width, result.frame.height)
        assertTrue(note, note.contains("not extra detail"))
    }

    @Test
    fun `zoom planning stays within three times the camera`() {
        assertEquals(1f, ZoomMerge.factor(8f, 10f), 0f)
        assertEquals(1f, ZoomMerge.factor(10.1f, 10f), 0f)
        assertEquals(2f, ZoomMerge.factor(20f, 10f), 0.0001f)
        assertEquals(3f, ZoomMerge.factor(45f, 10f), 0f)
        assertEquals(30f, ZoomMerge.maxZoom(10f), 0f)
        assertEquals(1f, ZoomMerge.detailGain(2f, 0f), 0f)
        assertTrue(ZoomMerge.detailGain(2f, 1f) <= 2f)
    }

    @Test
    fun `area resampling keeps the mean`() {
        val src = FloatArray(40 * 30) { (it % 7).toFloat() }
        val out = Resample.area(src, 40, 30, 27, 20)
        assertEquals(src.average(), out.average(), 0.02)
    }

    private companion object {
        const val SS = 4
    }
}

/** Slanted-edge MTF50 (ISO 12233 style, simplified): edge spread → line spread → spectrum. */
internal object Mtf {
    /**
     * MTF50 in cycles per frame pixel of a near-vertical edge at [angleDeg] in the centre of [img]
     * ([scale] output pixels per frame pixel).
     */
    fun mtf50(img: FloatArray, w: Int, h: Int, angleDeg: Double, scale: Double): Double {
        val angle = angleDeg * PI / 180.0
        val cx = w / 2.0
        val cy = h / 2.0
        val half = 30 * scale
        val bins = 4
        val span = (12 * scale).toInt()
        val sum = DoubleArray(2 * span * bins)
        val count = IntArray(2 * span * bins)
        for (y in (cy - half).toInt() until (cy + half).toInt()) for (x in (cx - half).toInt() until (cx + half).toInt()) {
            // Signed distance to the edge in output pixels (edge through the centre at the scene angle).
            val d = ((x + 0.5 - cx) * cos(angle) + (y + 0.5 - cy) * sin(angle))
            val b = ((d + span) * bins).toInt()
            if (b < 0 || b >= sum.size) continue
            sum[b] += img[y * w + x]
            count[b]++
        }
        val esf = DoubleArray(sum.size) { if (count[it] > 0) sum[it] / count[it] else Double.NaN }
        for (i in esf.indices) if (esf[i].isNaN()) esf[i] = if (i > 0) esf[i - 1] else 0.0
        val lsf = DoubleArray(esf.size - 1) { esf[it + 1] - esf[it] }
        // Hann window around the peak.
        val n = lsf.size
        for (i in 0 until n) lsf[i] *= 0.5 - 0.5 * cos(2 * PI * i / (n - 1))
        val dc = lsf.sum()
        val sampleSpacing = 1.0 / (bins * scale) // frame pixels per bin
        var prev = 1.0
        var f = 0.0
        val df = 0.005
        while (f < 1.5) {
            f += df
            var re = 0.0
            var im = 0.0
            for (i in 0 until n) {
                val ph = 2 * PI * f * i * sampleSpacing
                re += lsf[i] * cos(ph)
                im += lsf[i] * sin(ph)
            }
            val m = sqrt(re * re + im * im) / dc
            if (m < 0.5) {
                return f - df * (0.5 - m) / (prev - m)
            }
            prev = m
        }
        return 1.5
    }
}
