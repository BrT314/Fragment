package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = CharcoalPrimary,
    onPrimary = CardWhite,
    primaryContainer = AmberAccentLight,
    onPrimaryContainer = CharcoalPrimary,
    secondary = AmberAccent,
    onSecondary = CardWhite,
    secondaryContainer = AmberAccentLight,
    onSecondaryContainer = AmberAccentDark,
    tertiary = AmberAccent,
    onTertiary = CardWhite,
    background = WarmBackground,
    onBackground = CharcoalPrimary,
    surface = CardWhite,
    onSurface = CharcoalPrimary,
    surfaceVariant = WarmBackground,
    onSurfaceVariant = CharcoalSecondary,
    outline = CardBorder,
    outlineVariant = DividerColor
)

private val DarkColorScheme = darkColorScheme(
    primary = CardWhite,
    onPrimary = CharcoalPrimary,
    primaryContainer = Color(0xFF2E2A24),
    onPrimaryContainer = AmberAccent,
    secondary = AmberAccent,
    onSecondary = CharcoalPrimary,
    secondaryContainer = Color(0xFF332B1E),
    onSecondaryContainer = AmberAccentLight,
    tertiary = AmberAccent,
    onTertiary = CharcoalPrimary,
    background = Color(0xFF141413),
    onBackground = Color(0xFFEBE8E3),
    surface = Color(0xFF1C1B19),
    onSurface = Color(0xFFEBE8E3),
    surfaceVariant = Color(0xFF242321),
    onSurfaceVariant = Color(0xFFA8A49D),
    outline = Color(0xFF33312E),
    outlineVariant = Color(0xFF282725)
)

@Composable
fun FragmentsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

