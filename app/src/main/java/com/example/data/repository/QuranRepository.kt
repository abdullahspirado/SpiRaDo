package com.example.data.repository

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import com.example.data.local.dao.DailyWirdDao
import com.example.data.local.dao.QuranBookmarkDao
import com.example.data.local.entities.DailyWird
import com.example.data.local.entities.QuranBookmarkEntity
import com.example.domain.quran.MushafAyah
import com.example.domain.quran.MushafDocument
import com.example.domain.quran.MushafFormatting
import com.example.domain.quran.MushafPage
import com.example.domain.quran.MushafSurah
import com.example.domain.quran.QuranSearchIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * 100% offline Quran repository.
 * Loads the complete 604-page Madani Mushaf exclusively from `assets/quran_mushaf_604_pages.json`
 * (unmodified Tanzil Project text, CC BY 3.0) with zero network access, and persists
 * bookmarks and Daily Wird selections locally in Room.
 */
class QuranRepository(
    context: Context,
    private val bookmarkDao: QuranBookmarkDao,
    private val dailyWirdDao: DailyWirdDao,
) {
    private val appContext = context.applicationContext
    private val loadMutex = Mutex()

    @Volatile
    private var cachedDocument: MushafDocument? = null

    @Volatile
    private var cachedSearchIndex: QuranSearchIndex? = null

    private val pageCache = object : LruCache<Int, MushafPage>(MAX_CACHED_PAGES) {}

    private val bitmapCache: LruCache<String, Bitmap> by lazy {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxMemoryKb / 8).coerceIn(2_048, MAX_BITMAP_CACHE_KB)
        object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return (value.byteCount / 1024).coerceAtLeast(1)
            }
        }
    }

    val bookmarks: Flow<List<QuranBookmarkEntity>> = bookmarkDao.observeBookmarks()

    fun getCachedPage(pageNumber: Int): MushafPage? {
        pageCache.get(pageNumber)?.let { return it }
        val loaded = cachedDocument?.pages?.getOrNull(pageNumber - 1)?.takeIf { it.page == pageNumber }
            ?: cachedDocument?.pages?.firstOrNull { it.page == pageNumber }
        if (loaded != null) {
            pageCache.put(pageNumber, loaded)
        }
        return loaded
    }

    fun getCachedBitmap(key: String): Bitmap? = bitmapCache.get(key)

    fun putCachedBitmap(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            bitmapCache.put(key, bitmap)
        }
    }

    fun trimMemory(level: Int) {
        pageCache.evictAll()
        bitmapCache.evictAll()
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            cachedSearchIndex = null
        }
    }

    fun cachedPageCount(): Int = pageCache.size()

    suspend fun loadMushaf(): MushafDocument {
        cachedDocument?.let { return it }
        return loadMutex.withLock {
            cachedDocument?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                parseMushafFromAssets().also { cachedDocument = it }
            }
        }
    }

    suspend fun getOrBuildSearchIndex(mushaf: MushafDocument? = null): QuranSearchIndex {
        cachedSearchIndex?.let { return it }
        val doc = mushaf ?: loadMushaf()
        return withContext(Dispatchers.Default) {
            cachedSearchIndex ?: QuranSearchIndex.buildFrom(doc).also { cachedSearchIndex = it }
        }
    }

    /**
     * Toggles a local Room bookmark for the specified ayah.
     * Returns `true` if saved, `false` if removed.
     */
    suspend fun toggleAyahBookmark(
        surah: MushafSurah,
        ayah: MushafAyah,
        pageNumber: Int,
        juzNumber: Int,
        note: String = "",
    ): Boolean {
        val existing = bookmarkDao.findBookmark(surah.number, ayah.ayah)
        return if (existing != null) {
            bookmarkDao.deleteBookmark(existing.id)
            false
        } else {
            val ayahIndic = MushafFormatting.toArabicIndicDigits(ayah.ayah)
            val pageIndic = MushafFormatting.toArabicIndicDigits(pageNumber)
            bookmarkDao.insertBookmark(
                QuranBookmarkEntity(
                    surahNumber = surah.number,
                    ayahNumber = ayah.ayah,
                    pageNumber = pageNumber,
                    juzNumber = juzNumber,
                    note = note.ifBlank { "سورة ${surah.nameAr} — آية $ayahIndic (صفحة $pageIndic)" },
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
            true
        }
    }

    /**
     * Saves a local Room bookmark for the ayah AND adds it to "وردي اليومي" (`daily_wird`)
     * without duplicating an existing entry.
     */
    suspend fun bookmarkAyahForDailyWird(
        surah: MushafSurah,
        ayah: MushafAyah,
        pageNumber: Int,
        juzNumber: Int,
        targetCount: Int = 1,
    ): Long {
        val ayahIndic = MushafFormatting.toArabicIndicDigits(ayah.ayah)
        val pageIndic = MushafFormatting.toArabicIndicDigits(pageNumber)
        val noteLabel = "سورة ${surah.nameAr} — آية $ayahIndic • صفحة $pageIndic (وردي اليومي)"

        val existingBookmark = bookmarkDao.findBookmark(surah.number, ayah.ayah)
        if (existingBookmark == null) {
            bookmarkDao.insertBookmark(
                QuranBookmarkEntity(
                    surahNumber = surah.number,
                    ayahNumber = ayah.ayah,
                    pageNumber = pageNumber,
                    juzNumber = juzNumber,
                    note = noteLabel,
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }

        val formattedTitle = "﴿ ${ayah.text} ﴾"
        val existingWird = dailyWirdDao.getWirdItemsOnce().firstOrNull {
            it.sourceNote == noteLabel || it.titleAr == formattedTitle
        }
        if (existingWird != null) {
            return existingWird.id
        }

        val currentCount = dailyWirdDao.getWirdItemCount()
        return dailyWirdDao.insertWirdItem(
            DailyWird(
                titleAr = formattedTitle,
                sourceNote = noteLabel,
                targetCount = targetCount.coerceAtLeast(1),
                sortOrder = currentCount + 1,
                isDefault = false,
            ),
        )
    }

    suspend fun removeBookmark(bookmarkId: Long) {
        bookmarkDao.deleteBookmark(bookmarkId)
    }

    private fun parseMushafFromAssets(): MushafDocument {
        val rawJson = appContext.assets.open(MUSHAF_ASSET_FILE).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        val root = JSONObject(rawJson)
        val pagesArray = root.getJSONArray("pages")
        val surahStartPageMap = HashMap<Int, Int>(128)

        val pages = ArrayList<MushafPage>(pagesArray.length())
        for (pIdx in 0 until pagesArray.length()) {
            val pageObj = pagesArray.getJSONObject(pIdx)
            val pageNum = pageObj.getInt("page")
            val juzNum = pageObj.getInt("juz")
            val ayahsArray = pageObj.getJSONArray("ayahs")
            val ayahs = ArrayList<MushafAyah>(ayahsArray.length())
            for (aIdx in 0 until ayahsArray.length()) {
                val ayahObj = ayahsArray.getJSONObject(aIdx)
                val surahNum = ayahObj.getInt("surah")
                val ayahNum = ayahObj.getInt("ayah")
                val text = ayahObj.getString("text")
                if (ayahNum == 1 && !surahStartPageMap.containsKey(surahNum)) {
                    surahStartPageMap[surahNum] = pageNum
                }
                ayahs.add(
                    MushafAyah(
                        surah = surahNum,
                        ayah = ayahNum,
                        text = text,
                    ),
                )
            }
            pages.add(
                MushafPage(
                    page = pageNum,
                    juz = juzNum,
                    ayahs = ayahs,
                ),
            )
        }

        val surahsArray = root.getJSONArray("surahs")
        val surahs = ArrayList<MushafSurah>(surahsArray.length())
        for (sIdx in 0 until surahsArray.length()) {
            val sObj = surahsArray.getJSONObject(sIdx)
            val number = sObj.getInt("number")
            surahs.add(
                MushafSurah(
                    number = number,
                    nameAr = sObj.getString("name_ar"),
                    nameEn = sObj.getString("name_en"),
                    ayahCount = sObj.getInt("ayah_count"),
                    type = sObj.getString("type"),
                    startPage = surahStartPageMap[number] ?: 1,
                ),
            )
        }

        return MushafDocument(
            surahs = surahs,
            pages = pages,
        )
    }

    companion object {
        const val MUSHAF_ASSET_FILE = "quran_mushaf_604_pages.json"
        const val MAX_CACHED_PAGES = 20
        const val MAX_BITMAP_CACHE_KB = 16_384
    }
}
