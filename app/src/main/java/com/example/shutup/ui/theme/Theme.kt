package com.example.shutup.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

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

/**
 * ShutUp warm light theme (Cream / Orange / Teal / Amber).
 * A Black / Dark theme variant is intentionally planned for a future phase.
 */
@Composable
fun ShutUpTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ShutUpLightColorScheme,
        typography = ShutUpTypography,
        content = content
    )
}
