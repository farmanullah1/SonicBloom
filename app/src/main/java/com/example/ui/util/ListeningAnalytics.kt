package com.example.ui.util

import com.example.data.local.DailyListeningStatEntity
import com.example.data.model.ListeningHeatmapDay
import com.example.data.model.WeeklyListeningBar
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class StreakAndCalendarSummary(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val heatmapDays: List<ListeningHeatmapDay>,
    val weeklyBars: List<WeeklyListeningBar>
)

object ListeningAnalytics {

    fun currentEpochDay(nowMs: Long = System.currentTimeMillis()): Long {
        return Instant.ofEpochMilli(nowMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toEpochDay()
    }

    fun compute(
        stats: List<DailyListeningStatEntity>,
        todayEpochDay: Long = currentEpochDay()
    ): StreakAndCalendarSummary {
        val byDay = stats.associateBy { it.epochDay }

        // 12 weeks = 84 days ending today
        val startHeatmapDay = todayEpochDay - 83L
        val heatmap = (startHeatmapDay..todayEpochDay).map { day ->
            val stat = byDay[day]
            ListeningHeatmapDay(
                epochDay = day,
                playCount = stat?.playCount ?: 0,
                listeningMs = stat?.listeningMs ?: 0L
            )
        }

        // 7-day weekly bar chart ending today
        val weekly = ((todayEpochDay - 6L)..todayEpochDay).map { day ->
            val stat = byDay[day]
            val localDate = LocalDate.ofEpochDay(day)
            val label = localDate.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.US)
            val minutes = ((stat?.listeningMs ?: 0L) / 60_000L).toInt().coerceAtLeast(
                if ((stat?.playCount ?: 0) > 0) 1 else 0
            )
            WeeklyListeningBar(
                dayLabel = label,
                epochDay = day,
                minutes = minutes
            )
        }

        val activeDays = stats
            .filter { it.playCount > 0 || it.listeningMs > 0L }
            .map { it.epochDay }
            .toSortedSet()

        var longestStreak = 0
        var run = 0
        var prevDay: Long? = null
        for (day in activeDays) {
            run = if (prevDay != null && day == prevDay + 1L) run + 1 else 1
            if (run > longestStreak) longestStreak = run
            prevDay = day
        }

        var currentStreak = 0
        var cursor = when {
            activeDays.contains(todayEpochDay) -> todayEpochDay
            activeDays.contains(todayEpochDay - 1L) -> todayEpochDay - 1L
            else -> Long.MIN_VALUE
        }
        while (cursor != Long.MIN_VALUE && activeDays.contains(cursor)) {
            currentStreak++
            cursor--
        }

        return StreakAndCalendarSummary(
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            heatmapDays = heatmap,
            weeklyBars = weekly
        )
    }
}
