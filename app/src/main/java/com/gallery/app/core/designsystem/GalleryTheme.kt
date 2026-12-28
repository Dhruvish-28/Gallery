package com.gallery.app.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.gallery.app.core.motion.ProvideReducedMotion
import com.gallery.app.domain.model.ThemeMode

enum class RustGlassWallpaper(val label: String) {
    PETALS("Petals"),
    DUNES("Dunes"),
    AURORA("Aurora"),
    RIBBONS("Ribbons"),
}

/**
 * Live appearance & accessibility settings mirroring rust-glass `Theme` (src/theme.rs).
 */
@Immutable
data class RustGlassSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Color = GalleryPalette.Blue,
    val glassTint: Float = 0.35f, // Theme::DEFAULT_GLASS_TINT
    val reduceTransparency: Boolean = false,
    val reduceMotion: Boolean = false,
    val increaseContrast: Boolean = false,
    val wallpaper: RustGlassWallpaper = RustGlassWallpaper.AURORA,
) {
    /**
     * Exact formula from rust-glass `tint_amount(setting)` (src/theme.rs).
     */
    val tintAmount: Float
        get() = if (reduceTransparency) 1f else (glassTint * 2f - 1f).coerceIn(0f, 1f)

    /**
     * Exact formula from `Theme::tab_blob_veil` (src/theme.rs).
     */
    val tabBlobVeil: Float
        get() = if (reduceTransparency) 1f else glassTint.coerceIn(0f, 1f) * 0.75f
}

val LocalRustGlassSettings = staticCompositionLocalOf { RustGlassSettings() }
val LocalSurface = staticCompositionLocalOf { RustGlassSurface.content(dark = false) }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

/**
 * Exact sizes and weights from rust-glass `Typography::DEFAULT` & `Theme` (src/theme.rs).
 */
private val GalleryTypography = Typography(
    displaySmall = TextStyle( // large_title: 34 Heavy
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle( // title_size: 24
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum",
    ),
    titleLarge = TextStyle( // bar_title: 17 Bold
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle( // bar_label: 17 Semibold
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
    ),
    bodyMedium = TextStyle( // body_size: 14
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle( // button Regular: 14 Semibold
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 17.sp,
        fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle( // caption_size: 12
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle( // compact badge: 10
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontFeatureSettings = "tnum",
    ),
)

private val GalleryShapes = Shapes(
    small = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
)

@Composable
fun GalleryTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    settings: RustGlassSettings = RustGlassSettings(themeMode = themeMode),
    content: @Composable () -> Unit,
) {
    val effectiveMode = settings.themeMode
    val darkTheme = when (effectiveMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val baseScheme = if (darkTheme) GalleryDarkColorScheme else GalleryLightColorScheme
    val colorScheme = baseScheme.copy(
        primary = settings.accent,
        primaryContainer = settings.accent.copy(alpha = if (darkTheme) 0.24f else 0.14f),
        onPrimaryContainer = if (darkTheme) Color.White else settings.accent,
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    ProvideReducedMotion(overrideReduced = settings.reduceMotion) {
        CompositionLocalProvider(
            LocalRustGlassSettings provides settings,
            LocalIsDarkTheme provides darkTheme,
            LocalSurface provides RustGlassSurface.content(dark = darkTheme),
        ) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = GalleryTypography,
                shapes = GalleryShapes,
                content = content,
            )
        }
    }
}
