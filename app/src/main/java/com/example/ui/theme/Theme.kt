package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = OnStreamAccent,
    onPrimary = OnStreamBg,
    primaryContainer = OnStreamAccent.copy(alpha = 0.2f),
    onPrimaryContainer = OnStreamAccent,
    secondary = OnStreamSecondary,
    onSecondary = OnStreamTextWhite,
    secondaryContainer = OnStreamSurfaceVariant,
    onSecondaryContainer = OnStreamTextWhite,
    background = OnStreamBg,
    onBackground = OnStreamTextWhite,
    surface = OnStreamSurface,
    onSurface = OnStreamTextWhite,
    surfaceVariant = OnStreamSurfaceVariant,
    onSurfaceVariant = OnStreamTextGray,
    outline = OnStreamStroke
)

@Composable
fun OnStreamTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
