package com.j2me.multibox.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Schedules and persists per-Box and global ("ALL") auto-stop alarms via AlarmManager.
 */
class AutoStopScheduler(private val context: Context) {

    companion object {
        const val TARGET_ALL = "__ALL_BOXES__"
        const val ACTION_AUTO_STOP_TRIGGER = "com.j2me.multibox.ACTION_AUTO_STOP_TRIGGER"
        const val ACTION_TIMERS_CHANGED = "com.j2me.multibox.ACTION_TIMERS_CHANGED"
        const val EXTRA_TARGET_ID = "extra_target_id"

        private const val PREFS_NAME = "multibox_auto_stop_prefs"
        private const val KEY_PREFIX = "stop_at_"
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleStop(targetId: String, stopAtMs: Long) {
        prefs.edit().putLong(KEY_PREFIX + targetId, stopAtMs).apply()

        val pi = buildPendingIntent(targetId)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, stopAtMs, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, stopAtMs, pi)
        }

        notifyTimersChanged()
    }

    fun cancelStop(targetId: String) {
        prefs.edit().remove(KEY_PREFIX + targetId).apply()
        alarmManager.cancel(buildPendingIntent(targetId))
        notifyTimersChanged()
    }

    fun clearAllSchedules() {
        val keys = prefs.all.keys.filter { it.startsWith(KEY_PREFIX) }
        val editor = prefs.edit()
        keys.forEach { key ->
            val targetId = key.removePrefix(KEY_PREFIX)
            alarmManager.cancel(buildPendingIntent(targetId))
            editor.remove(key)
        }
        editor.apply()
        notifyTimersChanged()
    }

    /**
     * Returns all active (non-expired) schedules as targetId -> stopAtMs.
     * Prunes stale expired entries automatically.
     */
    fun getActiveSchedules(nowMs: Long = System.currentTimeMillis()): Map<String, Long> {
        val result = LinkedHashMap<String, Long>()
        val expiredKeys = mutableListOf<String>()
        for ((key, value) in prefs.all) {
            if (!key.startsWith(KEY_PREFIX) || value !is Long) continue
            if (value > nowMs) {
                result[key.removePrefix(KEY_PREFIX)] = value
            } else {
                expiredKeys.add(key)
            }
        }
        if (expiredKeys.isNotEmpty()) {
            val editor = prefs.edit()
            expiredKeys.forEach { editor.remove(it) }
            editor.apply()
        }
        return result
    }

    private fun buildPendingIntent(targetId: String): PendingIntent {
        val intent = Intent(context, AutoStopReceiver::class.java).apply {
            action = ACTION_AUTO_STOP_TRIGGER
            putExtra(EXTRA_TARGET_ID, targetId)
        }
        val requestCode = 40_000 + (targetId.hashCode() and 0x7FFF)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notifyTimersChanged() {
        val intent = Intent(ACTION_TIMERS_CHANGED).apply {
            setPackage(context.packageName)
        }
        context.sendBroadcast(intent)
    }
}
