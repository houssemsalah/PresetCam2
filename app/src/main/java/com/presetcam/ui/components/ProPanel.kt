package com.presetcam.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.ExposureFormat
import com.presetcam.domain.ExposurePlan
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.FocusSetting
import com.presetcam.domain.ManualWhiteBalance
import com.presetcam.domain.MeteringMode
import com.presetcam.domain.MeteringZones
import com.presetcam.domain.ViewLocks
import com.presetcam.domain.WbIlluminant
import com.presetcam.domain.WhiteBalance
import com.presetcam.ui.theme.CamColors
import java.util.Locale
import kotlin.math.roundToInt

private enum class ProParam(val label: String) { ISO("ISO"), SPEED("SPEED"), EV("EV"), FOCUS("FOCUS"), WB("WB"), METER("METER") }

/**
 * The Pro / Pro video control strip: parameter tabs with their current value, and one control
 * under them. "A" means automatic. Values shown are the resolved plan's, i.e. what is sent to
 * the sensor after clamping, not just what was dialled.
 */
@Composable
fun ProPanel(
    preset: CameraPreset,
    plan: ExposurePlan?,
    caps: CameraCapabilities,
    enabled: Boolean,
    onChange: ((CameraPreset) -> CameraPreset) -> Unit,
    modifier: Modifier = Modifier,
    locks: ViewLocks = ViewLocks(),
    onLocks: (exposure: Boolean, focus: Boolean) -> Unit = { _, _ -> },
) {
    // Nothing is open until a parameter is tapped; tapping it again closes its control.
    var selected by rememberSaveable { mutableStateOf<ProParam?>(null) }
    val manual = plan?.manual
    val params = ProParam.entries.filter { param ->
        when (param) {
            ProParam.ISO, ProParam.SPEED -> caps.supportsManualSensor
            ProParam.FOCUS -> caps.supportsManualFocus
            else -> true
        }
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        // One dark pill of "name value" pairs, as in the stock Expert RAW: the open one in accent.
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(CamColors.Pill)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            params.forEach { param ->
                val value = when (param) {
                    ProParam.ISO -> if (preset.exposure.iso == null) "A" else "${manual?.iso ?: preset.exposure.iso}"
                    ProParam.SPEED -> if (preset.exposure.shutterNanos == null) "A" else ExposureFormat.shutter(manual?.shutterNanos ?: preset.exposure.shutterNanos)
                    ProParam.EV -> ExposureFormat.ev(preset.exposure.evThirds)
                    ProParam.FOCUS -> when (val f = preset.focus) {
                        FocusSetting.Auto -> "AF"
                        FocusSetting.Infinity -> "∞"
                        FocusSetting.Hyperfocal -> "HYP"
                        is FocusSetting.Manual -> distance(f.diopters, caps.focusDistanceApproximate)
                    }
                    ProParam.WB -> when (val wb = preset.whiteBalance) {
                        WhiteBalance.Auto -> "AWB"
                        WhiteBalance.Locked -> "Lock"
                        is WhiteBalance.Preset -> wb.illuminant.short()
                        is WhiteBalance.Kelvin -> ManualWhiteBalance.label(wb)
                    }
                    ProParam.METER -> buildString {
                        append(MeteringZones.label(preset.exposure.metering))
                        if (locks.any) append(" · ").append(locks.label.removeSuffix(" lock")).append("-L")
                    }
                }
                val active = param == selected
                val auto = value == "A" || value == "AF" || value == "AWB" || value == "Matrix"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable(enabled = enabled, role = Role.Tab) { selected = if (active) null else param }
                        .semantics {
                            this.selected = active
                            contentDescription = "${param.label} $value"
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Text(
                        param.label,
                        color = if (active) CamColors.Accent else CamColors.Secondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(end = 5.dp),
                    )
                    Text(
                        value,
                        color = if (active) CamColors.Accent else if (auto) CamColors.Secondary else Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        when (selected) {
            null -> Unit
            ProParam.ISO -> {
                val range = caps.isoRange
                if (range != null) {
                    val stops = ExposureFormat.ISO_STOPS.filter { it in range }
                    StopControl(
                        stops = stops,
                        value = preset.exposure.iso,
                        label = { "$it" },
                        name = "ISO",
                        enabled = enabled,
                    ) { iso -> onChange { it.copy(exposure = it.exposure.copy(iso = iso)) } }
                }
            }
            ProParam.SPEED -> {
                val range = caps.exposureTimeRangeNs
                if (range != null) {
                    val stops = ExposureFormat.SHUTTER_STOPS_NANOS.filter { it in range }
                    StopControl(
                        stops = stops,
                        value = preset.exposure.shutterNanos,
                        label = { nanos ->
                            val base = ExposureFormat.shutter(nanos)
                            if (preset.mode == CaptureMode.VIDEO) "$base · ${shutterAngle(nanos, preset.video.fps)}°" else base
                        },
                        name = "Shutter speed",
                        enabled = enabled,
                    ) { nanos -> onChange { it.copy(exposure = it.exposure.copy(shutterNanos = nanos)) } }
                }
            }
            ProParam.EV -> {
                val evRange = -6..6
                ThinSlider(
                    value = preset.exposure.evThirds.toFloat(),
                    onValueChange = { v -> onChange { it.copy(exposure = it.exposure.copy(evThirds = v.roundToInt())) } },
                    valueRange = evRange.first.toFloat()..evRange.last.toFloat(),
                    steps = evRange.last - evRange.first - 1,
                    enabled = enabled && plan?.manual == null,
                    modifier = Modifier.semantics { stateDescription = "EV ${ExposureFormat.ev(preset.exposure.evThirds)}" },
                )
            }
            ProParam.FOCUS -> {
                val far = 0f
                val near = caps.minFocusDistanceDiopters
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AutoChip(preset.focus == FocusSetting.Auto, enabled) { onChange { it.copy(focus = FocusSetting.Auto) } }
                    // Square-root scale: the left half of the slider covers infinity down to a
                    // quarter of the close limit, where a linear dioptre scale gave almost no travel.
                    val diopters = when (val f = preset.focus) {
                        is FocusSetting.Manual -> f.diopters
                        FocusSetting.Infinity, FocusSetting.Auto, FocusSetting.Hyperfocal -> far
                    }
                    ThinSlider(
                        value = if (near > 0f) kotlin.math.sqrt((diopters / near).coerceIn(0f, 1f)) else 0f,
                        onValueChange = { p ->
                            val d = near * p * p
                            onChange { it.copy(focus = if (d <= 0.01f) FocusSetting.Infinity else FocusSetting.Manual(d)) }
                        },
                        valueRange = 0f..1f,
                        enabled = enabled,
                        modifier = Modifier.weight(1f).semantics { stateDescription = "Focus distance ${distance(diopters, caps.focusDistanceApproximate)}" },
                    )
                    SmallChip("Peak", selected = preset.options.focusPeaking, enabled = enabled) {
                        onChange { it.copy(options = it.options.copy(focusPeaking = !it.options.focusPeaking)) }
                    }
                }
            }
            ProParam.WB -> {
                val choices: List<Pair<String, WhiteBalance>> = listOf(
                    "AWB" to WhiteBalance.Auto,
                    "Lock" to WhiteBalance.Locked,
                ) + ExposurePlanner.whiteBalanceChoices(caps).map { it.short() to WhiteBalance.Preset(it) }
                val kelvin = preset.whiteBalance as? WhiteBalance.Kelvin
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // K first, as on a pro body: it starts from the preset in use, so the colour doesn't jump.
                    SmallChip("K", selected = kelvin != null, enabled = enabled) {
                        onChange { p ->
                            val start = when (val wb = p.whiteBalance) {
                                is WhiteBalance.Kelvin -> wb
                                is WhiteBalance.Preset -> WhiteBalance.Kelvin(ManualWhiteBalance.kelvinOf(wb.illuminant))
                                else -> WhiteBalance.Kelvin(ManualWhiteBalance.DEFAULT_KELVIN)
                            }
                            p.copy(whiteBalance = start)
                        }
                    }
                    choices.forEach { (text, wb) ->
                        SmallChip(text, selected = preset.whiteBalance == wb, enabled = enabled) { onChange { it.copy(whiteBalance = wb) } }
                    }
                }
                if (kelvin != null) KelvinControl(kelvin, exact = caps.wbCalibration != null, enabled = enabled) { wb -> onChange { it.copy(whiteBalance = wb) } }
            }
            ProParam.METER -> {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MeteringMode.entries.forEach { mode ->
                        SmallChip(MeteringZones.label(mode), selected = preset.exposure.metering == mode, enabled = enabled && manual == null) {
                            onChange { it.copy(exposure = it.exposure.copy(metering = mode)) }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    // Separate locks, like the AE-L and AF-L buttons on a camera body.
                    SmallChip("AE-L", selected = locks.exposure, enabled = enabled && manual == null) { onLocks(!locks.exposure, locks.focus) }
                    SmallChip("AF-L", selected = locks.focus, enabled = enabled && preset.focus == FocusSetting.Auto) { onLocks(locks.exposure, !locks.focus) }
                }
            }
        }
    }
}

/** Kelvin (2300 to 10000 K) and tint sliders for [WhiteBalance.Kelvin]. */
@Composable
private fun KelvinControl(wb: WhiteBalance.Kelvin, exact: Boolean, enabled: Boolean, onChange: (WhiteBalance.Kelvin) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("K", color = CamColors.Secondary, fontSize = 12.sp, modifier = Modifier.widthIn(min = 28.dp))
            ThinSlider(
                value = wb.kelvin.toFloat(),
                onValueChange = { onChange(wb.copy(kelvin = ManualWhiteBalance.snap(it))) },
                valueRange = ManualWhiteBalance.MIN_KELVIN.toFloat()..ManualWhiteBalance.MAX_KELVIN.toFloat(),
                enabled = enabled,
                modifier = Modifier.weight(1f).semantics { stateDescription = "Colour temperature ${wb.kelvin} kelvin" },
            )
            Text("${wb.kelvin}K", color = Color.White, fontSize = 13.sp, maxLines = 1, modifier = Modifier.widthIn(min = 64.dp).padding(start = 8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tint", color = CamColors.Secondary, fontSize = 12.sp, modifier = Modifier.widthIn(min = 28.dp))
            ThinSlider(
                value = wb.tint.toFloat(),
                onValueChange = { onChange(wb.copy(tint = it.roundToInt())) },
                valueRange = -ManualWhiteBalance.MAX_TINT.toFloat()..ManualWhiteBalance.MAX_TINT.toFloat(),
                enabled = enabled,
                modifier = Modifier.weight(1f).semantics { stateDescription = "Tint ${wb.tint}" },
            )
            Text(
                when {
                    wb.tint > 0 -> "M${wb.tint}"
                    wb.tint < 0 -> "G${-wb.tint}"
                    else -> "0"
                },
                color = Color.White,
                fontSize = 13.sp,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 64.dp).padding(start = 8.dp),
            )
        }
        if (!exact) {
            Text("This camera takes the nearest preset for this temperature", color = CamColors.Secondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun <T : Comparable<T>> StopControl(
    stops: List<T>,
    value: T?,
    label: (T) -> String,
    name: String,
    enabled: Boolean,
    onChange: (T?) -> Unit,
) {
    if (stops.isEmpty()) return
    val index = value?.let { v -> stops.indexOfFirst { it >= v }.takeIf { it >= 0 } ?: stops.lastIndex } ?: (stops.size / 2)
    Row(verticalAlignment = Alignment.CenterVertically) {
        AutoChip(value == null, enabled) { onChange(null) }
        ThinSlider(
            value = index.toFloat(),
            onValueChange = { onChange(stops[it.roundToInt().coerceIn(0, stops.lastIndex)]) },
            valueRange = 0f..stops.lastIndex.toFloat(),
            steps = (stops.size - 2).coerceAtLeast(0),
            enabled = enabled,
            modifier = Modifier.weight(1f).semantics { stateDescription = "$name ${value?.let(label) ?: "auto"}" },
        )
        Text(
            value?.let(label) ?: "Auto",
            color = Color.White,
            fontSize = 13.sp,
            // At least 92 dp so the slider doesn't jump between values; wider at large font sizes.
            modifier = Modifier.widthIn(min = 92.dp).padding(start = 8.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun AutoChip(active: Boolean, enabled: Boolean, onClick: () -> Unit) =
    SmallChip("A", selected = active, enabled = enabled, onClick = onClick)

@Composable
fun SmallChip(text: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) CamColors.OnAccent else Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) CamColors.Accent else Color.White.copy(alpha = 0.1f))
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Focus distance for display; "≈" marks a lens whose distances are not calibrated (spec B-21). */
private fun distance(diopters: Float, approximate: Boolean = false): String {
    if (diopters <= 0f) return "∞"
    val text = if (diopters >= 1f) String.format(Locale.US, "%.0fcm", 100f / diopters) else String.format(Locale.US, "%.1fm", 1f / diopters)
    return if (approximate) "≈$text" else text
}

/** Shutter angle = exposure time × fps × 360°. 180° is the cinematic norm. */
private fun shutterAngle(nanos: Long, fps: Int): Int = (nanos / 1_000_000_000.0 * fps * 360.0).roundToInt()

fun WbIlluminant.short(): String = when (this) {
    WbIlluminant.INCANDESCENT -> "Tungsten"
    WbIlluminant.FLUORESCENT -> "Fluor."
    WbIlluminant.WARM_FLUORESCENT -> "Warm fl."
    WbIlluminant.DAYLIGHT -> "Daylight"
    WbIlluminant.CLOUDY_DAYLIGHT -> "Cloudy"
    WbIlluminant.TWILIGHT -> "Twilight"
    WbIlluminant.SHADE -> "Shade"
}
