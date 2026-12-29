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
