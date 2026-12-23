package com.presetcam.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One UI-inspired palette: true black camera surfaces, rounded grey cards for settings, one warm
 * accent for "active" state. System fonts only — no Samsung fonts, logos or icons.
 */
object CamColors {
    val Accent = Color(0xFFFFC94A)
    val OnAccent = Color(0xFF231A00)
    val Card = Color(0xFF1C1C1E)
    val CardPressed = Color(0xFF2A2A2D)
    val Divider = Color(0xFF2E2E31)
    val Secondary = Color(0xFF9A9AA0)
    /**
     * Behind text over the viewfinder. 70% black keeps white text above 9:1 and accent text above
     * 5.5:1 even over a white sky (WCAG 4.5:1 for small text); 55% left accent text at 3.1:1.
     */
    val Scrim = Color(0xB3000000)
    val Record = Color(0xFFFF453A)
    val Switch = Color(0xFF3E91FF)

    // The floating quick-settings pill, zoom ruler and round buttons over the viewfinder.
    val Pill = Color(0xD91E1E20)
    val PillButton = Color(0xFF3A3A3D)
    val RoundButton = Color(0x99262628)
}

private val PresetCamColors = darkColorScheme(
    primary = CamColors.Accent,
    onPrimary = CamColors.OnAccent,
    secondary = CamColors.Switch,
    onSecondary = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = CamColors.Card,
    onSurfaceVariant = Color(0xFFC8C8CC),
    surfaceContainer = CamColors.Card,
    surfaceContainerHigh = CamColors.CardPressed,
    surfaceContainerLow = Color(0xFF111113),
    outlineVariant = CamColors.Divider,
    error = Color(0xFFFF6B5E),
)

private val PresetCamTypography = Typography(
    // The large titles that open a screen and scroll away (gallery, settings), as in One UI.
    headlineLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, lineHeight = 38.sp),
    displaySmall = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
)

/**
 * One set of rounded corners for every screen (camera, gallery, editor, settings): soft, large
 * radii like the stock camera and gallery. Cards, sheets, dialogs and menus take them from here.
 */
object CamShapes {
    val Small = RoundedCornerShape(12.dp)
    val Card = RoundedCornerShape(22.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}

private val PresetCamShapes = Shapes(
    // Menus take extraSmall: well rounded, like the stock apps' pop-up menus.
    extraSmall = RoundedCornerShape(18.dp),
    small = CamShapes.Small,
    medium = RoundedCornerShape(18.dp),
    large = CamShapes.Card,
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PresetCamTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = PresetCamColors, typography = PresetCamTypography, shapes = PresetCamShapes, content = content)
}
