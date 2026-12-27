package com.linuxwff.jianmo.editor

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object WritingStats {
    private fun fmt(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun dateKey(timestamp: Long): String = fmt().format(Date(timestamp))

    fun todayWords(map: Map<String, Int>, timestamp: Long = System.currentTimeMillis()): Int =
        map[dateKey(timestamp)] ?: 0

    fun totalWords(map: Map<String, Int>): Int = map.values.sum()

    fun activeDays(map: Map<String, Int>): Int = map.values.count { it > 0 }

    fun yearOf(timestamp: Long): Int =
        Calendar.getInstance().apply { timeInMillis = timestamp }.get(Calendar.YEAR)

    fun yearWords(map: Map<String, Int>, timestamp: Long = System.currentTimeMillis()): Int {
        val prefix = "${yearOf(timestamp)}-"
        return map.filterKeys { it.startsWith(prefix) }.values.sum()
    }

    fun yearActiveDays(map: Map<String, Int>, timestamp: Long = System.currentTimeMillis()): Int {
        val prefix = "${yearOf(timestamp)}-"
        return map.filter { it.key.startsWith(prefix) && it.value > 0 }.size
    }

    fun recentDays(
        map: Map<String, Int>,
        timestamp: Long = System.currentTimeMillis(),
        days: Int = 7,
    ): List<Pair<String, Int>> {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val result = ArrayList<Pair<String, Int>>(days)
        val mutable = cal.clone() as Calendar
        mutable.add(Calendar.DAY_OF_YEAR, -(days - 1))
        repeat(days) {
            val key = fmt().format(mutable.time)
            result.add(key to (map[key] ?: 0))
            mutable.add(Calendar.DAY_OF_YEAR, 1)
        }
        return result
    }

    fun currentStreak(map: Map<String, Int>, timestamp: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        if ((map[fmt().format(cal.time)] ?: 0) <= 0) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            if ((map[fmt().format(cal.time)] ?: 0) <= 0) return 0
        }
        var streak = 0
        while ((map[fmt().format(cal.time)] ?: 0) > 0) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }
}
