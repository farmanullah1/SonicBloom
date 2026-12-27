package com.example.ui.util

import com.example.data.local.DailyListeningStatEntity
import com.example.data.model.ListeningHeatmapDay
import com.example.data.model.WeeklyListeningBar
import java.util.Calendar
import java.util.TimeZone

data class StreakAndCalendarSummary(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val heatmapDays: List<ListeningHeatmapDay>,
    val weeklyBars: List<WeeklyListeningBar>
)

object ListeningAnalytics {

    private const val MILLIS_PER_DAY = 86_400_000L

    private fun floorDiv(a: Long, b: Long): Long {
        var r = a / b
        if ((a xor b) < 0 && r * b != a) {
            r--
        }
        return r
    }

    fun currentEpochDay(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val localOffsetMs = timeZone.getOffset(nowMs).toLong()
        return floorDiv(nowMs + localOffsetMs, MILLIS_PER_DAY)
    }

    private fun narrowDayLabelForEpochDay(epochDay: Long): String {
        val utcNoonMs = epochDay * MILLIS_PER_DAY + (MILLIS_PER_DAY / 2L)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcNoonMs
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "S"
            Calendar.MONDAY -> "M"
            Calendar.TUESDAY -> "T"
            Calendar.WEDNESDAY -> "W"
            Calendar.THURSDAY -> "T"
            Calendar.FRIDAY -> "F"
            Calendar.SATURDAY -> "S"
            else -> ""
        }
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
            val label = narrowDayLabelForEpochDay(day)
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

    /** Computes offline mood, lossless codec ratio, and loudness distribution breakdowns. */
    fun computeLibraryBreakdown(
        tracks: List<com.example.data.model.AudioTrack>,
        annotations: Map<String, com.example.data.model.TrackAnnotation>
    ): LibraryInsightsBreakdown {
        if (tracks.isEmpty()) return LibraryInsightsBreakdown()

        val moodCounts = mutableMapOf<String, Int>()
        var losslessCount = 0
        var loudCount = 0
        var balancedCount = 0
        var dynamicCount = 0
        var unscannedCount = 0
        var totalDurationMs = 0L

        tracks.forEach { track ->
            totalDurationMs += track.durationMs.coerceAtLeast(0L)
            if (track.isLossless) losslessCount++

            val ann = annotations[track.id]
            ann?.moodTags?.forEach { rawTag ->
                val clean = rawTag.trim()
                if (clean.isNotEmpty()) {
                    moodCounts[clean] = (moodCounts[clean] ?: 0) + 1
                }
            }

            val gain = track.replayGainDb
            when {
                gain == null -> unscannedCount++
                gain <= -4.0f -> loudCount++
                gain >= 1.5f -> dynamicCount++
                else -> balancedCount++
            }
        }

        val topMoods = moodCounts.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { MoodBreakdownEntry(mood = it.key, count = it.value) }

        val scannedTotal = loudCount + balancedCount + dynamicCount
        val loudnessBuckets = if (scannedTotal > 0) {
            listOf(
                LoudnessBucket("Loud Masters (≤-4 dB)", loudCount, loudCount.toFloat() / scannedTotal),
                LoudnessBucket("Balanced (-4..+1.5 dB)", balancedCount, balancedCount.toFloat() / scannedTotal),
                LoudnessBucket("Dynamic (≥+1.5 dB)", dynamicCount, dynamicCount.toFloat() / scannedTotal)
            )
        } else {
            emptyList()
        }

        return LibraryInsightsBreakdown(
            topMoods = topMoods,
            losslessTrackCount = losslessCount,
            losslessPercent = ((losslessCount * 100f) / tracks.size).toInt().coerceIn(0, 100),
            loudnessBuckets = loudnessBuckets,
            unscannedLoudnessCount = unscannedCount,
            totalLibraryDurationMs = totalDurationMs
        )
    }
}

data class MoodBreakdownEntry(
    val mood: String,
    val count: Int
)

data class LoudnessBucket(
    val label: String,
    val count: Int,
    val fraction: Float
)

data class LibraryInsightsBreakdown(
    val topMoods: List<MoodBreakdownEntry> = emptyList(),
    val losslessTrackCount: Int = 0,
    val losslessPercent: Int = 0,
    val loudnessBuckets: List<LoudnessBucket> = emptyList(),
    val unscannedLoudnessCount: Int = 0,
    val totalLibraryDurationMs: Long = 0L
)

