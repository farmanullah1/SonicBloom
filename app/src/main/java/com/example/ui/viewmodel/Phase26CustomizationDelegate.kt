package com.example.ui.viewmodel

import androidx.compose.ui.graphics.Color
import com.example.data.local.PreferencesRepository
import com.example.data.model.BottomBarStyle
import com.example.data.model.BottomNavTabKey
import com.example.data.model.DynamicHarmonyMode
import com.example.data.model.FastScrollerStyle
import com.example.data.model.FullPaletteOverrides
import com.example.data.model.GradientStyleConfig
import com.example.data.model.HomeHeaderStyle
import com.example.data.model.IconTintMode
import com.example.data.model.LibraryViewMode
import com.example.data.model.LyricsBackdropMode
import com.example.data.model.LyricsHighlightStyle
import com.example.data.model.MarqueeSpeed
import com.example.data.model.MiniPlayerArtworkShape
import com.example.data.model.MiniPlayerButtonKey
import com.example.data.model.MiniPlayerDockPosition
import com.example.data.model.NavIconStyle
import com.example.data.model.NavIndicatorStyle
import com.example.data.model.NpBackdropMode
import com.example.data.model.NpGestureShortcut
import com.example.data.model.NpTitleAlignment
import com.example.data.model.Phase26StudioConfig
import com.example.data.model.PlaylistCardSize
import com.example.data.model.PlaylistCoverStyle
import com.example.data.model.QueueDensity
import com.example.data.model.SeekThumbStyle
import com.example.data.model.TimeDisplayMode
import com.example.data.model.sanitizeArtworkCornerDp
import com.example.data.model.sanitizeArtworkScale
import com.example.data.model.sanitizeBorderThicknessDp
import com.example.data.model.sanitizeCornerScale
import com.example.data.model.sanitizeDividerOpacity
import com.example.data.model.sanitizeHexColorOrNull
import com.example.data.model.sanitizeHomeGridColumns
import com.example.data.model.sanitizeMiniPlayerButtons
import com.example.data.model.sanitizeSeekThicknessDp
import com.example.data.model.sanitizeTabBarHeightDp
import com.example.data.model.sanitizeTabLabel
import com.example.data.model.sanitizeUnitFloat
import com.example.ui.util.PaletteHarmonyEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

enum class PaletteSlotKey(val displayName: String) {
    BACKGROUND("Background"),
    SURFACE("Surface"),
    CARD("Cards"),
    PRIMARY("Primary"),
    SECONDARY("Secondary"),
    ACCENT("Accent"),
    TEXT("Text"),
    INDICATOR("Indicator")
}

