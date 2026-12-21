package com.example.notes.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFB9A2FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF463470),
    onPrimaryContainer = Color(0xFFECE5FF),
    secondary = SecondaryColor,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF3B2F66),
    onSecondaryContainer = Color(0xFFEDE7FF),
    tertiary = TertiaryColor,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF0F4D3A),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    onBackground = DarkOnBackground,
    onSurface = DarkOnSurface,
    onSurfaceVariant = Color(0xFF9AA6BA),
    outline = Color(0xFF55627A),
    outlineVariant = Color(0xFF403952),
    error = Color(0xFFF87171),
    surfaceContainerHighest = Color(0xFF403952),
    surfaceContainerHigh = Color(0xFF3C3050),
    surfaceContainer = Color(0xFF352946),
    surfaceContainerLow = Color(0xFF242033),
    surfaceContainerLowest = Color(0xFF291F39)
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryColor,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECE5FF),
    onPrimaryContainer = Color(0xFF301B63),
    secondary = SecondaryColor,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE7FF),
    onSecondaryContainer = Color(0xFF3B2F66),
    tertiary = TertiaryColor,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF0F4D3A),
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightSurfaceVariant,
    onBackground = LightOnBackground,
    onSurface = LightOnSurface,
    onSurfaceVariant = Color(0xFF6B7280),
    outline = Color(0xFF9CA3AF),
    outlineVariant = Color(0xFFE6DEE9),
    error = Color(0xFFEF4444),
    surfaceContainerHighest = Color(0xFFEEE6EF),
    surfaceContainerHigh = Color(0xFFFAF5F1),
    surfaceContainer = Color(0xFFF6F2ED),
    surfaceContainerLow = Color(0xFFFFF9F4),
    surfaceContainerLowest = Color.White
)

@Composable
fun NotesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Disable dynamicColor to enforce our curated premium colors!
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
