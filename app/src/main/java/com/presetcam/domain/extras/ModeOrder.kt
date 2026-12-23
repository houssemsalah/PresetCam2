package com.presetcam.domain.extras

import com.presetcam.domain.ShootingMode

/** The user's order of the mode strip and the modes they took off it. */
object ModeOrder {

    /** Photo and Video always stay on the strip. */
    val FIXED: Set<String> = setOf(ShootingMode.PHOTO.name, ShootingMode.VIDEO.name)

    /**
     * Out of the box the strip reads Video, Photo, Portrait, Pro, all in sight at once and always in
     * the same place; the other modes wait behind the dots until the user adds them.
     */
    private val BUILT_IN: List<ShootingMode> = listOf(ShootingMode.VIDEO, ShootingMode.PHOTO, ShootingMode.PORTRAIT, ShootingMode.PRO)

    val IN_MORE: Set<String> = (ShootingMode.entries - BUILT_IN.toSet()).map { it.name }.toSet()

    /** The modes off the strip before 1.21: stored for anyone who had saved any camera extra. */
    private val IN_MORE_BEFORE: Set<String> = listOf(
        ShootingMode.NIGHT, ShootingMode.BEAUTY, ShootingMode.AUTO, ShootingMode.PRO, ShootingMode.PRO_VIDEO, ShootingMode.PANORAMA,
        ShootingMode.SLOW_MOTION,
    ).map { it.name }.toSet()

    /**
     * Moves settings that still hold the old default to the new one. Anything the user arranged is
     * left alone: [toggle] and [move] write an order, which marks the strip as theirs.
     */
    fun migrated(extras: CameraExtras): CameraExtras =
        if (extras.modeOrder.isEmpty() && extras.hiddenModes == IN_MORE_BEFORE) extras.copy(hiddenModes = IN_MORE) else extras

    /** Sorts by the user's order, then the built-in one, then the rest as declared. */
    private fun order(extras: CameraExtras): Comparator<ShootingMode> {
        val rank = extras.modeOrder.withIndex().associate { (index, name) -> name to index }
        return compareBy { mode ->
            rank[mode.name] ?: (rank.size + (BUILT_IN.indexOf(mode).takeIf { it >= 0 } ?: (BUILT_IN.size + mode.ordinal)))
        }
    }

    /** The modes behind MORE: [available] ones off the strip, in the user's order. */
    fun more(available: List<ShootingMode>, extras: CameraExtras): List<ShootingMode> =
        full(extras).filter { it in available && it.name in extras.hiddenModes && it.name !in FIXED }

    /**
     * [available] in the user's order, without hidden modes. Modes the user never placed keep
     * their built-in order after the placed ones. [current] is kept even when hidden, so the
     * strip always shows where the camera is.
     */
    fun apply(available: List<ShootingMode>, extras: CameraExtras, current: ShootingMode? = null): List<ShootingMode> {
        return available
            .filter { it.name !in extras.hiddenModes || it.name in FIXED || it == current }
            .sortedWith(order(extras))
    }

    /** Every mode in the user's order, hidden ones included: the list the settings screen edits. */
    fun full(extras: CameraExtras): List<ShootingMode> {
        return ShootingMode.entries.sortedWith(order(extras))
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
        mode.name in extras.hiddenModes -> own(extras).copy(hiddenModes = extras.hiddenModes - mode.name)
        else -> own(extras).copy(hiddenModes = extras.hiddenModes + mode.name)
    }

    /** The strip is the user's own from now on: its order is written down. */
    private fun own(extras: CameraExtras): CameraExtras =
        if (extras.modeOrder.isEmpty()) extras.copy(modeOrder = full(extras).map { it.name }) else extras

    fun reset(extras: CameraExtras): CameraExtras = extras.copy(modeOrder = emptyList(), hiddenModes = IN_MORE)
}
