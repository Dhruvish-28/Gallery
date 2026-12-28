package com.gallery.app.feature.previews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gallery.app.core.designsystem.GalleryPalette
import com.gallery.app.core.designsystem.GalleryTheme
import com.gallery.app.core.designsystem.LocalSurface
import com.gallery.app.core.designsystem.RustGlassBackdrop
import com.gallery.app.core.designsystem.RustGlassSettings
import com.gallery.app.core.designsystem.RustGlassWallpaper
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.core.ui.FloatingDock
import com.gallery.app.core.ui.RustButtonKind
import com.gallery.app.core.ui.RustButtonSize
import com.gallery.app.core.ui.RustContentCard
import com.gallery.app.core.ui.RustGlassButton
import com.gallery.app.core.ui.RustGlassProgressBar
import com.gallery.app.core.ui.RustGlassSegmented
import com.gallery.app.core.ui.RustGlassSlider
import com.gallery.app.core.ui.RustGlassToggle
import com.gallery.app.core.ui.RustSettingsRow
import com.gallery.app.core.ui.TimelineTopHeader
import com.gallery.app.data.repository.CollectionId
import com.gallery.app.data.repository.CollectionSummary
import com.gallery.app.data.repository.CollectionsSnapshot
import com.gallery.app.domain.model.GalleryDestination
import com.gallery.app.domain.model.MediaAccessState
import com.gallery.app.domain.model.SortSpec
import com.gallery.app.domain.model.ThemeMode
import com.gallery.app.domain.model.TimelineLayoutMode
import com.gallery.app.feature.collections.CollectionsScreen
import com.gallery.app.feature.studio.StudioScreen
import com.gallery.app.feature.timeline.TimelineScreen
import com.gallery.app.feature.timeline.TimelineUiState

