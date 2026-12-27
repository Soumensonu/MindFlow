package com.example.data.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

/**
 * Stores per-node `.m4a` voice notes in internal app storage (`filesDir/mindflow_voice/`)
 * so recordings stay 100% offline, durable, and never require broad storage permissions.
 */
class VoiceNoteStorage(private val context: Context) {

    private val voiceDir: File
        get() = File(context.filesDir, VOICE_FOLDER_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun createNewVoiceFile(): File {
        return File(voiceDir, "voice_${UUID.randomUUID()}.m4a")
    }

    fun exists(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val file = File(path)
        return file.exists() && file.isFile && file.length() > 0L
    }

    suspend fun deleteFile(path: String?): Boolean = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext false
        runCatching {
            val dirCanonical = voiceDir.canonicalPath
            val file = File(path)
            val fileCanonical = file.canonicalPath
            if (fileCanonical.startsWith(dirCanonical) && file.exists()) {
                file.delete()
            } else {
                false
            }
        }.getOrDefault(false)
    }

    suspend fun saveRestoredVoiceBytes(extension: String, bytes: ByteArray): String? =
        withContext(Dispatchers.IO) {
            try {
                val safeExt = extension.lowercase(Locale.ROOT)
                    .replace(Regex("[^a-z0-9]"), "")
                    .ifEmpty { "m4a" }
                val dest = File(voiceDir, "voice_${UUID.randomUUID()}.$safeExt")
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
        private const val VOICE_FOLDER_NAME = "mindflow_voice"

        fun formatDuration(durationMs: Long): String {
            val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }
}
