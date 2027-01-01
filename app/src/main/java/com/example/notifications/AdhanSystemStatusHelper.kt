package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

import android.app.NotificationManager
import android.content.ComponentName

data class AdhanReadinessStatus(
    val hasNotificationPermission: Boolean,
    val canScheduleExactAlarms: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val isNotificationPermanentlyDenied: Boolean = false,
    val isNextPrayerServiceRunning: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val isFloatingTasbeehRunning: Boolean = false,
    val hasReadPhoneStatePermission: Boolean = false,
    val canUseFullScreenIntent: Boolean = true,
) {
    val isFullyReady: Boolean
        get() = hasNotificationPermission && canScheduleExactAlarms && isIgnoringBatteryOptimizations

    val isAllReliabilityReady: Boolean
        get() = isFullyReady && canUseFullScreenIntent
}

enum class OemAutostartTarget(
    val id: String,
    val displayNameAr: String,
    val autostartStepsAr: String,
    val lockRecentsStepsAr: String,
    val matchTokens: List<String>,
    val componentTargets: List<Pair<String, String>>,
) {
    REALME(
        id = "realme",
        displayNameAr = "ريلمي",
        autostartStepsAr = "افتح الإعدادات ثم التطبيقات ثم إدارة التطبيقات ثم هدى وفعّل التشغيل التلقائي.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ثم اضغط على النقاط أعلى بطاقة هدى واختر قفل.",
        matchTokens = listOf("realme"),
        componentTargets = listOf(
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.oplus.battery" to "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity",
            "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
        ),
    ),
    OPPO(
        id = "oppo",
        displayNameAr = "أوبو",
        autostartStepsAr = "افتح الإعدادات ثم التطبيقات ثم إدارة التطبيقات ثم هدى وفعّل السماح بالتشغيل التلقائي.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ثم اضغط على النقاط أعلى بطاقة هدى واختر قفل.",
        matchTokens = listOf("oppo", "oneplus"),
        componentTargets = listOf(
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
            "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
        ),
    ),
    XIAOMI(
        id = "xiaomi",
        displayNameAr = "شاومي",
        autostartStepsAr = "افتح الإعدادات ثم التطبيقات ثم إدارة التطبيقات ثم هدى وفعّل التشغيل التلقائي.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ثم اضغط مطوّلًا على تطبيق هدى واضغط أيقونة القفل.",
        matchTokens = listOf("xiaomi", "redmi", "poco"),
        componentTargets = listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.miui.powerkeeper" to "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
        ),
    ),
    VIVO(
        id = "vivo",
        displayNameAr = "فيفو",
        autostartStepsAr = "افتح الإعدادات ثم التطبيقات ثم هدى ثم الأذونات وفعّل التشغيل التلقائي.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ثم اسحب بطاقة هدى للأسفل واضغط أيقونة القفل.",
        matchTokens = listOf("vivo", "iqoo"),
        componentTargets = listOf(
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        ),
    ),
    HUAWEI(
        id = "huawei",
        displayNameAr = "هواوي",
        autostartStepsAr = "افتح الإعدادات ثم البطارية ثم تشغيل التطبيقات وأوقف الإدارة التلقائية لتطبيق هدى وفعّل الخيارات الثلاثة.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ثم اسحب بطاقة هدى للأسفل حتى تظهر علامة القفل.",
        matchTokens = listOf("huawei", "honor"),
        componentTargets = listOf(
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
        ),
    ),
    SAMSUNG(
        id = "samsung",
        displayNameAr = "سامسونج",
        autostartStepsAr = "افتح العناية بالجهاز ثم البطارية ثم حدود استخدام الخلفية وأضف هدى إلى التطبيقات التي لا تدخل وضع السكون أبدًا.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ثم اضغط أيقونة هدى أعلى البطاقة واختر إبقاء التطبيق مفتوحًا.",
        matchTokens = listOf("samsung"),
        componentTargets = listOf(
            "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            "com.samsung.android.sm" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            "com.samsung.android.lool" to "com.samsung.android.sm.ui.battery.BatteryActivity",
        ),
    );

    companion object {
        fun detect(manufacturer: String = Build.MANUFACTURER.orEmpty()): OemAutostartTarget? {
            val normalized = manufacturer.lowercase(java.util.Locale.US)
            return entries.firstOrNull { target ->
                target.matchTokens.any { token -> normalized.contains(token) }
            }
        }
    }
}

