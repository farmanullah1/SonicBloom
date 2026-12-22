package com.example.ui.util

import com.example.data.model.AudioTrack
import com.example.data.model.SmartPlaylistRule
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartRuleField
import com.example.data.model.TrackAnnotation

object SmartPlaylistEvaluator {

    fun matchingTracks(
        tracks: List<AudioTrack>,
        ruleSet: SmartPlaylistRuleSet,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
        annotations: Map<String, TrackAnnotation> = emptyMap()
    ): List<AudioTrack> {
        if (ruleSet.rules.isEmpty()) return tracks
        return tracks.filter { track ->
            val ann = annotations[track.id]
            if (ruleSet.matchAll) {
                ruleSet.rules.all { matchesRule(track, it, nowEpochSec, ann) }
            } else {
                ruleSet.rules.any { matchesRule(track, it, nowEpochSec, ann) }
            }
        }
    }

    fun matchesRule(
        track: AudioTrack,
        rule: SmartPlaylistRule,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
        annotation: TrackAnnotation? = null
    ): Boolean {
        val v = rule.value.trim()
        val effectiveRating = annotation?.rating ?: track.rating
        val effectiveMoods = annotation?.moodTags ?: track.moodTags
        return when (rule.field) {
            SmartRuleField.RATING_AT_LEAST -> {
                val minStars = v.toIntOrNull()?.coerceIn(1, 5) ?: 1
                effectiveRating >= minStars
            }
            SmartRuleField.LOSSLESS_ONLY -> {
                val expectLossless = v.lowercase() != "false"
                track.isLossless == expectLossless
            }
            SmartRuleField.GENRE_CONTAINS -> {
                if (v.isBlank()) true else track.genre.contains(v, ignoreCase = true)
            }
            SmartRuleField.MOOD_CONTAINS -> {
                if (v.isBlank()) true else effectiveMoods.any { it.contains(v, ignoreCase = true) }
            }
            SmartRuleField.ARTIST_CONTAINS -> {
                if (v.isBlank()) true else track.artist.contains(v, ignoreCase = true)
            }
            SmartRuleField.YEAR_AT_LEAST -> {
                val minYear = v.toIntOrNull()?.coerceIn(1900, 2100) ?: 2000
                track.year >= minYear
            }
            SmartRuleField.YEAR_RANGE -> {
                val bounds = Regex("""\d{4}""").findAll(v).mapNotNull { it.value.toIntOrNull() }.toList()
                when {
                    bounds.size >= 2 -> {
                        val low = minOf(bounds[0], bounds[1])
                        val high = maxOf(bounds[0], bounds[1])
                        track.year in low..high
                    }
                    bounds.size == 1 -> track.year == bounds[0]
                    else -> true
                }
            }
            SmartRuleField.ADDED_WITHIN_DAYS -> {
                val days = v.toLongOrNull()?.coerceIn(1L, 3650L) ?: 30L
                val cutoffSec = (nowEpochSec - days * 86_400L).coerceAtLeast(0L)
                track.dateAddedSec >= cutoffSec
            }
            SmartRuleField.BITRATE_AT_LEAST -> {
                val minBitrate = v.toIntOrNull()?.coerceAtLeast(32) ?: 320
                (track.bitrateKbps ?: 0) >= minBitrate
            }
            SmartRuleField.NEVER_PLAYED -> {
                val expectUnplayed = v.lowercase() != "false"
                (track.playCount == 0) == expectUnplayed
            }
            SmartRuleField.MIN_PLAYS -> {
                val minPlays = v.toIntOrNull()?.coerceAtLeast(0) ?: 1
                track.playCount >= minPlays
            }
            SmartRuleField.MAX_PLAYS -> {
                val maxPlays = v.toIntOrNull()?.coerceAtLeast(0) ?: 0
                track.playCount <= maxPlays
            }
            SmartRuleField.MIN_DURATION_MIN -> {
                val minMinutes = v.toIntOrNull()?.coerceAtLeast(1) ?: 10
                track.durationMs >= minMinutes * 60_000L
            }
        }
    }
}
