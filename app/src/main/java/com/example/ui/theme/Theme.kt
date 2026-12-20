package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ============================================================================
// BLACK MODE: Jet Black, Royal Amethyst, Electric Cyan
// ============================================================================
private val AmethystCyanDarkColorScheme = darkColorScheme(
    primary = RoyalAmethyst,
    onPrimary = Color.White,
    primaryContainer = RoyalAmethystContainer,
    onPrimaryContainer = RoyalAmethystGlow,

    secondary = ElectricCyan,
    onSecondary = Color.Black,
    secondaryContainer = ElectricCyanContainer,
    onSecondaryContainer = ElectricCyanNeon,

    tertiary = RoyalAmethystGlow,
    onTertiary = Color.Black,
    tertiaryContainer = RoyalAmethystDeep,
    onTertiaryContainer = Color.White,

    background = JetBlack,
    onBackground = Color(0xFFF1F5F9),

    surface = JetBlackElevated,
    onSurface = Color(0xFFF8FAFC),

    surfaceVariant = JetBlackCard,
    onSurfaceVariant = Color(0xFFCBD5E1),

    outline = JetBlackBorder,
    outlineVariant = JetBlackMuted
)

// ============================================================================
// WHITE MODE: Pure White, Deep Ink, Royal Amethyst, Crisp Cyan
// ============================================================================
private val AmethystCyanLightColorScheme = lightColorScheme(
    primary = RoyalAmethystDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF4C1D95),

    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF155E75),

    tertiary = RoyalAmethyst,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF3E8FF),
    onTertiaryContainer = Color(0xFF581C87),

    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),

    surface = Color.White,
    onSurface = Color(0xFF0F172A),

    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),

    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFF94A3B8)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) AmethystCyanDarkColorScheme else AmethystCyanLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
