package com.example.diagnostics

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.example.notifications.PrayerKeepAliveWorker
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class AppErrorLogEntry(
    val timestampEpochMs: Long,
    val threadName: String,
    val exceptionType: String,
    val message: String,
    val stackTrace: String,
    val screenName: String = "",
) {
    fun formattedTimestampAr(): String {
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale("ar")).format(Date(timestampEpochMs))
        }.getOrElse { timestampEpochMs.toString() }
    }
}

/**
 * Lightweight local crash logger and global uncaught exception handler.
 * Keeps strictly the last 5 recorded errors in internal app storage (`filesDir/app_error_logs.json`),
 * writes a full shareable text report (`filesDir/hoda_crash.txt`) with device info, Android version,
 * app version, last visited screen, and full stack trace, and schedules alarm-only recovery.
 */
object AppCrashLogger {

    private const val TAG = "HodaCrashLogger"
    private const val LOG_FILE_NAME = "app_error_logs.json"
    const val CRASH_REPORT_FILE_NAME = "hoda_crash.txt"
    private const val SHARED_REPORTS_DIR = "reports"
    private const val PREFS_NAME = "hoda_crash_recovery_prefs"
    private const val KEY_RECOVERY_NOTICE_PENDING = "recovery_notice_pending"
    private const val KEY_LAST_CRASH_EPOCH_MS = "last_crash_epoch_ms"
    private const val MAX_ENTRIES = 5
    private const val MAX_JSON_STACK_CHARS = 2_400
    private const val MAX_FULL_REPORT_STACK_CHARS = 32_000
    private const val CRASH_LOOP_GUARD_MS = 8_000L

    private val lock = Any()

    @Volatile
    private var installed = false

    @Volatile
    private var lastScreenName: String = "home"

    fun setLastScreen(screenName: String) {
        val clean = screenName.trim()
        if (clean.isNotEmpty()) {
            lastScreenName = clean
        }
    }

    fun getLastScreen(): String = lastScreenName

    fun install(context: Context) {
        val appContext = context.applicationContext
        if (installed) return
        installed = true

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val nowMs = System.currentTimeMillis()
            runCatching {
                recordException(
                    context = appContext,
                    threadName = thread.name,
                    throwable = throwable,
                    timestampEpochMs = nowMs,
                )
            }

            // Enqueue alarm-only watchdog check (never starts a foreground service from background).
            runCatching {
                PrayerKeepAliveWorker.enqueueImmediateRecovery(appContext)
            }

            val lastCrash = runCatching {
                appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong(KEY_LAST_CRASH_EPOCH_MS, 0L)
            }.getOrDefault(0L)

            val isRapidLoop = lastCrash > 0L && (nowMs - lastCrash) < CRASH_LOOP_GUARD_MS
            runCatching {
                appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_RECOVERY_NOTICE_PENDING, true)
                    .putLong(KEY_LAST_CRASH_EPOCH_MS, nowMs)
                    .commit()
            }

            Log.e(TAG, "Recorded fatal error on ${thread.name}; terminating process cleanly", throwable)

            if (isRapidLoop && previousHandler != null) {
                previousHandler.uncaughtException(thread, throwable)
                return@setDefaultUncaughtExceptionHandler
            }

