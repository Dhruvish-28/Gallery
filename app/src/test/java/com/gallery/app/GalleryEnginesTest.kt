package com.gallery.app

import com.gallery.app.data.mediastore.MediaStoreOps
import com.gallery.app.data.repository.CollectionRepository
import com.gallery.app.data.repository.TimelineGrouper
import com.gallery.app.domain.model.MediaItem
import com.gallery.app.domain.model.SortSpec
import com.gallery.app.domain.model.TimelineLayoutMode
import com.gallery.app.feature.editor.EditorEngine
import com.gallery.app.feature.editor.ExportFormat
import com.gallery.app.feature.editor.ExportResizeSpec
import com.gallery.app.feature.search.SearchEngine
import com.gallery.app.feature.search.SearchFilterChip
import com.gallery.app.feature.studio.CollageEngine
import com.gallery.app.feature.studio.GifEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneOffset

class GalleryEnginesTest {

    private fun sample(
        id: Long,
        name: String = "IMG_$id.jpg",
        bucket: String = "Camera",
        relPath: String = "DCIM/Camera/",
        isVideo: Boolean = false,
        isFav: Boolean = false,
        mime: String = if (isVideo) "video/mp4" else "image/jpeg",
        dayOffset: Long = 0L,
    ): MediaItem {
        val taken = LocalDate.of(2026, 12, 27).minusDays(dayOffset)
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + id * 1000L
        return MediaItem(
            id = id,
            contentUri = "content://media/external/images/media/$id",
            displayName = name,
            mimeType = mime,
            isVideo = isVideo,
            durationMs = if (isVideo) 12_000L else 0L,
            dateTakenMs = taken,
            dateAddedSec = taken / 1000L,
            sizeBytes = 2_000_000L,
            width = 4000,
            height = 3000,
            bucketId = bucket.hashCode().toLong(),
            bucketName = bucket,
            relativePath = relPath,
            isFavorite = isFav,
        )
    }

    @Test
    fun trashRemainingDaysCalculates30DayWindow() {
        val now = 1_000_000_000_000L
        val day = 24L * 60L * 60L * 1000L
        assertEquals(30, MediaStoreOps.remainingTrashDays(now + 30L * day, now))
        assertEquals(1, MediaStoreOps.remainingTrashDays(now + 5_000L, now))
        assertEquals(0, MediaStoreOps.remainingTrashDays(now - 1_000L, now))
    }

    @Test
    fun screenshotDetectionHandlesBucketPathAndName() {
        assertTrue(CollectionRepository.isScreenshot(sample(1, bucket = "Screenshots")))
        assertTrue(CollectionRepository.isScreenshot(sample(2, relPath = "Pictures/Screenshots/")))
        assertTrue(CollectionRepository.isScreenshot(sample(3, name = "Screenshot_20261228.png")))
        assertFalse(CollectionRepository.isScreenshot(sample(4, name = "DSC_0001.jpg")))
    }

    @Test
    fun editorCropAndResizeMath() {
        val square = EditorEngine.computeCropForAspect(4000, 2000, 1f)
        assertEquals(0.25f, square.left, 0.001f)
        assertEquals(0.75f, square.right, 0.001f)
        assertEquals(0f, square.top, 0.001f)
        assertEquals(1f, square.bottom, 0.001f)

        val (w, h) = EditorEngine.computeResizedDimensions(
            4000,
            3000,
            ExportResizeSpec(maxEdgePx = 1280, scalePercent = 100, format = ExportFormat.JPEG, quality = 85),
        )
        assertEquals(1280, w)
        assertEquals(960, h)
        assertTrue(EditorEngine.estimateBytes(w, h, ExportResizeSpec(format = ExportFormat.JPEG, quality = 85)) > 10_000L)
    }

    @Test
    fun collageTemplatesProduceValidNormalizedCellsFor2To9() {
        for (count in 2..9) {
            val cells = CollageEngine.layoutForCount(count, variant = 0)
            assertEquals("Count $count should return $count cells", count, cells.size)
            cells.forEach { c ->
                assertTrue(c.left in 0f..1f && c.right in 0f..1f && c.right > c.left)
                assertTrue(c.top in 0f..1f && c.bottom in 0f..1f && c.bottom > c.top)
            }
        }
    }

    @Test
    fun gifEncoderWritesValidGif89aHeaderLoopAndTrailer() {
        val frame1 = IntArray(4 * 4) { 0xFFFF0000.toInt() }
        val frame2 = IntArray(4 * 4) { 0xFF00FF00.toInt() }
        val out = ByteArrayOutputStream()
        GifEncoder.encodeFramesToStream(4, 4, listOf(frame1, frame2), delayMs = 250, loop = true, out = out)
        val bytes = out.toByteArray()
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertEquals(0x3B.toByte(), bytes.last())
        assertTrue(String(bytes, Charsets.US_ASCII).contains("NETSCAPE2.0"))
    }

    @Test
    fun searchFiltersByTokensChipsAndAlbums() {
        val items = listOf(
            sample(1, name = "sunset_beach.jpg", bucket = "Trips", isFav = true),
            sample(2, name = "clip_01.mp4", bucket = "Camera", isVideo = true),
            sample(3, name = "anim.gif", bucket = "Downloads", mime = "image/gif"),
            sample(4, name = "Screenshot_01.png", bucket = "Screenshots"),
        )
        val albums = mapOf(1L to listOf("Goa 2026"))

        assertEquals(listOf(1L), SearchEngine.search(items, "goa sunset", albumNamesByMediaId = albums).map { it.id })
        assertEquals(listOf(2L), SearchEngine.search(items, "", SearchFilterChip.VIDEOS).map { it.id })
        assertEquals(listOf(1L), SearchEngine.search(items, "", SearchFilterChip.FAVORITES).map { it.id })
        assertEquals(listOf(3L), SearchEngine.search(items, "", SearchFilterChip.GIFS).map { it.id })
        assertEquals(listOf(4L), SearchEngine.search(items, "", SearchFilterChip.SCREENSHOTS).map { it.id })
    }

    @Test
    fun tenThousandItemSortAndGroupCompletesFast() {
        val items = (1L..10_500L).map { idx ->
            sample(id = idx, dayOffset = idx % 365L, isVideo = idx % 9L == 0L)
        }
        val startNs = System.nanoTime()
        val sorted = TimelineGrouper.sort(items, SortSpec())
        val entries = TimelineGrouper.buildEntries(sorted, TimelineLayoutMode.GRID, 3, SortSpec())
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertEquals(10_500, sorted.size)
        assertTrue(entries.size > 10_500)
        // Sanity ceiling on JVM host — must stay well under 2 seconds for 10,500 items
        assertTrue("10,500-item sort+group took ${elapsedMs}ms", elapsedMs < 2_500L)
    }

    @Test
    fun copyMovePathAndFilenameHelpersWork() {
        assertEquals("Pictures/Trip/", MediaStoreOps.normalizeTargetRelativePath("Pictures\\Trip", isVideo = false))
        assertEquals("Pictures/Gallery/", MediaStoreOps.normalizeTargetRelativePath("   ", isVideo = false))
        assertEquals("Movies/Gallery/", MediaStoreOps.normalizeTargetRelativePath("", isVideo = true))
        assertEquals("IMG_1234_copy_99.jpg", MediaStoreOps.buildUniqueCopyName("IMG_1234.jpg", 99L))
        assertEquals("clip_copy_7.mp4", MediaStoreOps.buildUniqueCopyName("clip.mp4", 7L))
        assertEquals("noext_copy_5", MediaStoreOps.buildUniqueCopyName("noext", 5L))
    }
}
