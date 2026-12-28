package com.gallery.app.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Exact color constants ported from rust-glass v0.5.0:
 * crates/rust-glass/src/color.rs and src/theme.rs.
 */
object GalleryPalette {
    val Blue = Color(0xFF0A84FF)
    val Green = Color(0xFF34C759)
    val Red = Color(0xFFFF3B30)
    val Orange = Color(0xFFFF9500)
    val Yellow = Color(0xFFFFCC00)
    val Pink = Color(0xFFFF2D6F)
    val Purple = Color(0xFFAF52DE)
    val Teal = Color(0xFF30B0C7)
    val Indigo = Color(0xFF5856D6)

    val LightBackground = Color(0xFFF2F2F2) // Color::gray(0.95)
    val DarkBackground = Color(0xFF121212)  // Color::gray(0.07)
    val LightText = Color(0xFF0A0A0A)       // Color::gray(0.04)
    val DarkText = Color(0xFFF7F7F7)        // Color::gray(0.97)
    val DarkOpaqueSheet = Color(0xFF1A191B) // rgb(26, 25, 27)
    val DarkTrackAlpha = 0.083f             // DARK_TRACK

    // Tab bar resting selection pill shade (light, dark)
    const val TabBarPillLightAlpha = 0.083f
    const val TabBarPillDarkAlpha = 0.50f

    // Shared media overlays & aliases used by screens still awaiting migration
    val BadgeScrim = Color(0xB3000000)
    val SelectionScrim = Color(0x3D0A84FF)
    val DarkAccent = Blue
    val DarkOnAccent = Color.White
    val LightInk = LightText
    val DarkAccentContainer = Color(0xFF0A84FF).copy(alpha = 0.24f)
    val DarkOnAccentContainer = Color.White
    val LightAccentContainer = Blue
}

/**
 * Exact port of rust-glass `Surface` color formulas (src/theme.rs).
 */
@Immutable
data class RustGlassSurface(
    val isGlass: Boolean,
    val darkness: Float, // 0f light .. 1f dark
) {
    val textColor: Color
        get() = lerp(Color(0xFF0A0A0A), Color(0xFFFCFCFC), darkness)

    val secondaryColor: Color
        get() = lerp(Color.Black.copy(alpha = 0.52f), Color.White.copy(alpha = 0.62f), darkness)

    val tertiaryColor: Color
        get() = lerp(Color.Black.copy(alpha = 0.30f), Color.White.copy(alpha = 0.36f), darkness)

    val fillColor: Color
        get() = lerp(Color.Black.copy(alpha = 0.085f), Color.White.copy(alpha = 0.13f), darkness)

    val strongFillColor: Color
        get() = lerp(Color.Black.copy(alpha = 0.15f), Color.White.copy(alpha = 0.22f), darkness)

    val trackColor: Color
        get() = if (!isGlass && darkness > 0.5f) {
            Color.White.copy(alpha = GalleryPalette.DarkTrackAlpha)
        } else {
            strongFillColor
        }

    val segmentTrackColor: Color
        get() = lerp(
            Color.Black.copy(alpha = 0.085f),
            Color.White.copy(alpha = GalleryPalette.DarkTrackAlpha),
            darkness,
        )

    val segmentThumbColor: Color
        get() = lerp(Color.White, Color.White.copy(alpha = 0.11f), darkness)

    val separatorColor: Color
        get() = lerp(Color.Black.copy(alpha = 0.10f), Color.White.copy(alpha = 0.14f), darkness)

    val thumbColor: Color
        get() = lerp(Color.White, Color(0xFFF5F5F5), darkness)

    companion object {
        fun content(dark: Boolean) = RustGlassSurface(isGlass = false, darkness = if (dark) 1f else 0f)
        fun glass(darkness: Float) = RustGlassSurface(isGlass = true, darkness = darkness.coerceIn(0f, 1f))
    }
}

val GalleryLightColorScheme = lightColorScheme(
    primary = GalleryPalette.Blue,
    onPrimary = Color.White,
    primaryContainer = GalleryPalette.Blue.copy(alpha = 0.14f),
    onPrimaryContainer = GalleryPalette.Blue,
    secondary = GalleryPalette.LightText,
    onSecondary = Color.White,
    secondaryContainer = Color.Black.copy(alpha = 0.085f),
    onSecondaryContainer = GalleryPalette.LightText,
    tertiary = GalleryPalette.Green,
    background = GalleryPalette.LightBackground,
    onBackground = GalleryPalette.LightText,
    surface = Color.White,
    onSurface = GalleryPalette.LightText,
    surfaceVariant = Color(0xFFE8E8EA),
    onSurfaceVariant = Color.Black.copy(alpha = 0.52f),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F7F8),
    surfaceContainer = Color(0xFFEAEAEF),
    surfaceContainerHigh = Color(0xFFE1E1E6),
    surfaceContainerHighest = Color(0xFFD6D6DC),
    outline = Color.Black.copy(alpha = 0.14f),
    outlineVariant = Color.Black.copy(alpha = 0.10f),
    error = GalleryPalette.Red,
    onError = Color.White,
)

val GalleryDarkColorScheme = darkColorScheme(
    primary = GalleryPalette.Blue,
    onPrimary = Color.White,
    primaryContainer = GalleryPalette.Blue.copy(alpha = 0.24f),
    onPrimaryContainer = Color(0xFFD6ECFF),
    secondary = GalleryPalette.DarkText,
    onSecondary = GalleryPalette.DarkBackground,
    secondaryContainer = Color.White.copy(alpha = 0.13f),
    onSecondaryContainer = GalleryPalette.DarkText,
    tertiary = GalleryPalette.Green,
    background = GalleryPalette.DarkBackground,
    onBackground = GalleryPalette.DarkText,
    surface = Color(0xFF1C1C1E),
    onSurface = GalleryPalette.DarkText,
    surfaceVariant = Color(0xFF232326),
    onSurfaceVariant = Color.White.copy(alpha = 0.62f),
    surfaceContainerLowest = Color(0xFF0A0A0C),
    surfaceContainerLow = GalleryPalette.DarkBackground,
    surfaceContainer = Color(0xFF1E1E21),
    surfaceContainerHigh = Color(0xFF27272A),
    surfaceContainerHighest = Color(0xFF323236),
    outline = Color.White.copy(alpha = 0.18f),
    outlineVariant = Color.White.copy(alpha = 0.14f),
    error = GalleryPalette.Red,
    onError = Color.White,
)
