package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DraftForgeColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = BlueprintVoid,
    primaryContainer = CyanContainer,
    onPrimaryContainer = OnCyanContainer,
    secondary = AmberSecondary,
    onSecondary = BlueprintVoid,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = EmeraldTertiary,
    onTertiary = BlueprintVoid,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    error = CoralError,
    onError = BlueprintVoid,
    errorContainer = CoralContainer,
    onErrorContainer = OnCoralContainer,
    background = BlueprintVoid,
    onBackground = InkPrimary,
    surface = BlueprintSurface,
    onSurface = InkPrimary,
    surfaceVariant = BlueprintSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = BlueprintVoid,
    surfaceContainerLow = BlueprintSurface,
    surfaceContainer = BlueprintSurfaceElevated,
    surfaceContainerHigh = BlueprintSurfaceHigh,
    surfaceContainerHighest = BlueprintSurfaceHighest,
    outline = BlueprintOutline,
    outlineVariant = BlueprintOutlineSubtle
)

private val DraftForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DraftForgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DraftForgeColorScheme,
        typography = DraftForgeTypography,
        shapes = DraftForgeShapes,
        content = content
    )
}
