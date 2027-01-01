package com.example.domain.adhan

import androidx.annotation.RawRes
import com.example.R
import com.example.domain.audio.AudioSha256
import com.example.domain.prayer.PrayerType
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Built-in offline muezzin bundled inside `res/raw` (only Makkah remains bundled to keep APK small).
 * Additional muezzins are fetched from `audio_manifest.json` and stored verified in `filesDir/audio/adhan/`.
 */
enum class BuiltInMuezzin(
    val id: String,
    val displayNameAr: String,
    @RawRes val normalRawResId: Int,
    @RawRes val fajrRawResId: Int,
) {
    MAKKAH(
        id = "makkah",
        displayNameAr = "الحرم المكي",
        normalRawResId = R.raw.adhan_makkah,
        fajrRawResId = R.raw.adhan_makkah_fajr,
    );

    fun rawResFor(useFajrVariant: Boolean): Int =
        if (useFajrVariant) fajrRawResId else normalRawResId

    companion object {
        val DEFAULT: BuiltInMuezzin = MAKKAH

        fun findById(id: String?): BuiltInMuezzin? {
            if (id.isNullOrBlank()) return null
            return entries.firstOrNull { it.id == id }
        }
    }
}

/**
 * Metadata for a manifest-downloaded and SHA-256 verified muezzin stored in `filesDir/audio/adhan/`.
 */
data class DownloadedMuezzin(
    val id: String,
    val displayNameAr: String,
    val normalFileName: String? = null,
    val fajrFileName: String? = null,
    val normalSizeBytes: Long = 0L,
    val fajrSizeBytes: Long = 0L,
    val normalSha256: String = "",
    val fajrSha256: String = "",
) {
    val hasNormal: Boolean
        get() = !normalFileName.isNullOrBlank() && normalSizeBytes > 0L && normalSha256.length == 64

    val hasFajr: Boolean
        get() = !fajrFileName.isNullOrBlank() && fajrSizeBytes > 0L && fajrSha256.length == 64

    fun fileNameFor(useFajrVariant: Boolean): String? =
        if (useFajrVariant) {
            fajrFileName?.takeIf { hasFajr } ?: normalFileName?.takeIf { hasNormal }
        } else {
            normalFileName?.takeIf { hasNormal } ?: fajrFileName?.takeIf { hasFajr }
        }

    fun sizeFor(useFajrVariant: Boolean): Long =
        if (useFajrVariant) {
            if (hasFajr) fajrSizeBytes else normalSizeBytes
        } else {
            if (hasNormal) normalSizeBytes else fajrSizeBytes
        }

    fun sha256For(useFajrVariant: Boolean): String =
        if (useFajrVariant) {
            if (hasFajr) fajrSha256 else normalSha256
        } else {
            if (hasNormal) normalSha256 else fajrSha256
        }

    fun availabilitySummaryAr(): String = when {
        hasNormal && hasFajr -> "العادي والفجر محمّلان"
        hasNormal -> "العادي محمّل"
        hasFajr -> "الفجر محمّل"
        else -> "غير محمّل"
    }
}

/**
 * Metadata for a user-uploaded or microphone-recorded custom Adhan file stored offline in internal storage.
 */
data class CustomAdhanRecording(
    val id: String,
    val displayNameAr: String,
    val fileName: String,
    val durationMs: Long = 0L,
    val createdAtEpochMs: Long = 0L,
)

/**
 * Persisted Adhan sound configuration: global default + optional per-prayer overrides +
 * downloaded verified muezzins + custom audio entries.
 */
