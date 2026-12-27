package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.model.ArtistPlayStat
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioTrack
import com.example.data.model.ListeningInsights
import com.example.data.model.SavedAbLoop
import com.example.data.model.ThemePresetBundle
import com.example.data.model.TrackAnnotation
import com.example.data.model.TrackAudioMemory
import com.example.data.model.TrackBookmark
import com.example.data.model.bookmarkNoteKey
import com.example.playback.BiquadDspMath
import com.example.playback.HeadphoneCrossfeedStage
import com.example.playback.NightCompressorStage
import com.example.ui.components.EqualizerHeadphoneErgonomicsCard
import com.example.ui.components.ListeningInsightsBreakdownSection
import com.example.ui.components.LivePeakHeadroomBadge
import com.example.ui.components.MissingCoverArtSheet
import com.example.ui.components.SavedAbLoopsSheet
import com.example.ui.components.TrackBookmarksSheet
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.CueSheetParser
import com.example.ui.util.LibraryBackupCodec
import com.example.ui.util.ListeningAnalytics
import com.example.ui.util.ListeningRecapCardRenderer
import com.example.ui.util.MissingCoverArtFinder
import com.example.ui.util.SonicBloomBackupV1
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase15ImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String = "Track $id",
        album: String = "Album A",
        folder: String = "Music",
        artUri: String? = "content://media/art/$id",
        mimeType: String = "audio/flac",
        replayGainDb: Float? = -2.0f
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/audio/$id",
        title = title,
        artist = "Artist",
        album = album,
        albumId = 1L,
        durationMs = 180_000L,
        albumArtUri = artUri,
        folderName = folder,
        mimeType = mimeType,
        bitrateKbps = 900,
        sizeBytes = 20_000_000L,
        dateAddedSec = 100L,
        replayGainDb = replayGainDb
    )

    @Test
    fun headphoneCrossfeedStage_blendsOppositeChannelBelowCutoff() {
        val stage = HeadphoneCrossfeedStage()
        stage.configureSampleRate(44100)
        // Drive hard-panned left signal so low-pass accumulator builds up
        repeat(400) {
            stage.process(left = 0.8f, right = 0.0f, strength = 0.75f)
        }
        assertTrue("Expected audible crossfeed bleed into right ear", stage.outRight > 0.05f)
        assertTrue("Direct left channel should remain dominant", stage.outLeft > stage.outRight)

        // Zero strength passes signal through untouched
        stage.process(left = 0.6f, right = -0.2f, strength = 0f)
        assertEquals(0.6f, stage.outLeft, 0.0001f)
        assertEquals(-0.2f, stage.outRight, 0.0001f)
    }

    @Test
    fun nightCompressorStage_tamesLoudPeaksAndLiftsQuietPassages() {
        val comp = NightCompressorStage()
        comp.configureSampleRate(44100)
        // Quiet signal gets gentle lift without amplifying silence
        repeat(2000) { comp.computeGain(0.15f, 0.15f) }
        val quietGain = comp.currentGainMultiplier
        assertTrue("Quiet passage should receive lift >= 1.0, was $quietGain", quietGain >= 1.05f)

        // Loud signal near full scale gets attenuated below quiet gain
        repeat(4000) { comp.computeGain(0.95f, 0.95f) }
        val loudGain = comp.currentGainMultiplier
        assertTrue("Loud peak should be attenuated (< 0.9), was $loudGain", loudGain < 0.9f)
        assertTrue(loudGain < quietGain)
    }

    @Test
    fun biquadDspMath_linearPeakToDbHandlesBounds() {
        assertEquals(-60f, BiquadDspMath.linearPeakToDb(0f), 0.01f)
        assertEquals(0f, BiquadDspMath.linearPeakToDb(1.0f), 0.05f)
        assertTrue(abs(BiquadDspMath.linearPeakToDb(0.5f) - (-6.02f)) < 0.1f)
    }

    @Test
    fun savedAbLoop_sanitizesInvalidBoundsAndBlankLabel() {
        val loop = SavedAbLoop(id = "l1", label = "   ", startMs = 15_000L, endMs = 10_000L).sanitized()
        assertEquals("Loop", loop.label)
        assertTrue(loop.endMs > loop.startMs)
    }

    @Test
    fun cueSheetExportAndParse_roundTripsChaptersAndRemNotes() {
        val bookmarks = listOf(
            TrackBookmark(id = 1L, trackId = "t1", positionMs = 0L, label = "Opening", createdAt = 1L),
            TrackBookmark(id = 2L, trackId = "t1", positionMs = 95_400L, label = "Main Drop", createdAt = 2L)
        )
        val notes = mapOf(bookmarkNoteKey("t1", 95_400L) to "Huge synth entrance")
        val cueText = CueSheetParser.exportCueSheet("Studio Mix", "mix.flac", bookmarks, notes)
        assertTrue(cueText.contains("REM NOTE \"Huge synth entrance\""))

        val parsed = CueSheetParser.parse(cueText)
        assertEquals(2, parsed.size)
        assertEquals("Opening", parsed[0].title)
        assertEquals("Main Drop", parsed[1].title)
        assertEquals("Huge synth entrance", parsed[1].note)
        assertTrue(abs(parsed[1].positionMs - 95_400L) < 20L)
    }

    @Test
    fun missingCoverArtFinder_prioritizesAlbumThenFolderSiblingArt() {
        val tracks = listOf(
            sampleTrack("1", album = "Neon", folder = "F1", artUri = "content://art/neon"),
            sampleTrack("2", album = "Neon", folder = "F2", artUri = null),
            sampleTrack("3", album = "Unknown Album", folder = "LoFi", artUri = "content://art/lofi"),
            sampleTrack("4", album = "Unknown Album", folder = "LoFi", artUri = null),
            sampleTrack("5", album = "Orphan", folder = "Solo", artUri = null)
        )
        val groups = MissingCoverArtFinder.scan(tracks)
        assertEquals(3, groups.size)
        val neon = groups.first { it.label == "Neon" }
        assertEquals("content://art/neon", neon.suggestedArtUri)
        val lofi = groups.first { it.label == "LoFi" }
        assertEquals("content://art/lofi", lofi.suggestedArtUri)
        val orphan = groups.first { it.label == "Orphan" }
        assertEquals(null, orphan.suggestedArtUri)
    }

    @Test
    fun libraryBackupCodec_roundTripsV3StudioSectionsAndDecodesLegacyV2() {
        val backup = SonicBloomBackupV1(
            schemaVersion = 3,
            customThemePresets = listOf(ThemePresetBundle(name = "Obsidian")),
            genreEqBindings = mapOf("rock" to "Rock"),
            perTrackAudioMemory = mapOf("t1" to TrackAudioMemory(speed = 1.25f, pitch = 0.95f, preampGainDb = -2f)),
            collectionThemeOverrides = mapOf("album:a|b" to "Sunset"),
            savedAbLoops = mapOf("t1" to listOf(SavedAbLoop("id1", "Chorus", 30_000L, 45_000L))),
            bookmarkNotes = mapOf(bookmarkNoteKey("t1", 30_000L) to "Vocal harmony")
        )
        val encoded = LibraryBackupCodec.encode(backup)
        val decoded = LibraryBackupCodec.decode(encoded).getOrThrow()
        assertEquals(3, decoded.schemaVersion)
        assertEquals("Obsidian", decoded.customThemePresets.first().name)
        assertEquals("Rock", decoded.genreEqBindings["rock"])
        assertEquals(1.25f, decoded.perTrackAudioMemory["t1"]?.speed ?: 0f, 0.001f)
        assertEquals("Sunset", decoded.collectionThemeOverrides["album:a|b"])
        assertEquals("Chorus", decoded.savedAbLoops["t1"]?.first()?.label)
        assertEquals("Vocal harmony", decoded.bookmarkNotes[bookmarkNoteKey("t1", 30_000L)])

        // Legacy v2 backup without new fields decodes cleanly
        val legacyJson = """{"schemaVersion":2,"favoriteTrackIds":["t1"]}"""
        val decodedLegacy = LibraryBackupCodec.decode(legacyJson).getOrThrow()
        assertEquals(2, decodedLegacy.schemaVersion)
        assertEquals(listOf("t1"), decodedLegacy.favoriteTrackIds)
        assertTrue(decodedLegacy.savedAbLoops.isEmpty())
    }

    @Test
    fun listeningAnalyticsAndRecapRenderer_produceBreakdownAndBitmap() {
        val tracks = listOf(
            sampleTrack("1", mimeType = "audio/flac", replayGainDb = -5.5f),
            sampleTrack("2", mimeType = "audio/mpeg", replayGainDb = 0.0f),
            sampleTrack("3", mimeType = "audio/wav", replayGainDb = 2.4f),
            sampleTrack("4", mimeType = "audio/flac", replayGainDb = null)
        )
        val annotations = mapOf(
            "1" to TrackAnnotation("1", moodTags = listOf("Focus", "Late Night")),
            "2" to TrackAnnotation("2", moodTags = listOf("Focus"))
        )
        val breakdown = ListeningAnalytics.computeLibraryBreakdown(tracks, annotations)
        assertEquals(3, breakdown.losslessTrackCount)
        assertEquals(75, breakdown.losslessPercent)
        assertEquals("Focus", breakdown.topMoods.first().mood)
        assertEquals(2, breakdown.topMoods.first().count)
        assertEquals(3, breakdown.loudnessBuckets.size)
        assertEquals(1, breakdown.unscannedLoudnessCount)

        val insights = ListeningInsights(
            totalPlays = 42,
            totalListeningMs = 3_600_000L,
            currentStreakDays = 7,
            topArtists = listOf(ArtistPlayStat("Artist One", totalPlays = 20, trackCount = 5))
        )
        val bmp = ListeningRecapCardRenderer.renderBitmap(insights, breakdown)
        assertEquals(1080, bmp.width)
        assertEquals(1350, bmp.height)
        bmp.recycle()
    }

    @Test
    fun livePeakHeadroomBadge_andHeadphoneErgonomicsCard_renderAndToggle() {
        var crossfeedToggled: Boolean? = null
        var nightToggled: Boolean? = null
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    LivePeakHeadroomBadge(
                        meter = AudioMeterSnapshot(leftLevel = 0.9f, rightLevel = 0.9f, peakDb = 0.2f, isClipping = true)
                    )
                    EqualizerHeadphoneErgonomicsCard(
                        crossfeedEnabled = false,
                        crossfeedStrength = 0.35f,
                        nightCompressorEnabled = false,
                        liveMeter = AudioMeterSnapshot(peakDb = -3.4f, isClipping = false),
                        onCrossfeedEnabledChange = { crossfeedToggled = it },
                        onCrossfeedStrengthChange = {},
                        onNightCompressorChange = { nightToggled = it }
                    )
                }
            }
        }
        composeRule.onNodeWithText("CLIP +0.2 dB").assertIsDisplayed()
        composeRule.onNodeWithTag("eq_headphone_ergonomics_card").assertIsDisplayed()
        composeRule.onNodeWithTag("eq_crossfeed_switch").performClick()
        composeRule.onNodeWithTag("eq_night_compressor_switch").performClick()
        assertEquals(true, crossfeedToggled)
        assertEquals(true, nightToggled)
    }

    @Test
    fun trackBookmarksSheet_filtersBySearchAndExportsCue() {
        var exported = false
        val bookmarks = listOf(
            TrackBookmark(1L, "t1", 0L, "Intro", 1L),
            TrackBookmark(2L, "t1", 60_000L, "Verse", 2L)
        )
        val notes = mapOf(bookmarkNoteKey("t1", 60_000L) to "Acoustic guitar solo")
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                TrackBookmarksSheet(
                    trackTitle = "Long Mix",
                    currentPositionMs = 15_000L,
                    bookmarks = bookmarks,
                    onAddBookmark = {},
                    onSeekToBookmark = {},
                    onDeleteBookmark = {},
                    onDismiss = {},
                    onExportCueFile = { exported = true },
                    bookmarkNotes = notes,
                    onSaveBookmarkNote = { _, _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("bookmarks_export_cue_button").performClick()
        assertTrue(exported)

        composeRule.onNodeWithTag("bookmarks_search_input").performTextInput("guitar")
        composeRule.onNodeWithText("Verse").assertIsDisplayed()
        composeRule.onNodeWithTag("bookmark_note_text_2", useUnmergedTree = true).assertIsDisplayed()
        assertFalse(composeRule.onAllNodesWithTextSafe("Intro"))
    }

    @Test
    fun savedAbLoopsSheet_savesActiveLoopWithLabel() {
        var savedLabel: String? = null
        val loop = SavedAbLoop("l1", "Bridge", 10_000L, 25_000L)
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                SavedAbLoopsSheet(
                    trackTitle = "Track A",
                    activeLoopStartMs = 5_000L,
                    activeLoopEndMs = 15_000L,
                    savedLoops = listOf(loop),
                    onSaveActiveLoop = { savedLabel = it },
                    onApplyLoop = {},
                    onDeleteLoop = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("ab_loop_label_input").performTextInput("Solo")
        composeRule.onNodeWithTag("ab_loop_save_button").performClick()
        assertEquals("Solo", savedLabel)
    }

    @Test
    fun missingCoverArtSheet_appliesAllMatchedGroups() {
        var appliedAll = false
        val groups = MissingCoverArtFinder.scan(
            listOf(
                sampleTrack("1", album = "Pulse", artUri = "content://art/pulse"),
                sampleTrack("2", album = "Pulse", artUri = null)
            )
        )
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                MissingCoverArtSheet(
                    groups = groups,
                    onApplyMatchedGroup = {},
                    onApplyAllMatched = { appliedAll = it.isNotEmpty() },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("missing_covers_apply_all_button").performClick()
        assertTrue(appliedAll)
    }

    @Test
    fun listeningInsightsBreakdownSection_rendersAndSharesRecap() {
        var sharedRecap = false
        val breakdown = ListeningAnalytics.computeLibraryBreakdown(
            listOf(sampleTrack("1", replayGainDb = -5.0f)),
            mapOf("1" to TrackAnnotation("1", moodTags = listOf("Chill")))
        )
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ListeningInsightsBreakdownSection(
                        breakdown = breakdown,
                        onShareRecapCard = { sharedRecap = true }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("insights_mood_breakdown").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_loudness_breakdown").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_share_recap_button").performClick()
        assertTrue(sharedRecap)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextSafe(text: String): Boolean =
        onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
}
