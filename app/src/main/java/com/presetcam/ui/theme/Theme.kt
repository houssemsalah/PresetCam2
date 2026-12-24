package com.presetcam.ui.theme

import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.R
import com.presetcam.domain.CameraTextScale

/**
 * One UI-inspired palette: true black camera surfaces, rounded grey cards for settings, one warm
 * accent for "active" state. Openly licensed font and icons only: no Samsung fonts, logos or icons.
 */
object CamColors {
    /** Style A (docs/v2-plus/STYLE-A.md): the active item and the main action are a white pill. */
    val Accent = Color.White
    /** Near-black text on the white pill. */
    val OnAccent = Color(0xFF111111)
    val Card = Color(0xFF1A181E)
    val CardPressed = Color(0xFF26232B)
    val Divider = Color(0xFF2F2C34)
    val Secondary = Color(0xFFA9A7AE)
    /**
     * Behind text over the viewfinder. 70% black keeps white text above 9:1 and accent text above
     * 5.5:1 even over a white sky (WCAG 4.5:1 for small text); 55% left accent text at 3.1:1.
     */
    val Scrim = Color(0xB3000000)
    val Record = Color(0xFFFF4A3D)
    /** Style A: a switch, radio or check that is on is white. */
    val Switch = Color.White

    // The floating quick-settings pill, zoom ruler and round buttons over the viewfinder.
    val Pill = Color(0xD91E1B22)
    val PillButton = Color(0xFF3A373F)
    val RoundButton = Color(0x99262329)

    /** The deepest surface: near black with a breath of violet, so coloured light sits well on it. */
    val Ink = Color(0xFF09080C)

    /** Dark glass over the photo or the ambient light, its hairline edge and its lit part. */
    val Glass = Color(0xB31B181F)
    val GlassLine = Color(0x2EFFFFFF)
    val GlassHigh = Color(0x24FFFFFF)
    val GlassLow = Color(0x14FFFFFF)
    val TextSoft = Color(0xB8FFFFFF)
    val TextFaint = Color(0xA6FFFFFF)

    /** Ink over the ambient light: [Scrim60] on pages of pictures, [Scrim85] on pages of text. */
    val Scrim60 = Color(0x9909080C)
    val Scrim85 = Color(0xD909080C)
}

/**
 * The preset colours. Each preset owns one, and the camera, the presets page and the photo viewer
 * light up in the colour of the preset in use.
 */
object Accents {
    val Gold = Color(0xFFFFC24B)
    val Coral = Color(0xFFFF7D5C)
    val Violet = Color(0xFFA594FF)
    val Aqua = Color(0xFF57D6EA)
    val Rose = Color(0xFFFF92B4)
    val Mint = Color(0xFF7FE3A8)
    val Sand = Color(0xFFEBCFA2)
    val Mono = Color(0xFFEDEDF2)
}

/** An accent as a quiet background for its own icon. */
fun Color.soft(): Color = copy(alpha = 0.2f)

/** The accent of the screen being shown; screens tied to a preset provide that preset's colour. */
val LocalAccent = compositionLocalOf { Color.White }

/**
 * Figtree (SIL Open Font License, see res/raw/third_party_notices.txt), one fixed file per weight,
 * made from the variable font. Fixed files because a phone with Bold font on (Galaxy) still drew
 * the variable font about three weights heavier, even with the weight adjustment turned off.
 */
val PresetCamFont = FontFamily(
    Font(R.font.figtree_light, FontWeight.Light),
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_medium, FontWeight.Medium),
    Font(R.font.figtree_semibold, FontWeight.SemiBold),
    Font(R.font.figtree_bold, FontWeight.Bold),
)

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

private val BaseTypography = Typography(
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

/** Every text style in the app's own typeface. */
private val PresetCamTypography = with(BaseTypography) {
    fun TextStyle.own() = copy(fontFamily = PresetCamFont)
    Typography(
        displayLarge = displayLarge.own(), displayMedium = displayMedium.own(), displaySmall = displaySmall.own(),
        headlineLarge = headlineLarge.own(), headlineMedium = headlineMedium.own(), headlineSmall = headlineSmall.own(),
        titleLarge = titleLarge.own(), titleMedium = titleMedium.own(), titleSmall = titleSmall.own(),
        bodyLarge = bodyLarge.own(), bodyMedium = bodyMedium.own(), bodySmall = bodySmall.own(),
        labelLarge = labelLarge.own(), labelMedium = labelMedium.own(), labelSmall = labelSmall.own(),
    )
}

/**
 * One set of rounded corners for every screen (camera, gallery, editor, settings): soft, large
 * radii like the stock camera and gallery. Cards, sheets, dialogs and menus take them from here.
 */
object CamShapes {
    val Small = RoundedCornerShape(12.dp)
    val Card = RoundedCornerShape(28.dp)
    val Sheet = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
    /** The live photo and any photo shown large. */
    val Photo = RoundedCornerShape(36.dp)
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
    MaterialTheme(colorScheme = PresetCamColors, typography = PresetCamTypography, shapes = PresetCamShapes) {
        // The design's own weights and sizes: the phone's bold-font setting would turn every
        // label one or two weights heavier (SemiBold became ExtraBold on a Galaxy with bold font
        // on), and the largest text sizes pushed fixed rows off the screen. Text still follows
        // the phone's size up to CameraTextScale.SCREEN_MAX; the camera's overlay caps lower.
        CompositionLocalProvider(
            LocalFontFamilyResolver provides designWeightFonts(),
            LocalDensity provides screenTextDensity(),
        ) {
            // Texts that set only a size and weight still get the app's typeface.
            ProvideTextStyle(TextStyle(fontFamily = PresetCamFont), content)
        }
    }
}

/** A font resolver that ignores the phone's bold-font weight adjustment, so text keeps the design's weights. */
@Composable
private fun designWeightFonts(): FontFamily.Resolver {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val current = LocalFontFamilyResolver.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return current
    // Always build our own: MainActivity already zeroes the activity's adjustment, but Compose's
    // default resolver loads fonts through the application context, which still carries the
    // phone's bold setting (measured on the S25 profile: activity 0, application 300).
    return remember(context, configuration) {
        val plain = Configuration(configuration)
        plain.fontWeightAdjustment = 0
        createFontFamilyResolver(context.createConfigurationContext(plain))
    }
}

/** The current density with its text size capped at [CameraTextScale.SCREEN_MAX]. */
@Composable
private fun screenTextDensity(): Density {
    val density = LocalDensity.current
    val capped = CameraTextScale.capScreen(density.fontScale)
    return if (capped == density.fontScale) density else Density(density.density, capped)
}
