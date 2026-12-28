package com.presetcam.domain.selftest

/**
 * Decides which self-test case an error line belongs to. Errors arrive through one app-wide log,
 * and a case can leave work running when it ends (a photo still saving, a clip still finishing),
 * so its error can land after the next case has begun. Second review of 1.23.26 (S7): the strict
 * runner then failed the wrong case.
 *
 * An error logged between two cases, or within [settleMs] of the start of a case that follows one
 * that leaves work running ([end] with leavesWork), is carried: the next case reports it as a
 * remark naming the case before, and it fails no case. Every other error is the case's own.
 * Thread-safe: the log calls [error] from any thread.
 */
class ErrorBlame(private val settleMs: Long, private val maxLines: Int, private val now: () -> Long) {
    data class Blame(val own: List<String>, val carried: List<String>, val carriedFrom: String?)

    private var current: String? = null
    private var begunAt = 0L
    private var previous: String? = null
    private var previousLeavesWork = false
    private val own = mutableListOf<String>()
    private val carried = mutableListOf<String>()
    private val between = mutableListOf<String>()

    @Synchronized
    fun begin(caseId: String) {
        own.clear()
        carried.clear()
        carried += between
        between.clear()
        current = caseId
        begunAt = now()
    }

    @Synchronized
    fun error(line: String) {
        val target = when {
            current == null -> between
            previousLeavesWork && now() - begunAt < settleMs -> carried
            else -> own
        }
        if (target.size < maxLines) target += line
    }

    /** Ends the case; [leavesWork] when it can leave work running after it returns. */
    @Synchronized
    fun end(leavesWork: Boolean): Blame {
        val out = Blame(own.toList(), carried.toList(), previous.takeIf { carried.isNotEmpty() })
        previous = current
        previousLeavesWork = leavesWork
        current = null
        return out
    }

    companion object {
        /** Cases whose work can go on after they return: capture saves, clips, renders and exports. */
        val LEAVES_WORK: Set<CaseExec> = setOf(
            CaseExec.CAMERA_PHOTO, CaseExec.CAMERA_VIDEO, CaseExec.CAMERA_FRONT, CaseExec.CAMERA_SWITCH, CaseExec.CAMERA_PANORAMA,
            CaseExec.PRO_LIVE, CaseExec.PRESET_SHOT, CaseExec.STRESS_SHOTS, CaseExec.STRESS_SWITCH, CaseExec.ROBUST_INTERRUPT,
            CaseExec.TOOL_RENDER, CaseExec.EXPORT_FORMAT, CaseExec.ENGINE_LARGE, CaseExec.ENGINE_MEMORY,
        )
        const val SETTLE_MS: Long = 2_000L
    }
}
