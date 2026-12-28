package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * A sharp edge (dark hair against a light wall) gets no light or dark rim from the local
 * tools. Measured on the CPU reference, which the GPU shader mirrors.
 */
class EdgeRimTest {

    private val w = 1024
    private val h = 256

    private fun grey(v: Float): Int {
        val q = (ColorMath.linearToSrgbExact(v.coerceIn(0f, 1f)) * 255f + 0.5f).toInt()
        return (0xFF shl 24) or (q shl 16) or (q shl 8) or q
    }

    private fun edge(): IntArray {
        val rnd = Random(3)
        return IntArray(w * h) { i ->
            val base = if (i % w < w / 2) DARK else BRIGHT
            grey(base * (1f + (rnd.nextFloat() - 0.5f) * 0.04f))
        }
    }

    private fun develop(px: IntArray, s: DevelopSettings): IntArray {
        val out = IntArray(px.size)
        DevelopCpu.develop(px, w, h, 0, 0, DevelopUniforms(s, DevelopFrame(1f, w.toFloat(), h.toFloat())), DevelopAnalysis.of(px, w, h), out)
        return out
    }

    private fun column(px: IntArray, x: Int): Float {
        var sum = 0f
        for (y in h / 4 until 3 * h / 4) sum += (px[y * w + x] shr 8) and 0xFF
        return sum / (h / 2)
    }

    /** Largest gap, in 8-bit levels, between a column near the edge and the far wall on the same side. */
    private fun rim(out: IntArray): Float {
        val farBright = column(out, w - 40)
        val farDark = column(out, 40)
        var worst = 0f
        for (d in 2..120) {
            worst = maxOf(worst, abs(column(out, w / 2 + d) - farBright), abs(column(out, w / 2 - 1 - d) - farDark))
        }
        return worst
    }

    private fun assertNoRim(param: DevelopParam, limit: Float) {
        val px = edge()
        for (v in listOf(param.min, param.max)) {
            val r = rim(develop(px, DevelopSettings.DEFAULT.with(param, v)))
            assertTrue("${param.name} $v leaves a rim of $r levels along a sharp edge (limit $limit)", r < limit)
        }
    }

    @Test fun clarityLeavesNoRim() = assertNoRim(DevelopParam.CLARITY, 3f)

    @Test fun highlightsLeaveNoRim() = assertNoRim(DevelopParam.HIGHLIGHTS, 2f)

    @Test fun shadowsLeaveNoRim() = assertNoRim(DevelopParam.SHADOWS, 2f)

    @Test fun dehazeLeavesNoRim() = assertNoRim(DevelopParam.DEHAZE, 4f)

    @Test fun textureLeavesNoRim() = assertNoRim(DevelopParam.TEXTURE, 5f)

    @Test
    fun clarityStillAddsMidtoneContrastAwayFromEdges() {
        val px = IntArray(w * h) { i -> grey(0.18f * (1f + 0.25f * sin((i % w) * 0.05f))) }
        val plain = develop(px, DevelopSettings.DEFAULT)
        val punchy = develop(px, DevelopSettings.DEFAULT.with(DevelopParam.CLARITY, 100f))
        fun spread(out: IntArray): Float {
            val cols = (100 until w - 100).map { column(out, it) }
            return cols.max() - cols.min()
        }
        assertTrue("clarity +100 should widen soft midtone ripples", spread(punchy) > spread(plain) * 1.25f)
    }

    @Test
    fun theShaderUsesTheSameEdgeRules() {
        val src = DevelopShaders.MAIN
        assertTrue(src.contains("1.0 - sstep(CLARITY_CALM_FROM, CLARITY_CALM_TO, clarityEdge)"))
        assertTrue(src.contains("clarityEdge = edgeHere;"))
        assertTrue(src.contains("CLARITY_DETAIL * tanhSafe((logY - clarityBase) / CLARITY_DETAIL)"))
        assertTrue(src.contains("TONE_EDGE * sstep(EDGE_CALM_FROM, EDGE_CALM_TO, gd.x)"))
    }

    private companion object {
        const val DARK = 0.02f
        const val BRIGHT = 0.55f
    }
}
