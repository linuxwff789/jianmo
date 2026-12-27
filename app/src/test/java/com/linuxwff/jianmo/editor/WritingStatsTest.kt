package com.linuxwff.jianmo.editor

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class WritingStatsTest {
    @Test fun totalsAndActiveDays() {
        val map = mapOf("2026-12-26" to 100, "2026-12-27" to 50, "2025-01-01" to 20, "2026-12-25" to 0)
        assertEquals(170, WritingStats.totalWords(map))
        assertEquals(3, WritingStats.activeDays(map))
        assertEquals(2026, WritingStats.yearOf(1798334388000L))
        val now = 1798334388000L
        val y = WritingStats.yearOf(now)
        val yearMap = mapOf("$y-01-01" to 10, "$y-12-27" to 5, "1999-01-01" to 50)
        assertEquals(15, WritingStats.yearWords(yearMap, now))
        assertEquals(2, WritingStats.yearActiveDays(yearMap, now))
    }

    @Test fun recentDaysHasSevenEntriesAndToday() {
        val now = 1798334388000L
        val today = WritingStats.dateKey(now)
        val map = mapOf(today to 42)
        val recent = WritingStats.recentDays(map, now, 7)
        assertEquals(7, recent.size)
        assertEquals(today, recent.last().first)
        assertEquals(42, recent.last().second)
        assertEquals(42, WritingStats.todayWords(map, now))
        assertEquals(0, WritingStats.todayWords(emptyMap(), now))
    }

    @Test fun currentStreakCountsConsecutiveDays() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 27, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = base.timeInMillis
        fun key(daysAgo: Int): String {
            val c = base.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -daysAgo)
            return WritingStats.dateKey(c.timeInMillis)
        }
        val map = mapOf(key(0) to 10, key(1) to 5, key(2) to 3, key(4) to 9)
        assertEquals(3, WritingStats.currentStreak(map, now))
        assertEquals(2, WritingStats.currentStreak(map, now + 24L * 3600 * 1000))
        assertEquals(0, WritingStats.currentStreak(map, now + 2 * 24L * 3600 * 1000))
        assertEquals(0, WritingStats.currentStreak(emptyMap(), now))
    }
}
