package com.example.ui.util

import com.example.data.model.AudioTrack
import com.example.data.model.SmartPlaylistRule
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartRuleField

object SmartPlaylistEvaluator {

    fun matchingTracks(tracks: List<AudioTrack>, ruleSet: SmartPlaylistRuleSet): List<AudioTrack> {
        if (ruleSet.rules.isEmpty()) return tracks
        return tracks.filter { track ->
            if (ruleSet.matchAll) {
                ruleSet.rules.all { matchesRule(track, it) }
            } else {
                ruleSet.rules.any { matchesRule(track, it) }
            }
        }
    }

    fun matchesRule(track: AudioTrack, rule: SmartPlaylistRule): Boolean {
        val v = rule.value.trim()
        return when (rule.field) {
            SmartRuleField.RATING_AT_LEAST -> {
                val minStars = v.toIntOrNull()?.coerceIn(1, 5) ?: 1
                track.rating >= minStars
            }
            SmartRuleField.LOSSLESS_ONLY -> {
                val expectLossless = v.lowercase() != "false"
                track.isLossless == expectLossless
            }
            SmartRuleField.GENRE_CONTAINS -> {
                if (v.isBlank()) true else track.genre.contains(v, ignoreCase = true)
            }
            SmartRuleField.MOOD_CONTAINS -> {
                if (v.isBlank()) true else track.moodTags.any { it.contains(v, ignoreCase = true) }
            }
            SmartRuleField.ARTIST_CONTAINS -> {
                if (v.isBlank()) true else track.artist.contains(v, ignoreCase = true)
            }
            SmartRuleField.YEAR_AT_LEAST -> {
                val minYear = v.toIntOrNull()?.coerceIn(1900, 2100) ?: 2000
                track.year >= minYear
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
