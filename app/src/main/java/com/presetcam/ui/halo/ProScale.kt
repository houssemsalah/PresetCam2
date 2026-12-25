package com.presetcam.ui.halo

import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.ExposureFormat
import com.presetcam.domain.ExposurePlan
import com.presetcam.domain.FocusSetting
import com.presetcam.domain.ManualWhiteBalance
import com.presetcam.domain.MeteringMode
import com.presetcam.domain.MeteringZones
import com.presetcam.domain.ViewLocks
import com.presetcam.domain.WbIlluminant
import com.presetcam.domain.WhiteBalance
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** What Pro lets a hand set. [TINT] shares the white balance's place and has none of its own. */
internal enum class ProParam(val label: String) { ISO("ISO"), SPEED("Shutter"), EV("EV"), FOCUS("Focus"), WB("WB"), METER("Meter"), TINT("Tint") }

internal data class ProValue(val param: ProParam, val text: String)

/**
 * One value's stops on the dial.
 *
 * @property index the stop in use, or null while the camera chooses.
 * @property startAt where the dial stands then: the camera's own value now.
 * @property origin the stop the lit arc grows from.
 * @property apply the preset with the stop of this index set.
 */
internal class ProScale(
    val param: ProParam,
    val name: String,
    val labels: List<String>,
    val index: Int?,
    val startAt: Int,
    val origin: Int,
    val title: String,
    val enabled: Boolean = true,
    val apply: (Int) -> (CameraPreset) -> CameraPreset,
)

/** Builds Pro's values and dials from the preset and what this camera can do. */
internal object ProScales {
    private const val EV_LIMIT = 6
    private const val FOCUS_STOPS = 40
    private const val TINT_STEP = 5
    private const val KELVIN_STEP = 100

    /** The camera's own exposure now, so the dial starts from it when a hand takes over. */
    data class LiveNow(val iso: Int? = null, val shutterNanos: Long? = null)

    fun params(caps: CameraCapabilities): List<ProParam> = ProParam.entries.filter { param ->
        when (param) {
            ProParam.ISO -> caps.supportsManualSensor && caps.isoRange != null
            ProParam.SPEED -> caps.supportsManualSensor && caps.exposureTimeRangeNs != null
            ProParam.FOCUS -> caps.supportsManualFocus
            ProParam.TINT -> false
            else -> true
        }
    }

    fun values(preset: CameraPreset, plan: ExposurePlan?, caps: CameraCapabilities, locks: ViewLocks): List<ProValue> =
        params(caps).map { ProValue(it, text(it, preset, plan, caps, locks)) }

    private fun text(param: ProParam, preset: CameraPreset, plan: ExposurePlan?, caps: CameraCapabilities, locks: ViewLocks): String = when (param) {
        ProParam.ISO -> preset.exposure.iso?.let { "${plan?.manual?.iso ?: it}" } ?: AUTO
        ProParam.SPEED -> preset.exposure.shutterNanos?.let { ExposureFormat.shutter(plan?.manual?.shutterNanos ?: it) } ?: AUTO
        ProParam.EV -> ev(preset.exposure.evThirds)
        ProParam.FOCUS -> when (val focus = preset.focus) {
            FocusSetting.Auto -> AUTO
            FocusSetting.Infinity -> "∞"
            FocusSetting.Hyperfocal -> "Hyper"
            is FocusSetting.Manual -> distance(focus.diopters, caps.focusDistanceApproximate)
        }
        ProParam.WB, ProParam.TINT -> when (val wb = preset.whiteBalance) {
            WhiteBalance.Auto -> AUTO
            WhiteBalance.Locked -> "Locked"
            is WhiteBalance.Preset -> wb.illuminant.short()
            is WhiteBalance.Kelvin -> "${wb.kelvin}"
        }
        ProParam.METER -> when {
            locks.any -> "Locked"
            else -> MeteringZones.label(preset.exposure.metering)
        }
    }

