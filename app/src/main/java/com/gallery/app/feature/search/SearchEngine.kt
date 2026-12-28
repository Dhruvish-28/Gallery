package com.gallery.app.feature.search

import com.gallery.app.data.repository.CollectionRepository
import com.gallery.app.domain.model.MediaItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SearchFilterChip(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    FAVORITES("Favorites"),
    SCREENSHOTS("Screenshots"),
    GIFS("GIFs"),
}

object SearchEngine {
    private val dateTextFormat = SimpleDateFormat("MMMM yyyy MMM d", Locale.US)

    fun search(
        items: List<MediaItem>,
        query: String,
        chip: SearchFilterChip = SearchFilterChip.ALL,
        albumNamesByMediaId: Map<Long, List<String>> = emptyMap(),
    ): List<MediaItem> {
        val tokens = query.trim().lowercase(Locale.ROOT)
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

        return items.filter { item ->
            val passesChip = when (chip) {
                SearchFilterChip.ALL -> true
                SearchFilterChip.PHOTOS -> !item.isVideo
                SearchFilterChip.VIDEOS -> item.isVideo
                SearchFilterChip.FAVORITES -> item.isFavorite
                SearchFilterChip.SCREENSHOTS -> CollectionRepository.isScreenshot(item)
                SearchFilterChip.GIFS -> item.mimeType.equals("image/gif", ignoreCase = true) ||
                    item.displayName.endsWith(".gif", ignoreCase = true)
            }
            if (!passesChip) return@filter false
            if (tokens.isEmpty()) return@filter true

            val typeText = if (item.isVideo) "video movie clip" else "photo image picture"
            val screenshotText = if (CollectionRepository.isScreenshot(item)) "screenshot capture" else ""
            val favText = if (item.isFavorite) "favorite starred saved" else ""
            val gifText = if (item.mimeType.equals("image/gif", ignoreCase = true)) "gif animation" else ""
            val dateText = dateTextFormat.format(Date(item.effectiveDateMs)).lowercase(Locale.ROOT)
            val albumsText = albumNamesByMediaId[item.id]?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()

            val haystack = buildString {
                append(item.displayName.lowercase(Locale.ROOT)).append(' ')
                append(item.bucketName.lowercase(Locale.ROOT)).append(' ')
                append(item.relativePath.lowercase(Locale.ROOT)).append(' ')
                append(typeText).append(' ')
                append(screenshotText).append(' ')
                append(favText).append(' ')
                append(gifText).append(' ')
                append(dateText).append(' ')
                append(albumsText)
            }

            tokens.all { token -> haystack.contains(token) }
        }
    }
}
