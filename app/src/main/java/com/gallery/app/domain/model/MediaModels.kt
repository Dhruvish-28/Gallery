package com.gallery.app.domain.model

import androidx.compose.runtime.Immutable
import java.util.Locale

@Immutable
data class MediaItem(
    val id: Long,
    val contentUri: String,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val durationMs: Long,
    val dateTakenMs: Long,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val bucketId: Long,
    val bucketName: String,
    val relativePath: String,
    val isFavorite: Boolean = false,
    val isTrashed: Boolean = false,
    val dateTrashedMs: Long = 0L,
) {
    /**
     * Effective timestamp in milliseconds used for timeline grouping and default sorting.
     */
    val effectiveDateMs: Long
        get() = if (dateTakenMs > 0L) dateTakenMs else dateAddedSec * 1000L

    /**
     * Safe clamped aspect ratio for mosaic row balancing.
     */
    val clampedAspectRatio: Float
        get() {
            if (width <= 0 || height <= 0) return 1f
            return (width.toFloat() / height.toFloat()).coerceIn(0.55f, 1.85f)
        }

    val formattedDuration: String
        get() {
            if (!isVideo || durationMs <= 0L) return "0:00"
            val totalSeconds = (durationMs / 1000L).coerceAtLeast(1L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%d:%02d", minutes, seconds)
            }
        }
}

enum class MediaSortField(val label: String) {
    DATE_TAKEN("Date taken"),
    DATE_ADDED("Date added"),
    NAME("Name"),
    SIZE("Size"),
}

enum class SortDirection(val label: String) {
    DESC("Newest / largest first"),
    ASC("Oldest / smallest first"),
}

@Immutable
data class SortSpec(
    val field: MediaSortField = MediaSortField.DATE_TAKEN,
    val direction: SortDirection = SortDirection.DESC,
) {
    fun toggledDirection(): SortDirection =
        if (direction == SortDirection.DESC) SortDirection.ASC else SortDirection.DESC
}

enum class TimelineLayoutMode {
    GRID,
    MOSAIC,
}

enum class GalleryDestination(val label: String) {
    TIMELINE("Timeline"),
    COLLECTIONS("Collections"),
    STUDIO("Studio"),
}

enum class MediaAccessState {
    CHECKING,
    DENIED,
    GRANTED_PARTIAL,
    GRANTED_FULL,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Immutable
data class DateGroupHeader(
    val key: String,
    val label: String,
    val pillLabel: String,
    val dayEpoch: Long,
    val itemCount: Int,
    val itemIds: List<Long> = emptyList(),
)

@Immutable
data class MosaicTile(
    val item: MediaItem,
    val weight: Float,
    val flatIndex: Int,
)

@Immutable
sealed interface TimelineEntry {
    val stableKey: String
    val pillLabel: String

    @Immutable
    data class Header(
        val header: DateGroupHeader,
    ) : TimelineEntry {
        override val stableKey: String = "header_${header.key}"
        override val pillLabel: String = header.pillLabel
    }

    @Immutable
    data class GridMedia(
        val item: MediaItem,
        val flatIndex: Int,
        override val pillLabel: String,
    ) : TimelineEntry {
        override val stableKey: String = "media_${item.id}"
    }

    @Immutable
    data class MosaicRow(
        val rowKey: String,
        val tiles: List<MosaicTile>,
        val heightFactor: Float,
        override val pillLabel: String,
    ) : TimelineEntry {
        override val stableKey: String = "mosaic_$rowKey"
    }
}

object TimelineColumns {
    val TIERS = intArrayOf(3, 4, 6)
    const val DEFAULT = 3

    fun nextDensity(current: Int, zoomScale: Float): Int {
        val currentIdx = TIERS.indexOf(current).let { if (it < 0) 0 else it }
        return when {
            zoomScale < 0.86f && currentIdx < TIERS.lastIndex -> TIERS[currentIdx + 1]
            zoomScale > 1.16f && currentIdx > 0 -> TIERS[currentIdx - 1]
            else -> TIERS[currentIdx]
        }
    }

    fun coerceTier(value: Int): Int = when {
        value <= 3 -> 3
        value <= 4 -> 4
        else -> 6
    }
}
