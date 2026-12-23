package com.presetcam.domain.capture

/**
 * R-051: while photos finish behind the shutter (a Night merge, a look), the app holds a short
 * foreground service so Android doesn't end the process if the user leaves the app. This decides
 * when the hold starts, updates and stops from the number of photos still finishing.
 */
object FinishingHold {
    enum class Action { START, UPDATE, STOP, NONE }

    fun next(holding: Boolean, pending: Int): Action = when {
        pending > 0 && !holding -> Action.START
        pending > 0 -> Action.UPDATE
        holding -> Action.STOP
        else -> Action.NONE
    }

    fun text(pending: Int): String = if (pending == 1) "Finishing 1 photo" else "Finishing $pending photos"
}
