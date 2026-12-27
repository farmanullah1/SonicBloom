package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import com.example.data.local.PreferencesRepository
import com.example.data.model.AppFontPreset
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabConfig
import com.example.data.model.HomeCardDensity
import com.example.data.model.LyricsAlignment
import com.example.data.model.MiniPlayerStyle
import com.example.data.model.MiniPlayerSwipeAction
import com.example.data.model.NightScheduleConfig
import com.example.data.model.SeekBarStyle
import com.example.data.model.ThemePresetBundle
import com.example.data.model.VisualizerStyle
import com.example.ui.util.ThemePresetCodec
import com.example.ui.util.ThemePresetSharer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class ThemePresetDelegate(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val libraryState: StateFlow<LibraryUiState>,
    private val events: MutableSharedFlow<UiEvent>,
    private val scope: CoroutineScope
) {
    fun setAmoledBlackEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setAmoledBlackEnabled(enabled) }
    }

    fun setHighContrastEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setHighContrastEnabled(enabled) }
    }

    fun setAppFontPreset(preset: AppFontPreset) {
        scope.launch { preferencesRepository.setAppFontPreset(preset) }
    }

    fun setUiTextScale(scale: Float) {
        scope.launch { preferencesRepository.setUiTextScale(scale) }
    }

    fun setLyricsFontScale(scale: Float) {
        scope.launch { preferencesRepository.setLyricsFontScale(scale) }
    }

    fun setLyricsAlignment(alignment: LyricsAlignment) {
        scope.launch { preferencesRepository.setLyricsAlignment(alignment) }
    }

    fun setLyricsLineSpacingScale(scale: Float) {
        scope.launch { preferencesRepository.setLyricsLineSpacingScale(scale) }
    }

    fun setLyricsFadeInactiveLines(enabled: Boolean) {
        scope.launch { preferencesRepository.setLyricsFadeInactiveLines(enabled) }
    }

    fun setSeekBarStyle(style: SeekBarStyle) {
        scope.launch { preferencesRepository.setSeekBarStyle(style) }
    }

    fun setVisualizerStyle(style: VisualizerStyle) {
        scope.launch { preferencesRepository.setVisualizerStyle(style) }
    }

    fun setMiniPlayerStyle(style: MiniPlayerStyle) {
        scope.launch { preferencesRepository.setMiniPlayerStyle(style) }
    }

    fun setMiniPlayerShowProgress(enabled: Boolean) {
        scope.launch { preferencesRepository.setMiniPlayerShowProgress(enabled) }
    }

    fun setMiniPlayerShowFavorite(enabled: Boolean) {
        scope.launch { preferencesRepository.setMiniPlayerShowFavorite(enabled) }
    }

    fun setHomeCardDensity(density: HomeCardDensity) {
        scope.launch { preferencesRepository.setHomeCardDensity(density) }
    }

    fun setBottomNavLabelMode(mode: BottomNavLabelMode) {
        scope.launch { preferencesRepository.setBottomNavLabelMode(mode) }
    }

    fun setBottomNavTabsConfig(tabs: List<BottomNavTabConfig>) {
        scope.launch { preferencesRepository.setBottomNavTabsConfig(tabs) }
    }

    fun setSeekBackSeconds(seconds: Int) {
        scope.launch { preferencesRepository.setSeekBackSeconds(seconds) }
    }

    fun setSeekForwardSeconds(seconds: Int) {
        scope.launch { preferencesRepository.setSeekForwardSeconds(seconds) }
    }

    fun setMiniPlayerSwipeAction(action: MiniPlayerSwipeAction) {
        scope.launch { preferencesRepository.setMiniPlayerSwipeAction(action) }
    }

    fun setNowPlayingArtworkSwipeEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setNowPlayingArtworkSwipeEnabled(enabled) }
    }

    fun setNowPlayingDoubleTapSeekEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setNowPlayingDoubleTapSeekEnabled(enabled) }
    }

    fun applyThemePreset(bundle: ThemePresetBundle, message: String = "Applied \"${bundle.name}\"") {
        val previous = libraryState.value.toThemePresetBundle("Previous Look")
        scope.launch {
            preferencesRepository.applyThemePresetBundle(bundle)
            events.tryEmit(
                UiEvent.ShowMessage(
                    message = message,
                    actionLabel = "Undo",
                    onAction = {
                        scope.launch {
                            preferencesRepository.applyThemePresetBundle(previous)
                        }
                    }
                )
            )
        }
    }

    fun saveCurrentThemePreset(rawName: String) {
        val cleanName = rawName.trim().take(36)
        if (cleanName.isEmpty()) {
            events.tryEmit(UiEvent.ShowMessage("Enter a preset name first.", isError = true))
            return
        }
        val bundle = libraryState.value.toThemePresetBundle(cleanName)
        scope.launch {
            preferencesRepository.saveCustomThemePreset(bundle)
            events.tryEmit(UiEvent.ShowMessage("Saved preset \"$cleanName\""))
        }
    }

    fun setCustomAccentColors(primaryHex: String?, secondaryHex: String?) {
        scope.launch { preferencesRepository.setCustomAccentColors(primaryHex, secondaryHex) }
    }

    fun setNightSchedule(config: NightScheduleConfig) {
        scope.launch { preferencesRepository.setNightSchedule(config.sanitized()) }
    }

    fun setCollectionThemeOverride(collectionKey: String, presetName: String?) {
        val previous = libraryState.value.collectionThemeOverrides[collectionKey]
        scope.launch {
            preferencesRepository.setCollectionThemeOverride(collectionKey, presetName)
            val msg = if (presetName.isNullOrBlank()) {
                "Restored global theme for this collection"
            } else {
                "Applied \"$presetName\" to this collection"
            }
            events.tryEmit(
                UiEvent.ShowMessage(
                    message = msg,
                    actionLabel = if (previous != presetName) "Undo" else null,
                    onAction = {
                        scope.launch {
                            preferencesRepository.setCollectionThemeOverride(collectionKey, previous)
                        }
                    }
                )
            )
        }
    }

    fun deleteCustomThemePreset(name: String) {
        val snapshot = libraryState.value.customThemePresets.firstOrNull {
            it.name.equals(name, ignoreCase = true)
        }
        val previousOverrides = libraryState.value.collectionThemeOverrides
        scope.launch {
            preferencesRepository.deleteCustomThemePreset(name)
            events.tryEmit(
                UiEvent.ShowMessage(
                    message = "Deleted preset \"$name\"",
                    actionLabel = if (snapshot != null) "Undo" else null,
                    onAction = snapshot?.let { saved ->
                        {
                            scope.launch {
                                preferencesRepository.saveCustomThemePreset(saved)
                                preferencesRepository.restoreCollectionThemeOverrides(previousOverrides)
                            }
                        }
                    }
                )
            )
        }
    }

    fun shareThemePresetJson(bundle: ThemePresetBundle) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                ThemePresetSharer.buildShareIntent(context, bundle)
            }
            result.fold(
                onSuccess = { intent ->
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            events.tryEmit(UiEvent.ShowMessage("No app available to share preset.", isError = true))
                        }
                },
                onFailure = { err ->
                    events.tryEmit(
                        UiEvent.ShowMessage(
                            err.message ?: "Could not prepare preset for sharing.",
                            isError = true
                        )
                    )
                }
            )
        }
    }

    fun resetCustomizationsToDefaults() {
        val defaults = ThemePresetBundle(name = "Studio Defaults")
        applyThemePreset(defaults, message = "Reset appearance to defaults")
    }

    fun exportThemePresetJson(targetUri: Uri, presetName: String = "SonicBloom Theme") {
        val bundle = libraryState.value.toThemePresetBundle(presetName)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val encoded = ThemePresetCodec.encodeBundle(bundle)
                    val stream = context.contentResolver.openOutputStream(targetUri)
                        ?: error("Could not open target document.")
                    stream.use { out ->
                        out.write(encoded.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
            }
            result.fold(
                onSuccess = {
                    events.tryEmit(UiEvent.ShowMessage("Exported theme preset \"${bundle.name}\""))
                },
                onFailure = { err ->
                    events.tryEmit(
                        UiEvent.ShowMessage(
                            err.message ?: "Could not export theme preset.",
                            isError = true
                        )
                    )
                }
            )
        }
    }

    fun importThemePresetJson(sourceUri: Uri) {
        scope.launch {
            val decodedResult = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(sourceUri)
                        ?: error("Could not open selected preset file.")
                    val raw = stream.use { it.bufferedReader(Charsets.UTF_8).readText() }
                    ThemePresetCodec.decodeBundle(raw).getOrThrow()
                }
            }
            decodedResult.fold(
                onSuccess = { bundle ->
                    preferencesRepository.saveCustomThemePreset(bundle)
                    applyThemePreset(bundle, message = "Imported & applied \"${bundle.name}\"")
                },
                onFailure = { err ->
                    events.tryEmit(
                        UiEvent.ShowMessage(
                            err.message ?: "Invalid theme preset JSON file.",
                            isError = true
                        )
                    )
                }
            )
        }
    }
}
