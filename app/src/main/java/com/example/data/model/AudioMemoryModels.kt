package com.example.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.util.Locale

/**
 * Per-track playback & preamp overrides remembered offline in DataStore
 * without mutating the Room schema.
 */
@Immutable
@Serializable
data class TrackAudioMemory(
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val preampGainDb: Float = 0.0f
) {
    fun sanitized(): TrackAudioMemory = copy(
        speed = speed.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1.0f,
        pitch = pitch.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1.0f,
        preampGainDb = preampGainDb.takeIf { it.isFinite() }?.coerceIn(-12.0f, 12.0f) ?: 0.0f
    )

    val isDefault: Boolean
        get() = kotlin.math.abs(speed - 1.0f) < 0.01f &&
            kotlin.math.abs(pitch - 1.0f) < 0.01f &&
            kotlin.math.abs(preampGainDb) < 0.05f
}

/** Normalizes a track genre tag for case-insensitive EQ binding lookup. */
fun normalizeGenreKey(rawGenre: String?): String =
    rawGenre?.trim()?.replace(Regex("\\s+"), " ")?.lowercase(Locale.US).orEmpty()

const val MAX_TRACK_AUDIO_MEMORY_ENTRIES = 250

/**
 * Named A-B loop segment saved per track offline in DataStore (zero Room migration).
 */
@Immutable
@Serializable
data class SavedAbLoop(
    val id: String,
    val label: String,
    val startMs: Long,
    val endMs: Long
) {
    fun sanitized(): SavedAbLoop {
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = maxOf(safeStart + 250L, endMs)
        return copy(
            id = id.ifBlank { "$safeStart-$safeEnd" },
            label = label.trim().ifBlank { "Loop" }.take(40),
            startMs = safeStart,
            endMs = safeEnd
        )
    }
}

fun bookmarkNoteKey(trackId: String, positionMs: Long): String =
    "$trackId:${positionMs.coerceAtLeast(0L)}"

const val MAX_AB_LOOP_TRACKS = 120
const val MAX_AB_LOOPS_PER_TRACK = 12
const val MAX_BOOKMARK_NOTES = 500

