package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.PlaylistInfo
import com.example.data.model.PlaylistPlaybackOverride
import com.example.data.model.SmartMixTemplate
import com.example.data.model.computeLibraryStorageStats
import com.example.playback.PlaybackUiState
import com.example.ui.components.ClippingAlertBanner
import com.example.ui.components.HeadphoneDspCurveCard
import com.example.ui.components.LibraryHealthSheet
import com.example.ui.components.LibraryStatsSummaryCard
import com.example.ui.components.PlaylistOverrideDialog
import com.example.ui.screens.BedsideClockScreen
import com.example.ui.screens.DriveModeScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.BatchTitleCleaner
import com.example.ui.util.BulkM3uExporter
import com.example.ui.util.EqPresetJsonCodec
import com.example.ui.util.EqPresetJsonPayload
import com.example.ui.util.LibraryHealthScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase17ImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun track(
        id: String,
        title: String = "Track $id",
        artist: String = "Artist",
        album: String = "Album",
        durationMs: Long = 180_000L,
        mimeType: String = "audio/flac",
        bitrateKbps: Int = 900,
        sizeBytes: Long = 20_000_000L
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/audio/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = 1L,
        durationMs = durationMs,
        albumArtUri = "content://media/art/$id",
        folderName = "Music",
        mimeType = mimeType,
        bitrateKbps = bitrateKbps,
        sizeBytes = sizeBytes,
        dateAddedSec = 100L
    )

    @Test
    fun playlistPlaybackOverride_sanitizesBoundsAndDetectsDefault() {
        assertTrue(PlaylistPlaybackOverride().isDefault)
        val clamped = PlaylistPlaybackOverride(crossfadeSeconds = 99, playbackSpeed = 5.0f).sanitized()
        assertFalse(clamped.isDefault)
        assertEquals(12, clamped.crossfadeSeconds)
        assertEquals(2.0f, clamped.playbackSpeed!!, 0.0001f)

        val nanSpeed = PlaylistPlaybackOverride(crossfadeSeconds = -3, playbackSpeed = Float.NaN).sanitized()
        assertEquals(0, nanSpeed.crossfadeSeconds)
        assertEquals(null, nanSpeed.playbackSpeed)
    }

    @Test
    fun smartMixTemplates_provideFourValidStarterPresets() {
        val defaults = SmartMixTemplate.defaults
        assertEquals(4, defaults.size)
        assertTrue(defaults.all { it.id.isNotBlank() && it.name.isNotBlank() && it.ruleSet.rules.isNotEmpty() })
        assertEquals(defaults.size, defaults.map { it.id }.toSet().size)
    }

    @Test
    fun computeLibraryStorageStats_aggregatesLosslessShareAndCodecBuckets() {
        val tracks = listOf(
            track("1", mimeType = "audio/flac", bitrateKbps = 900, sizeBytes = 30_000_000L, durationMs = 200_000L),
            track("2", mimeType = "audio/flac", bitrateKbps = 1000, sizeBytes = 40_000_000L, durationMs = 220_000L),
            track("3", mimeType = "audio/mpeg", bitrateKbps = 320, sizeBytes = 8_000_000L, durationMs = 180_000L)
        )
        val stats = computeLibraryStorageStats(tracks)
        assertEquals(3, stats.totalTracks)
        assertEquals(2, stats.losslessTracks)
        assertEquals(1, stats.lossyTracks)
        assertEquals(78_000_000L, stats.totalBytes)
        assertEquals(600_000L, stats.totalDurationMs)
        assertEquals(740, stats.avgBitrateKbps)
        assertEquals(2, stats.formatBuckets.size)
        assertEquals("FLAC", stats.formatBuckets.first().formatLabel)
    }

    @Test
    fun eqPresetJsonCodec_roundTripsAndSanitizesOutOfRangeFields() {
        val raw = EqPresetJsonCodec.encode(
            EqPresetJsonPayload(
                name = "Warm Midnight Reference Curve That Is Intentionally Way Too Long",
                dspBandsMb = listOf(300, 200, 100, -50, 0, 100, 2500, -2500, 150, 200),
                preampGainDb = 25f,
                bassBoostStrength = 1500,
                virtualizerStrength = -10,
                stereoWidth = 9f,
                crossfeedEnabled = true,
                crossfeedStrength = 0.6f,
                nightCompressorEnabled = true
            )
        )
        val decoded = EqPresetJsonCodec.decode(raw).getOrThrow()
        assertEquals(40, decoded.name.length)
        assertEquals(10, decoded.dspBandsMb.size)
        assertEquals(1500, decoded.dspBandsMb[6])
        assertEquals(-1500, decoded.dspBandsMb[7])
        assertEquals(12f, decoded.preampGainDb, 0.0001f)
        assertEquals(1000, decoded.bassBoostStrength)
        assertEquals(0, decoded.virtualizerStrength)
        assertEquals(2f, decoded.stereoWidth, 0.0001f)
        assertTrue(decoded.crossfeedEnabled)
        assertTrue(decoded.nightCompressorEnabled)
        assertTrue(EqPresetJsonCodec.decode("{\"name\":\"bad\",\"dspBandsMb\":[]}").isFailure)
    }

    @Test
    fun batchTitleCleaner_stripsDownloadClutterAndLeadingNumbers() {
        val tracks = listOf(
            track("1", title = "01 - Neon Horizon (Official Audio) [320kbps]"),
            track("2", title = "Midnight_Rain_[FLAC].flac"),
            track("3", title = "Clean Track Title")
        )
        val suggestions = BatchTitleCleaner.scan(tracks)
        assertEquals(2, suggestions.size)
        assertEquals("Neon Horizon", suggestions[0].cleanedTitle)
        assertEquals("Midnight Rain", suggestions[1].cleanedTitle)
    }

    @Test
    fun bulkM3uExporter_formatsM3u8AndWritesUniqueEntriesInZip() {
        val t1 = track("1", title = "Daybreak", artist = "Solaris", durationMs = 215_000L)
        val t2 = track("2", title = "Nightfall", artist = "Solaris", durationMs = 190_000L)
        val m3u = BulkM3uExporter.formatM3u8(listOf(t1))
        assertTrue(m3u.startsWith("#EXTM3U"))
        assertTrue(m3u.contains("#EXTINF:215,Solaris - Daybreak"))
        assertTrue(m3u.contains("content://media/audio/1"))

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val zipFile = File(context.cacheDir, "phase17_test_playlists.zip")
        if (zipFile.exists()) zipFile.delete()
        val exported = BulkM3uExporter.writeZipArchive(
            outputFile = zipFile,
            playlists = listOf(
                PlaylistInfo(1L, "Road Trip", listOf("1", "2"), null) to listOf(t1, t2),
                PlaylistInfo(2L, "Road Trip", listOf("2"), null) to listOf(t2),
                PlaylistInfo(3L, "Empty", emptyList(), null) to emptyList()
            )
        )
        assertEquals(2, exported)
        ZipFile(zipFile).use { zip ->
            val names = zip.entries().toList().map { it.name }
            assertEquals(listOf("road_trip.m3u8", "road_trip_2.m3u8"), names)
        }
        zipFile.delete()
    }

    @Test
    fun bedsideClockScreen_displaysClockAndHandlesControls() {
        var toggled = false
        var closed = false
        composeRule.setContent {
            SonicBloomTheme {
                BedsideClockScreen(
                    playbackState = PlaybackUiState(currentTrack = track("b1", title = "Quiet Stars", artist = "Drift")),
                    onClose = { closed = true },
                    onTogglePlayPause = { toggled = true },
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onOpenSleepTimer = {}
                )
            }
        }
        composeRule.onNodeWithTag("bedside_clock_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("bedside_clock_time").assertIsDisplayed()
        composeRule.onNodeWithText("Quiet Stars").assertIsDisplayed()
        composeRule.onNodeWithTag("bedside_play_pause_button").performClick()
        composeRule.onNodeWithTag("bedside_exit_button").performClick()
        assertTrue(toggled)
        assertTrue(closed)
    }

    @Test
    fun driveModeScreen_supportsSeekButtonsAndQuickPlaylistSwitcher() {
        var lastSeekMs = 0L
        var pickedFavorites = false
        var pickedPlaylistId: Long? = null
        val playlists = listOf(PlaylistInfo(42L, "Highway Classics", listOf("1"), null))
        composeRule.setContent {
            SonicBloomTheme {
                DriveModeScreen(
                    playbackState = PlaybackUiState(currentTrack = track("d1", title = "Coastline")),
                    onClose = {},
                    onTogglePlayPause = {},
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onToggleFavorite = {},
                    onSeekRelative = { lastSeekMs = it },
                    playlists = playlists,
                    onPlayFavorites = { pickedFavorites = true },
                    onSelectPlaylist = { pickedPlaylistId = it.id }
                )
            }
        }
        composeRule.onNodeWithTag("drive_mode_rewind_15").performClick()
        assertEquals(-15_000L, lastSeekMs)
        composeRule.onNodeWithTag("drive_mode_forward_15").performClick()
        assertEquals(15_000L, lastSeekMs)

        composeRule.onNodeWithTag("drive_mode_playlists_button").performClick()
        composeRule.onNodeWithTag("drive_mode_playlist_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("drive_mode_switch_playlist_42").performClick()
        assertEquals(42L, pickedPlaylistId)

        composeRule.onNodeWithTag("drive_mode_playlists_button").performClick()
        composeRule.onNodeWithTag("drive_mode_switch_favorites").performClick()
        assertTrue(pickedFavorites)
    }

    @Test
    fun clippingAlertBannerAndDspCurveCard_triggerCallbacks() {
        var trimmed = false
        var shared = false
        var imported = false
        composeRule.setContent {
            SonicBloomTheme {
                androidx.compose.foundation.layout.Column {
                    ClippingAlertBanner(
                        meter = AudioMeterSnapshot(peakDb = 0.2f, isClipping = true),
                        currentPreampDb = 0f,
                        onAutoTrimPreamp = { trimmed = true }
                    )
                    HeadphoneDspCurveCard(
                        crossfeedEnabled = true,
                        crossfeedLevel = 0.5f,
                        nightLevelingEnabled = true,
                        nightLevelingAmount = 0.7f,
                        onShareEqPresetJson = { shared = true },
                        onImportEqPresetJson = { imported = true }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("clipping_alert_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("np_clip_auto_trim_button").performClick()
        composeRule.onNodeWithTag("eq_share_json_button").performClick()
        composeRule.onNodeWithTag("eq_import_json_button").performClick()
        assertTrue(trimmed)
        assertTrue(shared)
        assertTrue(imported)
    }

    @Test
    fun playlistOverrideDialogAndStatsCard_renderAndSave() {
        var savedOverride: PlaylistPlaybackOverride? = null
        val sampleTracks = listOf(track("t1", title = "01 - Horizon (Official Video) [FLAC]"))
        composeRule.setContent {
            SonicBloomTheme {
                LibraryStatsSummaryCard(stats = computeLibraryStorageStats(sampleTracks))
                PlaylistOverrideDialog(
                    playlistName = "Night Drive",
                    currentOverride = PlaylistPlaybackOverride(crossfadeSeconds = 6, playbackSpeed = 1.1f),
                    onSave = { savedOverride = it },
                    onClear = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("library_stats_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("playlist_override_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("playlist_override_save_button").performClick()
        assertEquals(6, savedOverride?.crossfadeSeconds)
        assertEquals(1.1f, savedOverride?.playbackSpeed ?: 0f, 0.0001f)
    }

    @Test
    fun libraryHealthSheet_titlesTabAppliesBatchCleanup() {
        var cleanedCount = 0
        val sampleTracks = listOf(track("t1", title = "01 - Horizon (Official Video) [FLAC]"))
        composeRule.setContent {
            SonicBloomTheme {
                LibraryHealthSheet(
                    report = LibraryHealthScanner.scan(sampleTracks),
                    tagSuggestions = emptyList(),
                    casingGroups = emptyList(),
                    onApplyFilenameSuggestions = {},
                    onApplyCasingGroup = {},
                    onApplyAllCasingGroups = {},
                    onDismiss = {},
                    titleSuggestions = BatchTitleCleaner.scan(sampleTracks),
                    onApplyTitleCleanups = { cleanedCount = it.size }
                )
            }
        }
        composeRule.onNodeWithTag("health_tab_3").performClick()
        composeRule.onNodeWithTag("health_apply_title_cleanup_button").performClick()
        assertEquals(1, cleanedCount)
    }
}
