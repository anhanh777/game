package com.j2me.multibox.ui.box

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.j2me.multibox.service.BoxRunnerService
import com.j2me.multibox.storage.BoxStorageManager
import com.j2me.multibox.ui.MainActivity
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.config.ProfileModel
import ru.playsoftware.j2meloader.config.ProfilesManager
import ru.playsoftware.j2meloader.util.Constants
import java.io.File
import java.io.FileOutputStream
import javax.microedition.shell.AppClassLoader
import javax.microedition.shell.MicroActivity

/**
 * Full-screen interactive J2ME Box Activity extending J2ME-Loader's MicroActivity.
 * Runs inside :box_N process with isolated RMS dataDir, keeps MIDlet running in background
 * when minimized or screen-off (pauseDisabled = true, keepAliveOnDestroy = true),
 * and provides floating Settings (Screen Size / Keypad) + Minimize buttons.
 */
abstract class BoxActivity : MicroActivity() {

    companion object {
        fun activityClassForSlot(slot: Int): Class<out BoxActivity> = when (slot) {
            1 -> BoxActivity1::class.java
            2 -> BoxActivity2::class.java
            3 -> BoxActivity3::class.java
            4 -> BoxActivity4::class.java
            5 -> BoxActivity5::class.java
            6 -> BoxActivity6::class.java
            7 -> BoxActivity7::class.java
            8 -> BoxActivity8::class.java
            else -> throw IllegalArgumentException("Invalid slot: $slot")
        }
    }

    private var boxId: String = "unknown"
    private var keepScreenOnEnabled: Boolean = false
    private var toolsExpanded: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        boxId = intent.getStringExtra(BoxRunnerService.EXTRA_BOX_ID)
            ?: BoxRunnerService.currentBoxId
            ?: "unknown"

        val storage = BoxStorageManager(filesDir)
        val rmsDir = storage.getRmsDir(boxId)
        AppClassLoader.setCustomDataDir(rmsDir.absolutePath)

        val convertedDir = File(storage.getBoxPaths(boxId).boxRoot, "converted/$boxId")
        val jarPath = intent.getStringExtra(BoxRunnerService.EXTRA_JAR_PATH)
        if (intent.data == null) {
            if ((!File(convertedDir, "converted.dex").exists() || !File(storage.getBoxPaths(boxId).boxRoot, "configs/$boxId/config.json").exists()) && !jarPath.isNullOrBlank()) {
                val adapter = BoxRunnerService.currentEngine ?: com.j2me.multibox.emulator.J2meEngineAdapter(
                    boxId = boxId,
                    jarPath = jarPath,
                    rmsDir = rmsDir,
                    config = storage.loadConfig(boxId)
                )
                adapter.prepareBoxEnvironment(this, convertedDir)
            }
            intent.data = Uri.parse(convertedDir.absolutePath)
            intent.putExtra(Constants.KEY_MIDLET_NAME, intent.getStringExtra(BoxRunnerService.EXTRA_BOX_NAME) ?: boxId)
        }

        super.onCreate(savedInstanceState)

        // Keep MIDlet & network loop alive when minimized or screen turns off
        pauseDisabled = true
        keepAliveOnDestroy = true

