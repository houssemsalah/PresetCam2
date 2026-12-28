package com.presetcam.domain.selftest

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FullTestRunnerTest {
    private class MemoryStore : RunStore {
        var info: RunInfo? = null
        var state: RunSnapshot? = null
        val results = mutableListOf<CaseResult>()
        override fun loadCurrent(): RunSnapshot? = state?.copy(results = results.associateBy { it.id }.values.toList())
        override fun begin(info: RunInfo) { this.info = info; results.clear() }
        override fun saveState(snap: RunSnapshot) { state = snap.copy(results = emptyList()) }
        override fun append(runId: String, result: CaseResult) { results += result }
        override fun saveImage(runId: String, picture: Picture): String = "images/${picture.name}.png"
    }

    private val plan = FullTestPlan.cases.take(12)
    private fun info() = RunInfo("r1", "now", "1.0", "phone", "17", "1440x3120", FullTestPlan.VERSION, plan.size)

    private fun runner(store: RunStore, scope: CoroutineScope, gate: CompletableDeferred<Unit>? = null, ran: MutableList<String> = mutableListOf()) =
        FullTestRunner(plan, store, scope, { CaseExecutor { c, _ ->
            ran += c.id
            if (gate != null && c.id == plan[5].id) gate.await()
            CaseOutcome(Judgement(CaseStatus.PASS, null, "ok", emptyList(), emptyList(), mapOf("x" to 1.0)), images = listOf(Picture("p_${c.id}", IntArray(4), 2, 2)))
        } }, ::info)

    @Test
    fun runsEveryCaseAndSavesEachResult() = runBlocking {
        val store = MemoryStore()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val r = runner(store, scope)
        r.startNew()
        val end = withTimeout(5000) { r.snapshot.first { it?.phase == RunPhase.DONE } }!!
        assertEquals(plan.size, end.results.size)
        assertEquals(plan.size, store.results.size)
        assertEquals("images/p_${plan[0].id}.png", end.results.first().images.single())
    }

    @Test
    fun pauseKeepsResultsAndResumeRunsOnlyWhatIsLeft() = runBlocking {
        val store = MemoryStore()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val gate = CompletableDeferred<Unit>()
        val ran = mutableListOf<String>()
        val r = runner(store, scope, gate, ran)
        r.startNew()
        withTimeout(5000) { r.snapshot.first { it?.current == plan[5].id } }
        r.pause()
        val paused = r.snapshot.value!!
        assertEquals(RunPhase.PAUSED, paused.phase)
        assertEquals(5, paused.results.size)
        assertTrue(r.canResume())
        // The app restarts: a new runner reads the store.
        val again = mutableListOf<String>()
        val r2 = runner(store, scope, null, again)
        r2.restore()
        assertEquals(5, r2.snapshot.value!!.results.size)
        r2.resume()
        val end = withTimeout(5000) { r2.snapshot.first { it?.phase == RunPhase.DONE } }!!
        assertEquals(plan.size, end.results.size)
        assertEquals(plan.drop(5).map { it.id }, again)
    }

    @Test
    fun aRunLeftRunningComesBackPaused() {
        val store = MemoryStore()
        store.state = RunSnapshot(info(), RunPhase.RUNNING, emptyList(), current = plan[2].id)
        store.results += CaseResult(plan[0].id, CaseStatus.PASS, "ok")
        val r = runner(store, CoroutineScope(Dispatchers.Default))
        r.restore()
        assertEquals(RunPhase.PAUSED, r.snapshot.value!!.phase)
        assertTrue(r.canResume())
    }

    @Test
    fun anOldPlanCannotBeResumed() {
        val store = MemoryStore()
        store.state = RunSnapshot(info().copy(planVersion = 0), RunPhase.PAUSED, emptyList())
        val r = runner(store, CoroutineScope(Dispatchers.Default))
        r.restore()
        assertFalse(r.canResume())
    }

    @Test
    fun aCrashingCaseIsAnErrorAndTheRunGoesOn() = runBlocking {
        val store = MemoryStore()
        val r = FullTestRunner(plan, store, CoroutineScope(SupervisorJob() + Dispatchers.Default), { CaseExecutor { c, _ ->
            if (c.id == plan[1].id) error("boom")
            if (c.id == plan[2].id) delay(10_000)
            CaseOutcome(Judgement(CaseStatus.PASS, null, "ok", emptyList(), emptyList(), emptyMap()))
        } }, ::info, timeoutFor = { 200L })
        r.startNew()
        val end = withTimeout(5000) { r.snapshot.first { it?.phase == RunPhase.DONE } }!!
        val byId = end.results.associateBy { it.id }
        assertEquals(CaseStatus.ERROR, byId.getValue(plan[1].id).status)
        assertEquals(CaseStatus.ERROR, byId.getValue(plan[2].id).status)
        assertEquals(plan.size, end.results.size)
    }

    @Test
    fun retestRunsOnlyTheCasesWithProblems() = runBlocking {
        val store = MemoryStore()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val ran = mutableListOf<String>()
        var failFirst = true
        val r = FullTestRunner(plan, store, scope, { CaseExecutor { c, _ ->
            ran += c.id
            val bad = c.id == plan[3].id && failFirst
            CaseOutcome(Judgement(if (bad) CaseStatus.FAIL else CaseStatus.PASS, null, "x", emptyList(), emptyList(), emptyMap()))
        } }, ::info)
        r.startNew()
        withTimeout(5000) { r.snapshot.first { it?.phase == RunPhase.DONE } }
        assertEquals(setOf(plan[3].id), r.retestIds())
        failFirst = false
        ran.clear()
        r.retestProblems()
        withTimeout(5000) { r.snapshot.first { it?.phase == RunPhase.DONE && it.results.size == plan.size && !r.running } }
        assertEquals(listOf(plan[3].id), ran)
        assertTrue(r.retestIds().isEmpty())
    }

    @Test
    fun theRunIsRunningWhenItsFirstCaseStartsOnTheCallersThread() = runBlocking {
        // The app's scope runs on the main thread immediately: the first case starts inside
        // startNew(). The app follows the run to each case's screen only while it is running.
        val store = MemoryStore()
        val seen = mutableListOf<Boolean>()
        lateinit var r: FullTestRunner
        r = FullTestRunner(plan, store, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), { CaseExecutor { _, _ ->
            seen += r.running
            CaseOutcome(Judgement(CaseStatus.PASS, null, "ok", emptyList(), emptyList(), emptyMap()))
        } }, ::info)
        r.startNew()
        withTimeout(5000) { r.snapshot.first { it?.phase == RunPhase.DONE } }
        assertEquals(plan.size, seen.size)
        assertTrue("running while the first case ran", seen.all { it })
    }

    @Test
    fun aCameraThatNeverAnswersIsLeftForLaterAndTheOtherAreasStillRun() = runBlocking {
        val cams = FullTestPlan.cases.filter { it.area == TestArea.CAMERA }.take(8)
        val others = FullTestPlan.cases.filter { !it.area.needsCamera }.take(6)
        val mixed = cams + others
        val store = MemoryStore()
        val ran = mutableListOf<String>()
        val r = FullTestRunner(mixed, store, CoroutineScope(SupervisorJob() + Dispatchers.Default), { CaseExecutor { c, _ ->
            ran += c.id
            if (c.area.needsCamera) CaseOutcome(Judgement(CaseStatus.FAIL, Severity.P0, "no photo", listOf("The camera did not switch"), emptyList(), mapOf(CameraCases.UNREACHABLE to 1.0)))
            else CaseOutcome(Judgement(CaseStatus.PASS, null, "ok", emptyList(), emptyList(), emptyMap()))
        } }, { RunInfo("r1", "now", "1.0", "phone", "17", "1440x3120", FullTestPlan.VERSION, mixed.size) })
        r.startNew()
        val end = withTimeout(5000) { r.snapshot.first { it?.phase == RunPhase.DONE } }!!
        assertEquals(mixed.size, end.results.size)
        assertEquals(cams.take(FullTestRunner.CAMERA_GIVE_UP).map { it.id } + others.map { it.id }, ran)
        val left = end.results.filter { FullTestRunner.CAMERA_LEFT in it.remarks }
        assertEquals(cams.drop(FullTestRunner.CAMERA_GIVE_UP).map { it.id }.toSet(), left.map { it.id }.toSet())
        assertTrue(left.all { it.status == CaseStatus.SKIP })
        assertTrue(r.retestIds().containsAll(cams.map { it.id }))
    }

    @Test
    fun leavingTheAppPausesAndComingBackRedoesTheCaseThatWasCutOff() = runBlocking {
        val store = MemoryStore()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val gate = CompletableDeferred<Unit>()
        val ran = mutableListOf<String>()
        val r = runner(store, scope, gate, ran)
        r.startNew()
        withTimeout(5000) { r.snapshot.first { it?.current == plan[5].id } }
        r.pauseForAway()
        assertTrue(r.pausedForAway())
        gate.complete(Unit)
        r.resumeAfterAway()
        val end = withTimeout(5000) { r.snapshot.first { it?.phase == RunPhase.DONE } }!!
        assertEquals(plan.size, end.results.size)
        assertEquals(2, ran.count { it == plan[5].id })
        // A run the person paused does not carry on by itself.
        val r2 = runner(MemoryStore(), scope, CompletableDeferred(), mutableListOf())
        r2.startNew()
        withTimeout(5000) { r2.snapshot.first { it?.current == plan[5].id } }
        r2.pause()
        assertFalse(r2.pausedForAway())
        r2.resumeAfterAway()
        assertFalse(r2.running)
    }

    @Test
    fun aRunCutOffByTheAppClosingCarriesOnByItself() {
        val store = MemoryStore()
        store.state = RunSnapshot(info(), RunPhase.RUNNING, emptyList(), current = plan[2].id)
        val r = runner(store, CoroutineScope(Dispatchers.Default))
        r.restore()
        assertTrue(r.pausedForAway())
    }

    /** Dec 25 run: Retouch ran out of memory, logged it, returned the photo and the case passed. */
    @Test
    fun anErrorTheAppLoggedAndCarriedOnFromFailsTheCase() = runBlocking {
        val store = MemoryStore()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val watch = object : CaseWatch {
            override fun begin(case: TestCase) = Unit
            override fun end(case: TestCase): WatchReport = if (case.id == plan[2].id) {
                WatchReport(emptyMap(), emptyList(), errors = listOf("[PhotoEditor] SKIN_SMOOTH out of memory"))
            } else if (case.id == plan[3].id) {
                WatchReport(emptyMap(), emptyList(), crashes = 1)
            } else WatchReport(emptyMap(), emptyList())
        }
        val r = FullTestRunner(plan, store, scope, { CaseExecutor { _, _ ->
            CaseOutcome(Judgement(CaseStatus.PASS, null, "ok", emptyList(), emptyList(), emptyMap()))
        } }, ::info, watch = watch)
        r.startNew()
        val end = withTimeout(5000) { r.snapshot.first { it?.phase == RunPhase.DONE } }!!
        val byId = end.results.associateBy { it.id }
        assertEquals(CaseStatus.FAIL, byId.getValue(plan[2].id).status)
        assertTrue(byId.getValue(plan[2].id).problems.single().contains("out of memory"))
        assertEquals(CaseStatus.FAIL, byId.getValue(plan[3].id).status)
        assertEquals(CaseStatus.PASS, byId.getValue(plan[4].id).status)
    }

    @Test
    fun robustnessCasesMayLogErrorsButNotCrash() {
        val robust = FullTestPlan.cases.first { it.exec == CaseExec.ROBUST_DAMAGED }
        val ok = CaseResult(robust.id, CaseStatus.PASS, "ok")
        assertEquals(CaseStatus.PASS, FullTestRunner.strict(robust, ok, WatchReport(emptyMap(), emptyList(), errors = listOf("damaged file"))).status)
        assertEquals(CaseStatus.FAIL, FullTestRunner.strict(robust, ok, WatchReport(emptyMap(), emptyList(), crashes = 1)).status)
    }
}