            android.os.Process.killProcess(android.os.Process.myPid())
            kotlin.system.exitProcess(10)
        }
    }

    const val EXTRA_RECOVERED_FROM_ERROR = "extra_recovered_from_error"

    fun consumeRecoveryNoticePending(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pending = prefs.getBoolean(KEY_RECOVERY_NOTICE_PENDING, false)
        if (pending) {
            prefs.edit().putBoolean(KEY_RECOVERY_NOTICE_PENDING, false).apply()
        }
        return pending
    }

    fun recordException(
        context: Context,
        threadName: String,
        throwable: Throwable,
        timestampEpochMs: Long = System.currentTimeMillis(),
        screenName: String = lastScreenName,
    ) {
        val fullStack = runCatching {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            sw.toString().take(MAX_FULL_REPORT_STACK_CHARS)
        }.getOrDefault(throwable.toString().take(MAX_FULL_REPORT_STACK_CHARS))

        val entry = AppErrorLogEntry(
            timestampEpochMs = timestampEpochMs,
            threadName = threadName.ifBlank { "غير معروف" },
            exceptionType = throwable.javaClass.simpleName.ifBlank { "Throwable" },
            message = throwable.message?.take(400).orEmpty().ifBlank { "خطأ غير متوقع" },
            stackTrace = fullStack.take(MAX_JSON_STACK_CHARS),
            screenName = screenName.ifBlank { lastScreenName },
        )

        synchronized(lock) {
            val existing = readLogsInternal(context)
            val updated = (listOf(entry) + existing).take(MAX_ENTRIES)
            writeLogsInternal(context, updated)
            writeCrashReportTextInternal(
                context = context,
                latestEntry = entry.copy(stackTrace = fullStack),
            )
        }
    }

    fun recordEntry(
        context: Context,
        entry: AppErrorLogEntry,
    ) {
        synchronized(lock) {
            val normalizedEntry = if (entry.screenName.isBlank()) {
                entry.copy(screenName = lastScreenName)
            } else {
                entry
            }
            val existing = readLogsInternal(context)
            val updated = (listOf(normalizedEntry) + existing).take(MAX_ENTRIES)
            writeLogsInternal(context, updated)
            writeCrashReportTextInternal(
                context = context,
                latestEntry = normalizedEntry,
            )
        }
    }

    fun getCrashReportFile(context: Context): File =
        File(context.applicationContext.filesDir, CRASH_REPORT_FILE_NAME)

    fun ensureCrashReportFile(context: Context): File {
        synchronized(lock) {
            val file = getCrashReportFile(context)
            if (!file.exists() || file.length() == 0L) {
                writeCrashReportTextInternal(context = context, latestEntry = null)
            }
            return file
        }
    }

    fun readCrashReportText(context: Context): String {
        return runCatching {
            ensureCrashReportFile(context).readText(Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun buildShareCrashReportIntent(context: Context): Intent {
        val appContext = context.applicationContext
        val reportFile = ensureCrashReportFile(appContext)
        val shareDir = File(appContext.cacheDir, SHARED_REPORTS_DIR).apply { mkdirs() }
        val shareFile = File(shareDir, CRASH_REPORT_FILE_NAME)
        reportFile.copyTo(shareFile, overwrite = true)

        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            shareFile,
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, appContext.getString(R.string.crash_report_share_subject))
            putExtra(
                Intent.EXTRA_TEXT,
                "تقرير مشكلة من تطبيق هدى (${BuildConfig.VERSION_NAME})",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(
            sendIntent,
            appContext.getString(R.string.crash_report_share_chooser_title),
        )
    }

    fun shareCrashReport(context: Context) {
        runCatching {
            val chooser = buildShareCrashReportIntent(context).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        }.onFailure { err ->
            Log.e(TAG, "Failed to share crash report", err)
            runCatching {
                Toast.makeText(
                    context.applicationContext,
                    context.getString(R.string.crash_report_share_error),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun readLogs(context: Context): List<AppErrorLogEntry> {
        synchronized(lock) {
            return readLogsInternal(context)
        }
    }

    fun clearLogs(context: Context) {
        synchronized(lock) {
            runCatching {
                val file = File(context.applicationContext.filesDir, LOG_FILE_NAME)
                if (file.exists()) {
                    file.delete()
                }
                val reportFile = getCrashReportFile(context)
                if (reportFile.exists()) {
                    reportFile.delete()
                }
            }
        }
    }

    private fun formatReportContent(latestEntry: AppErrorLogEntry?): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val nowFormatted = runCatching { formatter.format(Date()) }.getOrDefault(System.currentTimeMillis().toString())
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val deviceModel = listOf(manufacturer, model).filter { it.isNotEmpty() }.joinToString(" ").ifBlank { "unknown" }
        val androidVersion = "${Build.VERSION.RELEASE.orEmpty()} (API ${Build.VERSION.SDK_INT})"
        val appVersion = "${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})"
        val activeScreen = latestEntry?.screenName?.ifBlank { lastScreenName } ?: lastScreenName

        return buildString {
            appendLine("=== Hoda Crash Report ===")
            appendLine("Generated At: $nowFormatted")
            appendLine("Device Model: $deviceModel")
            appendLine("Android Version: $androidVersion")
            appendLine("App Version: $appVersion")
            appendLine("Last Screen: $activeScreen")
            if (latestEntry == null) {
                appendLine("Status: لا توجد أعطال مسجلة حتى الآن.")
            } else {
                val crashTime = runCatching {
                    formatter.format(Date(latestEntry.timestampEpochMs))
                }.getOrDefault(latestEntry.timestampEpochMs.toString())
                appendLine("Crash Time: $crashTime")
                appendLine("Thread: ${latestEntry.threadName}")
                appendLine("Exception: ${latestEntry.exceptionType}: ${latestEntry.message}")
                appendLine("--- Stack Trace ---")
                appendLine(latestEntry.stackTrace)
            }
        }
    }

    private fun writeCrashReportTextInternal(
        context: Context,
        latestEntry: AppErrorLogEntry?,
    ) {
        runCatching {
            val file = getCrashReportFile(context)
            file.writeText(formatReportContent(latestEntry), Charsets.UTF_8)
        }
    }

    private fun readLogsInternal(context: Context): List<AppErrorLogEntry> {
        return runCatching {
            val file = File(context.applicationContext.filesDir, LOG_FILE_NAME)
            if (!file.exists()) return emptyList()
            val array = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        AppErrorLogEntry(
                            timestampEpochMs = obj.optLong("timestamp", 0L),
                            threadName = obj.optString("thread", "غير معروف"),
                            exceptionType = obj.optString("type", "Throwable"),
                            message = obj.optString("message", "خطأ غير متوقع"),
                            stackTrace = obj.optString("stack", ""),
                            screenName = obj.optString("screen", ""),
                        ),
                    )
                }
            }.take(MAX_ENTRIES)
        }.getOrDefault(emptyList())
    }

    private fun writeLogsInternal(context: Context, entries: List<AppErrorLogEntry>) {
        runCatching {
            val array = JSONArray()
            entries.take(MAX_ENTRIES).forEach { entry ->
                array.put(
                    JSONObject().apply {
                        put("timestamp", entry.timestampEpochMs)
                        put("thread", entry.threadName)
                        put("type", entry.exceptionType)
                        put("message", entry.message)
                        put("stack", entry.stackTrace)
                        put("screen", entry.screenName)
                    },
                )
            }
            val file = File(context.applicationContext.filesDir, LOG_FILE_NAME)
            file.writeText(array.toString(), Charsets.UTF_8)
        }
    }
}
