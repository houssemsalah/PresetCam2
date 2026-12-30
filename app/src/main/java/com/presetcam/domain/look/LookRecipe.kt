package com.presetcam.domain.look

import com.presetcam.domain.Look

/**
 * The design of one look, in the controls a colourist uses in Lightroom or Resolve. It is baked
 * into a 33-point 3D LUT ([LutBaker]) that the shader applies to preview, video and photos.
 *
 * Band arrays have 8 entries, one per colour range of the HSL panel:
 * red, orange, yellow, green, aqua, blue, purple, magenta ([LutBaker.BAND_HUES]).
 *
 * @property temp white balance, -1 cooler .. 1 warmer (about ±30% red/blue in linear light).
 * @property tint -1 greener .. 1 more magenta.
 * @property curve tone curve on display brightness, (input, output) points in 0..1; hue kept.
 * @property chromaFollow how much colour follows the curve's brightness change (0 none, 1 fully).
 * @property rgb optional per-channel display curves (red, green, blue), applied last.
 * @property saturation global colour multiplier.
 * @property vibrance extra colour on muted colours only.
 * @property hue hue shift per band, in degrees.
 * @property bandSaturation colour change per band, -1..1.
 * @property bandLuminance lightness change per band, in OKLab L (0.02 is a small step).
 * @property shadowHue / shadowAmount split toning colour pushed into the shadows (OKLab chroma).
 * @property highlightHue / highlightAmount split toning colour pushed into the highlights.
 * @property balance moves the split between shadows (-1) and highlights (1).
 * @property mono channel weights for black and white (summing to 1), or null for colour.
 * @property monoStops for black and white: exposure change per colour band, in stops, as a coloured
 *   filter on black-and-white film gives (a red filter lightens reds, darkens blues). Applied to the
 *   [mono] grey in proportion to how coloured the source is, so greys and pale colours stay put.
 * @property skin 0..1, how firmly skin keeps its own hue and colour amount.
 * @property grain film grain the look adds (same scale as the Grain control).
 */
data class LookRecipe(
    val temp: Float = 0f,
    val tint: Float = 0f,
    val curve: List<Pair<Float, Float>> = MonotoneCurve.IDENTITY_POINTS,
    val chromaFollow: Float = 0.6f,
    val rgb: Triple<List<Pair<Float, Float>>, List<Pair<Float, Float>>, List<Pair<Float, Float>>>? = null,
    val saturation: Float = 1f,
    val vibrance: Float = 0f,
    val hue: FloatArray = ZERO,
    val bandSaturation: FloatArray = ZERO,
    val bandLuminance: FloatArray = ZERO,
    val shadowHue: Float = 0f,
    val shadowAmount: Float = 0f,
    val highlightHue: Float = 0f,
    val highlightAmount: Float = 0f,
    val balance: Float = 0f,
    val mono: FloatArray? = null,
    val monoStops: FloatArray? = null,
    val skin: Float = 1f,
    val grain: Float = 0f,
) {
    init {
        require(hue.size == BANDS && bandSaturation.size == BANDS && bandLuminance.size == BANDS) { "8 bands expected" }
        require(monoStops == null || (mono != null && monoStops.size == BANDS)) { "mono stops need mono weights and 8 bands" }
    }

    /** True when the look turns colours: white balance, tint, per-band hue or split toning. */
    val shiftsHue: Boolean
        get() = mono == null && (temp != 0f || tint != 0f || hue.any { it != 0f } || shadowAmount > 0f || highlightAmount > 0f)

    companion object {
        const val BANDS: Int = 8
        val ZERO: FloatArray = FloatArray(BANDS)
    }
}

/**
 * The built-in looks, designed against film emulation and colourist references (Portra and
 * Ektar style warmth, Fuji-style greens, cinema teal and orange, bleach bypass) but built from
 * scratch: no commercial LUT or preset is copied. Each one is strong enough to recognise at a
 * glance (mean ΔE2000 of 5 or more from Natural on the test photos) while skin keeps a natural
 * hue. Original and Natural have no recipe: they stay exactly the phone's picture.
 */
