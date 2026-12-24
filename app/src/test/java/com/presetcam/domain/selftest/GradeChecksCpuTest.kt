package com.presetcam.domain.selftest

import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.GradeCpu
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every look and every preset's colour through the camera's own CPU grade on the test chart:
 * the self-test's checks must not call any of them broken, or the phone report would be wrong.
 */
class GradeChecksCpuTest {
    private val w = 256
    private val h = 192
    private val chart = TestChart.render(w, h)

    private fun grade(p: GradeParams): IntArray = chart.copyOf().also { GradeCpu.apply(it, w, h, 0, h, p, 7.31f) }

    @Test
    fun everyLookChangesTheChartWithoutBreakingIt() {
        val results = Look.entries.filter { it != Look.NONE }.map { look ->
            val p = GradeParams.combine(look, FilterSettings(intensity = 1f), protectSkin = false)
            look to GradeChecks.judge(look.label, chart, grade(p), w, h, mustChange = !p.isIdentity, chart = true, mono = GradeChecks.isMono(look))
        }
        results.forEach { (l, j) -> if (j.status != CaseStatus.PASS || j.remarks.isNotEmpty()) println("${l.name}: ${j.status} ${j.problems} ${j.remarks}") }
        val bad = results.filter { it.second.status == CaseStatus.FAIL }
        assertTrue(bad.joinToString("\n") { "${it.first.name}: ${it.second.problems}" }, bad.isEmpty())
    }

    @Test
    fun everyPresetColourIsJudged() {
        val results = DefaultPresets.ALL.map { preset ->
            val p = GradeParams.combine(preset.look, preset.filter, protectSkin = true)
            preset to GradeChecks.judge(preset.name, chart, grade(p), w, h, mustChange = false, chart = true, mono = GradeChecks.isMono(preset.look))
        }
        results.forEach { (p, j) -> if (j.status != CaseStatus.PASS) println("${p.id}: ${j.status} ${j.problems}") }
        val bad = results.filter { it.second.status == CaseStatus.FAIL }
        assertTrue(bad.joinToString("\n") { "${it.first.id}: ${it.second.problems}" }, bad.isEmpty())
    }
}
