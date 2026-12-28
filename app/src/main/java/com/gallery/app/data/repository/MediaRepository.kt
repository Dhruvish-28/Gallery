package com.gallery.app.data.repository

import android.os.Build
import com.gallery.app.data.db.GalleryMetaDao
import com.gallery.app.data.mediastore.MediaStoreDataSource
import com.gallery.app.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class MediaRepository(
    private val mediaStoreDataSource: MediaStoreDataSource,
    private val metaDao: GalleryMetaDao,
) {
    fun observeActiveMedia(): Flow<List<MediaItem>> {
        val mediaStoreFlow = mediaStoreDataSource.observeChanges()
            .onStart { emit(Unit) }
            .map { mediaStoreDataSource.queryAllMedia() }
            .flowOn(Dispatchers.IO)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            mediaStoreFlow
        } else {
            combine(
                mediaStoreFlow,
                metaDao.observeFavoriteIds(),
                metaDao.observeTrashedIds(),
            ) { items, favoriteIds, trashedIds ->
                val favSet = favoriteIds.toHashSet()
                val trashSet = trashedIds.toHashSet()
                items.asSequence()
                    .filterNot { it.id in trashSet }
                    .map { item ->
                        if (item.id in favSet) item.copy(isFavorite = true) else item
                    }
                    .toList()
            }.flowOn(Dispatchers.IO)
        }
    }
}
