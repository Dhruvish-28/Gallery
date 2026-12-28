package com.gallery.app.data.repository

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Immutable
import com.gallery.app.data.db.AlbumEntity
import com.gallery.app.data.db.AlbumItemCrossRef
import com.gallery.app.data.db.FavoriteFallbackEntity
import com.gallery.app.data.db.GalleryMetaDao
import com.gallery.app.data.db.TrashFallbackEntity
import com.gallery.app.data.mediastore.MediaStoreDataSource
import com.gallery.app.data.mediastore.MediaStoreOps
import com.gallery.app.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import java.io.File

@Immutable
sealed interface CollectionId {
    data object Favorites : CollectionId
    data object Videos : CollectionId
    data object Camera : CollectionId
    data object Screenshots : CollectionId
    data object WhatsApp : CollectionId
    data object Trash : CollectionId
    data class Folder(val bucketId: Long, val name: String) : CollectionId
    data class CustomAlbum(val albumId: Long, val name: String) : CollectionId
}

@Immutable
data class CollectionSummary(
    val id: CollectionId,
    val title: String,
    val count: Int,
    val coverUri: String?,
    val subtitle: String? = null,
    val relativePath: String? = null,
)

@Immutable
data class CollectionsSnapshot(
    val isLoading: Boolean = true,
    val smart: List<CollectionSummary> = emptyList(),
    val folders: List<CollectionSummary> = emptyList(),
    val albums: List<CollectionSummary> = emptyList(),
    val albumMediaMap: Map<Long, Set<Long>> = emptyMap(),
    val trashedItems: List<MediaItem> = emptyList(),
)

