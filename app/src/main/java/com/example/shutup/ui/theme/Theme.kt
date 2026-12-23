package com.example.shutup.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ShutUpPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val divider: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondarySoft: Color,
    val secondaryDeep: Color,
    val tertiary: Color,
    val tertiarySoft: Color,
    val tertiaryDeep: Color,
    val heroPrimaryBg: Color,
    val heroPrimaryFg: Color,
    val heroSecondaryBg: Color,
    val heroSecondaryFg: Color,
    val badgeAlt1: Color,
    val badgeAlt2: Color,
    val badgeAlt3: Color,
    val badgeAlt4: Color,
    val badgeAltSoft1: Color,
    val badgeAltSoft2: Color
)

private val LightPalette = ShutUpPalette(
    isDark = false,
    background = CreamBackground,
    surface = PureWhite,
    surfaceVariant = SoftSurface,
    border = CardBorder,
    divider = DividerHairline,
    inkPrimary = InkPrimary,
    inkSecondary = InkSecondary,
    inkMuted = InkMuted,
    accent = BrandOrange,
    onAccent = PureWhite,
    accentSoft = BrandOrangeSoft,
    secondary = BrandTeal,
    onSecondary = PureWhite,
    secondarySoft = BrandTealSoft,
    secondaryDeep = BrandTealDeep,
    tertiary = BrandAmber,
    tertiarySoft = BrandAmberSoft,
    tertiaryDeep = BrandAmberDeep,
    heroPrimaryBg = BrandOrange,
    heroPrimaryFg = PureWhite,
    heroSecondaryBg = BrandTeal,
    heroSecondaryFg = PureWhite,
    badgeAlt1 = BadgeBlue,
    badgeAlt2 = BadgeViolet,
    badgeAlt3 = BadgeCoral,
    badgeAlt4 = BadgeGreen,
    badgeAltSoft1 = BadgeBlueSoft,
    badgeAltSoft2 = BadgeVioletSoft
)

// Crisp Black & White monochrome dark theme
private val DarkPalette = ShutUpPalette(
    isDark = true,
    background = Color(0xFF0A0A0D),
    surface = Color(0xFF15151A),
    surfaceVariant = Color(0xFF212128),
    border = Color(0xFF31313B),
    divider = Color(0xFF26262F),
    inkPrimary = Color(0xFFFFFFFF),
    inkSecondary = Color(0xFFB8B8C4),
    inkMuted = Color(0xFF7D7D8A),
    accent = Color(0xFFFFFFFF),
    onAccent = Color(0xFF0A0A0D),
    accentSoft = Color(0xFF292932),
    secondary = Color(0xFFD8D8E0),
    onSecondary = Color(0xFF0A0A0D),
    secondarySoft = Color(0xFF24242C),
    secondaryDeep = Color(0xFFFFFFFF),
    tertiary = Color(0xFFC6C6D0),
    tertiarySoft = Color(0xFF24242C),
    tertiaryDeep = Color(0xFFEAEAF0),
    heroPrimaryBg = Color(0xFFFFFFFF),
    heroPrimaryFg = Color(0xFF0A0A0D),
    heroSecondaryBg = Color(0xFF22222A),
    heroSecondaryFg = Color(0xFFFFFFFF),
    badgeAlt1 = Color(0xFFE6E6EC),
    badgeAlt2 = Color(0xFFD2D2DA),
    badgeAlt3 = Color(0xFFC0C0CA),
    badgeAlt4 = Color(0xFFF0F0F5),
    badgeAltSoft1 = Color(0xFF262630),
    badgeAltSoft2 = Color(0xFF2C2C36)
)

val LocalShutUpDarkTheme = staticCompositionLocalOf { false }
val LocalShutUpPalette = staticCompositionLocalOf { LightPalette }

private val ShutUpLightColorScheme = lightColorScheme(
    primary = BrandOrange,
    onPrimary = PureWhite,
    primaryContainer = BrandOrangeSoft,
    onPrimaryContainer = BrandOrangePressed,
    secondary = BrandTeal,
    onSecondary = PureWhite,
    secondaryContainer = BrandTealSoft,
    onSecondaryContainer = BrandTealDeep,
    tertiary = BrandAmber,
    onTertiary = InkPrimary,
    tertiaryContainer = BrandAmberSoft,
    onTertiaryContainer = BrandAmberDeep,
    background = CreamBackground,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftSurface,
    onSurfaceVariant = InkSecondary,
    outline = CardBorder,
    outlineVariant = DividerHairline
)

private val ShutUpDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF0A0A0D),
    primaryContainer = Color(0xFF292932),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFD8D8E0),
    onSecondary = Color(0xFF0A0A0D),
    secondaryContainer = Color(0xFF24242C),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFFC6C6D0),
    onTertiary = Color(0xFF0A0A0D),
    tertiaryContainer = Color(0xFF24242C),
    onTertiaryContainer = Color(0xFFEAEAF0),
    background = Color(0xFF0A0A0D),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF15151A),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF212128),
    onSurfaceVariant = Color(0xFFB8B8C4),
    outline = Color(0xFF31313B),
    outlineVariant = Color(0xFF26262F)
)

@Composable
fun ShutUpTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) ShutUpDarkColorScheme else ShutUpLightColorScheme
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(
        LocalShutUpDarkTheme provides darkTheme,
        LocalShutUpPalette provides palette
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ShutUpTypography,
            content = content
        )
    }
}
