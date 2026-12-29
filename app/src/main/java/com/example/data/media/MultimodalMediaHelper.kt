package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class PreparedMultimodalMedia(
    val base64Data: String,
    val mimeType: String,
    val displayName: String,
    val sizeBytes: Long,
    val previewBitmap: Bitmap? = null,
)

/**
 * Zero-extra-dependency media preparation helper for Gemini multimodal `inlineData` requests.
 * - Images: safely downsamples & scales to max ~1280px side, JPEG compressed.
 * - PDFs: checks a safe file size cap (8 MB) before base64 encoding.
 */
object MultimodalMediaHelper {
    private const val MAX_IMAGE_SIDE_PX = 1280
    private const val IMAGE_JPEG_QUALITY = 80
    const val MAX_PDF_BYTES = 8L * 1024L * 1024L // 8 MB safe inlineData limit
    private const val MAX_IMAGE_BYTES = 4L * 1024L * 1024L
    private const val CAMERA_DIR_NAME = "mindflow_camera"

    fun createTempCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, CAMERA_DIR_NAME).apply { mkdirs() }
        // Clean old temp captures quietly
        dir.listFiles()?.forEach { file ->
            if (System.currentTimeMillis() - file.lastModified() > 24L * 60L * 60L * 1000L) {
                runCatching { file.delete() }
            }
        }
        val imageFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile,
        )
    }

    suspend fun prepareImageForGemini(context: Context, uri: Uri): Result<PreparedMultimodalMedia> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Could not open selected image."))

                val rawW = boundsOpts.outWidth
                val rawH = boundsOpts.outHeight
                if (rawW <= 0 || rawH <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Selected file is not a valid image."))
                }

                var sampleSize = 1
                while (max(rawW / sampleSize, rawH / sampleSize) > MAX_IMAGE_SIDE_PX * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Could not decode image."))

                val oriented = rotateIfNeeded(decoded, resolver.openInputStream(uri))
                val scaled = scaleDownIfNeeded(oriented, MAX_IMAGE_SIDE_PX)
                if (scaled !== oriented) oriented.recycle()
                if (oriented !== decoded && decoded !== scaled) decoded.recycle()

                val jpegBytes = ByteArrayOutputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, IMAGE_JPEG_QUALITY, out)
                    out.toByteArray()
                }
                if (jpegBytes.size > MAX_IMAGE_BYTES) {
                    // Re-compress more aggressively if still unusually large
                    val tighter = ByteArrayOutputStream().use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 60, out)
                        out.toByteArray()
                    }
                    if (tighter.size > MAX_IMAGE_BYTES) {
                        scaled.recycle()
                        return@withContext Result.failure(IllegalArgumentException("Compressed image is still too large."))
                    }
                    val b64 = Base64.encodeToString(tighter, Base64.NO_WRAP)
                    val thumb = createThumbnail(scaled)
                    if (thumb !== scaled) scaled.recycle()
                    return@withContext Result.success(
                        PreparedMultimodalMedia(
                            base64Data = b64,
                            mimeType = "image/jpeg",
                            displayName = queryDisplayName(context, uri).ifBlank { "Image" },
                            sizeBytes = tighter.size.toLong(),
                            previewBitmap = thumb,
                        )
                    )
                }

                val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                val thumb = createThumbnail(scaled)
                if (thumb !== scaled) scaled.recycle()
                Result.success(
                    PreparedMultimodalMedia(
                        base64Data = b64,
                        mimeType = "image/jpeg",
                        displayName = queryDisplayName(context, uri).ifBlank { "Image" },
                        sizeBytes = jpegBytes.size.toLong(),
                        previewBitmap = thumb,
                    )
                )
            } catch (ex: OutOfMemoryError) {
                Result.failure(IllegalStateException("Image is too large to process on this device."))
            } catch (ex: Exception) {
                Result.failure(ex)
            }
        }

    suspend fun preparePdfForGemini(context: Context, uri: Uri): Result<PreparedMultimodalMedia> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val displayName = queryDisplayName(context, uri).ifBlank { "Document.pdf" }
                val knownSize = queryFileSize(context, uri)
                if (knownSize > MAX_PDF_BYTES) {
                    val mb = String.format(java.util.Locale.US, "%.1f", knownSize / (1024f * 1024f))
                    return@withContext Result.failure(
                        IllegalArgumentException("PDF is $mb MB (max 8 MB). Pick a smaller PDF or split pages first.")
                    )
                }

                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_PDF_BYTES) {
                            throw IllegalArgumentException("PDF exceeds the 8 MB limit. Please choose a smaller file.")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: return@withContext Result.failure(IllegalArgumentException("Could not open selected PDF file."))

                if (bytes.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("Selected PDF file is empty."))
                }

                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                Result.success(
                    PreparedMultimodalMedia(
                        base64Data = b64,
                        mimeType = "application/pdf",
                        displayName = displayName,
                        sizeBytes = bytes.size.toLong(),
                        previewBitmap = null,
                    )
                )
            } catch (ex: OutOfMemoryError) {
                Result.failure(IllegalStateException("PDF is too large to load into memory."))
            } catch (ex: Exception) {
                Result.failure(ex)
            }
        }

    private fun scaleDownIfNeeded(src: Bitmap, maxSidePx: Int): Bitmap {
        val longest = max(src.width, src.height)
        if (longest <= maxSidePx) return src
        val ratio = maxSidePx.toFloat() / longest.toFloat()
        val targetW = (src.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (src.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, targetW, targetH, true)
    }

    private fun createThumbnail(src: Bitmap): Bitmap = scaleDownIfNeeded(src, 480)

    private fun rotateIfNeeded(bitmap: Bitmap, stream: java.io.InputStream?): Bitmap {
        if (stream == null) return bitmap
        return try {
            stream.use { input ->
                val exif = android.media.ExifInterface(input)
                val orientation = exif.getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL,
                )
                val degrees = when (orientation) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                if (degrees == 0f) bitmap
                else {
                    val matrix = Matrix().apply { postRotate(degrees) }
                    Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                }
            }
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()?.trim().orEmpty()
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }
}
