package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.model.AudioTrack
import com.example.data.model.BackupPreviewState
import com.example.data.model.BackupPreviewSummary
import com.example.data.model.SpatialSoundstagePreset
import com.example.data.model.TimelineDaySection
import com.example.data.model.TimelineTrackEntry
import com.example.data.model.TrackAnnotation
import com.example.data.model.computeHistoryMoodMixes
import com.example.data.model.sanitizeSubBassMonoCutoffHz
import com.example.playback.LoudnessMatchTracker
import com.example.playback.SubBassMonoStage
import com.example.ui.components.BackupPreviewDialog
import com.example.ui.components.EqualizerHeadphoneErgonomicsCard
import com.example.ui.components.RecentlyPlayedTimelineContent
import com.example.ui.components.filterTimelineSections
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.viewmodel.LibraryPlaylistsDelegate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class Phase23UpgradeSuiteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String = "Nova",
        album: String = "Midnight",
        durationMs: Long = 160_000L,
        playCount: Int = 0
    ) = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = 1L,
        durationMs = durationMs,
        contentUri = "content://media/external/audio/media/$id",
        albumArtUri = null,
        folderName = "Music",
        mimeType = "audio/flac",
        sizeBytes = 5_000_000L,
        bitrateKbps = 1411,
        dateAddedSec = 100L,
        playCount = playCount
    )

    @Test
    fun loudnessMatchTracker_clampsDbAndSlewsSmoothlyInBypass() {
        assertEquals(0f, LoudnessMatchTracker.computeMatchDb(0.0, 0.5), 0.0001f)
        assertEquals(12f, LoudnessMatchTracker.computeMatchDb(0.001, 10.0), 0.0001f)
        assertEquals(-12f, LoudnessMatchTracker.computeMatchDb(10.0, 0.001), 0.0001f)
        assertEquals(6.02f, LoudnessMatchTracker.computeMatchDb(0.25, 1.0), 0.05f)

        val tracker = LoudnessMatchTracker()
        tracker.configureSampleRate(48_000)
        repeat(24_000) {
            tracker.updateEnergyAndComputeGain(0.25f, 0.25f, 0.5f, 0.5f, bypassActive = false, matchEnabled = true)
        }
        val lockedDb = tracker.currentMatchDb
        assertTrue("Expected ~+6 dB match offset, got $lockedDb", lockedDb in 5.5f..6.5f)

        // During bypass, energy target is held and gain slews smoothly upward from 1.0 toward ~2.0
        val firstBypassGain = tracker.updateEnergyAndComputeGain(0.9f, 0.9f, 0.0f, 0.0f, bypassActive = true, matchEnabled = true)
        assertEquals(lockedDb, tracker.currentMatchDb, 0.0001f)
        assertTrue("Gain must slew smoothly instead of jumping instantaneously", firstBypassGain in 1.0f..1.1f)

        var settledGain = firstBypassGain
        repeat(10_000) {
            settledGain = tracker.updateEnergyAndComputeGain(0.25f, 0.25f, 0.0f, 0.0f, bypassActive = true, matchEnabled = true)
        }
        assertTrue("Expected settled gain near 2.0, got $settledGain", settledGain in 1.9f..2.1f)

        // Disabling match immediately returns unity gain 1.0f
        val unmatched = tracker.updateEnergyAndComputeGain(0.25f, 0.25f, 0.0f, 0.0f, bypassActive = true, matchEnabled = false)
        assertEquals(1.0f, unmatched, 0.0001f)
    }

    @Test
    fun subBassMonoStage_attenuatesLowSideAndPreservesHighSideAndMid() {
        val sampleRate = 48_000
        val stage = SubBassMonoStage()
        stage.configure(sampleRate, 120)

        fun measureRms(freqHz: Double, oppositePhase: Boolean): Pair<Double, Double> {
            stage.reset()
            var midSq = 0.0
            var sideSq = 0.0
            val settle = 6_000
            val count = 6_000
            for (n in 0 until (settle + count)) {
                val x = (0.5 * sin(2.0 * PI * freqHz * n / sampleRate)).toFloat()
                val l = x
                val r = if (oppositePhase) -x else x
                stage.process(l, r)
                if (n >= settle) {
                    val m = (stage.outLeft + stage.outRight) * 0.5
                    val s = (stage.outLeft - stage.outRight) * 0.5
                    midSq += m * m
                    sideSq += s * s
                }
            }
            return sqrt(midSq / count) to sqrt(sideSq / count)
        }

        // Low frequency (30 Hz) pure Side signal should be strongly attenuated
        val (_, lowSideOut) = measureRms(30.0, oppositePhase = true)
        assertTrue("Expected 30 Hz side RMS strongly attenuated, got $lowSideOut", lowSideOut < 0.05)

        // Low frequency (30 Hz) pure Mid signal should pass unaffected
        val (lowMidOut, _) = measureRms(30.0, oppositePhase = false)
        assertTrue("Expected 30 Hz mid RMS preserved (~0.35), got $lowMidOut", lowMidOut > 0.30)

        // High frequency (1 kHz) pure Side signal should pass unaffected
        val (_, highSideOut) = measureRms(1000.0, oppositePhase = true)
        assertTrue("Expected 1 kHz side RMS preserved (~0.35), got $highSideOut", highSideOut > 0.32)

        assertEquals(0, sanitizeSubBassMonoCutoffHz(45))
        assertEquals(90, sanitizeSubBassMonoCutoffHz(90))
    }

    @Test
    fun spatialSoundstagePreset_resolvesExactPresetsAndCustomFallback() {
        val studio = SpatialSoundstagePreset.STUDIO
        assertEquals(
            studio,
            SpatialSoundstagePreset.resolveFromParams(
                stereoWidth = studio.stereoWidth,
                crossfeedEnabled = studio.crossfeedEnabled,
                crossfeedStrength = studio.crossfeedStrength,
                roomAmbience = studio.roomAmbience
            )
        )
        assertEquals(
            SpatialSoundstagePreset.OFF,
            SpatialSoundstagePreset.resolveFromParams(1.0f, false, 0.5f, 0.0f)
        )
        assertEquals(
            SpatialSoundstagePreset.CUSTOM,
            SpatialSoundstagePreset.resolveFromParams(1.31f, true, 0.44f, 0.10f)
        )
    }

    @Test
    fun backupCodec_v6RoundTripPreviewSummaryAndLegacyCompatibility() {
        val snapshot = LibraryBackupCodec.buildSnapshot(
            favorites = emptyList(),
            playlists = emptyList(),
            playHistory = emptyList(),
            bookmarks = emptyList(),
            overrides = emptyList(),
            lyrics = emptyList(),
            eqPresets = emptyList(),
            loudnessMatchedEqAb = false,
            subBassMonoCutoffHz = 90,
            spatialSoundstagePreset = "CONCERT_HALL",
            albumTags = mapOf("Midnight||Nova" to listOf("Chill")),
            historyTimestamps = mapOf("t1" to 1_700_000_000_000L)
        )
        assertEquals(9, snapshot.schemaVersion)
        val encoded = LibraryBackupCodec.encode(snapshot)
        val decoded = LibraryBackupCodec.decode(encoded).getOrThrow()
        assertEquals(false, decoded.loudnessMatchedEqAb)
        assertEquals(90, decoded.subBassMonoCutoffHz)
        assertEquals("CONCERT_HALL", decoded.spatialSoundstagePreset)

        val summary = LibraryBackupCodec.buildPreviewSummary(decoded)
        assertEquals(9, summary.schemaVersion)
        assertEquals(1, summary.albumTagCount)
        assertEquals(1, summary.historyTimestampCount)
        assertTrue(summary.hasPhase23DspSettings)

        for (legacyVersion in 1..5) {
            val legacy = """{"schemaVersion":$legacyVersion,"favoriteTrackIds":["old1"]}"""
            val parsed = LibraryBackupCodec.decode(legacy).getOrThrow()
            assertEquals(legacyVersion, parsed.schemaVersion)
            assertNull(parsed.loudnessMatchedEqAb)
            assertNull(parsed.subBassMonoCutoffHz)
            assertNull(parsed.spatialSoundstagePreset)
            assertFalse(LibraryBackupCodec.buildPreviewSummary(parsed).hasPhase23DspSettings)
        }

        assertTrue(LibraryBackupCodec.decode("{not-json").isFailure)
    }

    @Test
    fun computeHistoryMoodMixes_usesTrackAnnotationsForEveningWindDown() {
        val shortTrack = sampleTrack("t1", "Quiet Interlude", durationMs = 120_000L)
        val noTagMixes = computeHistoryMoodMixes(listOf(shortTrack), annotations = emptyMap())
        assertTrue(noTagMixes.none { it.id == "history_evening_wind_down" })

        val withChillTag = computeHistoryMoodMixes(
            allTracks = listOf(shortTrack),
            annotations = mapOf("t1" to TrackAnnotation(trackId = "t1", moodTags = listOf("Chill")))
        )
        assertTrue(withChillTag.any { it.id == "history_evening_wind_down" })
    }

    @Test
    fun computeClonedPlaylistName_handlesCollisionsCaseInsensitively() {
        assertEquals(
            "Road Trip (Copy)",
            LibraryPlaylistsDelegate.computeClonedPlaylistName("Road Trip", listOf("Road Trip"))
        )
        assertEquals(
            "Road Trip (Copy 2)",
            LibraryPlaylistsDelegate.computeClonedPlaylistName(
                "Road Trip",
                listOf("road trip", "road trip (copy)")
            )
        )
        assertEquals(
            "Road Trip (Copy 3)",
            LibraryPlaylistsDelegate.computeClonedPlaylistName(
                "Road Trip",
                listOf("Road Trip", "Road Trip (Copy)", "ROAD TRIP (COPY 2)")
            )
        )
    }

    @Test
    fun filterTimelineSections_matchesTitleArtistAndAlbum() {
        val sections = listOf(
            TimelineDaySection(
                label = "Today",
                entries = listOf(
                    TimelineTrackEntry(sampleTrack("1", "Starlight", "Muse", "Black Holes"), 1_000L),
                    TimelineTrackEntry(sampleTrack("2", "Midnight City", "M83", "Hurry Up"), 900L)
                )
            )
        )
        assertEquals(1, filterTimelineSections(sections, "star").single().entries.size)
        assertEquals("2", filterTimelineSections(sections, "m83").single().entries.single().track.id)
        assertEquals("1", filterTimelineSections(sections, "black holes").single().entries.single().track.id)
        assertTrue(filterTimelineSections(sections, "nonexistent").isEmpty())
    }

    @Test
    fun backupPreviewDialog_rendersReadyAndErrorStates() {
        var confirmed = false
        var dismissed = false
        val ready = BackupPreviewState.Ready(
            uriString = "content://backup.json",
            summary = BackupPreviewSummary(
                schemaVersion = 6,
                exportedAtMs = 1_735_000_000_000L,
                favoriteCount = 4,
                playlistCount = 2,
                bookmarkCount = 1,
                overrideCount = 0,
                lyricsCount = 3,
                annotationCount = 2,
                smartPlaylistCount = 1,
                themePresetCount = 1,
                audioMemoryCount = 0,
                genreBindingCount = 0,
                historyTimestampCount = 5,
                albumTagCount = 2,
                hasPhase23DspSettings = true
            )
        )
        composeTestRule.setContent {
            SonicBloomTheme {
                BackupPreviewDialog(
                    state = ready,
                    onConfirmRestore = { confirmed = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("backup_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_preview_schema_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_preview_restore_button").performClick()
        assertTrue(confirmed)
        composeTestRule.onNodeWithTag("backup_preview_cancel_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun backupPreviewDialog_rendersErrorState() {
        var closed = false
        composeTestRule.setContent {
            SonicBloomTheme {
                BackupPreviewDialog(
                    state = BackupPreviewState.Error("Unsupported backup schema"),
                    onConfirmRestore = {},
                    onDismiss = { closed = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("backup_preview_error_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_preview_close_button").performClick()
        assertTrue(closed)
    }

    @Test
    fun recentlyPlayedTimelineContent_searchResetAndClearConfirm() {
        var cleared = false
        val sections = listOf(
            TimelineDaySection(
                label = "Today",
                entries = listOf(
                    TimelineTrackEntry(sampleTrack("1", "Starlight", "Muse", "Black Holes"), 2_000L)
                )
            )
        )
        composeTestRule.setContent {
            SonicBloomTheme {
                RecentlyPlayedTimelineContent(
                    sections = sections,
                    onPlayTrack = {},
                    onDismiss = {},
                    onClearHistory = { cleared = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("timeline_search_input").performTextInput("zzz")
        composeTestRule.onNodeWithTag("timeline_reset_search_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("timeline_track_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("timeline_clear_history_button").performClick()
        composeTestRule.onNodeWithTag("timeline_clear_confirm_button").assertIsDisplayed().performClick()
        assertTrue(cleared)
    }

    @Test
    fun headphoneErgonomicsCard_exposesSpatialPresetsAndSubBassMonoChips() {
        var pickedPreset: SpatialSoundstagePreset? = null
        var pickedCutoff: Int? = null
        composeTestRule.setContent {
            SonicBloomTheme {
                EqualizerHeadphoneErgonomicsCard(
                    crossfeedEnabled = true,
                    crossfeedStrength = 0.3f,
                    nightCompressorEnabled = false,
                    liveMeter = null,
                    onCrossfeedEnabledChange = {},
                    onCrossfeedStrengthChange = {},
                    onNightCompressorChange = {},
                    subBassMonoCutoffHz = 0,
                    onSubBassMonoCutoffChange = { pickedCutoff = it },
                    spatialSoundstagePreset = SpatialSoundstagePreset.CUSTOM,
                    onApplySpatialSoundstagePreset = { pickedPreset = it }
                )
            }
        }
        composeTestRule.onNodeWithTag("eq_spatial_custom_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_spatial_preset_concert_hall").performClick()
        assertEquals(SpatialSoundstagePreset.CONCERT_HALL, pickedPreset)
        composeTestRule.onNodeWithTag("eq_sub_bass_mono_90").performClick()
        assertEquals(90, pickedCutoff)
    }
}
