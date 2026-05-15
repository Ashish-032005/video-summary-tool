package com.smartvideo.summarization.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.media.Image
import androidx.camera.core.ImageProxy
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object BitmapUtils {

    /** Safe decode of byte array; returns null on failure. */
    fun decodeSafely(bytes: ByteArray): Bitmap? = try {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (t: Throwable) {
        Timber.e(t, "Failed to decode bitmap bytes")
        null
    }

    /** Encode bitmap to JPEG byte array at given quality. */
    fun encodeJpeg(bitmap: Bitmap, quality: Int = 85): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        return baos.toByteArray()
    }

    /** Save bitmap to a file (JPEG). Returns the file or null on error. */
    fun saveJpeg(bitmap: Bitmap, file: File, quality: Int = 85): File? = try {
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        file
    } catch (t: Throwable) {
        Timber.e(t, "Failed to save bitmap")
        null
    }

    /** Resize keeping aspect ratio so max side equals [maxSide]. */
    fun resizeMaxSide(src: Bitmap, maxSide: Int): Bitmap {
        val w = src.width
        val h = src.height
        val scale = maxSide.toFloat() / maxOf(w, h)
        if (scale >= 1f) return src
        val nw = (w * scale).toInt().coerceAtLeast(1)
        val nh = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }

    /** Rotate the bitmap by [degrees]. */
    fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }

    /** Crop with bounds clamped to image. */
    fun safeCrop(bitmap: Bitmap, rect: Rect): Bitmap? {
        val x = rect.left.coerceAtLeast(0)
        val y = rect.top.coerceAtLeast(0)
        val r = rect.right.coerceAtMost(bitmap.width)
        val b = rect.bottom.coerceAtMost(bitmap.height)
        if (r <= x || b <= y) return null
        return try {
            Bitmap.createBitmap(bitmap, x, y, r - x, b - y)
        } catch (t: Throwable) {
            Timber.e(t, "safeCrop failed")
            null
        }
    }

    /** Convert CameraX ImageProxy (YUV_420_888) to Bitmap with correct rotation. */
    fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap? {
        val image: Image = imageProxy.image ?: return null
        val nv21 = yuv420ToNv21(image)
        val yuvImage = android.graphics.YuvImage(
            nv21, android.graphics.ImageFormat.NV21,
            image.width, image.height, null
        )
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, image.width, image.height), 90, out)
        val bytes = out.toByteArray()
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val deg = imageProxy.imageInfo.rotationDegrees
        return rotate(bmp, deg)
    }

    private fun yuv420ToNv21(image: Image): ByteArray {
        val crop = image.cropRect
        val width = crop.width()
        val height = crop.height()
        val planes = image.planes
        val data = ByteArray(width * height * 3 / 2)
        val rowData = ByteArray(planes[0].rowStride)

        var channelOffset = 0
        var outputStride = 1
        for (i in 0..2) {
            when (i) {
                0 -> { channelOffset = 0; outputStride = 1 }
                1 -> { channelOffset = width * height + 1; outputStride = 2 }
                2 -> { channelOffset = width * height; outputStride = 2 }
            }
            val buffer = planes[i].buffer
            val rowStride = planes[i].rowStride
            val pixelStride = planes[i].pixelStride
            val shift = if (i == 0) 0 else 1
            val w = width shr shift
            val h = height shr shift
            buffer.position((crop.top shr shift) * rowStride + (crop.left shr shift) * pixelStride)
            for (row in 0 until h) {
                val length: Int
                if (pixelStride == 1 && outputStride == 1) {
                    length = w
                    buffer.get(data, channelOffset, length)
                    channelOffset += length
                } else {
                    length = (w - 1) * pixelStride + 1
                    buffer.get(rowData, 0, length)
                    for (col in 0 until w) {
                        data[channelOffset] = rowData[col * pixelStride]
                        channelOffset += outputStride
                    }
                }
                if (row < h - 1) buffer.position(buffer.position() + rowStride - length)
            }
        }
        return data
    }
}
