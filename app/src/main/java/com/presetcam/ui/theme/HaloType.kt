package com.presetcam.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** The text sizes of the Halo screens: few of them, so every screen reads as one app. */
object HaloType {
    val Display = style(34.sp, 40.sp, FontWeight.SemiBold, (-0.6).sp)
    val Title = style(24.sp, 30.sp, FontWeight.SemiBold, (-0.3).sp)
    val Head = style(20.sp, 26.sp, FontWeight.SemiBold, (-0.2).sp)
    val Label = style(15.sp, 20.sp, FontWeight.SemiBold)
    val Body = style(15.sp, 21.sp, FontWeight.Medium)
    val Small = style(13.sp, 17.sp, FontWeight.Medium, 0.05.sp)
    val SmallStrong = style(13.sp, 17.sp, FontWeight.SemiBold, 0.05.sp)
    val Micro = style(12.sp, 15.sp, FontWeight.SemiBold, 0.1.sp)

    private fun style(size: TextUnit, line: TextUnit, weight: FontWeight, spacing: TextUnit = 0.sp) =
        TextStyle(fontFamily = PresetCamFont, fontSize = size, lineHeight = line, fontWeight = weight, letterSpacing = spacing)
}
