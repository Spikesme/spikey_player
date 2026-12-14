package com.skriptforge.spikeyplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Red,
    onPrimary = White,
    primaryContainer = DarkRed,
    onPrimaryContainer = White,
    secondary = Grey,
    onSecondary = Black,
    background = Black,
    surface = DarkGrey,
    onBackground = White,
    onSurface = White,
    error = Red,
    onError = White
)

@Composable
fun SpikeyPlayerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
