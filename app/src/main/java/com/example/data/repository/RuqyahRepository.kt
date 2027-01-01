package com.example.data.repository

import android.content.Context
import com.example.data.audio.AudioDownloadsManager
import com.example.domain.quran.MushafFormatting
import com.example.domain.ruqyah.RuqyahAudioTrack
import com.example.domain.ruqyah.RuqyahCatalogState
import com.example.domain.ruqyah.RuqyahReadItem
import com.example.domain.ruqyah.RuqyahReadSpec
import com.example.domain.ruqyah.RuqyahReciter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Offline Ruqyah repository:
 * - Reads audio catalog dynamically from `assets/ruqyah/ruqyah.json` on `Dispatchers.IO`.
 *   Verifies asset existence safely so missing files show a calm Arabic notice instead of crashing.
 * - Builds authentic Read Ruqyah verses directly from the bundled Tanzil Mushaf via [QuranRepository],
 *   alongside established Prophetic Ruqyah supplications.
 */
class RuqyahRepository(
    context: Context,
    private val quranRepository: QuranRepository,
    private val audioDownloadsManager: AudioDownloadsManager? = null,
) {
    private val appContext = context.applicationContext
    private val catalogMutex = Mutex()
    private val readMutex = Mutex()

    @Volatile
    private var cachedBundledReciters: List<RuqyahReciter>? = null

    @Volatile
    private var cachedReadItems: List<RuqyahReadItem>? = null

    fun clearAudioCatalogCache() {
        cachedBundledReciters = null
    }

    suspend fun loadAudioCatalog(): RuqyahCatalogState {
        return catalogMutex.withLock {
            withContext(Dispatchers.IO) {
                val bundledReciters = cachedBundledReciters ?: run {
                    val rawJson = runCatching {
                        appContext.assets.open(RUQYAH_CATALOG_PATH).bufferedReader(Charsets.UTF_8).use {
                            it.readText()
                        }
                    }.getOrNull()
                    if (rawJson.isNullOrBlank()) {
                        emptyList()
                    } else {
                        runCatching { parseCatalogJson(rawJson) }.getOrDefault(emptyList())
                    }.also { cachedBundledReciters = it }
                }

                val downloadedReciters = runCatching {
                    audioDownloadsManager?.getVerifiedRuqyahReciters().orEmpty()
                }.getOrDefault(emptyList())

                val mergedById = LinkedHashMap<String, RuqyahReciter>()
                bundledReciters.forEach { mergedById[it.id] = it }
                downloadedReciters.forEach { rec ->
                    if (rec.id !in mergedById && rec.tracks.isNotEmpty()) {
                        mergedById[rec.id] = rec
                    }
                }
                val mergedReciters = mergedById.values.toList()
                val hasAnyFile = mergedReciters.any { it.tracks.isNotEmpty() }
                RuqyahCatalogState(
                    isLoading = false,
                    reciters = mergedReciters,
                    missingFilesMessageAr = if (hasAnyFile) null else MISSING_FILES_MESSAGE_AR,
                )
            }
        }
    }

    private fun parseCatalogJson(rawJson: String): List<RuqyahReciter> {
        val root = JSONObject(rawJson)
        val recitersArray = root.optJSONArray("reciters") ?: return emptyList()
        val assetFiles = runCatching {
            appContext.assets.list(RUQYAH_DIR)?.toSet().orEmpty()
        }.getOrDefault(emptySet())

        return buildList {
            for (i in 0 until recitersArray.length()) {
                val rObj = recitersArray.optJSONObject(i) ?: continue
                val reciterId = rObj.optString("id").trim()
                val reciterNameAr = rObj.optString("nameAr").trim()
                if (reciterId.isEmpty() || reciterNameAr.isEmpty()) continue
                val tracksArray = rObj.optJSONArray("tracks")
                val tracks = buildList {
                    if (tracksArray != null) {
                        for (t in 0 until tracksArray.length()) {
                            val tObj = tracksArray.optJSONObject(t) ?: continue
                            val trackId = tObj.optString("id").trim()
                            val titleAr = tObj.optString("titleAr").trim()
                            val fileName = tObj.optString("fileName").trim()
                            if (trackId.isEmpty() || titleAr.isEmpty() || fileName.isEmpty()) continue
                            val exists = fileName in assetFiles || runCatching {
                                appContext.assets.open("$RUQYAH_DIR/$fileName").use { true }
                            }.getOrDefault(false)
                            if (exists) {
                                add(
                                    RuqyahAudioTrack(
                                        id = trackId,
                                        titleAr = titleAr,
                                        fileName = fileName,
                                        reciterId = reciterId,
                                        reciterNameAr = reciterNameAr,
                                    ),
                                )
                            }
                        }
                    }
                }
                if (tracks.isNotEmpty()) {
                    add(
                        RuqyahReciter(
                            id = reciterId,
                            nameAr = reciterNameAr,
                            tracks = tracks,
                        ),
                    )
                }
            }
        }
    }

    suspend fun loadReadRuqyahItems(): List<RuqyahReadItem> {
        cachedReadItems?.let { return it }
        return readMutex.withLock {
            cachedReadItems?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                val mushaf = runCatching { quranRepository.loadMushaf() }.getOrNull()
                val ayahsBySurah = mushaf?.pages
                    ?.asSequence()
                    ?.flatMap { it.ayahs.asSequence() }
                    ?.groupBy { it.surah }
                    .orEmpty()

                READ_SPECS.map { spec ->
                    val resolvedText = if (spec.surahNumber != null && spec.ayahStart != null && spec.ayahEnd != null) {
                        val matching = ayahsBySurah[spec.surahNumber]
                            ?.filter { it.ayah in spec.ayahStart..spec.ayahEnd }
                            ?.sortedBy { it.ayah }
                            .orEmpty()
                        if (matching.isNotEmpty()) {
                            matching.joinToString(separator = " ") { ayah ->
                                "${ayah.text} ﴿${MushafFormatting.toArabicIndicDigits(ayah.ayah)}﴾"
                            }
                        } else {
                            spec.fallbackTextAr
                        }
                    } else {
                        spec.fallbackTextAr
                    }
                    RuqyahReadItem(
                        id = spec.id,
                        titleAr = spec.titleAr,
                        categoryAr = spec.categoryAr,
                        textAr = resolvedText,
                        defaultRepeats = spec.defaultRepeats.takeIf { it > 0 } ?: 1,
                        sourceAr = spec.sourceAr,
                        repeatStages = spec.repeatStages,
                    )
                }.also { cachedReadItems = it }
            }
        }
    }

    companion object {
        const val RUQYAH_DIR = "ruqyah"
        const val RUQYAH_CATALOG_PATH = "$RUQYAH_DIR/ruqyah.json"
        const val MISSING_FILES_MESSAGE_AR =
            "ملفات الرقية الصوتية غير مرفوعة بعد. يمكنك الاستفادة من قسم «مقروء» الآن."

        const val SECTION_VERSES = "آيات الرقية"
        const val SECTION_PROPHETIC = "رقية النبي صلى الله عليه وسلم"
        const val SECTION_HEALING = "أدعية الشفاء"

        val READ_SPECS: List<RuqyahReadSpec> = listOf(
            RuqyahReadSpec(
                id = "fatihah",
                titleAr = "سورة الفاتحة",
                categoryAr = SECTION_VERSES,
                sourceAr = "سورة الفاتحة (١–٧)",
                defaultRepeats = 7,
                surahNumber = 1,
                ayahStart = 1,
                ayahEnd = 7,
                fallbackTextAr = "تُقرأ سورة الفاتحة كاملة من المصحف الشريف سبع مرات.",
            ),
            RuqyahReadSpec(
                id = "ayat_kursi",
                titleAr = "آية الكرسي",
                categoryAr = SECTION_VERSES,
                sourceAr = "سورة البقرة (٢٥٥)",
                defaultRepeats = 3,
                surahNumber = 2,
                ayahStart = 255,
                ayahEnd = 255,
                fallbackTextAr = "تُقرأ آية الكرسي من سورة البقرة (الآية ٢٥٥) ثلاث مرات.",
            ),
            RuqyahReadSpec(
                id = "ikhlas",
                titleAr = "سورة الإخلاص",
                categoryAr = SECTION_VERSES,
                sourceAr = "سورة الإخلاص (١–٤)",
                defaultRepeats = 3,
                surahNumber = 112,
                ayahStart = 1,
                ayahEnd = 4,
                fallbackTextAr = "تُقرأ سورة الإخلاص كاملة ثلاث مرات.",
            ),
            RuqyahReadSpec(
                id = "falaq",
                titleAr = "سورة الفلق",
                categoryAr = SECTION_VERSES,
                sourceAr = "سورة الفلق (١–٥)",
                defaultRepeats = 3,
                surahNumber = 113,
                ayahStart = 1,
                ayahEnd = 5,
                fallbackTextAr = "تُقرأ سورة الفلق كاملة ثلاث مرات.",
            ),
            RuqyahReadSpec(
                id = "nas",
                titleAr = "سورة الناس",
                categoryAr = SECTION_VERSES,
                sourceAr = "سورة الناس (١–٦)",
                defaultRepeats = 3,
                surahNumber = 114,
                ayahStart = 1,
                ayahEnd = 6,
                fallbackTextAr = "تُقرأ سورة الناس كاملة ثلاث مرات.",
            ),
            RuqyahReadSpec(
                id = "sihr_araf",
                titleAr = "آيات إبطال السحر — الأعراف",
                categoryAr = SECTION_VERSES,
                sourceAr = "سورة الأعراف (١١٧–١٢٢)",
                defaultRepeats = 3,
                surahNumber = 7,
                ayahStart = 117,
                ayahEnd = 122,
                fallbackTextAr = "تُقرأ الآيات (١١٧–١٢٢) من سورة الأعراف.",
            ),
            RuqyahReadSpec(
                id = "sihr_yunus",
                titleAr = "آيات إبطال السحر — يونس",
                categoryAr = SECTION_VERSES,
                sourceAr = "سورة يونس (٨١–٨٢)",
                defaultRepeats = 3,
                surahNumber = 10,
                ayahStart = 81,
                ayahEnd = 82,
                fallbackTextAr = "تُقرأ الآيتان (٨١–٨٢) من سورة يونس.",
            ),
            RuqyahReadSpec(
                id = "sihr_taha",
                titleAr = "آية إبطال السحر — طه",
                categoryAr = SECTION_VERSES,
                sourceAr = "سورة طه (٦٩)",
                defaultRepeats = 3,
                surahNumber = 20,
                ayahStart = 69,
                ayahEnd = 69,
                fallbackTextAr = "تُقرأ الآية (٦٩) من سورة طه.",
            ),
            RuqyahReadSpec(
                id = "dua_jibril",
                titleAr = "رقية جبريل عليه السلام",
                categoryAr = SECTION_PROPHETIC,
                sourceAr = "صحيح مسلم",
                defaultRepeats = 3,
                fallbackTextAr = "بِاسْمِ اللهِ أَرْقِيكَ، مِنْ كُلِّ شَيْءٍ يُؤْذِيكَ، مِنْ شَرِّ كُلِّ نَفْسٍ أَوْ عَيْنِ حَاسِدٍ، اللهُ يَشْفِيكَ، بِاسْمِ اللهِ أَرْقِيكَ.",
            ),
            RuqyahReadSpec(
                id = "dua_kalimat",
                titleAr = "الاستعاذة بكلمات الله التامات",
                categoryAr = SECTION_PROPHETIC,
                sourceAr = "صحيح مسلم",
                defaultRepeats = 3,
                fallbackTextAr = "أَعُوذُ بِكَلِمَاتِ اللهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ.",
            ),
            RuqyahReadSpec(
                id = "dua_bismillah_la_yadur",
                titleAr = "التحصين باسم الله",
                categoryAr = SECTION_PROPHETIC,
                sourceAr = "أبو داود والترمذي",
                defaultRepeats = 3,
                fallbackTextAr = "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ.",
            ),
            RuqyahReadSpec(
                id = "dua_rab_nas",
                titleAr = "دعاء الشفاء النبوي",
                categoryAr = SECTION_HEALING,
                sourceAr = "صحيح البخاري ومسلم",
                defaultRepeats = 3,
                fallbackTextAr = "اللَّهُمَّ رَبَّ النَّاسِ أَذْهِبِ البَاسَ، اشْفِهِ وَأَنْتَ الشَّافِي، لاَ شِفَاءَ إِلاَّ شِفَاؤُكَ، شِفَاءً لاَ يُغَادِرُ سَقَمًا.",
            ),
            RuqyahReadSpec(
                id = "dua_alam_waja",
                titleAr = "دعاء موضع الألم",
                categoryAr = SECTION_HEALING,
                sourceAr = "صحيح مسلم",
                defaultRepeats = 7,
                fallbackTextAr = "تقول (بِسْمِ اللهِ) ثلاث مرات، ثم تقول سبع مرات: أَعُوذُ بِاللَّهِ وَقُدْرَتِهِ مِنْ شَرِّ مَا أَجِدُ وَأُحَاذِرُ.",
                repeatStages = listOf(3, 7),
            ),
        )
    }
}
