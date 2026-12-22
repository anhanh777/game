package com.j2me.multibox.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AutoStopTimeCalculatorTest {

    @Test
    fun test_compute_stop_at_from_minutes_adds_exact_duration() {
        val now = 1_700_000_000_000L
        assertEquals(now + 30 * 60_000L, AutoStopTimeCalculator.computeStopAtFromMinutes(now, 30))
        assertEquals(now + 120 * 60_000L, AutoStopTimeCalculator.computeStopAtFromMinutes(now, 120))
    }

    @Test
    fun test_compute_stop_at_from_clock_time_rolls_to_tomorrow_when_passed() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 22, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = cal.timeInMillis

        // 16:00 is later today
        val laterToday = AutoStopTimeCalculator.computeStopAtFromClockTime(nowMs, 16, 0)
        assertEquals(nowMs + 90 * 60_000L, laterToday)

        // 02:00 already passed today -> schedules for tomorrow 02:00
        val tomorrow = AutoStopTimeCalculator.computeStopAtFromClockTime(nowMs, 2, 0)
        assertTrue(tomorrow > nowMs)
        val expectedTomorrow = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expectedTomorrow, tomorrow)
    }

    @Test
    fun test_format_remaining_handles_hours_and_minutes() {
        val now = 1_000_000L
        assertEquals("30p", AutoStopTimeCalculator.formatRemaining(now, now + 30 * 60_000L))
        assertEquals("2h", AutoStopTimeCalculator.formatRemaining(now, now + 120 * 60_000L))
        assertEquals("1h 15p", AutoStopTimeCalculator.formatRemaining(now, now + 75 * 60_000L))
        assertEquals("< 1p", AutoStopTimeCalculator.formatRemaining(now, now))
    }

    @Test
    fun test_format_uptime_handles_minutes_and_hours() {
        val start = 1_000_000L
        assertEquals("< 1p", AutoStopTimeCalculator.formatUptime(start + 20_000L, start))
        assertEquals("25p", AutoStopTimeCalculator.formatUptime(start + 25 * 60_000L, start))
        assertEquals("2h 10p", AutoStopTimeCalculator.formatUptime(start + 130 * 60_000L, start))
    }
}
