package com.example.domain.audio

import com.example.domain.quran.MushafFormatting
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class AudioManifestFileEntry(
    val url: String,
    val size: Long,
    val sha256: String,
) {
    val safeFileName: String?
        get() = extractSafeFileName(url)

    fun isValid(requireHttps: Boolean = true): Boolean {
        val trimmedUrl = url.trim()
        val schemeOk = if (requireHttps) {
            trimmedUrl.startsWith("https://", ignoreCase = true)
        } else {
            trimmedUrl.startsWith("https://", ignoreCase = true) ||
                trimmedUrl.startsWith("http://", ignoreCase = true)
        }
        if (!schemeOk) return false
        if (size <= 0L) return false
        if (!SHA256_REGEX.matches(sha256.trim().lowercase(Locale.US))) return false
        return safeFileName != null
    }

    companion object {
        private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")
        private val SAFE_NAME_REGEX = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,127}$")

        fun extractSafeFileName(url: String): String? {
            val withoutQuery = url.substringBefore('?').substringBefore('#').trim()
            val candidate = withoutQuery.substringAfterLast('/').trim()
            if (candidate.isEmpty() || candidate.contains("..") || !SAFE_NAME_REGEX.matches(candidate)) {
                return null
            }
            return candidate
        }
    }
}

data class AudioManifestAdhanEntry(
    val id: String,
    val author: String,
    val normal: AudioManifestFileEntry,
    val fajr: AudioManifestFileEntry,
)

data class AudioManifestRuqyahEntry(
    val id: String,
    val author: String,
    val file: AudioManifestFileEntry,
)

data class AudioManifest(
    val version: Int,
    val adhan: List<AudioManifestAdhanEntry>,
    val ruqyah: List<AudioManifestRuqyahEntry>,
)

object AudioManifestParser {
    private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,64}$")

    fun parse(rawJson: String, requireHttps: Boolean = true): AudioManifest? {
        if (rawJson.isBlank()) return null
        return runCatching {
            val root = JSONObject(rawJson)
            val version = root.optInt("version", 0)
            if (version <= 0) return null

            val adhanArray = root.optJSONArray("adhan") ?: JSONArray()
            val adhanList = buildList {
                for (i in 0 until adhanArray.length()) {
                    val obj = adhanArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val author = obj.optString("author").trim()
                    if (!SAFE_ID_REGEX.matches(id) || author.isEmpty()) continue
                    val normal = parseFileEntry(obj.optJSONObject("normal"), requireHttps) ?: continue
                    val fajr = parseFileEntry(obj.optJSONObject("fajr"), requireHttps) ?: continue
                    add(
                        AudioManifestAdhanEntry(
                            id = id,
                            author = author,
                            normal = normal,
                            fajr = fajr,
                        ),
                    )
                }
            }

            val ruqyahArray = root.optJSONArray("ruqyah") ?: JSONArray()
            val ruqyahList = buildList {
                for (i in 0 until ruqyahArray.length()) {
                    val obj = ruqyahArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val author = obj.optString("author").trim()
                    if (!SAFE_ID_REGEX.matches(id) || author.isEmpty()) continue
                    val file = parseFileEntry(obj.optJSONObject("file"), requireHttps) ?: continue
                    add(
                        AudioManifestRuqyahEntry(
                            id = id,
                            author = author,
                            file = file,
                        ),
                    )
                }
            }

            AudioManifest(
                version = version,
                adhan = adhanList,
                ruqyah = ruqyahList,
            )
        }.getOrNull()
    }

    private fun parseFileEntry(obj: JSONObject?, requireHttps: Boolean): AudioManifestFileEntry? {
        if (obj == null) return null
        val entry = AudioManifestFileEntry(
            url = obj.optString("url").trim(),
            size = obj.optLong("size", -1L),
            sha256 = obj.optString("sha256").trim().lowercase(Locale.US),
        )
        return entry.takeIf { it.isValid(requireHttps = requireHttps) }
    }
}

sealed interface AudioItemDownloadState {
    data object NotDownloaded : AudioItemDownloadState

    data class Downloading(
        val progressPercent: Int,
    ) : AudioItemDownloadState

    data class Downloaded(
        val sizeBytes: Long,
    ) : AudioItemDownloadState

    data class Failed(
        val messageAr: String = FAILED_MESSAGE_AR,
    ) : AudioItemDownloadState

    companion object {
        const val FAILED_MESSAGE_AR = "فشل التحميل، حاول تاني"
    }
}

enum class AudioDownloadCategory {
    ADHAN_NORMAL,
    ADHAN_FAJR,
    RUQYAH,
}

data class DownloadableAudioItem(
    val key: String,
    val category: AudioDownloadCategory,
    val itemId: String,
    val authorAr: String,
    val variantLabelAr: String,
    val fileEntry: AudioManifestFileEntry,
)

enum class AudioNetworkType {
    WIFI,
    CELLULAR,
    NONE,
}

object AudioSha256 {
    private const val BUFFER_SIZE = 64 * 1024

    fun computeHex(file: File): String? {
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered(BUFFER_SIZE).use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString(separator = "") { b -> "%02x".format(b) }
        }.getOrNull()
    }

    fun verify(file: File, expectedSize: Long, expectedSha256: String): Boolean {
        if (!file.exists() || !file.isFile) return false
        if (expectedSize <= 0L || file.length() != expectedSize) return false
        val normalizedExpected = expectedSha256.trim().lowercase(Locale.US)
        if (normalizedExpected.length != 64) return false
        val actual = computeHex(file) ?: return false
        return actual == normalizedExpected
    }
}

object AudioSizeFormatter {
    fun toArabicDigits(value: String): String =
        buildString(value.length) {
            value.forEach { ch ->
                when {
                    ch in '0'..'9' -> append(('٠'.code + (ch - '0')).toChar())
                    ch == '.' -> append('٫')
                    else -> append(ch)
                }
            }
        }

    fun formatArabicBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "${MushafFormatting.toArabicIndicDigits(safe.toInt())} بايت"
            safe < 1024L * 1024L -> {
                val kb = safe / 1024.0
                val text = if (kb >= 100) String.format(Locale.US, "%.0f", kb)
                else String.format(Locale.US, "%.1f", kb)
                "${toArabicDigits(text)} ك.ب"
            }
            else -> {
                val mb = safe / (1024.0 * 1024.0)
                val text = String.format(Locale.US, "%.1f", mb)
                "${toArabicDigits(text)} م.ب"
            }
        }
    }

    fun formatProgressLabelAr(progressPercent: Int): String {
        val clamped = progressPercent.coerceIn(0, 100)
        return "جاري التحميل ${MushafFormatting.toArabicIndicDigits(clamped)}٪"
    }
}
