package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.AlbumSummary
import com.example.data.model.AudioTrack
import com.example.data.model.BatchReplayGainProgress
import com.example.data.model.EqualizerState
import com.example.data.model.TrackBookmark
import com.example.playback.PlaybackServiceEngineHelper
import com.example.playback.StereoBalanceAudioProcessor
import com.example.ui.components.BatchReplayGainSheet
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.TracksScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.viewmodel.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class Phase22UpgradeSuiteTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(id: String, title: String, album: String = "Midnight", artist: String = "Nova", durationMs: Long = 210_000L) =
        AudioTrack(
            id = id,
            title = title,
            artist = artist,
            album = album,
            albumId = 1L,
            durationMs = durationMs,
            contentUri = "content://media/$id",
            albumArtUri = null,
            folderName = "Music",
            mimeType = "audio/flac",
            sizeBytes = 5_000_000L,
            bitrateKbps = 1411,
            dateAddedSec = 100L
        )

    @Test
    fun backupCodecV5_roundTripsPhase22FieldsAndAcceptsLegacyV1ToV4() {
        val snapshot = LibraryBackupCodec.buildSnapshot(
            favorites = emptyList(),
            playlists = emptyList(),
            playHistory = emptyList(),
            bookmarks = emptyList(),
            overrides = emptyList(),
            lyrics = emptyList(),
            eqPresets = emptyList(),
            crossfadeCurvePreset = "SMOOTH_S_CURVE",
            fadeOnPauseEnabled = false,
            tubeWarmthStrength = 0.42f,
            roomAmbienceStrength = 0.28f,
            albumTags = mapOf("Midnight||Nova" to listOf("Late Night", "Reference")),
            historyTimestamps = mapOf("t1" to 1_700_000_000_000L),
            silenceAwareTransitionsEnabled = true
        )
        assertEquals(7, snapshot.schemaVersion)
        val decoded = LibraryBackupCodec.decode(LibraryBackupCodec.encode(snapshot)).getOrThrow()
        assertEquals("SMOOTH_S_CURVE", decoded.crossfadeCurvePreset)
        assertEquals(false, decoded.fadeOnPauseEnabled)
        assertEquals(0.42f, decoded.tubeWarmthStrength!!, 0.001f)
        assertEquals(0.28f, decoded.roomAmbienceStrength!!, 0.001f)
        assertEquals(listOf("Late Night", "Reference"), decoded.albumTags["Midnight||Nova"])
        assertEquals(1_700_000_000_000L, decoded.historyTimestamps["t1"])
        assertEquals(true, decoded.silenceAwareTransitionsEnabled)

        for (legacyVersion in 1..4) {
            val legacyJson = """{"schemaVersion":$legacyVersion,"favoriteTrackIds":["t_old"]}"""
            val parsed = LibraryBackupCodec.decode(legacyJson).getOrThrow()
            assertEquals(legacyVersion, parsed.schemaVersion)
            assertEquals(listOf("t_old"), parsed.favoriteTrackIds)
            assertNull(parsed.crossfadeCurvePreset)
            assertNull(parsed.silenceAwareTransitionsEnabled)
            assertTrue(parsed.albumTags.isEmpty())
        }
    }

    @Test
    fun silenceAwareAdvance_respectsThresholdsAndDuration() {
        // Silent tail within window triggers advance
        assertTrue(
            PlaybackServiceEngineHelper.shouldTriggerSilenceAwareAdvance(
                enabled = true,
                remainingMs = 1_800L,
                durationMs = 180_000L,
                peakLinear = 0.005f,
                leftLevel = 0.004f,
                rightLevel = 0.005f
            )
        )
        // Disabled toggle blocks advance
        assertFalse(
            PlaybackServiceEngineHelper.shouldTriggerSilenceAwareAdvance(
                enabled = false,
                remainingMs = 1_800L,
                durationMs = 180_000L,
                peakLinear = 0.002f,
                leftLevel = 0.002f,
                rightLevel = 0.002f
            )
        )
        // Loud coda blocks advance
        assertFalse(
            PlaybackServiceEngineHelper.shouldTriggerSilenceAwareAdvance(
                enabled = true,
                remainingMs = 1_800L,
                durationMs = 180_000L,
                peakLinear = 0.25f,
                leftLevel = 0.14f,
                rightLevel = 0.12f
            )
        )
        // Very short track or far from end blocks advance
        assertFalse(
            PlaybackServiceEngineHelper.shouldTriggerSilenceAwareAdvance(
                enabled = true,
                remainingMs = 1_800L,
                durationMs = 10_000L,
                peakLinear = 0.001f,
                leftLevel = 0.001f,
                rightLevel = 0.001f
            )
        )
        assertFalse(
            PlaybackServiceEngineHelper.shouldTriggerSilenceAwareAdvance(
                enabled = true,
                remainingMs = 8_000L,
                durationMs = 180_000L,
                peakLinear = 0.001f,
                leftLevel = 0.001f,
                rightLevel = 0.001f
            )
        )
    }

    @Test
    fun stereoProcessor_compareBypassIsNonDestructive() {
        val processor = StereoBalanceAudioProcessor()
        processor.setDspEqEnabled(true)
        val bands = List(10) { idx -> if (idx == 0) 600 else 0 }
        processor.setDspBandLevelsMb(bands)
        assertFalse(processor.isCompareBypassActive())

        processor.setCompareBypassActive(true)
        assertTrue(processor.isCompareBypassActive())
        assertTrue(processor.isDspEqEnabled())
        assertEquals(600, processor.getDspBandLevelsMb()[0])

        processor.setCompareBypassActive(false)
        assertFalse(processor.isCompareBypassActive())
        assertEquals(600, processor.getDspBandLevelsMb()[0])
    }

    @Test
    fun equalizerSheet_abCompareToggleShowsRawBannerAndFiresCallback() {
        var toggled = 0
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                EqualizerBottomSheet(
                    equalizerState = EqualizerState(isEnabled = true),
                    presets = listOf("Flat", "Bass Boost"),
                    onDismiss = {},
                    onToggleEnabled = {},
                    onSelectPreset = {},
                    onBandLevelChange = { _, _ -> },
                    onBassBoostChange = {},
                    compareBypassActive = true,
                    onToggleCompareBypass = { toggled++ }
                )
            }
        }
        composeRule.onNodeWithTag("eq_ab_compare_button").assertIsDisplayed()
        composeRule.onNodeWithTag("eq_ab_raw_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("eq_ab_compare_button").performClick()
        assertEquals(1, toggled)
    }

    @Test
    fun batchReplayGainSheet_rendersLiveProgressAndCancels() {
        var cancelled = false
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                BatchReplayGainSheet(
                    progress = BatchReplayGainProgress(
                        isScanning = true,
                        completed = 4,
                        total = 10,
                        updatedCount = 4,
                        currentTrackTitle = "Solar Drift"
                    ),
                    totalLibraryTracks = 10,
                    onStartScan = {},
                    onCancelScan = { cancelled = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Solar Drift").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_replaygain_cancel").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun browseAndTracksScreens_filterByAlbumMoodTag() {
        val albumA = AlbumSummary(key = "Midnight||Nova", title = "Midnight", artist = "Nova", albumArtUri = null, trackCount = 1, totalDurationMs = 210_000L)
        val albumB = AlbumSummary(key = "Daybreak||Sol", title = "Daybreak", artist = "Sol", albumArtUri = null, trackCount = 1, totalDurationMs = 190_000L)
        val trackA = sampleTrack("t1", "Night Pulse", album = "Midnight", artist = "Nova")
        val trackB = sampleTrack("t2", "Morning Sky", album = "Daybreak", artist = "Sol")
        var selectedTag: String? = "Late Night"

        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                TracksScreen(
                    libraryState = LibraryUiState(
                        allTracks = listOf(trackA, trackB),
                        filteredTracks = listOf(trackA, trackB),
                        albums = listOf(albumA, albumB),
                        albumTags = mapOf("Midnight||Nova" to listOf("Late Night"), "Daybreak||Sol" to listOf("Focus"))
                    ),
                    currentTrackId = null,
                    isPlaying = false,
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onSearchQueryChange = {},
                    onFilterOptionChange = {},
                    onSortOptionChange = {},
                    onToggleSortDirection = {},
                    onClearFilters = {},
                    onRescanLibrary = {},
                    onDismissError = {},
                    onImportAudioFiles = {},
                    onRequestAudioPermission = {},
                    onPlayTracks = { _, _ -> },
                    onToggleFavorite = {},
                    onTrackMoreClick = {},
                    selectedAlbumMoodTag = selectedTag,
                    onSelectAlbumMoodTag = { selectedTag = it }
                )
            }
        }

        composeRule.onNodeWithTag("tracks_mood_tag_filter_row").assertIsDisplayed()
        composeRule.onNodeWithText("Night Pulse").assertIsDisplayed()
        composeRule.onNodeWithTag("tracks_mood_tag_clear_chip").performClick()
        assertNull(selectedTag)
    }

    @Test
    fun browseAlbumsTab_showsMoodFilterChipsWhenAlbumsAreTagged() {
        val albumA = AlbumSummary(key = "Midnight||Nova", title = "Midnight", artist = "Nova", albumArtUri = null, trackCount = 1, totalDurationMs = 210_000L)
        val albumB = AlbumSummary(key = "Daybreak||Sol", title = "Daybreak", artist = "Sol", albumArtUri = null, trackCount = 1, totalDurationMs = 190_000L)
        var pickedTag: String? = null

        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                BrowseScreen(
                    libraryState = LibraryUiState(
                        albums = listOf(albumA, albumB),
                        albumTags = mapOf("Midnight||Nova" to listOf("Late Night"))
                    ),
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onBrowseSearchChange = {},
                    onSelectTab = {},
                    onOpenAlbum = {},
                    onOpenArtist = {},
                    onOpenFolder = {},
                    selectedAlbumMoodTag = null,
                    onSelectAlbumMoodTag = { pickedTag = it }
                )
            }
        }

        composeRule.onNodeWithTag("browse_album_mood_filter_row").assertIsDisplayed()
        composeRule.onNodeWithTag("browse_album_mood_chip_late_night").performClick()
        assertEquals("Late Night", pickedTag)
    }

    @Test
    fun nowPlayingTransport_showsAudiobookChapterBarForLongFormTrack() {
        val longTrack = sampleTrack("book1", "Chaptered Audio", durationMs = 1_200_000L)
        val bookmarks = listOf(
            TrackBookmark(id = 1L, trackId = "book1", positionMs = 0L, label = "Opening", createdAt = 1L),
            TrackBookmark(id = 2L, trackId = "book1", positionMs = 600_000L, label = "Part Two", createdAt = 2L)
        )
        var seekTarget: Long? = null
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                com.example.ui.screens.NowPlayingTransportControls(
                    track = longTrack,
                    playbackState = com.example.playback.PlaybackUiState(
                        currentTrack = longTrack,
                        durationMs = longTrack.durationMs,
                        positionMs = 120_000L
                    ),
                    duration = longTrack.durationMs,
                    displayedFraction = 0.1f,
                    displayedPositionMs = 120_000L,
                    waveform = com.example.data.model.WaveformData(),
                    animatedAccent = androidx.compose.ui.graphics.Color(0xFF4FD1C5),
                    onAccentColor = androidx.compose.ui.graphics.Color.Black,
                    secondaryColor = androidx.compose.ui.graphics.Color(0xFF7DD3FC),
                    outlineColor = androidx.compose.ui.graphics.Color.Gray,
                    isCompactHeight = false,
                    isNarrowWidth = false,
                    isFullBleedStage = false,
                    bookmarkCount = bookmarks.size,
                    reduceMotion = true,
                    onScrubStartOrMove = {},
                    onScrubEnd = {},
                    onAbLoopClick = {},
                    onClearAbLoop = {},
                    onToggleShuffle = {},
                    onSkipPrevious = {},
                    onSeekRelative = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onCycleRepeat = {},
                    onOpenSpeedDialog = {},
                    onOpenEqualizer = {},
                    onOpenSleepTimer = {},
                    onToggleFavorite = {},
                    onOpenBookmarks = {},
                    onOpenDriveMode = {},
                    onOpenQueue = {},
                    onStartOver = null,
                    onDismissResumePrompt = null,
                    bookmarks = bookmarks,
                    onSeekTo = { seekTarget = it }
                )
            }
        }
        composeRule.onNodeWithTag("audiobook_chapter_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("chapter_next_button").performClick()
        assertEquals(600_000L, seekTarget)
    }
}
