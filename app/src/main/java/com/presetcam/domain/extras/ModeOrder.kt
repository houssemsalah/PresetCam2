package com.presetcam.domain.extras

import com.presetcam.domain.ShootingMode

/** The user's order of the mode strip and the modes they took off it. */
object ModeOrder {

    /** Photo and Video always stay on the strip. */
    val FIXED: Set<String> = setOf(ShootingMode.PHOTO.name, ShootingMode.VIDEO.name)

    /**
     * Out of the box the strip reads PORTRAIT · PHOTO · VIDEO · RAW HDR · MORE: the stock camera's
     * strip plus PresetCam's own RAW mode. The other modes wait in MORE until the user adds them.
     */
    val IN_MORE: Set<String> = listOf(
        ShootingMode.NIGHT, ShootingMode.BEAUTY, ShootingMode.AUTO, ShootingMode.PRO, ShootingMode.PRO_VIDEO, ShootingMode.PANORAMA,
        ShootingMode.SLOW_MOTION,
    ).map { it.name }.toSet()

    /** The modes behind MORE: [available] ones off the strip, in the user's order. */
    fun more(available: List<ShootingMode>, extras: CameraExtras): List<ShootingMode> =
        full(extras).filter { it in available && it.name in extras.hiddenModes && it.name !in FIXED }

    /**
     * [available] in the user's order, without hidden modes. Modes the user never placed keep
     * their built-in order after the placed ones. [current] is kept even when hidden, so the
     * strip always shows where the camera is.
     */
    fun apply(available: List<ShootingMode>, extras: CameraExtras, current: ShootingMode? = null): List<ShootingMode> {
        val rank = extras.modeOrder.withIndex().associate { (index, name) -> name to index }
        return available
            .filter { it.name !in extras.hiddenModes || it.name in FIXED || it == current }
            .sortedWith(compareBy<ShootingMode> { rank[it.name] ?: (rank.size + it.ordinal) })
    }

    /** Every mode in the user's order, hidden ones included: the list the settings screen edits. */
    fun full(extras: CameraExtras): List<ShootingMode> {
        val rank = extras.modeOrder.withIndex().associate { (index, name) -> name to index }
        return ShootingMode.entries.sortedWith(compareBy<ShootingMode> { rank[it.name] ?: (rank.size + it.ordinal) })
    }

    /** Moves [mode] one place up (delta -1) or down (+1) in the full order. */
    fun move(extras: CameraExtras, mode: ShootingMode, delta: Int): CameraExtras {
        val order = full(extras).toMutableList()
        val from = order.indexOf(mode)
        val to = (from + delta).coerceIn(0, order.lastIndex)
        if (from < 0 || from == to) return extras
        order.removeAt(from)
        order.add(to, mode)
        return extras.copy(modeOrder = order.map { it.name })
    }

    /** Shows or hides [mode]; Photo and Video can't be hidden. */
    fun toggle(extras: CameraExtras, mode: ShootingMode): CameraExtras = when {
        mode.name in FIXED -> extras
        mode.name in extras.hiddenModes -> extras.copy(hiddenModes = extras.hiddenModes - mode.name)
        else -> extras.copy(hiddenModes = extras.hiddenModes + mode.name)
    }

    fun reset(extras: CameraExtras): CameraExtras = extras.copy(modeOrder = emptyList(), hiddenModes = IN_MORE)
}