data class AdhanSoundPreferences(
    val globalSoundId: String = DEFAULT_MUEZZIN_ID,
    val perPrayerOverrides: Map<PrayerType, String?> = emptyMap(),
    val customRecordings: List<CustomAdhanRecording> = emptyList(),
    val downloadedMuezzins: List<DownloadedMuezzin> = emptyList(),
) {
    val normalizedGlobalSoundId: String
        get() = normalizeSoundId(globalSoundId, customRecordings, downloadedMuezzins)

    fun overrideFor(prayerType: PrayerType): String? {
        val raw = perPrayerOverrides[prayerType]?.takeIf { it.isNotBlank() } ?: return null
        return raw.takeIf { isKnownSoundId(it, customRecordings, downloadedMuezzins) }
    }

    fun effectiveSoundIdFor(prayerType: PrayerType): String =
        overrideFor(prayerType) ?: normalizedGlobalSoundId

    fun hasCustomOverrideFor(prayerType: PrayerType): Boolean =
        overrideFor(prayerType) != null

    fun displayNameArFor(prayerType: PrayerType): String =
        resolveDisplayNameAr(effectiveSoundIdFor(prayerType), customRecordings, downloadedMuezzins)

    fun globalDisplayNameAr(): String =
        resolveDisplayNameAr(normalizedGlobalSoundId, customRecordings, downloadedMuezzins)

    companion object {
        const val DEFAULT_MUEZZIN_ID = "makkah"
        const val LEGACY_DEFAULT_SOUND_ID = "adhan_full_default"

        val OBLIGATORY_PRAYERS: List<PrayerType> = listOf(
            PrayerType.FAJR,
            PrayerType.DHUHR,
            PrayerType.ASR,
            PrayerType.MAGHRIB,
            PrayerType.ISHA,
        )

        fun isKnownSoundId(
            soundId: String?,
            customRecordings: List<CustomAdhanRecording>,
            downloadedMuezzins: List<DownloadedMuezzin> = emptyList(),
        ): Boolean {
            if (soundId.isNullOrBlank()) return false
            if (soundId == LEGACY_DEFAULT_SOUND_ID) return true
            if (BuiltInMuezzin.findById(soundId) != null) return true
            if (downloadedMuezzins.any { it.id == soundId }) return true
            return customRecordings.any { it.id == soundId }
        }

        fun normalizeSoundId(
            rawId: String?,
            customRecordings: List<CustomAdhanRecording>,
            downloadedMuezzins: List<DownloadedMuezzin> = emptyList(),
        ): String {
            if (rawId.isNullOrBlank() || rawId == LEGACY_DEFAULT_SOUND_ID) {
                return DEFAULT_MUEZZIN_ID
            }
            if (BuiltInMuezzin.findById(rawId) != null) return rawId
            if (downloadedMuezzins.any { it.id == rawId }) return rawId
            if (customRecordings.any { it.id == rawId }) return rawId
            return DEFAULT_MUEZZIN_ID
        }

        fun resolveDisplayNameAr(
            soundId: String?,
            customRecordings: List<CustomAdhanRecording>,
            downloadedMuezzins: List<DownloadedMuezzin> = emptyList(),
        ): String {
            val normalized = normalizeSoundId(soundId, customRecordings, downloadedMuezzins)
            BuiltInMuezzin.findById(normalized)?.let { return it.displayNameAr }
            downloadedMuezzins.firstOrNull { it.id == normalized }?.let { return it.displayNameAr }
            customRecordings.firstOrNull { it.id == normalized }?.let { return it.displayNameAr }
            return BuiltInMuezzin.DEFAULT.displayNameAr
        }

        fun encodeCustomRecordingsJson(recordings: List<CustomAdhanRecording>): String {
            val array = JSONArray()
            recordings.forEach { rec ->
                val obj = JSONObject().apply {
                    put("id", rec.id)
                    put("displayNameAr", rec.displayNameAr)
                    put("fileName", rec.fileName)
                    put("durationMs", rec.durationMs)
                    put("createdAtEpochMs", rec.createdAtEpochMs)
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeCustomRecordingsJson(rawJson: String?): List<CustomAdhanRecording> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val name = obj.optString("displayNameAr").trim()
                        val fileName = obj.optString("fileName").trim()
                        if (id.isNotEmpty() && name.isNotEmpty() && fileName.isNotEmpty()) {
                            add(
                                CustomAdhanRecording(
                                    id = id,
                                    displayNameAr = name,
                                    fileName = fileName,
                                    durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
                                    createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L).coerceAtLeast(0L),
                                ),
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun encodeDownloadedMuezzinsJson(muezzins: List<DownloadedMuezzin>): String {
            val array = JSONArray()
            muezzins.forEach { m ->
                array.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("displayNameAr", m.displayNameAr)
                        put("normalFileName", m.normalFileName.orEmpty())
                        put("fajrFileName", m.fajrFileName.orEmpty())
                        put("normalSizeBytes", m.normalSizeBytes)
                        put("fajrSizeBytes", m.fajrSizeBytes)
                        put("normalSha256", m.normalSha256)
                        put("fajrSha256", m.fajrSha256)
                    },
                )
            }
            return array.toString()
        }

        fun decodeDownloadedMuezzinsJson(rawJson: String?): List<DownloadedMuezzin> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val name = obj.optString("displayNameAr").trim()
                        val normalFile = obj.optString("normalFileName").trim().ifEmpty { null }
                        val fajrFile = obj.optString("fajrFileName").trim().ifEmpty { null }
                        val normalSize = obj.optLong("normalSizeBytes", 0L).coerceAtLeast(0L)
                        val fajrSize = obj.optLong("fajrSizeBytes", 0L).coerceAtLeast(0L)
                        val normalSha = obj.optString("normalSha256").trim().lowercase()
                        val fajrSha = obj.optString("fajrSha256").trim().lowercase()
                        val safeNormal = normalFile?.takeUnless {
                            it.contains("..") || it.contains('/') || it.contains('\\')
                        }
                        val safeFajr = fajrFile?.takeUnless {
                            it.contains("..") || it.contains('/') || it.contains('\\')
                        }
                        if (id.isNotEmpty() && name.isNotEmpty() && (safeNormal != null || safeFajr != null)) {
                            add(
                                DownloadedMuezzin(
                                    id = id,
                                    displayNameAr = name,
                                    normalFileName = safeNormal,
                                    fajrFileName = safeFajr,
                                    normalSizeBytes = normalSize,
                                    fajrSizeBytes = fajrSize,
                                    normalSha256 = normalSha,
                                    fajrSha256 = fajrSha,
                                ),
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

sealed interface AdhanAudioSource {
    val soundId: String
    val displayNameAr: String

    data class BuiltInRaw(
        override val soundId: String,
        override val displayNameAr: String,
        @RawRes val rawResId: Int,
        val muezzin: BuiltInMuezzin,
        val isFajrVariant: Boolean,
    ) : AdhanAudioSource

    data class DownloadedFile(
        override val soundId: String,
        override val displayNameAr: String,
        val file: File,
        val isFajrVariant: Boolean,
    ) : AdhanAudioSource

    data class CustomFile(
        override val soundId: String,
        override val displayNameAr: String,
        val file: File,
        val recording: CustomAdhanRecording,
    ) : AdhanAudioSource
}

object AdhanSoundResolver {
    fun resolveForPrayer(
        prayerType: PrayerType,
        preferences: AdhanSoundPreferences,
        customFilesDir: File,
        downloadedAdhanDir: File? = null,
    ): AdhanAudioSource {
        val targetSoundId = preferences.effectiveSoundIdFor(prayerType)
        val isFajr = prayerType == PrayerType.FAJR
        return resolveById(
            soundId = targetSoundId,
            useFajrVariant = isFajr,
            customRecordings = preferences.customRecordings,
            customFilesDir = customFilesDir,
            downloadedMuezzins = preferences.downloadedMuezzins,
            downloadedAdhanDir = downloadedAdhanDir,
        )
    }

    fun resolveForPrayerKey(
        prayerKey: String?,
        preferences: AdhanSoundPreferences,
        customFilesDir: File,
        downloadedAdhanDir: File? = null,
    ): AdhanAudioSource {
        val prayerType = PrayerType.entries.firstOrNull { it.key == prayerKey } ?: PrayerType.DHUHR
        return resolveForPrayer(
            prayerType = prayerType,
            preferences = preferences,
            customFilesDir = customFilesDir,
            downloadedAdhanDir = downloadedAdhanDir,
        )
    }

    fun resolveForPreview(
        soundId: String,
        useFajrVariant: Boolean,
        customRecordings: List<CustomAdhanRecording>,
        customFilesDir: File,
        downloadedMuezzins: List<DownloadedMuezzin> = emptyList(),
        downloadedAdhanDir: File? = null,
    ): AdhanAudioSource? {
        BuiltInMuezzin.findById(soundId)?.let { muezzin ->
            return AdhanAudioSource.BuiltInRaw(
                soundId = muezzin.id,
                displayNameAr = muezzin.displayNameAr,
                rawResId = muezzin.rawResFor(useFajrVariant),
                muezzin = muezzin,
                isFajrVariant = useFajrVariant,
            )
        }
        resolveDownloaded(
            soundId = soundId,
            useFajrVariant = useFajrVariant,
            downloadedMuezzins = downloadedMuezzins,
            downloadedAdhanDir = downloadedAdhanDir,
        )?.let { return it }
        val custom = customRecordings.firstOrNull { it.id == soundId } ?: return null
        val file = File(customFilesDir, custom.fileName)
        if (!file.exists() || file.length() <= 0L) return null
        return AdhanAudioSource.CustomFile(
            soundId = custom.id,
            displayNameAr = custom.displayNameAr,
            file = file,
            recording = custom,
        )
    }

    private fun resolveById(
        soundId: String,
        useFajrVariant: Boolean,
        customRecordings: List<CustomAdhanRecording>,
        customFilesDir: File,
        downloadedMuezzins: List<DownloadedMuezzin>,
        downloadedAdhanDir: File?,
    ): AdhanAudioSource {
        BuiltInMuezzin.findById(soundId)?.let { muezzin ->
            return AdhanAudioSource.BuiltInRaw(
                soundId = muezzin.id,
                displayNameAr = muezzin.displayNameAr,
                rawResId = muezzin.rawResFor(useFajrVariant),
                muezzin = muezzin,
                isFajrVariant = useFajrVariant,
            )
        }
        resolveDownloaded(
            soundId = soundId,
            useFajrVariant = useFajrVariant,
            downloadedMuezzins = downloadedMuezzins,
            downloadedAdhanDir = downloadedAdhanDir,
        )?.let { return it }
        val custom = customRecordings.firstOrNull { it.id == soundId }
        if (custom != null) {
            val file = File(customFilesDir, custom.fileName)
            if (file.exists() && file.length() > 0L) {
                return AdhanAudioSource.CustomFile(
                    soundId = custom.id,
                    displayNameAr = custom.displayNameAr,
                    file = file,
                    recording = custom,
                )
            }
        }
        val fallback = BuiltInMuezzin.DEFAULT
        return AdhanAudioSource.BuiltInRaw(
            soundId = fallback.id,
            displayNameAr = fallback.displayNameAr,
            rawResId = fallback.rawResFor(useFajrVariant),
            muezzin = fallback,
            isFajrVariant = useFajrVariant,
        )
    }

    private fun resolveDownloaded(
        soundId: String,
        useFajrVariant: Boolean,
        downloadedMuezzins: List<DownloadedMuezzin>,
        downloadedAdhanDir: File?,
    ): AdhanAudioSource.DownloadedFile? {
        val dir = downloadedAdhanDir ?: return null
        val muezzin = downloadedMuezzins.firstOrNull { it.id == soundId } ?: return null
        val fileName = muezzin.fileNameFor(useFajrVariant) ?: return null
        val expectedSize = muezzin.sizeFor(useFajrVariant)
        val expectedSha = muezzin.sha256For(useFajrVariant)
        val file = File(dir, fileName)
        // Strict guard: never play an unverified or tampered file.
        if (!AudioSha256.verify(file, expectedSize, expectedSha)) return null
        return AdhanAudioSource.DownloadedFile(
            soundId = muezzin.id,
            displayNameAr = muezzin.displayNameAr,
            file = file,
            isFajrVariant = useFajrVariant,
        )
    }
}
