package com.example.smarttasbeeh

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.data.preferences.FloatingTasbeehPersistedState
import com.example.notifications.PrayerAlertScheduler
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Independent `specialUse` foreground service keeping the floating emerald Tasbeeh
 * above other apps:
 * - Resizable (96..220dp, default 132dp) via two `+`/`−` buttons OR corner drag handle; size persisted.
 * - Single tap increments count and persists immediately in DataStore (`Dispatchers.IO`).
 * - Reaching target vibrates gently and auto-advances to the next dhikr in the group.
 * - Completing the whole group displays `"خلصت أذكارك"` with an `"ابدأ من جديد"` button.
 * - Long press opens a compact Arabic action menu.
 * - Drag moves freely and snaps smoothly to the nearest horizontal screen edge.
 */
class FloatingTasbeehService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var rootContainer: FrameLayout? = null
    private var beadsView: FloatingTasbeehBeadsView? = null
    private var completionCard: LinearLayout? = null
    private var resizeControlsRow: LinearLayout? = null
    private var resizeHandleView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var menuView: LinearLayout? = null
    private var snapAnimator: ValueAnimator? = null
    private lateinit var vibrator: SmartTasbeehVibrator

    private var session: FloatingTasbeehSession = FloatingTasbeehSession(FloatingTasbeehSession.DEFAULT_PHRASES)
    private var currentSizeDp: Int = FloatingTasbeehPersistedState.DEFAULT_SIZE_DP

    private val clearPulseRunnable = Runnable {
        beadsView?.isGoalPulse = false
    }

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
                session.resetCurrent()
                syncOverlayFromSession()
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
                    val container = (applicationContext as? NoorApplication)?.appContainer
                    val persisted = runCatching { container?.smartTasbeehStore?.floatingStateFlow?.first() }.getOrNull()
                    val dbPhrases = runCatching {
                        container?.tasbeehDao?.observeTasbeehItems()?.first()
                            ?.filter { it.phraseAr.isNotBlank() && it.targetCount > 0 }
                            ?.map { FloatingTasbeehPhrase(titleAr = it.phraseAr, target = it.targetCount) }
                    }.getOrNull().orEmpty()

                    currentSizeDp = (persisted?.sizeDp ?: FloatingTasbeehPersistedState.DEFAULT_SIZE_DP)
                        .coerceIn(FloatingTasbeehPersistedState.MIN_SIZE_DP, FloatingTasbeehPersistedState.MAX_SIZE_DP)

                    session = FloatingTasbeehSession(
                        phrases = if (dbPhrases.isNotEmpty()) dbPhrases else FloatingTasbeehSession.DEFAULT_PHRASES,
                        initialIndex = persisted?.dhikrIndex ?: 0,
                        initialCount = persisted?.count ?: 0,
                        initialTargetOverride = persisted?.target?.takeIf { it > 0 && persisted.dhikrIndex == 0 && persisted.count > 0 },
                        initialGroupCompleted = persisted?.groupCompleted ?: false,
                    )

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
        val existing = rootContainer
        if (existing != null) {
            applyOverlaySize(currentSizeDp, persist = false)
            syncOverlayFromSession()
            return
        }

        val density = resources.displayMetrics.density
        val controlsHeightPx = (32f * density).toInt()
        val beadsSizePx = (currentSizeDp * density).toInt()
        val containerHeightPx = beadsSizePx + controlsHeightPx
        val screenWidth = resources.displayMetrics.widthPixels
        val marginPx = (8f * density).toInt()

        val root = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }

        val view = FloatingTasbeehBeadsView(this).apply {
            count = session.currentCount
            target = session.currentTarget
            dhikrLabel = session.currentPhrase.titleAr
            contentDescription = buildAccessibilityText()
        }
        val beadsParams = FrameLayout.LayoutParams(beadsSizePx, beadsSizePx).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = controlsHeightPx
        }
        root.addView(view, beadsParams)

        // Compact top resize bar (− / +)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E6013B2C"))
                cornerRadius = 16f * density
                setStroke((1f * density).toInt(), Color.parseColor("#C5A45D"))
            }
            setPadding((4f * density).toInt(), (2f * density).toInt(), (4f * density).toInt(), (2f * density).toInt())
        }

        fun makeSizeBtn(symbol: String, desc: String, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = symbol
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                contentDescription = desc
                setTextColor(Color.parseColor("#F6F4ED"))
                minWidth = (28f * density).toInt()
                minHeight = (24f * density).toInt()
                setOnClickListener { onClick() }
            }
        }

        val shrinkBtn = makeSizeBtn("−", "تصغير المسبحة") {
            applyOverlaySize(currentSizeDp - FloatingTasbeehPersistedState.SIZE_STEP_DP, persist = true)
        }
        val growBtn = makeSizeBtn("+", "تكبير المسبحة") {
            applyOverlaySize(currentSizeDp + FloatingTasbeehPersistedState.SIZE_STEP_DP, persist = true)
        }
        val divider = View(this).apply {
            setBackgroundColor(Color.parseColor("#66C5A45D"))
        }
        topBar.addView(shrinkBtn)
        topBar.addView(divider, LinearLayout.LayoutParams((1f * density).toInt().coerceAtLeast(1), (14f * density).toInt()))
        topBar.addView(growBtn)

        val topBarParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            (26f * density).toInt(),
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        root.addView(topBar, topBarParams)

        // Corner drag-to-resize handle
        val handle = TextView(this).apply {
            text = "⤢"
            textSize = 12f
            gravity = Gravity.CENTER
            contentDescription = "اسحب لتغيير حجم المسبحة"
            setTextColor(Color.parseColor("#F6F4ED"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E6013B2C"))
                setStroke((1f * density).toInt(), Color.parseColor("#C5A45D"))
            }
        }
        val handleSizePx = (24f * density).toInt()
        val handleParams = FrameLayout.LayoutParams(handleSizePx, handleSizePx).apply {
            gravity = Gravity.BOTTOM or Gravity.END
        }
        root.addView(handle, handleParams)

        // Completion overlay card shown when all group phrases are finished
        val doneCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = if (session.isGroupCompleted) View.VISIBLE else View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5013B2C"))
                cornerRadius = 20f * density
                setStroke((1.5f * density).toInt(), Color.parseColor("#C5A45D"))
            }
            setPadding((12f * density).toInt(), (10f * density).toInt(), (12f * density).toInt(), (10f * density).toInt())

            val doneTitle = TextView(context).apply {
                text = context.getString(R.string.floating_tasbeeh_group_done)
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#F0DC9E"))
            }
            val restartBtn = TextView(context).apply {
                text = context.getString(R.string.floating_tasbeeh_restart)
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#013B2C"))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#C5A45D"))
                    cornerRadius = 14f * density
                }
                setPadding((12f * density).toInt(), (6f * density).toInt(), (12f * density).toInt(), (6f * density).toInt())
                setOnClickListener {
                    session.restartGroup()
                    syncOverlayFromSession()
                    persistState()
                    updateNotification()
                }
            }
            addView(doneTitle)
            addView(
                restartBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = (8f * density).toInt() },
            )
        }
        val doneParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            beadsSizePx,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = controlsHeightPx
        }
        root.addView(doneCard, doneParams)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            beadsSizePx,
            containerHeightPx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenWidth - beadsSizePx - marginPx).coerceAtLeast(marginPx)
            y = (resources.displayMetrics.heightPixels * 0.38f).toInt()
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
                            (resources.displayMetrics.heightPixels - params.height).coerceAtLeast(0),
                        )
                        runCatching { wm.updateViewLayout(root, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        if (isDragging) {
                            snapToNearestEdge(root, params)
                        } else if (!longPressTriggered) {
                            handleTap()
                        }
                    }
                    true
                }

                else -> false
            }
        }

        var resizeStartRawX = 0f
        var resizeStartRawY = 0f
        var resizeStartSizeDp = currentSizeDp
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    dismissMenu()
                    resizeStartRawX = event.rawX
                    resizeStartRawY = event.rawY
                    resizeStartSizeDp = currentSizeDp
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dxDp = (event.rawX - resizeStartRawX) / density
                    val dyDp = (event.rawY - resizeStartRawY) / density
                    val deltaDp = max(dxDp, dyDp)
                    val targetDp = (resizeStartSizeDp + deltaDp).roundToInt()
                    applyOverlaySize(targetDp, persist = false)
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    applyOverlaySize(currentSizeDp, persist = true)
                    true
                }

                else -> false
            }
        }

        val added = runCatching {
            wm.addView(root, params)
            true
        }.getOrDefault(false)
        if (added) {
            rootContainer = root
            beadsView = view
            completionCard = doneCard
            resizeControlsRow = topBar
            resizeHandleView = handle
            layoutParams = params
            syncOverlayFromSession()
            persistState()
        } else {
            stopOverlayAndSelf()
        }
    }

    private fun applyOverlaySize(requestedDp: Int, persist: Boolean) {
        val clampedDp = requestedDp.coerceIn(
            FloatingTasbeehPersistedState.MIN_SIZE_DP,
            FloatingTasbeehPersistedState.MAX_SIZE_DP,
        )
        currentSizeDp = clampedDp
        val root = rootContainer ?: return
        val params = layoutParams ?: return
        val wm = windowManager ?: return

        val density = resources.displayMetrics.density
        val controlsHeightPx = (32f * density).toInt()
        val beadsSizePx = (clampedDp * density).toInt()
        val totalHeightPx = beadsSizePx + controlsHeightPx

        beadsView?.layoutParams = (beadsView?.layoutParams as? FrameLayout.LayoutParams)?.apply {
            width = beadsSizePx
            height = beadsSizePx
            topMargin = controlsHeightPx
        }
        completionCard?.layoutParams = (completionCard?.layoutParams as? FrameLayout.LayoutParams)?.apply {
            width = beadsSizePx
            height = beadsSizePx
            topMargin = controlsHeightPx
        }

        val screenWidth = resources.displayMetrics.widthPixels
        val marginPx = (8f * density).toInt()
        params.width = beadsSizePx
        params.height = totalHeightPx
        params.x = params.x.coerceIn(marginPx, (screenWidth - beadsSizePx - marginPx).coerceAtLeast(marginPx))
        params.y = params.y.coerceIn(0, (resources.displayMetrics.heightPixels - totalHeightPx).coerceAtLeast(0))
        runCatching { wm.updateViewLayout(root, params) }

        if (persist) {
            persistState()
        }
    }

    private fun handleTap() {
        val result = session.onTap()
        if (result.goalReached) {
            vibrator.vibrateGoalReached()
            beadsView?.isGoalPulse = true
            mainHandler.removeCallbacks(clearPulseRunnable)
            mainHandler.postDelayed(clearPulseRunnable, 420L)
        } else {
            vibrator.vibrateLightCount()
        }
        syncOverlayFromSession()
        persistState()
        updateNotification()
    }

    private fun syncOverlayFromSession() {
        val done = session.isGroupCompleted
        beadsView?.apply {
            visibility = if (done) View.INVISIBLE else View.VISIBLE
            count = session.currentCount
            target = session.currentTarget
            dhikrLabel = session.currentPhrase.titleAr
            contentDescription = buildAccessibilityText()
        }
        completionCard?.visibility = if (done) View.VISIBLE else View.GONE
    }

    private fun buildAccessibilityText(): String {
        return if (session.isGroupCompleted) {
            getString(R.string.floating_tasbeeh_group_done)
        } else {
            "المسبحة العائمة: ${session.currentPhrase.titleAr}، ${session.currentCount} من ${session.currentTarget}"
        }
    }

    private fun snapToNearestEdge(view: View, params: WindowManager.LayoutParams) {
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
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#013B2C"))
                cornerRadius = 16f * density
                setStroke((1f * density).toInt(), Color.parseColor("#C5A45D"))
            }
            elevation = 8f * density
        }

        fun addMenuItem(label: String, onClick: () -> Unit) {
            val tv = TextView(this).apply {
                text = label
                textSize = 14f
                setTextColor(Color.parseColor("#F6F4ED"))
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

        addMenuItem("تصفير العداد الحالي") {
            session.resetCurrent()
            syncOverlayFromSession()
            persistState()
            updateNotification()
        }
        addMenuItem("إعادة المجموعة من البداية") {
            session.restartGroup()
            syncOverlayFromSession()
            persistState()
            updateNotification()
        }
        addMenuItem("الهدف: ٣٣") {
            session.setTarget(33)
            syncOverlayFromSession()
            persistState()
            updateNotification()
        }
        addMenuItem("الهدف: ٩٩") {
            session.setTarget(99)
            syncOverlayFromSession()
            persistState()
            updateNotification()
        }
        addMenuItem("الهدف: ١٠٠") {
            session.setTarget(100)
            syncOverlayFromSession()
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
                .coerceAtMost((resources.displayMetrics.heightPixels - (260 * density)).toInt().coerceAtLeast(0))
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
        val count = session.currentCount
        val target = session.currentTarget
        val index = session.currentIndex
        val completed = session.isGroupCompleted
        val sizeDp = currentSizeDp
        serviceScope.launch {
            runCatching {
                (applicationContext as? NoorApplication)?.appContainer?.smartTasbeehStore
                    ?.saveFloatingState(
                        enabled = true,
                        count = count,
                        target = target,
                        sizeDp = sizeDp,
                        dhikrIndex = index,
                        groupCompleted = completed,
                    )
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
        val body = if (session.isGroupCompleted) {
            getString(R.string.floating_tasbeeh_group_done)
        } else {
            "${session.currentPhrase.titleAr} • ${session.currentCount} / ${session.currentTarget}"
        }
        return NotificationCompat.Builder(this, PrayerAlertScheduler.CHANNEL_FLOATING_TASBEEH)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("المسبحة العائمة")
            .setContentText(body)
            .setContentIntent(openPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(R.drawable.ic_launcher_foreground, "إغلاق", stopPi)
            .build()
    }

    private fun stopOverlayAndSelf() {
        isRunning.set(false)
        mainHandler.removeCallbacks(clearPulseRunnable)
        snapAnimator?.cancel()
        dismissMenu()
        rootContainer?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        rootContainer = null
        beadsView = null
        completionCard = null
        resizeControlsRow = null
        resizeHandleView = null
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
        mainHandler.removeCallbacks(clearPulseRunnable)
        snapAnimator?.cancel()
        dismissMenu()
        rootContainer?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        rootContainer = null
        beadsView = null
        completionCard = null
        resizeControlsRow = null
        resizeHandleView = null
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
