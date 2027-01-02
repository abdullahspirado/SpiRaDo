package com.example.data.audio

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.adhan.DownloadedMuezzin
import com.example.domain.audio.AudioDownloadCategory
import com.example.domain.audio.AudioItemDownloadState
import com.example.domain.audio.AudioManifest
import com.example.domain.audio.AudioManifestParser
import com.example.domain.audio.AudioNetworkType
import com.example.domain.audio.AudioSha256
import com.example.domain.audio.DownloadableAudioItem
import com.example.domain.ruqyah.RuqyahAudioTrack
import com.example.domain.ruqyah.RuqyahReciter
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class VerifiedAudioRecord(
    val key: String,
    val category: AudioDownloadCategory,
    val itemId: String,
    val authorAr: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
)

data class AudioDownloadsUiState(
    val isLoadingManifest: Boolean = false,
    val manifest: AudioManifest? = null,
    val isUsingOfflineManifest: Boolean = false,
    val manifestErrorAr: String? = null,
    val itemStates: Map<String, AudioItemDownloadState> = emptyMap(),
    val wifiOnlyEnabled: Boolean = true,
    val totalDownloadedBytes: Long = 0L,
    val pendingMobileDataConfirm: DownloadableAudioItem? = null,
    val pendingMobileDataBatch: List<DownloadableAudioItem> = emptyList(),
)

/**
 * Manages downloadable Adhan and Ruqyah audio stored strictly inside internal app storage:
 * - `filesDir/audio/adhan/`
 * - `filesDir/audio/ruqyah/`
 * Zero external storage permissions required.
 * Downloads always go to a `.part` temp file, verify exact byte size + SHA-256, retry once on
 * mismatch/failure, delete incomplete files, and never allow playback of unverified files.
 */
