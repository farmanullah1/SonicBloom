package com.example

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DailyListeningStatEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.ImportedTrackEntity
import com.example.data.local.PlayerPreferences
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.SonicBloomDatabase
import com.example.data.local.TrackLyricsEntity
import com.example.data.local.TrackMetadataOverrideEntity
import com.example.data.model.AudioTrack
import com.example.data.model.BrowseTab
import com.example.data.model.DuplicateGroup
import com.example.data.model.ThemeMode
import com.example.data.model.TrackFilterOption
import com.example.data.model.TrackSortOption
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.PlaybackUiState
import com.example.ui.components.DuplicateTracksSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.viewmodel.LibraryProjectionCache
import com.example.ui.viewmodel.computeLibraryUiState
import com.example.widget.SonicBloomWidgetProvider
import com.example.widget.WidgetLayoutTier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6ImprovementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String = "Aurora Drift",
        artist: String = "Kairo Vance",
        album: String = "Nocturne",
        folderName: String = "Studio",
        mimeType: String = "audio/flac",
        bitrateKbps: Int? = 960,
        sampleRateHz: Int? = 48_000,
        sizeBytes: Long = 24_000_000L,
        durationMs: Long = 180_000L,
        playCount: Int = 2,
        isImported: Boolean = false
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = 42L,
        durationMs = durationMs,
        albumArtUri = null,
        folderName = folderName,
        mimeType = mimeType,
        bitrateKbps = bitrateKbps,
        sizeBytes = sizeBytes,
        dateAddedSec = 1_750_000_000L,
        genre = "Electronic",
        year = 2024,
        playCount = playCount,
        sampleRateHz = sampleRateHz,
        isImported = isImported
    )

    @Test
    fun widgetTiersAndLayouts_renderCompactAndExpandedVariantsWithTimersAndSafeNulls() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parent = FrameLayout(context)

        assertEquals(WidgetLayoutTier.COMPACT, SonicBloomWidgetProvider.resolveWidgetTier(180, 68))
        assertEquals(WidgetLayoutTier.STANDARD, SonicBloomWidgetProvider.resolveWidgetTier(250, 68))
        assertEquals(WidgetLayoutTier.EXPANDED, SonicBloomWidgetProvider.resolveWidgetTier(280, 130))

        val bundleCompact = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 190)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
        }
        assertEquals(WidgetLayoutTier.COMPACT, SonicBloomWidgetProvider.resolveWidgetTier(bundleCompact))

        val compactViews = SonicBloomWidgetProvider.buildRemoteViews(
            context = context,
            title = "Midnight",
            artist = "Solaris",
            artUri = null,
            isPlaying = true,
            isFavorite = true,
            positionMs = 60_000L,
            durationMs = 120_000L,
            layoutTier = WidgetLayoutTier.COMPACT
        )
        val inflatedCompact = compactViews.apply(context, parent)
        val compactProgress = inflatedCompact.findViewById<ProgressBar>(R.id.widget_progress)
        assertEquals(View.VISIBLE, compactProgress.visibility)
        assertEquals(500, compactProgress.progress)
        assertNull(inflatedCompact.findViewById<View>(R.id.widget_btn_favorite))

        val expandedViews = SonicBloomWidgetProvider.buildRemoteViews(
            context = context,
            title = "Midnight",
            artist = "Solaris",
            artUri = null,
            isPlaying = true,
            isFavorite = true,
            positionMs = 90_000L,
            durationMs = 180_000L,
            layoutTier = WidgetLayoutTier.EXPANDED
        )
        val inflatedExpanded = expandedViews.apply(context, parent)
        assertEquals(View.VISIBLE, inflatedExpanded.findViewById<ProgressBar>(R.id.widget_progress).visibility)
        assertEquals(500, inflatedExpanded.findViewById<ProgressBar>(R.id.widget_progress).progress)
        val elapsedView = inflatedExpanded.findViewById<TextView>(R.id.widget_time_elapsed)
        val totalView = inflatedExpanded.findViewById<TextView>(R.id.widget_time_total)
        assertEquals(View.VISIBLE, elapsedView.visibility)
        assertEquals(View.VISIBLE, totalView.visibility)
        assertEquals("01:30", elapsedView.text.toString())
        assertEquals("03:00", totalView.text.toString())

        val idleExpanded = SonicBloomWidgetProvider.buildRemoteViews(
            context = context,
            title = "No Track",
            artist = "Tap to browse",
            artUri = null,
            isPlaying = false,
            isFavorite = false,
            positionMs = 0L,
            durationMs = 0L,
            layoutTier = WidgetLayoutTier.EXPANDED
        ).apply(context, parent)
        assertEquals(View.GONE, idleExpanded.findViewById<ProgressBar>(R.id.widget_progress).visibility)
        assertEquals(View.GONE, idleExpanded.findViewById<TextView>(R.id.widget_time_elapsed).visibility)
        assertEquals(View.GONE, idleExpanded.findViewById<TextView>(R.id.widget_time_total).visibility)
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Config(sdk = [36], qualifiers = "w800dp-h600dp")
    @Test
    fun miniPlayerBar_supportsWideTimestampsAndScrubSeek_andNowPlayingFlickDismisses() {
        var seekTargetMs: Long? = null
        val track = sampleTrack("t1")

        composeTestRule.setContent {
            SonicBloomTheme {
                Box(modifier = Modifier.width(560.dp)) {
                    MiniPlayerBar(
                        playbackState = PlaybackUiState(
                            currentTrack = track,
                            isPlaying = true,
                            positionMs = 60_000L,
                            durationMs = 180_000L
                        ),
                        onOpenNowPlaying = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onToggleFavorite = {},
                        onSeekTo = { seekTargetMs = it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("mini_player_time_label", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("01:00 / 03:00")
        composeTestRule.onNodeWithTag("mini_player_scrub_bar", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        assertEquals(90_000L, seekTargetMs)
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Test
    fun nowPlayingScreen_headerSwipeDownDismisses() {
        var closed = false
        val track = sampleTrack("t1")

        composeTestRule.setContent {
            SonicBloomTheme {
                NowPlayingScreen(
                    playbackState = PlaybackUiState(
                        currentTrack = track,
                        isPlaying = true,
                        positionMs = 30_000L,
                        durationMs = 180_000L
                    ),
                    onClose = { closed = true },
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onOpenEqualizer = {},
                    onOpenSleepTimer = {},
                    onOpenSpeedDialog = {},
                    onOpenQueue = {},
                    onMoreOptions = {},
                    onClearError = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("now_playing_header").performTouchInput {
            swipeDown(startY = centerY - 20f, endY = centerY + 120f, durationMillis = 60)
        }
        composeTestRule.waitForIdle()
        assertTrue(closed)
    }

    @Test
    fun libraryProjectionCache_skipsStructuralAndInsightsRebuildForVolatileTrackUpdates() {
        val cache = LibraryProjectionCache()
        val initialTracks = listOf(
            sampleTrack("t1", title = "Aurora", artist = "Solaris", album = "Dawn", folderName = "Studio"),
            sampleTrack("t2", title = "Beacon", artist = "Kairo", album = "Dusk", folderName = "Podcasts")
        )
        val prefs = PlayerPreferences()
        val stats = listOf(DailyListeningStatEntity(epochDay = 20_000L, playCount = 3, listeningMs = 240_000L))

        val firstState = computeLibraryUiState(
            rawTracks = initialTracks,
            playlists = emptyList(),
            isScanning = false,
            query = "",
            browseQuery = "",
            filterOption = TrackFilterOption.ALL,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.ALBUMS,
            hasPerm = true,
            libError = null,
            themeMode = ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = prefs,
            dailyStats = stats,
            projectionCache = cache
        )
        assertEquals(1, cache.catalogProjectionComputations)
        assertEquals(1, cache.structuralGroupingComputations)
        assertEquals(1, cache.insightsComputations)
        assertEquals(2, firstState.albums.size)

        // Mutate volatile track fields (rating, moodTags, resumePositionMs, sampleRateHz, replayGainDb)
        val volatileTracks = listOf(
            initialTracks[0].copy(
                rating = 5,
                moodTags = listOf("Chill", "Late Night"),
                resumePositionMs = 45_000L,
                sampleRateHz = 96_000,
                channelCount = 2,
                replayGainDb = -3.2f
            ),
            initialTracks[1]
        )
        val secondState = computeLibraryUiState(
            rawTracks = volatileTracks,
            playlists = emptyList(),
            isScanning = false,
            query = "",
            browseQuery = "",
            filterOption = TrackFilterOption.ALL,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.ALBUMS,
            hasPerm = true,
            libError = null,
            themeMode = ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = prefs,
            dailyStats = stats,
            projectionCache = cache
        )
        assertEquals(2, cache.catalogProjectionComputations)
        assertEquals(1, cache.structuralGroupingComputations)
        assertEquals(1, cache.insightsComputations)
        assertEquals(5, secondState.allTracks.first().rating)
        assertEquals(45_000L, secondState.allTracks.first().resumePositionMs)

        // Mutating a structural field (genre) must trigger structural rebuild while insights remain cached
        val structuralTracks = listOf(
            volatileTracks[0].copy(genre = "Ambient"),
            volatileTracks[1]
        )
        computeLibraryUiState(
            rawTracks = structuralTracks,
            playlists = emptyList(),
            isScanning = false,
            query = "",
            browseQuery = "",
            filterOption = TrackFilterOption.ALL,
            sortOption = TrackSortOption.TITLE,
            sortAscending = true,
            browseTab = BrowseTab.ALBUMS,
            hasPerm = true,
            libError = null,
            themeMode = ThemeMode.DARK,
            artCacheSizeBytes = 0L,
            prefs = prefs,
            dailyStats = stats,
            projectionCache = cache
        )
        assertEquals(2, cache.structuralGroupingComputations)
        assertEquals(1, cache.insightsComputations)
    }

    @Test
    fun duplicateTracksSheet_selectLowerQuality_batchExcludeAndDelete_workEndToEnd() {
        val bestFlac = sampleTrack(
            id = "dup_best",
            title = "Midnight Echo",
            folderName = "LosslessVault",
            mimeType = "audio/flac",
            bitrateKbps = 1100,
            sampleRateHz = 96_000,
            sizeBytes = 32_000_000L
        )
        val lowerMp3 = sampleTrack(
            id = "dup_mp3",
            title = "Midnight Echo",
            folderName = "Downloads",
            mimeType = "audio/mpeg",
            bitrateKbps = 128,
            sampleRateHz = 44_100,
            sizeBytes = 3_500_000L
        )
        var excludedFolders: Set<String> = emptySet()
        var deletedTracks: List<AudioTrack> = emptyList()

        composeTestRule.setContent {
            SonicBloomTheme {
                DuplicateTracksSheet(
                    groups = listOf(
                        DuplicateGroup(
                            key = "midnight_echo",
                            reason = "Same title & artist",
                            tracks = listOf(bestFlac, lowerMp3)
                        )
                    ),
                    onPlayTrack = {},
                    onExcludeFolder = { excludedFolders = setOf(it) },
                    onDismiss = {},
                    onExcludeFolders = { excludedFolders = it },
                    onDeleteDuplicateTracks = { deletedTracks = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("duplicate_summary_text")
            .assertIsDisplayed()
            .assertTextContains("reclaimable", substring = true)

        composeTestRule.onNodeWithTag("duplicate_select_lower_quality_button").performClick()
        composeTestRule.onNodeWithTag("duplicate_batch_actions_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("duplicate_batch_exclude_button").performClick()
        assertEquals(setOf("Downloads"), excludedFolders)

        composeTestRule.onNodeWithTag("duplicate_select_lower_quality_button").performClick()
        composeTestRule.onNodeWithTag("duplicate_batch_delete_button").performClick()
        composeTestRule.onNodeWithTag("duplicate_delete_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("duplicate_delete_confirm_button").performClick()

        assertEquals(listOf("dup_mp3"), deletedTracks.map { it.id })
    }

    @Test
    fun repositoryRemoveImportedTracks_cleansAllAssociatedMetadataTablesTransactionally() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.sonicBloomDao()
            val repo = MusicLibraryRepository(context, dao, db)

            dao.insertImportedTrack(
                ImportedTrackEntity(
                    id = "imp_dup",
                    contentUri = "content://saf/imp_dup",
                    title = "Duplicate Song",
                    artist = "Artist",
                    album = "Album",
                    durationMs = 180_000L,
                    mimeType = "audio/mpeg",
                    bitrateKbps = 128,
                    sizeBytes = 3_000_000L,
                    folderName = "Imported"
                )
            )
            val playlistId = dao.insertPlaylist(PlaylistEntity(name = "Mix"))
            dao.insertPlaylistTrack(PlaylistTrackCrossRef(playlistId = playlistId, trackId = "imp_dup", position = 0))
            dao.insertFavorite(FavoriteTrackEntity(trackId = "imp_dup"))
            dao.upsertMetadataOverride(
                TrackMetadataOverrideEntity(
                    trackId = "imp_dup",
                    title = "Custom Title",
                    artist = "Artist",
                    album = "Album"
                )
            )
            dao.upsertLyrics(TrackLyricsEntity(trackId = "imp_dup", rawLyrics = "[00:01.00]Line", sourceLabel = "LRC"))

            val removed = repo.removeImportedTracks(listOf("imp_dup"))
            assertEquals(1, removed)
            assertTrue(dao.observeImportedTracks().first().isEmpty())
            assertTrue(dao.getPlaylistTracksSnapshot(playlistId).isEmpty())
            assertTrue(dao.observeFavorites().first().isEmpty())
            assertTrue(dao.observeMetadataOverrides().first().isEmpty())
            assertNull(dao.observeLyricsForTrack("imp_dup").first())
        } finally {
            db.close()
        }
    }
}