class CollectionRepository(
    private val context: Context,
    private val mediaStoreDataSource: MediaStoreDataSource,
    private val metaDao: GalleryMetaDao,
) {
    private val trashDir: File by lazy { File(context.filesDir, "gallery_trash").apply { mkdirs() } }

    fun observeCollections(activeMedia: Flow<List<MediaItem>>): Flow<CollectionsSnapshot> {
        val trashedMediaFlow: Flow<List<MediaItem>> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            mediaStoreDataSource.observeChanges()
                .onStart { emit(Unit) }
                .map { mediaStoreDataSource.queryTrashedMedia() }
                .onStart { emit(emptyList()) } // Don't block Collections render on initial trash scan
                .flowOn(Dispatchers.IO)
        } else {
            metaDao.observeTrashEntries().map { entries ->
                entries.map { entry ->
                    MediaItem(
                        id = entry.mediaId,
                        contentUri = File(entry.trashFilePath).takeIf { it.exists() }?.toURI()?.toString()
                            ?: entry.originalPath,
                        displayName = entry.displayName,
                        mimeType = entry.mimeType,
                        isVideo = entry.isVideo,
                        durationMs = 0L,
                        dateTakenMs = entry.trashedAtMs,
                        dateAddedSec = entry.trashedAtMs / 1000L,
                        sizeBytes = entry.sizeBytes,
                        width = 0,
                        height = 0,
                        bucketId = -99L,
                        bucketName = "Trash",
                        relativePath = entry.originalPath,
                        isTrashed = true,
                        dateTrashedMs = entry.expiresAtMs,
                    )
                }
            }
        }

        return combine(
            activeMedia,
            metaDao.observeAlbums(),
            metaDao.observeAllAlbumCrossRefs(),
            trashedMediaFlow,
        ) { items, albums, crossRefs, trashed ->
            val favorites = items.filter { it.isFavorite }
            val videos = items.filter { it.isVideo }
            val screenshots = items.filter { isScreenshot(it) }

            val smart = listOf(
                CollectionSummary(
                    id = CollectionId.Favorites,
                    title = "Favorites",
                    count = favorites.size,
                    coverUri = favorites.firstOrNull()?.contentUri,
                ),
                CollectionSummary(
                    id = CollectionId.Videos,
                    title = "Videos",
                    count = videos.size,
                    coverUri = videos.firstOrNull()?.contentUri,
                ),
                CollectionSummary(
                    id = CollectionId.Screenshots,
                    title = "Screenshots",
                    count = screenshots.size,
                    coverUri = screenshots.firstOrNull()?.contentUri,
                ),
                CollectionSummary(
                    id = CollectionId.Trash,
                    title = "Trash",
                    count = trashed.size,
                    coverUri = trashed.firstOrNull()?.contentUri,
                    subtitle = "30 days",
                ),
            )

            val folders = CollectionRepository.buildPinnedAndOtherFolders(items)

            val refsByAlbum = crossRefs.groupBy({ it.albumId }, { it.mediaId })
                .mapValues { (_, ids) -> ids.toSet() }
            val itemsById = items.associateBy { it.id }

            val albumSummaries = albums.map { album ->
                val ids = refsByAlbum[album.id].orEmpty()
                val members = ids.mapNotNull { itemsById[it] }
                val cover = album.coverMediaId?.let { itemsById[it]?.contentUri }
                    ?: members.firstOrNull()?.contentUri
                CollectionSummary(
                    id = CollectionId.CustomAlbum(album.id, album.name),
                    title = album.name,
                    count = members.size,
                    coverUri = cover,
                )
            }

            CollectionsSnapshot(
                isLoading = false,
                smart = smart,
                folders = folders,
                albums = albumSummaries,
                albumMediaMap = refsByAlbum,
                trashedItems = trashed,
            )
        }.flowOn(Dispatchers.Default)
    }

    suspend fun createAlbum(name: String): Long = withContext(Dispatchers.IO) {
        val clean = name.trim()
        if (clean.isEmpty()) return@withContext -1L
        metaDao.insertAlbum(AlbumEntity(name = clean, createdAtMs = System.currentTimeMillis()))
    }

    suspend fun renameAlbum(albumId: Long, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) metaDao.renameAlbum(albumId, clean)
    }

    suspend fun deleteAlbum(albumId: Long) = withContext(Dispatchers.IO) {
        metaDao.deleteAlbumItems(albumId)
        metaDao.deleteAlbum(albumId)
    }

    suspend fun addItemsToAlbum(albumId: Long, mediaIds: Collection<Long>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        metaDao.addItemsToAlbum(mediaIds.map { AlbumItemCrossRef(albumId, it, now) })
    }

    suspend fun removeItemFromAlbum(albumId: Long, mediaId: Long) = withContext(Dispatchers.IO) {
        metaDao.removeItemFromAlbum(albumId, mediaId)
    }

    suspend fun setFallbackFavorite(mediaId: Long, favorite: Boolean) = withContext(Dispatchers.IO) {
        if (favorite) {
            metaDao.setFavorite(FavoriteFallbackEntity(mediaId, System.currentTimeMillis()))
        } else {
            metaDao.removeFavorite(mediaId)
        }
    }

    suspend fun moveToFallbackTrash(item: MediaItem) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val stagedFile = File(trashDir, "${item.id}_${item.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
        metaDao.insertTrashEntry(
            TrashFallbackEntity(
                mediaId = item.id,
                originalPath = item.contentUri,
                trashFilePath = stagedFile.absolutePath,
                displayName = item.displayName,
                mimeType = item.mimeType,
                isVideo = item.isVideo,
                sizeBytes = item.sizeBytes,
                trashedAtMs = now,
                expiresAtMs = now + MediaStoreOps.TRASH_RETENTION_MS,
            ),
        )
    }

    suspend fun restoreFromFallbackTrash(mediaId: Long) = withContext(Dispatchers.IO) {
        metaDao.removeTrashEntry(mediaId)
    }

    suspend fun deleteFallbackTrashItem(mediaId: Long) = withContext(Dispatchers.IO) {
        metaDao.removeTrashEntry(mediaId)
    }

    suspend fun emptyFallbackTrash() = withContext(Dispatchers.IO) {
        metaDao.clearAllTrashEntries()
        trashDir.listFiles()?.forEach { it.delete() }
    }

    suspend fun purgeExpiredTrashEntries(): Int = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val expired = metaDao.getExpiredTrashEntries(now)
        expired.forEach { File(it.trashFilePath).delete() }
        metaDao.purgeExpiredTrash(now)
    }

    companion object {
        private fun normalizedPath(item: MediaItem): String {
            return item.relativePath.replace('\\', '/').lowercase().trim('/')
        }

        fun isCamera(item: MediaItem): Boolean {
            val path = normalizedPath(item)
            return path == "dcim/camera" ||
                path.startsWith("dcim/camera/") ||
                path.contains("/dcim/camera/") ||
                path.endsWith("/dcim/camera") ||
                (path.isEmpty() && item.bucketName.equals("Camera", ignoreCase = true))
        }

        fun isScreenshot(item: MediaItem): Boolean {
            val path = normalizedPath(item)
            val bucket = item.bucketName.lowercase()
            val name = item.displayName.lowercase()
            return path.contains("screenshots") ||
                path.contains("screenshot") ||
                bucket.contains("screenshot") ||
                name.startsWith("screenshot")
        }

        /**
         * Matches WhatsApp Images and WhatsApp Video by folder path (including Android 11+
         * scoped `Android/media/com.whatsapp/WhatsApp/Media/...` paths).
         */
        fun isWhatsApp(item: MediaItem): Boolean {
            val path = normalizedPath(item)
            return path.contains("whatsapp/media/whatsapp images") ||
                path.contains("whatsapp/media/whatsapp video") ||
                path.contains("whatsapp images") ||
                path.contains("whatsapp video") ||
                (path.isEmpty() && (
                    item.bucketName.equals("WhatsApp Images", ignoreCase = true) ||
                        item.bucketName.equals("WhatsApp Video", ignoreCase = true)
                    ))
        }

        /**
         * Pins Camera, Screenshots, and WhatsApp (combining Images + Video) in exact order,
         * hides any empty pinned album, and keeps all remaining folders sorted by count descending.
         */
        fun buildPinnedAndOtherFolders(items: List<MediaItem>): List<CollectionSummary> {
            if (items.isEmpty()) return emptyList()
            val camera = ArrayList<MediaItem>()
            val screenshots = ArrayList<MediaItem>()
            val whatsapp = ArrayList<MediaItem>()
            val others = ArrayList<MediaItem>()

            for (item in items) {
                when {
                    isCamera(item) -> camera.add(item)
                    isScreenshot(item) -> screenshots.add(item)
                    isWhatsApp(item) -> whatsapp.add(item)
                    else -> others.add(item)
                }
            }

            val result = ArrayList<CollectionSummary>()
            if (camera.isNotEmpty()) {
                result.add(
                    CollectionSummary(
                        id = CollectionId.Camera,
                        title = "Camera",
                        count = camera.size,
                        coverUri = camera.first().contentUri,
                        relativePath = camera.first().relativePath.ifBlank { "DCIM/Camera/" },
                    ),
                )
            }
            if (screenshots.isNotEmpty()) {
                result.add(
                    CollectionSummary(
                        id = CollectionId.Screenshots,
                        title = "Screenshots",
                        count = screenshots.size,
                        coverUri = screenshots.first().contentUri,
                        relativePath = screenshots.first().relativePath.ifBlank { "Pictures/Screenshots/" },
                    ),
                )
            }
            if (whatsapp.isNotEmpty()) {
                result.add(
                    CollectionSummary(
                        id = CollectionId.WhatsApp,
                        title = "WhatsApp",
                        count = whatsapp.size,
                        coverUri = whatsapp.first().contentUri,
                        relativePath = whatsapp.first().relativePath.ifBlank { "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/" },
                    ),
                )
            }

            val otherSummaries = others
                .groupBy { it.bucketId }
                .entries
                .map { (bucketId, list) ->
                    val first = list.first()
                    CollectionSummary(
                        id = CollectionId.Folder(bucketId, first.bucketName),
                        title = first.bucketName,
                        count = list.size,
                        coverUri = first.contentUri,
                        relativePath = first.relativePath.ifBlank { "Pictures/${first.bucketName}/" },
                    )
                }
                .sortedByDescending { it.count }

            result.addAll(otherSummaries)
            return result
        }
    }
}
