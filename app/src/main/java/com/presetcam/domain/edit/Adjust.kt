package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The Adjust tab's tools. Each works on a band of rows so a 50 MP photo never needs more than
 * one band in memory. Tone tools change brightness through a luma gain, so colours keep their
 * hue; every curve is smooth and none clips, so edits stay natural at any slider position.
 */
object Adjust {
    /** Rows of context a band needs above and below for [EditTool.SHARPEN]. */
    const val PAD: Int = 2

    /**
     * Applies [tool] at [amount] (-1..1, or 0..1 for sharpen) to [image]. Only rows
     * [coreTop] until [coreBottom] are written; the rest is context. [mask] (same size) limits
     * the edit to painted pixels; null means the whole band.
     */
    fun apply(image: RgbImage, tool: EditTool, amount: Float, mask: Plane? = null, coreTop: Int = 0, coreBottom: Int = image.height) {
        require(tool.kind == ToolKind.ADJUST) { "${tool.label} is not an Adjust tool" }
        if (amount == 0f) return
        val w = image.width
        val lumaPlane = if (tool == EditTool.SHARPEN) luma(image) else null
        val blur = lumaPlane?.let { Raster.boxBlur(it, 1) }
        val sharpenBlur = lumaPlane?.let { Raster.boxBlur(it, SHARPEN_RADIUS) }
        for (y in coreTop until coreBottom) {
            for (x in 0 until w) {
                val i = y * w + x
                val m = mask?.values?.get(i) ?: 1f
                if (m <= 0f) continue
                val r = image.r.values[i]
                val g = image.g.values[i]
                val b = image.b.values[i]
                val out = when (tool) {
                    EditTool.BRIGHTNESS -> tone(r, g, b) { brightness(it, amount) }
                    EditTool.CONTRAST -> tone(r, g, b) { contrast(it, amount) }
                    EditTool.HIGHLIGHTS -> tone(r, g, b) { highlights(it, amount) }
                    EditTool.SHADOWS -> tone(r, g, b) { shadows(it, amount) }
                    EditTool.SATURATION -> saturation(r, g, b, amount)
                    EditTool.WARMTH -> balance(r, g, b, 1f + amount * WARMTH, 1f, 1f - amount * WARMTH)
                    EditTool.TINT -> balance(r, g, b, 1f, 1f - amount * TINT, 1f)
                    EditTool.SHARPEN -> {
                        val y0 = LR * r + LG * g + LB * b
                        val fine = y0 - requireNotNull(blur).values[i]
                        val wide = y0 - requireNotNull(sharpenBlur).values[i]
                        // Fine detail gets most of the boost; noise-level wiggles are left alone.
                        val detail = 0.65f * fine + 0.35f * wide
                        val gated = if (abs(detail) < NOISE_FLOOR) detail * abs(detail) / NOISE_FLOOR else detail
                        val d = amount * SHARPEN * gated
                        floatArrayOf(r + d, g + d, b + d)
                    }
                    else -> error("Not an Adjust tool")
                }
                image.r.values[i] = (r + m * (out[0] - r)).coerceIn(0f, 1f)
                image.g.values[i] = (g + m * (out[1] - g)).coerceIn(0f, 1f)
                image.b.values[i] = (b + m * (out[2] - b)).coerceIn(0f, 1f)
            }
        }
    }

    // --- Curves on luma (0..1 in, 0..1 out) -------------------------------------------------

    /** A power curve on the midtones: black and white stay put. */
    fun brightness(y: Float, a: Float): Float = y.coerceIn(0f, 1f).pow(exp(-a * BRIGHTNESS))

    /** An S-curve for more contrast, a pull toward middle grey for less. */
    fun contrast(y: Float, a: Float): Float {
        val v = y.coerceIn(0f, 1f)
        return if (a >= 0f) {
            val s = v * v * (3f - 2f * v)
            v + a * CONTRAST_UP * (s - v) * 2f
        } else {
            v + a * CONTRAST_DOWN * (v - 0.5f)
        }
    }

    /** Only the bright end moves: down to recover detail, up to brighten, never past white. */
    fun highlights(y: Float, a: Float): Float {
        val v = y.coerceIn(0f, 1f)
        val wgt = Raster.smoothstep(0.45f, 1f, v)
        return if (a >= 0f) v + a * HIGHLIGHT * wgt * (1f - v) else v + a * HIGHLIGHT * wgt * v * 0.6f
    }

    /** Only the dark end moves: up to open shadows, down to deepen them, never below black. */
    fun shadows(y: Float, a: Float): Float {
        val v = y.coerceIn(0f, 1f)
        val wgt = 1f - Raster.smoothstep(0f, 0.55f, v)
        return if (a >= 0f) v + a * SHADOW * wgt * (0.6f - v).coerceAtLeast(0f) else v + a * SHADOW * wgt * v
    }

    private inline fun tone(r: Float, g: Float, b: Float, curve: (Float) -> Float): FloatArray {
        val y = LR * r + LG * g + LB * b
        if (y <= 1e-4f) {
            val lifted = curve(0f)
            return floatArrayOf(r + lifted, g + lifted, b + lifted)
        }
        val y2 = curve(y)
        val gain = min(y2 / y, MAX_GAIN)
        val out = floatArrayOf(r * gain, g * gain, b * gain)
        // A channel pushed past white gives its excess to the others, so bright colour turns
        // to white smoothly instead of changing hue.
        val peak = max(out[0], max(out[1], out[2]))
        if (peak > 1f && peak > y2) {
            val l = min(y2, 1f)
            val s = (1f - l) / (peak - l)
            for (c in 0..2) out[c] = l + (out[c] - l) * s
        }
        return out
    }

    /** Colour moved away from or toward its own grey; already strong colour moves less. */
    private fun saturation(r: Float, g: Float, b: Float, a: Float): FloatArray {
        val y = LR * r + LG * g + LB * b
        val chroma = max(r, max(g, b)) - min(r, min(g, b))
        val k = if (a >= 0f) 1f + a * SATURATION * (1f - 0.6f * chroma) else 1f + a
        return floatArrayOf(y + (r - y) * k, y + (g - y) * k, y + (b - y) * k)
    }

    /** Channel gains, then the original brightness restored, so warmth never darkens. */
    private fun balance(r: Float, g: Float, b: Float, kr: Float, kg: Float, kb: Float): FloatArray {
        val y = LR * r + LG * g + LB * b
        val r2 = r * kr
        val g2 = g * kg
        val b2 = b * kb
        val y2 = LR * r2 + LG * g2 + LB * b2
        val n = if (y2 > 1e-4f) y / y2 else 1f
        return floatArrayOf(r2 * n, g2 * n, b2 * n)
    }

    private fun luma(image: RgbImage): Plane =
        Plane(image.width, image.height, FloatArray(image.width * image.height) { i -> LR * image.r.values[i] + LG * image.g.values[i] + LB * image.b.values[i] })

    private const val LR = 0.2126f
    private const val LG = 0.7152f
    private const val LB = 0.0722f
    private const val BRIGHTNESS = 0.75f
    private const val CONTRAST_UP = 0.5f
    private const val CONTRAST_DOWN = 0.5f
    private const val HIGHLIGHT = 0.55f
    private const val SHADOW = 0.6f
    private const val SATURATION = 0.9f
    private const val WARMTH = 0.12f
    private const val TINT = 0.08f
    private const val SHARPEN = 2.2f
    private const val SHARPEN_RADIUS = 2
    private const val NOISE_FLOOR = 0.012f
    private const val MAX_GAIN = 4f
}
