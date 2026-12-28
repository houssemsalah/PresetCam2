package com.presetcam.perf

import com.presetcam.domain.develop.DevelopAnalysis
import com.presetcam.domain.develop.DevelopCpu
import com.presetcam.domain.develop.DevelopFrame
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.DevelopUniforms
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.Pt
import com.presetcam.domain.retouch.RetouchEngine
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RgbImage
import com.presetcam.domain.stack.ArgbFrame
import com.presetcam.domain.stack.OffsetField
import com.presetcam.domain.stack.StackMerger
import com.presetcam.domain.stack.StackTone
import com.presetcam.domain.stack.SuperResolution
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Speed of the processing that runs after the shutter, on the JVM, so every build measures it
 * (docs/design/ci-benchmarks.md). Run only with -Pbenchmarks=true: the normal unit-test run skips
 * this package. The numbers are compared with earlier builds by tools/perf/compare_perf.py.
 *
 * The inputs are fixed (seeded) so a change in time comes from the code, not the data.
 */
class ProcessingBenchmarkTest {

    /** A 4-frame Smart merge at 2 MP: alignment, accumulation and the final tone pass. */
    @Test
    fun stackMerge4Frames() {
        val w = 1600
        val h = 1200
        val frames = listOf(frame(w, h, 0f, 0f, 1), frame(w, h, 2.4f, -1.3f, 2), frame(w, h, -3.1f, 2.2f, 3), frame(w, h, 0.6f, 4.7f, 4))
        val m = Bench.measure("stack_merge_4_frames", setup = { frames }) { input ->
            val merger = StackMerger(input[0])
            for (next in input.drop(1)) {
                val prepared = merger.prepare(next)
                merger.accumulate(next, prepared, 0, h)
                merger.frameDone(prepared)
            }
            Bench.consume(merger.result(StackTone(0.1f, 0.4f)).pixels[w * h / 2])
        }
        assertTrue(m.median > 0.0)
    }

    /** The RAW multi-frame super-resolution merge: 4 frames of 1 MP to 2x, four strips at a time. */
    @Test
    fun superResolution2x() {
        val w = 1000
        val h = 750
        val reference = frame(w, h, 0f, 0f, 5)
        val others = listOf(0.5f to 0f, 0f to 0.5f, 0.5f to 0.5f).mapIndexed { i, (dx, dy) ->
            SuperResolution.Aligned(frame(w, h, dx, dy, 6 + i), OffsetField.uniform(-dx, -dy, w, h))
        }
        val m = Bench.measure("super_resolution_2x", setup = { reference }) { ref ->
            Bench.consume(SuperResolution.merge(ref, others, 2f, noiseSigma = 2f, threads = 4).frame.pixels[w * h])
        }
        assertTrue(m.median > 0.0)
    }

    /** The CPU develop path at 1 MP with the tools a preset typically moves, detail and effects included. */
    @Test
    fun developCpu() {
        val w = 1200
        val h = 900
        val px = frame(w, h, 0f, 0f, 9).pixels
        val settings = DevelopSettings().with(
            mapOf(
                DevelopParam.EXPOSURE to 0.4f,
                DevelopParam.CONTRAST to 20f,
                DevelopParam.HIGHLIGHTS to -40f,
                DevelopParam.SHADOWS to 35f,
                DevelopParam.TEMPERATURE to 8f,
                DevelopParam.VIBRANCE to 15f,
                DevelopParam.TEXTURE to 20f,
                DevelopParam.CLARITY to 15f,
                DevelopParam.DEHAZE to 10f,
                DevelopParam.VIGNETTE to -20f,
                DevelopParam.GRAIN to 15f,
                DevelopParam.SHARPENING to 40f,
            ),
        )
        val uniforms = DevelopUniforms(settings, DevelopFrame(1f, w.toFloat(), h.toFloat()))
        val analysis = DevelopAnalysis.of(px, w, h)
        val out = IntArray(w * h)
        val m = Bench.measure("develop_cpu_1mp", setup = { px }) { input ->
            DevelopCpu.develop(input, w, h, 0, 0, uniforms, analysis, out)
            Bench.consume(out[w * h / 2])
        }
        assertTrue(m.median > 0.0)
    }

