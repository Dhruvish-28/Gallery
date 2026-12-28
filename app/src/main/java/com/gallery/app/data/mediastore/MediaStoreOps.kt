package com.gallery.app.data.mediastore

import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.exifinterface.media.ExifInterface
import com.gallery.app.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.Locale

@Immutable
data class MediaDetails(
    val displayName: String,
    val resolution: String,
    val megapixels: String?,
    val formattedSize: String,
    val mimeType: String,
    val folderName: String,
    val relativePath: String,
    val dateTakenFormatted: String,
    val durationFormatted: String?,
    val camera: String?,
    val exposureSummary: String?,
    val location: String?,
)

@Immutable
data class MoveMediaResult(
    val movedItems: List<MediaItem>,
    val failedItems: List<MediaItem>,
)

object MediaStoreOps {
    const val TRASH_RETENTION_DAYS = 30L
    const val TRASH_RETENTION_MS = TRASH_RETENTION_DAYS * 24L * 60L * 60L * 1000L

    fun normalizeTargetRelativePath(rawPath: String, isVideo: Boolean): String {
        val clean = rawPath.replace('\\', '/').trim().trim('/')
        if (clean.isEmpty()) return if (isVideo) "Movies/Gallery/" else "Pictures/Gallery/"
        return "$clean/"
    }

    fun buildUniqueCopyName(displayName: String, suffix: Long = System.currentTimeMillis() % 100_000L): String {
        val safe = displayName.trim().ifEmpty { "media" }
        val dot = safe.lastIndexOf('.')
        return if (dot > 0 && dot < safe.lastIndex) {
            "${safe.substring(0, dot)}_copy_$suffix${safe.substring(dot)}"
        } else {
            "${safe}_copy_$suffix"
        }
    }