    fun of(param: ProParam, preset: CameraPreset, plan: ExposurePlan?, caps: CameraCapabilities, live: LiveNow): ProScale? = when (param) {
        ProParam.ISO -> caps.isoRange?.let { range ->
            val stops = ExposureFormat.ISO_STOPS.filter { it in range }
            stops(param, "ISO", stops, preset.exposure.iso, live.iso, { "$it" }) { iso -> { it.copy(exposure = it.exposure.copy(iso = iso)) } }
        }
        ProParam.SPEED -> caps.exposureTimeRangeNs?.let { range ->
            val stops = ExposureFormat.SHUTTER_STOPS_NANOS.filter { it in range }.sortedDescending()
            stops(param, "Shutter speed", stops, preset.exposure.shutterNanos, live.shutterNanos, { speed(it, preset) }) { nanos ->
                { it.copy(exposure = it.exposure.copy(shutterNanos = nanos)) }
            }
        }
        ProParam.EV -> ProScale(
            param, "Exposure", (-EV_LIMIT..EV_LIMIT).map(::ev),
            index = preset.exposure.evThirds.coerceIn(-EV_LIMIT, EV_LIMIT) + EV_LIMIT,
            startAt = EV_LIMIT, origin = EV_LIMIT, title = ev(preset.exposure.evThirds),
            // With ISO or shutter left on Auto the camera still meters, and EV moves the other value (as on Samsung Pro).
            enabled = plan?.manual == null || preset.exposure.iso == null || preset.exposure.shutterNanos == null,
        ) { stop -> { it.copy(exposure = it.exposure.copy(evThirds = stop - EV_LIMIT)) } }
        ProParam.FOCUS -> focus(preset, caps)
        ProParam.WB -> whiteBalance(preset)
        ProParam.TINT -> tint(preset)
        ProParam.METER -> {
            val modes = MeteringMode.entries
            ProScale(
                param, "Metering", modes.map(MeteringZones::label), modes.indexOf(preset.exposure.metering), 0, 0,
                MeteringZones.label(preset.exposure.metering), enabled = plan?.manual == null,
            ) { stop -> { it.copy(exposure = it.exposure.copy(metering = modes[stop])) } }
        }
    }

    private fun <T : Comparable<T>> stops(
        param: ProParam,
        name: String,
        stops: List<T>,
        value: T?,
        now: T?,
        label: (T) -> String,
        set: (T) -> (CameraPreset) -> CameraPreset,
    ): ProScale? {
        if (stops.isEmpty()) return null
        val index = value?.let { nearest(stops, it) }
        return ProScale(param, name, stops.map(label), index, now?.let { nearest(stops, it) } ?: (stops.size / 2), 0, value?.let(label) ?: AUTO) { set(stops[it]) }
    }

    /** The stop at [value], or the first one past it in the list's own order. */
    private fun <T : Comparable<T>> nearest(stops: List<T>, value: T): Int {
        val rising = stops.size < 2 || stops.first() < stops.last()
        return stops.indexOfFirst { if (rising) it >= value else it <= value }.takeIf { it >= 0 } ?: stops.lastIndex
    }

    /** Square-root scale: half the dial covers infinity down to a quarter of the close limit. */
    private fun focus(preset: CameraPreset, caps: CameraCapabilities): ProScale {
        val near = caps.minFocusDistanceDiopters
        fun at(stop: Int): Float = near * (stop / FOCUS_STOPS.toFloat()).let { it * it }
        val setting = preset.focus
        val index = when (setting) {
            FocusSetting.Auto -> null
            is FocusSetting.Manual -> if (near > 0f) (sqrt((setting.diopters / near).coerceIn(0f, 1f)) * FOCUS_STOPS).roundToInt() else 0
            FocusSetting.Infinity, FocusSetting.Hyperfocal -> 0
        }
        val approximate = caps.focusDistanceApproximate
        val title = when (setting) {
            FocusSetting.Auto -> AUTO
            FocusSetting.Infinity -> "∞"
            FocusSetting.Hyperfocal -> "Hyperfocal"
            is FocusSetting.Manual -> distance(setting.diopters, approximate)
        }
        return ProScale(ProParam.FOCUS, "Focus distance", (0..FOCUS_STOPS).map { distance(at(it), approximate) }, index, 0, 0, title) { stop ->
            { it.copy(focus = if (stop == 0) FocusSetting.Infinity else FocusSetting.Manual(at(stop))) }
        }
    }

