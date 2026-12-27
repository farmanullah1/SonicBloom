package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.AudioTrack
import com.example.data.model.GenreSummary
import com.example.playback.PlaybackUiState
import com.example.ui.screens.BrowseAlbumsTab
import com.example.ui.screens.BrowseArtistsTab
import com.example.ui.screens.BrowseGenresTab
import com.example.ui.screens.HeroStudioBanner
import com.example.ui.screens.NowPlayingHeaderBar
import com.example.ui.screens.RecentTrackCard
import com.example.ui.screens.TracksFilterAndHeaderBar
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.theme.SunYellowDark
import com.example.ui.viewmodel.LibraryUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase20DetailAndPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val flacTrack = AudioTrack(
        id = "t-flac",
        contentUri = "content://media/external/audio/media/1",
        title = "Glass Horizon",
        artist = "Solaris",
        album = "Morning Dew",
        albumId = 10L,
        durationMs = 240_000L,
        albumArtUri = null,
        folderName = "Studio",
        mimeType = "audio/flac",
        bitrateKbps = 1411,
        sizeBytes = 32_000_000L,
        dateAddedSec = 1_700_000_000L,
        resumePositionMs = 0L,
        relativeFolderPath = "/Music/Studio"
    )

    private val mp3Track = AudioTrack(
        id = "t-mp3",
        contentUri = "content://media/external/audio/media/2",
        title = "Amber Drift",
        artist = "Kairo",
        album = "Sunlit Sessions",
        albumId = 11L,
        durationMs = 180_000L,
        albumArtUri = null,
        folderName = "Downloads",
        mimeType = "audio/mpeg",
        bitrateKbps = 320,
        sizeBytes = 7_200_000L,
        dateAddedSec = 1_700_000_100L,
        resumePositionMs = 0L,
        relativeFolderPath = "/Music/Downloads"
    )

    @Test
    fun heroBannerDisplaysLiveDotLosslessBadgeAndRuntime() {
        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                SonicBloomTheme(darkTheme = false) {
                    HeroStudioBanner(
                        trackCount = 12,
                        albumCount = 4,
                        onShuffleAll = {},
                        totalDurationMs = 3_900_000L,
                        losslessCount = 5,
                        isPlaying = true
                    )
                }
            }
        }

        composeRule.onNodeWithTag("hero_live_dot").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_lossless_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_shuffle_button").assertIsDisplayed()
        composeRule.onNodeWithText("5 lossless", substring = true).assertIsDisplayed()
    }

    @Test
    fun recentTrackCardDisplaysCodecBadgeAndTracksSummaryPill() {
        val state = LibraryUiState(
            allTracks = listOf(flacTrack, mp3Track),
            filteredTracks = listOf(flacTrack, mp3Track)
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                SonicBloomTheme(darkTheme = true) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        RecentTrackCard(
                            track = flacTrack,
                            isCurrent = true,
                            onClick = {}
                        )
                        TracksFilterAndHeaderBar(
                            libraryState = state,
                            isSelectionMode = false,
                            onSearchQueryChange = {},
                            onFilterOptionChange = {},
                            onSortOptionChange = {},
                            onToggleSortDirection = {},
                            onToggleSelectMode = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("FLAC").assertIsDisplayed()
        composeRule.onNodeWithTag("tracks_summary_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("tracks_summary_pill").assertTextContains("2", substring = true)
    }

    @Test
    fun browseTabsRenderLiquidGlassCardsWithYearOverlayInLightMode() {
        val state = LibraryUiState(
            albums = listOf(
                AlbumSummary(
                    key = "a1",
                    title = "Morning Dew",
                    artist = "Solaris",
                    albumArtUri = null,
                    trackCount = 8,
                    totalDurationMs = 1_800_000L,
                    year = 2026
                )
            ),
            artists = listOf(
                ArtistSummary(
                    name = "Solaris",
                    trackCount = 8,
                    albumCount = 1,
                    coverArtUri = null
                )
            ),
            genres = listOf(
                GenreSummary(
                    name = "Ambient",
                    trackCount = 8,
                    totalDurationMs = 1_800_000L,
                    coverArtUri = null
                )
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                SonicBloomTheme(darkTheme = false) {
                    BrowseAlbumsTab(
                        libraryState = state,
                        useTwoPane = false,
                        effectiveSelection = null,
                        onSelectPane = {},
                        onOpenAlbum = {},
                        onResetMinDuration = {},
                        onClearExcludedFolders = {},
                        bottomOverlayPadding = 0.dp,
                        emptyModifier = Modifier
                    )
                }
            }
        }

        composeRule.onNodeWithTag("album_card_Morning Dew").assertIsDisplayed()
        composeRule.onNodeWithText("2026").assertIsDisplayed()
    }

    @Test
    fun browseArtistsAndGenresRenderInDarkMode() {
        val state = LibraryUiState(
            artists = listOf(
                ArtistSummary(
                    name = "Solaris",
                    trackCount = 8,
                    albumCount = 1,
                    coverArtUri = null
                )
            ),
            genres = listOf(
                GenreSummary(
                    name = "Ambient",
                    trackCount = 8,
                    totalDurationMs = 1_800_000L,
                    coverArtUri = null
                )
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                SonicBloomTheme(darkTheme = true) {
                    Column {
                        BrowseArtistsTab(
                            libraryState = state,
                            useTwoPane = false,
                            effectiveSelection = null,
                            onSelectPane = {},
                            onOpenArtist = {},
                            onResetMinDuration = {},
                            onClearExcludedFolders = {},
                            bottomOverlayPadding = 0.dp,
                            emptyModifier = Modifier
                        )
                        BrowseGenresTab(
                            libraryState = state,
                            useTwoPane = false,
                            effectiveSelection = null,
                            onSelectPane = {},
                            onOpenGenre = {},
                            onResetMinDuration = {},
                            onClearExcludedFolders = {},
                            bottomOverlayPadding = 0.dp,
                            emptyModifier = Modifier
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("artist_card_Solaris").assertIsDisplayed()
        composeRule.onNodeWithTag("genre_card_Ambient").assertIsDisplayed()
    }

    @Test
    fun nowPlayingHeaderShowsQualityPillAndLiquidGlassActionCapsule() {
        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                SonicBloomTheme(darkTheme = false) {
                    NowPlayingHeaderBar(
                        track = flacTrack,
                        playbackState = PlaybackUiState(currentTrack = flacTrack, isPlaying = true),
                        animatedAccent = SunYellowDark,
                        isTwoPaneMode = false,
                        isFullBleedStage = false,
                        keepScreenOn = false,
                        showLyrics = false,
                        reduceMotion = true,
                        headerGestureModifier = Modifier,
                        onClose = {},
                        onToggleKeepScreenOn = {},
                        onToggleFullBleed = {},
                        onExitFullBleed = {},
                        onToggleLyrics = {},
                        onMoreOptions = {},
                        onClearError = {},
                        onSkipNext = {},
                        onOpenBedsideClock = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("np_quality_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("np_quality_pill").assertTextContains("FLAC", substring = true)
        composeRule.onNodeWithTag("np_header_actions_capsule").assertIsDisplayed()
        composeRule.onNodeWithTag("np_bedside_clock_button").assertIsDisplayed()
        composeRule.onNodeWithTag("np_keep_screen_on_button").assertIsDisplayed()
        composeRule.onNodeWithTag("np_fullscreen_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("now_playing_lyrics_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("now_playing_more").assertIsDisplayed()
    }
}
