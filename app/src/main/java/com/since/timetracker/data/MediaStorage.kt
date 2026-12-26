package com.since.timetracker.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object MediaStorage {
    private const val DIR_PHOTOS = "photos"
    private const val MAX_DIM = 1400
    private const val JPEG_QUALITY = 80
    private const val MAX_BACKUP_PHOTO_BYTES = 1_500_000 // ~1.5 MB per photo in JSON backup

    private fun photosDir(context: Context): File {
        val dir = File(context.filesDir, DIR_PHOTOS)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun photoFile(context: Context, fileName: String): File =
        File(photosDir(context), fileName)

    /**
     * Copies & downscales a gallery image into app-private offline storage.
     */
    fun savePickedPhoto(context: Context, uri: Uri): PhotoItem? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            // decodeStream always returns null when only reading bounds, so check the stream and size instead
            val boundsStream = context.contentResolver.openInputStream(uri) ?: return null
            boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIM, MAX_DIM)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val scaled = applyExifOrientation(context, uri, scaleDownIfNeeded(bitmap, MAX_DIM))
            val id = newMomentId()
            val fileName = "p_$id.jpg"
            val outFile = photoFile(context, fileName)
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()

            PhotoItem(id = id, fileName = fileName, addedAt = System.currentTimeMillis())
        } catch (_: Exception) {
            null
        }
    }

    fun loadBitmap(context: Context, fileName: String, maxSize: Int = 600): Bitmap? {
        val file = photoFile(context, fileName)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSize, maxSize)
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    fun deletePhoto(context: Context, fileName: String) {
        try {
            val file = photoFile(context, fileName)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
            // Ignore cleanup errors
        }
    }

    fun encodePhotoBase64(context: Context, fileName: String): String? {
        val file = photoFile(context, fileName)
        if (!file.exists() || file.length() > MAX_BACKUP_PHOTO_BYTES) return null
        return try {
            val bytes = file.readBytes()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodePhotoBase64(context: Context, fileName: String, base64: String): Boolean {
        if (base64.isBlank()) return false
        return try {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty() || bytes.size > MAX_BACKUP_PHOTO_BYTES * 2) return false
            val outFile = photoFile(context, safeName)
            outFile.writeBytes(bytes)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun bitmapToBytes(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        return stream.toByteArray()
    }

    /** Cameras often store photos sideways with a rotation tag, which re-encoding would drop. */
    private fun applyExifOrientation(context: Context, uri: Uri, src: Bitmap): Bitmap {
        val exif = try {
            context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
        } catch (_: Exception) {
            null
        } ?: return src
        val degrees = exif.rotationDegrees
        val flipped = exif.isFlipped
        if (degrees == 0 && !flipped) return src
        val matrix = Matrix().apply {
            if (flipped) postScale(-1f, 1f)
            postRotate(degrees.toFloat())
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, newW, newH, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