    /** Portrait retouch on a 1200 x 1200 face with every default tool on. */
    @Test
    fun retouchPortrait() {
        val k = 3f
        val size = 1200
        val face = face(k)
        val m = Bench.measure("retouch_portrait", setup = { portrait(size, k) }) { image ->
            RetouchEngine.retouch(image, face, RetouchSettings(enabled = true))
            Bench.consume((image.r.values[size * size / 2] * 255f).toInt())
        }
        assertTrue(m.median > 0.0)
    }

    private fun frame(w: Int, h: Int, dx: Float, dy: Float, seed: Int): ArgbFrame {
        val r = Random(seed)
        return ArgbFrame(w, h, IntArray(w * h) { i ->
            val x = i % w + dx
            val y = i / w + dy
            val v = 0.4f + 0.2f * sin(x * 0.021f) * sin(y * 0.017f) + 0.1f * sin(x * 0.7f + y * 0.4f) + (r.nextFloat() - 0.5f) * 0.04f
            val c = (v * 255f).toInt().coerceIn(0, 255)
            -0x1000000 or (c shl 16) or ((255 - c) shl 8) or (c / 2)
        })
    }

    private fun contours(k: Float): FaceContours {
        fun p(x: Float, y: Float) = Pt(x * k, y * k)
        fun line(from: Pt, to: Pt, n: Int): List<Pt> = (0 until n).map { i -> from + (to - from) * (i / (n - 1f)) }
        return FaceContours(
            oval = FaceContours.ellipse(p(200f, 210f), 130f * k, 170f * k, 0f, 36),
            leftEye = FaceContours.ellipse(p(150f, 170f), 25f * k, 10f * k, 0f, 16),
            rightEye = FaceContours.ellipse(p(250f, 170f), 25f * k, 10f * k, 0f, 16),
            leftBrowTop = line(p(120f, 135f), p(180f, 135f), 5),
            leftBrowBottom = line(p(120f, 145f), p(180f, 145f), 5),
            rightBrowTop = line(p(220f, 135f), p(280f, 135f), 5),
            rightBrowBottom = line(p(220f, 145f), p(280f, 145f), 5),
            upperLipTop = line(p(160f, 290f), p(240f, 290f), 11),
            upperLipBottom = line(p(165f, 300f), p(235f, 300f), 9),
            lowerLipTop = line(p(165f, 315f), p(235f, 315f), 9),
            lowerLipBottom = line(p(160f, 325f), p(240f, 325f), 9),
        )
    }

    private fun face(k: Float): FaceLandmarks = FaceLandmarks(Box(70f * k, 40f * k, 330f * k, 380f * k), contours(k))

    private fun portrait(size: Int, k: Float): RgbImage {
        val image = RgbImage.blank(size, size)
        val random = Random(42)
        val c = contours(k)
        val eyes = Plane(size, size)
        Raster.fillPolygon(eyes, c.leftEyePolygon(), 1f)
        Raster.fillPolygon(eyes, c.rightEyePolygon(), 1f)
        val mouth = Plane(size, size)
        Raster.fillPolygon(mouth, c.mouthPolygon(), 1f)
        for (i in 0 until size * size) {
            val n = (random.nextFloat() - 0.5f) * 2f * 0.03f * sqrt(3f)
            val (r, g, b) = when {
                eyes.values[i] > 0f -> Triple(0.08f, 0.07f, 0.07f)
                mouth.values[i] > 0f -> Triple(0.85f, 0.80f, 0.60f)
                else -> Triple(0.80f, 0.60f, 0.50f)
            }
            image.r.values[i] = r + n
            image.g.values[i] = g + n
            image.b.values[i] = b + n
        }
        return image
    }
}
