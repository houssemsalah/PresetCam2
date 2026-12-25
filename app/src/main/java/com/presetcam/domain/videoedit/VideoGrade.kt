package com.presetcam.domain.videoedit

import com.presetcam.domain.FilterSettings
import com.presetcam.domain.GradeCpu
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import com.presetcam.domain.edit.Adjust
import com.presetcam.domain.edit.ColorMath
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow

/**
 * The photo editor's colour tools for a video (R 1.23.15): a look with its strength, the Light
 * sliders (exposure, contrast, highlights, shadows, whites, blacks) and the Colour sliders
 * (warmth, tint, saturation, vibrance). Every slider runs from -1 to 1; 0 changes nothing.
 *
 * A video is graded frame by frame on the GPU, so all of it is baked into one 3D LUT
 * ([VideoGradeBaker.cube]) that the preview and the saved file both use. Tools that need the
 * pixels around each pixel (clarity, texture, grain) stay photo-only.
 */
data class VideoGrade(
    val look: Look = Look.NONE,
    /** Look strength, 0..[FilterSettings.MAX_INTENSITY]; 1 is the look as designed. */
    val strength: Float = 1f,
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val saturation: Float = 0f,
    val vibrance: Float = 0f,
) {
    /** True when a look with a colour grade is chosen at a strength that shows. */
    val lookOn: Boolean get() = look != Look.NONE && look != Look.NATURAL && strength > EPS

    val lightOn: Boolean get() = listOf(exposure, contrast, highlights, shadows, whites, blacks).any { abs(it) > EPS }

    val colourOn: Boolean get() = listOf(warmth, tint, saturation, vibrance).any { abs(it) > EPS }

    /** True when the grade leaves every pixel as it is, so no LUT need run. */
    val isIdentity: Boolean get() = !lookOn && !lightOn && !colourOn

    /** "Warm film, light, colour" for the save message; empty when nothing changed. */
    fun summary(): List<String> = buildList {
        if (lookOn) add(look.label)
        if (lightOn) add("light")
        if (colourOn) add("colour")
    }

    /** Every value in its range. */
    fun normalized(): VideoGrade = copy(
        strength = strength.coerceIn(0f, FilterSettings.MAX_INTENSITY),
        exposure = exposure.coerceIn(-1f, 1f),
        contrast = contrast.coerceIn(-1f, 1f),
        highlights = highlights.coerceIn(-1f, 1f),
        shadows = shadows.coerceIn(-1f, 1f),
        whites = whites.coerceIn(-1f, 1f),
        blacks = blacks.coerceIn(-1f, 1f),
        warmth = warmth.coerceIn(-1f, 1f),
        tint = tint.coerceIn(-1f, 1f),
        saturation = saturation.coerceIn(-1f, 1f),
        vibrance = vibrance.coerceIn(-1f, 1f),
    )

    companion object {
        private const val EPS = 0.005f
        val NONE = VideoGrade()

        /** Exposure at the slider's end, in stops. */
        const val EXPOSURE_STOPS = 2f
    }
}

/** Turns a [VideoGrade] into pixels: a 3D LUT for the video and graded copies of still frames. */
object VideoGradeBaker {
    /** Points per side of the video LUT; 33 is the size the photo looks are designed at. */
    const val SIZE: Int = 33

    /**
     * The grade as an [SIZE]-point cube indexed `[red][green][blue]`, each entry an opaque ARGB
     * colour: the layout Media3's `SingleColorLut.createFromCube` takes.
     */
    fun cube(grade: VideoGrade, size: Int = SIZE): Array<Array<IntArray>> {
        require(size >= 2) { "A LUT needs at least two points per side" }
        val n = size * size * size
        val argb = IntArray(n)
        val last = size - 1f
        var i = 0
        for (r in 0 until size) for (g in 0 until size) for (b in 0 until size) {
            argb[i++] = pack(r / last, g / last, b / last)
        }
        grade(argb, size * size, size, grade)
        return Array(size) { r -> Array(size) { g -> IntArray(size) { b -> argb[(r * size + g) * size + b] } } }
    }

