package com.presetcam.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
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
import kotlin.math.roundToInt

/**
 * GPU colour controls under the look strip: intensity of the look, warmth, saturation and, under
 * "More", tint, vibrance and grain. Every slider is a shader uniform (see GradeParams). Values
 * apply live; turning the GPU stage on or off rebinds the camera, so that is locked while
 * recording ([gradeActive] says whether it is on now).
 */
@Composable
fun FilterPanel(
    filter: FilterSettings,
    gradeActive: Boolean,
    blockReason: String?,
    toggleLocked: Boolean,
    onChange: ((FilterSettings) -> FilterSettings) -> Unit,
) {
    if (blockReason != null) {
        Text(
            blockReason,
            color = CamColors.Secondary,
            fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        )
        return
    }
    val enabled = !(toggleLocked && !gradeActive)
    var more by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallChip("Colour", selected = !filter.monochrome, enabled = enabled && !toggleLocked) {
                onChange { it.copy(monochrome = false) }
            }
            SmallChip("B&W", selected = filter.monochrome, enabled = enabled && !toggleLocked) {
                onChange { it.copy(monochrome = true) }
            }
            SmallChip("Reset", selected = false, enabled = enabled && !toggleLocked && filter != FilterSettings()) {
                onChange { FilterSettings() }
            }
            SmallChip("More", selected = more, enabled = true) { more = !more }
        }
        FilterSlider(
            label = "Intensity",
            valueText = "${(filter.intensity * PERCENT).roundToInt()}%",
            value = filter.intensity,
            range = 0f..1f,
            enabled = enabled,
        ) { value -> onChange { it.copy(intensity = snap(value, 1f)) } }
        FilterSlider(
            label = "Warmth",
            valueText = signed(filter.warmth),
            value = filter.warmth,
            range = -1f..1f,
            enabled = enabled,
        ) { value -> onChange { it.copy(warmth = snap(value, 0f)) } }
        FilterSlider(
            label = "Saturation",
            valueText = "${(filter.saturation * PERCENT).roundToInt()}%",
            value = filter.saturation,
            range = FilterSettings.MIN_SATURATION..FilterSettings.MAX_SATURATION,
            enabled = enabled && !filter.monochrome,
        ) { value -> onChange { it.copy(saturation = snap(value, FilterSettings.NEUTRAL_SATURATION)) } }
        if (!more) return@Column
        FilterSlider(
            label = "Tint",
            valueText = signed(filter.tint),
            value = filter.tint,
            range = -1f..1f,
            enabled = enabled,
        ) { value -> onChange { it.copy(tint = snap(value, 0f)) } }
        FilterSlider(
            label = "Vibrance",
            valueText = signed(filter.vibrance),
            value = filter.vibrance,
            range = -1f..1f,
            enabled = enabled && !filter.monochrome,
        ) { value -> onChange { it.copy(vibrance = snap(value, 0f)) } }
        FilterSlider(
            label = "Grain",
            valueText = if (filter.grain <= 0f) "Off" else "${(filter.grain * PERCENT).roundToInt()}",
            value = filter.grain,
            range = 0f..FilterSettings.MAX_GRAIN,
            enabled = enabled,
        ) { value -> onChange { it.copy(grain = snap(value, 0f)) } }
    }
}

@Composable
private fun FilterSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValue: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.width(LABEL_WIDTH.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValue,
            valueRange = range,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = CamColors.Accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.2f),
            ),
            modifier = Modifier
                .weight(1f)
                .semantics {
                    contentDescription = label
                    stateDescription = valueText
                },
        )
        Text(valueText, color = CamColors.Secondary, fontSize = 12.sp, modifier = Modifier.width(VALUE_WIDTH.dp).padding(start = 8.dp))
    }
}

/** -1..1 shown as -100..+100. */
private fun signed(value: Float): String {
    val v = (value * PERCENT).roundToInt()
    return if (v > 0) "+$v" else "$v"
}

/** Sticks to [neutral] when close, so "no change" is easy to hit by hand. */
private fun snap(value: Float, neutral: Float): Float = if (kotlin.math.abs(value - neutral) < SNAP) neutral else value

private const val PERCENT = 100f
private const val SNAP = 0.04f
private const val LABEL_WIDTH = 76
private const val VALUE_WIDTH = 52
