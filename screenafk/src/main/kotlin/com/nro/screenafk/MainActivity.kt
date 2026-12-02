package com.nro.screenafk

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var overlayPermBtn: Button
    private lateinit var batteryPermBtn: Button
    private lateinit var toggleServiceBtn: Button
    private lateinit var lockNowBtn: Button

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshUi() }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshUi()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(ScreenAfkService.PREFS_NAME, Context.MODE_PRIVATE)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(24))
        }
        scroll.addView(root)

        val title = TextView(this).apply {
            text = "Treo Game AFK (Màn Hình Đen)"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            typeface = Typeface.DEFAULT_BOLD
        }
        val subtitle = TextView(this).apply {
            text = "Giữ màn hình luôn chạy để game .apk không bị ngắt, đồng thời phủ đen khóa cảm ứng chống chạm nhầm & tiết kiệm pin."
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(6), 0, dp(14))
        }
        root.addView(title)
        root.addView(subtitle)

        // Status Card
        val statusCard = makeCard()
        statusText = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
        }
        statusCard.addView(statusText)

        toggleServiceBtn = Button(this).apply {
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnClickListener {
                if (ScreenAfkService.isServiceRunning) {
                    startService(Intent(this@MainActivity, ScreenAfkService::class.java).apply {
                        action = ScreenAfkService.ACTION_STOP
                    })
                } else {
                    if (!Settings.canDrawOverlays(this@MainActivity)) {
                        Toast.makeText(
                            this@MainActivity,
                            "Vui lòng cấp quyền 'Hiển thị trên ứng dụng khác' trước!",
                            Toast.LENGTH_SHORT
                        ).show()
                        openOverlaySettings()
                        return@setOnClickListener
                    }
                    requestNotifIfNeeded()
                    val startIntent = Intent(this@MainActivity, ScreenAfkService::class.java).apply {
                        action = ScreenAfkService.ACTION_START
                    }
                    ContextCompat.startForegroundService(this@MainActivity, startIntent)
                }
            }
        }
        statusCard.addView(toggleServiceBtn, linearParams(top = 12))

        lockNowBtn = Button(this).apply {
            text = "🌙 Phủ Màn Hình Đen Ngay"
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#1E40AF"))
            setOnClickListener {
                startService(Intent(this@MainActivity, ScreenAfkService::class.java).apply {
                    action = ScreenAfkService.ACTION_LOCK_BLACK
                })
            }
        }
        statusCard.addView(lockNowBtn, linearParams(top = 8))
        root.addView(statusCard, linearParams(bottom = 12))

        // Permissions Card
        val permCard = makeCard()
        permCard.addView(sectionHeader("1. Quyền cần thiết"))
        overlayPermBtn = Button(this).apply {
            setOnClickListener { openOverlaySettings() }
        }
        batteryPermBtn = Button(this).apply {
            setOnClickListener { openBatteryOptimizationSettings() }
        }
        permCard.addView(overlayPermBtn, linearParams(top = 8))
        permCard.addView(batteryPermBtn, linearParams(top = 8))
        root.addView(permCard, linearParams(bottom = 12))

        // Mode Card
        val modeCard = makeCard()
        modeCard.addView(sectionHeader("2. Chế độ hoạt động"))
        val modeGroup = RadioGroup(this)
        val rbBubble = RadioButton(this).apply {
            id = 101
            text = "Nút nổi + Phủ màn hình đen (Khuyên dùng)"
            setTextColor(Color.WHITE)
        }
        val rbKeepBright = RadioButton(this).apply {
            id = 102
            text = "Chỉ giữ màn hình sáng (Không phủ đen)"
            setTextColor(Color.WHITE)
        }
        modeGroup.addView(rbBubble)
        modeGroup.addView(rbKeepBright)
        val savedMode = prefs.getString(ScreenAfkService.KEY_MODE, ScreenAfkService.MODE_BLACK_BUBBLE)
        modeGroup.check(if (savedMode == ScreenAfkService.MODE_KEEP_BRIGHT) 102 else 101)
        modeGroup.setOnCheckedChangeListener { _, checkedId ->
            val newMode = if (checkedId == 102) ScreenAfkService.MODE_KEEP_BRIGHT else ScreenAfkService.MODE_BLACK_BUBBLE
            prefs.edit().putString(ScreenAfkService.KEY_MODE, newMode).apply()
            notifyServiceReload()
        }
        modeCard.addView(modeGroup, linearParams(top = 6))
        root.addView(modeCard, linearParams(bottom = 12))

        // Brightness & Unlock Card
        val optCard = makeCard()
        optCard.addView(sectionHeader("3. Độ sáng khi phủ đen"))
        val brightGroup = RadioGroup(this)
        val rbBright0 = RadioButton(this).apply {
            id = 201
            text = "Tối nhất (0% - tiết kiệm pin nhất)"
            setTextColor(Color.WHITE)
        }
        val rbBright2 = RadioButton(this).apply {
            id = 202
            text = "Mờ nhẹ (2%)"
            setTextColor(Color.WHITE)
        }
        val rbBrightSys = RadioButton(this).apply {
            id = 203
            text = "Giữ theo độ sáng máy"
            setTextColor(Color.WHITE)
        }
        brightGroup.addView(rbBright0)
        brightGroup.addView(rbBright2)
        brightGroup.addView(rbBrightSys)
        val savedBright = prefs.getFloat(ScreenAfkService.KEY_BRIGHTNESS, 0.0f)
        brightGroup.check(
            when {
                savedBright < 0f -> 203
                savedBright > 0.005f -> 202
                else -> 201
            }
        )
        brightGroup.setOnCheckedChangeListener { _, checkedId ->
            val valBright = when (checkedId) {
                203 -> -1.0f
                202 -> 0.02f
                else -> 0.0f
            }
            prefs.edit().putFloat(ScreenAfkService.KEY_BRIGHTNESS, valBright).apply()
            notifyServiceReload()
        }
        optCard.addView(brightGroup, linearParams(top = 6, bottom = 10))

        optCard.addView(sectionHeader("4. Cách mở khóa màn hình đen"))
        val unlockGroup = RadioGroup(this)
        val rbDoubleTap = RadioButton(this).apply {
            id = 301
            text = "Chạm đúp 2 lần vào nút mở khóa"
            setTextColor(Color.WHITE)
        }
        val rbLongPress = RadioButton(this).apply {
            id = 302
            text = "Nhấn giữ 1 giây để mở khóa"
            setTextColor(Color.WHITE)
        }
        unlockGroup.addView(rbDoubleTap)
        unlockGroup.addView(rbLongPress)
        val savedUnlock = prefs.getString(ScreenAfkService.KEY_UNLOCK_MODE, ScreenAfkService.UNLOCK_DOUBLE_TAP)
        unlockGroup.check(if (savedUnlock == ScreenAfkService.UNLOCK_LONG_PRESS) 302 else 301)
        unlockGroup.setOnCheckedChangeListener { _, checkedId ->
            val uMode = if (checkedId == 302) ScreenAfkService.UNLOCK_LONG_PRESS else ScreenAfkService.UNLOCK_DOUBLE_TAP
            prefs.edit().putString(ScreenAfkService.KEY_UNLOCK_MODE, uMode).apply()
            notifyServiceReload()
        }
        optCard.addView(unlockGroup, linearParams(top = 6))
        root.addView(optCard, linearParams(bottom = 12))

        // Guide Card
        val guideCard = makeCard()
        guideCard.addView(sectionHeader("Hướng dẫn nhanh"))
        guideCard.addView(
            TextView(this).apply {
                text = "• Bước 1: Cấp 2 quyền ở trên và bấm BẬT TREO GAME AFK.\n" +
                    "• Bước 2: Mở game NRO (.apk) lên như bình thường.\n" +
                    "• Bước 3: Chạm nút nổi 🌙 ở góc màn hình để phủ đen khóa cảm ứng.\n" +
                    "• Lưu ý: KHÔNG bấm nút nguồn tắt màn hình (vì bấm nút nguồn là Android khóa cứng máy và ngắt game)."
                setTextColor(Color.parseColor("#CBD5E1"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(0, dp(6), 0, 0)
            }
        )
        root.addView(guideCard)

        setContentView(scroll)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(ScreenAfkService.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(stateReceiver, filter)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    override fun onStop() {
        runCatching { unregisterReceiver(stateReceiver) }
        super.onStop()
    }

    private fun refreshUi() {
        val running = ScreenAfkService.isServiceRunning
        statusText.text = if (running) "● Trạng thái: ĐANG CHẠY (Nút nổi đã bật)" else "○ Trạng thái: ĐANG TẮT"
        statusText.setTextColor(Color.parseColor(if (running) "#22C55E" else "#F87171"))

        toggleServiceBtn.text = if (running) "TẮT DỊCH VỤ AFK" else "BẬT TREO GAME AFK"
        toggleServiceBtn.backgroundTintList = android.content.res.ColorStateList.valueOf(
            Color.parseColor(if (running) "#DC2626" else "#16A34A")
        )
        lockNowBtn.visibility = if (running) android.view.View.VISIBLE else android.view.View.GONE

        val hasOverlay = Settings.canDrawOverlays(this)
        overlayPermBtn.text = if (hasOverlay) "✓ Quyền hiển thị trên app khác: Đã cấp" else "Cấp quyền hiển thị trên app khác"
        overlayPermBtn.isEnabled = !hasOverlay

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val ignoringBattery = pm.isIgnoringBatteryOptimizations(packageName)
        batteryPermBtn.text = if (ignoringBattery) "✓ Không hạn chế pin: Đã bật" else "Tắt giới hạn pin cho app (Khuyên dùng)"
        batteryPermBtn.isEnabled = !ignoringBattery
    }

    private fun notifyServiceReload() {
        if (ScreenAfkService.isServiceRunning) {
            startService(Intent(this, ScreenAfkService::class.java).apply {
                action = ScreenAfkService.ACTION_RELOAD_SETTINGS
            })
        }
    }

    private fun requestNotifIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryOptimizationSettings() {
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
            )
        }.onFailure {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#1E293B"))
                setStroke(dp(1), Color.parseColor("#334155"))
            }
        }
    }

    private fun sectionHeader(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
        }
    }

    private fun linearParams(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
