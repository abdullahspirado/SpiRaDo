package com.example.domain.adhan

import androidx.annotation.RawRes
import com.example.R
import com.example.domain.prayer.PrayerType
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Built-in offline muezzins bundled in res/raw with both standard and Fajr-specific audio variants.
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
    ),
    MADINAH(
        id = "madinah",
        displayNameAr = "المسجد النبوي",
        normalRawResId = R.raw.adhan_madinah,
        fajrRawResId = R.raw.adhan_madinah_fajr,
    ),
    ALAFASY(
        id = "alafasy",
        displayNameAr = "مشاري العفاسي",
        normalRawResId = R.raw.adhan_alafasy,
        fajrRawResId = R.raw.adhan_alafasy_fajr,
    ),
    DOSARI(
        id = "dosari",
        displayNameAr = "ياسر الدوسري",
        normalRawResId = R.raw.adhan_dosari,
        fajrRawResId = R.raw.adhan_dosari_fajr,
    ),
    QATAMI(
        id = "qatami",
        displayNameAr = "ناصر القطامي",
        normalRawResId = R.raw.adhan_qatami,
        fajrRawResId = R.raw.adhan_qatami_fajr,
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
 * Persisted Adhan sound configuration: global default + optional per-prayer overrides + custom audio entries.
 */
data class AdhanSoundPreferences(
    val globalSoundId: String = DEFAULT_MUEZZIN_ID,
    val perPrayerOverrides: Map<PrayerType, String?> = emptyMap(),
    val customRecordings: List<CustomAdhanRecording> = emptyList(),
) {
    val normalizedGlobalSoundId: String
        get() = normalizeSoundId(globalSoundId, customRecordings)

    fun overrideFor(prayerType: PrayerType): String? {
        val raw = perPrayerOverrides[prayerType]?.takeIf { it.isNotBlank() } ?: return null
        return raw.takeIf { isKnownSoundId(it, customRecordings) }
    }

    fun effectiveSoundIdFor(prayerType: PrayerType): String =
        overrideFor(prayerType) ?: normalizedGlobalSoundId

    fun hasCustomOverrideFor(prayerType: PrayerType): Boolean =
        overrideFor(prayerType) != null

    fun displayNameArFor(prayerType: PrayerType): String =
        resolveDisplayNameAr(effectiveSoundIdFor(prayerType), customRecordings)

    fun globalDisplayNameAr(): String =
        resolveDisplayNameAr(normalizedGlobalSoundId, customRecordings)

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
        ): Boolean {
            if (soundId.isNullOrBlank()) return false
            if (soundId == LEGACY_DEFAULT_SOUND_ID) return true
            if (BuiltInMuezzin.findById(soundId) != null) return true
            return customRecordings.any { it.id == soundId }
        }

        fun normalizeSoundId(
            rawId: String?,
            customRecordings: List<CustomAdhanRecording>,
        ): String {
            if (rawId.isNullOrBlank() || rawId == LEGACY_DEFAULT_SOUND_ID) {
                return DEFAULT_MUEZZIN_ID
            }
            if (BuiltInMuezzin.findById(rawId) != null) return rawId
            if (customRecordings.any { it.id == rawId }) return rawId
            return DEFAULT_MUEZZIN_ID
        }

        fun resolveDisplayNameAr(
            soundId: String?,
            customRecordings: List<CustomAdhanRecording>,
        ): String {
            val normalized = normalizeSoundId(soundId, customRecordings)
            BuiltInMuezzin.findById(normalized)?.let { return it.displayNameAr }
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
    ): AdhanAudioSource {
        val targetSoundId = preferences.effectiveSoundIdFor(prayerType)
        val isFajr = prayerType == PrayerType.FAJR
        return resolveById(
            soundId = targetSoundId,
            useFajrVariant = isFajr,
            customRecordings = preferences.customRecordings,
            customFilesDir = customFilesDir,
        )
    }

    fun resolveForPrayerKey(
        prayerKey: String?,
        preferences: AdhanSoundPreferences,
        customFilesDir: File,
    ): AdhanAudioSource {
        val prayerType = PrayerType.entries.firstOrNull { it.key == prayerKey } ?: PrayerType.DHUHR
        return resolveForPrayer(
            prayerType = prayerType,
            preferences = preferences,
            customFilesDir = customFilesDir,
        )
    }

    fun resolveForPreview(
        soundId: String,
        useFajrVariant: Boolean,
        customRecordings: List<CustomAdhanRecording>,
        customFilesDir: File,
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
}
