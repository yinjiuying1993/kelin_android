package com.kelin.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/** Product theme is dark-only per visual design system. */
private val KelinDarkColors = darkColorScheme(
    primary = KelinColor.accent,
    onPrimary = KelinColor.onPrimary,
    primaryContainer = KelinColor.accentSurface,
    onPrimaryContainer = KelinColor.primaryTint,
    secondary = KelinColor.accentCold,
    onSecondary = KelinColor.backgroundBase,
    background = KelinColor.backgroundBase,
    onBackground = KelinColor.textPrimary,
    surface = KelinColor.surfacePrimary,
    onSurface = KelinColor.textPrimary,
    surfaceVariant = KelinColor.surfaceSecondary,
    onSurfaceVariant = KelinColor.textSecondary,
    error = KelinColor.danger,
    onError = KelinColor.textPrimary,
    outline = KelinColor.borderSubtle,
)

@Composable
fun KelinTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = KelinDarkColors,
        content = content,
    )
}
