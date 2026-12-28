package com.gallery.app.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.gallery.app.core.designsystem.liquidGlass
import com.gallery.app.core.designsystem.rememberIsDarkTheme
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.core.motion.GallerySprings
import com.gallery.app.core.motion.LocalReducedMotion
import com.gallery.app.core.motion.galleryScaleFeedback
import com.gallery.app.domain.model.MediaSortField
import com.gallery.app.domain.model.SortDirection
import com.gallery.app.domain.model.SortSpec
import com.gallery.app.domain.model.ThemeMode
import com.gallery.app.domain.model.TimelineLayoutMode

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
    onDeleteSelected: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val isDark = rememberIsDarkTheme()
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        AnimatedContent(
            targetState = selectionMode,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(GallerySprings.resolve(true, GallerySprings.standard())) togetherWith
                        fadeOut(GallerySprings.resolve(true, GallerySprings.standard()))
                } else {
                    (fadeIn(GallerySprings.standard()) + scaleIn(initialScale = 0.96f, animationSpec = GallerySprings.standard())) togetherWith
                        (fadeOut(GallerySprings.standard()) + scaleOut(targetScale = 0.96f, animationSpec = GallerySprings.standard()))
                }
            },
            label = "top_header_mode",
        ) { inSelection ->
            if (inSelection) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            isDark = isDark,
                            amberTinted = true,
                            strong = true,
                            elevation = 8.dp,
                        )
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeaderIconButton(
                        icon = GalleryIcons.Close,
                        contentDescription = "Clear selection",
                        onClick = onClearSelection,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$selectedCount selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    HeaderIconButton(
                        icon = GalleryIcons.SelectAll,
                        contentDescription = "Select all",
                        onClick = onSelectAll,
                    )
                    if (onAddSelectedToAlbum != null) {
                        HeaderIconButton(
                            icon = GalleryIcons.Add,
                            contentDescription = "Add to album",
                            onClick = onAddSelectedToAlbum,
                        )
                    }
                    HeaderIconButton(
                        icon = GalleryIcons.Share,
                        contentDescription = "Share selected",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onShareSelected,
                    )
                    if (onDeleteSelected != null) {
                        HeaderIconButton(
                            icon = GalleryIcons.Delete,
                            contentDescription = "Move to trash",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = onDeleteSelected,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (itemCount > 0) {
                            Text(
                                text = "$itemCount items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Liquid glass action pill cluster
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                isDark = isDark,
                                elevation = 8.dp,
                                borderWidth = 1.dp,
                            )
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        HeaderIconButton(
                            icon = GalleryIcons.Search,
                            contentDescription = "Search",
                            onClick = onSearchClick,
                        )
                        if (showTimelineControls) {
                            HeaderIconButton(
                                icon = if (layoutMode == TimelineLayoutMode.GRID) {
                                    GalleryIcons.MosaicLayout
                                } else {
                                    GalleryIcons.GridLayout
                                },
                                contentDescription = if (layoutMode == TimelineLayoutMode.GRID) {
                                    "Switch to mosaic layout"
                                } else {
                                    "Switch to grid layout"
                                },
                                onClick = onToggleLayout,
                            )
                            Box {
                                HeaderIconButton(
                                    icon = GalleryIcons.Sort,
                                    contentDescription = "Sort media",
                                    tint = if (sortSpec.field != MediaSortField.DATE_TAKEN || sortSpec.direction != SortDirection.DESC) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    onClick = { sortMenuExpanded = true },
                                )
                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false },
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ) {
                                    MediaSortField.entries.forEach { field ->
                                        val active = sortSpec.field == field
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = field.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (active) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                )
                                            },
                                            trailingIcon = if (active) {
                                                {
                                                    Icon(
                                                        imageVector = GalleryIcons.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                onSelectSortField(field)
                                                sortMenuExpanded = false
                                            },
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (sortSpec.direction == SortDirection.DESC) {
                                                    "Descending"
                                                } else {
                                                    "Ascending"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = if (sortSpec.direction == SortDirection.DESC) {
                                                    GalleryIcons.ArrowDown
                                                } else {
                                                    GalleryIcons.ArrowUp
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        onClick = {
                                            onToggleSortDirection()
                                            sortMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        HeaderIconButton(
                            icon = when (themeMode) {
                                ThemeMode.SYSTEM -> GalleryIcons.Contrast
                                ThemeMode.LIGHT -> GalleryIcons.Sun
                                ThemeMode.DARK -> GalleryIcons.Moon
                            },
                            contentDescription = "Cycle theme",
                            onClick = onCycleTheme,
                        )
                    }
                }
            }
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
            .galleryScaleFeedback(interactionSource = interactionSource, pressedScale = 0.94f)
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
