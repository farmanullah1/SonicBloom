package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PlayerPreferences
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.DeviceEqProfile
import com.example.data.model.DuplicateGroup
import com.example.data.model.SleepTimerState
import com.example.data.model.ThemeMode
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackSortOption
import com.example.playback.AudioEffectManager
import com.example.playback.StereoBalanceAudioProcessor
import com.example.ui.components.DuplicateTracksSheet
import com.example.ui.components.LiveSpectrumStage
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.StereoVuMeterStrip
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.viewmodel.computeGlobalSearchResults
import com.example.ui.viewmodel.computeLibraryUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3ImprovementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleDuplicates(): List<AudioTrack> = listOf(
        AudioTrack(
            id = "dup_mp3",
            contentUri = "content://media/external/audio/media/101",
            title = "Midnight Echoes",
            artist = "Kairo Vance",
            album = "Afterglow",
            albumId = 20L,
            durationMs = 210_000L,
            albumArtUri = null,
            folderName = "Downloads",
            mimeType = "audio/mpeg",
            bitrateKbps = 192,
            sizeBytes = 5_100_000L,
            dateAddedSec = 1_700_000_000L
        ),
        AudioTrack(
            id = "dup_flac",
            contentUri = "content://media/external/audio/media/102",
            title = "Midnight Echoes",
            artist = "Kairo Vance",
            album = "Afterglow",
            albumId = 20L,
            durationMs = 210_000L,
            albumArtUri = null,
            folderName = "HiRes",
            mimeType = "audio/flac",
            bitrateKbps = 1024,
            sizeBytes = 29_400_000L,
            dateAddedSec = 1_700_000_050L
        )
    )

    @Test
    fun stereoBalanceAudioProcessor_sharedMeterIsolation_gatesNonPublisherUpdates() {
        val primary = StereoBalanceAudioProcessor().apply { isMeterPublisher = true }
        val staging = StereoBalanceAudioProcessor(externalMeterRef = primary.sharedMeterReference()).apply {
            isMeterPublisher = false
        }

        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        primary.configure(format)
        primary.flush()
        staging.configure(format)
        staging.flush()

        val loudBuffer = ByteBuffer.allocateDirect(64).order(ByteOrder.LITTLE_ENDIAN).apply {
            repeat(16) {
                putShort(18000)
                putShort(18000)
            }
            flip()
        }
        primary.queueInput(loudBuffer)
        val afterPrimary = primary.getMeterSnapshot()
        assertTrue(afterPrimary.leftLevel > 0.1f)
        assertEquals(afterPrimary, staging.getMeterSnapshot())

        // Inactive staging processor resetting or processing silence must not clobber active meters
        staging.resetMeters()
        assertEquals(afterPrimary, primary.getMeterSnapshot())

        val silentBuffer = ByteBuffer.allocateDirect(64).order(ByteOrder.LITTLE_ENDIAN).apply {
            repeat(32) { putShort(0) }
            flip()
        }
        staging.queueInput(silentBuffer)
        assertEquals(afterPrimary, primary.getMeterSnapshot())
    }

    @Test
    fun audioEffectManager_preservesDspPresetLabelsAndBands() {
        val processor = StereoBalanceAudioProcessor()
        val manager = AudioEffectManager(processor)

        val customBands = listOf(400, 300, 150, 0, -100, 100, 250, 350, 450, 500)
        manager.setDspBandLevels(customBands, presetName = "Custom")
        assertEquals("Custom", manager.state.value.activePreset)
        assertEquals(customBands, processor.getDspBandLevelsMb())

        manager.applyDeviceProfile(
            DeviceEqProfile(
                route = AudioOutputRoute.BLUETOOTH,
                dspBandLevelsMb = listOf(200, 150, 0, -50, 0, 100, 200, 250, 300, 350),
                stereoWidth = 1.25f,
                bassBoostStrength = 300,
                virtualizerStrength = 150
            )
        )
        assertEquals("Device: Bluetooth", manager.state.value.activePreset)
        assertEquals(1.25f, processor.getStereoWidth(), 0.001f)
    }

    @Test
    fun preferencesRepository_persistsQueueHistoryAndSleepAutoBookmark() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = PreferencesRepository(context)

        repo.setSleepTimerAutoBookmark(true)
        assertTrue(repo.preferences.first().sleepTimerAutoBookmark)

        repo.savePlaybackSession(
            queueTrackIds = listOf("t1", "t2"),
            currentIndex = 1,
            positionMs = 45_000L,
            lastTrackTitle = "Midnight Echoes",
            lastTrackArtist = "Kairo Vance",
            lastTrackArtUri = null,
            isPlaying = false,
            queueHistoryIds = listOf("t0", "t9")
        )
        val snapshot = repo.getSavedPlaybackSession()
        assertEquals(listOf("t0", "t9"), snapshot.queueHistoryIds)
        assertEquals(listOf("t1", "t2"), snapshot.queueTrackIds)
        assertEquals(1, snapshot.currentIndex)

        repo.setSleepTimerAutoBookmark(false)
    }

    @Test
    fun sleepTimerDialog_rendersAndTogglesAutoBookmarkSwitch() {
        var toggledAutoBookmark: Boolean? = null

        composeTestRule.setContent {
            SonicBloomTheme {
                SleepTimerDialog(
                    sleepTimer = SleepTimerState(autoBookmarkOnSleep = false),
                    onDismiss = {},
                    onSelectMinutes = {},
                    onSelectEndOfTrack = {},
                    onCancelTimer = {},
                    onToggleAutoBookmark = { toggledAutoBookmark = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("sleep_timer_auto_bookmark_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(true, toggledAutoBookmark)
    }

    @Test
    fun duplicateTracksSheet_highlightsBestQualityCopyAndExcludesFolder() {
        var excludedFolder: String? = null
        val duplicates = sampleDuplicates()

        composeTestRule.setContent {
            SonicBloomTheme {
                DuplicateTracksSheet(
                    groups = listOf(
                        DuplicateGroup(
                            key = "midnight_echoes",
                            reason = "Same title & artist",
                            tracks = duplicates
                        )
                    ),
                    onPlayTrack = {},
                    onExcludeFolder = { excludedFolder = it },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("duplicate_best_dup_flac").assertIsDisplayed()
        composeTestRule.onNodeWithTag("duplicate_best_dup_mp3").assertDoesNotExist()
        composeTestRule.onNodeWithTag("duplicate_exclude_Downloads").performClick()

        assertEquals("Downloads", excludedFolder)
    }

    @Test
    fun reduceMotionSpectrumAndVuMeter_renderStaticContourWhenEnabled() {
        composeTestRule.setContent {
            SonicBloomTheme {
                LiveSpectrumStage(
                    meter = AudioMeterSnapshot(
                        leftLevel = 0.7f,
                        rightLevel = 0.65f,
                        spectrumBands = List(16) { 0.5f }
                    ),
                    isPlaying = true,
                    accentColor = Color(0xFF00BFA5),
                    secondaryColor = Color(0xFFFF8A65),
                    stageSize = 180.dp,
                    reduceMotion = true
                )
                StereoVuMeterStrip(
                    meter = AudioMeterSnapshot(leftLevel = 0.9f, rightLevel = 0.85f),
                    accentColor = Color(0xFF00BFA5),
                    secondaryColor = Color(0xFFFF8A65),
                    reduceMotion = true
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("STATIC SPECTRUM").assertIsDisplayed()
        composeTestRule.onNodeWithTag("np_live_vu_meter").assertIsDisplayed()
    }

    @Test
    fun extractedLibraryUiStateComputer_filtersSortsAndSearchesCorrectly() {
        val tracks = sampleDuplicates()
        val state = computeLibraryUiState(
            rawTracks = tracks,
            playlists = emptyList(),
            isScanning = false,
            query = "midnight",
            browseQuery = "",
            filterOption = TrackFilterOption.LOSSLESS,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.ALBUMS,
            hasPerm = true,
            libError = null,
            themeMode = ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = PlayerPreferences()
        )

        assertEquals(listOf("dup_flac"), state.filteredTracks.map { it.id })
        assertEquals(2, state.allTracks.size)

        val searchResults = computeGlobalSearchResults("kairo", state)
        assertEquals(2, searchResults.tracks.size)
        assertEquals(1, searchResults.artists.size)
    }
}
