package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.local.PreferencesSerialization
import com.example.data.model.AudioTrack
import com.example.data.model.PlaylistInfo
import com.example.data.model.PlaylistPlaybackOverride
import com.example.data.model.SleepTimerState
import com.example.data.model.SmartMixTemplate
import com.example.ui.components.LibraryHealthSheet
import com.example.ui.components.PlaybackSpeedDialog
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SleepTimerDialog
import com.example.ui.screens.CollectionDetailHeroCard
import com.example.ui.screens.CustomPlaylistRowCard
import com.example.ui.screens.StarterSmartMixTemplatesSection
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.util.LibraryHealthReportFormatter
import com.example.ui.util.LibraryHealthScanner
import com.example.ui.util.formatClockEta
import com.example.ui.util.formatCompactStorageSize
import com.example.ui.util.formatRelativeTimeAgo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase18ImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String = "Track $id",
        artist: String = "Artist $id",
        album: String = "Album",
        durationMs: Long = 180_000L,
        mimeType: String = "audio/flac",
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
        bitrateKbps = if (mimeType == "audio/flac") 900 else 320,
        sizeBytes = sizeBytes,
        dateAddedSec = 100L
    )

    @Test
    fun backupCodecV4_roundTripsPhase18FieldsAndAcceptsLegacyV3() {
        val snapshot = LibraryBackupCodec.buildSnapshot(
            favorites = emptyList(),
            playlists = emptyList(),
            playHistory = emptyList(),
            bookmarks = emptyList(),
            overrides = emptyList(),
            lyrics = emptyList(),
            eqPresets = emptyList(),
            playlistOverrides = mapOf(7L to PlaylistPlaybackOverride(crossfadeSeconds = 6, playbackSpeed = 1.25f)),
            trackLinerNotes = mapOf("t1" to "Recorded live in Berlin."),
            pinnedPlaylistIds = setOf(7L, 42L)
        )
        assertEquals(4, snapshot.schemaVersion)
        val encoded = LibraryBackupCodec.encode(snapshot)
        val decoded = LibraryBackupCodec.decode(encoded).getOrThrow()
        assertEquals(6, decoded.playlistOverrides[7L]?.crossfadeSeconds)
        assertEquals(1.25f, decoded.playlistOverrides[7L]?.playbackSpeed!!, 0.0001f)
        assertEquals("Recorded live in Berlin.", decoded.trackLinerNotes["t1"])
        assertEquals(setOf(7L, 42L), decoded.pinnedPlaylistIds)

        val legacyV3 = """{"schemaVersion":3,"favoriteTrackIds":["a"]}"""
        val decodedLegacy = LibraryBackupCodec.decode(legacyV3).getOrThrow()
        assertEquals(listOf("a"), decodedLegacy.favoriteTrackIds)
        assertTrue(decodedLegacy.pinnedPlaylistIds.isEmpty())
        assertTrue(decodedLegacy.playlistOverrides.isEmpty())
        assertTrue(decodedLegacy.trackLinerNotes.isEmpty())
    }

    @Test
    fun formatters_relativeTimeClockEtaAndCompactStorageWork() {
        val base = 1_700_000_000_000L
        assertEquals("Never backed up", formatRelativeTimeAgo(0L, base))
        assertEquals("Just now", formatRelativeTimeAgo(base - 20_000L, base))
        assertEquals("5m ago", formatRelativeTimeAgo(base - 5 * 60_000L, base))
        assertEquals("3h ago", formatRelativeTimeAgo(base - 3 * 3_600_000L, base))
        assertEquals("Yesterday", formatRelativeTimeAgo(base - 26 * 3_600_000L, base))
        assertEquals("4d ago", formatRelativeTimeAgo(base - 4 * 86_400_000L, base))

        assertTrue(formatClockEta(30 * 60_000L, base).matches(Regex("""\d{2}:\d{2}""")))
        assertEquals("1.50 GB", formatCompactStorageSize((1.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("25.0 MB", formatCompactStorageSize(25L * 1024 * 1024))
        assertEquals("0 MB", formatCompactStorageSize(0L))
    }

    @Test
    fun decodeLongSet_handlesMalformedAndValidJson() {
        assertEquals(emptySet<Long>(), PreferencesSerialization.decodeLongSet(null))
        assertEquals(emptySet<Long>(), PreferencesSerialization.decodeLongSet("not-json"))
        assertEquals(setOf(1L, 5L, 9L), PreferencesSerialization.decodeLongSet("[1,5,9,5]"))
    }

    @Test
    fun healthReportFormatter_outputsCountsAndCleanupSummary() {
        val broken = sampleTrack("1").copy(contentUri = "", sizeBytes = 0L, artist = "Unknown Artist")
        val report = LibraryHealthScanner.scan(listOf(broken))
        val text = LibraryHealthReportFormatter.formatText(report, generatedAtMs = 1_700_000_000_000L)
        assertTrue(text.contains("SonicBloom Library Health Report"))
        assertTrue(text.contains("Broken / empty URIs: 1"))
        assertTrue(text.contains("Zero-byte audio files: 1"))
        assertTrue(text.contains("Missing Artist tag: 1"))
    }

    @Test
    fun queueBottomSheet_showsRemainingTimeAndFiltersTracks() {
        val tracks = listOf(
            sampleTrack("1", title = "Alpha Song", artist = "Aurora", durationMs = 120_000L),
            sampleTrack("2", title = "Beta Groove", artist = "Boreal", durationMs = 180_000L),
            sampleTrack("3", title = "Gamma Drift", artist = "Cinder", durationMs = 240_000L),
            sampleTrack("4", title = "Delta Echo", artist = "Dusk", durationMs = 60_000L)
        )
        var jumpedIndex = -1
        composeRule.setContent {
            SonicBloomTheme {
                QueueBottomSheet(
                    queue = tracks,
                    currentIndex = 1,
                    isPlaying = true,
                    onDismiss = {},
                    onJumpToIndex = { jumpedIndex = it },
                    onMoveItem = { _, _ -> },
                    onRemoveIndex = {},
                    onClearQueue = {}
                )
            }
        }
        composeRule.onNodeWithTag("queue_remaining_time_label")
            .assertIsDisplayed()
            .assertTextContains("3 left", substring = true)
            .assertTextContains("08:00", substring = true)
        composeRule.onNodeWithTag("queue_search_input").performTextInput("Delta")
        composeRule.onNodeWithTag("queue_item_row_3").assertIsDisplayed().performClick()
        assertEquals(3, jumpedIndex)
    }

    @Test
    fun sleepTimerDialog_displaysBedtimeEtaWhenActive() {
        composeRule.setContent {
            SonicBloomTheme {
                SleepTimerDialog(
                    sleepTimer = SleepTimerState(remainingMs = 15 * 60_000L, stopAfterCurrentTrack = false),
                    onDismiss = {},
                    onSelectMinutes = {},
                    onSelectEndOfTrack = {},
                    onCancelTimer = {}
                )
            }
        }
        composeRule.onNodeWithTag("sleep_timer_eta_label")
            .assertIsDisplayed()
            .assertTextContains("Stops around", substring = true)
    }

    @Test
    fun playbackSpeedDialog_quickMoodPresetsUpdateSpeedAndPitch() {
        var speed = 1.0f
        var pitch = 1.0f
        composeRule.setContent {
            SonicBloomTheme {
                PlaybackSpeedDialog(
                    currentSpeed = speed,
                    currentPitch = pitch,
                    onDismiss = {},
                    onSelectSpeed = { speed = it },
                    onSelectPitch = { pitch = it }
                )
            }
        }
        composeRule.onNodeWithTag("speed_preset_slowed").performClick()
        assertEquals(0.85f, speed, 0.001f)
        assertEquals(0.92f, pitch, 0.001f)

        composeRule.onNodeWithTag("speed_preset_podcast").performClick()
        assertEquals(1.5f, speed, 0.001f)
        assertEquals(1.0f, pitch, 0.001f)
    }

    @Test
    fun collectionDetailHeroCard_displaysStatsStrip() {
        val tracks = listOf(
            sampleTrack("1", mimeType = "audio/flac", sizeBytes = 10_000_000L, durationMs = 120_000L),
            sampleTrack("2", mimeType = "audio/mpeg", sizeBytes = 5_000_000L, durationMs = 180_000L)
        )
        composeRule.setContent {
            SonicBloomTheme {
                CollectionDetailHeroCard(
                    title = "Late Mix",
                    subtitle = "Various",
                    albumYear = 2025,
                    coverArtUri = null,
                    tracks = tracks,
                    onPlayAll = {},
                    onShuffleAll = {}
                )
            }
        }
        composeRule.onNodeWithTag("collection_stats_strip").assertIsDisplayed()
    }

    @Test
    fun libraryHealthSheet_exposesShareReportButton() {
        composeRule.setContent {
            SonicBloomTheme {
                LibraryHealthSheet(
                    report = LibraryHealthScanner.scan(emptyList()),
                    tagSuggestions = emptyList(),
                    casingGroups = emptyList(),
                    onApplyFilenameSuggestions = {},
                    onApplyCasingGroup = {},
                    onApplyAllCasingGroups = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("health_share_report_button").assertIsDisplayed().performClick()
    }

    @Test
    fun playlistsSection_rendersPinButtonAndTemplateMatchCount() {
        var pinToggled = false
        val tracks = listOf(
            sampleTrack("1", mimeType = "audio/flac", durationMs = 600_000L),
            sampleTrack("2", mimeType = "audio/mpeg", durationMs = 180_000L)
        )
        val playlist = PlaylistInfo(id = 11L, name = "Focus", trackIds = listOf("1"), coverArtUri = null)
        composeRule.setContent {
            SonicBloomTheme {
                androidx.compose.foundation.layout.Column {
                    CustomPlaylistRowCard(
                        playlist = playlist,
                        isSelected = false,
                        isPinned = true,
                        onClick = {},
                        onTogglePin = { pinToggled = true },
                        onRename = {},
                        onExportM3u = null,
                        onDelete = {}
                    )
                    StarterSmartMixTemplatesSection(
                        allTracks = tracks,
                        onCreateSmartMixTemplate = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("playlist_pinned_badge_11", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("playlist_pin_11").performClick()
        assertTrue(pinToggled)
        composeRule.onNodeWithTag("smart_mix_template_count_${SmartMixTemplate.defaults.first().id}", useUnmergedTree = true).assertIsDisplayed()
    }
}
