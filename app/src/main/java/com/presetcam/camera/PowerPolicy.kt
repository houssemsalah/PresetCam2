package com.presetcam.camera

/** How hard PresetCam is saving power, mildest first. */
enum class PowerLevel { NORMAL, SAVING, COOLING, CRITICAL }

/** Why PresetCam is saving power; picks the warning's words. */
enum class PowerCause { NONE, HEAT, LOW_BATTERY, BATTERY_SAVER }

/**
 * One look at the phone. [thermalStatus] is PowerManager.THERMAL_STATUS_* (0 none .. 6 shutdown);
 * [headroom] is PowerManager.getThermalHeadroom for the next seconds, where 1.0 means Android
 * starts heavy throttling (null when the phone doesn't report it).
 */
data class PowerReading(
    val thermalStatus: Int,
    val headroom: Float?,
    val batteryPercent: Int?,
    val charging: Boolean,
    val batterySaver: Boolean,
)

/**
 * What the camera does at a [level]: [previewFpsCap] caps the photo viewfinder (null = the
 * camera's own rate), [sceneLabelEvery] runs Smart Auto's scene labeller on every Nth viewfinder
 * sample (0 = off), and [warning] is shown on the viewfinder before Android throttles the phone.
 */
data class PowerPlan(
    val level: PowerLevel = PowerLevel.NORMAL,
    val cause: PowerCause = PowerCause.NONE,
    val previewFpsCap: Int? = null,
    val sceneLabelEvery: Int = PowerPolicy.NORMAL_LABEL_EVERY,
    /** How many times longer the viewfinder waits between histogram and Smart Auto samples. */
    val frameSampleScale: Int = 1,
    val warning: String? = null,
    val urgent: Boolean = false,
)

/**
 * Battery and heat rules, pure so they can be tested. PresetCam acts before Android does: the
 * thermal headroom forecast passes 0.7 well before the phone reaches its throttling point (1.0),
 * so lowering the viewfinder rate and pausing background extras there keeps photos and video at
 * full quality for longer. Stepping down needs the reading to drop clearly below the threshold
 * and the level to have held for [COOL_DOWN_MS], so the viewfinder doesn't flip back and forth.
 */
object PowerPolicy {
    const val NORMAL_LABEL_EVERY: Int = 3
    const val COOL_DOWN_MS: Long = 60_000L

    private const val STATUS_MODERATE = 2
    private const val STATUS_SEVERE = 3
    private const val STATUS_CRITICAL = 4

    private const val HEADROOM_SAVING = 0.70f
    private const val HEADROOM_COOLING = 0.85f
    private const val HEADROOM_CRITICAL = 1.0f
    private const val STEP_DOWN_MARGIN = 0.08f
    private const val LOW_BATTERY_PERCENT = 15
    private const val LOW_BATTERY_RELEASE_PERCENT = 20

    /** The level a reading asks for. [margin] lowers every threshold when testing a step down. */
    fun target(reading: PowerReading, margin: Float = 0f, batteryRelease: Boolean = false): Pair<PowerLevel, PowerCause> {
        val h = reading.headroom
        fun over(limit: Float) = h != null && h >= limit - margin
        val heat = when {
            reading.thermalStatus >= STATUS_CRITICAL || over(HEADROOM_CRITICAL) -> PowerLevel.CRITICAL
            reading.thermalStatus >= STATUS_SEVERE || over(HEADROOM_COOLING) -> PowerLevel.COOLING
            reading.thermalStatus >= STATUS_MODERATE || over(HEADROOM_SAVING) -> PowerLevel.SAVING
            else -> PowerLevel.NORMAL
        }
        if (heat != PowerLevel.NORMAL) return heat to PowerCause.HEAT
        val batteryLimit = if (batteryRelease) LOW_BATTERY_RELEASE_PERCENT else LOW_BATTERY_PERCENT
        val battery = reading.batteryPercent
        return when {
            battery != null && !reading.charging && battery <= batteryLimit -> PowerLevel.SAVING to PowerCause.LOW_BATTERY
            reading.batterySaver -> PowerLevel.SAVING to PowerCause.BATTERY_SAVER
            else -> PowerLevel.NORMAL to PowerCause.NONE
        }
    }

