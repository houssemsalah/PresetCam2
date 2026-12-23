package com.presetcam.domain.look

import com.presetcam.domain.Look
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Strong looks add colour. Where that colour would run past what the screen can show, it must
 * roll off gradually: two reds that differ in the photo still differ after the look, so a red
 * cup or a tomato keeps its shading instead of turning into one flat patch.
 */
class LookGamutTest {
    @Test
    fun saturatedRedsKeepTheirShadingUnderVividLooks() {
        val out = FloatArray(3)
        listOf(Look.FRESH_FOOD, Look.VIVID_POP, Look.GOLDEN, Look.TRUE_TONE).forEach { look ->
            var previous = -1f
            var gb = 0.45f
            while (gb >= 0.2f - 1e-4f) {
                LookLuts.grade(look, 1f, 0.75f, gb, gb, out)
                val spread = out.max() - out.min()
                assertTrue("$look red at g=b=$gb: colour $spread after $previous", spread > previous + 1e-3f)
                previous = spread
                gb -= 0.05f
            }
        }
    }
}
