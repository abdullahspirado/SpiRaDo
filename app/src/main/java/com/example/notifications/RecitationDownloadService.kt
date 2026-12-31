package com.example.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.data.repository.RecitersRepository
import com.example.domain.recitations.NetworkConnectionState
import com.example.domain.recitations.RecitationFormatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentLinkedQueue

data class RecitationDownloadTask(
    val reciterId: String,
    val surahNumber: Int,
)

data class RecitationDownloadState(
    val isDownloading: Boolean = false,
    val activeReciterId: String? = null,
    val activeReciterName: String = "",
    val activeSurahNumber: Int? = null,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val currentFileBytesDownloaded: Long = 0L,
    val currentFileBytesTotal: Long = 0L,
    val overallBytesDownloaded: Long = 0L,
    val overallBytesTotal: Long = 0L,
    val queuedSurahKeys: Set<String> = emptySet(),
    val errorMessageAr: String? = null,
) {
    val currentFileProgress: Float
        get() = if (currentFileBytesTotal > 0L) {
            (currentFileBytesDownloaded.toFloat() / currentFileBytesTotal.toFloat()).coerceIn(0f, 1f)
        } else 0f

    val overallProgress: Float
        get() = if (overallBytesTotal > 0L) {
            (overallBytesDownloaded.toFloat() / overallBytesTotal.toFloat()).coerceIn(0f, 1f)
        } else if (totalCount > 0) {
            (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

/**
 * Foreground `dataSync` service that downloads surah recitations into app-private storage
 * (`filesDir/recitations/`) so downloads continue seamlessly if the user leaves the screen
 * or closes the app.
 */
class RecitationDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = ConcurrentLinkedQueue<RecitationDownloadTask>()
    private var workerJob: Job? = null

    private val repository: RecitersRepository
        get() = (application as NoorApplication).appContainer.recitersRepository

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        PrayerAlertScheduler(applicationContext).ensureNotificationChannels()

        when (intent?.action) {
            ACTION_CANCEL_ALL -> {
                cancelAllAndStop()
                return START_NOT_STICKY
            }

            ACTION_ENQUEUE -> {
                val reciterId = intent.getStringExtra(EXTRA_RECITER_ID).orEmpty()
                val surahs = intent.getIntArrayExtra(EXTRA_SURAH_NUMBERS) ?: IntArray(0)
                if (reciterId.isBlank() || surahs.isEmpty()) {
                    if (workerJob?.isActive != true) stopSelf()
                    return START_NOT_STICKY
                }

                var addedAny = false
                val queuedKeys = _state.value.queuedSurahKeys.toMutableSet()
                for (surahNumber in surahs) {
                    if (surahNumber !in 1..114) continue
                    val key = taskKey(reciterId, surahNumber)
                    if (key !in queuedKeys) {
                        queue.add(RecitationDownloadTask(reciterId, surahNumber))
                        queuedKeys.add(key)
                        addedAny = true
                    }
                }

                if (addedAny) {
                    _state.value = _state.value.copy(
                        isDownloading = true,
                        totalCount = _state.value.totalCount + (queuedKeys.size - _state.value.queuedSurahKeys.size),
                        queuedSurahKeys = queuedKeys,
                        errorMessageAr = null,
                    )
                }

                promoteToForeground(
                    buildNotification(
                        title = "جارٍ تجهيز التنزيل…",
                        text = "تلاوات القرآن الكريم",
                        progressPercent = 0,
                        indeterminate = true,
                    ),
                )

                if (workerJob?.isActive != true) {
                    startWorker()
                }
                return START_NOT_STICKY
            }

            else -> {
                if (workerJob?.isActive != true) stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun startWorker() {
        workerJob = serviceScope.launch {
            val catalog = repository.loadCatalog()
            if (catalog == null) {
                finishWithError("تعذر قراءة قائمة القراء حاليًا.")
                return@launch
            }

            var lastNotifUpdateMs = 0L
            var completedOverallBytes = 0L

            // Pre-compute overall total bytes for the queued batch
            val initialTotalBytes = queue.sumOf { task ->
                val reciter = catalog.reciters.firstOrNull { it.id == task.reciterId }
                reciter?.resolveMedia(task.surahNumber)?.bytes ?: 0L
            }
            _state.value = _state.value.copy(
                overallBytesTotal = initialTotalBytes.coerceAtLeast(_state.value.overallBytesTotal),
            )

            while (isActive) {
                val task = queue.poll() ?: break
                val reciter = catalog.reciters.firstOrNull { it.id == task.reciterId } ?: continue
                val media = reciter.resolveMedia(task.surahNumber) ?: continue
                val targetFile = repository.targetDownloadFile(reciter, task.surahNumber) ?: continue
                val key = taskKey(task.reciterId, task.surahNumber)

                // Skip if already downloaded
                if (repository.isSurahDownloaded(reciter, task.surahNumber)) {
                    completedOverallBytes += media.bytes
                    _state.value = _state.value.copy(
                        completedCount = _state.value.completedCount + 1,
                        overallBytesDownloaded = completedOverallBytes,
                        queuedSurahKeys = _state.value.queuedSurahKeys - key,
                    )
                    continue
                }

                // Connectivity check
                if (repository.checkNetworkStatus() == NetworkConnectionState.OFFLINE) {
                    finishWithError("مفيش اتصال")
                    return@launch
                }

                // Storage space check
                val requiredSpace = media.bytes + RecitersRepository.STORAGE_SAFETY_BUFFER_BYTES
                if (repository.getAvailableStorageBytes() < requiredSpace) {
                    finishWithError("المساحة مش كفاية")
                    return@launch
                }

                val surahName = RecitationFormatters.surahNameAr(task.surahNumber)
                _state.value = _state.value.copy(
                    isDownloading = true,
                    activeReciterId = reciter.id,
                    activeReciterName = reciter.name,
                    activeSurahNumber = task.surahNumber,
                    currentFileBytesDownloaded = 0L,
                    currentFileBytesTotal = media.bytes,
                    errorMessageAr = null,
                )

                val downloaded = try {
                    downloadSingleFile(
                        urlString = media.url,
                        destination = targetFile,
                        expectedBytes = media.bytes,
                        onProgress = { bytesRead, totalBytes ->
                            val now = System.currentTimeMillis()
                            if (now - lastNotifUpdateMs >= 350L) {
                                lastNotifUpdateMs = now
                                val overallNow = completedOverallBytes + bytesRead
                                _state.value = _state.value.copy(
                                    currentFileBytesDownloaded = bytesRead,
                                    currentFileBytesTotal = if (totalBytes > 0L) totalBytes else media.bytes,
                                    overallBytesDownloaded = overallNow,
                                )
                                val denom = _state.value.overallBytesTotal
                                val percent = if (denom > 0L) {
                                    ((overallNow * 100L) / denom).toInt().coerceIn(0, 100)
                                } else {
                                    if (totalBytes > 0L) ((bytesRead * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
                                }
                                updateNotification(
                                    title = "جارٍ تنزيل سورة $surahName",
                                    text = "${reciter.name} • ${percent}%",
                                    progressPercent = percent,
                                    indeterminate = false,
                                )
                            }
                        },
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.e(TAG, "Download error for ${reciter.id}/${task.surahNumber}", e)
                    false
                }

                if (!downloaded) {
                    val networkNow = repository.checkNetworkStatus()
                    val errorMsg = when {
                        networkNow == NetworkConnectionState.OFFLINE -> "مفيش اتصال"
                        repository.getAvailableStorageBytes() < requiredSpace -> "المساحة مش كفاية"
                        else -> "تعذر تنزيل سورة $surahName. حاول مرة أخرى."
                    }
                    finishWithError(errorMsg)
                    return@launch
                }

                completedOverallBytes += targetFile.length().coerceAtLeast(media.bytes)
                repository.notifyDownloadsChanged()
                _state.value = _state.value.copy(
                    completedCount = _state.value.completedCount + 1,
                    currentFileBytesDownloaded = targetFile.length(),
                    overallBytesDownloaded = completedOverallBytes,
                    queuedSurahKeys = _state.value.queuedSurahKeys - key,
                )
            }

            finishNormally()
        }
    }

    private fun downloadSingleFile(
        urlString: String,
        destination: File,
        expectedBytes: Long,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit,
    ): Boolean {
        val tempFile = File(destination.parentFile, "${destination.name}.tmp")
        var connection: HttpURLConnection? = null
        return try {
            var currentUrl = urlString
            var redirects = 0
            while (redirects < 5) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty("Accept", "*/*")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (loc.isNullOrBlank()) return false
                    currentUrl = loc
                    redirects++
                    continue
                }
                connection = conn
                break
            }

            val conn = connection ?: return false
            if (conn.responseCode !in 200..299) return false

            val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: expectedBytes
            tempFile.parentFile?.mkdirs()

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var totalRead = 0L
                    while (true) {
                        if (workerJob?.isActive != true) {
                            tempFile.delete()
                            return false
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        totalRead += read
                        onProgress(totalRead, contentLength)
                    }
                    output.flush()
                }
            }

            if (tempFile.length() <= 0L) {
                tempFile.delete()
                return false
            }

            if (destination.exists()) {
                destination.delete()
            }
            val renamed = tempFile.renameTo(destination)
            if (!renamed) {
                tempFile.copyTo(destination, overwrite = true)
                tempFile.delete()
            }
            true
        } catch (ce: CancellationException) {
            tempFile.delete()
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed downloading $urlString", e)
            tempFile.delete()
            false
        } finally {
            connection?.disconnect()
        }
    }

    private fun cancelAllAndStop() {
        queue.clear()
        workerJob?.cancel()
        workerJob = null
        _state.value = RecitationDownloadState()
        stopForegroundCompat()
        stopSelf()
    }

    private fun finishWithError(messageAr: String) {
        queue.clear()
        workerJob = null
        _state.value = RecitationDownloadState(errorMessageAr = messageAr)
        stopForegroundCompat()
        stopSelf()
    }

    private fun finishNormally() {
        workerJob = null
        _state.value = RecitationDownloadState()
        stopForegroundCompat()
        stopSelf()
    }

    private fun promoteToForeground(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure { err ->
            Log.e(TAG, "startForeground failed safely", err)
        }
    }

    private fun updateNotification(
        title: String,
        text: String,
        progressPercent: Int,
        indeterminate: Boolean,
    ) {
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(
                NOTIFICATION_ID,
                buildNotification(title, text, progressPercent, indeterminate),
            )
        }
    }

    private fun buildNotification(
        title: String,
        text: String,
        progressPercent: Int,
        indeterminate: Boolean,
    ): Notification {
        val openPi = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cancelPi = PendingIntent.getService(
            this,
            CANCEL_REQUEST_CODE,
            Intent(this, RecitationDownloadService::class.java).apply {
                action = ACTION_CANCEL_ALL
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, PrayerAlertScheduler.CHANNEL_RECITATION_DOWNLOAD)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progressPercent.coerceIn(0, 100), indeterminate)
            .addAction(R.drawable.ic_launcher_foreground, "إلغاء", cancelPi)
            .build()
    }

    private fun stopForegroundCompat() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        runCatching { NotificationManagerCompat.from(applicationContext).cancel(NOTIFICATION_ID) }
    }

    override fun onDestroy() {
        workerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "RecitationDownloadSvc"
        const val ACTION_ENQUEUE = "com.example.hoda.ACTION_RECITATION_DOWNLOAD_ENQUEUE"
        const val ACTION_CANCEL_ALL = "com.example.hoda.ACTION_RECITATION_DOWNLOAD_CANCEL"
        const val EXTRA_RECITER_ID = "extra_reciter_id"
        const val EXTRA_SURAH_NUMBERS = "extra_surah_numbers"

        private const val NOTIFICATION_ID = 7801
        private const val CANCEL_REQUEST_CODE = 7802

        private val _state = MutableStateFlow(RecitationDownloadState())
        val state: StateFlow<RecitationDownloadState> = _state.asStateFlow()

        fun taskKey(reciterId: String, surahNumber: Int): String = "$reciterId:$surahNumber"

        fun enqueue(context: Context, reciterId: String, surahNumbers: List<Int>) {
            if (surahNumbers.isEmpty()) return
            val intent = Intent(context.applicationContext, RecitationDownloadService::class.java).apply {
                action = ACTION_ENQUEUE
                putExtra(EXTRA_RECITER_ID, reciterId)
                putExtra(EXTRA_SURAH_NUMBERS, surahNumbers.toIntArray())
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun cancelAll(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, RecitationDownloadService::class.java).apply {
                        action = ACTION_CANCEL_ALL
                    },
                )
            }
        }

        fun clearError() {
            if (_state.value.errorMessageAr != null) {
                _state.value = _state.value.copy(errorMessageAr = null)
            }
        }
    }
}
