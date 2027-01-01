package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioTrack
import com.example.data.model.BottomBarStyle
import com.example.data.model.BottomNavLabelMode
import com.example.data.model.BottomNavTabKey
import com.example.data.model.DynamicTrackColors
import com.example.data.model.NavIconStyle
import com.example.data.model.NavIndicatorStyle
import com.example.data.model.collectionThemeKeyForAlbum
import com.example.data.model.collectionThemeKeyForPlaylist
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.liquidGlassSurface
import com.example.ui.screens.DriveModeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.util.PaletteHarmonyEngine
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.SonicBloomViewModel

internal data class TopNavItem<T : Any>(
    val key: BottomNavTabKey,
    val route: T,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
internal fun SonicBloomBottomBar(
    viewModel: SonicBloomViewModel,
    libraryState: LibraryUiState,
    dynamicColors: DynamicTrackColors,
    topLevelItems: List<TopNavItem<out Any>>,
    currentDestination: NavDestination?,
    navLabelMode: BottomNavLabelMode,
    showMiniPlayer: Boolean,
    reduceMotion: Boolean,
    sheetSlideEnter: EnterTransition,
    sheetSlideExit: ExitTransition,
    onOpenNowPlaying: () -> Unit,
    onNavigateTopLevel: (Any) -> Unit,
    onOpenQueue: (() -> Unit)? = null
) {
    val ext = libraryState.studioExt
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val barStyle = ext.bottomBarStyle
    val cornerDp = when (barStyle) {
        BottomBarStyle.DOCKED_BAR -> 0f
        BottomBarStyle.COMPACT_STRIP -> 18f * ext.tabBarCornerScale
        else -> 32f * ext.tabBarCornerScale
    }.dp
    val capsuleShape = RoundedCornerShape(cornerDp)
    val basePrimary = MaterialTheme.colorScheme.primary
    val baseContainer = MaterialTheme.colorScheme.primaryContainer
    val effectiveDynamicColors = remember(dynamicColors, libraryState.highContrastEnabled) {
        if (libraryState.highContrastEnabled) DynamicTrackColors() else dynamicColors
    }
    val artAccent = if (!libraryState.highContrastEnabled) effectiveDynamicColors.accentColor else null
    val rawAccentTarget = remember(artAccent, basePrimary, isDark, ext.dynamicHarmonyMode, ext.dynamicPaletteStrength) {
        PaletteHarmonyEngine.harmonizeDynamicAccent(
            basePrimary = basePrimary,
            artAccent = artAccent,
            harmonyMode = ext.dynamicHarmonyMode,
            strength = ext.dynamicPaletteStrength,
            isDark = isDark
        )
    }
    val accent by animateColorAsState(
        targetValue = rawAccentTarget,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 420),
        label = "bottomBarAmbientAccent"
    )
    val activePillBase = if (artAccent != null) {
        lerp(baseContainer, accent, if (isDark) 0.28f else 0.22f)
    } else baseContainer
    val outerHorizontalPadding = when (barStyle) {
        BottomBarStyle.DOCKED_BAR -> 0.dp
        BottomBarStyle.COMPACT_STRIP -> 24.dp
        else -> 16.dp
    }
    val outerBottomPadding = when (barStyle) {
        BottomBarStyle.DOCKED_BAR -> 0.dp
        else -> 10.dp
    }
    val targetBarHeight = when (barStyle) {
        BottomBarStyle.COMPACT_STRIP -> (ext.tabBarHeightDp - 8f).coerceAtLeast(48f)
        else -> ext.tabBarHeightDp
    }.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = showMiniPlayer,
            enter = sheetSlideEnter,
            exit = sheetSlideExit
        ) {
            MiniPlayerHost(
                viewModel = viewModel,
                libraryState = libraryState,
                dynamicColors = effectiveDynamicColors,
                reduceMotion = reduceMotion,
                onOpenNowPlaying = onOpenNowPlaying,
                onOpenQueue = onOpenQueue
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = outerHorizontalPadding, end = outerHorizontalPadding, top = 4.dp, bottom = outerBottomPadding),
            contentAlignment = Alignment.Center
        ) {
            val surfaceModifier = if (barStyle == BottomBarStyle.MINIMAL_ICONS) {
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .then(if (barStyle == BottomBarStyle.DOCKED_BAR) Modifier else Modifier.widthIn(max = 520.dp))
                    .liquidGlassSurface(
                        shape = capsuleShape,
                        isDark = isDark,
                        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        surfaceAlpha = if (barStyle == BottomBarStyle.DOCKED_BAR) (if (isDark) 0.94f else 0.96f) else (if (isDark) 0.80f else 0.86f),
                        accentColor = accent,
                        accentRimAlpha = if (isDark) 0.14f else 0.10f,
                        strokeWidth = ext.borderThicknessDp.dp,
                        glassIntensity = libraryState.glassIntensity
                    )
            }
            Surface(
                shape = capsuleShape,
                color = Color.Transparent,
                shadowElevation = when (barStyle) {
                    BottomBarStyle.MINIMAL_ICONS, BottomBarStyle.DOCKED_BAR -> 0.dp
                    else -> if (isDark) 16.dp else 10.dp
                },
                tonalElevation = 0.dp,
                modifier = surfaceModifier.testTag("custom_bottom_nav_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = targetBarHeight)
                        .padding(horizontal = 6.dp, vertical = if (barStyle == BottomBarStyle.COMPACT_STRIP) 4.dp else 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    topLevelItems.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.hasRoute(item.route::class)
                        } == true
                        val resolvedLabel = ext.customTabLabels[item.key.name]
                            ?.takeIf { it.isNotBlank() }
                            ?: stringResource(item.labelRes)
                        val showLabel = when (navLabelMode) {
                            BottomNavLabelMode.ALWAYS -> barStyle != BottomBarStyle.MINIMAL_ICONS
                            BottomNavLabelMode.SELECTED_ONLY -> selected
                            BottomNavLabelMode.HIDDEN -> false
                        }
                        val pillBg = when {
                            !selected -> Color.Transparent
                            ext.navIndicatorStyle == NavIndicatorStyle.CAPSULE -> activePillBase.copy(alpha = if (isDark) 0.88f else 0.92f)
                            ext.navIndicatorStyle == NavIndicatorStyle.SOFT_GLOW -> accent.copy(alpha = if (isDark) 0.22f else 0.16f)
                            else -> Color.Transparent
                        }
                        val contentTint = if (selected) {
                            accent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val iconVector = when (ext.navIconStyle) {
                            NavIconStyle.OUTLINED -> item.unselectedIcon
                            NavIconStyle.FILLED, NavIconStyle.ROUNDED -> if (selected) item.selectedIcon else item.unselectedIcon
                            NavIconStyle.MINIMAL -> if (selected) item.selectedIcon else item.unselectedIcon
                        }
                        val iconSizeDp = when (ext.navIconStyle) {
                            NavIconStyle.MINIMAL -> 19.dp
                            NavIconStyle.ROUNDED -> 23.dp
                            else -> 21.dp
                        }
                        val interactionSource = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(pillBg)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true),
                                    onClick = { onNavigateTopLevel(item.route) }
                                )
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag(item.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = resolvedLabel,
                                tint = contentTint,
                                modifier = Modifier.size(iconSizeDp)
                            )
                            if (showLabel) {
                                Text(
                                    text = resolvedLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = contentTint,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            if (selected && ext.navIndicatorStyle == NavIndicatorStyle.UNDERLINE) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .width(20.dp)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            } else if (selected && ext.navIndicatorStyle == NavIndicatorStyle.DOT) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SonicBloomNavRail(
    topLevelItems: List<TopNavItem<out Any>>,
    currentDestination: NavDestination?,
    navLabelMode: BottomNavLabelMode,
    onNavigateTopLevel: (Any) -> Unit,
    dynamicColors: DynamicTrackColors = DynamicTrackColors(),
    highContrastEnabled: Boolean = false,
    reduceMotion: Boolean = false
) {
    val ext = com.example.ui.theme.LocalStudioExt.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val basePrimary = MaterialTheme.colorScheme.primary
    val baseContainer = MaterialTheme.colorScheme.primaryContainer
    val artAccent = if (!highContrastEnabled) dynamicColors.accentColor else null
    val rawAccent = remember(artAccent, basePrimary, isDark, ext.dynamicHarmonyMode, ext.dynamicPaletteStrength) {
        PaletteHarmonyEngine.harmonizeDynamicAccent(
            basePrimary = basePrimary,
            artAccent = artAccent,
            harmonyMode = ext.dynamicHarmonyMode,
            strength = ext.dynamicPaletteStrength,
            isDark = isDark
        )
    }
    val accent by animateColorAsState(
        targetValue = rawAccent,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 420),
        label = "navRailAmbientAccent"
    )
    val indicatorTint = if (artAccent != null) {
        lerp(baseContainer, accent, if (isDark) 0.28f else 0.22f)
    } else baseContainer
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxHeight()
    ) {
        topLevelItems.forEach { item ->
            val selected = currentDestination?.hierarchy?.any {
                it.hasRoute(item.route::class)
            } == true
            val resolvedLabel = ext.customTabLabels[item.key.name]
                ?.takeIf { it.isNotBlank() }
                ?: stringResource(item.labelRes)
            val showLabel = navLabelMode != BottomNavLabelMode.HIDDEN
            val iconVector = when (ext.navIconStyle) {
                NavIconStyle.OUTLINED -> item.unselectedIcon
                NavIconStyle.FILLED, NavIconStyle.ROUNDED, NavIconStyle.MINIMAL ->
                    if (selected) item.selectedIcon else item.unselectedIcon
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigateTopLevel(item.route) },
                alwaysShowLabel = navLabelMode == BottomNavLabelMode.ALWAYS,
                icon = {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = resolvedLabel
                    )
                },
                label = if (showLabel) {
                    {
                        Text(
                            text = resolvedLabel,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else null,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = accent,
                    selectedTextColor = accent,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = indicatorTint
                ),
                modifier = Modifier.testTag(item.testTag)
            )
        }
    }
}

@Composable
internal fun MiniPlayerHost(
    viewModel: SonicBloomViewModel,
    libraryState: LibraryUiState,
    dynamicColors: DynamicTrackColors,
    reduceMotion: Boolean,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenQueue: (() -> Unit)? = null
) {
    val miniPlayerState by viewModel.miniPlayerState.collectAsStateWithLifecycle()
    MiniPlayerBar(
        miniPlayerState = miniPlayerState,
        onOpenNowPlaying = onOpenNowPlaying,
        onTogglePlayPause = viewModel::togglePlayPause,
        onSkipNext = viewModel::skipNext,
        onToggleFavorite = viewModel::toggleFavorite,
        dynamicColors = dynamicColors,
        onSkipPrevious = viewModel::skipPrevious,
        onSeekTo = viewModel::seekTo,
        onSeekRelative = viewModel::seekRelative,
        reduceMotion = reduceMotion,
        style = libraryState.miniPlayerStyle,
        showProgressBar = libraryState.miniPlayerShowProgress,
        showFavoriteAction = libraryState.miniPlayerShowFavorite,
        swipeAction = libraryState.miniPlayerSwipeAction,
        seekBackSeconds = libraryState.seekBackSeconds,
        seekForwardSeconds = libraryState.seekForwardSeconds,
        dockPosition = libraryState.studioExt.miniPlayerDockPosition,
        artworkShapeStyle = libraryState.studioExt.miniPlayerArtworkShape,
        glassOpacityOverride = libraryState.studioExt.miniPlayerOpacity,
        visibleButtons = libraryState.studioExt.miniPlayerButtons,
        onOpenQueue = onOpenQueue,
        modifier = modifier
    )
}

@Composable
internal fun NowPlayingHost(
    viewModel: SonicBloomViewModel,
    libraryState: LibraryUiState,
    dynamicColors: DynamicTrackColors,
    keepScreenOnNowPlaying: Boolean,
    artworkStageMode: ArtworkStageMode,
    reduceMotion: Boolean,
    onClose: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSpeedDialog: () -> Unit,
    onOpenQueue: () -> Unit,
    onMoreOptions: (AudioTrack) -> Unit,
    onImportLyricsFile: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenLyricsStudio: () -> Unit,
    onOpenSavedAbLoops: (() -> Unit)? = null,
    onOpenSignalChain: (() -> Unit)? = null,
    onOpenBedsideClock: (() -> Unit)? = null
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val currentTrackLyrics by viewModel.currentTrackLyrics.collectAsStateWithLifecycle()
    val currentWaveform by viewModel.currentWaveform.collectAsStateWithLifecycle()
    val liveAudioMeter by viewModel.liveAudioMeter.collectAsStateWithLifecycle()
    val currentTrackBookmarks by viewModel.currentTrackBookmarks.collectAsStateWithLifecycle()
    val crossfadePreview by viewModel.crossfadePreview.collectAsStateWithLifecycle()
    val activePlaylistContextId by viewModel.activePlaylistContextId.collectAsStateWithLifecycle()
    val activeOverrideLabel = remember(
        libraryState.collectionThemeOverridesEnabled,
        libraryState.collectionThemeOverrides,
        activePlaylistContextId,
        playbackState.currentTrack?.id
    ) {
        if (!libraryState.collectionThemeOverridesEnabled) return@remember null
        val playlistPreset = activePlaylistContextId?.let { pid ->
            libraryState.collectionThemeOverrides[collectionThemeKeyForPlaylist(pid)]
        }
        val albumPreset = playbackState.currentTrack?.let { t ->
            libraryState.collectionThemeOverrides[collectionThemeKeyForAlbum(t.album, t.artist)]
        }
        when {
            !playlistPreset.isNullOrBlank() -> "Playlist Theme • $playlistPreset"
            !albumPreset.isNullOrBlank() -> "Album Theme • $albumPreset"
            else -> null
        }
    }
    NowPlayingScreen(
        playbackState = playbackState,
        onClose = onClose,
        onTogglePlayPause = viewModel::togglePlayPause,
        onSeekTo = viewModel::seekTo,
        onSeekRelative = viewModel::seekRelative,
        onSkipNext = viewModel::skipNext,
        onSkipPrevious = viewModel::skipPrevious,
        onToggleShuffle = viewModel::toggleShuffle,
        onCycleRepeat = viewModel::cycleRepeatMode,
        onToggleFavorite = viewModel::toggleFavorite,
        onOpenEqualizer = onOpenEqualizer,
        onOpenSleepTimer = onOpenSleepTimer,
        onOpenSpeedDialog = onOpenSpeedDialog,
        onOpenQueue = onOpenQueue,
        onMoreOptions = onMoreOptions,
        onClearError = viewModel::clearPlaybackError,
        dynamicColors = dynamicColors,
        trackLyrics = currentTrackLyrics,
        onImportLyricsFile = onImportLyricsFile,
        onClearLyrics = viewModel::clearLyricsForCurrentTrack,
        waveform = currentWaveform,
        onAbLoopClick = viewModel::onAbLoopClick,
        onClearAbLoop = viewModel::clearAbLoop,
        keepScreenOn = keepScreenOnNowPlaying,
        onToggleKeepScreenOn = {
            viewModel.setKeepScreenOnNowPlaying(!keepScreenOnNowPlaying)
        },
        onOpenDriveMode = onOpenDriveMode,
        onNudgeLyricsOffset = viewModel::nudgeLyricsOffset,
        onResetLyricsOffset = viewModel::resetLyricsOffset,
        onJumpToQueueIndex = viewModel::jumpToQueueIndex,
        artworkStageMode = artworkStageMode,
        onSelectArtworkStageMode = viewModel::setArtworkStageMode,
        liveAudioMeter = liveAudioMeter,
        bookmarkCount = currentTrackBookmarks.size,
        onOpenBookmarks = onOpenBookmarks,
        onOpenLyricsStudio = onOpenLyricsStudio,
        onStartOver = viewModel::restartTrackFromBeginning,
        onDismissResumePrompt = viewModel::dismissResumePrompt,
        reduceMotion = reduceMotion,
        crossfadePreview = crossfadePreview,
        ambientGlowIntensity = libraryState.ambientGlowIntensity,
        seekBarStyle = libraryState.seekBarStyle,
        visualizerStyle = libraryState.visualizerStyle,
        lyricsStyling = libraryState.lyricsStyling,
        seekBackSeconds = libraryState.seekBackSeconds,
        seekForwardSeconds = libraryState.seekForwardSeconds,
        artworkSwipeEnabled = libraryState.nowPlayingArtworkSwipeEnabled,
        doubleTapSeekEnabled = libraryState.nowPlayingDoubleTapSeekEnabled,
        bookmarks = currentTrackBookmarks,
        activeThemeOverrideLabel = activeOverrideLabel,
        savedLoopCount = playbackState.currentTrack?.id?.let { libraryState.savedAbLoops[it]?.size } ?: 0,
        onOpenSavedAbLoops = onOpenSavedAbLoops,
        onShareLyricQuote = { quote ->
            playbackState.currentTrack?.let { current ->
                val accentInt = dynamicColors.accentColor?.toArgb() ?: android.graphics.Color.rgb(255, 128, 96)
                viewModel.shareLyricQuoteCard(quote, current.title, current.artist, accentInt)
            }
        },
        onOpenSignalChain = onOpenSignalChain,
        onOpenBedsideClock = onOpenBedsideClock,
        preampGainDb = playbackState.preampGainDb,
        onAutoTrimPreamp = viewModel::autoTrimPreampForClipping
    )
}

@Composable
internal fun DriveModeHost(
    viewModel: SonicBloomViewModel,
    onClose: () -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    DriveModeScreen(
        playbackState = playbackState,
        onClose = onClose,
        onTogglePlayPause = viewModel::togglePlayPause,
        onSkipPrevious = viewModel::skipPrevious,
        onSkipNext = viewModel::skipNext,
        onToggleFavorite = viewModel::toggleFavorite,
        onSeekRelative = viewModel::seekRelative,
        playlists = libraryState.playlists,
        onPlayFavorites = {
            if (libraryState.favoriteTracks.isNotEmpty()) {
                viewModel.playTracks(libraryState.favoriteTracks, 0)
            }
        },
        onSelectPlaylist = { playlist ->
            val tracks = viewModel.getTracksForPlaylist(playlist.id)
            if (tracks.isNotEmpty()) {
                viewModel.playTracksFromPlaylist(playlist.id, tracks, 0)
            }
        }
    )
}
