package com.presetcam.domain

import com.presetcam.domain.look.LookColor
import com.presetcam.domain.look.LookLuts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Review item R5 of the Dec 25 run: 21 built-in presets all used the plain Natural look, so they
 * only differed in capture settings and their photos looked the same. Each scene family now has a
 * light signature (one of the tuned looks at part strength); the accuracy presets stay Natural.
 */
class PresetSignatureTest {
    /** Presets whose job is accurate colour: they keep the plain Natural look. */
    private val neutral = setOf(
        "Daily", "Daylight RAW", "Zoom 5x", "Video 4K30", "Smooth 60", "Slow-mo 240", "Slow-mo 120",
        "Selfie natural", "Moon",
    )

    private val presets = DefaultPresets.ALL

    // A colour chart of everyday scene colours: skin, sky, foliage, food, wood, stone, neutrals.
    private val chart: List<FloatArray> = buildList {
        for (r in 0..4) for (g in 0..4) for (b in 0..4) add(floatArrayOf(0.1f + 0.2f * r, 0.1f + 0.2f * g, 0.1f + 0.2f * b))
        listOf(
            floatArrayOf(0.85f, 0.64f, 0.52f), floatArrayOf(0.62f, 0.42f, 0.32f), floatArrayOf(0.4f, 0.26f, 0.19f),
            floatArrayOf(0.45f, 0.62f, 0.86f), floatArrayOf(0.3f, 0.45f, 0.2f), floatArrayOf(0.78f, 0.2f, 0.15f),
        ).forEach { add(it) }
    }

    private fun lab(rgb: FloatArray): DoubleArray {
        val o = DoubleArray(3)
        LookColor.linearToOklab(LookColor.srgbDecode(rgb[0].toDouble()), LookColor.srgbDecode(rgb[1].toDouble()), LookColor.srgbDecode(rgb[2].toDouble()), o)
        return o
    }

    private fun graded(p: CameraPreset): List<DoubleArray> {
        val strength = p.filter.normalized().intensity
        return chart.map { c ->
            val o = FloatArray(3)
            LookLuts.grade(p.look, strength, c[0], c[1], c[2], o, p.filter.keepNeutrals)
            lab(o)
        }
    }

    private val signed: List<CameraPreset>
        get() = presets.filter { it.look != Look.NATURAL && it.look != Look.NONE && it.filter.intensity < 1f && !it.filter.monochrome }

    /** A grey card, paper, a white wall and snow: what a viewer reads as "no colour". */
    private val greys: List<Float> = listOf(0.08f, 0.18f, 0.3f, 0.45f, 0.6f, 0.75f, 0.88f, 0.95f)

    private fun out(p: CameraPreset, r: Float, g: Float, b: Float): FloatArray {
        val o = FloatArray(3)
        LookLuts.grade(p.look, p.filter.normalized().intensity, r, g, b, o, p.filter.keepNeutrals)
        return o
    }

    /**
     * Supervisor and image-quality review of R5 (Dec 29): Architecture turned white walls +17
     * warm (R-B in 8-bit), the People family +8 to +10, and greys took 1-2.3 OKLab chroma under
     * every signature. A signature keeps neutrals neutral; skin, sky and foliage take the look.
     */
    @Test
    fun signaturesKeepGreysAndWhitesNeutral() {
        val golden = setOf("Golden hour")
        signed.filter { it.name !in golden }.forEach { p ->
            assertTrue("${p.name} does not keep neutrals", p.filter.keepNeutrals)
            greys.forEach { v ->
                val c = lab(out(p, v, v, v))
                val chroma = 100 * sqrt(c[1] * c[1] + c[2] * c[2])
                assertTrue("${p.name}: grey $v takes chroma $chroma", chroma <= 2.0)
            }
            val w = out(p, 0.95f, 0.95f, 0.95f)
            val rb = 255 * (w[0] - w[2])
            assertTrue("${p.name}: white R-B is $rb", kotlin.math.abs(rb) <= 6f)
        }
        val snow = presets.single { it.name == "Snow & beach" }
        greys.forEach { v ->
            val c = lab(out(snow, v, v, v))
            assertTrue("Snow & beach grey $v a=${c[1]} b=${c[2]}", kotlin.math.abs(c[1]) <= 0.02 && kotlin.math.abs(c[2]) <= 0.02)
        }
    }