class AudioDownloadsManager(
    context: Context,
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val manifestUrl: String = DEFAULT_MANIFEST_URL,
    private val requireHttps: Boolean = true,
    private val manifestFetcher: suspend (String) -> String? = { url -> defaultFetchText(url) },
    private val fileDownloader: suspend (
        url: String,
        partFile: File,
        expectedSize: Long,
        onProgress: (Int) -> Unit,
    ) -> Boolean = { url, partFile, expectedSize, onProgress ->
        defaultDownloadFile(url, partFile, expectedSize, onProgress)
    },
    private val networkStatusProvider: () -> AudioNetworkType = { detectNetworkType(context.applicationContext) },
    private val baseFilesDir: File = context.applicationContext.filesDir,
    private val externalScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val registryLock = Any()

    val adhanDir: File
        get() = File(baseFilesDir, "$AUDIO_ROOT_DIR/$ADHAN_SUBDIR")

    val ruqyahDir: File
        get() = File(baseFilesDir, "$AUDIO_ROOT_DIR/$RUQYAH_SUBDIR")

    private val _uiState = MutableStateFlow(
        AudioDownloadsUiState(
            wifiOnlyEnabled = prefs.getBoolean(KEY_WIFI_ONLY, true),
        ),
    )
    val uiState: StateFlow<AudioDownloadsUiState> = _uiState.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    private val _catalogVersion = MutableStateFlow(0L)
    val catalogVersion: StateFlow<Long> = _catalogVersion.asStateFlow()

    init {
        ensureDirectories()
        val initialRecords = loadAndReconcileRegistry()
        _uiState.value = _uiState.value.copy(
            totalDownloadedBytes = computeTotalVerifiedBytes(initialRecords),
        )
    }

    private fun ensureDirectories() {
        runCatching { adhanDir.mkdirs() }
        runCatching { ruqyahDir.mkdirs() }
    }

    fun dirFor(category: AudioDownloadCategory): File = when (category) {
        AudioDownloadCategory.ADHAN_NORMAL,
        AudioDownloadCategory.ADHAN_FAJR,
        -> adhanDir

        AudioDownloadCategory.RUQYAH -> ruqyahDir
    }

    suspend fun loadManifest() {
        _uiState.value = _uiState.value.copy(isLoadingManifest = true, manifestErrorAr = null)
        val result = withContext(Dispatchers.IO) {
            val remoteJson = runCatching { manifestFetcher(manifestUrl) }.getOrNull()
            val remoteManifest = remoteJson?.let { AudioManifestParser.parse(it, requireHttps = requireHttps) }
            if (remoteManifest != null) {
                Pair(remoteManifest, false)
            } else {
                val assetJson = runCatching {
                    appContext.assets.open(MANIFEST_ASSET_PATH).bufferedReader(Charsets.UTF_8).use {
                        it.readText()
                    }
                }.getOrNull()
                val assetManifest = assetJson?.let { AudioManifestParser.parse(it, requireHttps = requireHttps) }
                Pair(assetManifest, true)
            }
        }

        val (manifest, usedOffline) = result
        val records = loadAndReconcileRegistry()
        syncDownloadedMuezzinsToPreferences(records)

        if (manifest == null) {
            _uiState.value = _uiState.value.copy(
                isLoadingManifest = false,
                manifest = null,
                isUsingOfflineManifest = true,
                manifestErrorAr = "تعذر تحميل قائمة الصوتيات حاليًا.",
                totalDownloadedBytes = computeTotalVerifiedBytes(records),
            )
            return
        }

        val states = buildMap<String, AudioItemDownloadState> {
            val currentStates = _uiState.value.itemStates
            manifestItems(manifest).forEach { item ->
                val existing = currentStates[item.key]
                val verified = records[item.key]
                put(
                    item.key,
                    when {
                        existing is AudioItemDownloadState.Downloading -> existing
                        verified != null && AudioSha256.verify(
                            File(dirFor(item.category), verified.fileName),
                            verified.sizeBytes,
                            verified.sha256,
                        ) -> AudioItemDownloadState.Downloaded(verified.sizeBytes)
                        else -> AudioItemDownloadState.NotDownloaded
                    },
                )
            }
        }

        _uiState.value = _uiState.value.copy(
            isLoadingManifest = false,
            manifest = manifest,
            isUsingOfflineManifest = usedOffline,
            manifestErrorAr = null,
            itemStates = states,
            totalDownloadedBytes = computeTotalVerifiedBytes(records),
        )
    }

    fun setWifiOnlyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
        _uiState.value = _uiState.value.copy(wifiOnlyEnabled = enabled)
    }

    fun requestDownload(item: DownloadableAudioItem, allowMobileDataOnce: Boolean = false) {
        val currentState = _uiState.value.itemStates[item.key]
        if (currentState is AudioItemDownloadState.Downloading) return

        val networkType = networkStatusProvider()
        if (networkType == AudioNetworkType.NONE) {
            updateItemState(item.key, AudioItemDownloadState.Failed("لا يوجد اتصال بالإنترنت، حاول تاني"))
            return
        }
        if (networkType == AudioNetworkType.CELLULAR &&
            _uiState.value.wifiOnlyEnabled &&
            !allowMobileDataOnce
        ) {
            _uiState.value = _uiState.value.copy(pendingMobileDataConfirm = item)
            return
        }

        _uiState.value = _uiState.value.copy(
            pendingMobileDataConfirm = null,
            pendingMobileDataBatch = emptyList(),
        )
        val job = externalScope.launch {
            downloadItemInternal(item)
        }
        activeJobs[item.key] = job
        job.invokeOnCompletion {
            activeJobs.remove(item.key, job)
        }
    }

    fun requestDownloadBatch(
        items: List<DownloadableAudioItem>,
        allowMobileDataOnce: Boolean = false,
    ) {
        val currentStates = _uiState.value.itemStates
        val targets = items.distinctBy { it.key }.filter { item ->
            val state = currentStates[item.key]
            state !is AudioItemDownloadState.Downloading &&
                state !is AudioItemDownloadState.Downloaded
        }
        if (targets.isEmpty()) return
        if (targets.size == 1) {
            requestDownload(targets.first(), allowMobileDataOnce = allowMobileDataOnce)
            return
        }

        val networkType = networkStatusProvider()
        if (networkType == AudioNetworkType.NONE) {
            targets.forEach { item ->
                updateItemState(item.key, AudioItemDownloadState.Failed("لا يوجد اتصال بالإنترنت، حاول تاني"))
            }
            return
        }
        if (networkType == AudioNetworkType.CELLULAR &&
            _uiState.value.wifiOnlyEnabled &&
            !allowMobileDataOnce
        ) {
            _uiState.value = _uiState.value.copy(
                pendingMobileDataConfirm = targets.first(),
                pendingMobileDataBatch = targets,
            )
            return
        }

        _uiState.value = _uiState.value.copy(
            pendingMobileDataConfirm = null,
            pendingMobileDataBatch = emptyList(),
        )
        targets.forEach { item ->
            val job = externalScope.launch {
                downloadItemInternal(item)
            }
            activeJobs[item.key] = job
            job.invokeOnCompletion {
                activeJobs.remove(item.key, job)
            }
        }
    }

    fun confirmMobileDataDownload() {
        val batch = _uiState.value.pendingMobileDataBatch
        val pending = _uiState.value.pendingMobileDataConfirm
        _uiState.value = _uiState.value.copy(
            pendingMobileDataConfirm = null,
            pendingMobileDataBatch = emptyList(),
        )
        if (batch.isNotEmpty()) {
            requestDownloadBatch(batch, allowMobileDataOnce = true)
        } else if (pending != null) {
            requestDownload(pending, allowMobileDataOnce = true)
        }
    }

    fun dismissMobileDataConfirm() {
        _uiState.value = _uiState.value.copy(
            pendingMobileDataConfirm = null,
            pendingMobileDataBatch = emptyList(),
        )
    }

    suspend fun downloadItemBlocking(item: DownloadableAudioItem): Boolean =
        withContext(Dispatchers.IO) { downloadItemInternal(item) }

    private suspend fun downloadItemInternal(item: DownloadableAudioItem): Boolean {
        val fileName = item.fileEntry.safeFileName ?: run {
            updateItemState(item.key, AudioItemDownloadState.Failed())
            return false
        }
        ensureDirectories()
        val targetDir = dirFor(item.category)
        val targetFile = File(targetDir, fileName)
        val partFile = File(targetDir, "$fileName$PART_EXTENSION")

        updateItemState(item.key, AudioItemDownloadState.Downloading(0))

        for (attempt in 1..MAX_ATTEMPTS) {
            currentCoroutineContext().ensureActive()
            runCatching { if (partFile.exists()) partFile.delete() }

            val downloadedOk = try {
                fileDownloader(
                    item.fileEntry.url,
                    partFile,
                    item.fileEntry.size,
                ) { percent ->
                    updateItemState(
                        item.key,
                        AudioItemDownloadState.Downloading(percent.coerceIn(0, 100)),
                    )
                }
            } catch (ce: CancellationException) {
                runCatching { partFile.delete() }
                updateItemState(item.key, AudioItemDownloadState.NotDownloaded)
                throw ce
            } catch (_: Throwable) {
                false
            }

            if (downloadedOk && verifyPartFile(partFile, item.fileEntry.size, item.fileEntry.sha256)) {
                val moved = replaceTargetAtomically(partFile, targetFile)
                if (moved && AudioSha256.verify(targetFile, item.fileEntry.size, item.fileEntry.sha256)) {
                    val record = VerifiedAudioRecord(
                        key = item.key,
                        category = item.category,
                        itemId = item.itemId,
                        authorAr = item.authorAr,
                        fileName = fileName,
                        sizeBytes = item.fileEntry.size,
                        sha256 = item.fileEntry.sha256.lowercase(),
                    )
                    val records = saveRegistryEntry(record)
                    syncDownloadedMuezzinsToPreferences(records)
                    updateItemState(item.key, AudioItemDownloadState.Downloaded(item.fileEntry.size))
                    updateTotalBytes(computeTotalVerifiedBytes(records))
                    _catalogVersion.value += 1L
                    return true
                }
            }

            // Verification or transfer failed: remove corrupt/partial files before retrying once.
            runCatching { if (partFile.exists()) partFile.delete() }
            if (attempt == MAX_ATTEMPTS) {
                runCatching { if (targetFile.exists()) targetFile.delete() }
            }
        }

        val records = removeRegistryEntry(item.key)
        syncDownloadedMuezzinsToPreferences(records)
        updateItemState(item.key, AudioItemDownloadState.Failed())
        updateTotalBytes(computeTotalVerifiedBytes(records))
        return false
    }

    suspend fun deleteItem(item: DownloadableAudioItem): String? = withContext(Dispatchers.IO) {
        activeJobs.remove(item.key)?.cancel()
        val fileName = item.fileEntry.safeFileName
        val targetDir = dirFor(item.category)
        if (fileName != null) {
            runCatching { File(targetDir, fileName).delete() }
            runCatching { File(targetDir, "$fileName$PART_EXTENSION").delete() }
        }
        val records = removeRegistryEntry(item.key)
        val fallbackNames = syncDownloadedMuezzinsToPreferences(records)
        updateItemState(item.key, AudioItemDownloadState.NotDownloaded)
        updateTotalBytes(computeTotalVerifiedBytes(records))
        _catalogVersion.value += 1L

        val message = if (fallbackNames.isNotEmpty()) {
            val joined = fallbackNames.joinToString("، ")
            "تم مسح «$joined» والرجوع تلقائيًا إلى أذان الحرم المكي."
        } else {
            null
        }
        if (message != null) {
            _feedbackMessages.tryEmit(message)
        }
        message
    }

    fun getVerifiedRuqyahReciters(): List<RuqyahReciter> {
        val records = loadAndReconcileRegistry().values
            .filter { it.category == AudioDownloadCategory.RUQYAH }
            .sortedBy { it.authorAr }
        return records.mapNotNull { rec ->
            val file = File(ruqyahDir, rec.fileName)
            if (!AudioSha256.verify(file, rec.sizeBytes, rec.sha256)) return@mapNotNull null
            RuqyahReciter(
                id = rec.itemId,
                nameAr = rec.authorAr,
                tracks = listOf(
                    RuqyahAudioTrack(
                        id = "${rec.itemId}_full",
                        titleAr = "الرقية الشرعية الكاملة — ${rec.authorAr}",
                        fileName = rec.fileName,
                        reciterId = rec.itemId,
                        reciterNameAr = rec.authorAr,
                        localFilePath = file.absolutePath,
                        expectedSizeBytes = rec.sizeBytes,
                        expectedSha256 = rec.sha256,
                    ),
                ),
            )
        }
    }

    fun getVerifiedDownloadedMuezzins(): List<DownloadedMuezzin> {
        val records = loadAndReconcileRegistry().values
        return buildDownloadedMuezzins(records)
    }

    fun getVerifiedAdhanFile(soundId: String, useFajrVariant: Boolean): File? {
        val muezzin = getVerifiedDownloadedMuezzins().firstOrNull { it.id == soundId } ?: return null
        val fileName = muezzin.fileNameFor(useFajrVariant) ?: return null
        val expectedSize = muezzin.sizeFor(useFajrVariant)
        val expectedSha = muezzin.sha256For(useFajrVariant)
        val file = File(adhanDir, fileName)
        return file.takeIf { AudioSha256.verify(it, expectedSize, expectedSha) }
    }

    private fun verifyPartFile(partFile: File, expectedSize: Long, expectedSha256: String): Boolean {
        if (!partFile.exists() || partFile.length() != expectedSize) return false
        return AudioSha256.verify(partFile, expectedSize, expectedSha256)
    }

    private fun replaceTargetAtomically(partFile: File, targetFile: File): Boolean {
        return runCatching {
            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (partFile.renameTo(targetFile)) {
                true
            } else {
                partFile.inputStream().use { input ->
                    targetFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                partFile.delete()
                true
            }
        }.getOrDefault(false)
    }

    private fun buildDownloadedMuezzins(records: Collection<VerifiedAudioRecord>): List<DownloadedMuezzin> {
        val adhanGroups = records
            .filter {
                it.category == AudioDownloadCategory.ADHAN_NORMAL ||
                    it.category == AudioDownloadCategory.ADHAN_FAJR
            }
            .groupBy { it.itemId }

        return adhanGroups.entries.mapNotNull { (id, items) ->
            val normal = items.firstOrNull { it.category == AudioDownloadCategory.ADHAN_NORMAL }
            val fajr = items.firstOrNull { it.category == AudioDownloadCategory.ADHAN_FAJR }
            val author = normal?.authorAr ?: fajr?.authorAr ?: return@mapNotNull null
            if (normal == null && fajr == null) return@mapNotNull null
            DownloadedMuezzin(
                id = id,
                displayNameAr = author,
                normalFileName = normal?.fileName,
                fajrFileName = fajr?.fileName,
                normalSizeBytes = normal?.sizeBytes ?: 0L,
                fajrSizeBytes = fajr?.sizeBytes ?: 0L,
                normalSha256 = normal?.sha256.orEmpty(),
                fajrSha256 = fajr?.sha256.orEmpty(),
            )
        }.sortedBy { it.displayNameAr }
    }

    private suspend fun syncDownloadedMuezzinsToPreferences(
        records: Map<String, VerifiedAudioRecord>,
    ): List<String> {
        val repo = preferencesRepository ?: return emptyList()
        val muezzins = buildDownloadedMuezzins(records.values)
        return runCatching {
            repo.setDownloadedAdhanMuezzins(muezzins)
        }.getOrDefault(emptyList())
    }

    private fun loadAndReconcileRegistry(): Map<String, VerifiedAudioRecord> {
        synchronized(registryLock) {
            val raw = prefs.getString(KEY_REGISTRY_JSON, null) ?: return emptyMap()
            val decoded = decodeRegistry(raw)
            val valid = LinkedHashMap<String, VerifiedAudioRecord>()
            var changed = false
            decoded.forEach { (key, rec) ->
                val file = File(dirFor(rec.category), rec.fileName)
                if (file.exists() && file.length() == rec.sizeBytes &&
                    AudioSha256.verify(file, rec.sizeBytes, rec.sha256)
                ) {
                    valid[key] = rec
                } else {
                    runCatching { if (file.exists()) file.delete() }
                    changed = true
                }
            }
            if (changed) {
                prefs.edit().putString(KEY_REGISTRY_JSON, encodeRegistry(valid.values)).apply()
            }
            return valid
        }
    }

    private fun saveRegistryEntry(record: VerifiedAudioRecord): Map<String, VerifiedAudioRecord> {
        synchronized(registryLock) {
            val current = decodeRegistry(prefs.getString(KEY_REGISTRY_JSON, null)).toMutableMap()
            current[record.key] = record
            prefs.edit().putString(KEY_REGISTRY_JSON, encodeRegistry(current.values)).apply()
            return current
        }
    }

    private fun removeRegistryEntry(key: String): Map<String, VerifiedAudioRecord> {
        synchronized(registryLock) {
            val current = decodeRegistry(prefs.getString(KEY_REGISTRY_JSON, null)).toMutableMap()
            current.remove(key)
            prefs.edit().putString(KEY_REGISTRY_JSON, encodeRegistry(current.values)).apply()
            return current
        }
    }

    private fun computeTotalVerifiedBytes(records: Map<String, VerifiedAudioRecord>): Long =
        records.values.sumOf { rec ->
            val file = File(dirFor(rec.category), rec.fileName)
            if (file.exists()) file.length() else 0L
        }

    private fun updateItemState(key: String, state: AudioItemDownloadState) {
        val current = _uiState.value
        _uiState.value = current.copy(
            itemStates = current.itemStates + (key to state),
        )
    }

    private fun updateTotalBytes(totalBytes: Long) {
        _uiState.value = _uiState.value.copy(totalDownloadedBytes = totalBytes)
    }

    companion object {
        const val DEFAULT_MANIFEST_URL =
            "https://raw.githubusercontent.com/abdullahspirado/SpiRaDo/main/audio_manifest.json"
        const val MANIFEST_ASSET_PATH = "audio_manifest.json"
        const val AUDIO_ROOT_DIR = "audio"
        const val ADHAN_SUBDIR = "adhan"
        const val RUQYAH_SUBDIR = "ruqyah"
        const val PART_EXTENSION = ".part"

        private const val PREFS_NAME = "hoda_audio_downloads_registry"
        private const val KEY_REGISTRY_JSON = "verified_records_json"
        private const val KEY_WIFI_ONLY = "wifi_only_enabled"
        private const val MAX_ATTEMPTS = 2
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val COPY_BUFFER_SIZE = 32 * 1024

        fun adhanNormalKey(id: String): String = "adhan:$id:normal"
        fun adhanFajrKey(id: String): String = "adhan:$id:fajr"
        fun ruqyahKey(id: String): String = "ruqyah:$id"

        fun manifestItems(manifest: AudioManifest): List<DownloadableAudioItem> = buildList {
            manifest.adhan.forEach { entry ->
                add(
                    DownloadableAudioItem(
                        key = adhanNormalKey(entry.id),
                        category = AudioDownloadCategory.ADHAN_NORMAL,
                        itemId = entry.id,
                        authorAr = entry.author,
                        variantLabelAr = "العادي",
                        fileEntry = entry.normal,
                    ),
                )
                add(
                    DownloadableAudioItem(
                        key = adhanFajrKey(entry.id),
                        category = AudioDownloadCategory.ADHAN_FAJR,
                        itemId = entry.id,
                        authorAr = entry.author,
                        variantLabelAr = "الفجر",
                        fileEntry = entry.fajr,
                    ),
                )
            }
            manifest.ruqyah.forEach { entry ->
                add(
                    DownloadableAudioItem(
                        key = ruqyahKey(entry.id),
                        category = AudioDownloadCategory.RUQYAH,
                        itemId = entry.id,
                        authorAr = entry.author,
                        variantLabelAr = "الرقية الكاملة",
                        fileEntry = entry.file,
                    ),
                )
            }
        }

        private fun encodeRegistry(records: Collection<VerifiedAudioRecord>): String {
            val array = JSONArray()
            records.forEach { rec ->
                array.put(
                    JSONObject().apply {
                        put("key", rec.key)
                        put("category", rec.category.name)
                        put("itemId", rec.itemId)
                        put("authorAr", rec.authorAr)
                        put("fileName", rec.fileName)
                        put("sizeBytes", rec.sizeBytes)
                        put("sha256", rec.sha256)
                    },
                )
            }
            return array.toString()
        }

        private fun decodeRegistry(rawJson: String?): Map<String, VerifiedAudioRecord> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            return runCatching {
                val array = JSONArray(rawJson)
                buildMap {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val key = obj.optString("key").trim()
                        val cat = runCatching {
                            AudioDownloadCategory.valueOf(obj.optString("category"))
                        }.getOrNull() ?: continue
                        val itemId = obj.optString("itemId").trim()
                        val authorAr = obj.optString("authorAr").trim()
                        val fileName = obj.optString("fileName").trim()
                        val sizeBytes = obj.optLong("sizeBytes", -1L)
                        val sha256 = obj.optString("sha256").trim().lowercase()
                        if (key.isEmpty() || itemId.isEmpty() || authorAr.isEmpty() ||
                            fileName.isEmpty() || sizeBytes <= 0L || sha256.length != 64 ||
                            fileName.contains("..") || fileName.contains('/') || fileName.contains('\\')
                        ) {
                            continue
                        }
                        put(
                            key,
                            VerifiedAudioRecord(
                                key = key,
                                category = cat,
                                itemId = itemId,
                                authorAr = authorAr,
                                fileName = fileName,
                                sizeBytes = sizeBytes,
                                sha256 = sha256,
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyMap())
        }

        private fun defaultFetchText(urlString: String): String? {
            if (!urlString.startsWith("https://", ignoreCase = true)) return null
            var connection: HttpURLConnection? = null
            return try {
                connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                }
                if (connection.responseCode !in 200..299) return null
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { connection?.disconnect() }
            }
        }

        private suspend fun defaultDownloadFile(
            urlString: String,
            partFile: File,
            expectedSize: Long,
            onProgress: (Int) -> Unit,
        ): Boolean = withContext(Dispatchers.IO) {
            if (!urlString.startsWith("https://", ignoreCase = true)) return@withContext false
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                }
                if (connection.responseCode !in 200..299) return@withContext false
                val totalExpected = if (expectedSize > 0L) expectedSize else connection.contentLengthLong
                var downloaded = 0L
                var lastReported = -1
                connection.inputStream.use { input ->
                    partFile.outputStream().buffered(COPY_BUFFER_SIZE).use { output ->
                        val buffer = ByteArray(COPY_BUFFER_SIZE)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalExpected > 0L) {
                                val percent = ((downloaded * 100L) / totalExpected).toInt().coerceIn(0, 100)
                                if (percent != lastReported) {
                                    lastReported = percent
                                    onProgress(percent)
                                }
                            }
                        }
                        output.flush()
                    }
                }
                if (lastReported != 100) {
                    onProgress(100)
                }
                true
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                false
            } finally {
                runCatching { connection?.disconnect() }
            }
        }

        private fun detectNetworkType(context: Context): AudioNetworkType {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return AudioNetworkType.NONE
            val active = cm.activeNetwork ?: return AudioNetworkType.NONE
            val caps = cm.getNetworkCapabilities(active) ?: return AudioNetworkType.NONE
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                return AudioNetworkType.NONE
            }
            return when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> AudioNetworkType.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> AudioNetworkType.CELLULAR
                else -> AudioNetworkType.WIFI
            }
        }
    }
}
