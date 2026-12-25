package com.presetcam.domain.selftest

import kotlinx.serialization.Serializable

/**
 * The full self-test (Settings > Diagnostics > Full self-test): every camera mode and zoom, every
 * preset, look, editor slider and tool, saving, and usability checks of every screen, run one
 * case after another. Each case has an id, steps, what is expected, and after it runs what really
 * happened, with timings, measurements, problems, remarks and pictures.
 *
 * The run can be paused, stopped and resumed at any time, also after the app was closed: every
 * finished case is written to disk as soon as it ends, and the run carries on at the first case
 * with no result.
 */

/** What part of the app a case tests, in the order the run goes through them. */
@Serializable
enum class TestArea(val label: String, val needsCamera: Boolean = false, val optional: Boolean = false) {
    CAMERA("Camera modes and zoom", needsCamera = true),
    PRESET("Presets"),
    LOOK("Looks"),
    DEVELOP("Editor sliders"),
    TOOL("Editor tools"),
    PORTRAIT("Portrait tools"),
    AI("AI tools"),
    EXPORT("Saving and export"),
    ENGINE("Engine and speed"),
    UX("User experience"),
    USABILITY("Usability"),
    ROBUST("Restarts, interrupts and storage"),
    PRESET_CAPTURE("Each preset on the camera", needsCamera = true),
    GUIDED("Scenes you aim at (optional)", needsCamera = true, optional = true),
    STRESS("Stress run (optional)", needsCamera = true, optional = true),
}

/** The kind of test, as a test plan names them. */
@Serializable
enum class TestKind(val label: String) {
    FUNCTION("Functional"),
    QUALITY("Image quality"),
    PERFORMANCE("Performance"),
    UX("User experience"),
    USABILITY("Usability"),
}

/** How bad a failure of the case is. */
@Serializable
enum class Severity(val label: String) {
    P0("P0 blocker"),
    P1("P1 major"),
    P2("P2 minor"),
    P3("P3 cosmetic"),
}

@Serializable
enum class CaseStatus(val label: String) {
    PASS("Pass"),
    WARN("Warning"),
    FAIL("Fail"),
    SKIP("Skipped"),
    ERROR("Error"),
    ;

    /** A result someone should look at. */
    val isProblem: Boolean get() = this == FAIL || this == ERROR || this == WARN
}

/** What runs a case. Each value has one executor in the app. */
@Serializable
enum class CaseExec {
    CAMERA_PHOTO,
    CAMERA_VIDEO,
    CAMERA_FRONT,
    CAMERA_SWITCH,
    CAMERA_PANORAMA,
    /** A Pro dial turned on the live camera, timed until the viewfinder's frames run at it. */
    PRO_LIVE,
    PRESET_CHECK,
    PRESET_RENDER,
    PRESET_SHOT,
    LOOK_RENDER,
    DEVELOP_PARAM,
    DEVELOP_COMBO,
    TOOL_RENDER,
    EXPORT_FORMAT,
    ENGINE_GPU,
    ENGINE_LARGE,
    ENGINE_REPEAT,
    ENGINE_MEMORY,
    UX_SCREEN,
    USABILITY_RULE,
    GUIDED_CHART,
    GUIDED_SCENE,
    GUIDED_COMPARE,
    STRESS_SHOTS,
    STRESS_SWITCH,
    ROBUST_SETTINGS,
    ROBUST_DAMAGED,
    ROBUST_INTERRUPT,
    ROBUST_STORAGE,
    /** App rules checked on numbers alone (orientation, motion photos, search, Original); see LogicCases. */
    LOGIC,
    /** The camera's scene labeller run on photos with a known scene and on ordinary scenes; see SmartCases. */
    SCENE,
}

/** One test case of the plan. [params] tells the executor what to do; [config] is what the report shows. */
@Serializable
data class TestCase(
    val id: String,
    val area: TestArea,
    val kind: TestKind,
    val title: String,
    val steps: List<String>,
    val expected: String,
    val exec: CaseExec,
    /** How bad it is when this case fails. */
    val severity: Severity = Severity.P2,
    val config: Map<String, String> = emptyMap(),
    val params: Map<String, String> = emptyMap(),
)

/** What one case did. Times are milliseconds. */
@Serializable
data class CaseResult(
    val id: String,
    val status: CaseStatus,
    /** What really happened, in one or two sentences. */
    val actual: String,
    /** Set when the case found a problem: how bad it is. */
    val severity: Severity? = null,
    val metrics: Map<String, Double> = emptyMap(),
    val timingsMs: Map<String, Long> = emptyMap(),
    val problems: List<String> = emptyList(),
    val remarks: List<String> = emptyList(),
    /** Pictures, relative to the run folder. */
    val images: List<String> = emptyList(),
    val startedAt: Long = 0L,
    val durationMs: Long = 0L,
)

/** Where the run is. */
@Serializable
enum class RunPhase(val label: String) {
    IDLE("Not started"),
    RUNNING("Running"),
    PAUSED("Paused"),
    STOPPED("Stopped"),
    DONE("Finished"),
}

/** The facts about a run that stay the same while it runs. */
@Serializable
data class RunInfo(
    val runId: String,
    val startedAt: String,
    val appVersion: String,
    val device: String,
    val android: String,
    val screen: String,
    val planVersion: Int,
    val caseCount: Int,
    /** Battery level, charging and temperature when the run started. */
    val phoneAtStart: String = "",
    /** Set when the run is on the debuggable build, whose speed results are several times too slow. */
    val buildNote: String = "",
)

/** The run as it is saved after every case. [results] holds every case that ended. */
@Serializable
data class RunSnapshot(
    val info: RunInfo,
    val phase: RunPhase,
    val results: List<CaseResult>,
    /** The case running now, if any. */
    val current: String? = null,
    /** Time spent running, pauses left out. */
    val activeMs: Long = 0L,
    val note: String? = null,
)

/** Counts of a run's results, for the screen and the report. */
data class RunCounts(val total: Int, val pass: Int, val warn: Int, val fail: Int, val skip: Int, val error: Int) {
    val done: Int get() = pass + warn + fail + skip + error
    val left: Int get() = (total - done).coerceAtLeast(0)

    companion object {
        fun of(total: Int, results: Collection<CaseResult>): RunCounts = RunCounts(
            total = total,
            pass = results.count { it.status == CaseStatus.PASS },
            warn = results.count { it.status == CaseStatus.WARN },
            fail = results.count { it.status == CaseStatus.FAIL },
            skip = results.count { it.status == CaseStatus.SKIP },
            error = results.count { it.status == CaseStatus.ERROR },
        )
    }
}

/** Whether this case needs the camera on screen: its area does, or it takes the camera away (interrupts). */
val TestCase.needsCamera: Boolean get() = area.needsCamera || exec == CaseExec.ROBUST_INTERRUPT
