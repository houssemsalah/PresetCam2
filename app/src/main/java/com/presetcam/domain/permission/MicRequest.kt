package com.presetcam.domain.permission

/**
 * What a tap on "Mic off" does (R-045). Android shows its request until the second no; after
 * that only the app's settings page can grant the microphone.
 */
object MicRequest {
    enum class Action { ASK, OPEN_SETTINGS }

    /** [askedBefore]: the app asked once already; [rationale]: Android's shouldShowRequestPermissionRationale. */
    fun onTap(askedBefore: Boolean, rationale: Boolean): Action =
        if (!askedBefore || rationale) Action.ASK else Action.OPEN_SETTINGS

    /** At launch the microphone is asked for once in the app's life, never again after a no. */
    fun askAtLaunch(granted: Boolean, askedBefore: Boolean): Boolean = !granted && !askedBefore
}
