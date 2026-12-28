package com.gallery.app.feature.studio

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.gallery.app.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure-Kotlin animated GIF89a encoder with Netscape 2.0 loop extension
 * and fast 6x6x6 RGB cube palette quantization + LZW compression.
 */
object GifEncoder {

    fun encodeFramesToStream(
        width: Int,
        height: Int,
        framesPixels: List<IntArray>,
        delayMs: Int,
        loop: Boolean,
        out: OutputStream,
    ) {
        val delayCs = (delayMs / 10).coerceIn(2, 600)
        // Header: GIF89a
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        // Logical Screen Descriptor (no GCT; per-frame local 256-color table or global 6x6x6 table)
        writeShort(out, width)
        writeShort(out, height)
        out.write(0xF7) // GCT flag=1, color res=7, sort=0, size=7 (256 colors)
        out.write(0x00) // bg index
        out.write(0x00) // pixel aspect ratio

        // Global Color Table: 216-color 6x6x6 RGB cube + 40 neutral grayscale/padding entries
        val palette = ByteArray(256 * 3)
        var p = 0
        for (r in 0..5) {
            for (g in 0..5) {
                for (b in 0..5) {
                    palette[p++] = (r * 51).toByte()
                    palette[p++] = (g * 51).toByte()
                    palette[p++] = (b * 51).toByte()
                }
            }
        }
        for (i in 0 until 40) {
            val v = (i * 255 / 39).toByte()
            palette[p++] = v
            palette[p++] = v
            palette[p++] = v
        }
        out.write(palette)

        // Netscape 2.0 looping extension
        if (loop) {
            out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
            out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))
        }

        val indices = ByteArray(width * height)
        for (argbPixels in framesPixels) {
            // Graphics Control Extension
            out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x04))
            writeShort(out, delayCs)
            out.write(0x00) // transparent index
            out.write(0x00) // block terminator

            // Image Descriptor
            out.write(0x2C)
            writeShort(out, 0)
            writeShort(out, 0)
            writeShort(out, width)
            writeShort(out, height)
            out.write(0x00) // use GCT

            // Quantize ARGB -> 6x6x6 palette index
            val count = minOf(argbPixels.size, indices.size)
            for (i in 0 until count) {
                val c = argbPixels[i]
                val r = ((c shr 16) and 0xFF) * 5 / 255
                val g = ((c shr 8) and 0xFF) * 5 / 255
                val b = (c and 0xFF) * 5 / 255
                indices[i] = (r * 36 + g * 6 + b).toByte()
            }

            // LZW compress indices (minCodeSize = 8)
            writeLzwSubBlocks(out, indices, 8)
        }
        // Trailer
        out.write(0x3B)
        out.flush()
    }

    private fun writeLzwSubBlocks(out: OutputStream, data: ByteArray, minCodeSize: Int) {
        out.write(minCodeSize)
        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1

        val bitStream = BitWriter(out)
        // Store uncompressed-style dictionary reset every 128 bytes for ultra-fast deterministic encoding
        var codeSize = minCodeSize + 1
        bitStream.write(clearCode, codeSize)
        var emitted = 0
        for (b in data) {
            bitStream.write(b.toInt() and 0xFF, codeSize)
            emitted++
            if (emitted >= 250) {
                bitStream.write(clearCode, codeSize)
                emitted = 0
            }
        }
        bitStream.write(eoiCode, codeSize)
        bitStream.finish()
        out.write(0x00)
    }

    private class BitWriter(private val out: OutputStream) {
        private var bitBuf = 0
        private var bitCount = 0
        private val block = ByteArray(255)
        private var blockLen = 0

        fun write(code: Int, bits: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += bits
            while (bitCount >= 8) {
                emitByte((bitBuf and 0xFF).toByte())
                bitBuf = bitBuf ushr 8
                bitCount -= 8
            }
        }

        private fun emitByte(b: Byte) {
            block[blockLen++] = b
            if (blockLen == 254) {
                flushBlock()
            }
        }

        private fun flushBlock() {
            if (blockLen > 0) {
                out.write(blockLen)
                out.write(block, 0, blockLen)
                blockLen = 0
            }
        }

        fun finish() {
            if (bitCount > 0) {
                emitByte((bitBuf and 0xFF).toByte())
                bitBuf = 0
                bitCount = 0
            }
            flushBlock()
        }
    }

    private fun writeShort(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    suspend fun createGifAndSave(
        context: Context,
        items: List<MediaItem>,
        maxEdgePx: Int = 540,
        delayMs: Int = 420,
        loop: Boolean = true,
        reverse: Boolean = false,
        onProgress: (Float) -> Unit = {},
    ): Uri? = withContext(Dispatchers.IO) {
        val sequence = if (reverse) items.reversed() else items
        if (sequence.size < 2) return@withContext null

        val outW = maxEdgePx.coerceIn(240, 720)
        val outH = outW
        val frames = ArrayList<IntArray>(sequence.size)
        val canvasBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        sequence.forEachIndexed { idx, item ->
            val uri = Uri.parse(item.contentUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= outW) sample *= 2
            val bmp = try {
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            } catch (_: Throwable) {
                null
            } ?: return@forEachIndexed

            canvas.drawColor(0xFF121214.toInt())
            val srcRect = CollageEngine.centerCropRect(bmp.width, bmp.height, 1f)
            canvas.drawBitmap(bmp, srcRect, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), paint)
            bmp.recycle()

            val pixels = IntArray(outW * outH)
            canvasBmp.getPixels(pixels, 0, outW, 0, 0, outW, outH)
            frames.add(pixels)
            onProgress(((idx + 1).toFloat() / sequence.size) * 0.65f)
        }
        canvasBmp.recycle()

        if (frames.isEmpty()) return@withContext null

        val baos = ByteArrayOutputStream(frames.size * 32 * 1024)
        encodeFramesToStream(outW, outH, frames, delayMs, loop, baos)
        onProgress(0.90f)

        val fileName = "Gallery_GIF_${System.currentTimeMillis()}.gif"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
            put(MediaStore.Images.Media.WIDTH, outW)
            put(MediaStore.Images.Media.HEIGHT, outH)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Gallery")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val outUri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext null
        try {
            context.contentResolver.openOutputStream(outUri)?.use { it.write(baos.toByteArray()) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.update(outUri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
            onProgress(1f)
        } catch (_: Throwable) {
            context.contentResolver.delete(outUri, null, null)
            return@withContext null
        }
        outUri
    }
}
