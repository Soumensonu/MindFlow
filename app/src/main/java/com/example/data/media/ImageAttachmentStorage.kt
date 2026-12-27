package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/**
 * Copies user-picked Photo Picker images into internal app storage (`filesDir/mindflow_images/`)
 * so attachments remain 100% offline, durable, and fast to render with zero storage permissions.
 */
class ImageAttachmentStorage(private val context: Context) {

    private val imagesDir: File
        get() = File(context.filesDir, IMAGES_FOLDER_NAME).apply {
            if (!exists()) mkdirs()
        }

    private val bitmapCache = object : LruCache<String, ImageBitmap>(24) {}

    suspend fun copyPickedImageToInternal(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val destination = File(imagesDir, "img_${UUID.randomUUID()}.jpg")
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }

            if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight)
                var sampleSize = 1
                while (maxDim / sampleSize > MAX_IMAGE_DIMENSION_PX) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
                if (rawBitmap != null) {
                    val rotated = applyExifRotation(uri, rawBitmap)
                    FileOutputStream(destination).use { out ->
                        rotated.compress(Bitmap.CompressFormat.JPEG, 86, out)
                    }
                    if (rotated !== rawBitmap) rawBitmap.recycle()
                    rotated.recycle()
                    return@withContext destination.absolutePath
                }
            }

            // Fallback raw copy if Bitmap decode wasn't available
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            destination.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadImageBitmap(path: String, maxDimensionPx: Int = 640): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val cacheKey = "${path}_$maxDimensionPx"
            bitmapCache.get(cacheKey)?.let { return@withContext it }

            val file = File(path)
            if (!file.exists()) return@withContext null

            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                val maxDim = max(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxDim / sample > maxDimensionPx) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bitmap = BitmapFactory.decodeFile(path, opts) ?: return@withContext null
                val imageBitmap = bitmap.asImageBitmap()
                bitmapCache.put(cacheKey, imageBitmap)
                imageBitmap
            } catch (_: Exception) {
                null
            }
        }

    private fun applyExifRotation(uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) return bitmap
            val matrix = Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    data class ImageStorageStats(
        val fileCount: Int,
        val totalBytes: Long,
    )

    data class CleanupResult(
        val deletedFiles: Int,
        val freedBytes: Long,
    )

    fun imagesDirectory(): File = imagesDir

    suspend fun getStorageStats(): ImageStorageStats = withContext(Dispatchers.IO) {
        val files = imagesDir.listFiles()?.filter { it.isFile }.orEmpty()
        ImageStorageStats(
            fileCount = files.size,
            totalBytes = files.sumOf { it.length() },
        )
    }

    suspend fun deleteUnusedImages(referencedPaths: Set<String>): CleanupResult =
        withContext(Dispatchers.IO) {
            val normalizedRefs = referencedPaths.mapNotNull { path ->
                runCatching { File(path).canonicalPath }.getOrNull()
            }.toSet()
            var deleted = 0
            var freed = 0L
            imagesDir.listFiles()?.filter { it.isFile }?.forEach { file ->
                val canonical = runCatching { file.canonicalPath }.getOrNull() ?: return@forEach
                if (canonical !in normalizedRefs) {
                    val size = file.length()
                    if (file.delete()) {
                        deleted++
                        freed += size
                    }
                }
            }
            if (deleted > 0) {
                bitmapCache.evictAll()
            }
            CleanupResult(deletedFiles = deleted, freedBytes = freed)
        }

    suspend fun saveRestoredImageBytes(extension: String, bytes: ByteArray): String? =
        withContext(Dispatchers.IO) {
            try {
                val safeExt = extension.lowercase().replace(Regex("[^a-z0-9]"), "").ifEmpty { "jpg" }
                val dest = File(imagesDir, "img_${UUID.randomUUID()}.$safeExt")
                FileOutputStream(dest).use { out ->
                    out.write(bytes)
                    out.flush()
                }
                dest.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    companion object {
        private const val IMAGES_FOLDER_NAME = "mindflow_images"
        private const val MAX_IMAGE_DIMENSION_PX = 1280
    }
}
