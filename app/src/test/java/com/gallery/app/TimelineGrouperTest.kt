package com.gallery.app

import com.gallery.app.data.repository.TimelineGrouper
import com.gallery.app.domain.model.MediaItem
import com.gallery.app.domain.model.MediaSortField
import com.gallery.app.domain.model.SortDirection
import com.gallery.app.domain.model.SortSpec
import com.gallery.app.domain.model.TimelineEntry
import com.gallery.app.domain.model.TimelineLayoutMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class TimelineGrouperTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 27)

    private fun item(
        id: Long,
        name: String = "IMG_$id.jpg",
        day: LocalDate = today,
        hour: Int = 12,
        addedSec: Long = day.atStartOfDay(zone).toEpochSecond() + hour * 3600L,
        sizeBytes: Long = 1000L,
        width: Int = 1200,
        height: Int = 1200,
        isVideo: Boolean = false,
        durationMs: Long = 0L,
    ): MediaItem {
        val takenMs = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        return MediaItem(
            id = id,
            contentUri = "content://media/external/images/media/$id",
            displayName = name,
            mimeType = if (isVideo) "video/mp4" else "image/jpeg",
            isVideo = isVideo,
            durationMs = durationMs,
            dateTakenMs = takenMs,
            dateAddedSec = addedSec,
            sizeBytes = sizeBytes,
            width = width,
            height = height,
            bucketId = 1L,
            bucketName = "Camera",
            relativePath = "DCIM/Camera/",
        )
    }

    @Test
    fun sortByAllFieldsAndDirections() {
        val items = listOf(
            item(id = 1, name = "beta.jpg", day = today.minusDays(2), addedSec = 200L, sizeBytes = 500L),
            item(id = 2, name = "Alpha.jpg", day = today, addedSec = 100L, sizeBytes = 900L),
            item(id = 3, name = "gamma.jpg", day = today.minusDays(1), addedSec = 300L, sizeBytes = 100L),
        )

        assertEquals(
            listOf(2L, 3L, 1L),
            TimelineGrouper.sort(items, SortSpec(MediaSortField.DATE_TAKEN, SortDirection.DESC)).map { it.id },
        )
        assertEquals(
            listOf(1L, 3L, 2L),
            TimelineGrouper.sort(items, SortSpec(MediaSortField.DATE_TAKEN, SortDirection.ASC)).map { it.id },
        )
        assertEquals(
            listOf(3L, 1L, 2L),
            TimelineGrouper.sort(items, SortSpec(MediaSortField.DATE_ADDED, SortDirection.DESC)).map { it.id },
        )
        assertEquals(
            listOf(2L, 1L, 3L),
            TimelineGrouper.sort(items, SortSpec(MediaSortField.NAME, SortDirection.ASC)).map { it.id },
        )
        assertEquals(
            listOf(2L, 1L, 3L),
            TimelineGrouper.sort(items, SortSpec(MediaSortField.SIZE, SortDirection.DESC)).map { it.id },
        )
        assertEquals(
            listOf(3L, 1L, 2L),
            TimelineGrouper.sort(items, SortSpec(MediaSortField.SIZE, SortDirection.ASC)).map { it.id },
        )
    }

    @Test
    fun groupsByDateWithReadableLabels() {
        val items = listOf(
            item(id = 1, day = today, hour = 18),
            item(id = 2, day = today, hour = 9),
            item(id = 3, day = today.minusDays(1)),
            item(id = 4, day = LocalDate.of(2025, 5, 10)),
        )
        val sorted = TimelineGrouper.sort(items, SortSpec())
        val entries = TimelineGrouper.buildEntries(
            sortedItems = sorted,
            layoutMode = TimelineLayoutMode.GRID,
            columnCount = 3,
            sortSpec = SortSpec(),
            today = today,
            zoneId = zone,
        )

        val headers = entries.filterIsInstance<TimelineEntry.Header>()
        assertEquals(3, headers.size)
        assertEquals("Today", headers[0].header.label)
        assertEquals(2, headers[0].header.itemCount)
        assertEquals("Yesterday", headers[1].header.label)
        assertEquals("May 10, 2025", headers[2].header.label)
        assertEquals("May 2025", headers[2].header.pillLabel)
    }

    @Test
    fun nonDateSortOmitsDateHeaders() {
        val items = listOf(
            item(id = 1, name = "a.jpg", day = today),
            item(id = 2, name = "b.jpg", day = today.minusDays(5)),
        )
        val entries = TimelineGrouper.buildEntries(
            sortedItems = items,
            layoutMode = TimelineLayoutMode.GRID,
            columnCount = 3,
            sortSpec = SortSpec(MediaSortField.NAME, SortDirection.ASC),
            today = today,
            zoneId = zone,
        )
        assertTrue(entries.none { it is TimelineEntry.Header })
        assertEquals(2, entries.size)
    }

    @Test
    fun mosaicPackingKeepsAllItemsAndUniqueKeys() {
        val items = (1L..17L).map { idx ->
            item(
                id = idx,
                day = today,
                width = if (idx % 3 == 0L) 1920 else if (idx % 2 == 0L) 800 else 1200,
                height = if (idx % 3 == 0L) 1080 else 1200,
            )
        }
        val entries = TimelineGrouper.buildEntries(
            sortedItems = items,
            layoutMode = TimelineLayoutMode.MOSAIC,
            columnCount = 3,
            sortSpec = SortSpec(),
            today = today,
            zoneId = zone,
        )
        val rows = entries.filterIsInstance<TimelineEntry.MosaicRow>()
        val packedIds = rows.flatMap { r -> r.tiles.map { it.item.id } }
        assertEquals((1L..17L).toList(), packedIds)
        assertEquals(entries.size, entries.map { it.stableKey }.toSet().size)
    }
}
