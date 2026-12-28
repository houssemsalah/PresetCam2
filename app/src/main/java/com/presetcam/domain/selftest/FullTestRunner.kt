package com.presetcam.domain.selftest

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Where a run's state and results are kept between cases (a folder on the phone, memory in tests). */
interface RunStore {
    fun loadCurrent(): RunSnapshot?
    fun begin(info: RunInfo)
    fun saveState(snap: RunSnapshot)
    fun append(runId: String, result: CaseResult)
    /** Saves [picture] for the report; its path relative to the run folder, or null. */
    fun saveImage(runId: String, picture: Picture): String?
}

/** What a case can see of the run: the results so far (usability rules read them) and the run id. */
class RunContext(val runId: String, val results: Map<String, CaseResult>)

/** Runs one kind of case. */
fun interface CaseExecutor {
    suspend fun run(case: TestCase, context: RunContext): CaseOutcome
}

/**
 * The full self-test's runner. It works through [plan] in order, saves each result the moment the
 * case ends, and can be paused, stopped and resumed at any time, also after the app was closed:
 * it starts again at the first case that has no result. A case that was running when it was paused
 * is run again from its start.
 */
/** Watches the app while one case runs: memory, frames and what the app logged. */
interface CaseWatch {
    fun begin(case: TestCase)
    fun end(case: TestCase): WatchReport
}

/**
 * What the app showed while one case ran. [errors] are the error lines it logged, [crashes] how
 * many crashes it recorded: either fails the case, because a caught error that let the case pass
 * (a tool that ran out of memory and quietly gave back the photo unchanged) hid real faults.
 */
data class WatchReport(
    val metrics: Map<String, Double>,
    val remarks: List<String>,
    val errors: List<String> = emptyList(),
    val crashes: Int = 0,
    /** Errors that most likely belong to [carriedFrom], the case before (see [ErrorBlame]). */
    val carried: List<String> = emptyList(),
    val carriedFrom: String? = null,
)

