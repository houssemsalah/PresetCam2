package com.presetcam.camera

/**
 * Which session configurations the camera refused to stream, telling a passing refusal from a real
 * one (R20). Both 5x refusals of the test round came right after a rebind, while the previous session
 * was still closing; the same 5x bind worked at other times. Remembering the first refusal for the
 * whole app run sent every later 5x photo to another lens.
 *
 * - A refusal is a strike; the configuration is retried until [giveUpAfter] strikes in a row, then
 *   it is given up (the caller picks a fallback).
 * - A configuration that streams clears its strikes, and given-up configurations of other keys
 *   expire (they may well work now), unless they were given up [permanentAfter] times: those are real
 *   (on the S25 Ultra, Ultra HDR with the main lens locked is always refused) and stay for the run.
 *
 * Not thread-safe: the engine calls it on the main thread.
 */
class BindRefusals<K>(private val giveUpAfter: Int = 2, private val permanentAfter: Int = 2) {
    enum class Verdict { RETRY, GIVE_UP }

    private val strikes = mutableMapOf<K, Int>()
    private val giveUps = mutableMapOf<K, Int>()
    private val failed = mutableSetOf<K>()

    /** True when [key] was given up and is not to be tried now. */
    fun isFailed(key: K?): Boolean = key != null && key in failed

    /** Records a refusal of [key]: retry it, or give it up. */
    fun refused(key: K): Verdict {
        val count = (strikes[key] ?: 0) + 1
        if (count < giveUpAfter) {
            strikes[key] = count
            return Verdict.RETRY
        }
        strikes.remove(key)
        failed += key
        giveUps[key] = (giveUps[key] ?: 0) + 1
        return Verdict.GIVE_UP
    }

    /** [key] streamed frames: its strikes go, and passing failures of other keys expire. */
    fun streamed(key: K) {
        strikes.remove(key)
        failed.removeAll { it != key && (giveUps[it] ?: 0) < permanentAfter }
    }

    /** True when [key] has been given up often enough to stay given up for the run. */
    fun isPermanent(key: K): Boolean = (giveUps[key] ?: 0) >= permanentAfter
}
