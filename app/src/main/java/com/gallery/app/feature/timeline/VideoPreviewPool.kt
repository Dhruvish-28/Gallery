package com.gallery.app.feature.timeline

import android.app.ActivityManager
import android.content.Context
import android.graphics.Matrix
import android.os.Build
import android.util.Log
import android.view.TextureView
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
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
    val mimeType: String = "",
    val width: Int = 0,
    val height: Int = 0,
)

/**
 * Pure selection logic deciding which visible videos earn a preview decoder slot.
 *
 * Defaults safely to [DEFAULT_CONCURRENT_PREVIEWS] (1) so phones with limited hardware
 * decoders never stutter or fail; devices confirmed capable can pass 2.
 */
object VideoPreviewSelector {
    const val DEFAULT_CONCURRENT_PREVIEWS = 1
    const val MAX_CONCURRENT_PREVIEWS = 2
    const val MIN_VISIBLE_FRACTION = 0.6f

    /**
     * Conservative runtime gate: allow 2 simultaneous previews only on Android 12+
     * non-low-RAM devices; otherwise keep 1 decoder active at a time.
     */
    fun recommendedConcurrency(context: Context): Int {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val isLowRam = am?.isLowRamDevice ?: true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isLowRam) {
                MAX_CONCURRENT_PREVIEWS
            } else {
                DEFAULT_CONCURRENT_PREVIEWS
            }
        } catch (_: Throwable) {
            DEFAULT_CONCURRENT_PREVIEWS
        }
    }

    fun selectActiveVideos(
        candidates: List<VisibleVideoCandidate>,
        maxConcurrent: Int = DEFAULT_CONCURRENT_PREVIEWS,
        minVisibleFraction: Float = MIN_VISIBLE_FRACTION,
        excludedIds: Set<Long> = emptySet(),
    ): List<VisibleVideoCandidate> {
        if (candidates.isEmpty() || maxConcurrent <= 0) return emptyList()
        val seen = HashSet<Long>(candidates.size)
        return candidates
            .asSequence()
            .filter {
                it.visibleFraction >= minVisibleFraction &&
                    it.mediaId !in excludedIds &&
                    seen.add(it.mediaId)
            }
            .sortedWith(
                compareByDescending<VisibleVideoCandidate> { it.visibleFraction }
                    .thenBy { it.distanceFromCenterPx }
                    .thenBy { it.mediaId },
            )
            .take(maxConcurrent.coerceAtMost(MAX_CONCURRENT_PREVIEWS))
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
    private val metaLabel: String,
    private val onPreviewError: (Long) -> Unit,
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

        override fun onPlayerError(error: PlaybackException) {
            // Never show a black box or crash — record diagnostics and fall back to still frame.
            Log.w(
                TAG,
                "Preview unavailable [$metaLabel] device=${Build.MANUFACTURER} ${Build.MODEL} " +
                    "sdk=${Build.VERSION.SDK_INT} code=${error.errorCodeName}: ${error.message}",
            )
            firstFrameReady.value = false
            onPreviewError(mediaId)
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

    companion object {
        private const val TAG = "GalleryVideoPreview"
    }
}

/**
 * Manages a small reused ExoPlayer pool (default 1 concurrent, up to 2 on capable devices)
 * for muted, looping previews in the Timeline and Album grids.
 *
 * Any codec/resolution/URI failure releases the decoder cleanly, adds the clip to
 * [failedIds] for this session so hardware codecs aren't hammered repeatedly, and keeps
 * the Coil still frame + duration badge intact with zero black flash or crash.
 */
class VideoPreviewPool(
    private val context: Context,
    val maxConcurrent: Int = VideoPreviewSelector.recommendedConcurrency(context),
) {
    private val slots = LinkedHashMap<Long, VideoPreviewSlot>(maxConcurrent.coerceAtLeast(1))
    val failedIds = HashSet<Long>()

    /** Observable map updated only when scrolling settles, a preview errors, or playback pauses. */
    var activeSlots by mutableStateOf<Map<Long, VideoPreviewSlot>>(emptyMap())
        private set

    fun syncActiveVideos(targets: List<VisibleVideoCandidate>) {
        val targetList = targets
            .filter { it.mediaId !in failedIds }
            .take(maxConcurrent.coerceAtLeast(1))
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
            if (slots.size >= maxConcurrent) break
            val meta = "id=${candidate.mediaId} mime=${candidate.mimeType} ${candidate.width}x${candidate.height}"
            val player = createMutedLoopingPlayer(candidate.contentUri)
            if (player == null) {
                failedIds.add(candidate.mediaId)
                Log.w("GalleryVideoPreview", "Could not create ExoPlayer [$meta]")
                continue
            }
            slots[candidate.mediaId] = VideoPreviewSlot(
                mediaId = candidate.mediaId,
                contentUri = candidate.contentUri,
                player = player,
                metaLabel = meta,
                onPreviewError = { failedId ->
                    handleSlotFailure(failedId)
                },
            )
            changed = true
        }

        if (changed) {
            activeSlots = slots.toMap()
        }
    }

    private fun handleSlotFailure(mediaId: Long) {
        failedIds.add(mediaId)
        val slot = slots.remove(mediaId)
        if (slot != null) {
            slot.release()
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
                        .setMaxVideoSize(1280, 1280)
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