    private fun whiteBalance(preset: CameraPreset): ProScale {
        val kelvins = (ManualWhiteBalance.MIN_KELVIN..ManualWhiteBalance.MAX_KELVIN step KELVIN_STEP).toList()
        val wb = preset.whiteBalance
        val start = kelvins.indices.minBy { abs(kelvins[it] - kelvin(wb).kelvin) }
        val title = when (wb) {
            WhiteBalance.Auto -> AUTO
            WhiteBalance.Locked -> "Locked"
            is WhiteBalance.Preset -> wb.illuminant.short()
            is WhiteBalance.Kelvin -> "${wb.kelvin} K"
        }
        return ProScale(ProParam.WB, "White balance", kelvins.map { "$it K" }, start.takeIf { wb is WhiteBalance.Kelvin }, start, start.takeIf { wb !is WhiteBalance.Kelvin } ?: 0, title) { stop ->
            { it.copy(whiteBalance = kelvin(it.whiteBalance).copy(kelvin = kelvins[stop])) }
        }
    }

    private fun tint(preset: CameraPreset): ProScale {
        val tints = (-ManualWhiteBalance.MAX_TINT..ManualWhiteBalance.MAX_TINT step TINT_STEP).toList()
        val now = kelvin(preset.whiteBalance).tint
        fun label(tint: Int) = when {
            tint > 0 -> "Magenta $tint"
            tint < 0 -> "Green ${-tint}"
            else -> "Tint 0"
        }
        val index = tints.indices.minBy { abs(tints[it] - now) }
        return ProScale(ProParam.TINT, "Tint", tints.map(::label), index, index, tints.indexOf(0), label(now)) { stop ->
            { it.copy(whiteBalance = kelvin(it.whiteBalance).copy(tint = tints[stop])) }
        }
    }

    /** [wb] as a colour temperature, so the dial starts near the colour in use. */
    fun kelvin(wb: WhiteBalance): WhiteBalance.Kelvin = when (wb) {
        is WhiteBalance.Kelvin -> wb
        is WhiteBalance.Preset -> WhiteBalance.Kelvin(ManualWhiteBalance.kelvinOf(wb.illuminant))
        else -> WhiteBalance.Kelvin(ManualWhiteBalance.DEFAULT_KELVIN)
    }

    /** "+0.7", as the dial and the light slider say it. */
    fun ev(thirds: Int): String {
        val value = String.format(Locale.US, "%.1f", abs(thirds) / 3f)
        return (if (thirds > 0) "+" else if (thirds < 0) "−" else "") + value
    }

    private fun speed(nanos: Long, preset: CameraPreset): String {
        val base = ExposureFormat.shutter(nanos)
        if (preset.mode != CaptureMode.VIDEO) return base
        // Shutter angle: 180° is the cinematic norm.
        return "$base · ${(nanos / NANOS * preset.video.fps * FULL_TURN).roundToInt()}°"
    }

    /** "≈" marks a lens whose distances are not calibrated (spec B-21). */
    private fun distance(diopters: Float, approximate: Boolean): String {
        if (diopters <= 0f) return "∞"
        val text = if (diopters >= 1f) String.format(Locale.US, "%.0f cm", 100f / diopters) else String.format(Locale.US, "%.1f m", 1f / diopters)
        return if (approximate) "≈$text" else text
    }

    const val AUTO = "Auto"
    private const val NANOS = 1_000_000_000.0
    private const val FULL_TURN = 360.0
}

internal fun WbIlluminant.short(): String = when (this) {
    WbIlluminant.INCANDESCENT -> "Tungsten"
    WbIlluminant.FLUORESCENT -> "Fluor."
    WbIlluminant.WARM_FLUORESCENT -> "Warm fl."
    WbIlluminant.DAYLIGHT -> "Daylight"
    WbIlluminant.CLOUDY_DAYLIGHT -> "Cloudy"
    WbIlluminant.TWILIGHT -> "Twilight"
    WbIlluminant.SHADE -> "Shade"
}
