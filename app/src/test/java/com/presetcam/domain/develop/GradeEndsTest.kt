package com.presetcam.domain.develop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor

/**
 * Colour grading near black and white (Dec 25 review, 7/10: "tints pure white and black"). A
 * strong tint pushed near-black greys to the gamut's edge, crushing a channel to 0 (shadow teal:
 * 8 became 0,11,12), and near-white greys to 255 (highlight orange: 245 became 255,242,238).
 * Fails on 1.23.25. See DevelopColour.GRADE_ROOM.
 */
class GradeEndsTest {
    private val greys = intArrayOf(0, 3, 8, 16, 32, 64, 128, 192, 230, 245, 250, 253, 255)

    private fun grade(vararg m: Pair<DevelopParam, Float>): List<IntArray> {
        val w = greys.size
        val px = IntArray(w) { (0xFF shl 24) or (greys[it] * 0x010101) }
        val out = IntArray(w)
        DevelopCpu.develop(px, w, 1, 0, 0, DevelopUniforms(DevelopSettings().with(m.toMap()), DevelopFrame(1f, w.toFloat(), 1f)), DevelopAnalysis.flat(), out)
        return out.map { intArrayOf((it shr 16) and 255, (it shr 8) and 255, it and 255) }
    }

    private val tints = listOf(
        "shadows teal" to grade(DevelopParam.GRADE_SHADOW_HUE to 200f, DevelopParam.GRADE_SHADOW_SAT to 100f),
        "shadows orange" to grade(DevelopParam.GRADE_SHADOW_HUE to 40f, DevelopParam.GRADE_SHADOW_SAT to 100f),
        "highlights orange" to grade(DevelopParam.GRADE_HIGH_HUE to 40f, DevelopParam.GRADE_HIGH_SAT to 100f),
        "highlights blue" to grade(DevelopParam.GRADE_HIGH_HUE to 230f, DevelopParam.GRADE_HIGH_SAT to 100f),
        "global magenta" to grade(DevelopParam.GRADE_GLOBAL_HUE to 320f, DevelopParam.GRADE_GLOBAL_SAT to 100f),
    )

    @Test fun pureBlackAndWhiteStayNeutral() {
        for ((name, out) in tints) {
            assertEquals("$name moves black", listOf(0, 0, 0), out.first().toList())
            assertEquals("$name moves white", listOf(255, 255, 255), out.last().toList())
        }
    }

    @Test fun nearBlackKeepsEveryChannel() {
        for ((name, out) in tints) for (i in 1..4) {
            val v = greys[i]
            assertTrue("$name crushes grey $v to ${out[i].toList()}", out[i].min() >= floor(0.3 * v))
        }
    }

    @Test fun nearWhiteIsNotPushedToClipping() {
        for ((name, out) in tints) for (i in 8..9) {
            assertTrue("$name pushes grey ${greys[i]} to ${out[i].toList()}", out[i].max() <= 252)
        }
    }

    @Test fun theTintStillShows() {
        val teal = tints[0].second[5]
        assertTrue("shadow teal gone at 64: ${teal.toList()}", teal[1] - teal[0] >= 15)
        val orange = tints[2].second[7]
        assertTrue("highlight orange gone at 192: ${orange.toList()}", orange[0] - orange[2] >= 30)
    }
}
