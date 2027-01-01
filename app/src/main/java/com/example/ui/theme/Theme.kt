package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CastDeckDarkScheme = darkColorScheme(
    primary = SignalAmber,
    onPrimary = ObsidianBg,
    primaryContainer = SignalAmberContainer,
    onPrimaryContainer = SignalAmberOnContainer,
    secondary = CastTeal,
    onSecondary = ObsidianBg,
    secondaryContainer = CastTealContainer,
    onSecondaryContainer = CastTealOnContainer,
    tertiary = FavoriteGold,
    onTertiary = ObsidianBg,
    tertiaryContainer = FavoriteGoldContainer,
    onTertiaryContainer = FavoriteGold,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianBg,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = ErrorRose,
    onError = ObsidianBg,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorRose
)

private val CastDeckLightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightSurface,
    secondary = LightSecondary,
    onSecondary = LightSurface,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightBg,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightTextSecondary
)

val CastDeckShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CastDeckTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CastDeckDarkScheme else CastDeckLightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CastDeckTypography,
        shapes = CastDeckShapes,
        content = content
    )
}
