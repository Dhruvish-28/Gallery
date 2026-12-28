package com.gallery.app.feature.studio

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.gallery.app.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max

data class SlideshowExportResult(
    val uri: Uri?,
    val musicAttached: Boolean,
    val note: String? = null,
)

/**
 * Renders an H.264 MP4 slideshow video with smooth crossfades and optional user-selected music
 * using MediaCodec + MediaMuxer on Dispatchers.IO.
 */
object SlideshowExporter {
    suspend fun exportSlideshow(
        context: Context,
        items: List<MediaItem>,
        secondsPerSlide: Float = 2.5f,
        audioUri: Uri? = null,
        width: Int = 720,
        height: Int = 1280,
        fps: Int = 24,
        onProgress: (Float) -> Unit = {},
    ): SlideshowExportResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext SlideshowExportResult(null, false, "Select at least 1 photo")
        val tempFile = File(context.cacheDir, "slideshow_${System.currentTimeMillis()}.mp4")
        val slideFrames = (secondsPerSlide.coerceIn(1f, 8f) * fps).toInt().coerceAtLeast(fps)
        val crossfadeFrames = (fps * 0.45f).toInt().coerceAtLeast(4)
        val totalFrames = items.size * slideFrames
        var muxer: MediaMuxer? = null
        var encoder: MediaCodec? = null
        var musicAttached = false

        try {
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 3_500_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var muxerStarted = false

            val audioExtractor = if (audioUri != null) {
                try {
                    MediaExtractor().apply {
                        setDataSource(context, audioUri, null)
                        val track = (0 until trackCount).firstOrNull { i ->
                            getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                        }
                        if (track != null) selectTrack(track)
                    }
                } catch (_: Throwable) {
                    null
                }
            } else null

            val bufferInfo = MediaCodec.BufferInfo()
            val frameBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            // Pre-decode current/next slides lazily so memory stays bounded
            var currentBmp = loadSlideBitmap(context, Uri.parse(items[0].contentUri), width, height)
            var nextBmp: Bitmap? = if (items.size > 1) loadSlideBitmap(context, Uri.parse(items[1].contentUri), width, height) else null

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) encoder?.signalEndOfInputStream()
                while (true) {
                    val outIdx = encoder?.dequeueOutputBuffer(bufferInfo, 10_000L) ?: break
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            videoTrackIndex = muxer!!.addTrack(encoder!!.outputFormat)
                            if (audioExtractor != null) {
                                val track = (0 until audioExtractor.trackCount).firstOrNull { i ->
                                    audioExtractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.let { mime ->
                                        mime.contains("mp4a") || mime.contains("aac")
                                    } == true
                                }
                                if (track != null) {
                                    audioExtractor.selectTrack(track)
                                    audioTrackIndex = try {
                                        muxer!!.addTrack(audioExtractor.getTrackFormat(track)).also { musicAttached = true }
                                    } catch (_: Throwable) {
                                        -1
                                    }
                                }
                            }
                            muxer!!.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val outBuf = encoder!!.getOutputBuffer(outIdx) ?: break
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                bufferInfo.size = 0
                            }
                            if (bufferInfo.size > 0 && muxerStarted) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer!!.writeSampleData(videoTrackIndex, outBuf, bufferInfo)
                            }
                            encoder!!.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            val totalDurationUs = (totalFrames.toLong() * 1_000_000L) / fps
            for (slideIdx in items.indices) {
                for (f in 0 until slideFrames) {
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        canvas.drawColor(0xFF101014.toInt())
                        val alpha = if (slideIdx < items.lastIndex && f >= slideFrames - crossfadeFrames && nextBmp != null) {
                            ((f - (slideFrames - crossfadeFrames)).toFloat() / crossfadeFrames).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        currentBmp?.let {
                            paint.alpha = 255
                            val src = CollageEngine.centerCropRect(it.width, it.height, width.toFloat() / height.toFloat())
                            canvas.drawBitmap(it, src, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
                        }
                        if (alpha > 0f && nextBmp != null) {
                            paint.alpha = (alpha * 255).toInt()
                            val src = CollageEngine.centerCropRect(nextBmp!!.width, nextBmp!!.height, width.toFloat() / height.toFloat())
                            canvas.drawBitmap(nextBmp!!, src, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
                        }
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drainEncoder(false)
                    onProgress(((slideIdx * slideFrames + f + 1).toFloat() / totalFrames) * 0.85f)
                }

                currentBmp?.recycle()
                currentBmp = nextBmp
                nextBmp = if (slideIdx + 2 < items.size) {
                    loadSlideBitmap(context, Uri.parse(items[slideIdx + 2].contentUri), width, height)
                } else null
            }
            drainEncoder(true)
            currentBmp?.recycle()
            nextBmp?.recycle()
            frameBmp.recycle()

            // Mux compatible AAC/M4A user music track up to slideshow duration
            if (muxerStarted && audioTrackIndex >= 0 && audioExtractor != null) {
                val audioBuf = ByteBuffer.allocate(256 * 1024)
                val info = MediaCodec.BufferInfo()
                while (true) {
                    val sampleSize = audioExtractor.readSampleData(audioBuf, 0)
                    if (sampleSize < 0) break
                    val timeUs = audioExtractor.sampleTime
                    if (timeUs > totalDurationUs) break
                    info.offset = 0
                    info.size = sampleSize
                    info.presentationTimeUs = timeUs
                    info.flags = if ((audioExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    muxer?.writeSampleData(audioTrackIndex, audioBuf, info)
                    audioExtractor.advance()
                }
            }
            audioExtractor?.release()

            encoder?.stop()
            encoder?.release()
            encoder = null
            if (muxerStarted) {
                muxer?.stop()
            }
            muxer?.release()
            muxer = null

            val fileName = "Gallery_Slideshow_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.WIDTH, width)
                put(MediaStore.Video.Media.HEIGHT, height)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Gallery")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val outUri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext SlideshowExportResult(null, false, "Could not create output file")

            context.contentResolver.openOutputStream(outUri)?.use { out ->
                tempFile.inputStream().use { inp -> inp.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.update(outUri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            }
            onProgress(1f)
            val note = if (audioUri != null && !musicAttached) {
                "Video saved (use M4A/AAC audio to embed music directly)"
            } else null
            SlideshowExportResult(outUri, musicAttached, note)
        } catch (t: Throwable) {
            SlideshowExportResult(null, false, t.localizedMessage ?: "Export failed")
        } finally {
            try { encoder?.release() } catch (_: Throwable) {}
            try { muxer?.release() } catch (_: Throwable) {}
            tempFile.delete()
        }
    }

    private fun loadSlideBitmap(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= max(reqW, reqH)) sample *= 2
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        } catch (_: Throwable) {
            null
        }
    }
}
