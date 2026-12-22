package com.j2me.multibox.service

import java.util.Calendar

/**
 * Pure time calculation and formatting helpers for Auto-Stop schedules.
 */
object AutoStopTimeCalculator {

    fun computeStopAtFromMinutes(nowMs: Long, durationMinutes: Int): Long {
        require(durationMinutes > 0) { "durationMinutes must be positive" }
        return nowMs + durationMinutes * 60_000L
    }

    /**
     * Computes the next epoch timestamp matching [hour]:[minute] in the local timezone.
     * If that clock time is already <= [nowMs] today, schedules for tomorrow.
     */
    fun computeStopAtFromClockTime(nowMs: Long, hour: Int, minute: Int): Long {
        require(hour in 0..23) { "hour must be 0..23" }
        require(minute in 0..59) { "minute must be 0..59" }

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMs) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun formatClockTime(timestampMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        return String.format("%02d:%02d", h, m)
    }

    fun formatRemaining(nowMs: Long, stopAtMs: Long): String {
        val diffMs = (stopAtMs - nowMs).coerceAtLeast(0L)
        val totalMinutes = ((diffMs + 59_999L) / 60_000L).toInt()
        if (totalMinutes <= 0) return "< 1p"
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}p"
            hours > 0 -> "${hours}h"
            else -> "${mins}p"
        }
    }

    fun formatUptime(nowMs: Long, startedAtMs: Long): String {
        if (startedAtMs <= 0L || nowMs <= startedAtMs) return "< 1p"
        val totalMinutes = ((nowMs - startedAtMs) / 60_000L).toInt()
        if (totalMinutes <= 0) return "< 1p"
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}p"
            hours > 0 -> "${hours}h"
            else -> "${mins}p"
        }
    }
}
