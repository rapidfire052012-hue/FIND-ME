package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FindMeDarkColorScheme = darkColorScheme(
    primary = NeonEmerald,
    onPrimary = OnNeonEmerald,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = ElectricCyan,
    onSecondary = OnElectricCyan,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = OnCyanContainer,
    tertiary = AmberAlert,
    onTertiary = OnNeonEmerald,
    error = CrimsonHunt,
    onError = OnCrimsonHunt,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = RadarNavySurface,
    onSurface = TextPrimary,
    surfaceVariant = RadarElevatedSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = RadarNavySurface,
    surfaceContainer = RadarElevatedSurface,
    surfaceContainerHigh = RadarSurfaceHighest,
    outline = TacticalBorder,
    outlineVariant = TacticalBorder
)

val FindMeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FindMeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FindMeDarkColorScheme,
        typography = FindMeTypography,
        shapes = FindMeShapes,
        content = content
    )
}
