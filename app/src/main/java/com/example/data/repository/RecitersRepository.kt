package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import android.util.Log
import com.example.domain.recitations.NetworkConnectionState
import com.example.domain.recitations.RecitationTier
import com.example.domain.recitations.ReciterEntry
import com.example.domain.recitations.ReciterSurahEntry
import com.example.domain.recitations.RecitersCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Fault-tolerant repository for `assets/hoda_reciters.json` and app-private recitation storage.
 * If the JSON file is missing or corrupted, returns `null` so the entire «التلاوات» section
 * hides cleanly with zero crash.
 */
class RecitersRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cacheMutex = Mutex()

    @Volatile
    private var cachedCatalog: RecitersCatalog? = null

    private val _selectedReciterId = MutableStateFlow(prefs.getString(KEY_SELECTED_RECITER_ID, null))
    val selectedReciterId: StateFlow<String?> = _selectedReciterId.asStateFlow()

    private val _downloadsVersion = MutableStateFlow(0L)
    val downloadsVersion: StateFlow<Long> = _downloadsVersion.asStateFlow()

    val rootDir: File
        get() = File(appContext.filesDir, RECITATIONS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    suspend fun loadCatalog(): RecitersCatalog? = cacheMutex.withLock {
        cachedCatalog?.let { return@withLock it }
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = appContext.assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                }
                parseCatalogJson(raw)
            }.onSuccess { parsed ->
                if (parsed.reciters.isNotEmpty()) {
                    cachedCatalog = parsed
                    if (_selectedReciterId.value.isNullOrBlank()) {
                        setSelectedReciterId(parsed.reciters.first().id)
                    }
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to load reciters catalog from $ASSET_PATH", err)
            }.getOrNull()?.takeIf { it.reciters.isNotEmpty() }
        }
    }

    fun getSelectedReciterOrFirst(catalog: RecitersCatalog?): ReciterEntry? {
        val list = catalog?.reciters.orEmpty()
        if (list.isEmpty()) return null
        val savedId = _selectedReciterId.value
        return list.firstOrNull { it.id == savedId } ?: list.first()
    }

    fun setSelectedReciterId(reciterId: String) {
        _selectedReciterId.value = reciterId
        prefs.edit().putString(KEY_SELECTED_RECITER_ID, reciterId).apply()
    }

    fun notifyDownloadsChanged() {
        _downloadsVersion.value = _downloadsVersion.value + 1L
    }

    fun reciterDir(reciterId: String): File = File(rootDir, reciterId.replace(Regex("[^a-zA-Z0-9_-]"), "_"))

    fun getSurahFile(reciter: ReciterEntry, surahNumber: Int): File? {
        val media = reciter.resolveMedia(surahNumber) ?: return null
        val file = File(reciterDir(reciter.id), media.fileName)
        if (file.exists() && file.length() > 0L) return file
        // Also check any other already-downloaded extension for this reciter/surah
        val padded = surahNumber.toString().padStart(3, '0')
        val dir = reciterDir(reciter.id)
        if (dir.exists()) {
            val alt = dir.listFiles()?.firstOrNull { f ->
                f.isFile && f.length() > 0L &&
                    f.name.startsWith("$padded.") &&
                    !f.name.endsWith(".tmp")
            }
            if (alt != null) return alt
        }
        return null
    }

    fun targetDownloadFile(reciter: ReciterEntry, surahNumber: Int): File? {
        val media = reciter.resolveMedia(surahNumber) ?: return null
        val dir = reciterDir(reciter.id)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, media.fileName)
    }

    fun isSurahDownloaded(reciter: ReciterEntry, surahNumber: Int): Boolean {
        return getSurahFile(reciter, surahNumber) != null
    }

    fun downloadedSurahNumbers(reciter: ReciterEntry): Set<Int> {
        val dir = reciterDir(reciter.id)
        if (!dir.exists()) return emptySet()
        return dir.listFiles().orEmpty()
            .filter { it.isFile && it.length() > 0L && !it.name.endsWith(".tmp") }
            .mapNotNull { file ->
                file.name.substringBefore('.').toIntOrNull()
            }
            .toSet()
    }

    suspend fun getTotalDownloadedBytes(): Long = withContext(Dispatchers.IO) {
        runCatching {
            val dir = rootDir
            if (!dir.exists()) return@runCatching 0L
            dir.walkTopDown()
                .filter { it.isFile && !it.name.endsWith(".tmp") }
                .sumOf { it.length() }
        }.getOrDefault(0L)
    }

    suspend fun deleteAllDownloadedRecitations(): Long = withContext(Dispatchers.IO) {
        val freed = getTotalDownloadedBytes()
        runCatching {
            val dir = rootDir
            if (dir.exists()) {
                dir.deleteRecursively()
                dir.mkdirs()
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed to delete downloaded recitations", err)
        }
        notifyDownloadsChanged()
        freed
    }

    fun getAvailableStorageBytes(): Long = runCatching {
        val stat = StatFs(appContext.filesDir.absolutePath)
        stat.availableBytes
    }.getOrDefault(Long.MAX_VALUE)

    fun checkNetworkStatus(): NetworkConnectionState {
        return runCatching {
            val cm = appContext.getSystemService(ConnectivityManager::class.java)
                ?: return NetworkConnectionState.OFFLINE
            val activeNetwork = cm.activeNetwork ?: return NetworkConnectionState.OFFLINE
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkConnectionState.OFFLINE
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            if (!hasInternet) return NetworkConnectionState.OFFLINE
            val isUnmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            if (isUnmetered) NetworkConnectionState.WIFI else NetworkConnectionState.METERED
        }.getOrDefault(NetworkConnectionState.OFFLINE)
    }

    internal fun parseCatalogJson(raw: String): RecitersCatalog {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("reciters") ?: JSONArray()
        val reciters = ArrayList<ReciterEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            val name = obj.optString("name", "").trim()
            if (id.isEmpty() || name.isEmpty()) continue
            val surahsArr = obj.optJSONArray("surahs") ?: JSONArray()
            val surahs = ArrayList<ReciterSurahEntry>(surahsArr.length())
            for (j in 0 until surahsArr.length()) {
                val sObj = surahsArr.optJSONObject(j) ?: continue
                val sNum = sObj.optInt("s", -1)
                if (sNum !in 1..114) continue
                surahs.add(
                    ReciterSurahEntry(
                        surah = sNum,
                        urlOriginal = sObj.optString("u", "").trim(),
                        bytesOriginal = sObj.optLong("b", 0L).coerceAtLeast(0L),
                        url64 = sObj.optString("u64", "").trim(),
                        bytes64 = sObj.optLong("b64", 0L).coerceAtLeast(0L),
                        urlOpus = sObj.optString("uo", "").trim(),
                        bytesOpus = sObj.optLong("bo", 0L).coerceAtLeast(0L),
                    ),
                )
            }
            if (surahs.isEmpty()) continue
            reciters.add(
                ReciterEntry(
                    id = id,
                    name = name,
                    style = obj.optString("style", "مرتل").trim(),
                    styleCode = obj.optString("style_code", "").trim(),
                    rewaya = obj.optString("rewaya", "").trim(),
                    smallestTier = RecitationTier.fromKey(obj.optString("smallest_tier", "mp3_64")),
                    surahs = surahs,
                ),
            )
        }
        return RecitersCatalog(reciters = reciters)
    }

    companion object {
        private const val TAG = "RecitersRepository"
        const val ASSET_PATH = "hoda_reciters.json"
        private const val RECITATIONS_DIR_NAME = "recitations"
        private const val PREFS_NAME = "hoda_recitations_prefs"
        private const val KEY_SELECTED_RECITER_ID = "selected_reciter_id"
        const val METERED_WARNING_THRESHOLD_BYTES = 5L * 1024L * 1024L // 5 MB
        const val STORAGE_SAFETY_BUFFER_BYTES = 16L * 1024L * 1024L // 16 MB safety margin
    }
}
