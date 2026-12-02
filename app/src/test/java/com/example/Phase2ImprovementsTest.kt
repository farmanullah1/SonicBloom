package com.example

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioTrack
import com.example.data.model.SmartPlaylistRule
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartRuleField
import com.example.ui.components.BatchSelectionBar
import com.example.ui.components.PlayingWaveformIndicator
import com.example.ui.components.SmartPlaylistBuilderSheet
import com.example.ui.components.SpinningVinylDiscStage
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioSettingsSheet
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.SmartPlaylistEvaluator
import com.example.ui.viewmodel.LibraryUiState
import com.example.widget.SonicBloomWidgetProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2ImprovementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTracks(): List<AudioTrack> = listOf(
        AudioTrack(
            id = "t1",
            contentUri = "content://media/external/audio/media/1",
            title = "Velvet Horizon",
            artist = "Kairo Vance",
            album = "Afterglow",
            albumId = 10L,
            durationMs = 215_000L,
            albumArtUri = null,
            folderName = "Lossless",
            mimeType = "audio/flac",
            bitrateKbps = 960,
            sizeBytes = 28_000_000L,
            dateAddedSec = 1_700_000_000L,
            playCount = 0,
            year = 2024
        ),
        AudioTrack(
            id = "t2",
            contentUri = "content://media/external/audio/media/2",
            title = "Neon Drift",
            artist = "Elena Mercer",
            album = "Midnight",
            albumId = 11L,
            durationMs = 190_000L,
            albumArtUri = null,
            folderName = "Singles",
            mimeType = "audio/mpeg",
            bitrateKbps = 320,
            sizeBytes = 7_500_000L,
            dateAddedSec = 1_700_000_100L,
            playCount = 4,
            year = 2018
        ),
        AudioTrack(
            id = "t3",
            contentUri = "content://media/external/audio/media/3",
            title = "Dusty Echoes",
            artist = "Kairo Quartet",
            album = "Vault",
            albumId = 12L,
            durationMs = 240_000L,
            albumArtUri = null,
            folderName = "Archive",
            mimeType = "audio/mpeg",
            bitrateKbps = 192,
            sizeBytes = 5_200_000L,
            dateAddedSec = 1_700_000_200L,
            playCount = 1,
            year = 2021
        )
    )

    @Test
    fun smartPlaylistEvaluator_supportsArtistYearBitrateAndNeverPlayedRules() {
        val tracks = sampleTracks()

        val artistMatches = SmartPlaylistEvaluator.matchingTracks(
            tracks,
            SmartPlaylistRuleSet(
                matchAll = true,
                rules = listOf(SmartPlaylistRule(SmartRuleField.ARTIST_CONTAINS, "kairo"))
            )
        )
        assertEquals(listOf("t1", "t3"), artistMatches.map { it.id })

        val yearMatches = SmartPlaylistEvaluator.matchingTracks(
            tracks,
            SmartPlaylistRuleSet(
                matchAll = true,
                rules = listOf(SmartPlaylistRule(SmartRuleField.YEAR_AT_LEAST, "2021"))
            )
        )
        assertEquals(listOf("t1", "t3"), yearMatches.map { it.id })

        val bitrateMatches = SmartPlaylistEvaluator.matchingTracks(
            tracks,
            SmartPlaylistRuleSet(
                matchAll = true,
                rules = listOf(SmartPlaylistRule(SmartRuleField.BITRATE_AT_LEAST, "320"))
            )
        )
        assertEquals(listOf("t1", "t2"), bitrateMatches.map { it.id })

        val neverPlayedOnly = SmartPlaylistEvaluator.matchingTracks(
            tracks,
            SmartPlaylistRuleSet(
                matchAll = true,
                rules = listOf(SmartPlaylistRule(SmartRuleField.NEVER_PLAYED, "true"))
            )
        )
        assertEquals(listOf("t1"), neverPlayedOnly.map { it.id })

        val alreadyPlayedOnly = SmartPlaylistEvaluator.matchingTracks(
            tracks,
            SmartPlaylistRuleSet(
                matchAll = true,
                rules = listOf(SmartPlaylistRule(SmartRuleField.NEVER_PLAYED, "false"))
            )
        )
        assertEquals(listOf("t2", "t3"), alreadyPlayedOnly.map { it.id })
    }

    @Test
    fun smartPlaylistBuilderSheet_selectsNeverPlayedRuleAndSaves() {
        var savedName: String? = null
        var savedRuleSet: SmartPlaylistRuleSet? = null

        composeTestRule.setContent {
            SonicBloomTheme {
                SmartPlaylistBuilderSheet(
                    allTracks = sampleTracks(),
                    initialPlaylist = null,
                    onSave = { _, name, ruleSet ->
                        savedName = name
                        savedRuleSet = ruleSet
                    },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("smart_builder_name_input").performTextInput("Fresh Gems")
        composeTestRule.onNodeWithTag("smart_builder_rule_field_0").performClick()
        composeTestRule.onNodeWithText("Never Played").performClick()
        composeTestRule.onNodeWithText("Unplayed only").assertIsDisplayed()
        composeTestRule.onNodeWithText("Played >= 1x").performClick()
        composeTestRule.onNodeWithTag("smart_builder_save_button").performScrollTo().performClick()

        assertEquals("Fresh Gems", savedName)
        assertEquals(SmartRuleField.NEVER_PLAYED, savedRuleSet?.rules?.firstOrNull()?.field)
        assertEquals("false", savedRuleSet?.rules?.firstOrNull()?.value)
    }

    @Test
    fun preferencesRepository_persistsReduceMotionToggle() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = PreferencesRepository(context)

        repo.setReduceMotionEnabled(true)
        assertTrue(repo.preferences.first().reduceMotionEnabled)

        repo.setReduceMotionEnabled(false)
    }

    @Test
    fun studioSettingsSheet_togglesReduceMotionSwitch() {
        var reduceMotionToggledTo: Boolean? = null

        composeTestRule.setContent {
            SonicBloomTheme {
                StudioSettingsSheet(
                    libraryState = LibraryUiState(reduceMotionEnabled = false),
                    onDismiss = {},
                    onSelectThemeMode = {},
                    onOpenEqualizer = {},
                    onRescanLibrary = {},
                    onImportAudioFiles = {},
                    onReduceMotionChange = { reduceMotionToggledTo = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("settings_reduce_motion_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(true, reduceMotionToggledTo)
    }

    @Test
    fun reduceMotionStages_renderStablyWithoutBlockingUiThread() {
        composeTestRule.setContent {
            SonicBloomTheme {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    SpinningVinylDiscStage(
                        albumArtUri = null,
                        isPlaying = true,
                        accentColor = Color(0xFFFFB300),
                        stageSize = 240.dp,
                        artSize = 160.dp,
                        reduceMotion = true
                    )
                    PlayingWaveformIndicator(
                        isPlaying = true,
                        color = Color(0xFFFFB300),
                        reduceMotion = true
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("np_vinyl_stage").assertIsDisplayed()
    }

    @Test
    fun widgetProvider_updateWidgetsWithFavoriteFlag_succeeds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SonicBloomWidgetProvider.updateWidgets(
            context = context,
            title = "Velvet Horizon",
            artist = "Kairo Vance",
            artUri = null,
            isPlaying = true,
            isFavorite = true
        )
        SonicBloomWidgetProvider.updateWidgets(
            context = context,
            title = "Velvet Horizon",
            artist = "Kairo Vance",
            artUri = null,
            isPlaying = false,
            isFavorite = false
        )
    }

    @Test
    fun extractedLibraryFeedbackComponents_renderAndInvokeCallbacks() {
        var selectAllClicked = false
        var emptyActionClicked = false

        composeTestRule.setContent {
            SonicBloomTheme {
                BatchSelectionBar(
                    selectedCount = 3,
                    onSelectAll = { selectAllClicked = true },
                    onPlayNext = {},
                    onAddToQueue = {},
                    onAddToPlaylist = {},
                    onClearSelection = {}
                )
                StudioEmptyState(
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null
                        )
                    },
                    title = "Empty Vault",
                    subtitle = "No audio tracks scanned yet.",
                    action = {
                        androidx.compose.material3.Button(onClick = { emptyActionClicked = true }) {
                            Text("Scan Now")
                        }
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("batch_selection_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("batch_select_all_button").performClick()
        assertTrue(selectAllClicked)

        composeTestRule.onNodeWithText("Empty Vault").assertIsDisplayed()
        composeTestRule.onNodeWithText("Scan Now").performClick()
        assertTrue(emptyActionClicked)
    }
}
