package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    private val counts: List<Int> = listOf(16, 32, 64)

    @Test
    fun everyLookSamplesToMonotonicCurvesInsideUnitRange() {
        Look.entries.forEach { look ->
            val curves: ChannelCurves = LookCurves.of(look)
            listOf(curves.red, curves.green, curves.blue).forEach { channel ->
                counts.forEach { count ->
                    val sampled: FloatArray = LookCurves.sample(channel, count)
                    assertEquals("$look size", count * 2, sampled.size)
                    var previousOut: Float = -1f
                    for (i in 0 until count) {
                        val input: Float = sampled[i * 2]
                        val output: Float = sampled[i * 2 + 1]
                        assertTrue("$look input in range", input in 0f..1f)
                        assertTrue("$look output in range", output in 0f..1f)
                        assertTrue("$look monotonic at $i", output >= previousOut)
                        previousOut = output
                    }
                    assertEquals("$look starts at 0", 0f, sampled[0], 1e-4f)
                    assertEquals("$look ends at 1", 1f, sampled[(count - 1) * 2], 1e-4f)
                }
            }
        }
    }

    @Test
    fun ispCurvesAreLuminanceOnlySoSkinHueIsNeverShiftedThere() {
        Look.entries.forEach { look ->
            val curves: ChannelCurves = LookCurves.of(look)
            val red: FloatArray = LookCurves.sample(curves.red, 33)
            val green: FloatArray = LookCurves.sample(curves.green, 33)
            val blue: FloatArray = LookCurves.sample(curves.blue, 33)
            assertTrue("$look red == green", red.contentEquals(green))
            assertTrue("$look green == blue", green.contentEquals(blue))
        }
    }

    @Test
    fun zeroIntensityGivesTheNeutralCurve() {
        val neutral: FloatArray = LookCurves.sample(LookCurves.of(Look.NATURAL, 0f).green, 33)
        Look.entries.forEach { look ->
            val off: FloatArray = LookCurves.sample(LookCurves.of(look, 0f).green, 33)
            for (i in off.indices) assertEquals("$look at $i", neutral[i], off[i], 1e-4f)
        }
    }

    @Test
    fun warmLooksWarmInTheGradeAndProtectSkin() {
        listOf(Look.WARM_FILM, Look.GOLDEN).forEach { look ->
            assertTrue("$look warmth", look.grade.warmth > 0f)
            assertTrue("$look skin protect", look.grade.skinProtect >= 0.7f)
        }
        assertTrue(Look.TEAL_ORANGE.grade.skinProtect >= 0.85f)
    }

    @Test
    fun everyLookExceptPlainOnesChangesTheImage() {
        val plain = setOf(Look.NONE, Look.NATURAL)
        Look.entries.filter { it !in plain }.forEach { look ->
            val gradeChanges = !GradeParams.combine(look, FilterSettings(), protectSkin = false).isIdentity
            val curveChanges = !LookCurves.sample(LookCurves.of(look).green, 33)
                .contentEquals(LookCurves.sample(LookCurves.of(Look.NATURAL).green, 33))
            assertTrue("$look has real processing", gradeChanges || curveChanges)
        }
    }

    @Test
    fun matteLiftsBlacks() {
        val green: FloatArray = LookCurves.sample(LookCurves.of(Look.MATTE).green, 16)
        assertTrue(green[1] > 0.02f)
    }

    @Test
    fun everyBuiltInPresetHasUniqueId() {
        val ids: List<String> = DefaultPresets.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }
    @Test
    fun naturalLooksKeepThePhonesOwnTones() {
        listOf(Look.NONE, Look.NATURAL).forEach { look ->
            val params = GradeParams.combine(look, FilterSettings(), protectSkin = false)
            assertTrue("$look tone is identity", params.toneIsIdentity)
        }
    }

    @Test
    fun relativeToneCurvesAreGentleAndMonotonic() {
        Look.entries.forEach { look ->
            val curve: FloatArray = LookCurves.relative(look)
            assertEquals(LookCurves.TONE_POINTS, curve.size)
            for (i in 1 until curve.size) assertTrue("$look rises at $i", curve[i] >= curve[i - 1])
            assertTrue("$look keeps black near black", curve.first() <= 0.13f)
            assertTrue("$look keeps white near white", curve.last() >= 0.94f)
            if (look != Look.FLAT_LOG && look != Look.MATTE && look != Look.BLEACH_BYPASS) {
                for (i in curve.indices) {
                    val x = i / (curve.size - 1f)
                    assertTrue("$look moves mid tones gently at $i", kotlin.math.abs(curve[i] - x) < 0.09f)
                }
            }
        }
    }

    @Test
    fun zeroIntensityToneIsIdentity() {
        val curve: FloatArray = LookCurves.relative(Look.RICH, intensity = 0f)
        for (i in curve.indices) assertEquals(i / (curve.size - 1f), curve[i], 0.002f)
    }

    @Test
    fun contrastLooksActuallyShapeTone() {
        listOf(Look.RICH, Look.VIVID_POP, Look.FRESH_FOOD).forEach { look ->
            assertTrue("$look tone", !GradeParams.combine(look, FilterSettings(), protectSkin = false).toneIsIdentity)
        }
    }
}
