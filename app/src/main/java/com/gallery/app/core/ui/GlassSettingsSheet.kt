package com.gallery.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.os.Build
import com.gallery.app.BuildConfig
import com.gallery.app.core.designsystem.GalleryPalette
import com.gallery.app.core.designsystem.LocalIsDarkTheme
import com.gallery.app.core.designsystem.LocalSurface
import com.gallery.app.core.designsystem.RustGlassSettings
import com.gallery.app.core.designsystem.RustGlassSurface
import com.gallery.app.core.designsystem.RustGlassWallpaper
import com.gallery.app.core.designsystem.squircle
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.data.mediastore.MediaPermissions
import com.gallery.app.domain.model.ThemeMode

/**
 * Live Appearance, Glass Tint, Wallpaper, and Accessibility controls mirroring
 * the rust-glass Showcase sidebar and Settings page (`preview/settings.jpg`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSettingsSheet(
    settings: RustGlassSettings,
    onSettingsChange: (RustGlassSettings) -> Unit,
    onCheckForUpdates: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val contentSurface = RustGlassSurface.content(dark = isDark)
    val sheetBg = if (isDark) GalleryPalette.DarkOpaqueSheet else Color.White

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = squircle(30.dp),
    ) {
        CompositionLocalProvider(LocalSurface provides contentSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Glass & Appearance",
                    style = MaterialTheme.typography.headlineMedium,
                    color = contentSurface.textColor,
                )

                // Appearance (Auto / Light / Dark)
                RustContentCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Appearance", style = MaterialTheme.typography.labelLarge, color = contentSurface.secondaryColor)
                        RustGlassSegmented(
                            labels = listOf("Auto", "Light", "Dark"),
                            selectedIndex = when (settings.themeMode) {
                                ThemeMode.SYSTEM -> 0
                                ThemeMode.LIGHT -> 1
                                ThemeMode.DARK -> 2
                            },
                            onSelect = { idx ->
                                val next = when (idx) {
                                    0 -> ThemeMode.SYSTEM
                                    1 -> ThemeMode.LIGHT
                                    else -> ThemeMode.DARK
                                }
                                onSettingsChange(settings.copy(themeMode = next))
                            },
                        )

                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Glass: clear to tinted", style = MaterialTheme.typography.labelLarge, color = contentSurface.secondaryColor)
                        RustGlassSlider(
                            value = settings.glassTint,
                            onValueChange = { onSettingsChange(settings.copy(glassTint = it)) },
                            tint = settings.accent,
                        )

                        Text("Wallpaper", style = MaterialTheme.typography.labelLarge, color = contentSurface.secondaryColor)
                        RustGlassSegmented(
                            labels = RustGlassWallpaper.entries.map { it.label },
                            selectedIndex = settings.wallpaper.ordinal,
                            onSelect = { idx -> onSettingsChange(settings.copy(wallpaper = RustGlassWallpaper.entries[idx])) },
                        )

                        Text("Accent", style = MaterialTheme.typography.labelLarge, color = contentSurface.secondaryColor)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(
                                GalleryPalette.Blue,
                                GalleryPalette.Green,
                                GalleryPalette.Orange,
                                GalleryPalette.Pink,
                                GalleryPalette.Purple,
                                GalleryPalette.Teal,
                            ).forEach { swatch ->
                                val active = settings.accent == swatch
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .clickable { onSettingsChange(settings.copy(accent = swatch)) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (active) {
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .clip(CircleShape)
                                                .background(Color.White),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Accessibility group (`preview/settings.jpg`)
                RustContentCard {
                    Column {
                        RustSettingsRow(
                            title = "Reduce Transparency",
                            icon = GalleryIcons.Contrast,
                            iconTint = GalleryPalette.Blue,
                        ) {
                            RustGlassToggle(
                                checked = settings.reduceTransparency,
                                onCheckedChange = { onSettingsChange(settings.copy(reduceTransparency = it)) },
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 58.dp, end = 16.dp),
                            color = contentSurface.separatorColor,
                        )
                        RustSettingsRow(
                            title = "Reduce Motion",
                            icon = GalleryIcons.Studio,
                            iconTint = GalleryPalette.Green,
                        ) {
                            RustGlassToggle(
                                checked = settings.reduceMotion,
                                onCheckedChange = { onSettingsChange(settings.copy(reduceMotion = it)) },
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 58.dp, end = 16.dp),
                            color = contentSurface.separatorColor,
                        )
                        RustSettingsRow(
                            title = "Increase Contrast",
                            icon = GalleryIcons.Moon,
                            iconTint = GalleryPalette.Indigo,
                        ) {
                            RustGlassToggle(
                                checked = settings.increaseContrast,
                                onCheckedChange = { onSettingsChange(settings.copy(increaseContrast = it)) },
                            )
                        }
                    }
                }

                // Android 12+ Media Management (one-tap delete & move without popup dialogs)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val context = LocalContext.current
                    val manageGranted = MediaPermissions.canManageMedia(context)
                    RustContentCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    MediaPermissions.createManageMediaSettingsIntent(context)?.let { intent ->
                                        try {
                                            context.startActivity(intent)
                                        } catch (_: Throwable) {
                                        }
                                    }
                                },
                        ) {
                            RustSettingsRow(
                                title = "One-tap delete & move",
                                icon = GalleryIcons.Delete,
                                iconTint = GalleryPalette.Red,
                            ) {
                                Text(
                                    text = if (manageGranted) "Granted" else "Enable",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (manageGranted) GalleryPalette.Green else settings.accent,
                                )
                            }
                        }
                    }
                }

                // App updates (GitHub Releases zero-token updater)
                if (onCheckForUpdates != null) {
                    RustContentCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onCheckForUpdates()
                                },
                        ) {
                            RustSettingsRow(
                                title = "Check for updates",
                                icon = GalleryIcons.Download,
                                iconTint = GalleryPalette.Blue,
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = contentSurface.secondaryColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
