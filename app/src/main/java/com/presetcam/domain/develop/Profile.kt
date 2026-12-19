package com.presetcam.domain.develop

import kotlinx.serialization.Serializable

/**
 * What a profile does: a base tone curve and offsets to the colour sliders, in slider units
 * (-100..100). The offsets are added under the user's own sliders and scaled by the profile's
 * Amount, so every slider still starts at zero and works the same on any profile.
 */
class ProfileLook(
    val curve: List<CurvePoint> = emptyList(),
    val saturation: Float = 0f,
    val vibrance: Float = 0f,
    /** Hue, saturation and luminance offsets for each of the eight colours. */
    val mix: Map<MixColour, Triple<Float, Float, Float>> = emptyMap(),
    val mono: Boolean = false,
    /** Black and white mixer offsets, used when [mono]. */
    val monoMix: Map<MixColour, Float> = emptyMap(),
)

/**
 * The starting rendering of a photo, like Lightroom's profiles or a camera's picture styles,
 * each tuned to stay natural: none clips colours or crushes shadows at 100%, and Amount runs
 * from 0 (the plain photo) to 200%.
 */
@Serializable
enum class Profile(val label: String, val description: String) {
    COLOUR("Colour", "The photo as the camera made it"),
    NATURAL("Natural", "Softer contrast and calmer colour"),
    FLAT("Flat", "Low contrast, a starting point for grading"),
    PORTRAIT("Portrait", "Gentle contrast and even skin"),
    LANDSCAPE("Landscape", "Deeper skies and richer greens"),
    VIVID("Vivid", "Punchy contrast and colour"),
    MONO("Mono", "Balanced black and white"),
    MONO_CONTRAST("Mono contrast", "Bold black and white"),
    ;

    val look: ProfileLook get() = LOOKS.getValue(this)

    companion object {
        private fun c(vararg xy: Float): List<CurvePoint> = xy.toList().chunked(2).map { CurvePoint(it[0], it[1]) }

        private val LOOKS: Map<Profile, ProfileLook> = mapOf(
            COLOUR to ProfileLook(),
            NATURAL to ProfileLook(
                curve = c(0f, 0.01f, 0.25f, 0.265f, 0.5f, 0.5f, 0.75f, 0.735f, 1f, 0.99f),
                saturation = -6f,
                vibrance = 4f,
            ),
            FLAT to ProfileLook(
                curve = c(0f, 0.04f, 0.25f, 0.3f, 0.5f, 0.52f, 0.75f, 0.72f, 1f, 0.96f),
                saturation = -14f,
                vibrance = -4f,
            ),
            PORTRAIT to ProfileLook(
                curve = c(0f, 0f, 0.25f, 0.255f, 0.5f, 0.51f, 0.75f, 0.76f, 1f, 1f),
                saturation = -3f,
                mix = mapOf(
                    MixColour.RED to Triple(6f, -8f, 4f),
                    MixColour.ORANGE to Triple(0f, -8f, 8f),
                    MixColour.YELLOW to Triple(-4f, -4f, 2f),
                ),
            ),
            LANDSCAPE to ProfileLook(
                curve = c(0f, 0f, 0.25f, 0.235f, 0.5f, 0.5f, 0.75f, 0.77f, 1f, 1f),
                vibrance = 14f,
                mix = mapOf(
                    MixColour.YELLOW to Triple(-6f, 6f, 0f),
                    MixColour.GREEN to Triple(-4f, 10f, -4f),
                    MixColour.AQUA to Triple(0f, 8f, -4f),
                    MixColour.BLUE to Triple(0f, 12f, -8f),
                ),
            ),
            VIVID to ProfileLook(
                curve = c(0f, 0f, 0.25f, 0.225f, 0.5f, 0.5f, 0.75f, 0.785f, 1f, 1f),
                saturation = 10f,
                vibrance = 16f,
                mix = mapOf(MixColour.ORANGE to Triple(0f, -6f, 0f)),
            ),
            MONO to ProfileLook(
                curve = c(0f, 0f, 0.25f, 0.245f, 0.5f, 0.5f, 0.75f, 0.76f, 1f, 1f),
                mono = true,
                monoMix = mapOf(MixColour.RED to 8f, MixColour.ORANGE to 12f, MixColour.BLUE to -8f),
            ),
            MONO_CONTRAST to ProfileLook(
                curve = c(0f, 0f, 0.25f, 0.2f, 0.5f, 0.5f, 0.75f, 0.81f, 1f, 1f),
                mono = true,
                monoMix = mapOf(MixColour.RED to 18f, MixColour.ORANGE to 14f, MixColour.YELLOW to 10f, MixColour.BLUE to -24f, MixColour.AQUA to -12f),
            ),
        )

        /**
         * [settings] with its profile's colour offsets added under the user's sliders, scaled by
         * Amount: what the engine develops with. The tone curve part is applied by [ToneCurves.lut].
         */
        fun effective(settings: DevelopSettings): DevelopSettings {
            val profile = settings.profile
            if (profile == COLOUR) return settings
            val amount = settings[DevelopParam.PROFILE_AMOUNT] / 100f
            if (amount == 0f) return settings
            val look = profile.look
            val changes = LinkedHashMap<DevelopParam, Float>()
            fun add(p: DevelopParam, offset: Float) {
                if (offset != 0f) changes[p] = (settings[p] + offset * amount).coerceIn(p.min, p.max)
            }
            add(DevelopParam.SATURATION, look.saturation)
            add(DevelopParam.VIBRANCE, look.vibrance)
            look.mix.forEach { (colour, hsl) ->
                add(colour.hueParam, hsl.first)
                add(colour.saturationParam, hsl.second)
                add(colour.luminanceParam, hsl.third)
            }
            if (look.mono) {
                changes[DevelopParam.BW] = 1f
                look.monoMix.forEach { (colour, v) -> add(colour.monoParam, v) }
            }
            return settings.with(changes)
        }
    }
}
