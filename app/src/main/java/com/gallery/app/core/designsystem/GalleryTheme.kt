package com.gallery.app.core.designsystem

import android.app.Activity
import android.content.Context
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
import androidx.compose.ui.graphics.toArgb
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
    DEFAULT("Default");

    companion object {
        /**
         * Resolves a persisted wallpaper name and migrates legacy "RIBBONS" to OLED Black (DEFAULT).
         */
        fun fromStoredValue(raw: String?): RustGlassWallpaper {
            if (raw.isNullOrBlank()) return DEFAULT
            if (raw.equals("RIBBONS", ignoreCase = true)) return DEFAULT
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
        }
    }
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
    val wallpaper: RustGlassWallpaper = RustGlassWallpaper.DEFAULT,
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

/**
 * SharedPreferences persistence for appearance settings, including migrating legacy
 * "RIBBONS" wallpaper selections to OLED Black (`RustGlassWallpaper.DEFAULT`).
 */
object RustGlassSettingsStore {
    private const val PREFS_NAME = "gallery_appearance_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ACCENT_ARGB = "accent_argb"
    private const val KEY_GLASS_TINT = "glass_tint"
    private const val KEY_REDUCE_TRANSPARENCY = "reduce_transparency"
    private const val KEY_REDUCE_MOTION = "reduce_motion"
    private const val KEY_INCREASE_CONTRAST = "increase_contrast"
    private const val KEY_WALLPAPER = "wallpaper"
    private const val KEY_MANAGE_MEDIA_PROMPT_SHOWN = "manage_media_prompt_shown"

    fun hasShownManageMediaPrompt(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_MANAGE_MEDIA_PROMPT_SHOWN, false)
    }

    fun markManageMediaPromptShown(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MANAGE_MEDIA_PROMPT_SHOWN, true)
            .apply()
    }

    fun load(context: Context): RustGlassSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawWallpaper = prefs.getString(KEY_WALLPAPER, null)
        val wallpaper = RustGlassWallpaper.fromStoredValue(rawWallpaper)
        if (rawWallpaper != null && rawWallpaper.equals("RIBBONS", ignoreCase = true)) {
            prefs.edit().putString(KEY_WALLPAPER, RustGlassWallpaper.DEFAULT.name).apply()
        }
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        val accentArgb = if (prefs.contains(KEY_ACCENT_ARGB)) {
            prefs.getInt(KEY_ACCENT_ARGB, GalleryPalette.Blue.toArgb())
        } else {
            GalleryPalette.Blue.toArgb()
        }
        return RustGlassSettings(
            themeMode = themeMode,
            accent = Color(accentArgb),
            glassTint = prefs.getFloat(KEY_GLASS_TINT, 0.35f).coerceIn(0f, 1f),
            reduceTransparency = prefs.getBoolean(KEY_REDUCE_TRANSPARENCY, false),
            reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, false),
            increaseContrast = prefs.getBoolean(KEY_INCREASE_CONTRAST, false),
            wallpaper = wallpaper,
        )
    }

    fun save(context: Context, settings: RustGlassSettings) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putInt(KEY_ACCENT_ARGB, settings.accent.toArgb())
            .putFloat(KEY_GLASS_TINT, settings.glassTint)
            .putBoolean(KEY_REDUCE_TRANSPARENCY, settings.reduceTransparency)
            .putBoolean(KEY_REDUCE_MOTION, settings.reduceMotion)
            .putBoolean(KEY_INCREASE_CONTRAST, settings.increaseContrast)
            .putString(KEY_WALLPAPER, settings.wallpaper.name)
            .apply()
    }
}

val LocalRustGlassSettings = staticCompositionLocalOf { RustGlassSettings() }
val LocalSurface = staticCompositionLocalOf { RustGlassSurface.content(dark = false) }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

/**
 * Top edge color for the active wallpaper, used by progressive header tints so status bar icons
 * and titles blend seamlessly (pure #000000 on OLED Default).
 */
fun wallpaperTopColor(wallpaper: RustGlassWallpaper, isDark: Boolean): Color = when (wallpaper) {
    RustGlassWallpaper.DEFAULT -> if (isDark) Color.Black else Color(0xFFF6F7F9)
    RustGlassWallpaper.AURORA -> if (isDark) Color(0xFF0A0D16) else Color(0xFFEDF2FA)
    RustGlassWallpaper.PETALS -> if (isDark) Color(0xFF17121E) else Color(0xFFFCF7F4)
    RustGlassWallpaper.DUNES -> if (isDark) Color(0xFF0E2133) else Color(0xFF9AC9F2)
}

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
    val isOledDefault = settings.wallpaper == RustGlassWallpaper.DEFAULT
    val darkTheme = when (effectiveMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val baseScheme = if (darkTheme) GalleryDarkColorScheme else GalleryLightColorScheme
    val colorScheme = baseScheme.copy(
        background = when {
            isOledDefault && darkTheme -> Color.Black
            isOledDefault && !darkTheme -> Color(0xFFF6F7F9)
            else -> baseScheme.background
        },
        surfaceContainerLowest = when {
            isOledDefault && darkTheme -> Color.Black
            isOledDefault && !darkTheme -> Color.White
            else -> baseScheme.surfaceContainerLowest
        },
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
