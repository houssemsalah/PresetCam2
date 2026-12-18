package com.presetcam.domain.stack

import com.presetcam.domain.quality.ImageQuality
import com.presetcam.domain.quality.Region
import com.presetcam.domain.quality.SyntheticScene
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StackToneTest {
    private fun channels(frame: ArgbFrame): Triple<FloatArray, FloatArray, FloatArray> = Triple(
        FloatArray(frame.pixels.size) { ((frame.pixels[it] shr 16) and 0xFF) / 255f },
        FloatArray(frame.pixels.size) { ((frame.pixels[it] shr 8) and 0xFF) / 255f },
        FloatArray(frame.pixels.size) { (frame.pixels[it] and 0xFF) / 255f },
    )

    private fun tone(frame: ArgbFrame, tone: StackTone): ArgbFrame {
        val (r, g, b) = channels(frame)
        return StackTone.apply(frame.width, frame.height, r, g, b, tone)
    }

    private fun grey(width: Int, height: Int, value: (Int, Int) -> Float): ArgbFrame =
        ArgbFrame(width, height, IntArray(width * height) { i ->
            val c = (value(i % width, i / width) * 255f + 0.5f).toInt().coerceIn(0, 255)
            -0x1000000 or (c shl 16) or (c shl 8) or c
        })

    @Test
    fun sharpeningLeavesNoDarkRingAroundALight() {
        val dark = 0.08f
        val frame = grey(64, 64) { x, y -> if (x in 30..34 && y in 30..34) 1f else dark }
        val out = tone(frame, StackTone.night(8))
        var ringMin = 1f
        for (y in 26..38) for (x in 26..38) {
            if (x in 30..34 && y in 30..34) continue
            ringMin = minOf(ringMin, ImageQuality.green(out, x, y).toFloat() / 255f)
        }
        assertTrue("ring $ringMin", ringMin >= dark - 3f / 255f)
    }

    @Test
    fun sharpeningDoesNotAmplifyNoiseOnFlatAreas() {
        val random = Random(4)
        val frame = grey(96, 96) { _, _ -> 0.45f + (random.nextFloat() - 0.5f) * 0.06f }
        val truth = grey(96, 96) { _, _ -> 0.45f }
        val whole = Region(4, 4, 92, 92)
        val before = ImageQuality.residualNoise(frame, truth, whole)
        val after = ImageQuality.residualNoise(tone(frame, StackTone.smart()), truth, whole)
        assertTrue("noise $before -> $after", after <= before * 1.08)
    }

    @Test
    fun sharpeningStillRaisesRealDetail() {
        val scene = SyntheticScene(160, 120)
        val frame = scene.render(blur = true)
        val truth = scene.render()
        val texture = Region(100, 8, 152, 44)
        val before = ImageQuality.detailRetention(frame, truth, texture)
        val after = ImageQuality.detailRetention(tone(frame, StackTone.smart()), truth, texture)
        assertTrue("detail $before -> $after", after > before * 1.05)
    }

    @Test
    fun liftedShadowsKeepTheirLocalContrast() {
        val frame = SyntheticScene(160, 120).render(gain = 0.25f)
        val area = Region(10, 10, 80, 60)
        val out = tone(frame, StackTone.night(8))
        val meanBefore = mean(frame, area)
        val meanAfter = mean(out, area)
        assertTrue("brighter $meanBefore -> $meanAfter", meanAfter > meanBefore * 1.1)
        val contrastBefore = spread(frame, area) / meanBefore
        val contrastAfter = spread(out, area) / meanAfter
        assertTrue("relative contrast $contrastBefore -> $contrastAfter", contrastAfter >= contrastBefore * 0.9)
    }

    private fun mean(frame: ArgbFrame, area: Region): Double {
        var sum = 0.0
        for (y in area.y0 until area.y1) for (x in area.x0 until area.x1) sum += ImageQuality.green(frame, x, y)
        return sum / area.area
    }

    /** Standard deviation of the green channel: the scene's tonal variation inside [area]. */
    private fun spread(frame: ArgbFrame, area: Region): Double {
        val m = mean(frame, area)
        var sum = 0.0
        for (y in area.y0 until area.y1) for (x in area.x0 until area.x1) {
            val d = ImageQuality.green(frame, x, y) - m
            sum += d * d
        }
        return kotlin.math.sqrt(sum / area.area)
    }
}
