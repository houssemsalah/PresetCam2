package com.presetcam.domain

import com.presetcam.domain.look.LookRecipes
import com.presetcam.domain.look.MonotoneCurve
import kotlinx.serialization.Serializable
import kotlin.math.pow

/**
 * A look is a full colour grade, built like a professional film or cinema preset: tone curve,
 * white balance, an 8-colour HSL panel, saturation and vibrance, split toning and grain, with
 * skin hues held in a natural range. Each look's recipe ([LookRecipes]) is baked into a 33-point
 * 3D LUT that the GPU applies after the phone's own tone mapping (which always stays on), so the
 * preview, the video file and the saved photo get the same look. The strength slider runs from
 * 0 to 150%.
 *
 * Original and Natural have no LUT: they are the phone's own picture (and keep Ultra HDR).
 * Names describe the look; they do not use film or brand trademarks.
 */
@Serializable
enum class Look(val label: String, val description: String) {
    /** The camera vendor's own tone mapping (TONEMAP_MODE_HIGH_QUALITY); no curve, no grade. */
    NONE("Original", "The camera's own tone and contrast, unchanged"),
    NATURAL("Natural", "The phone's own tone and colour, nothing added"),
    RICH("Rich contrast", "Deep contrast, dense rich colour, blues and greens with weight; skin stays natural"),
    BRIGHT("Bright & airy", "Light and airy: lifted midtones, soft cool-clean colour, quiet greens"),
    WARM_FILM("Warm film", "Warm portrait film: creamy highlights, soft faded blacks, olive greens, fine grain"),
    COOL("Cool", "Crisp and cool: blue-steel shadows, clean whites, calm warm tones"),
    MATTE("Matte fade", "Faded matte film: milky blacks, soft whites, muted earthy colour"),
    TEAL_ORANGE("Teal & orange", "Cinematic teal shadows and amber highlights, skin kept natural"),
    NIGHT_TUNGSTEN("Night tungsten", "Night city: deep blue shadows, glowing warm lights, rich neon"),
    GOLDEN("Golden hour", "Golden hour: warm low sun, amber highlights, warm greens, no orange skin"),
    // Our own low-contrast curve, not a camera Log profile: the label says "Flat" (spec C11).
    // The enum name stays FLAT_LOG so saved presets and exports keep loading.
    FLAT_LOG("Flat", "Flat base: low contrast and colour for grading later (Lumora's own curve, not a camera Log profile)"),
    FRESH_FOOD("Fresh food", "Appetising: warm, juicy reds, oranges and greens, clean contrast"),
    SOFT_PASTEL("Soft pastel", "Soft pastel: airy lifted tones, minty greens, gentle pink highlights"),
    TUNGSTEN_CINEMA("Tungsten cinema", "Cinema tungsten: cool blue balance, warm highlights, lifted blacks, grain"),
    BLEACH_BYPASS("Bleach bypass", "Bleach bypass: hard contrast, silvery desaturated colour, grain"),
    MONO_RED("Mono red filter", "Black and white through a red filter: dark skies, bright skin, grain"),
    TONED_MONO("Toned mono", "Soft black and white with warm sepia-toned shadows and grain"),
    PORTRAIT_MONO("Portrait mono", "Black and white for faces: orange filter for smooth skin, open shadows that keep beard and hair, held whites"),
    VIVID_POP("Vivid pop", "Vivid and bright: open shadows, saturated blues and greens, skin kept natural"),
    TRUE_TONE("True tone", "Warm, rich colour with real contrast, like a classic colour negative"),
    SOFT_GLOW("Soft glow", "Flattering for faces: soft low contrast, warm rosy glow, gentle colour"),
    ;

    /** True when this look changes tone (Original and Natural keep the phone's own). */
    val hasCurve: Boolean get() = LookRecipes.of(this) != null

    /** The look's tone in ISP form: control points (input, output) in 0..1, the same for every channel. */
    val curves: ChannelCurves get() = LookCurves.of(this)

