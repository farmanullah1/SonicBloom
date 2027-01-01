package com.example.data.model

import kotlin.math.abs

/**
 * Allowed Mid/Side high-pass cutoff frequencies for the sub-bass mono maker.
 * `0` means disabled (unity bypass).
 */
val SUB_BASS_MONO_OPTIONS_HZ: List<Int> = listOf(0, 60, 90, 120)

fun sanitizeSubBassMonoCutoffHz(cutoffHz: Int): Int =
    if (cutoffHz in SUB_BASS_MONO_OPTIONS_HZ) cutoffHz else 0

/**
 * One-tap spatial soundstage presets combining stereo width, headphone crossfeed,
 * and room ambience without modifying custom EQ bands.
 */
enum class SpatialSoundstagePreset(
    val displayName: String,
    val subtitle: String,
    val stereoWidth: Float,
    val crossfeedEnabled: Boolean,
    val crossfeedStrength: Float,
    val roomAmbience: Float
) {
    OFF(
        displayName = "Off",
        subtitle = "Pure dry stereo image",
        stereoWidth = 1.0f,
        crossfeedEnabled = false,
        crossfeedStrength = 0.0f,
        roomAmbience = 0.0f
    ),
    INTIMATE(
        displayName = "Intimate",
        subtitle = "Warm centered near-field",
        stereoWidth = 0.85f,
        crossfeedEnabled = true,
        crossfeedStrength = 0.25f,
        roomAmbience = 0.14f
    ),
    STUDIO(
        displayName = "Studio",
        subtitle = "Balanced monitor staging",
        stereoWidth = 1.15f,
        crossfeedEnabled = true,
        crossfeedStrength = 0.38f,
        roomAmbience = 0.22f
    ),
    CONCERT_HALL(
        displayName = "Concert Hall",
        subtitle = "Wide airy acoustic space",
        stereoWidth = 1.45f,
        crossfeedEnabled = true,
        crossfeedStrength = 0.50f,
        roomAmbience = 0.58f
    ),
    CUSTOM(
        displayName = "Custom",
        subtitle = "Manually tuned soundstage",
        stereoWidth = 1.0f,
        crossfeedEnabled = false,
        crossfeedStrength = 0.35f,
        roomAmbience = 0.0f
    );

    companion object {
        val selectablePresets: List<SpatialSoundstagePreset> =
            listOf(OFF, INTIMATE, STUDIO, CONCERT_HALL)

        fun fromStored(raw: String?): SpatialSoundstagePreset =
            if (raw.isNullOrBlank()) OFF
            else entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OFF

        fun resolveFromParams(
            stereoWidth: Float,
            crossfeedEnabled: Boolean,
            crossfeedStrength: Float,
            roomAmbience: Float,
            tolerance: Float = 0.03f
        ): SpatialSoundstagePreset {
            return selectablePresets.firstOrNull { preset ->
                val crossfeedMatch = if (!preset.crossfeedEnabled) {
                    !crossfeedEnabled
                } else {
                    crossfeedEnabled && abs(crossfeedStrength - preset.crossfeedStrength) <= tolerance
                }
                abs(stereoWidth - preset.stereoWidth) <= tolerance &&
                    crossfeedMatch &&
                    abs(roomAmbience - preset.roomAmbience) <= tolerance
            } ?: CUSTOM
        }
    }
}

/**
 * Read-only summary returned when inspecting a backup JSON before restoring.
 */
data class BackupPreviewSummary(
    val schemaVersion: Int,
    val exportedAtMs: Long,
    val favoriteCount: Int,
    val playlistCount: Int,
    val bookmarkCount: Int,
    val overrideCount: Int,
    val lyricsCount: Int,
    val annotationCount: Int,
    val smartPlaylistCount: Int,
    val themePresetCount: Int,
    val audioMemoryCount: Int,
    val genreBindingCount: Int,
    val historyTimestampCount: Int,
    val albumTagCount: Int,
    val hasPhase23DspSettings: Boolean,
    val hasPhase24DspSettings: Boolean = false,
    val hasRadioSettings: Boolean = false,
    val hasPhase25Customizations: Boolean = false,
    val hasPhase26Customizations: Boolean = false
) {
    val totalItemCount: Int
        get() = favoriteCount + playlistCount + bookmarkCount + overrideCount +
            lyricsCount + annotationCount + smartPlaylistCount + themePresetCount +
            audioMemoryCount + genreBindingCount + albumTagCount
}

/**
 * UI state for the two-step backup restore preview dialog.
 */
sealed interface BackupPreviewState {
    data object Idle : BackupPreviewState
    data object Inspecting : BackupPreviewState
    data class Ready(
        val uriString: String,
        val summary: BackupPreviewSummary
    ) : BackupPreviewState
    data class Error(val message: String) : BackupPreviewState
}
