package com.gallery.app.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gallery.app.core.designsystem.liquidGlass
import com.gallery.app.core.designsystem.rememberIsDarkTheme
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.domain.model.MediaItem

@Composable
fun SearchScreen(
    allItems: List<MediaItem>,
    recentQueries: List<String>,
    albumNamesByMediaId: Map<Long, List<String>>,
    onBack: () -> Unit,
    onSubmitQuery: (String) -> Unit,
    onResultClick: (List<MediaItem>, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = rememberIsDarkTheme()
    var query by remember { mutableStateOf("") }
    var activeChip by remember { mutableStateOf(SearchFilterChip.ALL) }

    BackHandler { onBack() }

    val results = remember(allItems, query, activeChip, albumNamesByMediaId) {
        SearchEngine.search(
            items = allItems,
            query = query,
            chip = activeChip,
            albumNamesByMediaId = albumNamesByMediaId,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // Liquid-glass search input pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .height(50.dp)
                .liquidGlass(CircleShape, isDark = isDark, elevation = 10.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(GalleryIcons.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search photos, folders, dates, albums…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clickable { query = "" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(GalleryIcons.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                }
            }
        }

        // Quick filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchFilterChip.entries.forEach { chip ->
                FilterChip(
                    selected = activeChip == chip,
                    onClick = { activeChip = chip },
                    label = { Text(chip.label) },
                )
            }
        }

        // Recent searches
        if (query.isEmpty() && recentQueries.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    GalleryIcons.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                recentQueries.forEach { recent ->
                    FilterChip(
                        selected = false,
                        onClick = { query = recent },
                        label = { Text(recent) },
                    )
                }
            }
        }

        if (results.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No matching media",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
                modifier = Modifier.weight(1f),
            ) {
                itemsIndexed(items = results, key = { _, item -> item.id }) { idx, item ->
                    AsyncImage(
                        model = item.contentUri,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .aspectRatio(1f)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable {
                                if (query.isNotBlank()) onSubmitQuery(query.trim())
                                onResultClick(results, idx)
                            },
                    )
                }
            }
        }
    }
}
