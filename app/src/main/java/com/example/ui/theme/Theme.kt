package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NexaDarkColorScheme = darkColorScheme(
    primary = NexaPrimary,
    onPrimary = NexaOnPrimary,
    primaryContainer = NexaPrimaryContainer,
    onPrimaryContainer = NexaPrimaryGlow,
    secondary = NexaPrimaryGlow,
    onSecondary = NexaBackground,
    secondaryContainer = NexaSurfaceElevated,
    onSecondaryContainer = NexaTextPrimary,
    tertiary = NexaSuccess,
    onTertiary = NexaBackground,
    background = NexaBackground,
    onBackground = NexaTextPrimary,
    surface = NexaSurface,
    onSurface = NexaTextPrimary,
    surfaceVariant = NexaSurfaceElevated,
    onSurfaceVariant = NexaTextMuted,
    surfaceContainerLowest = NexaBackground,
    surfaceContainerLow = NexaSurface,
    surfaceContainer = NexaSurface,
    surfaceContainerHigh = NexaSurfaceElevated,
    surfaceContainerHighest = NexaSurfaceVariant,
    outline = NexaBorder,
    outlineVariant = NexaSurfaceVariant,
    error = NexaError,
    onError = NexaTextPrimary,
    errorContainer = NexaErrorContainer,
    onErrorContainer = NexaError
)

private val NexaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NexaMusicTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NexaDarkColorScheme,
        typography = Typography,
        shapes = NexaShapes,
        content = content
    )
}