enum class DeviceManufacturerGuide(
    val id: String,
    val displayNameAr: String,
    val autostartStepsAr: String,
    val batteryStepsAr: String,
    val lockRecentsStepsAr: String,
    val matchTokens: List<String>,
) {
    XIAOMI(
        id = "xiaomi",
        displayNameAr = "شاومي (Xiaomi / Redmi / POCO)",
        autostartStepsAr = "افتح الإعدادات ← التطبيقات ← إدارة التطبيقات ← هدى ← فعّل «التشغيل التلقائي» (Autostart).",
        batteryStepsAr = "من نفس صفحة التطبيق: موفّر البطارية ← اختر «بدون قيود».",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ← اضغط مطوّلًا على تطبيق هدى ← اضغط أيقونة القفل.",
        matchTokens = listOf("xiaomi", "redmi", "poco"),
    ),
    SAMSUNG(
        id = "samsung",
        displayNameAr = "سامسونج (Samsung)",
        autostartStepsAr = "الإعدادات ← العناية بالجهاز ← البطارية ← حدود استخدام الخلفية ← أضف هدى إلى «التطبيقات التي لا تدخل في وضع السكون أبدًا».",
        batteryStepsAr = "الإعدادات ← التطبيقات ← هدى ← البطارية ← اختر «غير مقيّد».",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ← اضغط على أيقونة هدى أعلى البطاقة ← اختر «إبقاء التطبيق مفتوحًا».",
        matchTokens = listOf("samsung"),
    ),
    OPPO(
        id = "oppo",
        displayNameAr = "أوبو (OPPO / Realme)",
        autostartStepsAr = "الإعدادات ← التطبيقات ← إدارة التطبيقات ← هدى ← فعّل «السماح بالتشغيل التلقائي».",
        batteryStepsAr = "استخدام البطارية ← فعّل «السماح بالنشاط في الخلفية» وأوقف تحسين البطارية التلقائي.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ← اضغط النقاط أعلى بطاقة هدى ← اختر «قفل».",
        matchTokens = listOf("oppo", "realme", "oneplus"),
    ),
    VIVO(
        id = "vivo",
        displayNameAr = "فيفو (Vivo)",
        autostartStepsAr = "الإعدادات ← التطبيقات ← هدى ← الأذونات ← فعّل «التشغيل التلقائي» أو من iManager ← التشغيل التلقائي.",
        batteryStepsAr = "الإعدادات ← البطارية ← استهلاك الطاقة في الخلفية ← اسمح لـ «هدى» بالعمل في الخلفية دون تقييد.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ← اسحب بطاقة هدى للأسفل أو اضغط السهم ← اختر «قفل».",
        matchTokens = listOf("vivo", "iqoo"),
    ),
    INFINIX(
        id = "infinix",
        displayNameAr = "إنفينكس (Infinix)",
        autostartStepsAr = "افتح تطبيق Phone Master ← إدارة التطبيقات ← التشغيل التلقائي ← فعّل تطبيق هدى.",
        batteryStepsAr = "الإعدادات ← البطارية ← الإعدادات المتقدمة ← استثناء هدى من قيود توفير الطاقة.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ← اضغط أيقونة القفل في بطاقة هدى.",
        matchTokens = listOf("infinix"),
    ),
    TECNO(
        id = "tecno",
        displayNameAr = "تكنو (Tecno)",
        autostartStepsAr = "افتح Phone Master ← أدوات التطبيقات ← التشغيل التلقائي ← فعّل «هدى».",
        batteryStepsAr = "الإعدادات ← البطارية ← إدارة تطبيقات الخلفية ← اجعل «هدى» بدون قيود.",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ← اسحب بطاقة هدى للأسفل أو اضغط القفل أعلى البطاقة.",
        matchTokens = listOf("tecno"),
    ),
    HUAWEI(
        id = "huawei",
        displayNameAr = "هواوي (Huawei / Honor)",
        autostartStepsAr = "الإعدادات ← البطارية ← تشغيل التطبيقات ← ابحث عن «هدى» ← أوقف الإدارة التلقائية وفعّل «التشغيل التلقائي» و«التشغيل الثانوي» و«العمل في الخلفية».",
        batteryStepsAr = "الإعدادات ← التطبيقات ← هدى ← البطارية ← فعّل «تجاهل تحسينات البطارية».",
        lockRecentsStepsAr = "افتح التطبيقات الأخيرة ← اسحب بطاقة هدى للأسفل حتى تظهر علامة القفل.",
        matchTokens = listOf("huawei", "honor"),
    );

    companion object {
        fun detect(manufacturer: String = Build.MANUFACTURER.orEmpty()): DeviceManufacturerGuide? {
            val normalized = manufacturer.lowercase(java.util.Locale.US)
            return entries.firstOrNull { guide ->
                guide.matchTokens.any { token -> normalized.contains(token) }
            }
        }
    }
}

/**
 * Inspects Android runtime permissions & system power settings required for reliable Adhan
 * delivery on Android 12/13/14+ devices, tracks permanent `POST_NOTIFICATIONS` denial, and
 * constructs pure system-settings Intents.
 */
object AdhanSystemStatusHelper {

    private const val PREFS_NAME = "adhan_permission_prefs"
    private const val KEY_NOTIF_REQUESTED = "post_notifications_requested"
    private const val KEY_AUTOSTART_REVIEWED = "oem_autostart_reviewed"
    private const val KEY_LOCK_RECENTS_REVIEWED = "oem_lock_recents_reviewed"

