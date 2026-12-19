package com.presetcam.domain

import kotlin.math.sqrt

/**
 * Focus peaking for a viewfinder frame, used when the GPU look stage isn't running (Natural and
 * Original looks, Ultra HDR photos): a Sobel edge map of the frame's luminance, drawn in the
 * same colour and with the same edge strengths as the GPU stage's own peaking, so it looks the
 * same either way. Pure Kotlin so it can be tested off the phone.
 */
object FocusPeaking {
    /** Opaque peaking colour (magenta, as in the GPU stage) in ARGB. */
    const val COLOR: Int = 0xFFFF2690.toInt()

    /** Edge strength (0..1 of the largest step) where peaking starts and where it is fully drawn. */
    const val EDGE_LOW: Float = 0.18f
    const val EDGE_HIGH: Float = 0.32f

    /**
     * An ARGB overlay the size of the frame: [COLOR] where the luminance edge is strong, fading
     * in between [EDGE_LOW] and [EDGE_HIGH], fully transparent elsewhere. Border pixels stay clear.
     */
    fun overlay(argb: IntArray, width: Int, height: Int, color: Int = COLOR): IntArray {
        require(argb.size >= width * height) { "Frame is smaller than $width x $height" }
        val luma = FloatArray(width * height) { i -> luma(argb[i]) }
        val out = IntArray(width * height)
        val rgb = color and 0x00FFFFFF
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val i = row + x
                val tl = luma[i - width - 1]
                val t = luma[i - width]
                val tr = luma[i - width + 1]
                val l = luma[i - 1]
                val r = luma[i + 1]
                val bl = luma[i + width - 1]
                val b = luma[i + width]
                val br = luma[i + width + 1]
                val gx = (tr + 2f * r + br) - (tl + 2f * l + bl)
                val gy = (bl + 2f * b + br) - (tl + 2f * t + tr)
                // A full black-to-white step gives 4; scale so it reads 0..1 like the shader's 2x2 kernel.
                val edge = sqrt(gx * gx + gy * gy) / 4f * 2f
                val alpha = smoothstep(EDGE_LOW, EDGE_HIGH, edge)
                if (alpha > 0f) out[i] = ((alpha * 255f).toInt().coerceIn(0, 255) shl 24) or rgb
            }
        }
        return out
    }

    /** Share of the frame that peaking marks; near 0 means nothing in the frame is sharp. */
    fun coverage(overlay: IntArray): Float =
        if (overlay.isEmpty()) 0f else overlay.count { (it ushr 24) > 0 }.toFloat() / overlay.size

    private fun luma(p: Int): Float {
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        return (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
