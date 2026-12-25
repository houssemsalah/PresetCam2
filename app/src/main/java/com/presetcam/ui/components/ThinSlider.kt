package com.presetcam.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.presetcam.ui.theme.LocalAccent

/**
 * Camera-style slider: a rounded track in the accent and a white thumb, no stop dots or tick
 * marks. Same semantics and touch target as the Material slider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThinSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors: SliderColors = SliderDefaults.colors(
        thumbColor = Color.White,
        activeTrackColor = Color.White,
        inactiveTrackColor = Color.White.copy(alpha = INACTIVE_ALPHA),
        activeTickColor = Color.Transparent,
        inactiveTickColor = Color.Transparent,
        disabledActiveTrackColor = Color.White.copy(alpha = INACTIVE_ALPHA),
        disabledInactiveTrackColor = Color.White.copy(alpha = DISABLED_ALPHA),
    )
    val interaction = remember { MutableInteractionSource() }
    Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        colors = colors,
        interactionSource = interaction,
        thumb = {
            Box(
                Modifier
                    .size(THUMB_DP.dp)
                    .alpha(if (enabled) 1f else DISABLED_THUMB_ALPHA)
                    .background(Color.White, CircleShape),
            )
        },
        track = { state ->
            SliderDefaults.Track(
                sliderState = state,
                modifier = Modifier.height(TRACK_DP.dp),
                enabled = enabled,
                colors = colors,
                drawStopIndicator = null,
                drawTick = { _, _ -> },
                thumbTrackGapSize = 0.dp,
                trackInsideCornerSize = 0.dp,
            )
        },
    )
}

private const val THUMB_DP = 24
private const val TRACK_DP = 6
private const val INACTIVE_ALPHA = 0.25f
private const val DISABLED_ALPHA = 0.1f
private const val DISABLED_THUMB_ALPHA = 0.4f