sealed interface Phase26Action {
    // Deep Theme, Palette, Gradient & Surface
    data class SetPaletteSlot(val slot: PaletteSlotKey, val hex: String?) : Phase26Action
    data class AutoFixContrast(val fallbackBg: Color, val fallbackText: Color, val fallbackPrimary: Color) : Phase26Action
    data object ResetPalette : Phase26Action
    data class SetGradientStyle(val gradient: GradientStyleConfig) : Phase26Action
    data class SetDynamicHarmonyMode(val mode: DynamicHarmonyMode) : Phase26Action
    data class SetDynamicPaletteStrength(val strength: Float) : Phase26Action
    data class SetBorderThicknessDp(val dp: Float) : Phase26Action
    data class SetDividerOpacity(val opacity: Float) : Phase26Action
    data class SetIconTintMode(val mode: IconTintMode) : Phase26Action
    // Tabs, Bottom Bar & Mini-Player
    data class SetBottomBarStyle(val style: BottomBarStyle) : Phase26Action
    data class SetCustomTabLabel(val tab: BottomNavTabKey, val label: String) : Phase26Action
    data object ResetCustomTabLabels : Phase26Action
    data class SetNavIconStyle(val style: NavIconStyle) : Phase26Action
    data class SetNavIndicatorStyle(val style: NavIndicatorStyle) : Phase26Action
    data class SetTabBarHeightDp(val dp: Float) : Phase26Action
    data class SetTabBarCornerScale(val scale: Float) : Phase26Action
    data class SetMiniPlayerDockPosition(val position: MiniPlayerDockPosition) : Phase26Action
    data class SetMiniPlayerArtworkShape(val shape: MiniPlayerArtworkShape) : Phase26Action
    data class SetMiniPlayerOpacity(val opacity: Float) : Phase26Action
    data class ToggleMiniPlayerButton(val button: MiniPlayerButtonKey) : Phase26Action
    data object ResetTabsAndMiniPlayer : Phase26Action
    // Home Screen
    data class SetHomeHeaderStyle(val style: HomeHeaderStyle) : Phase26Action
    data class SetHomeGridColumns(val columns: Int) : Phase26Action
    // Tracks & Browse
    data class SetTracksViewMode(val mode: LibraryViewMode) : Phase26Action
    data class SetBrowseViewMode(val mode: LibraryViewMode) : Phase26Action
    data class SetFastScrollerStyle(val style: FastScrollerStyle) : Phase26Action
    data class SetShowScreenHeaderBanner(val show: Boolean) : Phase26Action
    data class SetStickyFilterBarEnabled(val enabled: Boolean) : Phase26Action
    // Playlists
    data class SetPlaylistCoverStyle(val style: PlaylistCoverStyle) : Phase26Action
    data class SetPlaylistCardSize(val size: PlaylistCardSize) : Phase26Action
    data class SetPlaylistShowStats(val show: Boolean) : Phase26Action
    // Queue
    data class SetQueueShowArtwork(val show: Boolean) : Phase26Action
    data class SetQueueShowRemainingTotal(val show: Boolean) : Phase26Action
    data class SetQueueDensity(val density: QueueDensity) : Phase26Action
    data class SetQueueSwipeToRemove(val enabled: Boolean) : Phase26Action
    // Lyrics
    data class SetLyricsBackdropMode(val mode: LyricsBackdropMode) : Phase26Action
    data class SetLyricsActiveGlow(val enabled: Boolean) : Phase26Action
    data class SetLyricsAutoHideControls(val enabled: Boolean) : Phase26Action
    data class SetLyricsHighlightStyle(val style: LyricsHighlightStyle) : Phase26Action
    // Now Playing
    data class SetNpTitleAlignment(val alignment: NpTitleAlignment) : Phase26Action
    data class SetNpMarqueeSpeed(val speed: MarqueeSpeed) : Phase26Action
    data class SetSeekThumbStyle(val style: SeekThumbStyle) : Phase26Action
    data class SetSeekTrackThicknessDp(val dp: Float) : Phase26Action
    data class SetTimeDisplayMode(val mode: TimeDisplayMode) : Phase26Action
    data class SetNpShowVolumeSlider(val show: Boolean) : Phase26Action
    data class SetNpArtworkScale(val scale: Float) : Phase26Action
    data class SetNpArtworkCornerDp(val dp: Float) : Phase26Action
    data class SetNpBackdropMode(val mode: NpBackdropMode) : Phase26Action
    data class SetNpDoubleTapLeftAction(val shortcut: NpGestureShortcut) : Phase26Action
    data class SetNpDoubleTapCenterAction(val shortcut: NpGestureShortcut) : Phase26Action
    data class SetNpDoubleTapRightAction(val shortcut: NpGestureShortcut) : Phase26Action
    data class SetNpSwipeLeftAction(val shortcut: NpGestureShortcut) : Phase26Action
    data class SetNpSwipeRightAction(val shortcut: NpGestureShortcut) : Phase26Action
    data object ResetScreenLayouts : Phase26Action
    data object ResetAllExtended : Phase26Action
}

