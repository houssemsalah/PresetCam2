package com.presetcam.domain.quality

import com.presetcam.domain.stack.ArgbFrame
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * A test scene with known ground truth: a smooth lower band (to measure noise), a block of fine
 * detail at the top right (to measure detail), medium texture elsewhere, an optional bright
 * window (to clip) and an optional dark subject that can move between frames (to ghost).
 * Rendered in linear light, scaled by [render]'s gain, then encoded with a 2.2 gamma like a JPEG.
 */
class SyntheticScene(val width: Int, val height: Int) {

    /** Linear-light value of the static scene at a position. */
    private fun linear(x: Float, y: Float, window: Boolean): Float {
        val base = when {
            y >= height * 0.72f -> 0.20f + 0.06f * sin(x * 0.02f) // smooth band
            x >= width * 0.55f && y <= height * 0.4f -> 0.22f + 0.14f * sin(x * 1.3f) * sin(y * 1.1f) // fine detail
            else -> 0.25f + 0.10f * sin(x * 0.09f) * sin(y * 0.07f) + 0.05f * sin(x * 0.31f + y * 0.23f)
        }
        val bright = window && x in 60f..150f && y in 20f..70f
        return if (bright) base * WINDOW_GAIN else base
    }

    fun render(
        shiftX: Float = 0f,
        shiftY: Float = 0f,
        noise: Float = 0f,
        gain: Float = 1f,
        seed: Int = 0,
        subjectX: Int? = null,
        window: Boolean = false,
        blur: Boolean = false,
        subjectLevel: Float = SUBJECT_LEVEL,
    ): ArgbFrame {
        val random = Random(seed)
        val pixels = IntArray(width * height) { i ->
            val x = (i % width) + shiftX
            val y = (i / width) + shiftY
            var lin = if (blur) {
                var s = 0f
                for (dy in -1..1) for (dx in -1..1) s += linear(x + dx, y + dy, window)
                s / 9f
            } else {
                linear(x, y, window)
            }
            if (subjectX != null && x in subjectX.toFloat()..(subjectX + SUBJECT_W).toFloat() && y in SUBJECT_Y0..SUBJECT_Y1) lin = subjectLevel
            var v = (lin * gain).coerceAtLeast(0f).pow(1f / GAMMA)
            if (noise > 0f) v += (random.nextFloat() + random.nextFloat() + random.nextFloat() - 1.5f) * 2f * noise
            val c = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
            -0x1000000 or (c shl 16) or (c shl 8) or c
        }
        return ArgbFrame(width, height, pixels)
    }

    private companion object {
        const val GAMMA = 2.2f
        const val WINDOW_GAIN = 6f
        const val SUBJECT_W = 34
        const val SUBJECT_Y0 = 88f
        const val SUBJECT_Y1 = 136f
        const val SUBJECT_LEVEL = 0.02f
    }
}
