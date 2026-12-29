package com.gallery.app.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gallery.app.core.designsystem.CapsuleSquircle
import com.gallery.app.core.designsystem.GlassMaterial
import com.gallery.app.core.designsystem.LocalIsDarkTheme
import com.gallery.app.core.designsystem.LocalRustGlassSettings
import com.gallery.app.core.designsystem.LocalSurface
import com.gallery.app.core.designsystem.RustGlassSurface
import com.gallery.app.core.designsystem.rustGlass
import com.gallery.app.core.designsystem.squircle
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.core.motion.GallerySprings
import com.gallery.app.core.motion.LocalReducedMotion
import com.gallery.app.core.motion.galleryScaleFeedback
import com.gallery.app.core.motion.rememberPressGlowState
import com.gallery.app.core.motion.trackPressGlow
import com.gallery.app.domain.model.MediaSortField
import com.gallery.app.domain.model.SortDirection
import com.gallery.app.domain.model.SortSpec
import com.gallery.app.domain.model.ThemeMode
import com.gallery.app.domain.model.TimelineLayoutMode

/**
 * Exact rust-glass `NavigationBar` + `group(...)` (widgets/bars.rs):
 * - Bar button height `44dp`, margin `16dp`
 * - Grouped trailing capsule on one piece of `REGULAR` glass
 * - Sort menu styled with `THICK` glass, `36dp` rows, `14dp` hover pills
 */
