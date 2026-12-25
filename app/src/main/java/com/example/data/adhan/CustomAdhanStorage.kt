package com.example.data.adhan

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.domain.adhan.CustomAdhanRecording
import java.io.File
import java.util.UUID

sealed interface CustomAdhanImportResult {
    data class Success(val recording: CustomAdhanRecording) : CustomAdhanImportResult
    data class Error(val messageAr: String) : CustomAdhanImportResult
}

/**
 * Manages offline local storage for user-imported and microphone-recorded custom Adhan audio files
 * inside app-private internal storage (`filesDir/custom_adhan`).
 */
class CustomAdhanStorage(
    private val context: Context,
) {
    private val appContext = context.applicationContext

    fun getCustomAdhanDir(): File {
        val dir = File(appContext.filesDir, CUSTOM_ADHAN_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun resolveAudioFile(fileName: String): File {
        return File(getCustomAdhanDir(), fileName)
    }

    fun createRecordingOutputFile(): File {
        val id = UUID.randomUUID().toString().replace("-", "").take(12)
        return File(getCustomAdhanDir(), "rec_$id.m4a")
    }

    fun importFromUri(
        uri: Uri,
        displayNameAr: String,
    ): CustomAdhanImportResult {
        val cleanName = displayNameAr.trim()
        if (cleanName.isEmpty()) {
            return CustomAdhanImportResult.Error("يُرجى إدخال اسم واضح للتسجيل المخصص.")
        }

        val mimeType = runCatching { appContext.contentResolver.getType(uri) }.getOrNull()
        val ext = when {
            mimeType == null -> "mp3"
            mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "mp3"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) ||
                mimeType.contains("aac", ignoreCase = true) -> "m4a"
            mimeType.contains("wav", ignoreCase = true) -> "wav"
            mimeType.contains("ogg", ignoreCase = true) -> "ogg"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "mp3"
        }

        val id = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val fileName = "$id.$ext"
        val destFile = File(getCustomAdhanDir(), fileName)

        val copiedOk = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
                true
            } ?: false
        }.getOrDefault(false)

        if (!copiedOk || !destFile.exists() || destFile.length() <= 0L) {
            runCatching { destFile.delete() }
            return CustomAdhanImportResult.Error("تعذر قراءة الملف الصوتي المختار. تأكد من أن الملف صالح وغير تالف.")
        }

        val durationMs = extractDurationMs(destFile)
        val recording = CustomAdhanRecording(
            id = id,
            displayNameAr = cleanName,
            fileName = fileName,
            durationMs = durationMs,
            createdAtEpochMs = System.currentTimeMillis(),
        )
        return CustomAdhanImportResult.Success(recording)
    }

    fun finalizeRecordedFile(
        recordedFile: File,
        displayNameAr: String,
        fallbackDurationMs: Long = 0L,
    ): CustomAdhanImportResult {
        val cleanName = displayNameAr.trim()
        if (cleanName.isEmpty()) {
            return CustomAdhanImportResult.Error("يُرجى إدخال اسم واضح للتسجيل المخصص.")
        }
        if (!recordedFile.exists() || recordedFile.length() <= 0L) {
            return CustomAdhanImportResult.Error("الملف المسجل غير موجود أو فارغ. يُرجى إعادة التسجيل.")
        }

        val id = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val fileName = "$id.m4a"
        val finalFile = File(getCustomAdhanDir(), fileName)
        val movedOk = if (recordedFile.parentFile?.absolutePath == getCustomAdhanDir().absolutePath) {
            recordedFile.renameTo(finalFile) || runCatching {
                recordedFile.copyTo(finalFile, overwrite = true)
                recordedFile.delete()
                true
            }.getOrDefault(false)
        } else {
            runCatching {
                recordedFile.copyTo(finalFile, overwrite = true)
                recordedFile.delete()
                true
            }.getOrDefault(false)
        }

        if (!movedOk || !finalFile.exists() || finalFile.length() <= 0L) {
            return CustomAdhanImportResult.Error("تعذر حفظ التسجيل الصوتي داخل ذاكرة التطبيق.")
        }

        val durationMs = extractDurationMs(finalFile).let { measured ->
            if (measured > 0L) measured else fallbackDurationMs.coerceAtLeast(0L)
        }

        return CustomAdhanImportResult.Success(
            CustomAdhanRecording(
                id = id,
                displayNameAr = cleanName,
                fileName = fileName,
                durationMs = durationMs,
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    fun deleteAudioFile(fileName: String) {
        if (fileName.isBlank()) return
        runCatching {
            val file = File(getCustomAdhanDir(), fileName)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    private fun extractDurationMs(file: File): Long {
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(0L)
                    ?: 0L
            } finally {
                retriever.release()
            }
        }.getOrDefault(0L)
    }

    companion object {
        const val CUSTOM_ADHAN_DIR_NAME = "custom_adhan"
    }
}
