package com.j2me.multibox.ui.dashboard

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.j2me.multibox.ui.MainActivity

/**
 * Pins a lightweight Android Home Screen shortcut for a specific Box.
 * Zero background overhead: launcher stores the Intent and directly launches the Box on tap.
 */
object BoxShortcutHelper {

    fun pinBoxShortcut(context: Context, boxId: String, boxName: String): Result<Unit> {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return Result.failure(
                IllegalStateException("Màn hình chính trên máy này chưa hỗ trợ hoặc chưa cấp quyền tạo lối tắt.")
            )
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_LAUNCH_BOX_SHORTCUT
            putExtra(MainActivity.EXTRA_SHORTCUT_BOX_ID, boxId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val badgeIcon = IconCompat.createWithBitmap(renderBoxBadgeBitmap(boxName))
        val shortLabel = boxName.trim().ifBlank { "Box" }.take(24)

        val shortcutInfo = ShortcutInfoCompat.Builder(context, "box_shortcut_$boxId")
            .setShortLabel(shortLabel)
            .setLongLabel("Mở nhanh $shortLabel")
            .setIcon(badgeIcon)
            .setIntent(launchIntent)
            .build()

        val requested = ShortcutManagerCompat.requestPinShortcut(context, shortcutInfo, null)
        return if (requested) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Không thể gửi yêu cầu tạo lối tắt ra màn hình chính."))
        }
    }

    private fun renderBoxBadgeBitmap(boxName: String): Bitmap {
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(23, 26, 35)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(99, 102, 241)
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        val rect = RectF(10f, 10f, size - 10f, size - 10f)
        canvas.drawRoundRect(rect, 40f, 40f, bgPaint)
        canvas.drawRoundRect(rect, 40f, 40f, borderPaint)

        // Small emerald online accent dot at top-right
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(52, 211, 153)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(size - 38f, 38f, 12f, dotPaint)

        // Box initials in center
        val initials = boxName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "BX" }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(243, 244, 246)
            textSize = if (initials.length == 1) 76f else 64f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val baseline = (size / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(initials, size / 2f, baseline, textPaint)

        return bmp
    }
}
