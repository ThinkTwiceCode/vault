package com.vault.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val VaultLightColors = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFF455A64),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1E8EC),
    onSecondaryContainer = Color(0xFF1C2830),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE8EDF3),
    onSurfaceVariant = Color(0xFF43474E),
    error = Color(0xFFC62828),
    onError = Color.White
)

private val VaultDarkColors = darkColorScheme(
    primary = Color(0xFF90CAF9),
    onPrimary = Color(0xFF003258),
    primaryContainer = Color(0xFF0D47A1),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFB0BEC5),
    onSecondary = Color(0xFF1C2830),
    secondaryContainer = Color(0xFF37474F),
    onSecondaryContainer = Color(0xFFE1E8EC),
    background = Color(0xFF161A20),
    onBackground = Color(0xFFE2E2E6),
    surface = Color(0xFF161A20),
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = Color(0xFF232932),
    onSurfaceVariant = Color(0xFFC3C6CF),
    error = Color(0xFFEF9A9A),
    onError = Color(0xFF690005)
)

@Composable
fun VaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) VaultDarkColors else VaultLightColors,
        content = content
    )
}
