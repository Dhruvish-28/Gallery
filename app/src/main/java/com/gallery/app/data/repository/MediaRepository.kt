package com.gallery.app.data.repository

import android.content.Context
import android.os.Build
import com.gallery.app.data.db.GalleryMetaDao
import com.gallery.app.data.mediastore.MediaPermissions
import com.gallery.app.data.mediastore.MediaStoreDataSource
import com.gallery.app.domain.model.MediaAccessState
import com.gallery.app.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

class MediaRepository(
    private val mediaStoreDataSource: MediaStoreDataSource,
    private val metaDao: GalleryMetaDao,
) {
    @Volatile
    private var cachedSnapshot: List<MediaItem> = emptyList()

    /**
     * Pre-warms MediaStore scan in the background during Application.onCreate so Timeline and
     * Collections display immediately on cold launch when permission is already granted.
     */
    suspend fun prewarmIfPermitted(context: Context) = withContext(Dispatchers.IO) {
        val state = MediaPermissions.checkAccessState(context)
        if (state == MediaAccessState.GRANTED_FULL || state == MediaAccessState.GRANTED_PARTIAL) {
            val loaded = mediaStoreDataSource.queryAllMedia()
            if (loaded.isNotEmpty()) {
                cachedSnapshot = loaded
            }
        }
    }

    fun observeActiveMedia(): Flow<List<MediaItem>> {
        val mediaStoreFlow = mediaStoreDataSource.observeChanges()
            .onStart { emit(Unit) }
            .map {
                val fresh = mediaStoreDataSource.queryAllMedia()
                cachedSnapshot = fresh
                fresh
            }
            .onStart {
                val warm = cachedSnapshot
                if (warm.isNotEmpty()) emit(warm)
            }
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
