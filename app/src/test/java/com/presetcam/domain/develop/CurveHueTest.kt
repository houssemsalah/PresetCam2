package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * The parametric curve sliders and the "All" curve change brightness, not colour. Dec 25 review:
 * Lights and Darks shifted hue (skin went pink, greens brown, 5/10) because the curve ran on each
 * channel. Red, Green and Blue curves still work on their own channel.
 */
class CurveHueTest {

    private val colours = mapOf(
        "skin" to intArrayOf(224, 172, 140),
        "dark skin" to intArrayOf(120, 80, 60),
        "foliage" to intArrayOf(70, 130, 60),
        "sky" to intArrayOf(110, 160, 220),
        "orange" to intArrayOf(230, 130, 40),
    )

    private fun develop(rgb: IntArray, s: DevelopSettings): FloatArray {
        val px = IntArray(32 * 32) { (0xFF shl 24) or (rgb[0] shl 16) or (rgb[1] shl 8) or rgb[2] }
        val out = IntArray(px.size)
        DevelopCpu.develop(px, 32, 32, 0, 0, DevelopUniforms(s, DevelopFrame(1f, 32f, 32f)), DevelopAnalysis.flat(), out)
        val c = out[16 * 32 + 16]
        val lab = FloatArray(3)
        ColorMath.linearToOklab(
            ColorMath.srgbToLinearExact(((c shr 16) and 0xFF) / 255f),
            ColorMath.srgbToLinearExact(((c shr 8) and 0xFF) / 255f),
            ColorMath.srgbToLinearExact((c and 0xFF) / 255f),
            lab,
        )
        return lab
    }

    private fun hue(lab: FloatArray): Float = Math.toDegrees(atan2(lab[2], lab[1]).toDouble()).toFloat()

    private fun hueDelta(a: Float, b: Float): Float { val d = abs(a - b) % 360f; return if (d > 180f) 360f - d else d }

    private fun assertHueKept(s: DevelopSettings, what: String) {
        for ((name, rgb) in colours) {
            val before = develop(rgb, DevelopSettings.DEFAULT)
            val after = develop(rgb, s)
            val d = hueDelta(hue(before), hue(after))
            assertTrue("$what moves the hue of $name by ${"%.1f".format(d)} degrees", d < 3f)
        }
    }

    @Test fun lightsKeepHue() {
        assertHueKept(DevelopSettings.DEFAULT.with(DevelopParam.CURVE_LIGHTS, 100f), "Lights +100")
        assertHueKept(DevelopSettings.DEFAULT.with(DevelopParam.CURVE_LIGHTS, -100f), "Lights -100")
    }

    @Test fun darksKeepHue() {
        assertHueKept(DevelopSettings.DEFAULT.with(DevelopParam.CURVE_DARKS, 100f), "Darks +100")
        assertHueKept(DevelopSettings.DEFAULT.with(DevelopParam.CURVE_DARKS, -100f), "Darks -100")
    }

    @Test fun allCurveKeepsHue() {
        val s = DevelopSettings.DEFAULT.with(PointCurves.NONE.with(CurveChannel.MASTER, listOf(CurvePoint(0.25f, 0.15f), CurvePoint(0.75f, 0.85f))))
        assertHueKept(s, "An S curve on All")
    }

    @Test fun aLightColourPushedUpStaysUnderWhiteAndKeepsSomeColour() {
        val s = DevelopSettings.DEFAULT.with(DevelopParam.CURVE_HIGHLIGHTS, 100f).with(DevelopParam.CURVE_LIGHTS, 100f)
        val lab = develop(intArrayOf(240, 200, 120), s)
        val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        assertTrue("a light yellow lifted by Highlights and Lights went grey (chroma $chroma)", chroma > 0.04f)
    }

    @Test fun aGreyGetsExactlyTheCurve() {
        val s = DevelopSettings.DEFAULT.with(PointCurves.NONE.with(CurveChannel.MASTER, listOf(CurvePoint(0.25f, 0.15f), CurvePoint(0.75f, 0.85f))))
        val parts = ToneCurves.parts(s)!!
        for (e in listOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) {
            val g = ColorMath.srgbToLinearExact(e)
            val c = floatArrayOf(g, g, g)
            DevelopKernel.brightnessCurve(parts.tone!!, c)
            val want = ColorMath.srgbToLinearExact(ToneCurves.sample1(parts.tone!!, e))
            for (v in c) assertTrue("grey $e: got $v, the curve says $want", abs(v - want) < 1e-4f)
        }
    }

    @Test fun aCurveToWhiteStillTurnsBrightColoursWhite() {
        val s = DevelopSettings.DEFAULT.with(PointCurves.NONE.with(CurveChannel.MASTER, listOf(CurvePoint(0.6f, 1f))))
        val parts = ToneCurves.parts(s)!!
        val c = floatArrayOf(ColorMath.srgbToLinearExact(0.95f), ColorMath.srgbToLinearExact(0.75f), ColorMath.srgbToLinearExact(0.5f))
        DevelopKernel.brightnessCurve(parts.tone!!, c)
        for (v in c) assertTrue("a light orange taken to white by the curve should be white, got ${c.toList()}", v > 0.99f)
    }

    @Test fun blueCurveStillTintsOnlyBlue() {
        val s = DevelopSettings.DEFAULT.with(PointCurves.NONE.with(CurveChannel.BLUE, listOf(CurvePoint(0.5f, 0.65f))))
        val grey = develop(intArrayOf(128, 128, 128), s)
        assertTrue("the Blue curve should turn grey bluish (b ${grey[2]})", grey[2] < -0.02f)
    }
}
