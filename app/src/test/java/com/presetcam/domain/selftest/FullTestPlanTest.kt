package com.presetcam.domain.selftest

import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.Look
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.edit.EditTool
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FullTestPlanTest {
    private val plan = FullTestPlan.build()

    @Test
    fun idsAreUniqueAndStable() {
        val ids = plan.map { it.id }
        assertEquals("Duplicate case ids: ${ids.groupBy { it }.filter { it.value.size > 1 }.keys}", ids.size, ids.toSet().size)
        assertEquals(plan.map { it.id }, FullTestPlan.build().map { it.id })
    }

    @Test
    fun everyPresetLookSliderAndToolHasCases() {
        assertEquals(52, DefaultPresets.ALL.size)
        assertEquals(DefaultPresets.ALL.size, plan.count { it.exec == CaseExec.PRESET_CHECK })
        assertEquals(DefaultPresets.ALL.size, plan.count { it.exec == CaseExec.PRESET_RENDER })
        assertEquals(DefaultPresets.ALL.size, plan.count { it.exec == CaseExec.PRESET_SHOT })
        assertEquals(Look.entries.size - 1, plan.count { it.exec == CaseExec.LOOK_RENDER })
        assertEquals(DevelopParam.entries.size, plan.count { it.exec == CaseExec.DEVELOP_PARAM })
        val toolsCovered = plan.filter { it.exec == CaseExec.TOOL_RENDER }.map { it.params.getValue("tool") }.toSet()
        assertEquals(EditTool.entries.map { it.name }.toSet(), toolsCovered)
        EditTool.entries.filter { it.modes.size > 1 }.forEach { tool ->
            assertEquals("${tool.name} should have a case per mode", tool.modes.size, plan.count { it.params["tool"] == tool.name })
        }
    }

    @Test
    fun casesRunInAreaOrderWithCameraFirstAndPresetShotsLast() {
        val order = plan.map { it.area.ordinal }
        assertEquals(order.sorted(), order)
        assertEquals(TestArea.CAMERA, plan.first().area)
        assertEquals(TestArea.PRESET_CAPTURE, plan.last().area)
    }

    @Test
    fun everyCaseIsFullyDescribed() {
        plan.forEach {
            assertTrue("${it.id} has no steps", it.steps.isNotEmpty())
            assertTrue("${it.id} has no expected result", it.expected.isNotBlank())
            assertTrue("${it.id} has no title", it.title.isNotBlank())
        }
        assertTrue("Plan has ${plan.size} cases", plan.size > 400)
    }

    @Test
    fun everyCaseKindIsUsed() {
        TestKind.entries.forEach { kind -> assertTrue("No ${kind.name} case", plan.any { it.kind == kind }) }
    }

    @Test
    fun usabilityRulesReadCasesThatExist() {
        val ids = plan.map { it.id }.toSet()
        listOf("UX-CAM-TAP", "UX-GAL-TAP", "UX-EDI-OPEN", "CAM-ZOOM-02", "CAM-MODE-02", "CAM-SWITCH-01", "ENG-05").forEach {
            assertTrue("$it is read by a usability rule but is not in the plan", it in ids)
        }
    }

    @Test
    fun snapshotRoundTripsAsJson() {
        val json = Json { ignoreUnknownKeys = true }
        val snap = RunSnapshot(
            info = RunInfo("r1", "2026-12-24 20:00", "1.22.0", "SM-S938B", "17", "1440x3120", FullTestPlan.VERSION, plan.size),
            phase = RunPhase.PAUSED,
            results = listOf(CaseResult("CAM-MODE-01", CaseStatus.PASS, "ok", metrics = mapOf("x" to 1.5), timingsMs = mapOf("t" to 3L))),
            current = null,
            activeMs = 1234,
        )
        val back = json.decodeFromString(RunSnapshot.serializer(), json.encodeToString(RunSnapshot.serializer(), snap))
        assertEquals(snap, back)
    }

    @Test
    fun quickRunSaysSoAtTheTop() {
        val info = RunInfo("r1", "now", "1.23.24", "Phone", "17", "1440x3120", 1, plan.size)
        val tested = CaseResult(plan[0].id, CaseStatus.PASS, "ok")
        val skipped = plan.drop(1).map { CaseResult(it.id, CaseStatus.SKIP, "Not part of this run", remarks = listOf("Left out of the quick run; a full run tests it")) }
        val quick = RunSnapshot(info, RunPhase.DONE, listOf(tested) + skipped)
        val md = FullTestReport.markdown(plan, quick)
        assertTrue(md.contains("**Kind of run:** Quick run: 1 cases tested, ${plan.size - 1} left out"))
        assertTrue(FullTestReport.html(plan, quick).contains("Quick run: 1 cases tested"))
        val full = RunSnapshot(info, RunPhase.DONE, plan.map { CaseResult(it.id, CaseStatus.PASS, "ok") })
        assertEquals(null, FullTestReport.runScope(full))
        assertFalse(FullTestReport.markdown(plan, full).contains("Kind of run"))
    }

    @Test
    fun reportListsEveryCaseAndEscapesHtml() {
        val snap = RunSnapshot(
            info = RunInfo("r1", "now", "1.22.0", "Phone", "17", "1440x3120", 1, plan.size),
            phase = RunPhase.RUNNING,
            results = listOf(CaseResult(plan[0].id, CaseStatus.FAIL, "a <b> & c", problems = listOf("p1"))),
            current = plan[1].id,
        )
        val md = FullTestReport.markdown(plan, snap)
        val html = FullTestReport.html(plan, snap)
        val csv = FullTestReport.csv(plan, snap)
        plan.forEach { assertTrue("${it.id} missing from the report", md.contains(it.id)) }
        assertTrue(md.contains("Running"))
        assertTrue(html.contains("a &lt;b&gt; &amp; c"))
        assertFalse(html.contains("a <b> & c"))
        assertEquals(plan.size + 1, csv.trim().lines().size)
        assertEquals(RunCounts(plan.size, 0, 0, 1, 0, 0), FullTestReport.counts(plan, snap))
    }

    @Test
    fun quickRunCoversEveryAreaAndKindInAFewCases() {
        val quick = FullTestPlan.quick(plan)
        assertTrue("quick is a small part of the plan (${quick.size})", quick.size in 30..plan.size / 3)
        val groups = plan.map { it.area to it.kind }.toSet()
        val covered = plan.filter { it.id in quick }.map { it.area to it.kind }.toSet()
        assertEquals(groups, covered)
    }

    @Test
    fun changesSinceTheLastRunAreMarkedBetterOrWorse() {
        val info = RunInfo("r2", "now", "1", "p", "17", "s", FullTestPlan.VERSION, 3)
        val snap = RunSnapshot(info, RunPhase.DONE, listOf(
            CaseResult("A", CaseStatus.PASS, "ok", durationMs = 100),
            CaseResult("B", CaseStatus.FAIL, "bad", durationMs = 100),
            CaseResult("C", CaseStatus.PASS, "ok", durationMs = 5_000),
        ))
        val before = listOf(
            CaseResult("A", CaseStatus.FAIL, "bad", durationMs = 100),
            CaseResult("B", CaseStatus.PASS, "ok", durationMs = 100),
            CaseResult("C", CaseStatus.PASS, "ok", durationMs = 1_000),
        ).associateBy { it.id }
        val ch = FullTestReport.changes(snap, before).associateBy { it.id }
        assertTrue(ch.getValue("A").better)
        assertFalse(ch.getValue("B").better)
        assertFalse(ch.getValue("C").better)
        val md = FullTestReport.markdown(listOf(), snap, FullTestReport.Extras(previousRun = "r1", previous = before))
        assertTrue(md.contains("Since the last run (r1)"))
    }

    @Test
    fun scoreCardGivesTenForAllPassAndLessForFailures() {
        val info = RunInfo("r", "now", "1", "p", "17", "s", FullTestPlan.VERSION, plan.size)
        val all = RunSnapshot(info, RunPhase.DONE, plan.map { CaseResult(it.id, CaseStatus.PASS, "ok") })
        assertTrue(FullTestReport.scoreCard(plan, all).all { it.second == 10.0 })
        val oneBad = RunSnapshot(info, RunPhase.DONE, plan.mapIndexed { i, tc -> CaseResult(tc.id, if (i == 0) CaseStatus.FAIL else CaseStatus.PASS, "x") })
        assertTrue(FullTestReport.scoreCard(plan, oneBad).any { it.second < 10.0 })
    }
}
