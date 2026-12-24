package com.presetcam.ui.theme

import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Style A switches, the same everywhere: on is a white track with a near-black knob, off is a
 * thin white outline with a white knob. A switch that can't be changed keeps those colours, only
 * fainter, so "always on" still reads as on (never a black knob on a dark track).
 */
@Composable
fun styleASwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = CamColors.OnAccent,
    checkedTrackColor = Color.White,
    checkedBorderColor = Color.Transparent,
    checkedIconColor = Color.White,
    uncheckedThumbColor = Color.White.copy(alpha = 0.9f),
    uncheckedTrackColor = Color.Transparent,
    uncheckedBorderColor = Color.White.copy(alpha = 0.6f),
    uncheckedIconColor = Color.Transparent,
    disabledCheckedThumbColor = CamColors.OnAccent,
    disabledCheckedTrackColor = Color.White.copy(alpha = 0.55f),
    disabledCheckedBorderColor = Color.Transparent,
    disabledCheckedIconColor = Color.White.copy(alpha = 0.55f),
    disabledUncheckedThumbColor = Color.White.copy(alpha = 0.4f),
    disabledUncheckedTrackColor = Color.Transparent,
    disabledUncheckedBorderColor = Color.White.copy(alpha = 0.3f),
    disabledUncheckedIconColor = Color.Transparent,
)
