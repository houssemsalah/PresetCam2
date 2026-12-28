package com.presetcam.domain.selftest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Second review of 1.23.26 (S7): an error from work an earlier case left running fails the wrong case. */
class ErrorBlameTest {
    private var clock = 0L
    private val blame = ErrorBlame(settleMs = 2_000, maxLines = 8) { clock }

    @Test
    fun anErrorFromAPhotoStillSavingIsNotBlamedOnTheNextCase() {
        blame.begin("CAM-MODE-01")
        blame.end(leavesWork = true)
        blame.error("save failed: between cases")
        clock = 100
        blame.begin("LOGIC-01")
        clock = 600
        blame.error("save failed: just after the start")
        clock = 2_500
        blame.error("its own error")
        val b = blame.end(leavesWork = false)
        assertEquals(listOf("its own error"), b.own)
        assertEquals(listOf("save failed: between cases", "save failed: just after the start"), b.carried)
        assertEquals("CAM-MODE-01", b.carriedFrom)
    }

    @Test
    fun afterACaseThatLeavesNothingRunningEveryErrorIsTheCasesOwn() {
        blame.begin("LOGIC-01")
        blame.end(leavesWork = false)
        clock = 10
        blame.begin("LOGIC-02")
        clock = 20
        blame.error("early but its own")
        val b = blame.end(leavesWork = false)
        assertEquals(listOf("early but its own"), b.own)
        assertTrue(b.carried.isEmpty())
    }

    @Test
    fun theStrictRunnerFailsOnlyOnTheCasesOwnErrors() {
        val case = FullTestPlan.cases.first { it.exec == CaseExec.LOGIC }
        val result = CaseResult(case.id, CaseStatus.PASS, "ok")
        val carriedOnly = FullTestRunner.strict(case, result, WatchReport(emptyMap(), emptyList(), carried = listOf("save failed"), carriedFrom = "CAM-MODE-01"))
        assertEquals(CaseStatus.PASS, carriedOnly.status)
        assertTrue(carriedOnly.remarks.any { "CAM-MODE-01" in it && "save failed" in it })
        val own = FullTestRunner.strict(case, result, WatchReport(emptyMap(), emptyList(), errors = listOf("its own")))
        assertEquals(CaseStatus.FAIL, own.status)
    }
}
