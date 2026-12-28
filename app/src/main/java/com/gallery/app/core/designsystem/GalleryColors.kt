package com.gallery.app.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

object GalleryPalette {
    // Synthex-inspired cool slate-teal & mint-ice atmospheric light palette
    val LightAtmosphereTop = Color(0xFF1B405B)
    val LightAtmosphereMid = Color(0xFFC2DBD8)
    val LightAtmosphereBottom = Color(0xFFDFF3EB)
    val LightBackground = Color(0xFFEAF5F2)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceContainer = Color(0xFFE0EFEA)
    val LightSurfaceContainerHigh = Color(0xFFD2E6E0)
    val LightInk = Color(0xFF163144)
    val LightInkSecondary = Color(0xFF5A717E)
    val LightOutline = Color(0xFFC4DBD6)
    val LightAccent = Color(0xFF163144)
    val LightAccentContainer = Color(0xFF163144)
    val LightOnAccentContainer = Color(0xFFFFFFFF)

    // Matching deep slate-teal charcoal dark theme
    val DarkAtmosphereTop = Color(0xFF1B405B)
    val DarkAtmosphereMid = Color(0xFF122736)
    val DarkAtmosphereBottom = Color(0xFF0A141C)
    val DarkBackground = Color(0xFF0D1A24)
    val DarkSurface = Color(0xFF142735)
    val DarkSurfaceContainer = Color(0xFF1A3142)
    val DarkSurfaceContainerHigh = Color(0xFF223D52)
    val DarkInk = Color(0xFFEEF7F4)
    val DarkInkSecondary = Color(0xFF93AAB6)
    val DarkOutline = Color(0xFF29465B)
    val DarkAccent = Color(0xFFC5ECE0)
    val DarkAccentContainer = Color(0xFFDFF3EB)
    val DarkOnAccentContainer = Color(0xFF112938)
    val DarkOnAccent = Color(0xFF102432)

    // Shared accents & media overlays
    val WarmHighlight = Color(0xFFF2AC3E)
    val BadgeScrim = Color(0xB310212E)
    val SelectionScrim = Color(0x3D163144)
    val ErrorRed = Color(0xFFD95A5A)
}

val GalleryLightColorScheme = lightColorScheme(
    primary = GalleryPalette.LightAccent,
    onPrimary = Color.White,
    primaryContainer = GalleryPalette.LightAccentContainer,
    onPrimaryContainer = GalleryPalette.LightOnAccentContainer,
    secondary = GalleryPalette.LightAtmosphereTop,
    onSecondary = Color.White,
    secondaryContainer = GalleryPalette.LightSurfaceContainerHigh,
    onSecondaryContainer = GalleryPalette.LightInk,
    tertiary = Color(0xFF3E788E),
    background = GalleryPalette.LightBackground,
    onBackground = GalleryPalette.LightInk,
    surface = GalleryPalette.LightSurface,
    onSurface = GalleryPalette.LightInk,
    surfaceVariant = GalleryPalette.LightSurfaceContainer,
    onSurfaceVariant = GalleryPalette.LightInkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF2F9F7),
    surfaceContainer = GalleryPalette.LightSurfaceContainer,
    surfaceContainerHigh = GalleryPalette.LightSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFFC6DDD7),
    outline = GalleryPalette.LightOutline,
    outlineVariant = Color(0xFFD5E6E2),
    error = GalleryPalette.ErrorRed,
    onError = Color.White,
)

val GalleryDarkColorScheme = darkColorScheme(
    primary = GalleryPalette.DarkAccent,
    onPrimary = GalleryPalette.DarkOnAccent,
    primaryContainer = GalleryPalette.DarkAccentContainer,
    onPrimaryContainer = GalleryPalette.DarkOnAccentContainer,
    secondary = GalleryPalette.DarkInk,
    onSecondary = GalleryPalette.DarkBackground,
    secondaryContainer = GalleryPalette.DarkSurfaceContainerHigh,
    onSecondaryContainer = GalleryPalette.DarkInk,
    tertiary = Color(0xFF79B8C9),
    background = GalleryPalette.DarkBackground,
    onBackground = GalleryPalette.DarkInk,
    surface = GalleryPalette.DarkSurface,
    onSurface = GalleryPalette.DarkInk,
    surfaceVariant = GalleryPalette.DarkSurfaceContainer,
    onSurfaceVariant = GalleryPalette.DarkInkSecondary,
    surfaceContainerLowest = Color(0xFF091219),
    surfaceContainerLow = GalleryPalette.DarkBackground,
    surfaceContainer = GalleryPalette.DarkSurfaceContainer,
    surfaceContainerHigh = GalleryPalette.DarkSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF2B4B62),
    outline = GalleryPalette.DarkOutline,
    outlineVariant = Color(0xFF1F384A),
    error = Color(0xFFF07B7B),
    onError = Color(0xFF2B0000),
)