internal class Phase26CustomizationDelegate(
    private val preferencesRepository: PreferencesRepository,
    private val scope: CoroutineScope,
    private val emitMessage: (String) -> Unit
) {
    fun dispatch(action: Phase26Action) {
        scope.launch {
            when (action) {
                is Phase26Action.SetPaletteSlot -> update { cfg ->
                    val clean = sanitizeHexColorOrNull(action.hex)
                    val p = cfg.fullPaletteOverrides
                    val updated = when (action.slot) {
                        PaletteSlotKey.BACKGROUND -> p.copy(backgroundHex = clean)
                        PaletteSlotKey.SURFACE -> p.copy(surfaceHex = clean)
                        PaletteSlotKey.CARD -> p.copy(cardHex = clean)
                        PaletteSlotKey.PRIMARY -> p.copy(primaryHex = clean)
                        PaletteSlotKey.SECONDARY -> p.copy(secondaryHex = clean)
                        PaletteSlotKey.ACCENT -> p.copy(accentHex = clean)
                        PaletteSlotKey.TEXT -> p.copy(textHex = clean)
                        PaletteSlotKey.INDICATOR -> p.copy(indicatorHex = clean)
                    }
                    cfg.copy(fullPaletteOverrides = updated)
                }
                is Phase26Action.AutoFixContrast -> {
                    update { cfg ->
                        cfg.copy(
                            fullPaletteOverrides = PaletteHarmonyEngine.autoFixContrast(
                                overrides = cfg.fullPaletteOverrides,
                                fallbackBg = action.fallbackBg,
                                fallbackText = action.fallbackText,
                                fallbackPrimary = action.fallbackPrimary
                            )
                        )
                    }
                    emitMessage("Adjusted palette colors for readable contrast")
                }
                Phase26Action.ResetPalette -> {
                    update { it.copy(fullPaletteOverrides = FullPaletteOverrides(), gradientStyle = GradientStyleConfig(), dynamicHarmonyMode = DynamicHarmonyMode.NATURAL, dynamicPaletteStrength = 0.52f, borderThicknessDp = 1.0f, dividerOpacity = 0.45f, iconTintMode = IconTintMode.ADAPTIVE) }
                    emitMessage("Reset palette & surface styling")
                }
                is Phase26Action.SetGradientStyle -> update { it.copy(gradientStyle = action.gradient.sanitized()) }
                is Phase26Action.SetDynamicHarmonyMode -> update { it.copy(dynamicHarmonyMode = action.mode) }
                is Phase26Action.SetDynamicPaletteStrength -> update { it.copy(dynamicPaletteStrength = sanitizeUnitFloat(action.strength, 0.52f)) }
                is Phase26Action.SetBorderThicknessDp -> update { it.copy(borderThicknessDp = sanitizeBorderThicknessDp(action.dp)) }
                is Phase26Action.SetDividerOpacity -> update { it.copy(dividerOpacity = sanitizeDividerOpacity(action.opacity)) }
                is Phase26Action.SetIconTintMode -> update { it.copy(iconTintMode = action.mode) }

                is Phase26Action.SetBottomBarStyle -> update { it.copy(bottomBarStyle = action.style) }
                is Phase26Action.SetCustomTabLabel -> update { cfg ->
                    val next = cfg.customTabLabels.toMutableMap()
                    val clean = sanitizeTabLabel(action.label)
                    if (clean.isEmpty()) next.remove(action.tab.name) else next[action.tab.name] = clean
                    cfg.copy(customTabLabels = next)
                }
                Phase26Action.ResetCustomTabLabels -> {
                    update { it.copy(customTabLabels = emptyMap()) }
                    emitMessage("Restored default tab labels")
                }
                is Phase26Action.SetNavIconStyle -> update { it.copy(navIconStyle = action.style) }
                is Phase26Action.SetNavIndicatorStyle -> update { it.copy(navIndicatorStyle = action.style) }
                is Phase26Action.SetTabBarHeightDp -> update { it.copy(tabBarHeightDp = sanitizeTabBarHeightDp(action.dp)) }
                is Phase26Action.SetTabBarCornerScale -> update { it.copy(tabBarCornerScale = sanitizeCornerScale(action.scale)) }
                is Phase26Action.SetMiniPlayerDockPosition -> update { it.copy(miniPlayerDockPosition = action.position) }
                is Phase26Action.SetMiniPlayerArtworkShape -> update { it.copy(miniPlayerArtworkShape = action.shape) }
                is Phase26Action.SetMiniPlayerOpacity -> update { it.copy(miniPlayerOpacity = sanitizeUnitFloat(action.opacity, 0.84f).coerceIn(0.45f, 1f)) }
                is Phase26Action.ToggleMiniPlayerButton -> update { cfg ->
                    if (action.button == MiniPlayerButtonKey.PLAY_PAUSE) return@update cfg
                    val next = cfg.miniPlayerButtons.toMutableSet()
                    if (!next.add(action.button.name)) next.remove(action.button.name)
                    cfg.copy(miniPlayerButtons = sanitizeMiniPlayerButtons(next))
                }
                Phase26Action.ResetTabsAndMiniPlayer -> {
                    val d = Phase26StudioConfig()
                    update {
                        it.copy(
                            bottomBarStyle = d.bottomBarStyle,
                            customTabLabels = d.customTabLabels,
                            navIconStyle = d.navIconStyle,
                            navIndicatorStyle = d.navIndicatorStyle,
                            tabBarHeightDp = d.tabBarHeightDp,
                            tabBarCornerScale = d.tabBarCornerScale,
                            miniPlayerDockPosition = d.miniPlayerDockPosition,
                            miniPlayerArtworkShape = d.miniPlayerArtworkShape,
                            miniPlayerOpacity = d.miniPlayerOpacity,
                            miniPlayerButtons = d.miniPlayerButtons
                        )
                    }
                    emitMessage("Reset tab bar & mini-player")
                }

                is Phase26Action.SetHomeHeaderStyle -> update { it.copy(homeHeaderStyle = action.style) }
                is Phase26Action.SetHomeGridColumns -> update { it.copy(homeGridColumns = sanitizeHomeGridColumns(action.columns)) }
                is Phase26Action.SetTracksViewMode -> update { it.copy(tracksViewMode = action.mode) }
                is Phase26Action.SetBrowseViewMode -> update { it.copy(browseViewMode = action.mode) }
                is Phase26Action.SetFastScrollerStyle -> update { it.copy(fastScrollerStyle = action.style) }
                is Phase26Action.SetShowScreenHeaderBanner -> update { it.copy(showScreenHeaderBanner = action.show) }
                is Phase26Action.SetStickyFilterBarEnabled -> update { it.copy(stickyFilterBarEnabled = action.enabled) }
                is Phase26Action.SetPlaylistCoverStyle -> update { it.copy(playlistCoverStyle = action.style) }
                is Phase26Action.SetPlaylistCardSize -> update { it.copy(playlistCardSize = action.size) }
                is Phase26Action.SetPlaylistShowStats -> update { it.copy(playlistShowStats = action.show) }
                is Phase26Action.SetQueueShowArtwork -> update { it.copy(queueShowArtwork = action.show) }
                is Phase26Action.SetQueueShowRemainingTotal -> update { it.copy(queueShowRemainingTotal = action.show) }
                is Phase26Action.SetQueueDensity -> update { it.copy(queueDensity = action.density) }
                is Phase26Action.SetQueueSwipeToRemove -> update { it.copy(queueSwipeToRemoveEnabled = action.enabled) }
                is Phase26Action.SetLyricsBackdropMode -> update { it.copy(lyricsBackdropMode = action.mode) }
                is Phase26Action.SetLyricsActiveGlow -> update { it.copy(lyricsActiveGlowEnabled = action.enabled) }
                is Phase26Action.SetLyricsAutoHideControls -> update { it.copy(lyricsAutoHideControls = action.enabled) }
                is Phase26Action.SetLyricsHighlightStyle -> update { it.copy(lyricsHighlightStyle = action.style) }
                is Phase26Action.SetNpTitleAlignment -> update { it.copy(npTitleAlignment = action.alignment) }
                is Phase26Action.SetNpMarqueeSpeed -> update { it.copy(npMarqueeSpeed = action.speed) }
                is Phase26Action.SetSeekThumbStyle -> update { it.copy(seekThumbStyle = action.style) }
                is Phase26Action.SetSeekTrackThicknessDp -> update { it.copy(seekTrackThicknessDp = sanitizeSeekThicknessDp(action.dp)) }
                is Phase26Action.SetTimeDisplayMode -> update { it.copy(timeDisplayMode = action.mode) }
                is Phase26Action.SetNpShowVolumeSlider -> update { it.copy(npShowVolumeSlider = action.show) }
                is Phase26Action.SetNpArtworkScale -> update { it.copy(npArtworkScale = sanitizeArtworkScale(action.scale)) }
                is Phase26Action.SetNpArtworkCornerDp -> update { it.copy(npArtworkCornerDp = sanitizeArtworkCornerDp(action.dp)) }
                is Phase26Action.SetNpBackdropMode -> update { it.copy(npBackdropMode = action.mode) }
                is Phase26Action.SetNpDoubleTapLeftAction -> update { it.copy(npDoubleTapLeftAction = action.shortcut) }
                is Phase26Action.SetNpDoubleTapCenterAction -> update { it.copy(npDoubleTapCenterAction = action.shortcut) }
                is Phase26Action.SetNpDoubleTapRightAction -> update { it.copy(npDoubleTapRightAction = action.shortcut) }
                is Phase26Action.SetNpSwipeLeftAction -> update { it.copy(npSwipeLeftAction = action.shortcut) }
                is Phase26Action.SetNpSwipeRightAction -> update { it.copy(npSwipeRightAction = action.shortcut) }
                Phase26Action.ResetScreenLayouts -> {
                    val d = Phase26StudioConfig()
                    update {
                        it.copy(
                            homeHeaderStyle = d.homeHeaderStyle,
                            homeGridColumns = d.homeGridColumns,
                            tracksViewMode = d.tracksViewMode,
                            browseViewMode = d.browseViewMode,
                            fastScrollerStyle = d.fastScrollerStyle,
                            showScreenHeaderBanner = d.showScreenHeaderBanner,
                            stickyFilterBarEnabled = d.stickyFilterBarEnabled,
                            playlistCoverStyle = d.playlistCoverStyle,
                            playlistCardSize = d.playlistCardSize,
                            playlistShowStats = d.playlistShowStats,
                            queueShowArtwork = d.queueShowArtwork,
                            queueShowRemainingTotal = d.queueShowRemainingTotal,
                            queueDensity = d.queueDensity,
                            queueSwipeToRemoveEnabled = d.queueSwipeToRemoveEnabled,
                            lyricsBackdropMode = d.lyricsBackdropMode,
                            lyricsActiveGlowEnabled = d.lyricsActiveGlowEnabled,
                            lyricsAutoHideControls = d.lyricsAutoHideControls,
                            lyricsHighlightStyle = d.lyricsHighlightStyle,
                            npTitleAlignment = d.npTitleAlignment,
                            npMarqueeSpeed = d.npMarqueeSpeed,
                            seekThumbStyle = d.seekThumbStyle,
                            seekTrackThicknessDp = d.seekTrackThicknessDp,
                            timeDisplayMode = d.timeDisplayMode,
                            npShowVolumeSlider = d.npShowVolumeSlider,
                            npArtworkScale = d.npArtworkScale,
                            npArtworkCornerDp = d.npArtworkCornerDp,
                            npBackdropMode = d.npBackdropMode,
                            npDoubleTapLeftAction = d.npDoubleTapLeftAction,
                            npDoubleTapCenterAction = d.npDoubleTapCenterAction,
                            npDoubleTapRightAction = d.npDoubleTapRightAction,
                            npSwipeLeftAction = d.npSwipeLeftAction,
                            npSwipeRightAction = d.npSwipeRightAction
                        )
                    }
                    emitMessage("Reset all screen layouts to defaults")
                }
                Phase26Action.ResetAllExtended -> {
                    preferencesRepository.setPhase26Config(Phase26StudioConfig())
                    emitMessage("Reset all extended studio customizations")
                }
            }
        }
    }

    private suspend fun update(transform: (Phase26StudioConfig) -> Phase26StudioConfig) {
        preferencesRepository.updatePhase26Config(transform)
    }
}
