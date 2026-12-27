package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.AlbumTrimConfig
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.EqualizerState
import com.example.data.model.MAX_TRIM_MS
import com.example.data.model.RouteErgonomicsProfile
import com.example.data.model.buildAudioSignalChain
import com.example.data.model.dynamicRangeBadgeLabel
import com.example.ui.components.LibraryHealthSheet
import com.example.ui.components.SavedAbLoopsSheet
import com.example.ui.components.SignalChainInspectorSheet
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.FilenameTagParser
import com.example.ui.util.LibraryHealthScanner
import com.example.ui.util.LyricQuoteCardRenderer
import com.example.ui.util.PlaylistHygieneHelper
import com.example.ui.util.PlaylistSmartSortMode
import com.example.ui.util.TagCasingField
import com.example.ui.util.TagCasingMerger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase16ImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun track(
        id: String,
        title: String = "Track $id",
        artist: String = "Artist",
        album: String = "Album",
        durationMs: Long = 180_000L,
        contentUri: String = "content://media/audio/$id",
        artUri: String? = "content://media/art/$id",
        sizeBytes: Long = 10_000_000L,
        replayGainDb: Float? = -2.0f
    ) = AudioTrack(
        id = id,
        contentUri = contentUri,
        title = title,
        artist = artist,
        album = album,
        albumId = 1L,
        durationMs = durationMs,
        albumArtUri = artUri,
        folderName = "Music",
        mimeType = "audio/flac",
        bitrateKbps = 900,
        sizeBytes = sizeBytes,
        dateAddedSec = 100L,
        replayGainDb = replayGainDb
    )

    @Test
    fun albumTrimConfigAndRouteErgonomics_sanitizeOutOfRangeValues() {
        val trim = AlbumTrimConfig(skipIntroMs = -500L, skipOutroMs = MAX_TRIM_MS + 9999L).sanitized()
        assertEquals(0L, trim.skipIntroMs)
        assertEquals(MAX_TRIM_MS, trim.skipOutroMs)
        assertTrue(AlbumTrimConfig().isDefault)
        assertFalse(trim.isDefault)

        val profile = RouteErgonomicsProfile(crossfeedStrength = Float.NaN, nightCompressorEnabled = true).sanitized()
        assertEquals(0.35f, profile.crossfeedStrength, 0.0001f)
        assertTrue(profile.nightCompressorEnabled)
    }

    @Test
    fun buildAudioSignalChain_reflectsActiveStagesInOrder() {
        val t = track("1", replayGainDb = -3.4f)
        val stages = buildAudioSignalChain(
            track = t,
            equalizerState = EqualizerState(isEnabled = true, activePreset = "Warm", bassBoostStrength = 300),
            preampGainDb = -1.5f,
            stereoBalance = 0.0f,
            monoDownmixEnabled = false,
            volumeNormalizationEnabled = true,
            crossfeedEnabled = true,
            crossfeedStrength = 0.5f,
            nightCompressorEnabled = true,
            albumTrim = AlbumTrimConfig(skipIntroMs = 5_000L, skipOutroMs = 3_000L)
        )
        assertTrue(stages.size >= 10)
        assertEquals("source", stages.first().id)
        assertEquals("limiter", stages.last().id)
        assertTrue(stages.first { it.id == "trim" }.isActive)
        assertTrue(stages.first { it.id == "replaygain" }.isActive)
        assertTrue(stages.first { it.id == "crossfeed" }.isActive)
        assertTrue(stages.first { it.id == "night" }.isActive)
        assertTrue(stages.first { it.id == "limiter" }.isActive)
    }

    @Test
    fun dynamicRangeBadgeLabel_classifiesReplayGainLevels() {
        assertNull(track("none", replayGainDb = null).dynamicRangeBadgeLabel())
        assertEquals("LOUD", track("loud", replayGainDb = -9.5f).dynamicRangeBadgeLabel())
        assertEquals("BAL", track("bal", replayGainDb = -2.2f).dynamicRangeBadgeLabel())
        assertEquals("DYN", track("dyn", replayGainDb = 2.5f).dynamicRangeBadgeLabel())
    }

    @Test
    fun libraryHealthScanner_flagsDeadMissingAndZeroByteEntries() {
        val tracks = listOf(
            track("dead", contentUri = ""),
            track("zero", sizeBytes = 0L),
            track("untagged", title = "01_file", artist = "Unknown Artist", album = "Unknown Album", artUri = null),
            track("good")
        )
        val report = LibraryHealthScanner.scan(tracks)
        assertEquals(1, report.brokenUriTracks.size)
        assertEquals(1, report.zeroByteTracks.size)
        assertEquals(1, report.missingArtistTracks.size)
        assertEquals(1, report.missingAlbumTracks.size)
        assertEquals(1, report.missingArtTracks.size)
        assertTrue(report.totalIssueCount >= 5)
    }

    @Test
    fun filenameTagParser_extractsArtistAndTitleAndStripsTrackNumber() {
        val t1 = track(
            id = "f1",
            title = "01 - Radiohead - Creep.flac",
            artist = "Unknown Artist"
        )
        val t2 = track(id = "f2", title = "Clean Title", artist = "Known Artist")
        val suggestions = FilenameTagParser.scan(listOf(t1, t2))
        assertEquals(1, suggestions.size)
        assertEquals("Radiohead", suggestions.first().suggestedArtist)
        assertEquals("Creep", suggestions.first().suggestedTitle)
    }

    @Test
    fun tagCasingMerger_groupsInconsistentArtistAndAlbumCasing() {
        val tracks = listOf(
            track("1", artist = "Daft Punk", album = "Discovery"),
            track("2", artist = "Daft Punk", album = "discovery"),
            track("3", artist = "daft punk", album = "Discovery")
        )
        val groups = TagCasingMerger.scanAll(tracks)
        val artistGroup = groups.firstOrNull { it.field == TagCasingField.ARTIST }
        val albumGroup = groups.firstOrNull { it.field == TagCasingField.ALBUM }
        assertNotNull(artistGroup)
        assertEquals("Daft Punk", artistGroup!!.canonicalValue)
        assertEquals(1, artistGroup.affectedTracks.size)
        assertNotNull(albumGroup)
        assertEquals("Discovery", albumGroup!!.canonicalValue)
        assertEquals(1, albumGroup.affectedTracks.size)
    }

    @Test
    fun playlistHygieneHelper_deduplicatesAndSpreadsArtists() {
        val list = listOf(
            track("a1", artist = "Alpha"),
            track("a2", artist = "Alpha"),
            track("a3", artist = "Alpha"),
            track("b1", artist = "Beta"),
            track("b2", artist = "Beta"),
            track("a1", artist = "Alpha")
        )
        assertEquals(listOf(5), PlaylistHygieneHelper.findDuplicateIndices(list))
        val unique = PlaylistHygieneHelper.uniqueTracks(list)
        assertEquals(5, unique.size)

        val spread = PlaylistHygieneHelper.smartSort(unique, PlaylistSmartSortMode.SPREAD_ARTISTS)
        assertEquals(5, spread.size)
        // First four entries should alternate Alpha/Beta
        assertEquals("Alpha", spread[0].artist)
        assertEquals("Beta", spread[1].artist)
        assertEquals("Alpha", spread[2].artist)
        assertEquals("Beta", spread[3].artist)
    }

    @Test
    fun lyricQuoteCardRenderer_createsSquare1080Bitmap() {
        val bmp = LyricQuoteCardRenderer.renderBitmap(
            quoteText = "We are the dreamers drifting through neon sound.",
            trackTitle = "Midnight Bloom",
            artistName = "Velvet Static"
        )
        assertEquals(1080, bmp.width)
        assertEquals(1080, bmp.height)
    }

    @Test
    fun signalChainInspectorSheet_updatesAlbumIntroAndOutroTrims() {
        var latestTrim = AlbumTrimConfig()
        val sample = track("s1")
        val stages = buildAudioSignalChain(
            track = sample,
            equalizerState = EqualizerState(),
            preampGainDb = 0f,
            stereoBalance = 0f,
            monoDownmixEnabled = false,
            volumeNormalizationEnabled = true,
            crossfeedEnabled = false,
            crossfeedStrength = 0.35f,
            nightCompressorEnabled = false,
            albumTrim = latestTrim
        )
        composeRule.setContent {
            SonicBloomTheme {
                SignalChainInspectorSheet(
                    track = sample,
                    activeRoute = AudioOutputRoute.WIRED,
                    stages = stages,
                    liveMeter = AudioMeterSnapshot(peakDb = -2.4f),
                    albumTrim = latestTrim,
                    onUpdateAlbumTrim = { latestTrim = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("signal_chain_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("trim_intro_plus").performClick()
        assertEquals(1_000L, latestTrim.skipIntroMs)
        composeRule.onNodeWithTag("trim_outro_plus").performClick()
        assertEquals(1_000L, latestTrim.skipOutroMs)
    }

    @Test
    fun libraryHealthSheet_switchesTabsAndAppliesFixes() {
        val tracks = listOf(
            track("1", title = "01 - Massive Attack - Teardrop.flac", artist = "Unknown Artist"),
            track("2", artist = "Daft Punk", album = "Homework"),
            track("3", artist = "daft punk", album = "Homework")
        )
        var appliedTagFixes = 0
        var appliedCasingCount = 0
        composeRule.setContent {
            SonicBloomTheme {
                LibraryHealthSheet(
                    report = LibraryHealthScanner.scan(tracks),
                    tagSuggestions = FilenameTagParser.scan(tracks),
                    casingGroups = TagCasingMerger.scanAll(tracks),
                    onApplyFilenameSuggestions = { appliedTagFixes = it.size },
                    onApplyCasingGroup = { appliedCasingCount += 1 },
                    onApplyAllCasingGroups = { appliedCasingCount = it.size },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("library_health_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("health_tab_1").performClick()
        composeRule.onNodeWithTag("health_apply_filename_tags_button").performClick()
        assertEquals(1, appliedTagFixes)

        composeRule.onNodeWithTag("health_tab_2").performClick()
        composeRule.onNodeWithTag("health_apply_all_casing_button").performClick()
        assertEquals(1, appliedCasingCount)
    }

    @Test
    fun savedAbLoopsSheet_invokesStartAndEndNudgeCallbacks() {
        var startDelta = 0L
        var endDelta = 0L
        composeRule.setContent {
            SonicBloomTheme {
                SavedAbLoopsSheet(
                    trackTitle = "Test Track",
                    activeLoopStartMs = 10_000L,
                    activeLoopEndMs = 20_000L,
                    savedLoops = emptyList(),
                    onSaveActiveLoop = {},
                    onApplyLoop = {},
                    onDeleteLoop = {},
                    onDismiss = {},
                    onNudgeStart = { startDelta = it },
                    onNudgeEnd = { endDelta = it }
                )
            }
        }
        composeRule.onNodeWithTag("ab_nudge_a_plus").performClick()
        composeRule.onNodeWithTag("ab_nudge_b_minus").performClick()
        assertEquals(500L, startDelta)
        assertEquals(-500L, endDelta)
        composeRule.onNodeWithText("Saved A–B Loops").assertIsDisplayed()
    }
}
