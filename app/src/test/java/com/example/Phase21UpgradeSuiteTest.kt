package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumTagPresets
import com.example.data.model.AudioTrack
import com.example.data.model.BatchReplayGainProgress
import com.example.data.model.CrossfadeCurvePreset
import com.example.data.model.EqualizerState
import com.example.data.model.TrackBookmark
import com.example.data.model.buildAudioSignalChain
import com.example.data.model.computeHistoryMoodMixes
import com.example.data.model.groupHistoryByDay
import com.example.data.model.resolveActiveChapter
import com.example.playback.PlaybackUiState
import com.example.playback.RoomAmbienceStage
import com.example.playback.TubeWarmthStage
import com.example.ui.components.AlbumTagChipsRow
import com.example.ui.components.AudiobookChapterBar
import com.example.ui.components.BatchReplayGainSheetContent
import com.example.ui.components.CrossfadeCurveControls
import com.example.ui.components.PlaylistCollageArtwork
import com.example.ui.components.RecentlyPlayedTimelineContent
import com.example.ui.screens.BedsideClockScreen
import com.example.ui.screens.DriveModeScreen
import com.example.ui.theme.SonicBloomTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase21UpgradeSuiteTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String,
        playCount: Int = 0,
        isFavorite: Boolean = false,
        durationMs: Long = 180_000L,
        isLossless: Boolean = false
    ) = AudioTrack(
        id = id,
        title = title,
        artist = "Artist $id",
        album = "Album $id",
        albumId = 1L,
        durationMs = durationMs,
        contentUri = "content://media/$id",
        albumArtUri = "content://art/$id",
        folderName = "Music",
        playCount = playCount,
        isFavorite = isFavorite,
        mimeType = if (isLossless) "audio/flac" else "audio/mpeg",
        bitrateKbps = if (isLossless) 1024 else 320,
        sizeBytes = 5_000_000L,
        dateAddedSec = 1_700_000_000L
    )

    @Test
    fun tubeWarmthStage_bypassAndHarmonicFiniteOutput() {
        val stage = TubeWarmthStage()
        stage.process(0.5f, -0.5f, 0f)
        assertEquals(0.5f, stage.outLeft, 1e-6f)
        assertEquals(-0.5f, stage.outRight, 1e-6f)

        var maxAbs = 0f
        for (i in 0 until 512) {
            val s = sin(i * 0.1).toFloat() * 0.8f
            stage.process(s, -s, 0.75f)
            assertTrue(stage.outLeft.isFinite() && stage.outRight.isFinite())
            maxAbs = maxOf(maxAbs, kotlin.math.abs(stage.outLeft), kotlin.math.abs(stage.outRight))
        }
        assertTrue(maxAbs in 0.05f..1.5f)
        stage.reset()
        assertEquals(0f, stage.outLeft, 1e-6f)
    }

    @Test
    fun roomAmbienceStage_bypassAndStereoBloomAndReconfigure() {
        val stage = RoomAmbienceStage()
        stage.process(0.4f, -0.2f, 0f)
        assertEquals(0.4f, stage.outLeft, 1e-6f)
        assertEquals(-0.2f, stage.outRight, 1e-6f)

        stage.configureSampleRate(96_000)
        stage.process(0.9f, 0f, 0.8f)
        repeat(1500) {
            stage.process(0f, 0f, 0.8f)
            assertTrue(stage.outLeft.isFinite() && stage.outRight.isFinite())
        }
        // Check later reflection sample produces non-zero energy
        stage.reset()
        stage.process(1f, 0f, 1f)
        var tailEnergy = 0f
        repeat(2400) {
            stage.process(0f, 0f, 1f)
            tailEnergy += kotlin.math.abs(stage.outLeft) + kotlin.math.abs(stage.outRight)
        }
        assertTrue("Expected early reflection tail energy > 0", tailEnergy > 0.01f)
    }

    @Test
    fun crossfadeCurvePresets_endpointsAndMidpointsValid() {
        CrossfadeCurvePreset.entries.forEach { preset ->
            assertEquals("${preset.name} out(0)", 1f, preset.outgoingGain(0f), 0.001f)
            assertEquals("${preset.name} in(0)", 0f, preset.incomingGain(0f), 0.001f)
            assertEquals("${preset.name} out(1)", 0f, preset.outgoingGain(1f), 0.001f)
            assertEquals("${preset.name} in(1)", 1f, preset.incomingGain(1f), 0.001f)
            val midOut = preset.outgoingGain(0.5f)
            val midIn = preset.incomingGain(0.5f)
            assertTrue(midOut in 0f..1f && midIn in 0f..1f)
        }
        assertEquals(CrossfadeCurvePreset.SMOOTH_S_CURVE, CrossfadeCurvePreset.fromStored("SMOOTH_S_CURVE"))
        assertEquals(CrossfadeCurvePreset.EQUAL_POWER, CrossfadeCurvePreset.fromStored("invalid"))
    }

    @Test
    fun signalChain_includesTubeWarmthAndRoomAmbienceStages() {
        val track = sampleTrack("1", "Warmth Test", isLossless = true)
        val chain = buildAudioSignalChain(
            track = track,
            equalizerState = EqualizerState(),
            preampGainDb = 0f,
            stereoBalance = 0f,
            monoDownmixEnabled = false,
            volumeNormalizationEnabled = true,
            crossfeedEnabled = true,
            crossfeedStrength = 0.4f,
            nightCompressorEnabled = false,
            tubeWarmthStrength = 0.5f,
            roomAmbienceStrength = 0.35f
        )
        val tube = chain.firstOrNull { it.id == "tube" }
        val room = chain.firstOrNull { it.id == "room" }
        assertNotNull(tube)
        assertNotNull(room)
        assertTrue(tube!!.isActive && tube.detail.contains("50%"))
        assertTrue(room!!.isActive && room.detail.contains("35%"))
    }

    @Test
    fun albumTags_moodMixes_timeline_andChapters() {
        val sanitized = AlbumTagPresets.sanitizeMap(
            mapOf(
                "alb1" to listOf("  Focus  ", "focus", "Late Night", "   "),
                "alb2" to listOf("   ")
            )
        )
        assertEquals(listOf("Focus", "Late Night"), sanitized["alb1"])
        assertNull(sanitized["alb2"])

        val tracks = listOf(
            sampleTrack("1", "Fav", playCount = 5, isFavorite = true, durationMs = 240_000L, isLossless = true),
            sampleTrack("2", "New", playCount = 0, durationMs = 150_000L)
        )
        val mixes = computeHistoryMoodMixes(tracks)
        assertTrue(mixes.any { it.id == "history_high_rotation" })
        assertTrue(mixes.any { it.id == "history_deep_focus" })
        assertTrue(mixes.any { it.id == "history_rediscover" })

        val now = 10_000_000_000L
        val sections = groupHistoryByDay(
            allTracks = tracks,
            historyTimestamps = mapOf("1" to now - 1_000L, "2" to now - 90_000_000L),
            nowMs = now
        )
        assertEquals(listOf("Today", "Yesterday"), sections.map { it.label })

        val chapter = resolveActiveChapter(
            durationMs = 300_000L,
            positionMs = 150_000L,
            bookmarks = listOf(
                TrackBookmark(id = 1L, trackId = "1", positionMs = 10_000L, label = "Ch1", createdAt = 1L),
                TrackBookmark(id = 2L, trackId = "1", positionMs = 120_000L, label = "Ch2", createdAt = 2L),
                TrackBookmark(id = 3L, trackId = "1", positionMs = 240_000L, label = "Ch3", createdAt = 3L)
            )
        )
        assertNotNull(chapter)
        assertEquals("Ch2", chapter!!.label)
        assertEquals(3, chapter.index)
        assertEquals(4, chapter.totalChapters)
        assertEquals(10_000L, chapter.prevChapterMs)
        assertEquals(240_000L, chapter.nextChapterMs)
    }

    @Test
    fun phase21Components_renderAndInteract() {
        val track = sampleTrack("1", "Aurora", isLossless = true)
        var seekTarget: Long? = null
        var toggledTag: String? = null
        var startedScan = false
        var selectedCurve: CrossfadeCurvePreset? = null

        composeRule.setContent {
            SonicBloomTheme(darkTheme = false) {
                Column {
                    PlaylistCollageArtwork(
                        artUris = listOf("a", "b", "c", "d"),
                        playlistName = "Mix",
                        size = 56.dp,
                        shape = RoundedCornerShape(12.dp)
                    )
                    AudiobookChapterBar(
                        chapter = resolveActiveChapter(
                            durationMs = 200_000L,
                            positionMs = 60_000L,
                            bookmarks = listOf(
                                TrackBookmark(id = 1L, trackId = "1", positionMs = 0L, label = "Part 1", createdAt = 1L),
                                TrackBookmark(id = 2L, trackId = "1", positionMs = 100_000L, label = "Part 2", createdAt = 2L)
                            )
                        )!!,
                        onSeekTo = { seekTarget = it }
                    )
                    AlbumTagChipsRow(
                        selectedTags = listOf("Focus"),
                        onToggleTag = { toggledTag = it }
                    )
                    CrossfadeCurveControls(
                        selectedCurve = CrossfadeCurvePreset.EQUAL_POWER,
                        fadeOnPauseEnabled = true,
                        onSelectCurve = { selectedCurve = it },
                        onFadeOnPauseChange = {}
                    )
                    BatchReplayGainSheetContent(
                        progress = BatchReplayGainProgress(isScanning = false, completed = 0, total = 0),
                        totalLibraryTracks = 10,
                        onStartScan = { startedScan = true },
                        onCancelScan = {},
                        onDismiss = {}
                    )
                    RecentlyPlayedTimelineContent(
                        sections = groupHistoryByDay(listOf(track), mapOf("1" to 5_000L), nowMs = 6_000L),
                        onPlayTrack = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("playlist_collage_Mix").assertIsDisplayed()
        composeRule.onNodeWithTag("audiobook_chapter_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("chapter_next_button").performClick()
        assertEquals(100_000L, seekTarget)

        composeRule.onNodeWithTag("album_tag_chip_chill").performClick()
        assertEquals("Chill", toggledTag)

        composeRule.onNodeWithTag("crossfade_curve_smooth_s_curve").performClick()
        assertEquals(CrossfadeCurvePreset.SMOOTH_S_CURVE, selectedCurve)

        composeRule.onNodeWithTag("batch_replaygain_start").performClick()
        assertTrue(startedScan)

        composeRule.onNodeWithTag("timeline_section_today").assertIsDisplayed()
    }

    @Test
    fun bedsideAndDriveMode_liquidGlassRender() {
        val track = sampleTrack("9", "Night Drive", isFavorite = true)
        val state = PlaybackUiState(currentTrack = track, isPlaying = true, durationMs = 240_000L, positionMs = 45_000L)

        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Column {
                    BedsideClockScreen(
                        playbackState = state,
                        onClose = {},
                        onTogglePlayPause = {},
                        onSkipPrevious = {},
                        onSkipNext = {},
                        onOpenSleepTimer = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("bedside_play_pause_button").assertIsDisplayed()
    }

    @Test
    fun driveMode_liquidGlassRender() {
        val track = sampleTrack("9", "Sunset Cruise", isFavorite = true)
        val state = PlaybackUiState(currentTrack = track, isPlaying = true, durationMs = 240_000L, positionMs = 45_000L)

        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                DriveModeScreen(
                    playbackState = state,
                    onClose = {},
                    onTogglePlayPause = {},
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onToggleFavorite = {}
                )
            }
        }
        composeRule.onNodeWithTag("drive_mode_play_pause").assertIsDisplayed()
        composeRule.onNodeWithTag("drive_mode_rewind_15").assertIsDisplayed()
        composeRule.onNodeWithTag("drive_mode_forward_15").assertIsDisplayed()
    }
}