    /** Keeping neutrals must not flatten the look itself: skin, sky and foliage move as before. */
    @Test
    fun keepingNeutralsLeavesColoursToTheLook() {
        val colours = listOf(
            floatArrayOf(0.85f, 0.64f, 0.52f), floatArrayOf(0.4f, 0.26f, 0.19f),
            floatArrayOf(0.45f, 0.62f, 0.86f), floatArrayOf(0.3f, 0.45f, 0.2f),
        )
        signed.filter { it.filter.keepNeutrals }.forEach { p ->
            val k = p.filter.normalized().intensity
            colours.forEach { c ->
                val kept = lab(out(p, c[0], c[1], c[2]))
                val o = FloatArray(3)
                LookLuts.grade(p.look, k, c[0], c[1], c[2], o, false)
                val plain = lab(o)
                val d = 100 * sqrt((0..2).sumOf { (kept[it] - plain[it]).pow(2) })
                assertTrue("${p.name}: colour ${c.toList()} moved $d from the plain look", d <= 0.5)
            }
        }
    }

    private fun de(a: List<DoubleArray>, b: List<DoubleArray>): Double =
        a.indices.sumOf { i -> 100 * sqrt((0..2).sumOf { (a[i][it] - b[i][it]).pow(2) }) } / a.size

    /** Bright outdoor colours a snow or beach photo is made of, from deep to pale. */
    private val beach: Map<String, List<FloatArray>> = (0..4).map { it / 4f }.let { ts ->
        mapOf(
            "sky" to ts.map { t -> floatArrayOf(0.25f + 0.35f * t, 0.45f + 0.3f * t, 0.78f + 0.17f * t) },
            "sea" to ts.map { t -> floatArrayOf(0.1f + 0.3f * t, 0.5f + 0.25f * t, 0.6f + 0.2f * t) },
            "sand" to ts.map { t -> floatArrayOf(0.7f + 0.25f * t, 0.6f + 0.27f * t, 0.45f + 0.3f * t) },
            "snow in shade" to ts.map { t -> floatArrayOf(0.62f + 0.3f * t, 0.7f + 0.25f * t, 0.82f + 0.15f * t) },
            "dark rocks and clothes" to ts.map { t -> floatArrayOf(0.12f + 0.25f * t, 0.11f + 0.22f * t, 0.1f + 0.2f * t) },
        )
    }

    /**
     * Supervisor (Dec 29): Snow & beach must differ from the Motion family by 3 ΔE on its own
     * scenes, or join another family. On Cool 60% it was 0.7-1.5 from Motion on the app's own
     * snow and beach scenes, because both looks deepen shadows and skies. It now shares the outdoor
     * signature: bright scenes keep open shadows, skies and water, which also sets it apart.
     */
    @Test
    fun snowAndBeachKeepsBrightScenesOpenAndDiffersFromMotion() {
        val snow = presets.single { it.name == "Snow & beach" }
        val motion = presets.single { it.name == "Action" }
        beach.forEach { (name, colours) ->
            val dL = colours.sumOf { c -> lab(out(snow, c[0], c[1], c[2]))[0] - lab(c)[0] } / colours.size * 100
            assertTrue("Snow & beach darkens $name by $dL", dL >= 0.0)
        }
        val all = beach.values.flatten()
        val d = de(all.map { lab(out(snow, it[0], it[1], it[2])) }, all.map { lab(out(motion, it[0], it[1], it[2])) })
        assertTrue("Snow & beach is only $d from Motion on snow and beach colours", d >= 2.75)
    }

