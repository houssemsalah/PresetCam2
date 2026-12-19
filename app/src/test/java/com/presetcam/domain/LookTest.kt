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
    fun colourLooksLiveInTheLutAndTheShaderColourStageStaysNeutral() {
        Look.entries.filter { it.grade.mono == null }.forEach { look ->
            val grade = look.grade
            assertEquals("$look warmth", 0f, grade.warmth, 0f)
            assertEquals("$look split", 0f, grade.split, 0f)
        }
        assertEquals(MonoFilter.RED, Look.MONO_RED.grade.mono)
        assertTrue(Look.TONED_MONO.grade.split > 0f)
    }

    @Test
    fun everyLookExceptPlainOnesChangesTheImage() {
        val plain = setOf(Look.NONE, Look.NATURAL)
        Look.entries.filter { it !in plain }.forEach { look ->
            val params = GradeParams.combine(look, FilterSettings(), protectSkin = false)
            assertTrue("$look runs its LUT", params.lutOn)
            assertTrue("$look has real processing", !params.isIdentity)
        }
    }

    @Test
    fun matteLiftsBlacks() {
        val green: FloatArray = LookCurves.sample(LookCurves.of(Look.MATTE).green, 16)
        assertTrue(green[1] > 0.02f)
        assertTrue(LookCurves.relative(Look.MATTE).first() > 0.1f)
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
            assertTrue("$look has no LUT", !params.lutOn)
            assertTrue("$look is untouched", params.isIdentity)
        }
    }

    @Test
    fun relativeToneCurvesAreMonotonicAndKeepShadowAndHighlightDetail() {
        Look.entries.forEach { look ->
            val curve: FloatArray = LookCurves.relative(look)
            assertEquals(LookCurves.TONE_POINTS, curve.size)
            for (i in 1 until curve.size) assertTrue("$look rises at $i", curve[i] >= curve[i - 1])
            assertTrue("$look keeps black near black", curve.first() <= 0.17f)
            assertTrue("$look keeps white near white", curve.last() >= 0.85f)
            // Highlights are rolled off, never clipped: the top eighth still has tonal separation.
            assertTrue("$look keeps highlight detail", curve[32] - curve[28] > 0.02f)
            assertTrue("$look keeps shadow detail", curve[4] - curve[0] > 0.02f)
        }
    }

    @Test
    fun zeroIntensityToneIsIdentity() {
        val curve: FloatArray = LookCurves.relative(Look.RICH, intensity = 0f)
        for (i in curve.indices) assertEquals(i / (curve.size - 1f), curve[i], 0.002f)
    }

    @Test
    fun contrastLooksActuallyShapeTone() {
        listOf(Look.RICH, Look.VIVID_POP, Look.FRESH_FOOD, Look.BLEACH_BYPASS).forEach { look ->
            val curve = LookCurves.relative(look)
            // Deeper shadows or brighter mids than the plain line, by a clearly visible amount.
            val maxMove = curve.indices.maxOf { i -> kotlin.math.abs(curve[i] - i / 32f) }
            assertTrue("$look tone moves ${maxMove}", maxMove > 0.03f)
        }
    }
}
