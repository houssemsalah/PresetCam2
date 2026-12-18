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
    fun warmLooksPushRedAboveBlueInMidtones() {
        listOf(Look.WARM_FILM, Look.GOLDEN).forEach { look ->
            val curves: ChannelCurves = LookCurves.of(look)
            val red: FloatArray = LookCurves.sample(curves.red, 33)
            val blue: FloatArray = LookCurves.sample(curves.blue, 33)
            assertTrue("$look mid red > blue", red[16 * 2 + 1] > blue[16 * 2 + 1])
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
}
