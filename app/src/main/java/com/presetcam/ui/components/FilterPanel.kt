package com.presetcam.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.FilterSettings
import com.presetcam.ui.theme.CamColors
import kotlin.math.abs
import kotlin.math.roundToInt

/** One adjustable GPU parameter: its chip label, range, neutral value and how it reads/writes [FilterSettings]. */
private enum class FilterParam(
    val label: String,
    val min: Float,
    val max: Float,
    val neutral: Float,
    val read: (FilterSettings) -> Float,
    val write: (FilterSettings, Float) -> FilterSettings,
    val format: (Float) -> String,
) {
    INTENSITY("Intensity", 0f, FilterSettings.MAX_INTENSITY, 1f, { it.intensity }, { f, v -> f.copy(intensity = v) }, ::percent),
    WARMTH("Warmth", -1f, 1f, 0f, { it.warmth }, { f, v -> f.copy(warmth = v) }, ::signed),
    TINT("Tint", -1f, 1f, 0f, { it.tint }, { f, v -> f.copy(tint = v) }, ::signed),
    SATURATION(
        "Saturation",
        FilterSettings.MIN_SATURATION,
        FilterSettings.MAX_SATURATION,
        FilterSettings.NEUTRAL_SATURATION,
        { it.saturation },
        { f, v -> f.copy(saturation = v) },
        ::percent,
    ),
    VIBRANCE("Vibrance", -1f, 1f, 0f, { it.vibrance }, { f, v -> f.copy(vibrance = v) }, ::signed),
    GRAIN("Grain", 0f, FilterSettings.MAX_GRAIN, 0f, { it.grain }, { f, v -> f.copy(grain = v) }, ::grainText),
    ;

    fun isChanged(filter: FilterSettings): Boolean = abs(read(filter) - neutral) > CHANGED_EPSILON
}

/**
 * GPU colour controls under the look strip, laid out like a phone camera: one row of compact
 * chips, and a single thin slider that appears only for the chip you tap (tap it again to hide).
 * A dot marks parameters that differ from neutral. Every value is a shader uniform
 * (see GradeParams). Turning the GPU stage on or off rebinds the camera, so that is locked while
 * recording ([gradeActive] says whether it is on now).
 */
@Composable
fun FilterPanel(
    filter: FilterSettings,
    gradeActive: Boolean,
    blockReason: String?,
    note: String?,
    toggleLocked: Boolean,
    onChange: ((FilterSettings) -> FilterSettings) -> Unit,
) {
    if (blockReason != null) {
        Hint(blockReason)
        return
    }
    val enabled = !(toggleLocked && !gradeActive)
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val openParam = FilterParam.entries.firstOrNull { it.name == open }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallChip("B&W", selected = filter.monochrome, enabled = enabled && !toggleLocked) {
                onChange { it.copy(monochrome = !it.monochrome) }
            }
            FilterParam.entries.forEach { param ->
                val dot = if (param.isChanged(filter)) " •" else ""
                SmallChip(param.label + dot, selected = openParam == param, enabled = enabled) {
                    open = if (openParam == param) null else param.name
                }
            }
            SmallChip("Reset", selected = false, enabled = enabled && !toggleLocked && filter != FilterSettings()) {
                onChange { FilterSettings() }
                open = null
            }
        }
        if (openParam != null) {
            val value = openParam.read(filter)
            val disabledByMono = filter.monochrome && (openParam == FilterParam.SATURATION || openParam == FilterParam.VIBRANCE)
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                ThinSlider(
                    value = value,
                    onValueChange = { v -> onChange { openParam.write(it, snap(v, openParam.neutral)) } },
                    valueRange = openParam.min..openParam.max,
                    enabled = enabled && !disabledByMono,
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = openParam.label
                            stateDescription = openParam.format(value)
                        },
                )
                Text(
                    openParam.format(value),
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.width(VALUE_WIDTH.dp).padding(start = 10.dp),
                )
            }
        }
        if (note != null) Hint(note)
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        color = CamColors.Secondary,
        fontSize = 11.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
    )
}

private fun percent(value: Float): String = "${(value * PERCENT).roundToInt()}%"

private fun grainText(value: Float): String = if (value <= 0f) "Off" else "${(value * PERCENT).roundToInt()}"

/** -1..1 shown as -100..+100. */
private fun signed(value: Float): String {
    val v = (value * PERCENT).roundToInt()
    return if (v > 0) "+$v" else "$v"
}

/** Sticks to [neutral] when close, so "no change" is easy to hit by hand. */
private fun snap(value: Float, neutral: Float): Float = if (abs(value - neutral) < SNAP) neutral else value

private const val PERCENT = 100f
private const val SNAP = 0.04f
private const val CHANGED_EPSILON = 0.005f
private const val VALUE_WIDTH = 52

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
