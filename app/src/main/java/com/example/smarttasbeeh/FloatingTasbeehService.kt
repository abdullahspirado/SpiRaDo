package com.example.smarttasbeeh

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.notifications.PrayerAlertScheduler
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Independent `specialUse` foreground service keeping the authentic beaded floating Tasbeeh
 * above other apps:
 * - Single tap increments count and persists immediately in DataStore (`Dispatchers.IO`).
 * - Long press opens a compact Arabic action menu: تصفير / تغيير الهدف / إغلاق.
 * - Drag moves freely and snaps smoothly to the nearest screen edge (left or right).
 * - Vibrates on tap/goal via [SmartTasbeehVibrator] (automatically muted during phone calls).
 */
class FloatingTasbeehService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var beadsView: FloatingTasbeehBeadsView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var menuView: LinearLayout? = null
    private var snapAnimator: ValueAnimator? = null
    private lateinit var vibrator: SmartTasbeehVibrator

    private var currentCount: Int = 0
    private var currentTarget: Int = 33

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        vibrator = SmartTasbeehVibrator(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        PrayerAlertScheduler(applicationContext).ensureNotificationChannels()
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    (applicationContext as? NoorApplication)?.appContainer?.smartTasbeehStore
                        ?.saveFloatingState(enabled = false)
                }
                stopOverlayAndSelf()
                return START_NOT_STICKY
            }

            ACTION_RESET -> {
                currentCount = 0
                beadsView?.count = 0
                persistState()
                updateNotification()
                return START_STICKY
            }

            ACTION_START, null -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                    stopOverlayAndSelf()
                    return START_NOT_STICKY
                }

                promoteToForeground(buildNotification())
                isRunning.set(true)

                serviceScope.launch {
                    val store = (applicationContext as? NoorApplication)?.appContainer?.smartTasbeehStore
                    val persisted = runCatching { store?.floatingStateFlow?.first() }.getOrNull()
                    if (persisted != null) {
                        currentCount = persisted.count
                        currentTarget = persisted.target
                    }
                    mainHandler.post {
                        attachOrUpdateOverlay()
                        updateNotification()
                    }
                }
                return START_STICKY
            }

            else -> return START_NOT_STICKY
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOrUpdateOverlay() {
        val wm = windowManager ?: return
        val existing = beadsView
        if (existing != null) {
            existing.count = currentCount
            existing.target = currentTarget
            return
        }

        val density = resources.displayMetrics.density
        val sizePx = (88f * density).toInt()
        val screenWidth = resources.displayMetrics.widthPixels
        val marginPx = (8f * density).toInt()

        val view = FloatingTasbeehBeadsView(this).apply {
            count = currentCount
            target = currentTarget
            contentDescription = "المسبحة العائمة: $currentCount من $currentTarget"
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - sizePx - marginPx
            y = (resources.displayMetrics.heightPixels * 0.42f).toInt()
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val longPressMs = ViewConfiguration.getLongPressTimeout().toLong()
        var initialX = 0
        var initialY = 0
        var touchDownRawX = 0f
        var touchDownRawY = 0f
        var isDragging = false
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            if (!isDragging) {
                longPressTriggered = true
                showCompactMenu(params)
            }
        }

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    dismissMenu()
                    initialX = params.x
                    initialY = params.y
                    touchDownRawX = event.rawX
                    touchDownRawY = event.rawY
                    isDragging = false
                    longPressTriggered = false
                    mainHandler.postDelayed(longPressRunnable, longPressMs)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchDownRawX
                    val dy = event.rawY - touchDownRawY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (isDragging) {
                        params.x = initialX + dx.toInt()
                        params.y = (initialY + dy.toInt()).coerceIn(
                            0,
                            (resources.displayMetrics.heightPixels - sizePx).coerceAtLeast(0),
                        )
                        runCatching { wm.updateViewLayout(view, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        if (isDragging) {
                            snapToNearestEdge(view, params)
                        } else if (!longPressTriggered) {
                            incrementCount()
                        }
                    }
                    true
                }

                else -> false
            }
        }

        val added = runCatching {
            wm.addView(view, params)
            true
        }.getOrDefault(false)
        if (added) {
            beadsView = view
            layoutParams = params
            persistState()
        } else {
            stopOverlayAndSelf()
        }
    }

    private fun incrementCount() {
        currentCount += 1
        beadsView?.apply {
            count = currentCount
            contentDescription = "المسبحة العائمة: $currentCount من $currentTarget"
        }
        val goalReached = currentCount > 0 && (currentCount % currentTarget == 0)
        if (goalReached) {
            vibrator.vibrateGoalReached()
        } else {
            vibrator.vibrateLightCount()
        }
        persistState()
        updateNotification()
    }

    private fun snapToNearestEdge(view: FloatingTasbeehBeadsView, params: WindowManager.LayoutParams) {
        val wm = windowManager ?: return
        val density = resources.displayMetrics.density
        val marginPx = (8f * density).toInt()
        val screenWidth = resources.displayMetrics.widthPixels
        val center = params.x + (params.width / 2)
        val targetX = if (center < screenWidth / 2) {
            marginPx
        } else {
            (screenWidth - params.width - marginPx).coerceAtLeast(marginPx)
        }
        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 210L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                runCatching { wm.updateViewLayout(view, params) }
            }
            start()
        }
    }

    private fun showCompactMenu(anchorParams: WindowManager.LayoutParams) {
        dismissMenu()
        val wm = windowManager ?: return
        val density = resources.displayMetrics.density

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (14 * density).toInt(),
                (10 * density).toInt(),
                (14 * density).toInt(),
                (10 * density).toInt(),
            )
            setBackgroundColor(android.graphics.Color.parseColor("#013B2C"))
            elevation = 8f * density
        }

        fun addMenuItem(label: String, onClick: () -> Unit) {
            val tv = TextView(this).apply {
                text = label
                textSize = 14f
                setTextColor(android.graphics.Color.parseColor("#E5CFA0"))
                setPadding(
                    (10 * density).toInt(),
                    (10 * density).toInt(),
                    (10 * density).toInt(),
                    (10 * density).toInt(),
                )
                setOnClickListener {
                    dismissMenu()
                    onClick()
                }
            }
            container.addView(tv)
        }

        addMenuItem("تصفير العداد") {
            currentCount = 0
            beadsView?.count = 0
            persistState()
            updateNotification()
        }
        addMenuItem("الهدف: ٣٣") {
            currentTarget = 33
            beadsView?.target = 33
            persistState()
            updateNotification()
        }
        addMenuItem("الهدف: ٩٩") {
            currentTarget = 99
            beadsView?.target = 99
            persistState()
            updateNotification()
        }
        addMenuItem("الهدف: ١٠٠") {
            currentTarget = 100
            beadsView?.target = 100
            persistState()
            updateNotification()
        }
        addMenuItem("إغلاق المسبحة العائمة") {
            serviceScope.launch {
                (applicationContext as? NoorApplication)?.appContainer?.smartTasbeehStore
                    ?.saveFloatingState(enabled = false)
            }
            stopOverlayAndSelf()
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val menuParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = anchorParams.x.coerceAtLeast((16 * density).toInt())
            y = (anchorParams.y + anchorParams.height + (6 * density).toInt())
                .coerceAtMost((resources.displayMetrics.heightPixels - (220 * density)).toInt().coerceAtLeast(0))
        }

        container.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                dismissMenu()
                true
            } else {
                false
            }
        }

        runCatching {
            wm.addView(container, menuParams)
            menuView = container
        }
    }

    private fun dismissMenu() {
        val wm = windowManager ?: return
        menuView?.let { mv ->
            runCatching { wm.removeView(mv) }
        }
        menuView = null
    }

    private fun persistState() {
        val count = currentCount
        val target = currentTarget
        serviceScope.launch {
            runCatching {
                (applicationContext as? NoorApplication)?.appContainer?.smartTasbeehStore
                    ?.saveFloatingState(enabled = true, count = count, target = target)
            }
        }
    }

    private fun promoteToForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            startForeground(NOTIFICATION_ID, notification, type)
        }.onFailure {
            stopOverlayAndSelf()
        }
    }

    private fun updateNotification() {
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val openPi = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPi = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            Intent(this, FloatingTasbeehService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, PrayerAlertScheduler.CHANNEL_FLOATING_TASBEEH)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("المسبحة العائمة")
            .setContentText("العدد: $currentCount / $currentTarget • اضغط مطولًا للخيارات")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(R.drawable.ic_launcher_foreground, "إغلاق", stopPi)
            .build()
    }

    private fun stopOverlayAndSelf() {
        isRunning.set(false)
        snapAnimator?.cancel()
        dismissMenu()
        beadsView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        beadsView = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        runCatching { NotificationManagerCompat.from(applicationContext).cancel(NOTIFICATION_ID) }
        stopSelf()
    }

    override fun onDestroy() {
        isRunning.set(false)
        snapAnimator?.cancel()
        dismissMenu()
        beadsView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        beadsView = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.hoda.ACTION_FLOATING_TASBEEH_START"
        const val ACTION_STOP = "com.example.hoda.ACTION_FLOATING_TASBEEH_STOP"
        const val ACTION_RESET = "com.example.hoda.ACTION_FLOATING_TASBEEH_RESET"
        const val NOTIFICATION_ID = 7801
        private const val STOP_REQUEST_CODE = 7802

        private val isRunning = AtomicBoolean(false)

        fun isServiceRunning(): Boolean = isRunning.get()

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context.applicationContext,
                    Intent(context.applicationContext, FloatingTasbeehService::class.java).apply {
                        action = ACTION_START
                    },
                )
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, FloatingTasbeehService::class.java).apply {
                        action = ACTION_STOP
                    },
                )
            }
        }
    }
}
