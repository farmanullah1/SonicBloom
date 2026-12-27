package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.TrackAudioMemory
import com.example.data.model.TrackBookmark
import com.example.data.model.collectionThemeKeyForAlbum
import com.example.data.model.collectionThemeKeyForPlaylist
import com.example.data.model.normalizeGenreKey
import com.example.ui.components.EqualizerGenreBindingsCard
import com.example.ui.components.PlaybackSpeedDialog
import com.example.ui.components.SettingsCollectionOverridesCard
import com.example.ui.components.TrackBookmarksSheet
import com.example.ui.screens.NowPlayingChapterStrip
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.ChapterNavigator
import com.example.ui.util.CueSheetParser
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase14ImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun trackAudioMemory_sanitizesBoundsAndDetectsDefault() {
        val defaultMem = TrackAudioMemory()
        assertTrue(defaultMem.isDefault)

        val extreme = TrackAudioMemory(speed = 9.0f, pitch = Float.NaN, preampGainDb = -30.0f).sanitized()
        assertEquals(2.0f, extreme.speed, 0.001f)
        assertEquals(1.0f, extreme.pitch, 0.001f)
        assertEquals(-12.0f, extreme.preampGainDb, 0.001f)
        assertFalse(extreme.isDefault)

        val nearDefault = TrackAudioMemory(speed = 1.005f, pitch = 0.998f, preampGainDb = 0.01f).sanitized()
        assertTrue(nearDefault.isDefault)
    }

    @Test
    fun normalizeGenreKey_collapsesWhitespaceAndCase() {
        assertEquals("drum and bass", normalizeGenreKey("  Drum  and   BASS "))
        assertEquals("", normalizeGenreKey("   "))
        assertEquals("ambient", normalizeGenreKey("Ambient"))
    }

    @Test
    fun cueSheetParser_handlesBomQuotes75fpsAndMalformedLines() {
        val cueText = "\uFEFF" + """
            TITLE "Midnight Radio Mix"
            FILE "mix.flac" WAVE
              TRACK 02 AUDIO
                TITLE "Second Drop"
                PERFORMER "DJ Nova"
                INDEX 01 05:30:37
              TRACK 01 AUDIO
                TITLE "Opening Intro"
                PERFORMER "Host"
                INDEX 01 00:00:00
              TRACK 03 AUDIO
                TITLE "Broken Time"
                INDEX 01 bad:time
        """.trimIndent()

        val chapters = CueSheetParser.parse(cueText)
        assertEquals(2, chapters.size)
        // Sorted by timestamp ascending
        assertEquals(0L, chapters[0].positionMs)
        assertEquals("Host — Opening Intro", chapters[0].displayLabel)
        // 5m 30s + 37/75s = 330000 + 493 = 330493 ms
        assertEquals(330_493L, chapters[1].positionMs)
        assertEquals("DJ Nova — Second Drop", chapters[1].displayLabel)
    }

    @Test
    fun chapterNavigator_respectsRestartThresholdAndBounds() {
        val chapters = listOf(
            TrackBookmark(id = 1L, trackId = "t1", positionMs = 0L, label = "Opening", createdAt = 1L),
            TrackBookmark(id = 2L, trackId = "t1", positionMs = 60_000L, label = "Drop", createdAt = 2L),
            TrackBookmark(id = 3L, trackId = "t1", positionMs = 180_000L, label = "Outro", createdAt = 3L)
        )
        assertEquals(-1, ChapterNavigator.activeChapterIndex(emptyList(), 10_000L))
        assertEquals(0, ChapterNavigator.activeChapterIndex(chapters, 15_000L))
        assertEquals(1, ChapterNavigator.activeChapterIndex(chapters, 60_000L))
        assertEquals(2, ChapterNavigator.activeChapterIndex(chapters, 200_000L))

        // Within 2.5s of chapter start -> jump to previous chapter
        assertEquals(0L, ChapterNavigator.previousChapterTargetMs(chapters, 61_200L))
        // Past 2.5s into chapter -> restart current chapter
        assertEquals(60_000L, ChapterNavigator.previousChapterTargetMs(chapters, 65_000L))
        // First chapter within 2.5s -> restarts at 0L
        assertEquals(0L, ChapterNavigator.previousChapterTargetMs(chapters, 500L))

        assertEquals(60_000L, ChapterNavigator.nextChapterTargetMs(chapters, 15_000L))
        assertEquals(180_000L, ChapterNavigator.nextChapterTargetMs(chapters, 65_000L))
        assertNull(ChapterNavigator.nextChapterTargetMs(chapters, 185_000L))
    }

    @Test
    fun equalizerGenreBindingsCard_togglesAndBindsGenrePreset() {
        var toggled = false
        var boundGenre = ""
        var boundPreset: String? = null

        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    EqualizerGenreBindingsCard(
                        autoSwitchEnabled = true,
                        genreEqBindings = mapOf("rock" to "Rock"),
                        availableGenres = listOf("Electronic", "Rock"),
                        allPresets = listOf("Flat", "Rock", "Bass Boost"),
                        currentTrackGenre = "Electronic",
                        onToggleAutoSwitch = { toggled = it },
                        onSetGenreBinding = { g, p ->
                            boundGenre = g
                            boundPreset = p
                        }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("eq_genre_bindings_card").assertIsDisplayed()
        composeRule.onNodeWithTag("eq_genre_preset_bass_boost").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Electronic", boundGenre)
        assertEquals("Bass Boost", boundPreset)

        composeRule.onNodeWithTag("eq_auto_switch_genre_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(toggled)
    }

    @Test
    fun playbackSpeedDialog_showsSavedMemoryBadgeAndResets() {
        var resetClicked = false
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                PlaybackSpeedDialog(
                    currentSpeed = 1.25f,
                    currentPitch = 1.0f,
                    hasSavedTrackMemory = true,
                    savedPreampDb = 2.5f,
                    onDismiss = {},
                    onSelectSpeed = {},
                    onResetTrackMemory = { resetClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("track_memory_saved_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Saved for this track • Preamp +2.5 dB").assertIsDisplayed()
        composeRule.onNodeWithTag("track_memory_reset_button").performClick()
        composeRule.waitForIdle()
        assertTrue(resetClicked)
    }

    @Test
    fun trackBookmarksSheet_displaysChapterCountAndTriggersCueImport() {
        var cueImportClicked = false
        val sample = listOf(
            TrackBookmark(id = 1L, trackId = "t1", positionMs = 0L, label = "Intro", createdAt = 1L),
            TrackBookmark(id = 2L, trackId = "t1", positionMs = 60_000L, label = "Peak", createdAt = 2L)
        )

        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                TrackBookmarksSheet(
                    trackTitle = "Late Night Set",
                    currentPositionMs = 65_000L,
                    bookmarks = sample,
                    onAddBookmark = {},
                    onSeekToBookmark = {},
                    onDeleteBookmark = {},
                    onDismiss = {},
                    onImportCueFile = { cueImportClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("bookmarks_count_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("bookmarks_import_cue_button").performClick()
        composeRule.waitForIdle()
        assertTrue(cueImportClicked)
    }

    @Test
    fun settingsCollectionOverridesCard_countsPlaylistAndAlbumAndToggles() {
        var toggledTo: Boolean? = null
        val state = LibraryUiState(
            collectionThemeOverridesEnabled = true,
            collectionThemeOverrides = mapOf(
                collectionThemeKeyForPlaylist(1L) to "Midnight OLED",
                collectionThemeKeyForAlbum("Discovery", "Daft Punk") to "Neon Studio"
            )
        )

        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SettingsCollectionOverridesCard(
                        libraryState = state,
                        onCollectionThemeOverridesChange = { toggledTo = it }
                    )
                }
            }
        }

        composeRule.onNodeWithText("On • 2 saved (1 playlist, 1 album)").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_collection_overrides_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_collection_overrides_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(false, toggledTo)
    }

    @Test
    fun nowPlayingChapterStrip_jumpsPrevAndNext() {
        var jumpedTo: Long? = null
        val bookmarks = listOf(
            TrackBookmark(id = 1L, trackId = "t1", positionMs = 0L, label = "Opening", createdAt = 1L),
            TrackBookmark(id = 2L, trackId = "t1", positionMs = 60_000L, label = "Breakdown", createdAt = 2L),
            TrackBookmark(id = 3L, trackId = "t1", positionMs = 120_000L, label = "Outro", createdAt = 3L)
        )

        composeRule.setContent {
            SonicBloomTheme(darkTheme = true) {
                NowPlayingChapterStrip(
                    bookmarks = bookmarks,
                    positionMs = 61_000L,
                    accentColor = Color(0xFF4FD1C5),
                    outlineColor = Color.Gray,
                    onSeekTo = { jumpedTo = it },
                    onOpenBookmarks = {}
                )
            }
        }

        composeRule.onNodeWithTag("np_chapter_strip").assertIsDisplayed()
        composeRule.onNodeWithText("Breakdown").assertIsDisplayed()

        composeRule.onNodeWithTag("np_chapter_next_button").performClick()
        composeRule.waitForIdle()
        assertEquals(120_000L, jumpedTo)

        composeRule.onNodeWithTag("np_chapter_prev_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0L, jumpedTo)
    }
}
