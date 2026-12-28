package com.gallery.app.feature.timeline

import android.content.Context
import android.graphics.Matrix
import android.view.TextureView
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.abs

@Immutable
data class VisibleVideoCandidate(
    val mediaId: Long,
    val contentUri: String,
    val visibleFraction: Float,
    val distanceFromCenterPx: Float,
)

/**
 * Pure selection logic deciding which visible videos earn one of the 2 preview decoder slots.
 */
object VideoPreviewSelector {
    const val MAX_CONCURRENT_PREVIEWS = 2
    const val MIN_VISIBLE_FRACTION = 0.6f

    fun selectActiveVideos(
        candidates: List<VisibleVideoCandidate>,
        maxConcurrent: Int = MAX_CONCURRENT_PREVIEWS,
        minVisibleFraction: Float = MIN_VISIBLE_FRACTION,
    ): List<VisibleVideoCandidate> {
        if (candidates.isEmpty() || maxConcurrent <= 0) return emptyList()
        val seen = HashSet<Long>(candidates.size)
        return candidates
            .asSequence()
            .filter { it.visibleFraction >= minVisibleFraction && seen.add(it.mediaId) }
            .sortedWith(
                compareByDescending<VisibleVideoCandidate> { it.visibleFraction }
                    .thenBy { it.distanceFromCenterPx }
                    .thenBy { it.mediaId },
            )
            .take(maxConcurrent)
            .toList()
    }
}

/**
 * Represents one active muted looping video preview slot bound to a grid/mosaic tile.
 */
class VideoPreviewSlot(
    val mediaId: Long,
    val contentUri: String,
    val player: ExoPlayer,
) {
    val firstFrameReady: MutableState<Boolean> = mutableStateOf(false)
    var videoWidth: Int = 0
    var videoHeight: Int = 0
    var attachedView: TextureView? = null

    private val listener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            firstFrameReady.value = true
            applyCenterCrop()
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
                applyCenterCrop()
            }
        }
    }

    init {
        player.addListener(listener)
    }

    fun attachTextureView(view: TextureView) {
        if (attachedView === view) {
            applyCenterCrop()
            return
        }
        attachedView?.let { old ->
            try {
                player.clearVideoTextureView(old)
            } catch (_: Throwable) {
            }
        }
        attachedView = view
        player.setVideoTextureView(view)
        applyCenterCrop()
    }

    fun detachTextureView(view: TextureView) {
        if (attachedView === view) {
            attachedView = null
            try {
                player.clearVideoTextureView(view)
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Applies a center-crop matrix on the TextureView so video previews match `ContentScale.Crop`
     * with no stretching or black bars while transitioning from the Coil still thumbnail.
     */
    fun applyCenterCrop() {
        val view = attachedView ?: return
        val viewW = view.width.toFloat()
        val viewH = view.height.toFloat()
        if (viewW <= 0f || viewH <= 0f || videoWidth <= 0 || videoHeight <= 0) return

        val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()
        val viewAspect = viewW / viewH
        val scaleX: Float
        val scaleY: Float
        if (videoAspect > viewAspect) {
            scaleX = videoAspect / viewAspect
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewAspect / videoAspect
        }
        val matrix = Matrix().apply {
            setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
        }
        view.setTransform(matrix)
    }

    fun release() {
        player.removeListener(listener)
        attachedView?.let { view ->
            try {
                player.clearVideoTextureView(view)
            } catch (_: Throwable) {
            }
        }
        attachedView = null
        firstFrameReady.value = false
        try {
            player.stop()
            player.clearMediaItems()
            player.release()
        } catch (_: Throwable) {
        }
    }
}

/**
 * Manages at most [VideoPreviewSelector.MAX_CONCURRENT_PREVIEWS] concurrent muted, looping
 * ExoPlayer instances for video thumbnails in the Timeline grid.
 */
class VideoPreviewPool(
    private val context: Context,
) {
    private val slots = LinkedHashMap<Long, VideoPreviewSlot>(VideoPreviewSelector.MAX_CONCURRENT_PREVIEWS)

    /** Observable map updated only when scrolling settles or playback pauses (never mid-fling). */
    var activeSlots by mutableStateOf<Map<Long, VideoPreviewSlot>>(emptyMap())
        private set

    fun syncActiveVideos(targets: List<VisibleVideoCandidate>) {
        val targetList = targets.take(VideoPreviewSelector.MAX_CONCURRENT_PREVIEWS)
        val targetIds = targetList.mapTo(HashSet(targetList.size)) { it.mediaId }

        var changed = false
        val iterator = slots.entries.iterator()
        while (iterator.hasNext()) {
            val (id, slot) = iterator.next()
            if (id !in targetIds) {
                slot.release()
                iterator.remove()
                changed = true
            }
        }

        for (candidate in targetList) {
            if (candidate.mediaId in slots) continue
            if (slots.size >= VideoPreviewSelector.MAX_CONCURRENT_PREVIEWS) break
            val player = createMutedLoopingPlayer(candidate.contentUri) ?: continue
            slots[candidate.mediaId] = VideoPreviewSlot(
                mediaId = candidate.mediaId,
                contentUri = candidate.contentUri,
                player = player,
            )
            changed = true
        }

        if (changed) {
            activeSlots = slots.toMap()
        }
    }

    fun pauseAndReleaseAll() {
        if (slots.isEmpty() && activeSlots.isEmpty()) return
        for (slot in slots.values) {
            slot.release()
        }
        slots.clear()
        activeSlots = emptyMap()
    }

    private fun createMutedLoopingPlayer(contentUri: String): ExoPlayer? {
        return try {
            ExoPlayer.Builder(context.applicationContext)
                .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ false)
                .build()
                .apply {
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_ONE
                    trackSelectionParameters = trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                        .build()
                    setMediaItem(ExoMediaItem.fromUri(contentUri))
                    prepare()
                    playWhenReady = true
                }
        } catch (_: Throwable) {
            null
        }
    }
}

internal fun computeVisibleFraction(
    itemTopPx: Int,
    itemBottomPx: Int,
    viewportTopPx: Int,
    viewportBottomPx: Int,
): Float {
    val height = (itemBottomPx - itemTopPx).coerceAtLeast(1)
    val visibleTop = maxOf(itemTopPx, viewportTopPx)
    val visibleBottom = minOf(itemBottomPx, viewportBottomPx)
    val visibleHeight = (visibleBottom - visibleTop).coerceAtLeast(0)
    return (visibleHeight.toFloat() / height.toFloat()).coerceIn(0f, 1f)
}

internal fun distanceToViewportCenter(
    itemTopPx: Int,
    itemBottomPx: Int,
    viewportCenterPx: Float,
): Float {
    val itemCenter = (itemTopPx + itemBottomPx) * 0.5f
    return abs(itemCenter - viewportCenterPx)
}
