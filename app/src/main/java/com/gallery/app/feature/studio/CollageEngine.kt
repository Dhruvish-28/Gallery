package com.gallery.app.feature.studio

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import com.gallery.app.domain.model.MediaItem
import com.gallery.app.feature.editor.EditorEngine
import com.gallery.app.feature.editor.ExportFormat
import com.gallery.app.feature.editor.ExportResizeSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Immutable
data class CollageCell(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

enum class CollageAspect(val label: String, val ratio: Float) {
    SQUARE("1:1", 1f),
    PORTRAIT("4:5", 0.8f),
    STORY("9:16", 9f / 16f),
    WIDE("16:9", 16f / 9f),
}

enum class CollageBackground(val label: String, val argb: Int) {
    OFF_WHITE("Off-white", 0xFFF6F5F1.toInt()),
    CHARCOAL("Charcoal", 0xFF141418.toInt()),
    AMBER("Amber", 0xFFF2AC3E.toInt()),
}

object CollageEngine {
    /**
     * Generates balanced, non-overlapping normalized collage cells for 2..9 photos.
     */
    fun layoutForCount(count: Int, variant: Int = 0): List<CollageCell> {
        val n = count.coerceIn(2, 9)
        return when (n) {
            2 -> if (variant % 2 == 0) {
                listOf(CollageCell(0f, 0f, 0.5f, 1f), CollageCell(0.5f, 0f, 1f, 1f))
            } else {
                listOf(CollageCell(0f, 0f, 1f, 0.5f), CollageCell(0f, 0.5f, 1f, 1f))
            }
            3 -> if (variant % 2 == 0) {
                listOf(
                    CollageCell(0f, 0f, 0.58f, 1f),
                    CollageCell(0.58f, 0f, 1f, 0.5f),
                    CollageCell(0.58f, 0.5f, 1f, 1f),
                )
            } else {
                listOf(
                    CollageCell(0f, 0f, 1f, 0.54f),
                    CollageCell(0f, 0.54f, 0.5f, 1f),
                    CollageCell(0.5f, 0.54f, 1f, 1f),
                )
            }
            4 -> if (variant % 2 == 0) {
                grid(rows = 2, cols = 2, total = 4)
            } else {
                listOf(
                    CollageCell(0f, 0f, 1f, 0.58f),
                    CollageCell(0f, 0.58f, 1f / 3f, 1f),
                    CollageCell(1f / 3f, 0.58f, 2f / 3f, 1f),
                    CollageCell(2f / 3f, 0.58f, 1f, 1f),
                )
            }
            5 -> listOf(
                CollageCell(0f, 0f, 0.5f, 0.54f),
                CollageCell(0.5f, 0f, 1f, 0.54f),
                CollageCell(0f, 0.54f, 1f / 3f, 1f),
                CollageCell(1f / 3f, 0.54f, 2f / 3f, 1f),
                CollageCell(2f / 3f, 0.54f, 1f, 1f),
            )
            6 -> grid(rows = 2, cols = 3, total = 6)
            7 -> listOf(
                CollageCell(0f, 0f, 0.5f, 0.34f),
                CollageCell(0.5f, 0f, 1f, 0.34f),
                CollageCell(0f, 0.34f, 1f / 3f, 0.67f),
                CollageCell(1f / 3f, 0.34f, 2f / 3f, 0.67f),
                CollageCell(2f / 3f, 0.34f, 1f, 0.67f),
                CollageCell(0f, 0.67f, 0.5f, 1f),
                CollageCell(0.5f, 0.67f, 1f, 1f),
            )
            8 -> listOf(
                CollageCell(0f, 0f, 0.5f, 0.34f),
                CollageCell(0.5f, 0f, 1f, 0.34f),
                CollageCell(0f, 0.34f, 1f / 3f, 0.67f),
                CollageCell(1f / 3f, 0.34f, 2f / 3f, 0.67f),
                CollageCell(2f / 3f, 0.34f, 1f, 0.67f),
                CollageCell(0f, 0.67f, 1f / 3f, 1f),
                CollageCell(1f / 3f, 0.67f, 2f / 3f, 1f),
                CollageCell(2f / 3f, 0.67f, 1f, 1f),
            )
            else -> grid(rows = 3, cols = 3, total = 9)
        }
    }

    private fun grid(rows: Int, cols: Int, total: Int): List<CollageCell> {
        val out = ArrayList<CollageCell>(total)
        val r = if (rows * cols < total) ceil(sqrt(total.toDouble())).toInt() else rows
        val c = cols
        var idx = 0
        for (row in 0 until r) {
            for (col in 0 until c) {
                if (idx >= total) break
                out.add(
                    CollageCell(
                        left = col.toFloat() / c,
                        top = row.toFloat() / r,
                        right = (col + 1).toFloat() / c,
                        bottom = (row + 1).toFloat() / r,
                    ),
                )
                idx++
            }
        }
        return out
    }

    suspend fun renderAndSave(
        context: Context,
        items: List<MediaItem>,
        aspect: CollageAspect,
        background: CollageBackground,
        gapFraction: Float,
        cornerRadiusDp: Float,
        variant: Int,
        exportSpec: ExportResizeSpec = ExportResizeSpec(maxEdgePx = 1920, format = ExportFormat.JPEG, quality = 92),
    ): Uri? = withContext(Dispatchers.IO) {
        if (items.size < 2) return@withContext null
        val selected = items.take(9)
        val baseLong = 1920
        val baseW = if (aspect.ratio >= 1f) baseLong else (baseLong * aspect.ratio).roundToInt()
        val baseH = if (aspect.ratio >= 1f) (baseLong / aspect.ratio).roundToInt() else baseLong
        val (outW, outH) = EditorEngine.computeResizedDimensions(baseW, baseH, exportSpec)

        val canvasBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)
        canvas.drawColor(background.argb)

        val cells = layoutForCount(selected.size, variant)
        val gapPx = (minOf(outW, outH) * gapFraction.coerceIn(0f, 0.04f))
        val cornerPx = cornerRadiusDp * (minOf(outW, outH) / 420f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        cells.forEachIndexed { idx, cell ->
            val item = selected[idx]
            val dst = RectF(
                cell.left * outW + gapPx,
                cell.top * outH + gapPx,
                cell.right * outW - gapPx,
                cell.bottom * outH - gapPx,
            )
            if (dst.width() <= 2f || dst.height() <= 2f) return@forEachIndexed
            val bmp = decodeSampled(context, Uri.parse(item.contentUri), dst.width().toInt(), dst.height().toInt())
                ?: return@forEachIndexed
            val clipPath = Path().apply { addRoundRect(dst, cornerPx, cornerPx, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            val srcRect = centerCropRect(bmp.width, bmp.height, dst.width() / dst.height())
            canvas.drawBitmap(bmp, srcRect, dst, paint)
            canvas.restore()
            bmp.recycle()
        }

        val fileName = "Gallery_Collage_${System.currentTimeMillis()}.${exportSpec.format.extension}"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, exportSpec.format.mimeType)
            put(MediaStore.Images.Media.WIDTH, outW)
            put(MediaStore.Images.Media.HEIGHT, outH)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Gallery")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val outUri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (outUri == null) {
            canvasBitmap.recycle()
            return@withContext null
        }
        val format = when (exportSpec.format) {
            ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ExportFormat.PNG -> Bitmap.CompressFormat.PNG
            ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
            }
        }
        try {
            context.contentResolver.openOutputStream(outUri)?.use { stream ->
                canvasBitmap.compress(format, exportSpec.quality, stream)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.update(outUri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
        } catch (_: Throwable) {
            context.contentResolver.delete(outUri, null, null)
            return@withContext null
        } finally {
            canvasBitmap.recycle()
        }
        outUri
    }

    internal fun centerCropRect(srcW: Int, srcH: Int, targetAspect: Float): Rect {
        val srcAspect = srcW.toFloat() / srcH.toFloat().coerceAtLeast(1f)
        return if (srcAspect > targetAspect) {
            val cropW = (srcH * targetAspect).toInt().coerceIn(1, srcW)
            val left = (srcW - cropW) / 2
            Rect(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / targetAspect).toInt().coerceIn(1, srcH)
            val top = (srcH - cropH) / 2
            Rect(0, top, srcW, top + cropH)
        }
    }

    private fun decodeSampled(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= max(reqW, reqH).coerceAtLeast(256)) {
            sample *= 2
        }
        return try {
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        } catch (_: Throwable) {
            null
        }
    }
}