@Preview(name = "Controls_Dark_Aurora", widthDp = 412, heightDp = 892)
@Composable
private fun PreviewControlsDark() {
    GalleryTheme(settings = RustGlassSettings(themeMode = ThemeMode.DARK, wallpaper = RustGlassWallpaper.AURORA)) {
        Box(Modifier.fillMaxSize()) {
            RustGlassBackdrop()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Gallery Controls", style = MaterialTheme.typography.displaySmall, color = LocalSurface.current.textColor)
                RustContentCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Buttons", style = MaterialTheme.typography.titleMedium, color = LocalSurface.current.textColor)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RustGlassButton("Regular", onClick = {}, kind = RustButtonKind.Glass)
                            RustGlassButton("Prominent", onClick = {}, kind = RustButtonKind.Prominent)
                            RustGlassButton("Clear", onClick = {}, kind = RustButtonKind.Clear)
                        }
                        RustGlassSegmented(listOf("Day", "Week", "Month"), selectedIndex = 1, onSelect = {})
                        RustGlassSlider(value = 0.62f, onValueChange = {})
                        RustGlassProgressBar(progress = 0.58f)
                    }
                }
                RustContentCard(Modifier.fillMaxWidth()) {
                    Column {
                        RustSettingsRow("Wi-Fi", icon = GalleryIcons.Timeline, iconTint = GalleryPalette.Blue) {
                            RustGlassToggle(checked = true, onCheckedChange = {})
                        }
                        HorizontalDivider(Modifier.padding(start = 58.dp, end = 16.dp), color = LocalSurface.current.separatorColor)
                        RustSettingsRow("Reduce Motion", icon = GalleryIcons.Studio, iconTint = GalleryPalette.Green) {
                            RustGlassToggle(checked = false, onCheckedChange = {})
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                FloatingDock(
                    selected = GalleryDestination.TIMELINE,
                    visible = true,
                    onSelect = {},
                    onSearchClick = {},
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Preview(name = "Timeline_Onboarding_Light_Petals", widthDp = 412, heightDp = 892)
@Composable
private fun PreviewTimelineLight() {
    GalleryTheme(settings = RustGlassSettings(themeMode = ThemeMode.LIGHT, wallpaper = RustGlassWallpaper.PETALS)) {
        Box(Modifier.fillMaxSize()) {
            RustGlassBackdrop()
            Column(Modifier.fillMaxSize()) {
                TimelineTopHeader(
                    title = "Gallery",
                    itemCount = 0,
                    layoutMode = TimelineLayoutMode.GRID,
                    sortSpec = SortSpec(),
                    themeMode = ThemeMode.LIGHT,
                    selectionMode = false,
                    selectedCount = 0,
                    onToggleLayout = {},
                    onSelectSortField = {},
                    onToggleSortDirection = {},
                    onCycleTheme = {},
                    onSearchClick = {},
                    onClearSelection = {},
                    onSelectAll = {},
                    onShareSelected = {},
                )
                TimelineScreen(
                    uiState = TimelineUiState(accessState = MediaAccessState.DENIED),
                    onRequestPermissions = {},
                    onSetColumns = {},
                    onItemClick = { _, _ -> },
                    onToggleSelection = {},
                    onRangeSelection = { _, _, _, _ -> },
                    modifier = Modifier.weight(1f),
                )
            }
            FloatingDock(
                selected = GalleryDestination.TIMELINE,
                visible = true,
                onSelect = {},
                onSearchClick = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Preview(name = "Collections_Dark_Aurora", widthDp = 412, heightDp = 892)
@Composable
private fun PreviewCollectionsDark() {
    GalleryTheme(settings = RustGlassSettings(themeMode = ThemeMode.DARK, wallpaper = RustGlassWallpaper.AURORA)) {
        Box(Modifier.fillMaxSize()) {
            RustGlassBackdrop()
            Column(Modifier.fillMaxSize()) {
                TimelineTopHeader(
                    title = "Collections",
                    itemCount = 0,
                    layoutMode = TimelineLayoutMode.GRID,
                    sortSpec = SortSpec(),
                    themeMode = ThemeMode.DARK,
                    selectionMode = false,
                    selectedCount = 0,
                    showTimelineControls = false,
                    onToggleLayout = {},
                    onSelectSortField = {},
                    onToggleSortDirection = {},
                    onCycleTheme = {},
                    onSearchClick = {},
                    onClearSelection = {},
                    onSelectAll = {},
                    onShareSelected = {},
                )
                CollectionsScreen(
                    snapshot = CollectionsSnapshot(
                        smart = listOf(
                            CollectionSummary(CollectionId.Favorites, "Favorites", 128, null),
                            CollectionSummary(CollectionId.Videos, "Videos", 42, null),
                            CollectionSummary(CollectionId.Screenshots, "Screenshots", 86, null),
                            CollectionSummary(CollectionId.Trash, "Trash", 7, null, subtitle = "30 days"),
                        ),
                    ),
                    onOpenCollection = {},
                    onCreateAlbum = {},
                    modifier = Modifier.weight(1f),
                )
            }
            FloatingDock(
                selected = GalleryDestination.COLLECTIONS,
                visible = true,
                onSelect = {},
                onSearchClick = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Preview(name = "Studio_Light_Dunes", widthDp = 412, heightDp = 892)
@Composable
private fun PreviewStudioLight() {
    GalleryTheme(settings = RustGlassSettings(themeMode = ThemeMode.LIGHT, wallpaper = RustGlassWallpaper.DUNES)) {
        Box(Modifier.fillMaxSize()) {
            RustGlassBackdrop()
            Column(Modifier.fillMaxSize()) {
                TimelineTopHeader(
                    title = "Studio",
                    itemCount = 0,
                    layoutMode = TimelineLayoutMode.GRID,
                    sortSpec = SortSpec(),
                    themeMode = ThemeMode.LIGHT,
                    selectionMode = false,
                    selectedCount = 0,
                    showTimelineControls = false,
                    onToggleLayout = {},
                    onSelectSortField = {},
                    onToggleSortDirection = {},
                    onCycleTheme = {},
                    onSearchClick = {},
                    onClearSelection = {},
                    onSelectAll = {},
                    onShareSelected = {},
                )
                StudioScreen(
                    availablePhotos = emptyList(),
                    onExported = { _, _ -> },
                    modifier = Modifier.weight(1f),
                )
            }
            FloatingDock(
                selected = GalleryDestination.STUDIO,
                visible = true,
                onSelect = {},
                onSearchClick = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Preview(name = "Collections_OLED_Black_Default", widthDp = 412, heightDp = 892)
@Composable
private fun PreviewCollectionsOledDefault() {
    GalleryTheme(settings = RustGlassSettings(themeMode = ThemeMode.DARK, wallpaper = RustGlassWallpaper.DEFAULT)) {
        Box(Modifier.fillMaxSize()) {
            RustGlassBackdrop()
            Column(Modifier.fillMaxSize()) {
                TimelineTopHeader(
                    title = "Collections",
                    itemCount = 0,
                    layoutMode = TimelineLayoutMode.GRID,
                    sortSpec = SortSpec(),
                    themeMode = ThemeMode.DARK,
                    selectionMode = false,
                    selectedCount = 0,
                    showTimelineControls = false,
                    onToggleLayout = {},
                    onSelectSortField = {},
                    onToggleSortDirection = {},
                    onCycleTheme = {},
                    onSearchClick = {},
                    onClearSelection = {},
                    onSelectAll = {},
                    onShareSelected = {},
                )
                CollectionsScreen(
                    snapshot = CollectionsSnapshot(
                        smart = listOf(
                            CollectionSummary(CollectionId.Favorites, "Favorites", 128, null),
                            CollectionSummary(CollectionId.Videos, "Videos", 42, null),
                            CollectionSummary(CollectionId.Screenshots, "Screenshots", 86, null),
                            CollectionSummary(CollectionId.Trash, "Trash", 7, null, subtitle = "30 days"),
                        ),
                    ),
                    onOpenCollection = {},
                    onCreateAlbum = {},
                    modifier = Modifier.weight(1f),
                )
            }
            FloatingDock(
                selected = GalleryDestination.COLLECTIONS,
                visible = true,
                onSelect = {},
                onSearchClick = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Preview(name = "Collections_Light_Default", widthDp = 412, heightDp = 892)
@Composable
private fun PreviewCollectionsLightDefault() {
    GalleryTheme(settings = RustGlassSettings(themeMode = ThemeMode.LIGHT, wallpaper = RustGlassWallpaper.DEFAULT)) {
        Box(Modifier.fillMaxSize()) {
            RustGlassBackdrop()
            Column(Modifier.fillMaxSize()) {
                TimelineTopHeader(
                    title = "Collections",
                    itemCount = 0,
                    layoutMode = TimelineLayoutMode.GRID,
                    sortSpec = SortSpec(),
                    themeMode = ThemeMode.LIGHT,
                    selectionMode = false,
                    selectedCount = 0,
                    showTimelineControls = false,
                    onToggleLayout = {},
                    onSelectSortField = {},
                    onToggleSortDirection = {},
                    onCycleTheme = {},
                    onSearchClick = {},
                    onClearSelection = {},
                    onSelectAll = {},
                    onShareSelected = {},
                )
                CollectionsScreen(
                    snapshot = CollectionsSnapshot(
                        isLoading = false,
                        smart = listOf(
                            CollectionSummary(CollectionId.Favorites, "Favorites", 128, null),
                            CollectionSummary(CollectionId.Videos, "Videos", 42, null),
                            CollectionSummary(CollectionId.Screenshots, "Screenshots", 86, null),
                            CollectionSummary(CollectionId.Trash, "Trash", 7, null, subtitle = "30 days"),
                        ),
                    ),
                    onOpenCollection = {},
                    onCreateAlbum = {},
                    modifier = Modifier.weight(1f),
                )
            }
            FloatingDock(
                selected = GalleryDestination.COLLECTIONS,
                visible = true,
                onSelect = {},
                onSearchClick = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Preview(name = "Selection_Bottom_Pill_Dark", widthDp = 412, heightDp = 892)
@Composable
private fun PreviewSelectionPillDark() {
    GalleryTheme(settings = RustGlassSettings(themeMode = ThemeMode.DARK, wallpaper = RustGlassWallpaper.DEFAULT)) {
        Box(Modifier.fillMaxSize()) {
            RustGlassBackdrop()
            TimelineTopHeader(
                title = "Gallery",
                itemCount = 0,
                layoutMode = TimelineLayoutMode.GRID,
                sortSpec = SortSpec(),
                themeMode = ThemeMode.DARK,
                selectionMode = true,
                selectedCount = 3,
                onToggleLayout = {},
                onSelectSortField = {},
                onToggleSortDirection = {},
                onCycleTheme = {},
                onSearchClick = {},
                onClearSelection = {},
                onSelectAll = {},
                onShareSelected = {},
                modifier = Modifier.align(Alignment.TopCenter),
            )
            FloatingDock(
                selected = GalleryDestination.TIMELINE,
                visible = true,
                selectionMode = true,
                onSelect = {},
                onClearSelection = {},
                onShareSelected = {},
                onFavoriteSelected = {},
                onDeleteSelected = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Preview(name = "Selection_Bottom_Pill_Light", widthDp = 412, heightDp = 892)
@Composable
private fun PreviewSelectionPillLight() {
    GalleryTheme(settings = RustGlassSettings(themeMode = ThemeMode.LIGHT, wallpaper = RustGlassWallpaper.DEFAULT)) {
        Box(Modifier.fillMaxSize()) {
            RustGlassBackdrop()
            TimelineTopHeader(
                title = "Gallery",
                itemCount = 0,
                layoutMode = TimelineLayoutMode.GRID,
                sortSpec = SortSpec(),
                themeMode = ThemeMode.LIGHT,
                selectionMode = true,
                selectedCount = 3,
                onToggleLayout = {},
                onSelectSortField = {},
                onToggleSortDirection = {},
                onCycleTheme = {},
                onSearchClick = {},
                onClearSelection = {},
                onSelectAll = {},
                onShareSelected = {},
                modifier = Modifier.align(Alignment.TopCenter),
            )
            FloatingDock(
                selected = GalleryDestination.TIMELINE,
                visible = true,
                selectionMode = true,
                onSelect = {},
                onClearSelection = {},
                onShareSelected = {},
                onFavoriteSelected = {},
                onDeleteSelected = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
            )
        }
    }
}