    /** What the camera does at [level]; with [enabled] off only the warning stays. */
    fun plan(level: PowerLevel, cause: PowerCause, reading: PowerReading, recording: Boolean, enabled: Boolean): PowerPlan {
        val warning = warning(level, cause, reading, recording, enabled)
        val urgent = level >= PowerLevel.COOLING
        if (!enabled) return PowerPlan(level, cause, warning = warning, urgent = urgent)
        return when (level) {
            PowerLevel.NORMAL -> PowerPlan()
            PowerLevel.SAVING -> PowerPlan(level, cause, previewFpsCap = 30, sceneLabelEvery = 6, frameSampleScale = 2, warning = warning)
            PowerLevel.COOLING -> PowerPlan(level, cause, previewFpsCap = 24, sceneLabelEvery = 12, frameSampleScale = 3, warning = warning, urgent = true)
            PowerLevel.CRITICAL -> PowerPlan(level, cause, previewFpsCap = 15, sceneLabelEvery = 0, frameSampleScale = 4, warning = warning, urgent = true)
        }
    }

    private fun warning(level: PowerLevel, cause: PowerCause, reading: PowerReading, recording: Boolean, enabled: Boolean): String? = when (level) {
        PowerLevel.NORMAL -> null
        PowerLevel.SAVING -> when (cause) {
            PowerCause.LOW_BATTERY -> "Battery ${reading.batteryPercent ?: 0}%: " + if (enabled) "saving power" else "plug in soon"
            // Easing quietly: battery saver was the user's own choice, and a warm phone already
            // shows the system's "warming up" note; the viewfinder only speaks up near the limit.
            PowerCause.BATTERY_SAVER -> null
            else -> null
        }
        PowerLevel.COOLING -> if (recording) {
            "Phone is near its heat limit: recording may stop soon"
        } else {
            "Phone is near its heat limit: " + if (enabled) "saving power to keep shooting" else "the camera may slow down"
        }
        PowerLevel.CRITICAL -> "Phone is too hot: let it cool down before long shoots"
    }
}

/**
 * The level with memory: goes up at once, comes down one step at a time once the reading has
 * dropped clearly below the threshold and the level has held for [PowerPolicy.COOL_DOWN_MS].
 */
class PowerGovernor(startMs: Long = 0L) {
    var level: PowerLevel = PowerLevel.NORMAL
        private set
    var cause: PowerCause = PowerCause.NONE
        private set
    private var sinceMs: Long = startMs

    fun update(reading: PowerReading, nowMs: Long): PowerLevel {
        val (wanted, wantedCause) = PowerPolicy.target(reading)
        when {
            wanted > level -> set(wanted, wantedCause, nowMs)
            wanted < level && nowMs - sinceMs >= PowerPolicy.COOL_DOWN_MS -> {
                // Step down only if the reading is below the threshold with a margin to spare.
                val (strict, strictCause) = PowerPolicy.target(reading, STEP_DOWN_MARGIN, batteryRelease = cause == PowerCause.LOW_BATTERY)
                if (strict < level) {
                    val next = PowerLevel.entries[level.ordinal - 1]
                    set(maxOf(next, strict), if (strict == next) strictCause else cause, nowMs)
                }
            }
            wanted == level && wantedCause != cause && level != PowerLevel.NORMAL -> cause = wantedCause
        }
        return level
    }

    private fun set(next: PowerLevel, nextCause: PowerCause, nowMs: Long) {
        level = next
        cause = if (next == PowerLevel.NORMAL) PowerCause.NONE else nextCause
        sinceMs = nowMs
    }

    private companion object {
        const val STEP_DOWN_MARGIN = 0.08f
    }
}
