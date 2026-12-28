package com.gallery.app

import com.gallery.app.feature.timeline.VideoPreviewSelector
import com.gallery.app.feature.timeline.VisibleVideoCandidate
import com.gallery.app.feature.timeline.computeVisibleFraction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPreviewSelectorTest {

    private fun candidate(
        id: Long,
        visibleFraction: Float,
        distanceFromCenterPx: Float,
    ) = VisibleVideoCandidate(
        mediaId = id,
        contentUri = "content://media/external/video/media/$id",
        visibleFraction = visibleFraction,
        distanceFromCenterPx = distanceFromCenterPx,
    )

    @Test
    fun defaultsSafelyToOneConcurrentPreview() {
        val candidates = listOf(
            candidate(id = 1L, visibleFraction = 1.0f, distanceFromCenterPx = 200f),
            candidate(id = 2L, visibleFraction = 1.0f, distanceFromCenterPx = 50f),
        )
        val selected = VideoPreviewSelector.selectActiveVideos(candidates)
        assertEquals(1, selected.size)
        assertEquals(listOf(2L), selected.map { it.mediaId })
    }

    @Test
    fun limitsPlaybackToAtMostTwoMostlyVisibleVideosWhenAllowed() {
        val candidates = listOf(
            candidate(id = 1L, visibleFraction = 0.45f, distanceFromCenterPx = 10f),  // excluded (< 0.6)
            candidate(id = 2L, visibleFraction = 1.0f, distanceFromCenterPx = 300f),
            candidate(id = 3L, visibleFraction = 1.0f, distanceFromCenterPx = 80f),
            candidate(id = 4L, visibleFraction = 0.85f, distanceFromCenterPx = 20f),
            candidate(id = 5L, visibleFraction = 1.0f, distanceFromCenterPx = 120f),
        )
        val selected = VideoPreviewSelector.selectActiveVideos(
            candidates = candidates,
            maxConcurrent = 2,
        )
        assertEquals(2, selected.size)
        assertEquals(listOf(3L, 5L), selected.map { it.mediaId })
    }

    @Test
    fun skipsExcludedIdsAfterCodecError() {
        val candidates = listOf(
            candidate(id = 1L, visibleFraction = 1.0f, distanceFromCenterPx = 10f),
            candidate(id = 2L, visibleFraction = 1.0f, distanceFromCenterPx = 60f),
        )
        val selected = VideoPreviewSelector.selectActiveVideos(
            candidates = candidates,
            maxConcurrent = 1,
            excludedIds = setOf(1L),
        )
        assertEquals(listOf(2L), selected.map { it.mediaId })
    }

    @Test
    fun returnsEmptyWhenNoVideoIsMostlyOnScreen() {
        val candidates = listOf(
            candidate(id = 1L, visibleFraction = 0.59f, distanceFromCenterPx = 0f),
            candidate(id = 2L, visibleFraction = 0.1f, distanceFromCenterPx = 200f),
        )
        assertTrue(VideoPreviewSelector.selectActiveVideos(candidates).isEmpty())
    }

    @Test
    fun deduplicatesRepeatedMediaIds() {
        val candidates = listOf(
            candidate(id = 10L, visibleFraction = 1.0f, distanceFromCenterPx = 50f),
            candidate(id = 10L, visibleFraction = 0.9f, distanceFromCenterPx = 60f),
            candidate(id = 20L, visibleFraction = 0.95f, distanceFromCenterPx = 100f),
        )
        val selected = VideoPreviewSelector.selectActiveVideos(
            candidates = candidates,
            maxConcurrent = 2,
        )
        assertEquals(listOf(10L, 20L), selected.map { it.mediaId })
    }

    @Test
    fun computesVisibleFractionCorrectly() {
        assertEquals(1f, computeVisibleFraction(100, 300, 0, 800), 0.001f)
        assertEquals(0.5f, computeVisibleFraction(-100, 100, 0, 800), 0.001f)
        assertEquals(0.25f, computeVisibleFraction(750, 950, 0, 800), 0.001f)
        assertEquals(0f, computeVisibleFraction(850, 1050, 0, 800), 0.001f)
    }
}