        attachOverlayControls()
    }

    override fun onResume() {
        super.onResume()
        BoxRunnerService.activeService?.updateForegroundState(true)
    }

    override fun onPause() {
        BoxRunnerService.activeService?.updateForegroundState(false)
        super.onPause()
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK &&
            (event.flags and (KeyEvent.FLAG_LONG_PRESS or KeyEvent.FLAG_CANCELED)) == 0
        ) {
            minimizeToDashboard()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        minimizeToDashboard()
    }

    private fun makePillDrawable(
        bgColor: Int,
        radiusDp: Float = 9f,
        strokeColor: Int? = null
    ): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(bgColor)
            if (strokeColor != null) {
                setStroke((1 * density).toInt().coerceAtLeast(1), strokeColor)
            }
        }
    }

    private fun makeCompactButton(
        label: String,
        bgColor: Int,
        strokeColor: Int? = null,
        onClick: () -> Unit
    ): Button {
        val density = resources.displayMetrics.density
        return Button(this).apply {
            text = label
            textSize = 11f
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = (30 * density).toInt()
            setTextColor(Color.rgb(243, 244, 246))
            background = makePillDrawable(bgColor, radiusDp = 8f, strokeColor = strokeColor)
            setPadding((10 * density).toInt(), (4 * density).toInt(), (10 * density).toInt(), (4 * density).toInt())
            setOnClickListener { onClick() }
        }
    }

    private fun attachOverlayControls() {
        val root = window.decorView.findViewById<ViewGroup>(android.R.id.content) ?: return
        val density = resources.displayMetrics.density
        val glassBorder = Color.argb(170, 58, 66, 86)
        val mutedSlate = Color.rgb(35, 40, 54)
        val softIndigo = Color.rgb(99, 102, 241)
        val softEmerald = Color.rgb(16, 185, 129)
        val softAmber = Color.rgb(217, 119, 6)

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makePillDrawable(
                bgColor = Color.argb(215, 23, 26, 35),
                radiusDp = 14f,
                strokeColor = glassBorder
            )
            elevation = 6 * density
            setPadding((6 * density).toInt(), (5 * density).toInt(), (6 * density).toInt(), (5 * density).toInt())
        }

        val btnMargin = {
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = (6 * density).toInt() }
        }

        // Subtle drag handle so user can move the floating pill away from game HUD
        val dragHandle = TextView(this).apply {
            text = "⋮⋮"
            textSize = 13f
            setTextColor(Color.rgb(156, 163, 175))
            gravity = Gravity.CENTER
            setPadding((4 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
            var downRawX = 0f
            var downRawY = 0f
            var startTransX = 0f
            var startTransY = 0f
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startTransX = bar.translationX
                        startTransY = bar.translationY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downRawX
                        val dy = event.rawY - downRawY
                        val maxLeft = -(root.width - bar.width - (20 * density)).coerceAtLeast(0f)
                        val maxDown = (root.height - bar.height - (28 * density)).coerceAtLeast(0f)
                        bar.translationX = (startTransX + dx).coerceIn(maxLeft, 0f)
                        bar.translationY = (startTransY + dy).coerceIn(0f, maxDown)
                        true
                    }
                    else -> false
                }
            }
        }

        val extraToolsGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = if (toolsExpanded) View.VISIBLE else View.GONE
        }

        val storage = BoxStorageManager(filesDir)
        val isKeypadOn = storage.loadConfig(boxId).showVirtualKeypad

        val keypadBtn = makeCompactButton(
            label = if (isKeypadOn) "Phím: Bật" else "Phím: Tắt",
            bgColor = if (isKeypadOn) softIndigo else mutedSlate,
            strokeColor = glassBorder
        ) {
            toggleVirtualKeypadQuick()
        }

        lateinit var keepAwakeBtn: Button
        keepAwakeBtn = makeCompactButton(
            label = "Sáng: Tắt",
            bgColor = mutedSlate,
            strokeColor = glassBorder
        ) {
            keepScreenOnEnabled = !keepScreenOnEnabled
            if (keepScreenOnEnabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                keepAwakeBtn.text = "Sáng: Bật"
                keepAwakeBtn.background = makePillDrawable(softAmber, radiusDp = 8f)
                Toast.makeText(this, "Đã bật giữ sáng màn hình", Toast.LENGTH_SHORT).show()
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                keepAwakeBtn.text = "Sáng: Tắt"
                keepAwakeBtn.background = makePillDrawable(mutedSlate, radiusDp = 8f, strokeColor = glassBorder)
                Toast.makeText(this, "Đã tắt giữ sáng màn hình", Toast.LENGTH_SHORT).show()
            }
        }

        val settingsBtn = makeCompactButton(
            label = "Màn hình",
            bgColor = mutedSlate,
            strokeColor = glassBorder
        ) {
            showScreenSettingsDialog()
        }

        extraToolsGroup.addView(keypadBtn, btnMargin())
        extraToolsGroup.addView(keepAwakeBtn, btnMargin())
        extraToolsGroup.addView(settingsBtn, btnMargin())

        lateinit var expandBtn: Button
        expandBtn = makeCompactButton(
            label = "⚙",
            bgColor = mutedSlate,
            strokeColor = glassBorder
        ) {
            toolsExpanded = !toolsExpanded
            extraToolsGroup.visibility = if (toolsExpanded) View.VISIBLE else View.GONE
            expandBtn.text = if (toolsExpanded) "✕" else "⚙"
        }

        val minimizeBtn = makeCompactButton(
            label = "Thu nhỏ",
            bgColor = softEmerald
        ) {
            minimizeToDashboard()
        }

        bar.addView(dragHandle)
        bar.addView(extraToolsGroup)
        bar.addView(expandBtn, btnMargin())
        bar.addView(minimizeBtn)

        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END
        ).apply {
            topMargin = (14 * density).toInt()
            rightMargin = (10 * density).toInt()
        }
        root.addView(bar, params)
    }

    private fun toggleVirtualKeypadQuick() {
        val storage = BoxStorageManager(filesDir)
        val boxConfig = storage.loadConfig(boxId)
        val newShowKeypad = !boxConfig.showVirtualKeypad
        val updatedBoxConfig = boxConfig.copy(showVirtualKeypad = newShowKeypad)
        storage.saveConfig(boxId, updatedBoxConfig)

        val configDir = File(storage.getBoxPaths(boxId).boxRoot, "configs/$boxId")
        val currentProfile = ProfilesManager.loadConfig(configDir) ?: ProfileModel(configDir)
        currentProfile.dir = configDir
        currentProfile.showKeyboard = newShowKeypad
        ProfilesManager.saveConfig(currentProfile)

        BoxRunnerService.currentEngine?.updateConfig(updatedBoxConfig)
        recreate()
    }

    private fun showScreenSettingsDialog() {
        val storage = BoxStorageManager(filesDir)
        val boxConfig = storage.loadConfig(boxId)
        val configDir = File(storage.getBoxPaths(boxId).boxRoot, "configs/$boxId")
        val currentProfile = ProfilesManager.loadConfig(configDir) ?: ProfileModel(configDir)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 12)
        }

        val widthInput = EditText(this).apply {
            hint = "Chiều rộng (vd: 320)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(currentProfile.screenWidth.toString())
        }
        val heightInput = EditText(this).apply {
            hint = "Chiều cao (vd: 240)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(currentProfile.screenHeight.toString())
        }

        val portraitRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 4, 0, 8)
        }
        val portraitPresets = listOf("240x320" to (240 to 320), "320x480" to (320 to 480), "360x640" to (360 to 640))
        portraitPresets.forEach { (label, size) ->
            val btn = Button(this).apply {
                text = label
                textSize = 11f
                setOnClickListener {
                    widthInput.setText(size.first.toString())
                    heightInput.setText(size.second.toString())
                }
            }
            portraitRow.addView(btn)
        }

        val landscapeRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 4, 0, 4)
        }
        val landscapeRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 12)
        }
        val landscapePresets1 = listOf("320x240" to (320 to 240), "400x240" to (400 to 240))
        val landscapePresets2 = listOf("480x320" to (480 to 320), "640x360" to (640 to 360))
        landscapePresets1.forEach { (label, size) ->
            val btn = Button(this).apply {
                text = label
                textSize = 11f
                setOnClickListener {
                    widthInput.setText(size.first.toString())
                    heightInput.setText(size.second.toString())
                }
            }
            landscapeRow1.addView(btn)
        }
        landscapePresets2.forEach { (label, size) ->
            val btn = Button(this).apply {
                text = label
                textSize = 11f
                setOnClickListener {
                    widthInput.setText(size.first.toString())
                    heightInput.setText(size.second.toString())
                }
            }
            landscapeRow2.addView(btn)
        }

        val scaleFitCheck = CheckBox(this).apply {
            text = "Phóng to vừa khung hiển thị"
            isChecked = currentProfile.screenScaleToFit
        }
        val aspectCheck = CheckBox(this).apply {
            text = "Giữ tỷ lệ khung hình"
            isChecked = currentProfile.screenKeepAspectRatio
        }
        val keypadCheck = CheckBox(this).apply {
            text = "Hiện bàn phím ảo"
            isChecked = currentProfile.showKeyboard
        }
        val lockPortraitCheck = CheckBox(this).apply {
            text = "Giữ máy đứng (chỉ ngang khung game)"
            isChecked = currentProfile.orientation != 3
        }
        val smoothModeCheck = CheckBox(this).apply {
            text = "Chế độ 2D siêu mượt (giảm lag cảm ứng)"
            isChecked = currentProfile.graphicsMode == 3
        }

        container.addView(TextView(this).apply { text = "Khung dọc:" })
        container.addView(portraitRow)
        container.addView(TextView(this).apply { text = "Khung ngang (vẫn giữ máy đứng):" })
        container.addView(landscapeRow1)
        container.addView(landscapeRow2)
        container.addView(TextView(this).apply { text = "Chiều rộng (px):" })
        container.addView(widthInput)
        container.addView(TextView(this).apply { text = "Chiều cao (px):" })
        container.addView(heightInput)
        container.addView(scaleFitCheck)
        container.addView(aspectCheck)
        container.addView(keypadCheck)
        container.addView(lockPortraitCheck)
        container.addView(smoothModeCheck)

        val scrollView = ScrollView(this).apply { addView(container) }

        AlertDialog.Builder(this)
            .setTitle("Cài đặt màn hình Box")
            .setView(scrollView)
            .setPositiveButton("Áp dụng") { _, _ ->
                val w = widthInput.text.toString().toIntOrNull()?.coerceIn(128, 1440) ?: 240
                val h = heightInput.text.toString().toIntOrNull()?.coerceIn(160, 2560) ?: 320

                val updatedBoxConfig = boxConfig.copy(
                    screenWidth = w,
                    screenHeight = h,
                    showVirtualKeypad = keypadCheck.isChecked
                )
                storage.saveConfig(boxId, updatedBoxConfig)

                currentProfile.dir = configDir
                currentProfile.screenWidth = w
                currentProfile.screenHeight = h
                currentProfile.screenScaleToFit = scaleFitCheck.isChecked
                currentProfile.screenKeepAspectRatio = aspectCheck.isChecked
                currentProfile.showKeyboard = keypadCheck.isChecked
                currentProfile.orientation = if (lockPortraitCheck.isChecked) 2 else 0
                currentProfile.screenGravity = if (w > h) 2 else 1 // Center in top display area when landscape frame
                currentProfile.graphicsMode = if (smoothModeCheck.isChecked) 3 else 1
                currentProfile.parallelRedrawScreen = smoothModeCheck.isChecked
                currentProfile.immediateMode = true
                currentProfile.fpsLimit = 0
                currentProfile.vkFeedback = true
                currentProfile.disablePause = true
                ProfilesManager.saveConfig(currentProfile)

                BoxRunnerService.currentEngine?.updateConfig(updatedBoxConfig)
                // Recreate activity to apply new Canvas resolution immediately
                recreate()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun minimizeToDashboard() {
        BoxRunnerService.currentEngine?.let { engine ->
            val snapshot = engine.captureSnapshot()
            if (snapshot != null) {
                val snapshotFile = BoxStorageManager(filesDir).getBoxPaths(boxId).snapshotFile
                runCatching {
                    FileOutputStream(snapshotFile).use { fos ->
                        snapshot.compress(Bitmap.CompressFormat.PNG, 85, fos)
                    }
                }
            }
            engine.detachSurface()
        }

        BoxRunnerService.activeService?.updateForegroundState(false)

        // Push this :box_N task to back, then bring MainActivity Dashboard to front
        moveTaskToBack(true)
        val dashboardIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        startActivity(dashboardIntent)
    }
}

class BoxActivity1 : BoxActivity()
class BoxActivity2 : BoxActivity()
class BoxActivity3 : BoxActivity()
class BoxActivity4 : BoxActivity()
class BoxActivity5 : BoxActivity()
class BoxActivity6 : BoxActivity()
class BoxActivity7 : BoxActivity()
class BoxActivity8 : BoxActivity()
