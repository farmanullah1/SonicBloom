package com.example.data.local

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppFontPreset
import com.example.data.model.ArtworkStageMode
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.CrossfadeCurvePreset
import com.example.data.model.ErrorSeverity
import com.example.data.model.HomeCardDensity
import com.example.data.model.HomeSectionConfig
import com.example.data.model.LyricsAlignment
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.NightScheduleConfig
import com.example.data.model.RepeatModeOption
import com.example.data.model.SavedAbLoop
import com.example.data.model.SeekBarStyle
import com.example.data.model.BackupExportBaseline
import com.example.data.model.EqSnapshotSlot
import com.example.data.model.Phase25BackupCustomizations
import com.example.data.model.Phase26StudioConfig
import com.example.data.model.SpatialSoundstagePreset
import com.example.data.model.StudioAccentPreset
import com.example.data.model.sanitizeSubBassMonoCutoffHz
import com.example.data.model.sanitizeTiltEqDb
import com.example.data.model.sanitizeVolumeCapDb
import com.example.data.model.normalizeArtistSkipKey
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import com.example.data.model.TrackAudioMemory
import com.example.data.model.TrackSortOption
import com.example.data.model.VisualizerStyle
import com.example.data.model.normalizeBottomNavTabs
import com.example.data.model.sanitizeHexColorOrNull
import com.example.data.model.sanitizeSeekIntervalSeconds
import com.example.diagnostics.AppErrorLogger
import com.example.ui.util.ThemePresetCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.sonicBloomDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sonicbloom_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

private fun Float?.sanitizeFloat(min: Float, max: Float, fallback: Float): Float =
    (this?.takeIf { it.isFinite() } ?: fallback).coerceIn(min, max)

class PreferencesRepository(private val context: Context) {

    private val store: DataStore<Preferences> get() = context.sonicBloomDataStore
    internal val dataStore: DataStore<Preferences> get() = store

