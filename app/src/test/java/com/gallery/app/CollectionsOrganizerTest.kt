package com.gallery.app

import com.gallery.app.data.repository.CollectionId
import com.gallery.app.data.repository.CollectionRepository
import com.gallery.app.domain.model.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Test

class CollectionsOrganizerTest {

    private fun item(
        id: Long,
        bucketId: Long,
        bucketName: String,
        relativePath: String,
        displayName: String = "IMG_$id.jpg",
        isVideo: Boolean = false,
    ) = MediaItem(
        id = id,
        contentUri = "content://media/external/images/media/$id",
        displayName = displayName,
        mimeType = if (isVideo) "video/mp4" else "image/jpeg",
        isVideo = isVideo,
        durationMs = if (isVideo) 5000L else 0L,
        dateTakenMs = 1_700_000_000_000L + id,
        dateAddedSec = 1_700_000_000L + id,
        sizeBytes = 2048L,
        width = 1080,
        height = 1920,
        bucketId = bucketId,
        bucketName = bucketName,
        relativePath = relativePath,
    )

    @Test
    fun pinsCameraScreenshotsWhatsAppByPathAndCombinesWhatsAppMedia() {
        val items = listOf(
            // Huge generic folder should still sort AFTER pinned albums
            item(1, 100, "Downloads", "Download/"),
            item(2, 100, "Downloads", "Download/"),
            item(3, 100, "Downloads", "Download/"),
            item(4, 100, "Downloads", "Download/"),
            // WhatsApp Images + WhatsApp Video under Android 11+ scoped path
            item(5, 200, "WhatsApp Images", "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/"),
            item(6, 201, "WhatsApp Video", "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video/", isVideo = true),
            // Screenshots
            item(7, 300, "RenamedCaptures", "Pictures/Screenshots/"),
            // Camera (renamed bucket, matched strictly by path!)
            item(8, 400, "MyPhotos", "DCIM/Camera/"),
            // Smaller other folder
            item(9, 500, "Telegram", "Pictures/Telegram/"),
        )

        val folders = CollectionRepository.buildPinnedAndOtherFolders(items)
        assertEquals(
            listOf("Camera", "Screenshots", "WhatsApp", "Downloads", "Telegram"),
            folders.map { it.title },
        )
        assertEquals(1, folders[0].count)
        assertEquals(1, folders[1].count)
        assertEquals(2, folders[2].count) // Images + Video merged into WhatsApp
        assertEquals(CollectionId.Camera, folders[0].id)
        assertEquals(CollectionId.Screenshots, folders[1].id)
        assertEquals(CollectionId.WhatsApp, folders[2].id)
        assertEquals(4, folders[3].count)
        assertEquals(1, folders[4].count)
    }

    @Test
    fun hidesEmptyPinnedAlbums() {
        val items = listOf(
            item(1, 200, "WhatsApp Images", "WhatsApp/Media/WhatsApp Images/"),
            item(2, 500, "Telegram", "Pictures/Telegram/"),
        )
        val folders = CollectionRepository.buildPinnedAndOtherFolders(items)
        assertEquals(listOf("WhatsApp", "Telegram"), folders.map { it.title })
    }
}
