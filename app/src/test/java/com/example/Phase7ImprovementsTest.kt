package com.example

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.AudioTrack
import com.example.data.model.SleepTimerState
import com.example.data.repository.MusicLibraryRepository
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.StudioSettingsSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.TracksScreen
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.AudioTagInspector
import com.example.ui.util.WaveformExtractor
import com.example.ui.viewmodel.LibraryUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase7ImprovementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String = "Track $id",
        artist: String = "Sonic Artist",
        album: String = "Studio LP",
        durationMs: Long = 200_000L
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = 7L,
        durationMs = durationMs,
        albumArtUri = null,
        folderName = "Studio",
        mimeType = "audio/flac",
        bitrateKbps = 900,
        sizeBytes = 12_000_000L,
        dateAddedSec = 1_750_000_000L
    )

    private fun buildId3TxxxBytes(vararg pairs: Pair<String, String>): ByteArray {
        val frames = pairs.map { (desc, value) ->
            val payload = byteArrayOf(0x03) +
                desc.toByteArray(Charsets.UTF_8) +
                byteArrayOf(0x00) +
                value.toByteArray(Charsets.UTF_8)
            val s = payload.size
            val sizeBytes = byteArrayOf(
                ((s shr 21) and 0x7F).toByte(),
                ((s shr 14) and 0x7F).toByte(),
                ((s shr 7) and 0x7F).toByte(),
                (s and 0x7F).toByte()
            )
            "TXXX".toByteArray(Charsets.ISO_8859_1) + sizeBytes + byteArrayOf(0, 0) + payload
        }
        val body = frames.fold(ByteArray(0)) { acc, bytes -> acc + bytes }
        val total = body.size
        val header = "ID3".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(
                0x04, 0x00, 0x00,
                ((total shr 21) and 0x7F).toByte(),
                ((total shr 14) and 0x7F).toByte(),
                ((total shr 7) and 0x7F).toByte(),
                (total and 0x7F).toByte()
            )
        return header + body
    }

    @Test
    fun audioTagInspector_extractsAlbumAndTrackReplayGain_fromId3AndVorbisAndR128() {
        val vorbisBytes = "OggS...REPLAYGAIN_TRACK_GAIN=-5.25 dB\u0000REPLAYGAIN_ALBUM_GAIN=-7.40 dB"
            .toByteArray(Charsets.ISO_8859_1)
        val vorbisTags = AudioTagInspector.extractReplayGainSummaryFromBytes(vorbisBytes)
        assertEquals(-5.25f, vorbisTags.trackGainDb!!, 0.01f)
        assertEquals(-7.40f, vorbisTags.albumGainDb!!, 0.01f)

        val r128Bytes = "OpusTags...R128_TRACK_GAIN=-512\u0000R128_ALBUM_GAIN=-768"
            .toByteArray(Charsets.ISO_8859_1)
        val r128Tags = AudioTagInspector.extractReplayGainSummaryFromBytes(r128Bytes)
        assertEquals(-2.0f, r128Tags.trackGainDb!!, 0.01f)
        assertEquals(-3.0f, r128Tags.albumGainDb!!, 0.01f)

        val id3Bytes = buildId3TxxxBytes(
            "REPLAYGAIN_TRACK_GAIN" to "-4.10 dB",
            "REPLAYGAIN_ALBUM_GAIN" to "-6.80 dB"
        )
        val id3Tags = AudioTagInspector.extractReplayGainSummaryFromBytes(id3Bytes)
        assertEquals(-4.10f, id3Tags.trackGainDb!!, 0.01f)
        assertEquals(-6.80f, id3Tags.albumGainDb!!, 0.01f)
        assertEquals(-4.10f, AudioTagInspector.extractReplayGainFromBytes(id3Bytes)!!, 0.01f)
    }

    @Test
    fun waveformExtractor_resolveAlbumOrTrackGainDb_prefersAlbumGainOrPeerAverageInAlbumMode() {
        assertEquals(
            -3.5f,
            WaveformExtractor.resolveAlbumOrTrackGainDb(
                trackGainDb = -3.5f,
                albumGainDb = -6.2f,
                rmsSuggestedGainDb = 1.0f,
                peerAlbumGainsDb = listOf(-4.0f, -6.0f),
                albumMode = false
            ),
            0.01f
        )
        assertEquals(
            -6.2f,
            WaveformExtractor.resolveAlbumOrTrackGainDb(
                trackGainDb = -3.5f,
                albumGainDb = -6.2f,
                rmsSuggestedGainDb = 1.0f,
                peerAlbumGainsDb = listOf(-4.0f, -6.0f),
                albumMode = true
            ),
            0.01f
        )
        assertEquals(
            -5.0f,
            WaveformExtractor.resolveAlbumOrTrackGainDb(
                trackGainDb = -3.5f,
                albumGainDb = null,
                rmsSuggestedGainDb = 1.0f,
                peerAlbumGainsDb = listOf(-4.0f, -6.0f),
                albumMode = true
            ),
            0.01f
        )
    }

    @Test
    fun musicLibraryRepository_collectAudioUrisFromTree_andImportWithFolderOverrides() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authority = "com.example.phase7.docs"
        val provider = FakeDocumentsProvider()
        ShadowContentResolver.registerProviderInternal(authority, provider)

        val db = Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MusicLibraryRepository(context, db.sonicBloomDao(), db)
            val treeUri = DocumentsContract.buildTreeDocumentUri(authority, "root_dir")
            val (rootName, collected) = repo.collectAudioUrisFromTree(treeUri)

            assertEquals("VinylRips", rootName)
            assertEquals(2, collected.size)
            assertEquals("VinylRips", collected[0].second)
            assertEquals("VinylRips/Jazz", collected[1].second)

            val uris = collected.map { it.first }
            val overrides = collected.associate { (u, folder) -> u.toString() to folder }
            val result = repo.importAudioUris(uris, overrides)

            assertEquals(2, result.importedTracks.size)
            assertEquals("VinylRips", result.importedTracks[0].folderName)
            assertEquals("VinylRips/Jazz", result.importedTracks[1].folderName)

            val allTracks = repo.allTracks.first()
            assertEquals(2, allTracks.size)
            assertTrue(allTracks.any { it.folderName == "VinylRips/Jazz" && it.relativeFolderPath == "VinylRips/Jazz" })
        } finally {
            db.close()
        }
    }

    @Test
    fun queueBottomSheet_supportsPinningQuickStagingAndClearUnpinned() {
        val queue = listOf(
            sampleTrack("q1", title = "Current Opening"),
            sampleTrack("q2", title = "Mid Set"),
            sampleTrack("q3", title = "Closer Track")
        )
        val pinnedState = androidx.compose.runtime.mutableStateOf(emptySet<String>())
        var movedNextIndex: Int? = null
        var movedEndIndex: Int? = null
        var clearedUnpinned = false

        composeTestRule.setContent {
            SonicBloomTheme {
                QueueBottomSheet(
                    queue = queue,
                    currentIndex = 0,
                    isPlaying = true,
                    onDismiss = {},
                    onJumpToIndex = {},
                    onMoveItem = { _, _ -> },
                    onRemoveIndex = {},
                    onClearQueue = {},
                    pinnedTrackIds = pinnedState.value,
                    onTogglePinTrack = { id ->
                        pinnedState.value = if (pinnedState.value.contains(id)) {
                            pinnedState.value - id
                        } else {
                            pinnedState.value + id
                        }
                    },
                    onMoveToPlayNext = { movedNextIndex = it },
                    onMoveToEnd = { movedEndIndex = it },
                    onClearUnpinned = { clearedUnpinned = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("queue_pin_1").performClick()
        composeTestRule.waitForIdle()
        assertTrue(pinnedState.value.contains("q2"))

        composeTestRule.onNodeWithTag("queue_pinned_badge_1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_clear_unpinned_button").assertIsDisplayed().performClick()
        assertTrue(clearedUnpinned)

        composeTestRule.onNodeWithTag("queue_stage_menu_2").performClick()
        composeTestRule.onNodeWithTag("queue_play_next_2").performClick()
        assertEquals(2, movedNextIndex)

        composeTestRule.onNodeWithTag("queue_stage_menu_1").performClick()
        composeTestRule.onNodeWithTag("queue_move_end_1").performClick()
        assertEquals(1, movedEndIndex)
    }

    @Test
    fun studioSettingsSheet_exposesAlbumReplayGainSwitchAndImportFolderButton() {
        var albumModeToggledTo: Boolean? = null
        var importFolderClicked = false

        composeTestRule.setContent {
            SonicBloomTheme {
                StudioSettingsSheet(
                    libraryState = LibraryUiState(replayGainAlbumMode = false),
                    onDismiss = {},
                    onSelectThemeMode = {},
                    onOpenEqualizer = {},
                    onRescanLibrary = {},
                    onImportAudioFiles = {},
                    onImportAudioFolder = { importFolderClicked = true },
                    onReplayGainAlbumModeChange = { albumModeToggledTo = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("settings_replaygain_album_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(true, albumModeToggledTo)

        composeTestRule.onNodeWithTag("settings_import_folder_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(importFolderClicked)
    }

    @Test
    fun homeScreen_exposesImportFolderActions() {
        var homeFolderClicks = 0

        composeTestRule.setContent {
            SonicBloomTheme {
                HomeScreen(
                    libraryState = LibraryUiState(hasAudioPermission = true, allTracks = emptyList()),
                    currentTrackId = null,
                    isPlaying = false,
                    sleepTimer = SleepTimerState(),
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onRequestAudioPermission = {},
                    onOpenAppSettings = {},
                    onImportAudioFiles = {},
                    onRescanLibrary = {},
                    onDismissError = {},
                    onShuffleAll = {},
                    onOpenEqualizer = {},
                    onOpenSleepTimer = {},
                    onPlayTracks = { _, _ -> },
                    onToggleFavorite = {},
                    onTrackMoreClick = {},
                    onOpenFolder = {},
                    onNavigateToTracks = {},
                    onImportAudioFolder = { homeFolderClicks++ }
                )
            }
        }

        composeTestRule.onNodeWithTag("home_feed_list")
            .performScrollToNode(hasTestTag("home_import_folder_button"))
        composeTestRule.onNodeWithTag("home_import_folder_button")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithTag("home_feed_list")
            .performScrollToNode(hasTestTag("home_chip_import_folder"))
        composeTestRule.onNodeWithTag("home_chip_import_folder")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(2, homeFolderClicks)
    }

    @Test
    fun tracksScreen_exposesImportFolderAction() {
        var tracksFolderClicks = 0

        composeTestRule.setContent {
            SonicBloomTheme {
                TracksScreen(
                    libraryState = LibraryUiState(hasAudioPermission = true),
                    currentTrackId = null,
                    isPlaying = false,
                    onCycleTheme = {},
                    onOpenSettings = {},
                    onSearchQueryChange = {},
                    onFilterOptionChange = {},
                    onSortOptionChange = {},
                    onToggleSortDirection = {},
                    onClearFilters = {},
                    onRescanLibrary = {},
                    onDismissError = {},
                    onImportAudioFiles = {},
                    onRequestAudioPermission = {},
                    onPlayTracks = { _, _ -> },
                    onToggleFavorite = {},
                    onTrackMoreClick = {},
                    onImportAudioFolder = { tracksFolderClicks++ }
                )
            }
        }

        composeTestRule.onNodeWithTag("tracks_import_folder_button")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, tracksFolderClicks)
    }

    private class FakeDocumentsProvider : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor? {
            val path = uri.path.orEmpty()
            return when {
                path.endsWith("/document/root_dir/children") -> {
                    MatrixCursor(
                        arrayOf(
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_MIME_TYPE,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME
                        )
                    ).apply {
                        addRow(arrayOf("song_1", "audio/mpeg", "01_Opening.mp3"))
                        addRow(arrayOf("note_txt", "text/plain", "readme.txt"))
                        addRow(arrayOf("sub_jazz", DocumentsContract.Document.MIME_TYPE_DIR, "Jazz"))
                    }
                }
                path.endsWith("/document/sub_jazz/children") -> {
                    MatrixCursor(
                        arrayOf(
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_MIME_TYPE,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME
                        )
                    ).apply {
                        addRow(arrayOf("song_2", "application/octet-stream", "02_Midnight.flac"))
                    }
                }
                path.endsWith("/document/root_dir") -> {
                    MatrixCursor(
                        arrayOf(
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                            OpenableColumns.DISPLAY_NAME
                        )
                    ).apply {
                        addRow(arrayOf("VinylRips", "VinylRips"))
                    }
                }
                path.endsWith("/document/song_1") -> {
                    MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)).apply {
                        addRow(arrayOf<Any>("01_Opening.mp3", 4_200_000L))
                    }
                }
                path.endsWith("/document/song_2") -> {
                    MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)).apply {
                        addRow(arrayOf<Any>("02_Midnight.flac", 28_000_000L))
                    }
                }
                else -> null
            }
        }

        override fun getType(uri: Uri): String? = when {
            uri.path?.endsWith("/song_1") == true -> "audio/mpeg"
            uri.path?.endsWith("/song_2") == true -> "audio/flac"
            else -> null
        }

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    }
}
