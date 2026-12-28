package com.gallery.app.data.mediastore

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.gallery.app.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext

/**
 * Low-overhead MediaStore reader that always executes on Dispatchers.IO.
 * Handles Scoped Storage API 29 through 37 safely.
 */
class MediaStoreDataSource(
    context: Context,
) {
    private val contentResolver: ContentResolver = context.contentResolver
    private val filesUri = MediaStore.Files.getContentUri("external")

    @OptIn(FlowPreview::class)
    fun observeChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        try {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                observer,
            )
            contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                observer,
            )
        } catch (_: SecurityException) {
            // Permission may not be granted yet.
        }
        awaitClose {
            try {
                contentResolver.unregisterContentObserver(observer)
            } catch (_: Throwable) {
            }
        }
    }.debounce(280L)

    suspend fun queryAllMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        val hasApi30 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val projectionList = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.MediaColumns.DURATION,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        if (hasApi30) {
            projectionList.add(MediaStore.MediaColumns.IS_FAVORITE)
            projectionList.add(MediaStore.MediaColumns.IS_TRASHED)
            projectionList.add(MediaStore.MediaColumns.DATE_EXPIRES)
        }

        val selection = buildString {
            append("(")
            append(MediaStore.Files.FileColumns.MEDIA_TYPE)
            append(" = ? OR ")
            append(MediaStore.Files.FileColumns.MEDIA_TYPE)
            append(" = ?)")
            if (hasApi30) {
                append(" AND ")
                append(MediaStore.MediaColumns.IS_PENDING)
                append(" = 0")
                append(" AND ")
                append(MediaStore.MediaColumns.IS_TRASHED)
                append(" = 0")
            }
        }
        val selectionArgs = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
        )

        var items = ArrayList<MediaItem>(512)
        val cursor = try {
            if (hasApi30) {
                val args = Bundle().apply {
                    putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                    putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
                    putStringArray(
                        ContentResolver.QUERY_ARG_SORT_COLUMNS,
                        arrayOf(MediaStore.MediaColumns.DATE_TAKEN, MediaStore.MediaColumns.DATE_ADDED),
                    )
                    putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
                }
                contentResolver.query(filesUri, projectionList.toTypedArray(), args, null)
            } else {
                contentResolver.query(
                    filesUri,
                    projectionList.toTypedArray(),
                    selection,
                    selectionArgs,
                    "${MediaStore.MediaColumns.DATE_TAKEN} DESC, ${MediaStore.MediaColumns.DATE_ADDED} DESC",
                )
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }

        cursor?.use { c ->
            if (c.count > items.size) {
                items = ArrayList(c.count)
            }
            val idIdx = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val mimeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
            val typeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val durIdx = c.getColumnIndex(MediaStore.MediaColumns.DURATION)
            val takenIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val addedIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
            val modIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val sizeIdx = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val widthIdx = c.getColumnIndex(MediaStore.MediaColumns.WIDTH)
            val heightIdx = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
            val bucketIdIdx = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
            val bucketNameIdx = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val relPathIdx = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val favIdx = if (hasApi30) c.getColumnIndex(MediaStore.MediaColumns.IS_FAVORITE) else -1
            val trashIdx = if (hasApi30) c.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED) else -1

            while (c.moveToNext()) {
                val id = c.getLong(idIdx)
                val mediaType = if (typeIdx >= 0) c.getInt(typeIdx) else MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
                val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val baseUri = if (isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val contentUri = ContentUris.withAppendedId(baseUri, id).toString()

                val dateTaken = if (takenIdx >= 0 && !c.isNull(takenIdx)) c.getLong(takenIdx) else 0L
                val dateAdded = if (addedIdx >= 0 && !c.isNull(addedIdx)) c.getLong(addedIdx) else 0L
                val dateModified = if (modIdx >= 0 && !c.isNull(modIdx)) c.getLong(modIdx) else 0L
                val effectiveTaken = when {
                    dateTaken > 0L -> dateTaken
                    dateModified > 0L -> dateModified * 1000L
                    else -> dateAdded * 1000L
                }

                items.add(
                    MediaItem(
                        id = id,
                        contentUri = contentUri,
                        displayName = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else "",
                        mimeType = if (mimeIdx >= 0) c.getString(mimeIdx).orEmpty() else if (isVideo) "video/*" else "image/*",
                        isVideo = isVideo,
                        durationMs = if (isVideo && durIdx >= 0 && !c.isNull(durIdx)) c.getLong(durIdx) else 0L,
                        dateTakenMs = effectiveTaken,
                        dateAddedSec = dateAdded,
                        sizeBytes = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L,
                        width = if (widthIdx >= 0 && !c.isNull(widthIdx)) c.getInt(widthIdx) else 0,
                        height = if (heightIdx >= 0 && !c.isNull(heightIdx)) c.getInt(heightIdx) else 0,
                        bucketId = if (bucketIdIdx >= 0 && !c.isNull(bucketIdIdx)) c.getLong(bucketIdIdx) else 0L,
                        bucketName = if (bucketNameIdx >= 0) c.getString(bucketNameIdx).orEmpty().ifBlank { "Internal" } else "Internal",
                        relativePath = if (relPathIdx >= 0) c.getString(relPathIdx).orEmpty() else "",
                        isFavorite = favIdx >= 0 && !c.isNull(favIdx) && c.getInt(favIdx) == 1,
                        isTrashed = trashIdx >= 0 && !c.isNull(trashIdx) && c.getInt(trashIdx) == 1,
                    ),
                )
            }
        }
        items
    }

    /**
     * Queries trashed media on API 30+ (IS_TRASHED = 1) including DATE_EXPIRES for 30-day badge.
     */
    suspend fun queryTrashedMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@withContext emptyList()
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.MediaColumns.DURATION,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.DATE_EXPIRES,
        )
        val selection = "(${MediaStore.Files.FileColumns.MEDIA_TYPE} = ? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?) AND ${MediaStore.MediaColumns.IS_TRASHED} = 1"
        val selectionArgs = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
        )
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.MediaColumns.DATE_EXPIRES))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
        }
        var items = ArrayList<MediaItem>()
        val cursor = try {
            contentResolver.query(filesUri, projection, args, null)
        } catch (_: Throwable) {
            return@withContext emptyList()
        }
        cursor?.use { c ->
            if (c.count > 0) {
                items = ArrayList(c.count)
            }
            val idIdx = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val mimeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
            val typeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val durIdx = c.getColumnIndex(MediaStore.MediaColumns.DURATION)
            val takenIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val addedIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
            val sizeIdx = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val widthIdx = c.getColumnIndex(MediaStore.MediaColumns.WIDTH)
            val heightIdx = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
            val bucketIdIdx = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
            val bucketNameIdx = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val relPathIdx = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val expiresIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES)

            while (c.moveToNext()) {
                val id = c.getLong(idIdx)
                val isVideo = typeIdx >= 0 && c.getInt(typeIdx) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val baseUri = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val expiresSec = if (expiresIdx >= 0 && !c.isNull(expiresIdx)) c.getLong(expiresIdx) else 0L
                val expiresMs = if (expiresSec > 0L) expiresSec * 1000L else System.currentTimeMillis() + MediaStoreOps.TRASH_RETENTION_MS
                items.add(
                    MediaItem(
                        id = id,
                        contentUri = ContentUris.withAppendedId(baseUri, id).toString(),
                        displayName = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else "",
                        mimeType = if (mimeIdx >= 0) c.getString(mimeIdx).orEmpty() else if (isVideo) "video/*" else "image/*",
                        isVideo = isVideo,
                        durationMs = if (isVideo && durIdx >= 0 && !c.isNull(durIdx)) c.getLong(durIdx) else 0L,
                        dateTakenMs = if (takenIdx >= 0 && !c.isNull(takenIdx)) c.getLong(takenIdx) else 0L,
                        dateAddedSec = if (addedIdx >= 0 && !c.isNull(addedIdx)) c.getLong(addedIdx) else 0L,
                        sizeBytes = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L,
                        width = if (widthIdx >= 0 && !c.isNull(widthIdx)) c.getInt(widthIdx) else 0,
                        height = if (heightIdx >= 0 && !c.isNull(heightIdx)) c.getInt(heightIdx) else 0,
                        bucketId = if (bucketIdIdx >= 0 && !c.isNull(bucketIdIdx)) c.getLong(bucketIdIdx) else 0L,
                        bucketName = if (bucketNameIdx >= 0) c.getString(bucketNameIdx).orEmpty().ifBlank { "Trash" } else "Trash",
                        relativePath = if (relPathIdx >= 0) c.getString(relPathIdx).orEmpty() else "",
                        isTrashed = true,
                        dateTrashedMs = expiresMs,
                    ),
                )
            }
        }
        items
    }
}
