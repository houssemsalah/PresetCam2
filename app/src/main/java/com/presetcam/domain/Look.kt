package com.presetcam.domain

import kotlinx.serialization.Serializable
import kotlin.math.pow

/**
 * A look is two real processing stages, never a label, both on the GPU after the phone's own
 * tone mapping (which always stays on, so Samsung's local contrast and highlight handling are
 * kept):
 *  1. a gentle luminance tone change ([LookCurves.relative]), hue-preserving;
 *  2. a [ColorGrade] (white-balance gains, saturation, vibrance, split toning) with skin tones
 *     protected by a chroma mask.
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

    /**
     * Film-style shoulder: eases the top 30% down a little (about 0.03 at 0.9 with 0.6) while
     * pure white stays white, so bright skin, white shirts and skies keep their shading instead
     * of reading as blown out. Monotonic for [amount] up to 3.
     */
    private fun rollOff(amount: Float): (Float) -> Float = { y ->
        if (y <= ROLL_OFF_START) {
            y
        } else {
            val t = (y - ROLL_OFF_START) / (1f - ROLL_OFF_START)
            y - amount * t * t * (1f - y)
        }
    }

    private const val ROLL_OFF_START: Float = 0.7f
    private const val ROLL_OFF: Float = 0.6f

    private infix fun ((Float) -> Float).then(next: (Float) -> Float): (Float) -> Float = { next(this(it)) }

    /** Tone curve of [look]; [intensity] blends it with the plain gamma curve (0 = no look). */
    fun of(look: Look, intensity: Float = 1f): ChannelCurves {
        val full = tone(look)
        val amount = intensity.coerceIn(0f, 1f)
        val blended = full.mapIndexed { i, (x, y) -> x to (base[i].second + (y - base[i].second) * amount) }
        return same(blended)
    }

    /**
     * The look's tone as a change on top of the phone's own tone mapping, in display space.
     * The phone's tone map stays on for every look (it holds the local contrast, face exposure
     * and highlight handling of Samsung's camera), so these are gentle: a look nudges the
     * picture, it never replaces the camera's tone.
     */
    private fun shape(look: Look): (Float) -> Float {
        val core = coreShape(look)
        // Every graded look protects highlights the same way. Original and Natural stay exactly
        // the phone's tone (no GPU stage, so Ultra HDR stays on); flat, bleach and matte already
        // have soft whites of their own.
        return when (look) {
            Look.NONE, Look.NATURAL, Look.FLAT_LOG, Look.BLEACH_BYPASS, Look.MATTE -> core
            else -> core then rollOff(ROLL_OFF)
        }
    }

    private fun coreShape(look: Look): (Float) -> Float = when (look) {
        Look.NONE, Look.NATURAL, Look.COOL -> { y -> y }
        Look.RICH -> contrast(0.14f)
        Look.BRIGHT -> brighten(0.08f) then lift(0.01f)
        Look.VIVID_POP -> brighten(0.05f) then contrast(0.1f)
        Look.TRUE_TONE -> contrast(0.08f)
        Look.SOFT_GLOW -> brighten(0.04f) then lift(0.015f) then contrast(-0.08f)
        Look.WARM_FILM -> lift(0.03f) then contrast(-0.1f)
        Look.MATTE -> lift(0.06f, 0.96f) then contrast(-0.05f)
        Look.TEAL_ORANGE -> contrast(0.12f)
        Look.NIGHT_TUNGSTEN -> lift(0.02f)
        Look.GOLDEN -> brighten(0.03f)
        // Black at 0.12 and white at 0.95: low contrast without wasting the top of the range.
        Look.FLAT_LOG -> contrast(-0.45f) then lift(0.12f, 0.95f)
        Look.FRESH_FOOD -> contrast(0.14f)
        Look.SOFT_PASTEL -> brighten(0.05f) then lift(0.04f) then contrast(-0.1f)
        Look.TUNGSTEN_CINEMA -> contrast(0.08f) then lift(0.03f)
        Look.BLEACH_BYPASS -> contrast(0.35f) then shoulder(0.1f)
        Look.MONO_RED -> contrast(0.15f)
        Look.TONED_MONO -> contrast(0.08f) then lift(0.02f)
    }

    /** Full ISP-form curve (base gamma, then the look), for the extract and for reference. */
    private fun tone(look: Look): List<Pair<Float, Float>> = if (look == Look.NONE) base else shaped(shape(look))

    /**
     * The look's tone as the GPU applies it: [count] outputs for inputs evenly spaced over
     * 0..1 in display space, blended with "no change" by [intensity]. Monotonic.
     */
    fun relative(look: Look, intensity: Float = 1f, count: Int = TONE_POINTS): FloatArray {
        val f = shape(look)
        val k = intensity.coerceIn(0f, 1f)
        val out = FloatArray(count) { i ->
            val x = i / (count - 1f)
            (x + (f(x).coerceIn(0f, 1f) - x) * k).coerceIn(0f, 1f)
        }
        for (i in 1 until count) if (out[i] < out[i - 1]) out[i] = out[i - 1]
        return out
    }

    /** Points of the GPU tone curve; the shader's uTone array has this size. */
    const val TONE_POINTS: Int = 33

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
