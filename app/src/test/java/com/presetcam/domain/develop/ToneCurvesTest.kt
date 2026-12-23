package com.presetcam.domain.develop

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToneCurvesTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    @Test
    fun straightCurvesMakeNoTable() {
        assertNull(ToneCurves.lut(DevelopSettings()))
        val straight = DevelopSettings().with(PointCurves.NONE.with(CurveChannel.MASTER, listOf(CurvePoint(0f, 0f), CurvePoint(0.5f, 0.5f), CurvePoint(1f, 1f))))
        assertTrue(straight.curve.isDefault)
        assertNull(ToneCurves.lut(straight))
    }

    @Test
    fun tidyAddsEndsSortsAndMerges() {
        val t = ToneCurves.tidy(listOf(CurvePoint(0.7f, 0.8f), CurvePoint(0.3f, 0.2f), CurvePoint(0.31f, 0.25f)))
        assertEquals(0f, t.first().x)
        assertEquals(1f, t.last().x)
        assertEquals(4, t.size)
        assertTrue(t.zipWithNext().all { (a, b) -> b.x > a.x })
    }

    @Test
    fun splinePassesThroughPointsAndStaysMonotone() {
        val pts = ToneCurves.tidy(listOf(CurvePoint(0.25f, 0.18f), CurvePoint(0.5f, 0.5f), CurvePoint(0.75f, 0.84f)))
        val spline = ToneCurves.Spline(pts)
        pts.forEach { assertEquals(it.y, spline.at(it.x), 1e-4f) }
        var last = -1f
        for (i in 0..1000) {
            val y = spline.at(i / 1000f)
            assertTrue("dip at $i", y >= last - 1e-6f)
            last = y
        }
    }

    @Test
    fun parametricKeepsEndsAndMovesItsRange() {
        for (amount in listOf(-1f, 1f)) {
            assertEquals(0f, ToneCurves.parametric(amount, amount, amount, amount, 0.25f, 0.5f, 0.75f, 0f), 1e-6f)
            assertEquals(1f, ToneCurves.parametric(amount, amount, amount, amount, 0.25f, 0.5f, 0.75f, 1f), 1e-6f)
        }
        val lifted = ToneCurves.parametric(0f, 0f, 0f, 1f, 0.25f, 0.5f, 0.75f, 0.12f)
        assertTrue(lifted > 0.2f && lifted < 0.3f)
        // Shadows barely touch the highlights.
        assertEquals(0.85f, ToneCurves.parametric(0f, 0f, 0f, 1f, 0.25f, 0.5f, 0.75f, 0.85f), 1e-4f)
    }

    @Test
    fun parametricTableNeverDarkensABrighterInput() {
        val s = DevelopSettings().with(DevelopParam.CURVE_DARKS, -100f).with(DevelopParam.CURVE_LIGHTS, 100f).with(DevelopParam.CURVE_SHADOWS, 100f)
        val lut = assertNotNullLut(s)
        for (c in 0..2) for (i in 1 until ToneCurves.SIZE) assertTrue(lut[i * 3 + c] >= lut[(i - 1) * 3 + c])
    }

    @Test
    fun channelCurvesOnlyChangeTheirChannel() {
        val s = DevelopSettings().with(PointCurves.NONE.with(CurveChannel.BLUE, listOf(CurvePoint(0.5f, 0.6f))))
        val lut = assertNotNullLut(s)
        val mid = ToneCurves.SIZE / 2
        assertEquals(mid / (ToneCurves.SIZE - 1f), lut[mid * 3], 1e-4f)
        assertTrue(lut[mid * 3 + 2] > lut[mid * 3] + 0.05f)
    }

    @Test
    fun sampleInterpolates() {
        val lut = ToneCurves.IDENTITY
        assertEquals(0.4321f, ToneCurves.sample(lut, 1, 0.4321f), 1e-4f)
        assertEquals(1f, ToneCurves.sample(lut, 0, 2f), 1e-6f)
    }

    @Test
    fun profilesAddUnderTheSliders() {
        val s = DevelopSettings().with(Profile.VIVID).with(DevelopParam.SATURATION, 20f)
        val e = Profile.effective(s)
        assertEquals(30f, e[DevelopParam.SATURATION], 0.5f)
        assertEquals(20f, s[DevelopParam.SATURATION])
        val half = Profile.effective(s.with(DevelopParam.PROFILE_AMOUNT, 50f))
        assertEquals(25f, half[DevelopParam.SATURATION], 0.5f)
        assertTrue(DevelopUniforms(DevelopSettings().with(Profile.MONO), DevelopFrame(1f, 100f, 100f)).mono)
        assertFalse(DevelopUniforms(DevelopSettings().with(Profile.MONO).with(DevelopParam.PROFILE_AMOUNT, 0f), DevelopFrame(1f, 100f, 100f)).mono)
        assertNotNull(ToneCurves.lut(DevelopSettings().with(Profile.LANDSCAPE)))
        assertNull(ToneCurves.lut(DevelopSettings().with(Profile.COLOUR)))
    }

    @Test
    fun settingsKeepCurvesAndProfileThroughSlidersAndJson() {
        val s = DevelopSettings()
            .with(Profile.PORTRAIT)
            .with(PointCurves.NONE.with(CurveChannel.MASTER, listOf(CurvePoint(0.3f, 0.25f), CurvePoint(0.7f, 0.76f))))
            .with(DevelopParam.EXPOSURE, 0.3f)
        assertEquals(Profile.PORTRAIT, s.profile)
        assertFalse(s.curve.isDefault)
        assertFalse(s.isDefault)
        val back = json.decodeFromString(DevelopSettings.serializer(), json.encodeToString(DevelopSettings.serializer(), s))
        assertEquals(s, back)
        // Settings saved before curves existed still load.
        val old = json.decodeFromString(DevelopSettings.serializer(), """{"values":{"EXPOSURE":0.5}}""")
        assertEquals(Profile.COLOUR, old.profile)
        assertTrue(old.curve.isDefault)
        // Resets.
        assertTrue(s.reset(DevelopSection.CURVE).curve.isDefault)
        assertEquals(Profile.COLOUR, s.reset(DevelopGroup.COLOR).profile)
        assertEquals(Profile.PORTRAIT, s.reset(DevelopGroup.LIGHT).profile)
        assertEquals("Profile Portrait", s.describeChange(s.with(Profile.COLOUR)))
        assertTrue(s.summary().contains("Profile Portrait"))
    }

    @Test
    fun developedCurveDarkensMidtones() {
        val s = DevelopSettings().with(PointCurves.NONE.with(CurveChannel.MASTER, listOf(CurvePoint(0.5f, 0.35f))))
        val grey = (0xFF shl 24) or (128 shl 16) or (128 shl 8) or 128
        val px = IntArray(16 * 16) { grey }
        val out = IntArray(px.size)
        DevelopCpu.develop(px, 16, 16, 0, 0, DevelopUniforms(s, DevelopFrame(1f, 16f, 16f)), DevelopAnalysis.of(px, 16, 16), out)
        val g = (out[8 * 16 + 8] shr 8) and 0xFF
        assertTrue("got $g", g in 80..100)
    }

    private fun assertNotNullLut(s: DevelopSettings): FloatArray {
        val lut = ToneCurves.lut(s)
        assertNotNull(lut)
        return lut!!
    }
}