    /** The shader's colour stage besides the LUT (only black and white looks use it). */
    val grade: ColorGrade get() = ColorGrades.of(this)

    /** Where the look browser lists this look. Exhaustive, so a new look can't ship without a group. */
    val group: LookGroup
        get() = when (this) {
            NONE, NATURAL, TRUE_TONE -> LookGroup.NATURAL
            RICH, VIVID_POP, BRIGHT -> LookGroup.VIVID
            WARM_FILM, GOLDEN, SOFT_GLOW, FRESH_FOOD -> LookGroup.WARM
            SOFT_PASTEL, MATTE -> LookGroup.SOFT
            TEAL_ORANGE, TUNGSTEN_CINEMA, NIGHT_TUNGSTEN, COOL, BLEACH_BYPASS -> LookGroup.CINEMATIC
            MONO_RED, TONED_MONO, PORTRAIT_MONO -> LookGroup.BW
            FLAT_LOG -> LookGroup.PRO
        }
}

/** Groups of the look browser, in display order. Pro (the flat grading base) is always last. */
enum class LookGroup(val label: String, val caption: String? = null) {
    NATURAL("Natural"),
    VIVID("Vivid"),
    WARM("Warm"),
    SOFT("Soft"),
    CINEMATIC("Cinematic"),
    BW("Black & white"),
    PRO("Pro", caption = "For grading later"),
    ;

    companion object {
        /** [looks] in display order: by group, then in the order given. */
        fun grouped(looks: List<Look> = Look.entries): List<Pair<LookGroup, List<Look>>> =
            LookGroup.entries.mapNotNull { g -> looks.filter { it.group == g }.takeIf { it.isNotEmpty() }?.let { g to it } }
    }
}

data class ChannelCurves(val red: List<Pair<Float, Float>>, val green: List<Pair<Float, Float>>, val blue: List<Pair<Float, Float>>)

object LookCurves {

    /** sRGB-style display gamma: the curve the ISP expects in place of its own. */
    private fun gamma(x: Float): Float =
        if (x <= 0.0031308f) 12.92f * x else (1.055 * x.toDouble().pow(1.0 / 2.4) - 0.055).toFloat()

    private val base: List<Pair<Float, Float>> = listOf(0f, 0.02f, 0.05f, 0.1f, 0.18f, 0.3f, 0.45f, 0.6f, 0.75f, 0.9f, 1f).map { it to gamma(it) }

    /** Tone curve of [look] in ISP form (base gamma, then the look's tone); [intensity] blends it with the plain gamma. */
    fun of(look: Look, intensity: Float = 1f): ChannelCurves {
        val curve = LookRecipes.of(look)?.let { MonotoneCurve(it.curve) }
        val amount = intensity.coerceIn(0f, 1f)
        val points = base.map { (x, y) ->
            val shaped = curve?.invoke(y.toDouble())?.toFloat()?.coerceIn(0f, 1f) ?: y
            x to (y + (shaped - y) * amount)
        }
        return ChannelCurves(points, points, points)
    }

    /**
     * The look's tone curve as baked into its LUT (on display brightness, hue kept): [count]
     * outputs for inputs evenly spaced over 0..1, blended with "no change" by [intensity].
     * Identity for Original and Natural. Monotonic.
     */
    fun relative(look: Look, intensity: Float = 1f, count: Int = TONE_POINTS): FloatArray {
        val curve = LookRecipes.of(look)?.let { MonotoneCurve(it.curve) }
        val k = intensity.coerceIn(0f, 1f)
        val out = FloatArray(count) { i ->
            val x = i / (count - 1f)
            val y = curve?.invoke(x.toDouble())?.toFloat()?.coerceIn(0f, 1f) ?: x
            (x + (y - x) * k).coerceIn(0f, 1f)
        }
        for (i in 1 until count) if (out[i] < out[i - 1]) out[i] = out[i - 1]
        return out
    }

    /** Points of the GPU tone curve; the shader's uTone array has this size. */
    const val TONE_POINTS: Int = 33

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
