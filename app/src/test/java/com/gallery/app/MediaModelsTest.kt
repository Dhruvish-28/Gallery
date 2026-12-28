package com.gallery.app

import com.gallery.app.core.designsystem.RustGlassSettings
import com.gallery.app.core.designsystem.RustGlassWallpaper
import com.gallery.app.domain.model.MediaItem
import com.gallery.app.domain.model.TimelineColumns
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaModelsTest {

    private fun sampleItem(width: Int, height: Int, isVideo: Boolean = false, durationMs: Long = 0L) = MediaItem(
        id = 1L,
        contentUri = "content://media/external/images/media/1",
        displayName = "sample",
        mimeType = if (isVideo) "video/mp4" else "image/jpeg",
        isVideo = isVideo,
        durationMs = durationMs,
        dateTakenMs = 1_700_000_000_000L,
        dateAddedSec = 1_700_000_000L,
        sizeBytes = 4096L,
        width = width,
        height = height,
        bucketId = 1L,
        bucketName = "Camera",
        relativePath = "DCIM/Camera/",
    )

    @Test
    fun formatsVideoDurations() {
        assertEquals("0:05", sampleItem(100, 100, true, 5_000L).formattedDuration)
        assertEquals("1:23", sampleItem(100, 100, true, 83_000L).formattedDuration)
        assertEquals("1:02:03", sampleItem(100, 100, true, 3_723_000L).formattedDuration)
        assertEquals("0:00", sampleItem(100, 100, false, 99_000L).formattedDuration)
    }

    @Test
    fun clampsExtremeAspectRatios() {
        assertEquals(1f, sampleItem(0, 0).clampedAspectRatio, 0.001f)
        assertEquals(1.85f, sampleItem(4000, 1000).clampedAspectRatio, 0.001f)
        assertEquals(0.55f, sampleItem(500, 4000).clampedAspectRatio, 0.001f)
    }

    @Test
    fun pinchColumnDensityTransitionsBetweenTiers() {
        assertEquals(4, TimelineColumns.nextDensity(3, 0.80f))
        assertEquals(6, TimelineColumns.nextDensity(4, 0.80f))
        assertEquals(6, TimelineColumns.nextDensity(6, 0.70f))
        assertEquals(4, TimelineColumns.nextDensity(6, 1.25f))
        assertEquals(3, TimelineColumns.nextDensity(4, 1.25f))
        assertEquals(3, TimelineColumns.nextDensity(3, 1.35f))
    }

    @Test
    fun wallpaperOrderDefaultAndRibbonsMigration() {
        assertEquals(
            listOf("Petals", "Dunes", "Aurora", "Default"),
            RustGlassWallpaper.entries.map { it.label },
        )
        assertEquals(RustGlassWallpaper.DEFAULT, RustGlassSettings().wallpaper)
        assertEquals(RustGlassWallpaper.DEFAULT, RustGlassWallpaper.fromStoredValue("RIBBONS"))
        assertEquals(RustGlassWallpaper.DEFAULT, RustGlassWallpaper.fromStoredValue("ribbons"))
        assertEquals(RustGlassWallpaper.DEFAULT, RustGlassWallpaper.fromStoredValue(null))
        assertEquals(RustGlassWallpaper.DEFAULT, RustGlassWallpaper.fromStoredValue("UNKNOWN"))
        assertEquals(RustGlassWallpaper.PETALS, RustGlassWallpaper.fromStoredValue("PETALS"))
        assertEquals(RustGlassWallpaper.DUNES, RustGlassWallpaper.fromStoredValue("DUNES"))
        assertEquals(RustGlassWallpaper.AURORA, RustGlassWallpaper.fromStoredValue("AURORA"))
        assertEquals(RustGlassWallpaper.DEFAULT, RustGlassWallpaper.fromStoredValue("DEFAULT"))
    }
}
