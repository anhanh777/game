package com.nro.screenafk

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class ScreenAfkService : Service() {

    companion object {
        const val CHANNEL_ID = "screen_afk_channel"
        const val NOTIF_ID = 1001

        const val ACTION_START = "com.nro.screenafk.START"
        const val ACTION_STOP = "com.nro.screenafk.STOP"
        const val ACTION_LOCK_BLACK = "com.nro.screenafk.LOCK_BLACK"
        const val ACTION_UNLOCK_BLACK = "com.nro.screenafk.UNLOCK_BLACK"
        const val ACTION_RELOAD_SETTINGS = "com.nro.screenafk.RELOAD_SETTINGS"
        const val ACTION_STATE_CHANGED = "com.nro.screenafk.STATE_CHANGED"

        const val PREFS_NAME = "screen_afk_prefs"
        const val KEY_MODE = "mode" // BLACK_BUBBLE | KEEP_BRIGHT
        const val KEY_BRIGHTNESS = "brightness" // 0.0f | 0.02f | -1.0f
        const val KEY_UNLOCK_MODE = "unlock_mode" // DOUBLE_TAP | LONG_PRESS

        const val MODE_BLACK_BUBBLE = "BLACK_BUBBLE"
        const val MODE_KEEP_BRIGHT = "KEEP_BRIGHT"
        const val UNLOCK_DOUBLE_TAP = "DOUBLE_TAP"
        const val UNLOCK_LONG_PRESS = "LONG_PRESS"

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        @Volatile
        var isBlackScreenActive: Boolean = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private var wakeLock: PowerManager.WakeLock? = null

    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var blackOverlayView: View? = null
    private var keepBrightView: View? = null

    private var timeTextView: TextView? = null
    private var elapsedTextView: TextView? = null
    private var batteryTextView: TextView? = null
    private var unlockHintView: TextView? = null

    private var afkStartTimeMs: Long = 0L
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            updateBlackScreenStats()
            if (isBlackScreenActive) {
                handler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ScreenAFK::WakeLock").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAllOverlays()
                isServiceRunning = false
                isBlackScreenActive = false
                broadcastState()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_LOCK_BLACK -> {
                if (Settings.canDrawOverlays(this)) {
                    ensureForeground()
                    showBlackOverlay()
                }
            }
            ACTION_UNLOCK_BLACK -> {
                hideBlackOverlay()
                refreshModeOverlay()
            }
            ACTION_RELOAD_SETTINGS -> {
                if (isServiceRunning) {
                    refreshModeOverlay()
                }
            }
            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                isServiceRunning = true
                ensureForeground()
                refreshModeOverlay()
                broadcastState()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        stopAllOverlays()
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        isServiceRunning = false
        isBlackScreenActive = false
        broadcastState()
        super.onDestroy()
    }

    private fun ensureForeground() {
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun refreshModeOverlay() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mode = prefs.getString(KEY_MODE, MODE_BLACK_BUBBLE) ?: MODE_BLACK_BUBBLE

        if (mode == MODE_KEEP_BRIGHT) {
            hideBlackOverlay()
            removeBubble()
            showKeepBrightPixel()
        } else {
            removeKeepBrightPixel()
            if (!isBlackScreenActive) {
                showBubble()
            } else {
                // Re-apply brightness/unlock mode if black screen is currently active
                hideBlackOverlay()
                showBlackOverlay()
            }
        }
        updateNotification()
    }

    private fun stopAllOverlays() {
        hideBlackOverlay()
        removeBubble()
        removeKeepBrightPixel()
    }

    private fun showKeepBrightPixel() {
        if (keepBrightView != null) return
        val v = View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        runCatching {
            windowManager.addView(v, params)
            keepBrightView = v
        }
    }

    private fun removeKeepBrightPixel() {
        keepBrightView?.let {
            runCatching { windowManager.removeView(it) }
            keepBrightView = null
        }
    }

    private fun showBubble() {
        if (bubbleView != null) return

        val sizePx = dp(52)
        val bubble = TextView(this).apply {
            text = "🌙"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC0F172A"))
                setStroke(dp(2), Color.parseColor("#22C55E"))
            }
            elevation = dp(6).toFloat()
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(180)
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        runCatching { windowManager.updateViewLayout(bubble, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        showBlackOverlay()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(bubble, params)
            bubbleView = bubble
            bubbleParams = params
        }
    }

    private fun removeBubble() {
        bubbleView?.let {
            runCatching { windowManager.removeView(it) }
            bubbleView = null
            bubbleParams = null
        }
    }

    private fun showBlackOverlay() {
        if (blackOverlayView != null) return
        removeBubble()

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val brightness = prefs.getFloat(KEY_BRIGHTNESS, 0.0f)
        val unlockMode = prefs.getString(KEY_UNLOCK_MODE, UNLOCK_DOUBLE_TAP) ?: UNLOCK_DOUBLE_TAP

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            isClickable = true
            isFocusable = false
        }

        val infoColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val dimColor = Color.parseColor("#64748B")
        val timeTv = TextView(this).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 42f)
            gravity = Gravity.CENTER
        }
        val elapsedTv = TextView(this).apply {
            setTextColor(dimColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        val batteryTv = TextView(this).apply {
            setTextColor(dimColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        val statusTv = TextView(this).apply {
            text = "Đang treo game ngầm (không bấm nút nguồn)"
            setTextColor(Color.parseColor("#475569"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }

        infoColumn.addView(timeTv)
        infoColumn.addView(elapsedTv)
        infoColumn.addView(batteryTv)
        infoColumn.addView(statusTv)

        val infoParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        root.addView(infoColumn, infoParams)

        val unlockBtn = TextView(this).apply {
            text = if (unlockMode == UNLOCK_LONG_PRESS) {
                "🔓 Nhấn giữ 1 giây để mở khóa"
            } else {
                "🔓 Chạm 2 lần vào đây để mở khóa"
            }
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(14), dp(22), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(Color.parseColor("#111827"))
                setStroke(dp(1), Color.parseColor("#334155"))
            }
        }

        if (unlockMode == UNLOCK_LONG_PRESS) {
            val holdRunnable = Runnable {
                hideBlackOverlay()
                refreshModeOverlay()
            }
            unlockBtn.setOnTouchListener { _, ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> {
                        unlockBtn.text = "⏳ Đang mở khóa..."
                        handler.postDelayed(holdRunnable, 750L)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        handler.removeCallbacks(holdRunnable)
                        if (isBlackScreenActive) {
                            unlockBtn.text = "🔓 Nhấn giữ 1 giây để mở khóa"
                        }
                        true
                    }
                    else -> false
                }
            }
        } else {
            var lastTapMs = 0L
            unlockBtn.setOnClickListener {
                val now = System.currentTimeMillis()
                if (now - lastTapMs <= 650L) {
                    hideBlackOverlay()
                    refreshModeOverlay()
                } else {
                    lastTapMs = now
                    unlockBtn.text = "🔓 Chạm thêm 1 lần nữa để mở!"
                    handler.postDelayed({
                        if (isBlackScreenActive) {
                            unlockBtn.text = "🔓 Chạm 2 lần vào đây để mở khóa"
                        }
                    }, 900L)
                }
            }
        }

        val unlockParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply {
            bottomMargin = dp(56)
        }
        root.addView(unlockBtn, unlockParams)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            screenBrightness = brightness
        }

        runCatching {
            windowManager.addView(root, params)
            blackOverlayView = root
            timeTextView = timeTv
            elapsedTextView = elapsedTv
            batteryTextView = batteryTv
            unlockHintView = unlockBtn
            afkStartTimeMs = System.currentTimeMillis()
            isBlackScreenActive = true
            handler.removeCallbacks(ticker)
            handler.post(ticker)
            updateNotification()
            broadcastState()
        }
    }

    private fun hideBlackOverlay() {
        handler.removeCallbacks(ticker)
        blackOverlayView?.let {
            runCatching { windowManager.removeView(it) }
        }
        blackOverlayView = null
        timeTextView = null
        elapsedTextView = null
        batteryTextView = null
        unlockHintView = null
        isBlackScreenActive = false
        updateNotification()
        broadcastState()
    }

    private fun updateBlackScreenStats() {
        val now = System.currentTimeMillis()
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        timeTextView?.text = sdf.format(Date(now))

        val elapsedSec = ((now - afkStartTimeMs) / 1000L).coerceAtLeast(0L)
        val h = elapsedSec / 3600
        val m = (elapsedSec % 3600) / 60
        val s = elapsedSec % 60
        elapsedTextView?.text = String.format(Locale.getDefault(), "Đã treo: %02d:%02d:%02d", h, m, s)

        val bm = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bm?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bm?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        batteryTextView?.text = if (pct >= 0) "Pin hiện tại: $pct%" else ""
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleBlackAction = if (isBlackScreenActive) {
            val unlockPi = PendingIntent.getService(
                this,
                1,
                Intent(this, ScreenAfkService::class.java).apply { action = ACTION_UNLOCK_BLACK },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            NotificationCompat.Action(0, "Mở khóa màn hình", unlockPi)
        } else {
            val lockPi = PendingIntent.getService(
                this,
                2,
                Intent(this, ScreenAfkService::class.java).apply { action = ACTION_LOCK_BLACK },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            NotificationCompat.Action(0, "Phủ đen ngay", lockPi)
        }

        val stopPi = PendingIntent.getService(
            this,
            3,
            Intent(this, ScreenAfkService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Treo Game AFK đang chạy")
            .setContentText(
                if (isBlackScreenActive) "Đang phủ màn hình đen • Giữ game chạy nền"
                else "Chạm nút nổi 🌙 để phủ màn hình đen khi treo"
            )
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(toggleBlackAction)
            .addAction(0, "Tắt dịch vụ", stopPi)
            .build()
    }

    private fun updateNotification() {
        if (!isServiceRunning) return
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIF_ID, buildNotification())
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Treo Game AFK",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Giữ màn hình và phủ đen khi treo game"
        }
        nm.createNotificationChannel(ch)
    }

    private fun broadcastState() {
        sendBroadcast(Intent(ACTION_STATE_CHANGED).apply { setPackage(packageName) })
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
