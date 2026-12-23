package com.example.pocketbike.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PocketBikeDarkColorScheme = darkColorScheme(
    primary = PrimaryRed,
    onPrimary = OffWhite,
    primaryContainer = RedContainerDark,
    onPrimaryContainer = RedIconTint,
    secondary = AccentYellow,
    onSecondary = OnAccentYellow,
    tertiary = OffWhite,
    onTertiary = BackgroundDark,
    background = BackgroundDark,
    onBackground = OffWhite,
    surface = SurfaceDark,
    onSurface = OffWhite,
    surfaceVariant = SurfaceDark,
    onSurfaceVariant = TextMuted,
    outline = OutlineMuted,
    outlineVariant = SurfaceBorder,
    error = PrimaryRed,
    onError = OffWhite
)

@Composable
fun PocketBikeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PocketBikeDarkColorScheme,
        typography = Typography,
        content = content
    )
}
