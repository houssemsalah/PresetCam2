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
 * GPU filter controls under the look strip: colour / B&W, saturation and grain. Values apply
 * live; switching the filter on or off rebinds the camera, so that is locked while recording.
 */
@Composable
fun FilterPanel(
    filter: FilterSettings,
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
    val enabled = !(toggleLocked && filter.isIdentity)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallChip("Colour", selected = !filter.monochrome, enabled = enabled && !toggleLocked) {
                onChange { it.copy(monochrome = false) }
            }
            SmallChip("B&W", selected = filter.monochrome, enabled = enabled && !toggleLocked) {
                onChange { it.copy(monochrome = true) }
            }
            SmallChip("Reset", selected = false, enabled = enabled && !toggleLocked && !filter.isIdentity) {
                onChange { FilterSettings() }
            }
        }
        FilterSlider(
            label = "Saturation",
            valueText = "${(filter.saturation * PERCENT).roundToInt()}%",
            value = filter.saturation,
            range = FilterSettings.MIN_SATURATION..FilterSettings.MAX_SATURATION,
            enabled = enabled && !filter.monochrome,
        ) { value -> onChange { it.copy(saturation = snap(value, FilterSettings.NEUTRAL_SATURATION)) } }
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

/** Sticks to [neutral] when close, so "no change" is easy to hit by hand. */
private fun snap(value: Float, neutral: Float): Float = if (kotlin.math.abs(value - neutral) < SNAP) neutral else value

private const val PERCENT = 100f
private const val SNAP = 0.04f
private const val LABEL_WIDTH = 76
private const val VALUE_WIDTH = 52