    fun snapshot(context: Context, activity: Activity? = context.findActivity()): AdhanReadinessStatus {
        val hasPerm = hasNotificationPermission(context)
        return AdhanReadinessStatus(
            hasNotificationPermission = hasPerm,
            canScheduleExactAlarms = PrayerAlertScheduler.canScheduleExactAlarms(context),
            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
            isNotificationPermanentlyDenied = !hasPerm && isNotificationPermissionPermanentlyDenied(
                context = context,
                activity = activity,
            ),
            isNextPrayerServiceRunning = NextPrayerForegroundService.isServiceRunning(),
            canDrawOverlays = canDrawOverlays(context),
            isFloatingTasbeehRunning = com.example.smarttasbeeh.FloatingTasbeehService.isServiceRunning(),
            hasReadPhoneStatePermission = hasReadPhoneStatePermission(context),
            canUseFullScreenIntent = canUseFullScreenIntent(context),
        )
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val notificationManager = context.getSystemService(NotificationManager::class.java) ?: return true
        return notificationManager.canUseFullScreenIntent()
    }

    fun buildFullScreenIntentSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppNotificationSettingsIntent(context)
        }
    }

    fun openFullScreenIntentSettings(context: Context): Boolean {
        val launched = runCatching {
            context.startActivity(buildFullScreenIntentSettingsIntent(context))
            true
        }.getOrDefault(false)
        if (launched) return true
        val notifLaunched = runCatching {
            context.startActivity(buildAppNotificationSettingsIntent(context))
            true
        }.getOrDefault(false)
        if (notifLaunched) return true
        return openAppDetailsSettings(context)
    }

    fun buildOemAutostartIntents(target: OemAutostartTarget): List<Intent> {
        return target.componentTargets.map { (pkg, cls) ->
            Intent().apply {
                component = ComponentName(pkg, cls)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun openOemAutostartSettings(
        context: Context,
        target: OemAutostartTarget? = OemAutostartTarget.detect(),
    ): Boolean {
        markAutostartReviewed(context)
        if (target != null) {
            for (intent in buildOemAutostartIntents(target)) {
                val launched = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (launched) return true
            }
        }
        return openAppDetailsSettings(context)
    }

    fun markAutostartReviewed(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTOSTART_REVIEWED, true)
            .apply()
    }

    fun isAutostartReviewed(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTOSTART_REVIEWED, false)
    }

    fun markLockInRecentsReviewed(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOCK_RECENTS_REVIEWED, true)
            .apply()
    }

    fun isLockInRecentsReviewed(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LOCK_RECENTS_REVIEWED, false)
    }

    fun canDrawOverlays(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    fun hasReadPhoneStatePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun buildOverlayPermissionIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppDetailsSettingsIntent(context)
        }
    }

    fun openOverlayPermissionSettings(context: Context): Boolean {
        val launched = runCatching {
            context.startActivity(buildOverlayPermissionIntent(context))
            true
        }.getOrDefault(false)
        if (launched) return true
        return openAppDetailsSettings(context)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val channelEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        return runtimeGranted && channelEnabled
    }

    fun markNotificationPermissionRequested(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NOTIF_REQUESTED, true)
            .apply()
    }

    fun wasNotificationPermissionRequested(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIF_REQUESTED, false)
    }

    fun isNotificationPermissionPermanentlyDenied(
        context: Context,
        activity: Activity? = context.findActivity(),
    ): Boolean {
        if (hasNotificationPermission(context)) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            // Below Android 13 there is no runtime dialog; disabled notifications mean app settings must be opened.
            return !NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        val runtimeGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (runtimeGranted && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            // Runtime permission is granted, yet the user toggled notifications OFF in system settings.
            return true
        }
        if (!wasNotificationPermissionRequested(context)) return false
        val hostActivity = activity ?: return false
        return !ActivityCompat.shouldShowRequestPermissionRationale(
            hostActivity,
            Manifest.permission.POST_NOTIFICATIONS,
        )
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun buildAppNotificationSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppDetailsSettingsIntent(context)
        }
    }

    fun buildAppDetailsSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openAppDetailsSettings(context: Context): Boolean {
        val detailsLaunched = runCatching {
            context.startActivity(buildAppDetailsSettingsIntent(context))
            true
        }.getOrDefault(false)
        if (detailsLaunched) return true
        return runCatching {
            context.startActivity(buildAppNotificationSettingsIntent(context))
            true
        }.getOrDefault(false)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    @SuppressLint("BatteryLife")
    fun buildIgnoreBatteryOptimizationsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun buildBatteryOptimizationListSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun openBatteryOptimizationSettings(context: Context): Boolean {
        val direct = buildIgnoreBatteryOptimizationsIntent(context)
        val launchedDirect = runCatching {
            context.startActivity(direct)
            true
        }.getOrDefault(false)
        if (launchedDirect) return true

        val fallback = buildBatteryOptimizationListSettingsIntent()
        return runCatching {
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }
}