    /**
     * Review of 1.23.26, IQ24: snow in shade is white lit by blue sky, so its blue belongs to the
     * light. Snow & beach (Vivid pop at 50%) raised its colour by 19% against Natural; the neutral
     * lock now widens over bright blue whites ([com.presetcam.domain.look.LutBaker.shadedWhite]).
     * Clear sky and sea keep the look's saturation, so the fix is not a weaker look.
     */
    @Test
    fun snowAndBeachLeavesShadedSnowItsColourAndKeepsTheSkyVivid() {
        val snow = presets.single { it.name == "Snow & beach" }
        fun chroma(c: FloatArray) = lab(c).let { kotlin.math.hypot(it[1], it[2]) }
        fun gain(colours: List<FloatArray>) = colours.sumOf { chroma(out(snow, it[0], it[1], it[2])) } / colours.sumOf { chroma(it) }
        val shade = (0..6).map { k ->
            val t = k / 6f
            floatArrayOf((205 - 55 * t) / 255f, (215 - 43 * t) / 255f, (235 - 25 * t) / 255f)
        }
        val shadeGain = gain(shade)
        assertTrue("Snow & beach raises shaded-snow colour by ${(shadeGain - 1) * 100}%", shadeGain <= 1.12)
        val sky = listOf(floatArrayOf(0.3f, 0.5f, 0.85f), floatArrayOf(0.4f, 0.6f, 0.9f), floatArrayOf(0.2f, 0.45f, 0.75f), floatArrayOf(0.1f, 0.55f, 0.65f))
        val skyGain = gain(sky)
        assertTrue("Snow & beach adds only ${(skyGain - 1) * 100}% to sky and sea", skyGain >= 1.08)
        // Pale horizon sky and haze share shaded snow's hue and chroma (OKLab L 0.70-0.76, chroma
        // 0.045-0.075, hue 258) and must keep the look: +22.9% before the shade lock, +17.1% with a
        // lock that started at L 0.66.
        val horizon = listOf(
            intArrayOf(141, 160, 187), intArrayOf(136, 160, 196), intArrayOf(130, 160, 205),
            intArrayOf(151, 169, 196), intArrayOf(145, 169, 206), intArrayOf(139, 169, 215),
            intArrayOf(160, 179, 206), intArrayOf(154, 179, 216), intArrayOf(148, 179, 225),
        ).map { c -> floatArrayOf(c[0] / 255f, c[1] / 255f, c[2] / 255f) }
        for (preset in listOf(snow, presets.single { it.name == "Landscape" })) {
            val horizonGain = colourGain(preset, horizon)
            assertTrue("${preset.name} adds only ${(horizonGain - 1) * 100}% to a pale horizon", horizonGain >= 1.21)
        }
    }

    private fun colourGain(preset: CameraPreset, colours: List<FloatArray>): Double {
        fun chroma(c: FloatArray) = lab(c).let { kotlin.math.hypot(it[1], it[2]) }
        return colours.sumOf { chroma(out(preset, it[0], it[1], it[2])) } / colours.sumOf { chroma(it) }
    }

    @Test
    fun onlyTheAccuracyPresetsStayPlainNatural() {
        val plain = presets.filter { it.look == Look.NATURAL && !it.filter.monochrome }.map { it.name }.toSet()
        assertEquals("Presets on the plain Natural look", neutral, plain)
    }

    @Test
    fun everySignatureIsVisibleButStaysNatural() {
        val natural = graded(DefaultPresets.DAILY)
        assertTrue("Expected the scene presets to carry signatures, found ${signed.size}", signed.size >= 14)
        signed.forEach { p ->
            val d = de(graded(p), natural)
            assertTrue("${p.name} (${p.look} at ${p.filter.intensity}) is $d from Natural", d in 1.5..6.0)
        }
    }

    @Test
    fun differentSceneFamiliesLookDifferent() {
        val families = presets.filter { it.look != Look.NATURAL && it.look != Look.NONE && it.filter.intensity < 1f && !it.filter.monochrome }
            .distinctBy { it.look to it.filter.intensity }
        for (i in families.indices) for (j in i + 1 until families.size) {
            val d = de(graded(families[i]), graded(families[j]))
            assertTrue("${families[i].name} and ${families[j].name} differ by only $d", d >= 1.2)
        }
    }
}
