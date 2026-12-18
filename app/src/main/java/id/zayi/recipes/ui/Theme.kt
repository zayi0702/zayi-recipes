package id.zayi.recipes.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Herb-and-chili kitchen identity, distinct from Reader and Films.
 * Dark is the kitchen default. Light is a Look choice.
 * Serif is only for recipe titles and screen headlines.
 * Sans carries every control, ingredient, and step.
 * Contrast pairs are measured in work/DESIGN-1.0.6.md and
 * locked by UiContrastTest.
 */
object House {
    // Dark
    val Bg = Color(0xFF121613)
    val Panel = Color(0xFF1C221D)
    val Bar = Color(0xFF242C25)
    val Line = Color(0xFF2E382F)
    val Text = Color(0xFFEDE8DC)
    val Muted = Color(0xFFA9B0A4)
    val Herb = Color(0xFFA8C686)
    val OnHerb = Color(0xFF16210F)
    val HerbContainer = Color(0xFF2C4226)
    val OnHerbContainer = Color(0xFFD7E8C3)
    val Chili = Color(0xFFE88B6D)
    val OnChili = Color(0xFF2A1409)
    val ChiliContainer = Color(0xFF4A2A1D)
    val OnChiliContainer = Color(0xFFF5CDBB)
    val Outline = Color(0xFF7C8578)

    // Light
    val LightBg = Color(0xFFF6F7F1)
    val LightPanel = Color(0xFFFFFFFF)
    val LightBar = Color(0xFFECEFE3)
    val LightLine = Color(0xFFD8DECF)
    val LightText = Color(0xFF1E2A20)
    val LightMuted = Color(0xFF5A665C)
    val LightHerb = Color(0xFF2F6B3C)
    val LightHerbContainer = Color(0xFFDCEBD2)
    val LightOnHerbContainer = Color(0xFF1E3A24)
    val LightChili = Color(0xFFB3401E)
    val LightChiliContainer = Color(0xFFF7DDD2)
    val LightOnChiliContainer = Color(0xFF5C2110)
    val LightOutline = Color(0xFF7A857B)

    val Radius = 16.dp
    val CardRadius = 20.dp
    val ButtonRadius = 14.dp
    val MinTarget = 48.dp
}

private fun fullScheme(
    dark: Boolean, primary: Color, onPrimary: Color,
    primaryContainer: Color, onPrimaryContainer: Color,
    secondary: Color, onSecondary: Color,
    secondaryContainer: Color, onSecondaryContainer: Color,
    bg: Color, panel: Color, bar: Color, line: Color,
    text: Color, muted: Color, error: Color, outline: Color,
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = primary,
        secondary = secondary, onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = secondary, onTertiary = onSecondary,
        tertiaryContainer = secondaryContainer,
        onTertiaryContainer = onSecondaryContainer,
        background = bg, onBackground = text,
        surface = panel, onSurface = text,
        surfaceVariant = bar, onSurfaceVariant = muted,
        surfaceTint = panel,
        inverseSurface = text, inverseOnSurface = bg,
        error = error, onError = onSecondary,
        errorContainer = secondaryContainer,
        onErrorContainer = onSecondaryContainer,
        outline = outline, outlineVariant = line, scrim = Color.Black,
        surfaceBright = bar, surfaceDim = bg,
        surfaceContainer = panel, surfaceContainerHigh = panel,
        surfaceContainerHighest = bar, surfaceContainerLow = panel,
        surfaceContainerLowest = bg,
    )
}

private fun houseStyle(
    family: FontFamily, size: Int, lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
    letterSpacing: Double = 0.0,
) = TextStyle(
    fontFamily = family, fontSize = size.sp,
    lineHeight = lineHeight.sp, fontWeight = weight,
    letterSpacing = letterSpacing.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both,
    ),
)

private val houseTypography = Typography(
    displayLarge = houseStyle(FontFamily.Serif, 57, 64),
    displayMedium = houseStyle(FontFamily.Serif, 45, 52),
    displaySmall = houseStyle(FontFamily.Serif, 36, 44),
    headlineLarge = houseStyle(
        FontFamily.Serif, 32, 40, FontWeight.SemiBold),
    headlineMedium = houseStyle(
        FontFamily.Serif, 27, 34, FontWeight.SemiBold),
    headlineSmall = houseStyle(
        FontFamily.Serif, 24, 31, FontWeight.SemiBold),
    titleLarge = houseStyle(
        FontFamily.Serif, 21, 27, FontWeight.SemiBold),
    titleMedium = houseStyle(
        FontFamily.SansSerif, 16, 22, FontWeight.SemiBold),
    titleSmall = houseStyle(
        FontFamily.SansSerif, 15, 20, FontWeight.SemiBold),
    bodyLarge = houseStyle(FontFamily.SansSerif, 16, 24),
    bodyMedium = houseStyle(FontFamily.SansSerif, 14, 20),
    bodySmall = houseStyle(FontFamily.SansSerif, 12, 16),
    labelLarge = houseStyle(
        FontFamily.SansSerif, 14, 20, FontWeight.SemiBold),
    labelMedium = houseStyle(
        FontFamily.SansSerif, 12, 16, FontWeight.SemiBold),
    labelSmall = houseStyle(
        FontFamily.SansSerif, 11, 16, FontWeight.SemiBold, 0.4),
)

@Composable
fun ZayiRecipesTheme(light: Boolean, content: @Composable () -> Unit) {
    val scheme = if (light) {
        fullScheme(
            dark = false,
            primary = House.LightHerb, onPrimary = Color.White,
            primaryContainer = House.LightHerbContainer,
            onPrimaryContainer = House.LightOnHerbContainer,
            secondary = House.LightChili, onSecondary = Color.White,
            secondaryContainer = House.LightChiliContainer,
            onSecondaryContainer = House.LightOnChiliContainer,
            bg = House.LightBg, panel = House.LightPanel,
            bar = House.LightBar, line = House.LightLine,
            text = House.LightText, muted = House.LightMuted,
            error = House.LightChili, outline = House.LightOutline,
        )
    } else {
        fullScheme(
            dark = true,
            primary = House.Herb, onPrimary = House.OnHerb,
            primaryContainer = House.HerbContainer,
            onPrimaryContainer = House.OnHerbContainer,
            secondary = House.Chili, onSecondary = House.OnChili,
            secondaryContainer = House.ChiliContainer,
            onSecondaryContainer = House.OnChiliContainer,
            bg = House.Bg, panel = House.Panel, bar = House.Bar,
            line = House.Line, text = House.Text, muted = House.Muted,
            error = House.Chili, outline = House.Outline,
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = houseTypography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(House.Radius),
            large = RoundedCornerShape(House.CardRadius),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