object LookRecipes {
    private fun b(vararg v: Float): FloatArray {
        require(v.size == LookRecipe.BANDS)
        return v
    }

    private fun p(vararg xy: Float): List<Pair<Float, Float>> = (xy.indices step 2).map { xy[it] to xy[it + 1] }

    /**
     * Film S-curve with a toe and shoulder; [contrast] 0..1, [mid] is where mid-grey lands.
     *
     * The shadows below a quarter of white are darkened in proportion ([toeKeep] of each value, at
     * least 0.73), so a dark area keeps its own detail and the contrast is built in the mid-tones.
     * Until 1.24.0 the toe was one point at a quarter, which left every darker value at about half
     * its level (24 levels came out at 12 under Rich).
     */
    private fun s(contrast: Float, black: Float = 0f, white: Float = 1f, mid: Float = 0.5f): List<Pair<Float, Float>> {
        val keep = toeKeep(contrast)
        val q3 = 0.75f + 0.25f * contrast * 0.30f
        val range = white - black
        return toe(keep, black, range) + listOf(0.5f to black + range * mid, 0.75f to black + range * q3, 1f to white)
    }

    /** Share of a shadow value an S-curve of [contrast] keeps: 1 at no contrast, 0.73 at full. */
    private fun toeKeep(contrast: Float): Float = 1f - TOE_DROP * contrast.coerceIn(0f, 1f)

    /** Proportional shadow points up to a quarter of white: each input keeps [keep] of itself. */
    private fun toe(keep: Float, black: Float = 0f, range: Float = 1f): List<Pair<Float, Float>> =
        TOE_XS.map { x -> x to black + range * x * keep }

    /** The most an S-curve darkens a shadow value (27%, so even a curve that also lowers white stays inside the review bar of 30%). */
    private const val TOE_DROP = 0.27f

    /** Share of each shadow value Portrait mono keeps: dark texture (beard, hair) stays readable in black and white. */
    internal const val PORTRAIT_TOE_KEEP = 0.95f
    private val TOE_XS = listOf(0f, 0.06f, 0.14f, 0.25f)

    private val REC709 = floatArrayOf(LookColor.LUMA_R, LookColor.LUMA_G, LookColor.LUMA_B)

