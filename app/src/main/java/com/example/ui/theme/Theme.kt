package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorOverlaySubtle = androidx.compose.ui.graphics.Color(0xFF1A2233)

private val WorldCastDarkColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = ObsidianBg,
    primaryContainer = SignalCyanContainer,
    onPrimaryContainer = SignalCyanOnContainer,
    secondary = BroadcastAmber,
    onSecondary = ObsidianBg,
    secondaryContainer = BroadcastAmberContainer,
    onSecondaryContainer = BroadcastAmber,
    tertiary = LiveRed,
    onTertiary = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = ElevatedSurface,
    surfaceContainerHighest = HighestSurface,
    outline = HairlineBorder,
    outlineVariant = ColorOverlaySubtle,
    error = LiveRed,
    onError = TextPrimary
)

val WorldCastShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun WorldCastTvTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = WorldCastDarkColorScheme,
        typography = WorldCastTypography,
        shapes = WorldCastShapes,
        content = content
    )
}