@Composable
fun TimelineTopHeader(
    title: String,
    itemCount: Int,
    layoutMode: TimelineLayoutMode,
    sortSpec: SortSpec,
    themeMode: ThemeMode,
    selectionMode: Boolean,
    selectedCount: Int,
    showTimelineControls: Boolean = true,
    onToggleLayout: () -> Unit,
    onSelectSortField: (MediaSortField) -> Unit,
    onToggleSortDirection: () -> Unit,
    onCycleTheme: () -> Unit,
    onSearchClick: () -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onShareSelected: () -> Unit,
    onAddSelectedToAlbum: (() -> Unit)? = null,
    onMoveSelected: (() -> Unit)? = null,
    onCopySelected: (() -> Unit)? = null,
    onFavoriteSelected: (() -> Unit)? = null,
    onDetailsSelected: (() -> Unit)? = null,
    onDeleteSelected: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val isDark = LocalIsDarkTheme.current
    val settings = LocalRustGlassSettings.current
    val glassSurface = RustGlassSurface.glass(if (isDark) 1f else 0f)
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var sortSubmenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        AnimatedContent(
            targetState = selectionMode,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(GallerySprings.resolve(true, GallerySprings.standard())) togetherWith
                        fadeOut(GallerySprings.resolve(true, GallerySprings.standard()))
                } else {
                    (fadeIn(GallerySprings.standard()) + scaleIn(initialScale = 0.94f, animationSpec = GallerySprings.standard())) togetherWith
                        (fadeOut(GallerySprings.standard()) + scaleOut(targetScale = 0.94f, animationSpec = GallerySprings.standard()))
                }
            },
            label = "top_header_mode",
        ) { inSelection ->
            if (inSelection) {
                // Selection mode: show "N selected" on the left and "Select all" pill on the top right (no 3-dots menu).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$selectedCount selected",
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp, lineHeight = 30.sp),
                        color = LocalSurface.current.textColor,
                        modifier = Modifier.weight(1f),
                    )
                    val selectAllGlow = rememberPressGlowState()
                    val selectAllInteraction = remember { MutableInteractionSource() }
                    val haptic = LocalHapticFeedback.current
                    CompositionLocalProvider(LocalSurface provides glassSurface) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .trackPressGlow(selectAllGlow)
                                .rustGlass(
                                    shape = CapsuleSquircle,
                                    material = GlassMaterial.REGULAR,
                                    isDark = isDark,
                                    pressGlow = selectAllGlow,
                                    elevationOverride = 8.dp,
                                )
                                .galleryScaleFeedback(interactionSource = selectAllInteraction, pressedScale = 1.04f)
                                .clickable(
                                    interactionSource = selectAllInteraction,
                                    indication = null,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectAll()
                                    },
                                )
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = GalleryIcons.SelectAll,
                                contentDescription = "Select all",
                                tint = glassSurface.textColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Select all",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = glassSurface.textColor,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp, lineHeight = 32.sp),
                            color = LocalSurface.current.textColor,
                        )
                        if (itemCount > 0) {
                            Text(
                                text = "$itemCount items",
                                style = MaterialTheme.typography.labelMedium,
                                color = LocalSurface.current.secondaryColor,
                            )
                        }
                    }

                    // Single 3-dots overflow menu on `REGULAR` glass (`NAV_ITEM = 44dp`) to prevent misclicks
                    val groupGlow = rememberPressGlowState()
                    CompositionLocalProvider(LocalSurface provides glassSurface) {
                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .trackPressGlow(groupGlow)
                                .rustGlass(
                                    shape = CapsuleSquircle,
                                    material = GlassMaterial.REGULAR,
                                    isDark = isDark,
                                    pressGlow = groupGlow,
                                    elevationOverride = 8.dp,
                                )
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            HeaderIconButton(
                                icon = GalleryIcons.MoreVert,
                                contentDescription = "More options",
                                tint = glassSurface.textColor,
                                onClick = { overflowMenuExpanded = true },
                            )
                            DropdownMenu(
                                expanded = overflowMenuExpanded,
                                onDismissRequest = {
                                    overflowMenuExpanded = false
                                    sortSubmenuOpen = false
                                },
                                shape = squircle(22.dp),
                                containerColor = if (isDark) Color(0xEC1E1E22) else Color(0xF0FFFFFF),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(210.dp)
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                ) {
                                    if (showTimelineControls && sortSubmenuOpen) {
                                        RustMenuRow(
                                            label = "Back",
                                            trailingIcon = GalleryIcons.ArrowBack,
                                            surface = glassSurface,
                                            accent = settings.accent,
                                            onClick = { sortSubmenuOpen = false },
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            color = glassSurface.separatorColor,
                                        )
                                        MediaSortField.entries.forEach { field ->
                                            val active = sortSpec.field == field
                                            RustMenuRow(
                                                label = field.label,
                                                checked = active,
                                                surface = glassSurface,
                                                accent = settings.accent,
                                                onClick = {
                                                    onSelectSortField(field)
                                                    sortSubmenuOpen = false
                                                    overflowMenuExpanded = false
                                                },
                                            )
                                        }
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            color = glassSurface.separatorColor,
                                        )
                                        RustMenuRow(
                                            label = if (sortSpec.direction == SortDirection.DESC) "Descending" else "Ascending",
                                            trailingIcon = if (sortSpec.direction == SortDirection.DESC) GalleryIcons.ArrowDown else GalleryIcons.ArrowUp,
                                            surface = glassSurface,
                                            accent = settings.accent,
                                            onClick = {
                                                onToggleSortDirection()
                                                sortSubmenuOpen = false
                                                overflowMenuExpanded = false
                                            },
                                        )
                                    } else {
                                        if (showTimelineControls) {
                                            RustMenuRow(
                                                label = if (layoutMode == TimelineLayoutMode.GRID) {
                                                    "Mosaic layout"
                                                } else {
                                                    "Grid layout"
                                                },
                                                trailingIcon = if (layoutMode == TimelineLayoutMode.GRID) {
                                                    GalleryIcons.MosaicLayout
                                                } else {
                                                    GalleryIcons.GridLayout
                                                },
                                                surface = glassSurface,
                                                accent = settings.accent,
                                                onClick = {
                                                    overflowMenuExpanded = false
                                                    onToggleLayout()
                                                },
                                            )
                                            RustMenuRow(
                                                label = "Sort",
                                                trailingIcon = GalleryIcons.Sort,
                                                surface = glassSurface,
                                                accent = settings.accent,
                                                onClick = { sortSubmenuOpen = true },
                                            )
                                        }
                                        RustMenuRow(
                                            label = "Settings",
                                            trailingIcon = GalleryIcons.Tune,
                                            surface = glassSurface,
                                            accent = settings.accent,
                                            onClick = {
                                                overflowMenuExpanded = false
                                                if (onOpenSettings != null) onOpenSettings() else onCycleTheme()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RustMenuRow(
    label: String,
    surface: RustGlassSurface,
    accent: Color,
    onClick: () -> Unit,
    checked: Boolean = false,
    trailingIcon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp) // MenuItem height = 36
            .clip(squircle(14.dp)) // hover pill radius = 14
            .background(if (checked) surface.fillColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.width(20.dp), contentAlignment = Alignment.CenterStart) {
            if (checked) {
                Icon(
                    imageVector = GalleryIcons.Check,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = if (checked) accent else surface.textColor,
            modifier = Modifier.weight(1f),
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .galleryScaleFeedback(interactionSource = interactionSource, pressedScale = 1.06f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}