class FullTestRunner(
    private val plan: List<TestCase>,
    private val store: RunStore,
    private val scope: CoroutineScope,
    private val executor: (CaseExec) -> CaseExecutor?,
    private val newInfo: () -> RunInfo,
    private val clock: () -> Long = System::currentTimeMillis,
    private val timeoutFor: (TestCase) -> Long = ::defaultTimeout,
    private val watch: CaseWatch? = null,
) {
    private val _snapshot = MutableStateFlow<RunSnapshot?>(null)
    val snapshot: StateFlow<RunSnapshot?> = _snapshot.asStateFlow()

    /** The screen the running case needs; the app shows it. */
    private val _screen = MutableStateFlow(FullTestPlan.Screen.SELFTEST)
    val screen: StateFlow<FullTestPlan.Screen> = _screen.asStateFlow()

    private var job: Job? = null
    private val lock = Mutex()
    private var activeSince = 0L

    val running: Boolean get() = job?.isActive == true

    /** Reads the last run. One left running (the app was closed) is shown as paused. */
    fun restore() {
        val saved = runCatching { store.loadCurrent() }.getOrNull() ?: return
        if (saved.info.planVersion != FullTestPlan.VERSION) {
            _snapshot.value = saved.copy(phase = if (saved.phase == RunPhase.RUNNING) RunPhase.STOPPED else saved.phase, note = OLD_PLAN, current = null)
            return
        }
        val ids = plan.mapTo(HashSet()) { it.id }
        val kept = saved.copy(results = saved.results.filter { it.id in ids })
        _snapshot.value = if (kept.phase == RunPhase.RUNNING) {
            kept.copy(phase = RunPhase.PAUSED, current = null, note = AWAY).also { safeSave(it) }
        } else {
            kept
        }
    }

    /** True when the saved run can be carried on. */
    fun canResume(): Boolean {
        val s = _snapshot.value ?: return false
        return !running && s.note != OLD_PLAN && s.info.planVersion == FullTestPlan.VERSION &&
            (s.phase == RunPhase.PAUSED || s.phase == RunPhase.STOPPED) && left(s).isNotEmpty()
    }

    /**
     * Starts a new run from the first case; [only] limits it to some areas, and [quick] to a few
     * cases of each kind in each area (see [FullTestPlan.quick]).
     */
    fun startNew(only: Set<TestArea>? = null, quick: Boolean = false) {
        if (running) return
        val info = newInfo()
        val keep = if (quick) FullTestPlan.quick(plan) else null
        val areas = only ?: TestArea.entries.filter { !it.optional }.toSet()
        val skipped = plan.filter { it.area !in areas || (keep != null && it.id !in keep) }.map {
            val why = when {
                it.area !in areas && it.area.optional -> "An optional run: choose it on its own to run it"
                it.area !in areas -> "Left out when the run was started"
                else -> "Left out of the quick run; a full run tests it"
            }
            CaseResult(it.id, CaseStatus.SKIP, "Not part of this run", remarks = listOf(why), startedAt = clock())
        }
        store.begin(info)
        skipped.forEach { store.append(info.runId, it) }
        launch(RunSnapshot(info, RunPhase.RUNNING, skipped))
    }

    fun resume() {
        if (!canResume()) return
        val s = requireNotNull(_snapshot.value)
        launch(s.copy(phase = RunPhase.RUNNING, note = null))
    }

    /** Pauses now. The case that was running is run again on Resume. */
    fun pause() = halt(RunPhase.PAUSED)

    /**
     * Pauses because the app left the screen (home, another app, the phone locked). The app
     * calls [resumeAfterAway] when it is back, and the case that was cut off runs again.
     */
    fun pauseForAway() = halt(RunPhase.PAUSED, AWAY)

    /** True when the saved run stopped only because the app went away, so it carries on by itself. */
    fun pausedForAway(): Boolean = _snapshot.value?.let { it.phase == RunPhase.PAUSED && it.note == AWAY } == true

    /** Carries on a run that [pauseForAway] paused, or that was running when the app closed. */
    fun resumeAfterAway() {
        if (pausedForAway()) resume()
    }

    /** Stops now. Resume can still carry on later; Start new begins again. */
    fun stop() = halt(RunPhase.STOPPED)

    /** Runs a single case again, keeping the rest of the run. */
    fun rerun(id: String) {
        if (running) return
        val s = _snapshot.value ?: return
        if (plan.none { it.id == id }) return
        val without = s.copy(results = s.results.filter { it.id != id })
        launch(without.copy(phase = RunPhase.RUNNING, note = null), onlyIds = setOf(id), previous = s.phase)
    }

    /** The cases that failed, warned or errored, and the [slow] slowest, from the run as it is. */
    fun retestIds(slow: Int = 10): Set<String> {
        val s = _snapshot.value ?: return emptySet()
        val latest = FullTestReport.latest(s).values
        // Slow means over a second and over twice the usual time of a case.
        val ran = latest.filter { it.status != CaseStatus.SKIP }.map { it.durationMs }.sorted()
        val usual = ran.getOrNull(ran.size / 2) ?: 0L
        val slowOnes = FullTestReport.slowest(s, slow).filter { it.status != CaseStatus.SKIP && it.durationMs >= 1_000L && it.durationMs > usual * 2 }
        val leftForLater = latest.filter { it.status == CaseStatus.SKIP && CAMERA_LEFT in it.remarks }
        return (latest.filter { it.status.isProblem }.map { it.id } + leftForLater.map { it.id } + slowOnes.map { it.id }).toSet()
    }

    /** Runs again only the cases that had a problem or were among the slowest, keeping the rest. */
    fun retestProblems(slow: Int = 10) {
        if (running) return
        val s = _snapshot.value ?: return
        val ids = retestIds(slow)
        if (ids.isEmpty()) return
        launch(s.copy(results = s.results.filter { it.id !in ids }, phase = RunPhase.RUNNING, note = null), onlyIds = ids, previous = s.phase)
    }

    private fun halt(phase: RunPhase, note: String? = null) {
        val j = job ?: return
        if (!j.isActive) return
        val s = _snapshot.value ?: return
        j.cancel()
        val now = clock()
        val stopped = s.copy(phase = phase, current = null, activeMs = s.activeMs + (now - activeSince).coerceAtLeast(0), note = note)
        _snapshot.value = stopped
        _screen.value = FullTestPlan.Screen.SELFTEST
        safeSave(stopped)
    }

    private fun left(s: RunSnapshot): List<TestCase> {
        val done = s.results.mapTo(HashSet()) { it.id }
        return plan.filter { it.id !in done }
    }

    private fun launch(start: RunSnapshot, onlyIds: Set<String>? = null, previous: RunPhase? = null) {
        _snapshot.value = start
        safeSave(start)
        activeSince = clock()
        // Started lazily so [running] is true before the first case runs: on the main thread the
        // body would otherwise start inside launch(), before [job] is set, and the app would not
        // follow the run to the camera (the first run on a phone stayed on this screen).
        val j = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val queue = if (onlyIds != null) plan.filter { it.id in onlyIds } else left(start)
                var unreachable = 0
                for (case in queue) {
                    if (case.needsCamera && unreachable >= CAMERA_GIVE_UP) {
                        leaveForLater(case)
                        continue
                    }
                    val r = runOne(case)
                    if (case.needsCamera) {
                        unreachable = if ((r.metrics[CameraCases.UNREACHABLE] ?: 0.0) > 0.5) unreachable + 1 else 0
                    }
                }
                lock.withLock {
                    val s = requireNotNull(_snapshot.value)
                    val endPhase = when {
                        onlyIds != null -> if (left(s).isEmpty()) RunPhase.DONE else previous ?: RunPhase.DONE
                        left(s).isEmpty() -> RunPhase.DONE
                        else -> RunPhase.PAUSED
                    }
                    val end = s.copy(phase = endPhase, current = null, activeMs = s.activeMs + (clock() - activeSince).coerceAtLeast(0))
                    _snapshot.value = end
                    safeSave(end)
                }
                _screen.value = FullTestPlan.Screen.SELFTEST
            } catch (e: CancellationException) {
                throw e
            }
        }
        job = j
        j.start()
    }

    /** A camera case not run because the camera stopped answering; Retest problems runs it again. */
    private suspend fun leaveForLater(case: TestCase) {
        val result = CaseResult(
            case.id, CaseStatus.SKIP, "Not run: the camera did not answer the $CAMERA_GIVE_UP cases before it",
            remarks = listOf(CAMERA_LEFT), startedAt = clock(),
        )
        lock.withLock {
            val s = requireNotNull(_snapshot.value)
            runCatching { store.append(s.info.runId, result) }
            val next = s.copy(results = s.results.filter { it.id != case.id } + result, current = null)
            _snapshot.value = next
            safeSave(next)
        }
    }

    private suspend fun runOne(case: TestCase): CaseResult {
        val s0 = lock.withLock {
            val s = requireNotNull(_snapshot.value).copy(current = case.id)
            _snapshot.value = s
            safeSave(s)
            s
        }
        _screen.value = screenFor(case)
        runCatching { watch?.begin(case) }
        val started = clock()
        val context = RunContext(s0.info.runId, FullTestReport.latest(s0))
        val run = executor(case.exec)
        val outcome = if (run == null) {
            CaseOutcome.skip("Not run on this build", "This kind of case has no runner yet")
        } else {
            try {
                withTimeoutOrNull(timeoutFor(case)) { run.run(case, context) }
                    ?: CaseOutcome(Judgement(CaseStatus.ERROR, case.severity, "Did not finish within ${timeoutFor(case) / 1000} s", listOf("Timed out"), emptyList(), emptyMap()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                CaseOutcome.error(case.title, e)
            } catch (e: Exception) {
                CaseOutcome.error(case.title, e)
            }
        }
        val paths = outcome.savedImages + outcome.images.mapNotNull { runCatching { store.saveImage(s0.info.runId, it) }.getOrNull() }
        val seen = runCatching { watch?.end(case) }.getOrNull()
        val result = outcome.toResult(case, started, clock() - started, paths).let { r ->
            if (seen == null) r else strict(case, r.copy(metrics = r.metrics + seen.metrics.filterValues { it.isFinite() }, remarks = r.remarks + seen.remarks), seen)
        }
        lock.withLock {
            runCatching { store.append(s0.info.runId, result) }
            val s = requireNotNull(_snapshot.value)
            val next = s.copy(results = s.results.filter { it.id != case.id } + result, current = null)
            _snapshot.value = next
            safeSave(next)
        }
        return result
    }

    private fun safeSave(s: RunSnapshot) {
        runCatching { store.saveState(s) }
    }

    companion object {
        /**
         * A crash, or an error the app logged and carried on from, fails the case it happened in.
         * Robustness cases break things on purpose (damaged files, a full disk, the camera taken
         * away), so for them only a crash fails; the errors stay in the remarks.
         */
        fun strict(case: TestCase, result: CaseResult, seen: WatchReport): CaseResult {
            val expectsErrors = case.exec in ERRORS_EXPECTED
            val problems = buildList {
                if (seen.crashes > 0) add("The app crashed ${seen.crashes} time${if (seen.crashes == 1) "" else "s"} during this case")
                if (!expectsErrors && seen.errors.isNotEmpty()) {
                    add("The app logged ${seen.errors.size} error${if (seen.errors.size == 1) "" else "s"} during this case and carried on: ${seen.errors.first()}")
                }
            }
            val carried = if (seen.carried.isEmpty()) emptyList() else listOf(
                "The app logged ${seen.carried.size} error${if (seen.carried.size == 1) "" else "s"} as this case began, most likely from " +
                    "${seen.carriedFrom ?: "the case before"} still finishing: ${seen.carried.first()}",
            )
            val withCarried = if (carried.isEmpty()) result else result.copy(remarks = result.remarks + carried)
            if (problems.isEmpty() || result.status == CaseStatus.SKIP) return withCarried
            val failed = result.status == CaseStatus.PASS || result.status == CaseStatus.WARN
            return withCarried.copy(
                status = if (failed) CaseStatus.FAIL else result.status,
                severity = listOfNotNull(result.severity, Severity.P1).minBy { it.ordinal },
                problems = result.problems + problems,
            )
        }

        private val ERRORS_EXPECTED: Set<CaseExec> = setOf(CaseExec.ROBUST_SETTINGS, CaseExec.ROBUST_DAMAGED, CaseExec.ROBUST_INTERRUPT, CaseExec.ROBUST_STORAGE)

        /** Camera cases in a row that never reached the camera before the rest are left for later. */
        const val CAMERA_GIVE_UP: Int = 3
        const val CAMERA_LEFT: String = "Left for later because the camera stopped answering. Tap Retest problems to run it again."

        /** The note on a run paused because the app went away; it carries on when the app is back. */
        const val AWAY: String = "Paused while Lumora was not on screen. It carries on by itself when you come back."

        const val OLD_PLAN: String = "This run was made by an older version of the test, so it can't be resumed. Start a new run."

        fun screenFor(case: TestCase): FullTestPlan.Screen = if (case.exec == CaseExec.ROBUST_INTERRUPT) FullTestPlan.Screen.CAMERA else when (case.area) {
            TestArea.CAMERA, TestArea.PRESET_CAPTURE, TestArea.GUIDED, TestArea.STRESS -> FullTestPlan.Screen.CAMERA
            TestArea.UX -> case.params["screen"]?.let { name -> FullTestPlan.Screen.entries.firstOrNull { it.name == name } } ?: FullTestPlan.Screen.SELFTEST
            else -> FullTestPlan.Screen.SELFTEST
        }

        fun defaultTimeout(case: TestCase): Long = when (case.exec) {
            CaseExec.CAMERA_VIDEO -> 30_000L
            // RAW HDR, night and tripod merges take 30 to 60 s on a phone: long enough to time them, not cut them off.
            CaseExec.CAMERA_PHOTO, CaseExec.CAMERA_FRONT, CaseExec.PRESET_SHOT -> 100_000L
            CaseExec.CAMERA_SWITCH, CaseExec.ROBUST_INTERRUPT -> 90_000L
            CaseExec.ENGINE_LARGE, CaseExec.ENGINE_MEMORY, CaseExec.ENGINE_REPEAT -> 60_000L
            // The person has time to set up the scene.
            CaseExec.GUIDED_CHART, CaseExec.GUIDED_SCENE, CaseExec.GUIDED_COMPARE -> 15 * 60_000L
            CaseExec.STRESS_SHOTS, CaseExec.STRESS_SWITCH -> 25 * 60_000L
            else -> 30_000L
        }
    }
}
