package com.presetcam.domain

import kotlinx.serialization.Serializable
import kotlin.math.pow

/**
 * A look is two real processing stages, never a label:
 *  1. a luminance tone curve (contrast, black lift, highlight roll-off) applied by the camera's
 *     ISP through Camera2 TONEMAP_MODE_CONTRAST_CURVE, identical on R, G and B so it cannot
 *     shift skin hue;
 *  2. a [ColorGrade] (white-balance gains, saturation, vibrance, split toning) applied by the
 *     GPU shader, with skin tones protected by a chroma mask.
 * Both stages reach the preview, the video file and the saved photo.
 *
 * Names describe the look; they do not use film or brand trademarks.
 */
@Serializable
enum class Look(val label: String, val description: String) {
    /** The camera vendor's own tone mapping (TONEMAP_MODE_HIGH_QUALITY); no curve, no grade. */
    NONE("Original", "The camera's own tone and contrast, unchanged"),
    NATURAL("Natural", "Gentle contrast, soft highlight roll-off, true colour"),
    RICH("Rich contrast", "Deeper shadows, punchier midtones, skin kept natural"),
    BRIGHT("Bright & airy", "Lifted shadows and midtones for light, clean selfies and food"),
    WARM_FILM("Warm film", "Slightly warm, soft contrast, lifted blacks"),
    COOL("Cool", "Clean, cooler whites"),
    MATTE("Matte fade", "Faded blacks, soft whites, muted colour"),
    TEAL_ORANGE("Teal & orange", "Cinematic split toning with skin tones protected"),
    NIGHT_TUNGSTEN("Night tungsten", "Cool night shadows, warm lights, lifted blacks"),
    GOLDEN("Golden hour", "Warm light without orange skin"),
    FLAT_LOG("Flat (log)", "Low-contrast, low-saturation base for grading later"),
    FRESH_FOOD("Fresh food", "Rich contrast, clean blacks, a touch warm and vivid"),
    SOFT_PASTEL("Soft pastel", "Lifted shadows, early highlight roll-off, soft colour"),
    TUNGSTEN_CINEMA("Tungsten cinema", "Cool balance, warm highlights, lifted blacks"),
    BLEACH_BYPASS("Bleach bypass", "High contrast, low saturation, silvery highlights"),
    MONO_RED("Mono red filter", "Black and white through a red filter: dark skies, bright skin"),
    TONED_MONO("Toned mono", "Black and white with warm-toned shadows"),
    VIVID_POP("Vivid pop", "Bright, open shadows and punchy colour with skin kept natural: the bright phone-camera look"),
    TRUE_TONE("True tone", "Natural contrast, a touch warm, rich but believable colour"),
    SOFT_GLOW("Soft glow", "Flattering for faces: low contrast, soft highlights, warm and gentle colour"),
    ;

    /** True when this look has a tone curve for the ISP (Original keeps the vendor tonemap). */
    val hasCurve: Boolean get() = this != NONE

    /** ISP stage: control points (input, output) in 0..1, the same for every channel. */
    val curves: ChannelCurves get() = LookCurves.of(this)

    /** GPU stage. */
    val grade: ColorGrade get() = ColorGrades.of(this)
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
    private fun brighten(amount: Float): (Float) -> Float = { y -> y + amount * y * (1f - y) }

    private infix fun ((Float) -> Float).then(next: (Float) -> Float): (Float) -> Float = { next(this(it)) }

    /** Tone curve of [look]; [intensity] blends it with the plain gamma curve (0 = no look). */
    fun of(look: Look, intensity: Float = 1f): ChannelCurves {
        val full = tone(look)
        val amount = intensity.coerceIn(0f, 1f)
        val blended = full.mapIndexed { i, (x, y) -> x to (base[i].second + (y - base[i].second) * amount) }
        return same(blended)
    }

    private fun tone(look: Look): List<Pair<Float, Float>> = when (look) {
        // Original never reaches the ISP as a curve (the engine requests the vendor tonemap);
        // its entry is the plain gamma so intensity blends stay defined.
        Look.NONE -> base
        Look.NATURAL -> shaped(shoulder(0.25f))
        Look.RICH -> shaped(contrast(0.3f) then shoulder(0.15f))
        Look.BRIGHT -> shaped(brighten(0.15f) then lift(0.02f) then shoulder(0.3f))
        Look.VIVID_POP -> shaped(brighten(0.1f) then contrast(0.15f) then shoulder(0.3f))
        Look.TRUE_TONE -> shaped(contrast(0.15f) then shoulder(0.2f))
        Look.SOFT_GLOW -> shaped(brighten(0.08f) then lift(0.03f) then shoulder(0.4f))
        Look.WARM_FILM -> shaped(lift(0.035f) then contrast(-0.1f) then shoulder(0.2f))
        Look.COOL -> shaped(shoulder(0.2f))
        Look.MATTE -> shaped(lift(0.07f, 0.95f) then contrast(-0.05f))
        Look.TEAL_ORANGE -> shaped(contrast(0.15f) then shoulder(0.2f))
        Look.NIGHT_TUNGSTEN -> shaped(lift(0.03f) then shoulder(0.3f))
        Look.GOLDEN -> shaped(brighten(0.05f) then shoulder(0.3f))
        // Black at 0.12 and white at 0.95: low contrast without wasting the top of the range.
        Look.FLAT_LOG -> shaped(contrast(-0.45f) then lift(0.12f, 0.95f))
        Look.FRESH_FOOD -> shaped(contrast(0.3f) then shoulder(0.15f))
        Look.SOFT_PASTEL -> shaped(brighten(0.08f) then lift(0.05f) then shoulder(0.45f))
        Look.TUNGSTEN_CINEMA -> shaped(contrast(0.1f) then lift(0.04f) then shoulder(0.2f))
        Look.BLEACH_BYPASS -> shaped(contrast(0.45f) then shoulder(0.1f))
        Look.MONO_RED -> shaped(contrast(0.2f) then shoulder(0.15f))
        Look.TONED_MONO -> shaped(contrast(0.1f) then lift(0.02f) then shoulder(0.2f))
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
