package com.example.shutup.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalShutUpDarkTheme = staticCompositionLocalOf { false }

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
    primary = BrandOrange,
    onPrimary = PureWhite,
    primaryContainer = DarkAmbientOrange,
    onPrimaryContainer = BrandOrangeChip,
    secondary = BrandTeal,
    onSecondary = PureWhite,
    secondaryContainer = DarkAmbientTeal,
    onSecondaryContainer = AmbientMintGlow,
    tertiary = BrandAmber,
    onTertiary = InkPrimary,
    tertiaryContainer = DarkSoftSurface,
    onTertiaryContainer = BrandAmber,
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSoftSurface,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkCardBorder,
    outlineVariant = DarkDividerHairline
)

@Composable
fun ShutUpTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) ShutUpDarkColorScheme else ShutUpLightColorScheme
    CompositionLocalProvider(LocalShutUpDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ShutUpTypography,
            content = content
        )
    }
}
