package com.example.ui.viewmodel

import com.example.data.local.PreferencesRepository
import com.example.data.model.ArtworkStageMode
import com.example.data.model.BrowseTab
import com.example.data.model.HomeSectionConfig
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackSortOption
import com.example.data.model.defaultHomeLayout
import com.example.playback.AudioEffectManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Delegate encapsulating library query/filter/sort controls, appearance/theme toggles,
 * and audio-engine preference persistence extracted from [SonicBloomViewModel].
 */
internal class LibraryPreferencesDelegate(
    private val scope: CoroutineScope,
    private val preferencesRepository: PreferencesRepository,
    private val audioEffectManager: AudioEffectManager,
    private val searchQueryFlow: MutableStateFlow<String>,
    private val browseSearchQueryFlow: MutableStateFlow<String>,
    private val filterOptionFlow: MutableStateFlow<TrackFilterOption>,
    private val sortOptionFlow: MutableStateFlow<TrackSortOption>,
    private val sortAscendingFlow: MutableStateFlow<Boolean>,
    private val browseTabFlow: MutableStateFlow<BrowseTab>,
    private val themeModeFlow: MutableStateFlow<ThemeMode>,
    private val isSystemDarkFlow: MutableStateFlow<Boolean>,
    private val emitMessage: (String) -> Unit
) {
    fun updateSystemDarkTheme(isSystemDark: Boolean) {
        isSystemDarkFlow.value = isSystemDark
    }

    fun setThemeMode(mode: ThemeMode) {
        themeModeFlow.value = mode
        scope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun cycleThemeMode() {
        val next = when (themeModeFlow.value) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
        val label = when (next) {
            ThemeMode.SYSTEM -> "Theme: System Auto"
            ThemeMode.LIGHT -> "Theme: Light Mode"
            ThemeMode.DARK -> "Theme: Dark Mode"
        }
        emitMessage(label)
    }

    fun setCrossfadeSeconds(seconds: Int) {
        scope.launch { preferencesRepository.setCrossfadeSeconds(seconds) }
    }

    fun setVolumeNormalizationEnabled(enabled: Boolean) {
        audioEffectManager.setNormalizationEnabled(enabled)
        scope.launch { preferencesRepository.setVolumeNormalizationEnabled(enabled) }
    }

    fun setReplayGainAlbumMode(enabled: Boolean) {
        scope.launch { preferencesRepository.setReplayGainAlbumMode(enabled) }
    }

    fun setAutoSyncSidecarLrc(enabled: Boolean) {
        scope.launch { preferencesRepository.setAutoSyncSidecarLrc(enabled) }
    }

    fun setAmbientGlowIntensity(intensity: Float) {
        scope.launch { preferencesRepository.setAmbientGlowIntensity(intensity) }
    }

    fun setBtAutoSwitchToastEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setBtAutoSwitchToastEnabled(enabled) }
    }

    fun setAudioSetupTourCompleted(completed: Boolean) {
        scope.launch { preferencesRepository.setAudioSetupTourCompleted(completed) }
    }

    fun setMinTrackDurationSec(seconds: Int) {
        scope.launch { preferencesRepository.setMinTrackDurationSec(seconds) }
    }

    fun clearExcludedFolders() {
        scope.launch { preferencesRepository.setExcludedFolders(emptySet()) }
    }

    fun setUseMaterialYou(enabled: Boolean) {
        scope.launch { preferencesRepository.setUseMaterialYou(enabled) }
    }

    fun setStudioAccentPreset(preset: StudioAccentPreset) {
        scope.launch { preferencesRepository.setStudioAccentPreset(preset) }
    }

    fun setBluetoothAutoPlayEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setBluetoothAutoPlayEnabled(enabled) }
    }

    fun setKeepScreenOnNowPlaying(enabled: Boolean) {
        scope.launch { preferencesRepository.setKeepScreenOnNowPlaying(enabled) }
    }

    fun setArtworkStageMode(mode: ArtworkStageMode) {
        scope.launch { preferencesRepository.setArtworkStageMode(mode) }
    }

    fun setShakeToSkipEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setShakeToSkipEnabled(enabled) }
    }

    fun commitRecentSearch(query: String) {
        if (query.isBlank()) return
        scope.launch { preferencesRepository.addRecentSearchQuery(query) }
    }

    fun clearRecentSearches() {
        scope.launch { preferencesRepository.clearRecentSearchQueries() }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun updateBrowseSearchQuery(query: String) {
        browseSearchQueryFlow.value = query
    }

    fun updateFilterOption(option: TrackFilterOption) {
        filterOptionFlow.value = option
    }

    fun updateSortOption(option: TrackSortOption) {
        if (sortOptionFlow.value == option) {
            toggleSortDirection()
            return
        }
        sortOptionFlow.value = option
        val defaultAsc = option == TrackSortOption.TITLE || option == TrackSortOption.ARTIST
        sortAscendingFlow.value = defaultAsc
        scope.launch { preferencesRepository.setSortSettings(option, defaultAsc) }
    }

    fun toggleSortDirection() {
        val nextAsc = !sortAscendingFlow.value
        sortAscendingFlow.value = nextAsc
        scope.launch { preferencesRepository.setSortSettings(sortOptionFlow.value, nextAsc) }
    }

    fun clearTrackFilters() {
        searchQueryFlow.value = ""
        filterOptionFlow.value = TrackFilterOption.ALL
    }

    fun updateBrowseTab(tab: BrowseTab) {
        browseTabFlow.value = tab
    }

    fun setZeroGapAlbumMode(enabled: Boolean) {
        scope.launch { preferencesRepository.setZeroGapAlbumMode(enabled) }
    }

    fun setSoftResumeFadeIn(enabled: Boolean) {
        scope.launch { preferencesRepository.setSoftResumeFadeIn(enabled) }
    }

    fun setReduceMotionEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setReduceMotionEnabled(enabled) }
    }

    fun updateHomeLayout(layout: List<HomeSectionConfig>) {
        scope.launch { preferencesRepository.setHomeLayoutConfig(layout) }
    }

    fun resetHomeLayout() = updateHomeLayout(defaultHomeLayout())
}
