package com.presetcam.domain.selftest

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The picture cases run end to end on the reference engine for every case of their kind. */
class ImageCasesTest {
    private val chart = Picture("chart", TestChart.render(192, 144), 192, 144)
    private val sample = Picture("sample", TestChart.render(160, 120).map { c -> c xor 0x00102030 }.toIntArray(), 160, 120)

    private fun cases(exec: CaseExec) = FullTestPlan.cases.filter { it.exec == exec }

    @Test
    fun everyLookAndPresetCaseRunsWithoutFailing() {
        val outcomes = cases(CaseExec.LOOK_RENDER).map { it to ImageCases.look(it, chart, listOf(sample)) } +
            cases(CaseExec.PRESET_RENDER).map { it to ImageCases.presetRender(it, chart, listOf(sample), protectSkin = true) }
        outcomes.forEach { (c, o) ->
            assertEquals(1, o.images.size)
            val r = o.toResult(c, 0, 1, listOf("x.png"))
            assertTrue("${c.id}: ${r.problems}", r.status != CaseStatus.FAIL && r.status != CaseStatus.ERROR)
        }
    }

    @Test
    fun everySliderAndComboCaseRunsOnTheReference() = runBlocking {
        cases(CaseExec.DEVELOP_PARAM).forEach { c ->
            val o = ImageCases.developParam(c, ReferenceDeveloper, chart)
            assertTrue("${c.id}: ${o.judgement.problems}", o.judgement.status != CaseStatus.ERROR)
            assertTrue(o.timingsMs.containsKey("render_high"))
        }
        cases(CaseExec.DEVELOP_COMBO).forEach { c ->
            val o = ImageCases.developCombo(c, ReferenceDeveloper, chart, listOf(sample))
            assertTrue("${c.id}: ${o.judgement.problems}", o.judgement.status != CaseStatus.FAIL && o.judgement.status != CaseStatus.ERROR)
        }
    }

    @Test
    fun builtInPresetsHaveNoConflicts() {
        cases(CaseExec.PRESET_CHECK).forEach { c ->
            val o = ImageCases.presetCheck(c, caps = null) { it.toString() }
            assertEquals("${c.id}: ${o.judgement.problems}", CaseStatus.PASS, o.judgement.status)
        }
    }

    @Test
    fun stripsKeepTheirHeight() {
        val s = Picture.strip("s", listOf(chart, sample), 60)
        assertEquals(60, s.h)
        assertEquals(80 + 4 + 80, s.w)
    }
}
