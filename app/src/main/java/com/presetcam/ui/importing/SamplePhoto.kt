package com.presetcam.ui.importing

import com.presetcam.domain.develop.DevelopAuto
import kotlin.math.sqrt

/**
 * A small made-up scene to preview imported styles on when no photo is given: sky, foliage,
 * a skin tone, saturated patches and a grey ramp, so warm/cool shifts, saturation, contrast
 * and faded blacks all show.
 */
internal object SamplePhoto {
    const val WIDTH: Int = 180
    const val HEIGHT: Int = 120

    fun pixels(): IntArray {
        val px = IntArray(WIDTH * HEIGHT)
        for (y in 0 until HEIGHT) {
            for (x in 0 until WIDTH) {
                val fy = y / (HEIGHT - 1f)
                val fx = x / (WIDTH - 1f)
                var r: Float
                var g: Float
                var b: Float
                when {
                    fy > 0.86f -> { // grey ramp, black to white
                        r = fx; g = fx; b = fx
                    }
                    fy < 0.45f -> { // sky: deep blue to pale at the horizon
                        val t = fy / 0.45f
                        r = 0.25f + 0.55f * t; g = 0.45f + 0.40f * t; b = 0.85f + 0.10f * t
                    }
                    else -> { // foliage and ground
                        val t = (fy - 0.45f) / 0.41f
                        r = 0.20f + 0.25f * t; g = 0.45f - 0.10f * t; b = 0.15f + 0.05f * t
                    }
                }
                // A face-like skin disc on the left.
                val dx = fx - 0.25f
                val dy = (fy - 0.45f) * (HEIGHT.toFloat() / WIDTH)
                val d = sqrt(dx * dx + dy * dy)
                if (d < 0.11f) {
                    val shade = 1f - d * 2.5f
                    r = 0.93f * shade; g = 0.72f * shade; b = 0.60f * shade
                }
                // Saturated patches on the right: red, yellow, cyan, magenta.
                if (fy in 0.55f..0.80f && fx > 0.55f) {
                    when (((fx - 0.55f) / 0.1125f).toInt().coerceIn(0, 3)) {
                        0 -> { r = 0.85f; g = 0.12f; b = 0.12f }
                        1 -> { r = 0.95f; g = 0.80f; b = 0.10f }
                        2 -> { r = 0.10f; g = 0.70f; b = 0.80f }
                        else -> { r = 0.75f; g = 0.15f; b = 0.65f }
                    }
                }
                px[y * WIDTH + x] = (0xFF shl 24) or (enc(r) shl 16) or (enc(g) shl 8) or enc(b)
            }
        }
        return px
    }

    fun work(): DevelopAuto.Work = DevelopAuto.Work(pixels(), WIDTH, HEIGHT)

    private fun enc(v: Float): Int = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
}
