package com.j2me.multibox.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Refined Minimal Dark palette (Linear / Discord inspired):
 * calm charcoal-slate surfaces, crisp hairline borders, muted eye-friendly accents.
 */
object MinimalDarkTokens {
    val BgCanvas = Color(0xFF0F1117)
    val BgTopBar = Color(0xFF13161F)
    val SurfaceCard = Color(0xFF171A23)
    val SurfaceElevated = Color(0xFF1E222D)
    val SurfaceMuted = Color(0xFF232836)
    val BorderHairline = Color(0xFF2A3040)
    val BorderActive = Color(0xFF34D399)

    val AccentPrimary = Color(0xFF818CF8)      // Soft Indigo
    val AccentPrimaryStrong = Color(0xFF6366F1)
    val AccentOnline = Color(0xFF34D399)       // Soft Emerald
    val AccentWarning = Color(0xFFFBBF24)      // Soft Amber
    val AccentDanger = Color(0xFFF87171)       // Soft Rose
    val AccentDangerStrong = Color(0xFFDC2626)

    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
}

private val MinimalDarkColorScheme = darkColorScheme(
    primary = MinimalDarkTokens.AccentPrimary,
    onPrimary = Color(0xFF0F1117),
    primaryContainer = Color(0xFF262A44),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = MinimalDarkTokens.AccentOnline,
    onSecondary = Color(0xFF052E16),
    secondaryContainer = Color(0xFF142E27),
    onSecondaryContainer = Color(0xFFA7F3D0),
    background = MinimalDarkTokens.BgCanvas,
    onBackground = MinimalDarkTokens.TextPrimary,
    surface = MinimalDarkTokens.SurfaceCard,
    onSurface = MinimalDarkTokens.TextPrimary,
    surfaceVariant = MinimalDarkTokens.SurfaceElevated,
    onSurfaceVariant = MinimalDarkTokens.TextSecondary,
    outline = MinimalDarkTokens.BorderHairline,
    error = MinimalDarkTokens.AccentDanger,
    onError = Color(0xFF450A0A)
)

@Composable
fun MinimalDarkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MinimalDarkColorScheme,
        content = content
    )
}
