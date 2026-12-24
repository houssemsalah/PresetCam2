package com.presetcam.domain.selftest

import com.presetcam.domain.develop.DevelopAnalysis
import com.presetcam.domain.develop.DevelopCpu
import com.presetcam.domain.develop.DevelopFrame
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.DevelopUniforms
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs every editor slider through the Kotlin reference of the develop engine (the one the GPU
 * is checked against) on the test chart, and checks the self-test's expectation for it holds.
 * A slider that fails here would make the phone's self-test report a false failure, or the
 * slider is really broken.
 */
class SliderChecksCpuTest {
    private val w = 256
    private val h = 192
    private val chart = TestChart.render(w, h)
    private val analysis = DevelopAnalysis.of(chart, w, h)
    private val frame = DevelopFrame(1f, w.toFloat(), h.toFloat())

    private fun develop(s: DevelopSettings): IntArray {
        val out = IntArray(w * h)
        DevelopCpu.develop(chart, w, h, 0, 0, DevelopUniforms(s, frame), analysis, out)
        return out
    }

    fun judgeAll(): List<Pair<DevelopParam, Judgement>> = DevelopParam.entries.map { p ->
        val e = SliderChecks.expectation(p)
        val v = SliderChecks.values(p)
        var base = DevelopSettings()
        e.context.forEach { (k, value) -> base = base.with(k, value) }
        val src = develop(base)
        p to SliderChecks.judge(p.label, e, src, develop(base.with(p, v.low)), develop(base.with(p, v.mid)), develop(base.with(p, v.high)), w, h)
    }

    @Test
    fun noSliderFailsOnTheReferenceEngine() {
        val results = judgeAll()
        val report = results.joinToString("\n") { (p, j) -> "${p.name}: ${j.status} ${j.actual} ${j.problems}" }
        println(report)
        val failed = results.filter { it.second.status == CaseStatus.FAIL || it.second.status == CaseStatus.ERROR }
        assertTrue("Sliders that fail on the reference engine:\n" + failed.joinToString("\n") { "${it.first.name}: ${it.second.actual} ${it.second.problems}" }, failed.isEmpty())
    }
}
