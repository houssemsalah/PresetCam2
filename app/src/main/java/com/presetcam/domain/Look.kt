package com.presetcam.domain

import kotlinx.serialization.Serializable
import kotlin.math.pow

/**
 * A colour "look" (filter) built only from what the camera's own ISP can apply: one tone curve
 * per colour channel (Camera2 TONEMAP_MODE_CONTRAST_CURVE). Because the ISP applies it, the
 * preview, the saved JPEG and the recorded video all get exactly the same look — it is never an
 * overlay. Per-channel curves can shift contrast, black level, highlight roll-off and the colour
 * of shadows vs highlights; they cannot change saturation or make black-and-white (that needs
 * the GPU pipeline in a later stage), so no look here claims to.
 *
 * Names describe the look; they do not use film or brand trademarks.
 */
@Serializable
enum class Look(val label: String, val description: String) {
    /** The camera vendor's own tone mapping. */
    NONE("Original", "The camera's own tone and contrast"),
    NATURAL("Natural", "Gentle contrast, soft highlight roll-off"),
    RICH("Rich contrast", "Deeper shadows, punchier midtones"),
    BRIGHT("Bright & airy", "Lifted shadows and midtones for light, clean selfies and food"),
    WARM_FILM("Warm film", "Warm highlights, soft contrast, slightly lifted blacks"),
    COOL("Cool", "Clean, cooler whites and blue-leaning shadows"),
    MATTE("Matte fade", "Faded blacks and soft whites, like a printed photo"),
    TEAL_ORANGE("Teal & orange", "Cinematic split: teal shadows, warm skin and highlights"),
    NIGHT_TUNGSTEN("Night tungsten", "Cool night shadows, warm lights, lifted blacks"),
    GOLDEN("Golden hour", "Amber highlights and warm midtones"),
    FLAT_LOG("Flat (log)", "Low-contrast flat profile for colour grading later"),
    ;

    /** Control points (input, output) in 0..1 for red, green and blue. */
    val curves: ChannelCurves get() = LookCurves.of(this)
}

data class ChannelCurves(val red: List<Pair<Float, Float>>, val green: List<Pair<Float, Float>>, val blue: List<Pair<Float, Float>>)

object LookCurves {

    /** sRGB-style display gamma: the curve the ISP expects in place of its own. */
    private fun gamma(x: Float): Float =
        if (x <= 0.0031308f) 12.92f * x else (1.055 * x.toDouble().pow(1.0 / 2.4) - 0.055).toFloat()

    private val base: List<Pair<Float, Float>> = listOf(0f, 0.02f, 0.05f, 0.1f, 0.18f, 0.3f, 0.45f, 0.6f, 0.75f, 0.9f, 1f).map { it to gamma(it) }

    /** Applies a display-space adjustment [f] on top of the base gamma curve. */
    private fun shaped(f: (Float) -> Float): List<Pair<Float, Float>> = base.map { (x, y) -> x to f(y).coerceIn(0f, 1f) }

    private fun contrast(amount: Float): (Float) -> Float = { y -> y + amount * y * (1f - y) * (y - 0.5f) * 4f }
    private fun lift(black: Float, white: Float = 1f): (Float) -> Float = { y -> black + y * (white - black) }
    private fun shoulder(amount: Float): (Float) -> Float = { y -> y - amount * y * y * y * (1f - y) }
    private fun tint(shadows: Float, highlights: Float): (Float) -> Float = { y -> y + shadows * (1f - y) * y * 2f + highlights * y * y * (1f - y) * 2f }
    private fun brighten(amount: Float): (Float) -> Float = { y -> y + amount * y * (1f - y) }

    private infix fun ((Float) -> Float).then(next: (Float) -> Float): (Float) -> Float = { next(this(it)) }

    fun of(look: Look): ChannelCurves = when (look) {
        Look.NONE, Look.NATURAL -> same(shaped(shoulder(0.25f)))
        Look.RICH -> same(shaped(contrast(0.35f)))
        Look.BRIGHT -> same(shaped(brighten(0.18f) then lift(0.03f) then shoulder(0.3f)))
        Look.WARM_FILM -> ChannelCurves(
            red = shaped(lift(0.04f) then contrast(-0.1f) then tint(0.01f, 0.05f)),
            green = shaped(lift(0.035f) then contrast(-0.1f) then tint(0f, 0.015f)),
            blue = shaped(lift(0.03f) then contrast(-0.1f) then tint(-0.01f, -0.05f)),
        )
        Look.COOL -> ChannelCurves(
            red = shaped(tint(-0.02f, -0.03f)),
            green = shaped(tint(0f, 0f)),
            blue = shaped(tint(0.03f, 0.03f)),
        )
        Look.MATTE -> same(shaped(lift(0.08f, 0.94f) then contrast(-0.05f)))
        Look.TEAL_ORANGE -> ChannelCurves(
            red = shaped(contrast(0.15f) then tint(-0.04f, 0.05f)),
            green = shaped(contrast(0.15f) then tint(0.015f, 0.01f)),
            blue = shaped(contrast(0.15f) then tint(0.05f, -0.06f)),
        )
        Look.NIGHT_TUNGSTEN -> ChannelCurves(
            red = shaped(lift(0.03f) then tint(-0.03f, 0.06f)),
            green = shaped(lift(0.03f) then tint(0.01f, 0.01f)),
            blue = shaped(lift(0.05f) then tint(0.05f, -0.04f)),
        )
        Look.GOLDEN -> ChannelCurves(
            red = shaped(tint(0.02f, 0.07f)),
            green = shaped(tint(0.01f, 0.03f)),
            blue = shaped(tint(-0.03f, -0.07f)),
        )
        Look.FLAT_LOG -> same(shaped(lift(0.09f, 0.92f) then contrast(-0.45f)))
    }

    private fun same(points: List<Pair<Float, Float>>) = ChannelCurves(points, points, points)

    /** Resamples control points to [count] evenly spaced (in, out) pairs, interleaved, as TonemapCurve wants. */
    fun sample(points: List<Pair<Float, Float>>, count: Int): FloatArray {
        require(count >= 2) { "A curve needs at least 2 points" }
        val out = FloatArray(count * 2)
        for (i in 0 until count) {
            val x = i / (count - 1f)
            val upper = points.indexOfFirst { it.first >= x }.let { if (it <= 0) 1 else it }.coerceAtMost(points.lastIndex)
            val (x0, y0) = points[upper - 1]
            val (x1, y1) = points[upper]
            val t = if (x1 > x0) ((x - x0) / (x1 - x0)).coerceIn(0f, 1f) else 0f
            out[i * 2] = x
            out[i * 2 + 1] = (y0 + (y1 - y0) * t).coerceIn(0f, 1f)
        }
        // Curves must be monotonic for the ISP; enforce it after shaping.
        for (i in 1 until count) {
            if (out[i * 2 + 1] < out[(i - 1) * 2 + 1]) out[i * 2 + 1] = out[(i - 1) * 2 + 1]
        }
        return out
    }
}