    private val recipes: Map<Look, LookRecipe> = mapOf(
        Look.RICH to LookRecipe(
            curve = s(1.0f, 0f, 1f, 0.44f), chromaFollow = 0.8f, saturation = 1.2f, vibrance = 0.15f, temp = 0.06f,
            hue = b(0f, -2f, -6f, 6f, 4f, -4f, 0f, 0f),
            bandSaturation = b(0.12f, 0.04f, 0.05f, 0.1f, 0.12f, 0.18f, 0.05f, 0.05f),
            bandLuminance = b(0f, 0f, 0f, -0.02f, -0.02f, -0.02f, 0f, 0f),
            shadowHue = 250f, shadowAmount = 0.012f, highlightHue = 70f, highlightAmount = 0.008f,
        ),
        Look.BRIGHT to LookRecipe(
            curve = p(0f, 0.012f, 0.1f, 0.125f, 0.25f, 0.315f, 0.5f, 0.62f, 0.75f, 0.86f, 1f, 0.99f), temp = -0.12f, saturation = 0.94f, vibrance = 0.06f,
            hue = b(0f, 2f, -6f, 18f, -6f, -10f, 0f, 0f),
            bandSaturation = b(0f, 0.02f, -0.15f, -0.3f, -0.15f, -0.12f, 0f, 0f),
            bandLuminance = b(0f, 0.03f, 0.03f, 0.04f, 0.04f, 0.05f, 0f, 0f),
            highlightHue = 80f, highlightAmount = 0.01f, shadowHue = 230f, shadowAmount = 0.008f,
        ),
        Look.WARM_FILM to LookRecipe(
            temp = 0.4f, tint = 0.07f, curve = p(0f, 0.07f, 0.2f, 0.22f, 0.5f, 0.52f, 0.8f, 0.8f, 1f, 0.95f), saturation = 0.86f, chromaFollow = 0.5f,
            hue = b(6f, 2f, -12f, -22f, -18f, -12f, 0f, 0f),
            bandSaturation = b(0.04f, 0.05f, -0.1f, -0.32f, -0.25f, -0.25f, -0.1f, 0f),
            bandLuminance = b(0f, 0.02f, 0f, -0.02f, 0f, 0.02f, 0f, 0f),
            shadowHue = 215f, shadowAmount = 0.016f, highlightHue = 65f, highlightAmount = 0.034f, grain = 0.12f,
        ),
        Look.COOL to LookRecipe(
            temp = -0.62f, tint = 0.05f, curve = s(0.9f, 0f, 1f, 0.49f), saturation = 1.02f,
            hue = b(0f, 0f, 4f, 14f, 0f, -6f, 0f, 0f),
            bandSaturation = b(-0.05f, -0.1f, -0.2f, -0.1f, 0.12f, 0.2f, 0f, 0f),
            bandLuminance = b(0f, 0f, 0f, 0f, 0f, -0.02f, 0f, 0f),
            shadowHue = 235f, shadowAmount = 0.02f, highlightHue = 200f, highlightAmount = 0.01f,
        ),
        Look.MATTE to LookRecipe(
            temp = 0.08f, curve = p(0f, 0.16f, 0.25f, 0.31f, 0.5f, 0.5f, 0.8f, 0.75f, 1f, 0.89f), saturation = 0.66f, chromaFollow = 0.4f,
            hue = b(0f, 0f, -6f, -10f, -6f, -4f, 0f, 0f),
            bandSaturation = b(0f, 0f, -0.15f, -0.2f, -0.1f, -0.15f, 0f, 0f),
            shadowHue = 225f, shadowAmount = 0.022f, highlightHue = 70f, highlightAmount = 0.018f, grain = 0.06f,
        ),
        Look.TEAL_ORANGE to LookRecipe(
            curve = s(0.9f, 0.02f, 0.985f, 0.49f), saturation = 1.06f, chromaFollow = 0.6f,
            hue = b(6f, -4f, -16f, 45f, 12f, -28f, -20f, 0f),
            bandSaturation = b(0f, 0.1f, -0.05f, -0.2f, 0.15f, 0.1f, -0.3f, -0.2f),
            bandLuminance = b(0f, 0.02f, 0f, -0.04f, -0.03f, -0.04f, 0f, 0f),
            shadowHue = 210f, shadowAmount = 0.03f, highlightHue = 62f, highlightAmount = 0.042f, balance = 0.1f,
        ),
        Look.NIGHT_TUNGSTEN to LookRecipe(
            temp = -0.56f, tint = 0.04f, curve = toe(0.74f) + p(0.5f, 0.43f, 0.75f, 0.76f, 1f, 0.99f), saturation = 1.06f,
            hue = b(0f, -6f, -10f, 30f, 6f, -6f, -10f, 0f),
            bandSaturation = b(0.1f, 0.25f, 0.2f, -0.3f, 0.1f, 0.2f, 0f, 0f),
            bandLuminance = b(0f, 0.03f, 0.03f, -0.03f, 0f, -0.03f, 0f, 0f),
            shadowHue = 255f, shadowAmount = 0.03f, highlightHue = 60f, highlightAmount = 0.02f,
        ),
        Look.GOLDEN to LookRecipe(
            temp = 0.42f, tint = 0.08f, curve = p(0f, 0.025f, 0.25f, 0.27f, 0.5f, 0.55f, 0.78f, 0.83f, 1f, 0.98f), saturation = 1.0f, vibrance = 0.12f,
            hue = b(4f, 0f, -12f, -30f, -10f, -6f, 0f, 0f),
            bandSaturation = b(0.05f, 0.12f, 0.12f, -0.15f, -0.2f, -0.3f, 0f, 0f),
            bandLuminance = b(0f, 0.03f, 0.02f, 0f, 0f, 0f, 0f, 0f),
            highlightHue = 75f, highlightAmount = 0.03f, shadowHue = 40f, shadowAmount = 0.012f,
        ),
        Look.FLAT_LOG to LookRecipe(
            curve = p(0f, 0.13f, 0.25f, 0.32f, 0.5f, 0.5f, 0.75f, 0.67f, 1f, 0.86f), saturation = 0.72f, chromaFollow = 0.3f, skin = 0f,
        ),
        // Food: clean, near-neutral whites (plates, cups, crema stay white), rich reds, oranges and
        // yellows that read ripe, greens nudged fresh, and blues and purples calmed, since they read
        // cold on a plate. That last part also keeps it apart from Vivid pop, which lifts blues.
        Look.FRESH_FOOD to LookRecipe(
            temp = 0.1f, tint = -0.02f, curve = p(0f, 0f, 0.2f, 0.19f, 0.5f, 0.56f, 0.8f, 0.86f, 1f, 1f), saturation = 1.1f, vibrance = 0.3f, chromaFollow = 0.8f,
            hue = b(4f, 4f, -8f, -12f, 0f, 0f, 0f, 0f),
            bandSaturation = b(0.3f, 0.32f, 0.26f, 0.2f, -0.1f, -0.25f, -0.2f, 0.1f),
            bandLuminance = b(0.01f, 0.05f, 0.06f, 0.01f, 0f, -0.01f, 0f, 0f),
        ),
        Look.SOFT_PASTEL to LookRecipe(
            curve = p(0f, 0.02f, 0.06f, 0.077f, 0.12f, 0.152f, 0.25f, 0.305f, 0.5f, 0.58f, 0.78f, 0.84f, 1f, 0.95f), saturation = 0.78f, chromaFollow = 0.4f, tint = 0.06f,
            hue = b(0f, 4f, -8f, 22f, 4f, -10f, 0f, 0f),
            bandSaturation = b(-0.05f, -0.05f, -0.15f, -0.25f, -0.05f, -0.1f, 0.05f, 0.1f),
            bandLuminance = b(0f, 0.03f, 0.04f, 0.05f, 0.04f, 0.05f, 0.03f, 0.03f),
            highlightHue = 20f, highlightAmount = 0.02f, shadowHue = 270f, shadowAmount = 0.015f,
        ),
        Look.TUNGSTEN_CINEMA to LookRecipe(
            temp = -0.62f, tint = -0.04f, curve = p(0f, 0.09f, 0.25f, 0.22f, 0.5f, 0.49f, 0.75f, 0.77f, 1f, 0.97f), saturation = 1.04f,
            hue = b(-4f, -8f, -10f, 30f, 10f, -4f, 0f, 4f),
            bandSaturation = b(0.2f, 0.1f, 0.05f, -0.25f, 0.15f, 0.1f, 0f, 0.05f),
            bandLuminance = b(-0.02f, 0f, 0f, -0.03f, 0f, -0.03f, 0f, 0f),
            shadowHue = 215f, shadowAmount = 0.042f, highlightHue = 45f, highlightAmount = 0.04f, grain = 0.14f,
        ),
        Look.BLEACH_BYPASS to LookRecipe(
            curve = s(1.0f, 0f, 0.97f, 0.44f), saturation = 0.5f, chromaFollow = 0.2f,
            shadowHue = 230f, shadowAmount = 0.012f, highlightHue = 90f, highlightAmount = 0.004f, grain = 0.1f, skin = 0.6f,
        ),
        // Red-filter black and white built as a colour filter on luminance, the way Lightroom's and
        // Capture One's mixers work: reds and oranges up to about a stop, blues and greens down, so
        // a red cup turns light grey with its shading kept instead of near white. A 75% red-channel
        // mix rode on the channel that is noisiest and most often clipped.
        Look.MONO_RED to LookRecipe(
            mono = REC709, monoStops = b(0.9f, 0.65f, 0.3f, -0.45f, -0.7f, -1.0f, -0.5f, 0.35f),
            curve = s(0.9f, 0f, 1f, 0.5f), grain = 0.14f,
        ),
        Look.TONED_MONO to LookRecipe(mono = REC709, curve = p(0f, 0.05f, 0.25f, 0.24f, 0.5f, 0.5f, 0.75f, 0.76f, 1f, 0.97f), grain = 0.1f),
        // Black and white for faces (Selfie B&W). An orange filter on luminance lifts skin up to 0.4 of a
        // stop (in proportion to its colour) and darkens blues, so skin smooths without the red channel's noise. The
        // tone keeps 95% of every shadow value, so a beard, hair and black cloth keep their texture,
        // where a colour look's S-curve under black and white took 27% off (Rich contrast: a dark
        // beard at 20 came out at 15, and black cloth at 10 at 7). The contrast sits in the
        // mid-tones and the top rolls off, so a white top and lit skin keep their shading.
        Look.PORTRAIT_MONO to LookRecipe(
            mono = REC709, monoStops = b(0.44f, 0.4f, 0.24f, -0.2f, -0.36f, -0.56f, -0.32f, 0.16f),
            curve = toe(PORTRAIT_TOE_KEEP) + p(0.5f, 0.5f, 0.75f, 0.78f, 0.9f, 0.9f, 1f, 1f), grain = 0.06f,
        ),
        Look.VIVID_POP to LookRecipe(
            curve = p(0f, 0f, 0.25f, 0.29f, 0.5f, 0.59f, 0.75f, 0.84f, 1f, 1f), saturation = 1.28f, vibrance = 0.35f, chromaFollow = 0.7f, temp = -0.16f,
            hue = b(0f, 0f, -3f, 6f, 6f, -6f, 0f, 0f),
            bandSaturation = b(0.12f, 0.08f, 0.18f, 0.28f, 0.28f, 0.3f, 0.12f, 0.12f),
            bandLuminance = b(0f, 0f, 0.02f, 0f, 0f, -0.04f, 0f, 0f),
        ),
        Look.TRUE_TONE to LookRecipe(
            temp = 0.36f, tint = 0.04f, curve = toe(0.73f, 0.012f, 0.978f) + p(0.5f, 0.47f, 0.75f, 0.85f, 1f, 0.99f), saturation = 1.15f, vibrance = 0.12f, chromaFollow = 0.7f,
            hue = b(3f, 0f, -8f, -14f, -6f, -6f, 0f, 0f),
            bandSaturation = b(0.08f, 0.06f, 0.08f, -0.06f, 0f, 0.08f, 0f, 0f),
            bandLuminance = b(0f, 0.01f, 0.01f, -0.02f, 0f, -0.01f, 0f, 0f),
            highlightHue = 70f, highlightAmount = 0.012f, shadowHue = 230f, shadowAmount = 0.008f,
        ),
        Look.SOFT_GLOW to LookRecipe(
            temp = 0.26f, tint = 0.1f, curve = p(0f, 0.05f, 0.25f, 0.3f, 0.5f, 0.57f, 0.75f, 0.81f, 1f, 0.96f), saturation = 0.92f, chromaFollow = 0.4f,
            hue = b(4f, 2f, -6f, -12f, 0f, -6f, 0f, 0f),
            bandSaturation = b(-0.05f, 0f, -0.1f, -0.2f, -0.1f, -0.1f, 0f, 0.05f),
            bandLuminance = b(0.02f, 0.04f, 0.02f, 0f, 0f, 0f, 0f, 0.02f),
            highlightHue = 40f, highlightAmount = 0.02f,
        ),
    )

    /** The recipe of [look], or null for Original and Natural, which keep the phone's picture. */
    fun of(look: Look): LookRecipe? = recipes[look]
}

/**
 * The skin rule for looks (spec B-04): a look that shifts hues keeps skin protection of at least
 * [MIN_WHEN_HUE_SHIFTS]. Neutral, flat and black-and-white looks need none. A look may go lower
 * only when it is listed in [exceptions] with the reason, so every exception is deliberate.
 */
object LookSkinRule {
    const val MIN_WHEN_HUE_SHIFTS: Float = 0.8f

    val exceptions: Map<Look, String> = mapOf(
        Look.BLEACH_BYPASS to "Bleach bypass desaturates everything, skin included; full protection would bring skin colour back and undo the look",
    )

    /** Looks that break the rule: hue-shifting, below the minimum and not listed as an exception. */
    fun violations(): List<Look> = Look.entries.filter { look ->
        val recipe = LookRecipes.of(look) ?: return@filter false
        recipe.shiftsHue && recipe.skin < MIN_WHEN_HUE_SHIFTS && look !in exceptions
    }
}
