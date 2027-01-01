package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.FastScrollerStyle
import com.example.data.model.HomeHeaderStyle
import com.example.data.model.LibraryViewMode
import com.example.data.model.LyricsBackdropMode
import com.example.data.model.LyricsHighlightStyle
import com.example.data.model.MarqueeSpeed
import com.example.data.model.NpBackdropMode
import com.example.data.model.NpGestureShortcut
import com.example.data.model.NpTitleAlignment
import com.example.data.model.PlaylistCardSize
import com.example.data.model.PlaylistCoverStyle
import com.example.data.model.QueueDensity
import com.example.data.model.SeekThumbStyle
import com.example.data.model.TimeDisplayMode
import com.example.ui.theme.LocalHapticStrength
import com.example.ui.theme.StudioHapticKind
import com.example.ui.theme.performStudioHaptic
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.Phase26Action

@Composable
internal fun StudioScreenLayoutsCard(
    libraryState: LibraryUiState,
    onAction: (Phase26Action) -> Unit,
    initiallyExpanded: Boolean = false,
    onOpenStudio: (() -> Unit)? = null,
    onOpenCustomizeHome: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = libraryState.studioExt
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = LocalHapticFeedback.current
    val hapticStrength = LocalHapticStrength.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val cardShape = RoundedCornerShape((18f * libraryState.cornerScale).dp)

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_screen_layouts_card")
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDark,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDark) 0.58f else 0.84f,
                strokeWidth = ext.borderThicknessDp.dp,
                glassIntensity = libraryState.glassIntensity
            )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Phase25SectionHeader(
                title = "Per-Screen Layouts & Player Details",
                subtitle = "Home • Tracks • Browse • Playlists • Queue • Lyrics • Now Playing",
                expanded = expanded,
                resetTestTag = "reset_screen_layouts_button",
                onToggle = { expanded = !expanded },
                onReset = {
                    performStudioHaptic(haptics, hapticStrength, StudioHapticKind.CONFIRM)
                    onAction(Phase26Action.ResetScreenLayouts)
                }
            )

            if (onOpenStudio != null) {
                OutlinedButton(
                    onClick = onOpenStudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_screens_studio_button")
                ) {
                    Text("Open Full Screen Layout Studio")
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // HOME
                    Text("HOME SCREEN", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    ChipRowGroup("Header style", HomeHeaderStyle.entries, ext.homeHeaderStyle, { it.displayName }, "home_header_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetHomeHeaderStyle(it))
                    }
                    StudioSliderRow(
                        label = "Home grid columns",
                        valueLabel = "${ext.homeGridColumns} col",
                        value = ext.homeGridColumns.toFloat(),
                        valueRange = 1f..3f,
                        steps = 1,
                        testTag = "home_grid_cols_slider",
                        onValueChange = { onAction(Phase26Action.SetHomeGridColumns(it.toInt())) }
                    )
                    if (onOpenCustomizeHome != null) {
                        OutlinedButton(
                            onClick = onOpenCustomizeHome,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_inline_customize_home_btn")
                        ) {
                            Text("Reorder & Toggle Home Sections")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    // TRACKS & BROWSE
                    Text("TRACKS & BROWSE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    ChipRowGroup("Tracks view mode", LibraryViewMode.entries, ext.tracksViewMode, { it.displayName }, "tracks_view_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetTracksViewMode(it))
                    }
                    ChipRowGroup("Browse view mode", LibraryViewMode.entries, ext.browseViewMode, { it.displayName }, "browse_view_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetBrowseViewMode(it))
                    }
                    ChipRowGroup("Alphabet fast-scroller", FastScrollerStyle.entries, ext.fastScrollerStyle, { it.displayName }, "fast_scroller_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetFastScrollerStyle(it))
                    }
                    LayoutToggleRow("Screen header artwork banner", ext.showScreenHeaderBanner, "screen_banner_switch") {
                        onAction(Phase26Action.SetShowScreenHeaderBanner(it))
                    }
                    LayoutToggleRow("Sticky filter bar on scroll", ext.stickyFilterBarEnabled, "sticky_filter_switch") {
                        onAction(Phase26Action.SetStickyFilterBarEnabled(it))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    // PLAYLISTS
                    Text("PLAYLISTS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    ChipRowGroup("Cover style", PlaylistCoverStyle.entries, ext.playlistCoverStyle, { it.displayName }, "playlist_cover_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetPlaylistCoverStyle(it))
                    }
                    ChipRowGroup("Card size", PlaylistCardSize.entries, ext.playlistCardSize, { it.displayName }, "playlist_size_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetPlaylistCardSize(it))
                    }
                    LayoutToggleRow("Show track count & duration stats", ext.playlistShowStats, "playlist_stats_switch") {
                        onAction(Phase26Action.SetPlaylistShowStats(it))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    // QUEUE
                    Text("QUEUE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    ChipRowGroup("Queue row density", QueueDensity.entries, ext.queueDensity, { it.displayName }, "queue_density_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetQueueDensity(it))
                    }
                    LayoutToggleRow("Show up-next album art", ext.queueShowArtwork, "queue_art_switch") {
                        onAction(Phase26Action.SetQueueShowArtwork(it))
                    }
                    LayoutToggleRow("Show total remaining duration", ext.queueShowRemainingTotal, "queue_remaining_switch") {
                        onAction(Phase26Action.SetQueueShowRemainingTotal(it))
                    }
                    LayoutToggleRow("Swipe row to remove", ext.queueSwipeToRemoveEnabled, "queue_swipe_remove_switch") {
                        onAction(Phase26Action.SetQueueSwipeToRemove(it))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    // LYRICS
                    Text("LYRICS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    ChipRowGroup("Lyrics backdrop", LyricsBackdropMode.entries, ext.lyricsBackdropMode, { it.displayName }, "lyrics_backdrop_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetLyricsBackdropMode(it))
                    }
                    ChipRowGroup("Active line highlight", LyricsHighlightStyle.entries, ext.lyricsHighlightStyle, { it.displayName }, "lyrics_highlight_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetLyricsHighlightStyle(it))
                    }
                    LayoutToggleRow("Glow & scale active line", ext.lyricsActiveGlowEnabled, "lyrics_glow_switch") {
                        onAction(Phase26Action.SetLyricsActiveGlow(it))
                    }
                    LayoutToggleRow("Auto-hide lyrics controls", ext.lyricsAutoHideControls, "lyrics_autohide_switch") {
                        onAction(Phase26Action.SetLyricsAutoHideControls(it))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    // NOW PLAYING DEEP CONTROLS
                    Text("NOW PLAYING EXTRAS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    ChipRowGroup("Player backdrop", NpBackdropMode.entries, ext.npBackdropMode, { it.displayName }, "np_backdrop_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNpBackdropMode(it))
                    }
                    ChipRowGroup("Title & artist alignment", NpTitleAlignment.entries, ext.npTitleAlignment, { it.displayName }, "np_title_align_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNpTitleAlignment(it))
                    }
                    ChipRowGroup("Title marquee speed", MarqueeSpeed.entries, ext.npMarqueeSpeed, { it.displayName }, "np_marquee_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNpMarqueeSpeed(it))
                    }
                    ChipRowGroup("Seekbar thumb style", SeekThumbStyle.entries, ext.seekThumbStyle, { it.displayName }, "seek_thumb_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetSeekThumbStyle(it))
                    }
                    StudioSliderRow(
                        label = "Seekbar thickness",
                        valueLabel = "${ext.seekTrackThicknessDp.toInt()} dp",
                        value = ext.seekTrackThicknessDp,
                        valueRange = 2f..10f,
                        testTag = "seek_thickness_slider",
                        onValueChange = { onAction(Phase26Action.SetSeekTrackThicknessDp(it)) }
                    )
                    ChipRowGroup("Duration readout", TimeDisplayMode.entries, ext.timeDisplayMode, { it.displayName }, "time_mode_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetTimeDisplayMode(it))
                    }
                    LayoutToggleRow("Show inline volume slider", ext.npShowVolumeSlider, "np_volume_slider_switch") {
                        onAction(Phase26Action.SetNpShowVolumeSlider(it))
                    }
                    StudioSliderRow(
                        label = "Artwork scale",
                        valueLabel = "${(ext.npArtworkScale * 100).toInt()}%",
                        value = ext.npArtworkScale,
                        valueRange = 0.70f..1.05f,
                        testTag = "np_art_scale_slider",
                        onValueChange = { onAction(Phase26Action.SetNpArtworkScale(it)) }
                    )
                    StudioSliderRow(
                        label = "Artwork corner radius",
                        valueLabel = "${ext.npArtworkCornerDp.toInt()} dp",
                        value = ext.npArtworkCornerDp,
                        valueRange = 0f..40f,
                        testTag = "np_art_corner_slider",
                        onValueChange = { onAction(Phase26Action.SetNpArtworkCornerDp(it)) }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ext.dividerOpacity))

                    // NOW PLAYING GESTURE SHORTCUTS
                    Text("NOW PLAYING GESTURES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Double-tap left, center, or right on the artwork, or swipe horizontally for quick actions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ChipRowGroup("Double-tap left", NpGestureShortcut.entries, ext.npDoubleTapLeftAction, { it.displayName }, "np_dt_left_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNpDoubleTapLeftAction(it))
                    }
                    ChipRowGroup("Double-tap center", NpGestureShortcut.entries, ext.npDoubleTapCenterAction, { it.displayName }, "np_dt_center_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNpDoubleTapCenterAction(it))
                    }
                    ChipRowGroup("Double-tap right", NpGestureShortcut.entries, ext.npDoubleTapRightAction, { it.displayName }, "np_dt_right_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNpDoubleTapRightAction(it))
                    }
                    ChipRowGroup("Swipe left", NpGestureShortcut.entries, ext.npSwipeLeftAction, { it.displayName }, "np_swipe_left_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNpSwipeLeftAction(it))
                    }
                    ChipRowGroup("Swipe right", NpGestureShortcut.entries, ext.npSwipeRightAction, { it.displayName }, "np_swipe_right_chip") {
                        performStudioHaptic(haptics, hapticStrength)
                        onAction(Phase26Action.SetNpSwipeRightAction(it))
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
