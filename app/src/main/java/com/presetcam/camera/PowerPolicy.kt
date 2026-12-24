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
 * Battery and heat rules, pure so they can be tested.
 *
 * Heat levels follow Android's own thermal status: SAVING from MODERATE (2), COOLING from SEVERE (3),
 * CRITICAL from CRITICAL (4). The headroom forecast is only an early guard: SAVING when it stays at
 * or above [HEADROOM_EARLY] for [HEADROOM_SUSTAIN_MS]. The old forecast thresholds (0.70 / 0.85) sat
 * inside ordinary use on a Galaxy S25 Ultra: in one test day the headroom ranged 0.62-0.86 at status 0
 * and 0.76-0.91 at status 1, and the guard switched 51 times without the phone ever reaching status 2
 * (R17). A level is left only after the reading has asked for less for [COOL_DOWN_MS].
 */
object PowerPolicy {
    const val NORMAL_LABEL_EVERY: Int = 3

    /** How long a reading must ask for a lower level before the level steps down. */
    const val COOL_DOWN_MS: Long = 60_000L

    /** Headroom forecast at which the early guard arms, and how long it must stay there. */
    const val HEADROOM_EARLY: Float = 0.95f
    const val HEADROOM_SUSTAIN_MS: Long = 30_000L

    /** The early guard, once on, holds until the headroom drops below this. */
    const val HEADROOM_EARLY_RELEASE: Float = 0.90f

    private const val STATUS_MODERATE = 2
    private const val STATUS_SEVERE = 3
    private const val STATUS_CRITICAL = 4

    private const val LOW_BATTERY_PERCENT = 15
    private const val LOW_BATTERY_RELEASE_PERCENT = 20

    /** The heat level Android's thermal status alone asks for. */
    fun heatLevel(thermalStatus: Int): PowerLevel = when {
        thermalStatus >= STATUS_CRITICAL -> PowerLevel.CRITICAL
        thermalStatus >= STATUS_SEVERE -> PowerLevel.COOLING
        thermalStatus >= STATUS_MODERATE -> PowerLevel.SAVING
        else -> PowerLevel.NORMAL
    }

    /**
     * The level a reading asks for. [headroomGuard] is true while the forecast has been high for long
     * enough (see [PowerGovernor]); [batteryRelease] uses the higher battery limit to leave a low-battery level.
     */
    fun target(reading: PowerReading, headroomGuard: Boolean = false, batteryRelease: Boolean = false): Pair<PowerLevel, PowerCause> {
        val status = heatLevel(reading.thermalStatus)
        val heat = if (status == PowerLevel.NORMAL && headroomGuard) PowerLevel.SAVING else status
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
            // Easing quietly: the phone's own status bar already shows a low battery, battery saver
            // was the user's own choice, and a warm phone already shows the system's "warming up"
            // note. The viewfinder only speaks up when nothing is easing, or near the heat limit.
            PowerCause.LOW_BATTERY -> if (enabled) null else "Battery ${reading.batteryPercent ?: 0}%: plug in soon"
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
 * The level with memory: goes up at once, comes down one step at a time, each step only after every
 * reading for [PowerPolicy.COOL_DOWN_MS] has asked for less. Also times the headroom early guard
 * ([PowerPolicy.HEADROOM_EARLY] held for [PowerPolicy.HEADROOM_SUSTAIN_MS]).
 */
class PowerGovernor {
    var level: PowerLevel = PowerLevel.NORMAL
        private set
    var cause: PowerCause = PowerCause.NONE
        private set

    /** Since when every reading has asked for a lower level; null while one asked for this level or more. */
    private var lowerSinceMs: Long? = null

    /** Since when the headroom has stayed at or above the early threshold; null when it is below. */
    private var highHeadroomSinceMs: Long? = null

    /** True while the early guard holds (armed after the sustain time, released below the release level). */
    var headroomGuard: Boolean = false
        private set

    fun update(reading: PowerReading, nowMs: Long): PowerLevel {
        updateGuard(reading.headroom, nowMs)
        val (wanted, wantedCause) = PowerPolicy.target(reading, headroomGuard, batteryRelease = cause == PowerCause.LOW_BATTERY)
        when {
            wanted > level -> {
                set(wanted, wantedCause)
                lowerSinceMs = null
            }
            wanted < level -> {
                val since = lowerSinceMs ?: nowMs.also { lowerSinceMs = it }
                if (nowMs - since >= PowerPolicy.COOL_DOWN_MS) {
                    val next = maxOf(PowerLevel.entries[level.ordinal - 1], wanted)
                    set(next, if (next == wanted) wantedCause else cause)
                    // The next step down needs its own full cool-down.
                    lowerSinceMs = if (next > wanted) nowMs else null
                }
            }
            else -> {
                lowerSinceMs = null
                if (wantedCause != cause && level != PowerLevel.NORMAL) cause = wantedCause
            }
        }
        return level
    }

    private fun updateGuard(headroom: Float?, nowMs: Long) {
        when {
            headroom != null && headroom >= PowerPolicy.HEADROOM_EARLY -> {
                val since = highHeadroomSinceMs ?: nowMs.also { highHeadroomSinceMs = it }
                if (nowMs - since >= PowerPolicy.HEADROOM_SUSTAIN_MS) headroomGuard = true
            }
            headroom != null && headroom >= PowerPolicy.HEADROOM_EARLY_RELEASE && headroomGuard -> highHeadroomSinceMs = null
            else -> {
                highHeadroomSinceMs = null
                headroomGuard = false
            }
        }
    }

    private fun set(next: PowerLevel, nextCause: PowerCause) {
        level = next
        cause = if (next == PowerLevel.NORMAL) PowerCause.NONE else nextCause
    }
}
