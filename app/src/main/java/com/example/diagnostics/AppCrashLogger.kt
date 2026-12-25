package com.example.diagnostics

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.MainActivity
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
) {
    fun formattedTimestampAr(): String {
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale("ar")).format(Date(timestampEpochMs))
        }.getOrElse { timestampEpochMs.toString() }
    }
}

/**
 * Lightweight local crash logger and global uncaught exception handler.
 * Keeps strictly the last 5 recorded errors in internal app storage (`filesDir`),
 * schedules service keep-alive recovery, and flags a calm Arabic notice on next launch.
 */
object AppCrashLogger {

    private const val TAG = "HodaCrashLogger"
    private const val LOG_FILE_NAME = "app_error_logs.json"
    private const val PREFS_NAME = "hoda_crash_recovery_prefs"
    private const val KEY_RECOVERY_NOTICE_PENDING = "recovery_notice_pending"
    private const val KEY_LAST_CRASH_EPOCH_MS = "last_crash_epoch_ms"
    private const val MAX_ENTRIES = 5
    private const val MAX_STACK_CHARS = 2_400
    private const val CRASH_LOOP_GUARD_MS = 8_000L

    private val lock = Any()

    @Volatile
    private var installed = false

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
    ) {
        val stack = runCatching {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            sw.toString().take(MAX_STACK_CHARS)
        }.getOrDefault(throwable.toString().take(MAX_STACK_CHARS))

        recordEntry(
            context = context,
            entry = AppErrorLogEntry(
                timestampEpochMs = timestampEpochMs,
                threadName = threadName.ifBlank { "غير معروف" },
                exceptionType = throwable.javaClass.simpleName.ifBlank { "Throwable" },
                message = throwable.message?.take(400).orEmpty().ifBlank { "خطأ غير متوقع" },
                stackTrace = stack,
            ),
        )
    }

    fun recordEntry(
        context: Context,
        entry: AppErrorLogEntry,
    ) {
        synchronized(lock) {
            val existing = readLogsInternal(context)
            val updated = (listOf(entry) + existing).take(MAX_ENTRIES)
            writeLogsInternal(context, updated)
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
            }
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
                    },
                )
            }
            val file = File(context.applicationContext.filesDir, LOG_FILE_NAME)
            file.writeText(array.toString(), Charsets.UTF_8)
        }
    }
}