    /**
     * Copies selected media files into any device folder path via MediaStore (API 29+).
     * Returns count of files successfully copied.
     */
    suspend fun copyMediaToFolder(
        context: Context,
        items: List<MediaItem>,
        targetRelativePath: String,
    ): Int = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext 0
        val resolver = context.contentResolver
        var copied = 0
        for (item in items) {
            val relPath = normalizeTargetRelativePath(targetRelativePath, item.isVideo)
            val collection = if (item.isVideo) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
            }
            val newName = buildUniqueCopyName(item.displayName, System.currentTimeMillis() % 100_000L + copied)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
                put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType.ifBlank { if (item.isVideo) "video/mp4" else "image/jpeg" })
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            var destUri: Uri? = null
            try {
                destUri = resolver.insert(collection, values) ?: continue
                resolver.openInputStream(Uri.parse(item.contentUri))?.use { input ->
                    resolver.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    } ?: error("Null output stream")
                } ?: error("Null input stream")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(destUri, done, null, null)
                }
                copied++
            } catch (_: Throwable) {
                destUri?.let {
                    try {
                        resolver.delete(it, null, null)
                    } catch (_: Throwable) {
                    }
                }
            }
        }
        copied
    }

    /**
     * Moves media files into any device folder path by updating MediaStore RELATIVE_PATH.
     * Falls back gracefully by returning any items blocked by Scoped Storage in failedItems.
     */
    suspend fun moveMediaToFolder(
        context: Context,
        items: List<MediaItem>,
        targetRelativePath: String,
    ): MoveMediaResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext MoveMediaResult(emptyList(), emptyList())
        val resolver = context.contentResolver
        val moved = ArrayList<MediaItem>(items.size)
        val failed = ArrayList<MediaItem>()
        for (item in items) {
            val relPath = normalizeTargetRelativePath(targetRelativePath, item.isVideo)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
            }
            try {
                val rows = resolver.update(Uri.parse(item.contentUri), values, null, null)
                if (rows > 0) moved.add(item) else failed.add(item)
            } catch (_: Throwable) {
                failed.add(item)
            }
        }
        MoveMediaResult(moved, failed)
    }

    fun createFavoriteIntentSender(
        context: Context,
        items: List<MediaItem>,
        favorite: Boolean,
    ): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || items.isEmpty()) return null
        val uris = items.map { Uri.parse(it.contentUri) }
        return MediaStore.createFavoriteRequest(context.contentResolver, uris, favorite).intentSender
    }

    fun createTrashIntentSender(
        context: Context,
        items: List<MediaItem>,
        trashed: Boolean,
    ): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || items.isEmpty()) return null
        val uris = items.map { Uri.parse(it.contentUri) }
        return MediaStore.createTrashRequest(context.contentResolver, uris, trashed).intentSender
    }

    /**
     * Moves items to or from the system Trash without a confirmation dialog when Android 12+
     * `MANAGE_MEDIA` is granted. Returns the items successfully updated, or empty list if the
     * caller should fall back to [createTrashIntentSender].
     */
    suspend fun trashWithoutDialog(
        context: Context,
        items: List<MediaItem>,
        trashed: Boolean,
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        if (items.isEmpty() || !MediaPermissions.canManageMedia(context)) return@withContext emptyList()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@withContext emptyList()
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.IS_TRASHED, if (trashed) 1 else 0)
        }
        val updated = ArrayList<MediaItem>(items.size)
        for (item in items) {
            try {
                val rows = context.contentResolver.update(Uri.parse(item.contentUri), values, null, null)
                if (rows > 0) updated.add(item)
            } catch (_: Throwable) {
                // Caller will fall back to standard createTrashRequest confirmation for failed items.
            }
        }
        updated
    }

    fun createDeleteIntentSender(
        context: Context,
        items: List<MediaItem>,
    ): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || items.isEmpty()) return null
        val uris = items.map { Uri.parse(it.contentUri) }
        return MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    suspend fun readDetails(context: Context, item: MediaItem): MediaDetails = withContext(Dispatchers.IO) {
        var camera: String? = null
        var exposureSummary: String? = null
        var location: String? = null

        if (!item.isVideo) {
            var stream: InputStream? = null
            try {
                stream = context.contentResolver.openInputStream(Uri.parse(item.contentUri))
                if (stream != null) {
                    val exif = ExifInterface(stream)
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                    camera = when {
                        model.isNotEmpty() && make.isNotEmpty() && !model.startsWith(make, ignoreCase = true) -> "$make $model"
                        model.isNotEmpty() -> model
                        make.isNotEmpty() -> make
                        else -> null
                    }

                    val parts = mutableListOf<String>()
                    exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0)
                        .takeIf { it > 0 }
                        ?.let { parts.add(String.format(Locale.US, "ƒ/%.1f", it)) }
                    exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)
                        ?.toDoubleOrNull()
                        ?.takeIf { it > 0 }
                        ?.let { sec ->
                            parts.add(
                                if (sec >= 1.0) String.format(Locale.US, "%.1fs", sec)
                                else "1/${(1.0 / sec).toInt()}s",
                            )
                        }
                    exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { parts.add("ISO $it") }
                    exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                        .takeIf { it > 0 }
                        ?.let { parts.add(String.format(Locale.US, "%.0fmm", it)) }

                    if (parts.isNotEmpty()) {
                        exposureSummary = parts.joinToString("  •  ")
                    }

                    val latLong = exif.latLong
                    if (latLong != null) {
                        location = String.format(Locale.US, "%.4f, %.4f", latLong[0], latLong[1])
                    }
                }
            } catch (_: Throwable) {
                // EXIF unavailable or scoped location redacted; skip gracefully.
            } finally {
                try {
                    stream?.close()
                } catch (_: Throwable) {
                }
            }
        }

        val mp = if (item.width > 0 && item.height > 0) {
            val value = (item.width.toLong() * item.height.toLong()) / 1_000_000.0
            if (value >= 0.1) String.format(Locale.US, "%.1f MP", value) else null
        } else {
            null
        }

        val dateFmt = java.text.DateFormat.getDateTimeInstance(
            java.text.DateFormat.MEDIUM,
            java.text.DateFormat.SHORT,
        )
        MediaDetails(
            displayName = item.displayName,
            resolution = if (item.width > 0 && item.height > 0) "${item.width} × ${item.height}" else "Unknown",
            megapixels = mp,
            formattedSize = formatBytes(item.sizeBytes),
            mimeType = item.mimeType,
            folderName = item.bucketName,
            relativePath = item.relativePath.ifBlank { item.bucketName },
            dateTakenFormatted = dateFmt.format(java.util.Date(item.effectiveDateMs)),
            durationFormatted = if (item.isVideo) item.formattedDuration else null,
            camera = camera,
            exposureSummary = exposureSummary,
            location = location,
        )
    }

    fun remainingTrashDays(expiresAtMs: Long, nowMs: Long = System.currentTimeMillis()): Int {
        val diff = expiresAtMs - nowMs
        if (diff <= 0L) return 0
        val dayMs = 24L * 60L * 60L * 1000L
        return ((diff + dayMs - 1L) / dayMs).toInt().coerceAtLeast(1)
    }
}
