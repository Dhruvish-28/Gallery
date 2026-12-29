package com.gallery.app.data.repository

import com.gallery.app.domain.model.DateGroupHeader
import com.gallery.app.domain.model.MediaItem
import com.gallery.app.domain.model.MediaSortField
import com.gallery.app.domain.model.MosaicTile
import com.gallery.app.domain.model.SortDirection
import com.gallery.app.domain.model.SortSpec
import com.gallery.app.domain.model.TimelineEntry
import com.gallery.app.domain.model.TimelineLayoutMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure, testable timeline sorter, date grouper, and justified mosaic row packer.
 * Executes safely on Dispatchers.Default for 10,000+ items.
 */
object TimelineGrouper {
    private val sameYearFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val olderYearFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    private val monthPillFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())

    fun sort(items: List<MediaItem>, spec: SortSpec): List<MediaItem> {
        if (items.size <= 1) return items
        val asc = spec.direction == SortDirection.ASC
        val comparator = when (spec.field) {
            MediaSortField.DATE_TAKEN -> Comparator<MediaItem> { a, b ->
                val cmp = a.effectiveDateMs.compareTo(b.effectiveDateMs)
                if (cmp != 0) if (asc) cmp else -cmp else b.id.compareTo(a.id)
            }
            MediaSortField.DATE_ADDED -> Comparator<MediaItem> { a, b ->
                val cmp = a.dateAddedSec.compareTo(b.dateAddedSec)
                if (cmp != 0) if (asc) cmp else -cmp else b.id.compareTo(a.id)
            }
            MediaSortField.NAME -> Comparator<MediaItem> { a, b ->
                val cmp = a.displayName.lowercase(Locale.ROOT).compareTo(b.displayName.lowercase(Locale.ROOT))
                if (cmp != 0) if (asc) cmp else -cmp else b.id.compareTo(a.id)
            }
            MediaSortField.SIZE -> Comparator<MediaItem> { a, b ->
                val cmp = a.sizeBytes.compareTo(b.sizeBytes)
                if (cmp != 0) if (asc) cmp else -cmp else b.id.compareTo(a.id)
            }
        }
        return items.sortedWith(comparator)
    }

    fun buildEntries(
        sortedItems: List<MediaItem>,
        layoutMode: TimelineLayoutMode,
        columnCount: Int,
        sortSpec: SortSpec,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<TimelineEntry> {
        if (sortedItems.isEmpty()) return emptyList()

        // Non-date sorts present a clean flat sequence without misleading date dividers.
        val groupByDate = sortSpec.field == MediaSortField.DATE_TAKEN ||
            sortSpec.field == MediaSortField.DATE_ADDED

        if (!groupByDate) {
            val pillPrefix = sortSpec.field.label
            return when (layoutMode) {
                TimelineLayoutMode.GRID -> sortedItems.mapIndexed { idx, item ->
                    TimelineEntry.GridMedia(item = item, flatIndex = idx, pillLabel = pillPrefix)
                }
                TimelineLayoutMode.MOSAIC -> packMosaicRows(
                    itemsWithIndex = sortedItems.mapIndexed { idx, item -> idx to item },
                    rowPrefix = "flat",
                    targetAspectSum = targetAspectSumFor(columnCount),
                    pillLabel = pillPrefix,
                )
            }
        }

        val entries = ArrayList<TimelineEntry>(sortedItems.size + 64)
        var currentDay: LocalDate? = null
        val groupBuffer = ArrayList<Pair<Int, MediaItem>>(32)

        fun flushGroup(day: LocalDate) {
            if (groupBuffer.isEmpty()) return
            val label = formatDayLabel(day, today)
            val pill = formatPillLabel(day, today)
            entries.add(
                TimelineEntry.Header(
                    DateGroupHeader(
                        key = day.toString(),
                        label = label,
                        pillLabel = pill,
                        dayEpoch = day.toEpochDay(),
                        itemCount = groupBuffer.size,
                        itemIds = groupBuffer.map { it.second.id },
                    ),
                ),
            )
            when (layoutMode) {
                TimelineLayoutMode.GRID -> {
                    for ((flatIdx, item) in groupBuffer) {
                        entries.add(TimelineEntry.GridMedia(item = item, flatIndex = flatIdx, pillLabel = pill))
                    }
                }
                TimelineLayoutMode.MOSAIC -> {
                    entries.addAll(
                        packMosaicRows(
                            itemsWithIndex = groupBuffer.toList(),
                            rowPrefix = day.toString(),
                            targetAspectSum = targetAspectSumFor(columnCount),
                            pillLabel = pill,
                        ),
                    )
                }
            }
            groupBuffer.clear()
        }

        sortedItems.forEachIndexed { idx, item ->
            val tsMs = if (sortSpec.field == MediaSortField.DATE_ADDED) {
                item.dateAddedSec * 1000L
            } else {
                item.effectiveDateMs
            }
            val day = Instant.ofEpochMilli(tsMs.coerceAtLeast(0L)).atZone(zoneId).toLocalDate()
            if (currentDay != null && day != currentDay) {
                flushGroup(currentDay!!)
            }
            currentDay = day
            groupBuffer.add(idx to item)
        }
        currentDay?.let { flushGroup(it) }

        return entries
    }

    internal fun targetAspectSumFor(columnCount: Int): Float = when {
        columnCount <= 3 -> 3.05f
        columnCount == 4 -> 4.15f
        else -> 5.8f
    }

    internal fun packMosaicRows(
        itemsWithIndex: List<Pair<Int, MediaItem>>,
        rowPrefix: String,
        targetAspectSum: Float,
        pillLabel: String,
    ): List<TimelineEntry.MosaicRow> {
        if (itemsWithIndex.isEmpty()) return emptyList()
        val rows = ArrayList<TimelineEntry.MosaicRow>()
        val current = ArrayList<MosaicTile>(6)
        var sum = 0f
        var rowIndex = 0

        for ((flatIdx, item) in itemsWithIndex) {
            val ar = item.clampedAspectRatio
            current.add(MosaicTile(item = item, weight = ar, flatIndex = flatIdx))
            sum += ar
            if (sum >= targetAspectSum * 0.92f) {
                val factor = (targetAspectSum / sum).coerceIn(0.76f, 1.38f)
                rows.add(
                    TimelineEntry.MosaicRow(
                        rowKey = "${rowPrefix}_r$rowIndex",
                        tiles = current.toList(),
                        heightFactor = factor,
                        pillLabel = pillLabel,
                    ),
                )
                current.clear()
                sum = 0f
                rowIndex++
            }
        }
        if (current.isNotEmpty()) {
            // Prevent orphan final item from blowing up to banner height.
            val effectiveSum = maxOf(sum, targetAspectSum * 0.85f)
            val factor = (targetAspectSum / effectiveSum).coerceIn(0.82f, 1.15f)
            rows.add(
                TimelineEntry.MosaicRow(
                    rowKey = "${rowPrefix}_r$rowIndex",
                    tiles = current.toList(),
                    heightFactor = factor,
                    pillLabel = pillLabel,
                ),
            )
        }
        return rows
    }

    fun formatDayLabel(day: LocalDate, today: LocalDate): String = when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> if (day.year == today.year) {
            day.format(sameYearFormatter)
        } else {
            day.format(olderYearFormatter)
        }
    }

    fun formatPillLabel(day: LocalDate, today: LocalDate): String = when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> day.format(monthPillFormatter)
    }
}