    val preferences: Flow<PlayerPreferences> = store.data
        .catch { exception ->
            if (exception is IOException || exception is CorruptionException) {
                AppErrorLogger.logNonFatal(
                    component = "PreferencesRepository",
                    message = "Failed to read preferences DataStore; using defaults.",
                    throwable = exception,
                    severity = ErrorSeverity.WARNING
                )
                emit(emptyPreferences())
            } else throw exception
        }
        .map { prefs ->
            Phase26PreferencesHelper.applyTo(
                prefs,
                Phase25PreferencesHelper.applyTo(
                    prefs,
                    PlayerPreferences(
                playbackSpeed = prefs[PreferencesKeys.PLAYBACK_SPEED].sanitizeFloat(0.5f, 2.0f, 1.0f),
                playbackPitch = prefs[PreferencesKeys.PLAYBACK_PITCH].sanitizeFloat(0.5f, 2.0f, 1.0f),
                skipSilenceEnabled = prefs[PreferencesKeys.SKIP_SILENCE] ?: false,
                stereoBalance = prefs[PreferencesKeys.STEREO_BALANCE].sanitizeFloat(-1.0f, 1.0f, 0.0f),
                shuffleEnabled = prefs[PreferencesKeys.SHUFFLE_ENABLED] ?: false,
                repeatMode = enumOrDefault(prefs[PreferencesKeys.REPEAT_MODE], RepeatModeOption.OFF),
                eqEnabled = prefs[PreferencesKeys.EQ_ENABLED] ?: false,
                eqPresetName = prefs[PreferencesKeys.EQ_PRESET] ?: "Flat",
                bassBoostStrength = (prefs[PreferencesKeys.BASS_BOOST] ?: 0).coerceIn(0, 1000),
                virtualizerStrength = (prefs[PreferencesKeys.VIRTUALIZER_STRENGTH] ?: 0).coerceIn(0, 1000),
                themeMode = enumOrDefault(prefs[PreferencesKeys.THEME_MODE], ThemeMode.SYSTEM),
                useMaterialYou = prefs[PreferencesKeys.USE_MATERIAL_YOU] ?: false,
                studioAccentPreset = enumOrDefault(prefs[PreferencesKeys.STUDIO_ACCENT_PRESET], StudioAccentPreset.AMBER),
                sortOption = enumOrDefault(prefs[PreferencesKeys.SORT_OPTION], TrackSortOption.TITLE),
                sortAscending = prefs[PreferencesKeys.SORT_ASCENDING] ?: true,
                crossfadeSeconds = (prefs[PreferencesKeys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 12),
                volumeNormalizationEnabled = prefs[PreferencesKeys.VOLUME_NORMALIZATION] ?: false,
                minTrackDurationSec = (prefs[PreferencesKeys.MIN_TRACK_DURATION_SEC] ?: 0).coerceAtLeast(0),
                excludedFolders = PreferencesSerialization.decodeStringSet(prefs[PreferencesKeys.EXCLUDED_FOLDERS].orEmpty()),
                bluetoothAutoPlayEnabled = prefs[PreferencesKeys.BLUETOOTH_AUTO_PLAY] ?: false,
                keepScreenOnNowPlaying = prefs[PreferencesKeys.KEEP_SCREEN_ON_NOW_PLAYING] ?: false,
                preampGainDb = prefs[PreferencesKeys.PREAMP_GAIN_DB].sanitizeFloat(-12.0f, 12.0f, 0.0f),
                monoDownmixEnabled = prefs[PreferencesKeys.MONO_DOWNMIX] ?: false,
                artworkStageMode = enumOrDefault(prefs[PreferencesKeys.ARTWORK_STAGE_MODE], ArtworkStageMode.COVER),
                sleepTimerFadeOut = prefs[PreferencesKeys.SLEEP_TIMER_FADE_OUT] ?: true,
                infiniteRadioEnabled = prefs[PreferencesKeys.INFINITE_RADIO] ?: false,
                shakeToSkipEnabled = prefs[PreferencesKeys.SHAKE_TO_SKIP] ?: false,
                recentSearchQueries = PreferencesSerialization.decodeStringList(prefs[PreferencesKeys.RECENT_SEARCHES].orEmpty()),
                dspBandLevelsMb = PreferencesSerialization.decodeDspBands(prefs[PreferencesKeys.DSP_BAND_LEVELS].orEmpty()),
                stereoWidth = prefs[PreferencesKeys.STEREO_WIDTH].sanitizeFloat(0.0f, 2.0f, 1.0f),
                autoSwitchDeviceEq = prefs[PreferencesKeys.AUTO_SWITCH_DEVICE_EQ] ?: true,
                zeroGapAlbumMode = prefs[PreferencesKeys.ZERO_GAP_ALBUM_MODE] ?: true,
                softResumeFadeIn = prefs[PreferencesKeys.SOFT_RESUME_FADE_IN] ?: true,
                reduceMotionEnabled = prefs[PreferencesKeys.REDUCE_MOTION_ENABLED] ?: false,
                homeLayoutConfig = PreferencesSerialization.decodeHomeLayout(prefs[PreferencesKeys.HOME_LAYOUT_CONFIG].orEmpty()),
                sleepTimerAutoBookmark = prefs[PreferencesKeys.SLEEP_TIMER_AUTO_BOOKMARK] ?: false,
                replayGainAlbumMode = prefs[PreferencesKeys.REPLAYGAIN_ALBUM_MODE] ?: false,
                selectedAutoEqProfileName = prefs[PreferencesKeys.SELECTED_AUTOEQ_PROFILE]?.takeIf { it.isNotBlank() },
                autoSyncSidecarLrc = prefs[PreferencesKeys.AUTO_SYNC_SIDECAR_LRC] ?: false,
                ambientGlowIntensity = prefs[PreferencesKeys.AMBIENT_GLOW_INTENSITY].sanitizeFloat(0.0f, 1.5f, 1.0f),
                btAutoSwitchToastEnabled = prefs[PreferencesKeys.BT_AUTO_SWITCH_TOAST] ?: true,
                audioSetupTourCompleted = prefs[PreferencesKeys.AUDIO_SETUP_TOUR_COMPLETED] ?: false,
                amoledBlackEnabled = prefs[PreferencesKeys.AMOLED_BLACK_ENABLED] ?: false,
                highContrastEnabled = prefs[PreferencesKeys.HIGH_CONTRAST_ENABLED] ?: false,
                appFontPreset = enumOrDefault(prefs[PreferencesKeys.APP_FONT_PRESET], AppFontPreset.STUDIO_SYNE),
                uiTextScale = prefs[PreferencesKeys.UI_TEXT_SCALE].sanitizeFloat(0.9f, 1.2f, 1.0f),
                lyricsFontScale = prefs[PreferencesKeys.LYRICS_FONT_SCALE].sanitizeFloat(0.85f, 1.6f, 1.0f),
                lyricsAlignment = enumOrDefault(prefs[PreferencesKeys.LYRICS_ALIGNMENT], LyricsAlignment.CENTER),
                lyricsLineSpacingScale = prefs[PreferencesKeys.LYRICS_LINE_SPACING_SCALE].sanitizeFloat(1.0f, 1.5f, 1.0f),
                lyricsFadeInactiveLines = prefs[PreferencesKeys.LYRICS_FADE_INACTIVE_LINES] ?: true,
                seekBarStyle = enumOrDefault(prefs[PreferencesKeys.SEEK_BAR_STYLE], SeekBarStyle.WAVEFORM_BARS),
                visualizerStyle = enumOrDefault(prefs[PreferencesKeys.VISUALIZER_STYLE], VisualizerStyle.OFF),
                miniPlayerStyle = enumOrDefault(prefs[PreferencesKeys.MINI_PLAYER_STYLE], MiniPlayerStyle.GLASS_PILL),
                miniPlayerShowProgress = prefs[PreferencesKeys.MINI_PLAYER_SHOW_PROGRESS] ?: true,
                miniPlayerShowFavorite = prefs[PreferencesKeys.MINI_PLAYER_SHOW_FAVORITE] ?: true,
                homeCardDensity = enumOrDefault(prefs[PreferencesKeys.HOME_CARD_DENSITY], HomeCardDensity.BALANCED),
                bottomNavLabelMode = enumOrDefault(prefs[PreferencesKeys.BOTTOM_NAV_LABEL_MODE], BottomNavLabelMode.ALWAYS),
                bottomNavTabsConfig = PreferencesSerialization.decodeBottomNavTabs(prefs[PreferencesKeys.BOTTOM_NAV_TABS_CONFIG]),
                seekBackSeconds = sanitizeSeekIntervalSeconds(prefs[PreferencesKeys.SEEK_BACK_SECONDS] ?: 10),
                seekForwardSeconds = sanitizeSeekIntervalSeconds(prefs[PreferencesKeys.SEEK_FORWARD_SECONDS] ?: 10),
                miniPlayerSwipeAction = enumOrDefault(prefs[PreferencesKeys.MINI_PLAYER_SWIPE_ACTION], MiniPlayerSwipeAction.SKIP_TRACK),
                nowPlayingArtworkSwipeEnabled = prefs[PreferencesKeys.NOW_PLAYING_ARTWORK_SWIPE] ?: true,
                nowPlayingDoubleTapSeekEnabled = prefs[PreferencesKeys.NOW_PLAYING_DOUBLE_TAP_SEEK] ?: true,
                customThemePresets = ThemePresetCodec.decodeCustomPresetList(prefs[PreferencesKeys.CUSTOM_THEME_PRESETS].orEmpty()),
                customPrimaryHex = sanitizeHexColorOrNull(prefs[PreferencesKeys.CUSTOM_PRIMARY_HEX]),
                customSecondaryHex = sanitizeHexColorOrNull(prefs[PreferencesKeys.CUSTOM_SECONDARY_HEX]),
                nightSchedule = PreferencesSerialization.decodeNightSchedule(prefs[PreferencesKeys.NIGHT_SCHEDULE_JSON]),
                collectionThemeOverrides = PreferencesSerialization.decodeStringMap(prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON]),
                collectionThemeOverridesEnabled = prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_ENABLED] ?: true,
                perTrackAudioMemoryEnabled = prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_ENABLED] ?: true,
                perTrackAudioMemory = PreferencesSerialization.decodeTrackAudioMemory(prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_JSON]),
                autoSwitchGenreEqEnabled = prefs[PreferencesKeys.AUTO_SWITCH_GENRE_EQ_ENABLED] ?: false,
                genreEqBindings = PreferencesSerialization.decodeStringMap(prefs[PreferencesKeys.GENRE_EQ_BINDINGS_JSON]),
                crossfeedEnabled = prefs[PreferencesKeys.CROSSFEED_ENABLED] ?: false,
                crossfeedStrength = prefs[PreferencesKeys.CROSSFEED_STRENGTH].sanitizeFloat(0.0f, 1.0f, 0.35f),
                nightCompressorEnabled = prefs[PreferencesKeys.NIGHT_COMPRESSOR_ENABLED] ?: false,
                savedAbLoops = PreferencesSerialization.decodeSavedAbLoops(prefs[PreferencesKeys.SAVED_AB_LOOPS_JSON]),
                bookmarkNotes = PreferencesSerialization.decodeStringMap(prefs[PreferencesKeys.BOOKMARK_NOTES_JSON]),
                albumTrims = PreferencesSerialization.decodeAlbumTrims(prefs[PreferencesKeys.ALBUM_TRIMS_JSON]),
                routeErgonomicsProfiles = PreferencesSerialization.decodeRouteErgonomics(prefs[PreferencesKeys.ROUTE_ERGONOMICS_JSON]),
                playlistOverrides = PreferencesSerialization.decodePlaylistOverrides(prefs[PreferencesKeys.PLAYLIST_OVERRIDES_JSON]),
                trackLinerNotes = PreferencesSerialization.decodeStringMap(prefs[PreferencesKeys.TRACK_LINER_NOTES_JSON]),
                pinnedPlaylistIds = PreferencesSerialization.decodeLongSet(prefs[PreferencesKeys.PINNED_PLAYLIST_IDS_JSON]),
                lastBackupTimestampMs = prefs[PreferencesKeys.LAST_BACKUP_TIMESTAMP_MS] ?: 0L,
                crossfadeCurvePreset = CrossfadeCurvePreset.fromStored(prefs[PreferencesKeys.CROSSFADE_CURVE_PRESET]),
                fadeOnPauseEnabled = prefs[PreferencesKeys.FADE_ON_PAUSE_ENABLED] ?: true,
                tubeWarmthStrength = prefs[PreferencesKeys.TUBE_WARMTH_STRENGTH].sanitizeFloat(0.0f, 1.0f, 0.0f),
                roomAmbienceStrength = prefs[PreferencesKeys.ROOM_AMBIENCE_STRENGTH].sanitizeFloat(0.0f, 1.0f, 0.0f),
                albumTags = PreferencesSerialization.decodeAlbumTags(prefs[PreferencesKeys.ALBUM_TAGS_JSON]),
                historyTimestamps = PreferencesSerialization.decodeHistoryTimestamps(prefs[PreferencesKeys.HISTORY_TIMESTAMPS_JSON]),
                silenceAwareTransitionsEnabled = prefs[PreferencesKeys.SILENCE_AWARE_TRANSITIONS] ?: false,
                loudnessMatchedEqAb = prefs[PreferencesKeys.LOUDNESS_MATCHED_EQ_AB] ?: true,
                subBassMonoCutoffHz = sanitizeSubBassMonoCutoffHz(prefs[PreferencesKeys.SUB_BASS_MONO_CUTOFF_HZ] ?: 0),
                spatialSoundstagePreset = SpatialSoundstagePreset.fromStored(prefs[PreferencesKeys.SPATIAL_SOUNDSTAGE_PRESET]),
                tiltEqDb = sanitizeTiltEqDb(prefs[PreferencesKeys.TILT_EQ_DB] ?: 0f),
                volumeCapDb = sanitizeVolumeCapDb(prefs[PreferencesKeys.VOLUME_CAP_DB] ?: 0f),
                stereoSwapChannels = prefs[PreferencesKeys.STEREO_SWAP_CHANNELS] ?: false,
                phaseInvertEnabled = prefs[PreferencesKeys.PHASE_INVERT_ENABLED] ?: false,
                eqSnapshotSlotA = PreferencesBackupRestore.decodeEqSnapshotSlot(prefs[PreferencesKeys.EQ_SNAPSHOT_SLOT_A_JSON]),
                eqSnapshotSlotB = PreferencesBackupRestore.decodeEqSnapshotSlot(prefs[PreferencesKeys.EQ_SNAPSHOT_SLOT_B_JSON]),
                radioMoodLock = prefs[PreferencesKeys.RADIO_MOOD_LOCK]?.takeIf { it.isNotBlank() },
                radioSkippedArtists = PreferencesSerialization.decodeStringSet(prefs[PreferencesKeys.RADIO_SKIPPED_ARTISTS_JSON].orEmpty()),
                backupExportBaseline = PreferencesBackupRestore.decodeBackupExportBaseline(prefs[PreferencesKeys.BACKUP_EXPORT_BASELINE_JSON])
                )
            )
            )
        }

    val playbackSession: Flow<PlaybackSessionSnapshot> = store.data
        .catch { exception ->
            if (exception is IOException || exception is CorruptionException) {
                AppErrorLogger.logNonFatal(
                    component = "PreferencesRepository",
                    message = "Failed to read playback session DataStore.",
                    throwable = exception,
                    severity = ErrorSeverity.WARNING
                )
                emit(emptyPreferences())
            } else throw exception
        }
        .map { prefs ->
            PlaybackSessionSnapshot(
                queueTrackIds = PreferencesSerialization.decodeStringList(prefs[PreferencesKeys.SESSION_QUEUE_IDS].orEmpty()),
                currentIndex = prefs[PreferencesKeys.SESSION_CURRENT_INDEX] ?: 0,
                positionMs = (prefs[PreferencesKeys.SESSION_POSITION_MS] ?: 0L).coerceAtLeast(0L),
                lastTrackTitle = prefs[PreferencesKeys.SESSION_LAST_TITLE].orEmpty(),
                lastTrackArtist = prefs[PreferencesKeys.SESSION_LAST_ARTIST].orEmpty(),
                lastTrackArtUri = prefs[PreferencesKeys.SESSION_LAST_ART_URI]?.takeIf { it.isNotBlank() },
                lastIsPlaying = prefs[PreferencesKeys.SESSION_LAST_IS_PLAYING] ?: false,
                queueHistoryIds = PreferencesSerialization.decodeStringList(prefs[PreferencesKeys.SESSION_QUEUE_HISTORY_IDS].orEmpty())
            )
        }

    suspend fun getSavedPlaybackSession(): PlaybackSessionSnapshot = playbackSession.first()

    suspend fun savePlaybackSession(
        queueTrackIds: List<String>,
        currentIndex: Int,
        positionMs: Long,
        lastTrackTitle: String,
        lastTrackArtist: String,
        lastTrackArtUri: String?,
        isPlaying: Boolean,
        queueHistoryIds: List<String> = emptyList()
    ) {
        val encodedIds = Json.encodeToString(queueTrackIds)
        val encodedHistoryIds = Json.encodeToString(queueHistoryIds)
        store.edit { prefs ->
            prefs[PreferencesKeys.SESSION_QUEUE_IDS] = encodedIds
            prefs[PreferencesKeys.SESSION_CURRENT_INDEX] = currentIndex.coerceAtLeast(0)
            prefs[PreferencesKeys.SESSION_POSITION_MS] = positionMs.coerceAtLeast(0L)
            prefs[PreferencesKeys.SESSION_LAST_TITLE] = lastTrackTitle
            prefs[PreferencesKeys.SESSION_LAST_ARTIST] = lastTrackArtist
            if (lastTrackArtUri != null) prefs[PreferencesKeys.SESSION_LAST_ART_URI] = lastTrackArtUri
            else prefs.remove(PreferencesKeys.SESSION_LAST_ART_URI)
            prefs[PreferencesKeys.SESSION_LAST_IS_PLAYING] = isPlaying
            prefs[PreferencesKeys.SESSION_QUEUE_HISTORY_IDS] = encodedHistoryIds
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) { store.edit { it[PreferencesKeys.PLAYBACK_SPEED] = speed.sanitizeFloat(0.5f, 2.0f, 1.0f) } }
    suspend fun setPlaybackPitch(pitch: Float) { store.edit { it[PreferencesKeys.PLAYBACK_PITCH] = pitch.sanitizeFloat(0.5f, 2.0f, 1.0f) } }
    suspend fun setSkipSilenceEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.SKIP_SILENCE] = enabled } }
    suspend fun setStereoBalance(balance: Float) { store.edit { it[PreferencesKeys.STEREO_BALANCE] = balance.sanitizeFloat(-1.0f, 1.0f, 0.0f) } }
    suspend fun setShuffleEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.SHUFFLE_ENABLED] = enabled } }
    suspend fun setRepeatMode(mode: RepeatModeOption) { store.edit { it[PreferencesKeys.REPEAT_MODE] = mode.name } }

    suspend fun setEqSettings(enabled: Boolean, presetName: String, bassBoostStrength: Int, virtualizerStrength: Int = 0) {
        store.edit {
            it[PreferencesKeys.EQ_ENABLED] = enabled
            it[PreferencesKeys.EQ_PRESET] = presetName
            it[PreferencesKeys.BASS_BOOST] = bassBoostStrength.coerceIn(0, 1000)
            it[PreferencesKeys.VIRTUALIZER_STRENGTH] = virtualizerStrength.coerceIn(0, 1000)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) { store.edit { it[PreferencesKeys.THEME_MODE] = mode.name } }
    suspend fun setUseMaterialYou(enabled: Boolean) { store.edit { it[PreferencesKeys.USE_MATERIAL_YOU] = enabled } }
    suspend fun setStudioAccentPreset(preset: StudioAccentPreset) { store.edit { it[PreferencesKeys.STUDIO_ACCENT_PRESET] = preset.name } }

    suspend fun setSortSettings(option: TrackSortOption, ascending: Boolean) {
        store.edit { it[PreferencesKeys.SORT_OPTION] = option.name; it[PreferencesKeys.SORT_ASCENDING] = ascending }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) { store.edit { it[PreferencesKeys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) } }
    suspend fun setVolumeNormalizationEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.VOLUME_NORMALIZATION] = enabled } }
    suspend fun setMinTrackDurationSec(seconds: Int) { store.edit { it[PreferencesKeys.MIN_TRACK_DURATION_SEC] = seconds.coerceAtLeast(0) } }

    suspend fun setExcludedFolders(folders: Set<String>) {
        store.edit { it[PreferencesKeys.EXCLUDED_FOLDERS] = Json.encodeToString(folders.toList().sorted()) }
    }

    suspend fun setBluetoothAutoPlayEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.BLUETOOTH_AUTO_PLAY] = enabled } }
    suspend fun setKeepScreenOnNowPlaying(enabled: Boolean) { store.edit { it[PreferencesKeys.KEEP_SCREEN_ON_NOW_PLAYING] = enabled } }
    suspend fun setPreampGainDb(gainDb: Float) { store.edit { it[PreferencesKeys.PREAMP_GAIN_DB] = gainDb.sanitizeFloat(-12.0f, 12.0f, 0.0f) } }
    suspend fun setMonoDownmixEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.MONO_DOWNMIX] = enabled } }
    suspend fun setArtworkStageMode(mode: ArtworkStageMode) { store.edit { it[PreferencesKeys.ARTWORK_STAGE_MODE] = mode.name } }
    suspend fun setSleepTimerFadeOut(enabled: Boolean) { store.edit { it[PreferencesKeys.SLEEP_TIMER_FADE_OUT] = enabled } }
    suspend fun setInfiniteRadioEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.INFINITE_RADIO] = enabled } }
    suspend fun setShakeToSkipEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.SHAKE_TO_SKIP] = enabled } }

    suspend fun addRecentSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        store.edit { prefs ->
            val current = PreferencesSerialization.decodeStringList(prefs[PreferencesKeys.RECENT_SEARCHES].orEmpty())
            val updated = (listOf(trimmed) + current.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
            prefs[PreferencesKeys.RECENT_SEARCHES] = Json.encodeToString(updated)
        }
    }

    suspend fun clearRecentSearchQueries() { store.edit { it.remove(PreferencesKeys.RECENT_SEARCHES) } }

    suspend fun setDspBandLevelsMb(levelsMb: List<Int>) {
        val normalized = List(10) { idx -> levelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) }
        store.edit { it[PreferencesKeys.DSP_BAND_LEVELS] = normalized.joinToString(",") }
    }

    suspend fun setStereoWidth(width: Float) { store.edit { it[PreferencesKeys.STEREO_WIDTH] = width.sanitizeFloat(0.0f, 2.0f, 1.0f) } }
    suspend fun setCrossfeedEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.CROSSFEED_ENABLED] = enabled } }
    suspend fun setCrossfeedStrength(strength: Float) { store.edit { it[PreferencesKeys.CROSSFEED_STRENGTH] = strength.sanitizeFloat(0.0f, 1.0f, 0.35f) } }
    suspend fun setNightCompressorEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.NIGHT_COMPRESSOR_ENABLED] = enabled } }
    suspend fun setCrossfadeCurvePreset(preset: CrossfadeCurvePreset) { store.edit { it[PreferencesKeys.CROSSFADE_CURVE_PRESET] = preset.name } }
    suspend fun setFadeOnPauseEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.FADE_ON_PAUSE_ENABLED] = enabled } }
    suspend fun setSilenceAwareTransitionsEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.SILENCE_AWARE_TRANSITIONS] = enabled } }
    suspend fun setTubeWarmthStrength(strength: Float) { store.edit { it[PreferencesKeys.TUBE_WARMTH_STRENGTH] = strength.sanitizeFloat(0.0f, 1.0f, 0.0f) } }
    suspend fun setRoomAmbienceStrength(strength: Float) { store.edit { it[PreferencesKeys.ROOM_AMBIENCE_STRENGTH] = strength.sanitizeFloat(0.0f, 1.0f, 0.0f) } }
    suspend fun setAlbumTags(albumKey: String, tags: List<String>) = PreferencesSerialization.setAlbumTags(store, albumKey, tags)
    suspend fun recordHistoryTimestamp(trackId: String, timestampMs: Long = System.currentTimeMillis()) =
        PreferencesSerialization.recordHistoryTimestamp(store, trackId, timestampMs)
    suspend fun clearHistoryTimestamps(): Map<String, Long> =
        PreferencesSerialization.clearHistoryTimestamps(store)
    suspend fun restoreHistoryTimestamps(snapshot: Map<String, Long>) =
        PreferencesSerialization.restoreHistoryTimestamps(store, snapshot)
    suspend fun setLoudnessMatchedEqAb(enabled: Boolean) {
        store.edit { it[PreferencesKeys.LOUDNESS_MATCHED_EQ_AB] = enabled }
    }
    suspend fun setSubBassMonoCutoffHz(cutoffHz: Int) {
        store.edit { it[PreferencesKeys.SUB_BASS_MONO_CUTOFF_HZ] = sanitizeSubBassMonoCutoffHz(cutoffHz) }
    }
    suspend fun setSpatialSoundstagePreset(preset: SpatialSoundstagePreset) {
        store.edit { it[PreferencesKeys.SPATIAL_SOUNDSTAGE_PRESET] = preset.name }
    }
    suspend fun applySpatialSoundstagePreset(preset: SpatialSoundstagePreset) {
        if (preset == SpatialSoundstagePreset.CUSTOM) {
            setSpatialSoundstagePreset(preset)
            return
        }
        store.edit { prefs ->
            prefs[PreferencesKeys.SPATIAL_SOUNDSTAGE_PRESET] = preset.name
            prefs[PreferencesKeys.STEREO_WIDTH] = preset.stereoWidth.sanitizeFloat(0.0f, 2.0f, 1.0f)
            prefs[PreferencesKeys.CROSSFEED_ENABLED] = preset.crossfeedEnabled
            prefs[PreferencesKeys.CROSSFEED_STRENGTH] = preset.crossfeedStrength.sanitizeFloat(0.0f, 1.0f, 0.35f)
            prefs[PreferencesKeys.ROOM_AMBIENCE_STRENGTH] = preset.roomAmbience.sanitizeFloat(0.0f, 1.0f, 0.0f)
        }
    }

    suspend fun setAutoSwitchDeviceEq(enabled: Boolean) { store.edit { it[PreferencesKeys.AUTO_SWITCH_DEVICE_EQ] = enabled } }
    suspend fun setZeroGapAlbumMode(enabled: Boolean) { store.edit { it[PreferencesKeys.ZERO_GAP_ALBUM_MODE] = enabled } }
    suspend fun setSoftResumeFadeIn(enabled: Boolean) { store.edit { it[PreferencesKeys.SOFT_RESUME_FADE_IN] = enabled } }
    suspend fun setReduceMotionEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.REDUCE_MOTION_ENABLED] = enabled } }
    suspend fun setHomeLayoutConfig(layout: List<HomeSectionConfig>) { store.edit { it[PreferencesKeys.HOME_LAYOUT_CONFIG] = Json.encodeToString(layout) } }
    suspend fun setSleepTimerAutoBookmark(enabled: Boolean) { store.edit { it[PreferencesKeys.SLEEP_TIMER_AUTO_BOOKMARK] = enabled } }
    suspend fun setReplayGainAlbumMode(enabled: Boolean) { store.edit { it[PreferencesKeys.REPLAYGAIN_ALBUM_MODE] = enabled } }

    suspend fun setSelectedAutoEqProfileName(name: String?) {
        val clean = name?.trim()?.takeIf { it.isNotEmpty() }
        store.edit { if (clean != null) it[PreferencesKeys.SELECTED_AUTOEQ_PROFILE] = clean else it.remove(PreferencesKeys.SELECTED_AUTOEQ_PROFILE) }
    }

    suspend fun setAutoSyncSidecarLrc(enabled: Boolean) { store.edit { it[PreferencesKeys.AUTO_SYNC_SIDECAR_LRC] = enabled } }
    suspend fun setAmbientGlowIntensity(intensity: Float) { store.edit { it[PreferencesKeys.AMBIENT_GLOW_INTENSITY] = intensity.sanitizeFloat(0.0f, 1.5f, 1.0f) } }
    suspend fun setBtAutoSwitchToastEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.BT_AUTO_SWITCH_TOAST] = enabled } }
    suspend fun setAudioSetupTourCompleted(completed: Boolean) { store.edit { it[PreferencesKeys.AUDIO_SETUP_TOUR_COMPLETED] = completed } }
    suspend fun setAmoledBlackEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.AMOLED_BLACK_ENABLED] = enabled } }
    suspend fun setHighContrastEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.HIGH_CONTRAST_ENABLED] = enabled } }
    suspend fun setAppFontPreset(preset: AppFontPreset) { store.edit { it[PreferencesKeys.APP_FONT_PRESET] = preset.name } }
    suspend fun setUiTextScale(scale: Float) { store.edit { it[PreferencesKeys.UI_TEXT_SCALE] = scale.sanitizeFloat(0.9f, 1.2f, 1.0f) } }
    suspend fun setLyricsFontScale(scale: Float) { store.edit { it[PreferencesKeys.LYRICS_FONT_SCALE] = scale.sanitizeFloat(0.85f, 1.6f, 1.0f) } }
    suspend fun setLyricsAlignment(alignment: LyricsAlignment) { store.edit { it[PreferencesKeys.LYRICS_ALIGNMENT] = alignment.name } }
    suspend fun setLyricsLineSpacingScale(scale: Float) { store.edit { it[PreferencesKeys.LYRICS_LINE_SPACING_SCALE] = scale.sanitizeFloat(1.0f, 1.5f, 1.0f) } }
    suspend fun setLyricsFadeInactiveLines(enabled: Boolean) { store.edit { it[PreferencesKeys.LYRICS_FADE_INACTIVE_LINES] = enabled } }
    suspend fun setSeekBarStyle(style: SeekBarStyle) { store.edit { it[PreferencesKeys.SEEK_BAR_STYLE] = style.name } }
    suspend fun setVisualizerStyle(style: VisualizerStyle) { store.edit { it[PreferencesKeys.VISUALIZER_STYLE] = style.name } }
    suspend fun setMiniPlayerStyle(style: MiniPlayerStyle) { store.edit { it[PreferencesKeys.MINI_PLAYER_STYLE] = style.name } }
    suspend fun setMiniPlayerShowProgress(enabled: Boolean) { store.edit { it[PreferencesKeys.MINI_PLAYER_SHOW_PROGRESS] = enabled } }
    suspend fun setMiniPlayerShowFavorite(enabled: Boolean) { store.edit { it[PreferencesKeys.MINI_PLAYER_SHOW_FAVORITE] = enabled } }
    suspend fun setHomeCardDensity(density: HomeCardDensity) { store.edit { it[PreferencesKeys.HOME_CARD_DENSITY] = density.name } }
    suspend fun setBottomNavLabelMode(mode: BottomNavLabelMode) { store.edit { it[PreferencesKeys.BOTTOM_NAV_LABEL_MODE] = mode.name } }
    suspend fun setBottomNavTabsConfig(tabs: List<BottomNavTabConfig>) { store.edit { it[PreferencesKeys.BOTTOM_NAV_TABS_CONFIG] = Json.encodeToString(normalizeBottomNavTabs(tabs)) } }
    suspend fun setSeekBackSeconds(seconds: Int) { store.edit { it[PreferencesKeys.SEEK_BACK_SECONDS] = sanitizeSeekIntervalSeconds(seconds) } }
    suspend fun setSeekForwardSeconds(seconds: Int) { store.edit { it[PreferencesKeys.SEEK_FORWARD_SECONDS] = sanitizeSeekIntervalSeconds(seconds) } }
    suspend fun setMiniPlayerSwipeAction(action: MiniPlayerSwipeAction) { store.edit { it[PreferencesKeys.MINI_PLAYER_SWIPE_ACTION] = action.name } }
    suspend fun setNowPlayingArtworkSwipeEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.NOW_PLAYING_ARTWORK_SWIPE] = enabled } }
    suspend fun setNowPlayingDoubleTapSeekEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.NOW_PLAYING_DOUBLE_TAP_SEEK] = enabled } }

    suspend fun applyThemePresetBundle(bundle: ThemePresetBundle) = PreferencesSerialization.applyThemePresetBundle(store, bundle)

    suspend fun setCustomAccentColors(primaryHex: String?, secondaryHex: String?) {
        val cleanPrimary = sanitizeHexColorOrNull(primaryHex)
        val cleanSecondary = sanitizeHexColorOrNull(secondaryHex)
        store.edit { prefs ->
            if (cleanPrimary != null) prefs[PreferencesKeys.CUSTOM_PRIMARY_HEX] = cleanPrimary else prefs.remove(PreferencesKeys.CUSTOM_PRIMARY_HEX)
            if (cleanSecondary != null) prefs[PreferencesKeys.CUSTOM_SECONDARY_HEX] = cleanSecondary else prefs.remove(PreferencesKeys.CUSTOM_SECONDARY_HEX)
        }
    }

    suspend fun setNightSchedule(config: NightScheduleConfig) { store.edit { it[PreferencesKeys.NIGHT_SCHEDULE_JSON] = Json.encodeToString(config.sanitized()) } }

    suspend fun setCollectionThemeOverride(collectionKey: String, presetName: String?) {
        store.edit { prefs ->
            val updated = PreferencesSerialization.decodeStringMap(prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON]).toMutableMap()
            val cleanPreset = presetName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanPreset != null) updated[collectionKey] = cleanPreset else updated.remove(collectionKey)
            prefs[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON] = Json.encodeToString(updated)
        }
    }

    suspend fun restoreCollectionThemeOverrides(overrides: Map<String, String>) {
        store.edit { it[PreferencesKeys.COLLECTION_THEME_OVERRIDES_JSON] = Json.encodeToString(overrides) }
    }

    suspend fun setCollectionThemeOverridesEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.COLLECTION_THEME_OVERRIDES_ENABLED] = enabled } }
    suspend fun setPerTrackAudioMemoryEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_ENABLED] = enabled } }

    suspend fun saveTrackAudioMemory(trackId: String, memory: TrackAudioMemory) =
        PreferencesSerialization.saveTrackAudioMemory(store, trackId, memory)

    suspend fun clearTrackAudioMemory(trackId: String) {
        store.edit { prefs ->
            val current = PreferencesSerialization.decodeTrackAudioMemory(prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_JSON])
            if (current.containsKey(trackId)) prefs[PreferencesKeys.PER_TRACK_AUDIO_MEMORY_JSON] = Json.encodeToString(current - trackId)
        }
    }

    suspend fun setAutoSwitchGenreEqEnabled(enabled: Boolean) { store.edit { it[PreferencesKeys.AUTO_SWITCH_GENRE_EQ_ENABLED] = enabled } }
    suspend fun setGenreEqBinding(genre: String, presetName: String?) = PreferencesSerialization.setGenreEqBinding(store, genre, presetName)
    suspend fun saveCustomThemePreset(bundle: ThemePresetBundle) = PreferencesSerialization.saveCustomThemePreset(store, bundle)
    suspend fun deleteCustomThemePreset(name: String) = PreferencesSerialization.deleteCustomThemePreset(store, name)

    suspend fun saveAbLoop(trackId: String, loop: SavedAbLoop) = PreferencesSerialization.saveAbLoop(store, trackId, loop)
    suspend fun deleteAbLoop(trackId: String, loopId: String) = PreferencesSerialization.deleteAbLoop(store, trackId, loopId)
    suspend fun setBookmarkNote(trackId: String, positionMs: Long, note: String?) =
        PreferencesSerialization.setBookmarkNote(store, trackId, positionMs, note)
    suspend fun setAlbumTrim(albumKey: String, config: com.example.data.model.AlbumTrimConfig) =
        PreferencesSerialization.setAlbumTrim(store, albumKey, config)
    suspend fun setRouteErgonomicsProfile(routeName: String, profile: com.example.data.model.RouteErgonomicsProfile) =
        PreferencesSerialization.setRouteErgonomicsProfile(store, routeName, profile)
    suspend fun setPlaylistOverride(playlistId: Long, override: com.example.data.model.PlaylistPlaybackOverride) =
        PreferencesSerialization.setPlaylistOverride(store, playlistId, override)
    suspend fun setTrackLinerNote(trackId: String, note: String?) =
        PreferencesSerialization.setTrackLinerNote(store, trackId, note)
    suspend fun togglePinnedPlaylist(playlistId: Long) =
        PreferencesSerialization.togglePinnedPlaylist(store, playlistId)
    suspend fun setLastBackupTimestampMs(timestampMs: Long) =
        PreferencesSerialization.setLastBackupTimestampMs(store, timestampMs)

    suspend fun restoreStudioPreferencesFromBackup(
        customThemePresets: List<ThemePresetBundle>,
        genreEqBindings: Map<String, String>,
        perTrackAudioMemory: Map<String, TrackAudioMemory>,
        collectionThemeOverrides: Map<String, String>,
        savedAbLoops: Map<String, List<SavedAbLoop>>,
        bookmarkNotes: Map<String, String>,
        playlistOverrides: Map<Long, com.example.data.model.PlaylistPlaybackOverride> = emptyMap(),
        trackLinerNotes: Map<String, String> = emptyMap(),
        pinnedPlaylistIds: Set<Long> = emptySet()
    ) = PreferencesSerialization.restoreStudioPreferencesFromBackup(
        store = store,
        customThemePresets = customThemePresets,
        genreEqBindings = genreEqBindings,
        perTrackAudioMemory = perTrackAudioMemory,
        collectionThemeOverrides = collectionThemeOverrides,
        savedAbLoops = savedAbLoops,
        bookmarkNotes = bookmarkNotes,
        playlistOverrides = playlistOverrides,
        trackLinerNotes = trackLinerNotes,
        pinnedPlaylistIds = pinnedPlaylistIds
    )

    suspend fun restorePhase22PreferencesFromBackup(
        crossfadeCurvePreset: String? = null,
        fadeOnPauseEnabled: Boolean? = null,
        tubeWarmthStrength: Float? = null,
        roomAmbienceStrength: Float? = null,
        albumTags: Map<String, List<String>> = emptyMap(),
        historyTimestamps: Map<String, Long> = emptyMap(),
        silenceAwareTransitionsEnabled: Boolean? = null
    ) = PreferencesSerialization.restorePhase22PreferencesFromBackup(
        store = store,
        crossfadeCurvePreset = crossfadeCurvePreset,
        fadeOnPauseEnabled = fadeOnPauseEnabled,
        tubeWarmthStrength = tubeWarmthStrength,
        roomAmbienceStrength = roomAmbienceStrength,
        albumTags = albumTags,
        historyTimestamps = historyTimestamps,
        silenceAwareTransitionsEnabled = silenceAwareTransitionsEnabled
    )

    suspend fun restorePhase23PreferencesFromBackup(
        loudnessMatchedEqAb: Boolean? = null,
        subBassMonoCutoffHz: Int? = null,
        spatialSoundstagePreset: String? = null
    ) = PreferencesSerialization.restorePhase23PreferencesFromBackup(
        store = store,
        loudnessMatchedEqAb = loudnessMatchedEqAb,
        subBassMonoCutoffHz = subBassMonoCutoffHz,
        spatialSoundstagePreset = spatialSoundstagePreset
    )

    suspend fun setTiltEqDb(db: Float) {
        store.edit { it[PreferencesKeys.TILT_EQ_DB] = sanitizeTiltEqDb(db) }
    }

    suspend fun setVolumeCapDb(db: Float) {
        store.edit { it[PreferencesKeys.VOLUME_CAP_DB] = sanitizeVolumeCapDb(db) }
    }

    suspend fun setStereoSwapChannels(enabled: Boolean) {
        store.edit { it[PreferencesKeys.STEREO_SWAP_CHANNELS] = enabled }
    }

    suspend fun setPhaseInvertEnabled(enabled: Boolean) {
        store.edit { it[PreferencesKeys.PHASE_INVERT_ENABLED] = enabled }
    }

    suspend fun setEqSnapshotSlot(isSlotA: Boolean, slot: EqSnapshotSlot?) {
        val key = if (isSlotA) PreferencesKeys.EQ_SNAPSHOT_SLOT_A_JSON else PreferencesKeys.EQ_SNAPSHOT_SLOT_B_JSON
        store.edit { prefs ->
            if (slot == null) prefs.remove(key) else prefs[key] = Json.encodeToString(slot.sanitized())
        }
    }

    suspend fun setRadioMoodLock(mood: String?) {
        val clean = mood?.trim()?.takeIf { it.isNotEmpty() }
        store.edit { prefs ->
            if (clean != null) prefs[PreferencesKeys.RADIO_MOOD_LOCK] = clean
            else prefs.remove(PreferencesKeys.RADIO_MOOD_LOCK)
        }
    }

    suspend fun setRadioSkippedArtists(artists: Set<String>) {
        val clean = artists.map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy(::normalizeArtistSkipKey)
            .sorted()
        store.edit { it[PreferencesKeys.RADIO_SKIPPED_ARTISTS_JSON] = Json.encodeToString(clean) }
    }

    suspend fun setBackupExportBaseline(baseline: BackupExportBaseline) {
        store.edit { prefs ->
            prefs[PreferencesKeys.BACKUP_EXPORT_BASELINE_JSON] = Json.encodeToString(baseline)
            if (baseline.timestampMs > 0L) {
                prefs[PreferencesKeys.LAST_BACKUP_TIMESTAMP_MS] = baseline.timestampMs
            }
        }
    }

    suspend fun restorePhase24PreferencesFromBackup(
        tiltEqDb: Float? = null,
        volumeCapDb: Float? = null,
        stereoSwapChannels: Boolean? = null,
        phaseInvertEnabled: Boolean? = null,
        eqSnapshotSlotA: String? = null,
        eqSnapshotSlotB: String? = null,
        radioMoodLock: String? = null,
        radioSkippedArtists: List<String> = emptyList()
    ) = PreferencesBackupRestore.restorePhase24PreferencesFromBackup(
        store = store,
        tiltEqDb = tiltEqDb,
        volumeCapDb = volumeCapDb,
        stereoSwapChannels = stereoSwapChannels,
        phaseInvertEnabled = phaseInvertEnabled,
        eqSnapshotSlotA = eqSnapshotSlotA,
        eqSnapshotSlotB = eqSnapshotSlotB,
        radioMoodLock = radioMoodLock,
        radioSkippedArtists = radioSkippedArtists
    )

    suspend fun restorePhase25PreferencesFromBackup(payload: Phase25BackupCustomizations?) =
        Phase25PreferencesHelper.restoreFromBackup(store, payload)

    suspend fun updatePhase26Config(transform: (Phase26StudioConfig) -> Phase26StudioConfig) =
        Phase26PreferencesHelper.updateConfig(store, transform)

    suspend fun setPhase26Config(config: Phase26StudioConfig) =
        Phase26PreferencesHelper.setConfig(store, config)

    suspend fun restorePhase26PreferencesFromBackup(payload: Phase26StudioConfig?) =
        Phase26PreferencesHelper.restoreFromBackup(store, payload)

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T =
        if (raw.isNullOrBlank()) fallback else runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
}