    /**
     * Grades [argb] (an image of [width] x [height]) in place with [grade]: light first, then the
     * look, then the colour sliders, as the photo editor stacks them.
     */
    fun grade(argb: IntArray, width: Int, height: Int, grade: VideoGrade) {
        require(argb.size >= width * height) { "Buffer is smaller than $width x $height" }
        val g = grade.normalized()
        if (g.isIdentity) return
        if (g.lightOn) {
            val px = FloatArray(3)
            for (i in 0 until width * height) {
                val c = argb[i]
                px[0] = ((c shr 16) and 0xFF) / 255f
                px[1] = ((c shr 8) and 0xFF) / 255f
                px[2] = (c and 0xFF) / 255f
                light(g, px)
                argb[i] = (c and ALPHA) or (pack(px[0], px[1], px[2]) and RGB)
            }
        }
        if (g.lookOn) GradeCpu.apply(argb, width, height, 0, height, lookParams(g), seed = 0f)
        if (g.colourOn) GradeCpu.apply(argb, width, height, 0, height, colourParams(g), seed = 0f)
    }

    /** The look alone at its strength; grain is left out because a LUT can't hold it. */
    internal fun lookParams(g: VideoGrade): GradeParams =
        GradeParams.combine(g.look, FilterSettings(intensity = g.strength), protectSkin = true).copy(grain = 0f)

    /** The Colour sliders on their own, at full strength, with skin tones protected. */
    internal fun colourParams(g: VideoGrade): GradeParams = GradeParams.combine(
        Look.NONE,
        FilterSettings(
            saturation = 1f + g.saturation,
            warmth = g.warmth,
            tint = g.tint,
            vibrance = g.vibrance,
            intensity = 1f,
        ),
        protectSkin = true,
    ).copy(grain = 0f)

    /**
     * The Light sliders on one display-space pixel, in place. Exposure is a gain in linear light
     * with a soft shoulder; the rest are the photo editor's tone curves applied to the pixel's
     * luminance, with its colour kept in proportion so hues don't shift.
     */
    fun light(g: VideoGrade, rgb: FloatArray) {
        if (abs(g.exposure) > 0f) {
            for (c in 0..2) rgb[c] = ColorMath.toLinear(rgb[c].coerceIn(0f, 1f))
            ColorMath.gainWithShoulder(rgb, 2f.pow(g.exposure * VideoGrade.EXPOSURE_STOPS))
            for (c in 0..2) rgb[c] = ColorMath.toSrgb(rgb[c].coerceIn(0f, 1f))
        }
        val y = (LUMA_R * rgb[0] + LUMA_G * rgb[1] + LUMA_B * rgb[2]).coerceIn(0f, 1f)
        var t = y
        if (g.highlights != 0f || g.shadows != 0f) {
            val linear = max(ColorMath.toLinear(t), 1e-6f)
            val base = log2(linear)
            val stops = Adjust.highlightStops(base, g.highlights) + Adjust.shadowStops(base, g.shadows)
            t = ColorMath.toSrgb((linear * 2f.pow(stops)).coerceIn(0f, 1f))
        }
        if (g.contrast != 0f) t = Adjust.contrast(t, g.contrast)
        if (g.whites != 0f) t = Adjust.whites(t, g.whites)
        if (g.blacks != 0f) t = Adjust.blacks(t, g.blacks)
        t = t.coerceIn(0f, 1f)
        if (abs(t - y) < 1e-6f) return
        if (y > DARK) {
            val k = t / y
            for (c in 0..2) rgb[c] *= k
            // Bright colours that would clip roll toward white instead of changing hue.
            val top = max(rgb[0], max(rgb[1], rgb[2]))
            if (top > 1f) {
                val over = ((top - 1f) / top).coerceIn(0f, 1f)
                for (c in 0..2) rgb[c] = (rgb[c] / top) * (1f - over) + over
            }
        } else {
            val d = t - y
            for (c in 0..2) rgb[c] += d
        }
        for (c in 0..2) rgb[c] = rgb[c].coerceIn(0f, 1f)
    }

    private fun pack(r: Float, g: Float, b: Float): Int =
        ALPHA or (byte(r) shl 16) or (byte(g) shl 8) or byte(b)

    private fun byte(v: Float): Int = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()

    private const val ALPHA = 0xFF000000.toInt()
    private const val RGB = 0x00FFFFFF
    private const val LUMA_R = 0.2126f
    private const val LUMA_G = 0.7152f
    private const val LUMA_B = 0.0722f
    private const val DARK = 0.02f
}

/** Output shape of the saved video; the picture is cropped from the centre to fit. */
enum class VideoAspect(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    PORTRAIT("4:5", 4f / 5f),
    STORY("9:16", 9f / 16f),
    WIDE("16:9", 16f / 9f),
}
