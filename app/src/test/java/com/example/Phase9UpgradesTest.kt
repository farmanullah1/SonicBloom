package com.example

import android.content.Context
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AutoEqProfileEntity
import com.example.data.local.ImportedTrackEntity
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.AudioOutputRoute
import com.example.data.model.AudioTrack
import com.example.data.model.AutoEqProfileSummary
import com.example.data.model.BluetoothDeviceEqBinding
import com.example.data.model.DeviceEqProfile
import com.example.data.model.EqualizerState
import com.example.data.model.default10BandEq
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.LibraryTreeSnapshot
import com.example.playback.PlaybackController
import com.example.playback.SonicBloomMediaLibraryTree
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.LyricsSyncStudioSheet
import com.example.ui.components.TrackDetailsDialog
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.AudioTagWriter
import com.example.ui.util.FileTagPayload
import com.example.ui.util.Mp4TagWriter
import com.example.ui.util.OggTagWriter
import com.example.ui.util.SidecarLrcWriter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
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
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase9UpgradesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val createdDbs = mutableListOf<SonicBloomDatabase>()

    @After
    fun tearDown() {
        createdDbs.forEach { it.close() }
        createdDbs.clear()
    }

    private fun newDb(): SonicBloomDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .addMigrations(
                SonicBloomDatabase.MIGRATION_1_2,
                SonicBloomDatabase.MIGRATION_2_3,
                SonicBloomDatabase.MIGRATION_3_4,
                SonicBloomDatabase.MIGRATION_4_5,
                SonicBloomDatabase.MIGRATION_5_6,
                SonicBloomDatabase.MIGRATION_6_7,
                SonicBloomDatabase.MIGRATION_7_8,
                SonicBloomDatabase.MIGRATION_8_9,
                SonicBloomDatabase.MIGRATION_9_10
            )
            .allowMainThreadQueries()
            .build()
            .also { createdDbs.add(it) }
    }

    private fun sampleTrack(
        id: String = "t1",
        title: String = "Starlight",
        artist: String = "Nova",
        album: String = "Orbit",
        relativeFolderPath: String = "Music/Electronic/House",
        hasCustomArt: Boolean = false
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = 1L,
        durationMs = 210_000L,
        albumArtUri = null,
        folderName = relativeFolderPath.substringAfterLast('/'),
        mimeType = "audio/mpeg",
        bitrateKbps = 320,
        sizeBytes = 8_400_000L,
        dateAddedSec = 1_700_000_000L,
        hasCustomArtwork = hasCustomArt,
        relativeFolderPath = relativeFolderPath
    )

    @Test
    fun resolveAutoEqProfileForOutput_enforcesBluetoothThenRouteThenGlobalPrecedence() {
        val bt = BluetoothDeviceEqBinding(
            deviceKey = "sony wh-1000xm5",
            displayName = "Sony WH-1000XM5",
            autoEqProfileName = "XM5 Harman"
        )
        val route = DeviceEqProfile(
            route = AudioOutputRoute.BLUETOOTH,
            autoEqProfileName = "Generic BT"
        )
        assertEquals(
            "XM5 Harman",
            PlaybackController.resolveAutoEqProfileForOutput(bt, route, "Global Studio")
        )
        assertEquals(
            "Generic BT",
            PlaybackController.resolveAutoEqProfileForOutput(bt.copy(autoEqProfileName = null), route, "Global Studio")
        )
        assertEquals(
            "Global Studio",
            PlaybackController.resolveAutoEqProfileForOutput(null, route.copy(autoEqProfileName = null), "Global Studio")
        )
        assertNull(
            PlaybackController.resolveAutoEqProfileForOutput(null, null, "  ")
        )
    }

    @Test
    fun audioEffectManager_suspendAndResumeFlagsGuardCrossfadeAttach() {
        val manager = AudioEffectManager()
        assertFalse(manager.isHardwareSuspended)

        manager.suspendHardwareEffectsForCrossfade()
        assertTrue(manager.isHardwareSuspended)

        // Calling attachToAudioSession while suspended must keep hardware suspended
        manager.attachToAudioSession(42)
        assertTrue(manager.isHardwareSuspended)

        manager.resumeHardwareEffectsAfterCrossfade(42)
        assertFalse(manager.isHardwareSuspended)
    }

    @Test
    fun audioTagWriter_embedsApicInMp3AndPictureBlockInFlac() {
        val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4)

        // MP3 with minimal audio payload
        val rawMp3 = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64, 0x00, 0x00)
        val taggedMp3 = AudioTagWriter.rewriteAudioBytes(
            rawMp3,
            "audio/mpeg",
            FileTagPayload(
                title = "Aurora",
                artist = "Drift",
                artworkBytes = fakePng,
                artworkMimeType = "image/png"
            )
        ).getOrThrow()
        val mp3Latin = String(taggedMp3, Charsets.ISO_8859_1)
        assertTrue(mp3Latin.startsWith("ID3"))
        assertTrue(mp3Latin.contains("APIC"))
        assertTrue(mp3Latin.contains("image/png"))
        assertTrue(mp3Latin.contains("Aurora"))

        // Minimal FLAC stream: fLaC + STREAMINFO (last=true, type=0, len=34) + audio bytes
        val flacOut = ByteArrayOutputStream()
        flacOut.write("fLaC".toByteArray(Charsets.US_ASCII))
        flacOut.write(byteArrayOf(0x80.toByte(), 0x00, 0x00, 0x22))
        flacOut.write(ByteArray(34))
        flacOut.write(byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x69, 0x10))

        val taggedFlac = AudioTagWriter.rewriteAudioBytes(
            flacOut.toByteArray(),
            "audio/flac",
            FileTagPayload(
                title = "Flac Song",
                artworkBytes = fakePng,
                artworkMimeType = "image/png"
            )
        ).getOrThrow()
        assertEquals("fLaC", String(taggedFlac, 0, 4, Charsets.US_ASCII))
        // Walk metadata blocks to confirm block type 6 (PICTURE) exists
        var offset = 4
        var foundPicture = false
        while (offset + 4 <= taggedFlac.size) {
            val header = taggedFlac[offset].toInt() and 0xFF
            val isLast = (header and 0x80) != 0
            val type = header and 0x7F
            val length = ((taggedFlac[offset + 1].toInt() and 0xFF) shl 16) or
                ((taggedFlac[offset + 2].toInt() and 0xFF) shl 8) or
                (taggedFlac[offset + 3].toInt() and 0xFF)
            if (type == 6) foundPicture = true
            offset += 4 + length
            if (isLast) break
        }
        assertTrue(foundPicture)
    }

    @Test
    fun mp4TagWriter_rewritesIlstCoverArtAndAdjustsStcoChunkOffset() {
        fun atom(type: String, payload: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            val total = 8 + payload.size
            out.write((total ushr 24) and 0xFF)
            out.write((total ushr 16) and 0xFF)
            out.write((total ushr 8) and 0xFF)
            out.write(total and 0xFF)
            out.write(type.toByteArray(Charsets.ISO_8859_1))
            out.write(payload)
            return out.toByteArray()
        }

        val ftyp = atom("ftyp", "M4A \u0000\u0000\u0000\u0000M4A mp42".toByteArray(Charsets.ISO_8859_1))
        val mdatPayload = byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte())
        val mdat = atom("mdat", mdatPayload)

        // Build placeholder moov with stco pointing at mdat payload start
        fun buildStco(offsetValue: Int): ByteArray {
            val buf = ByteArray(12)
            // version/flags = 0, entry count = 1
            buf[7] = 1
            buf[8] = ((offsetValue ushr 24) and 0xFF).toByte()
            buf[9] = ((offsetValue ushr 16) and 0xFF).toByte()
            buf[10] = ((offsetValue ushr 8) and 0xFF).toByte()
            buf[11] = (offsetValue and 0xFF).toByte()
            return atom("stco", buf)
        }

        val initialMoovPayload = atom("trak", atom("mdia", atom("minf", atom("stbl", buildStco(0)))))
        val initialMoov = atom("moov", initialMoovPayload)
        val initialMdatDataOffset = ftyp.size + initialMoov.size + 8
        val fixedMoov = atom("moov", atom("trak", atom("mdia", atom("minf", atom("stbl", buildStco(initialMdatDataOffset))))))

        val sourceMp4 = ftyp + fixedMoov + mdat
        assertTrue(Mp4TagWriter.isMp4Header(sourceMp4))
        assertTrue(AudioTagWriter.supportsEmbeddedTagWriteback("audio/mp4", sourceMp4))

        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4)
        val rewritten = Mp4TagWriter.rewriteMp4Bytes(
            sourceMp4,
            FileTagPayload(
                title = "Midnight Drive",
                artist = "Synthwave",
                album = "Chrome",
                genre = "Electronic",
                year = 2025,
                artworkBytes = fakeJpeg,
                artworkMimeType = "image/jpeg"
            )
        )
        val asLatin = String(rewritten, Charsets.ISO_8859_1)
        assertTrue(asLatin.contains("Midnight Drive"))
        assertTrue(asLatin.contains("covr"))

        val delta = rewritten.size - sourceMp4.size
        assertTrue(delta > 0)
        // Find updated stco value and verify it shifted by exact delta so it still points to 0xDEADBEEF
        val stcoIdx = asLatin.indexOf("stco")
        assertTrue(stcoIdx > 0)
        val valStart = stcoIdx + 12
        val newChunkOffset = ((rewritten[valStart].toInt() and 0xFF) shl 24) or
            ((rewritten[valStart + 1].toInt() and 0xFF) shl 16) or
            ((rewritten[valStart + 2].toInt() and 0xFF) shl 8) or
            (rewritten[valStart + 3].toInt() and 0xFF)
        assertEquals(initialMdatDataOffset + delta, newChunkOffset)
        assertArrayEquals(mdatPayload, rewritten.copyOfRange(newChunkOffset, newChunkOffset + 4))
    }

    @Test
    fun oggTagWriter_rewritesVorbisAndOpusCommentsWithValidCrc32() {
        fun makeOggPage(seq: Int, headerType: Int, packet: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write("OggS".toByteArray(Charsets.US_ASCII))
            out.write(0) // version
            out.write(headerType)
            repeat(8) { out.write(0) } // granule
            out.write(byteArrayOf(0x11, 0x22, 0x33, 0x44)) // serial
            out.write(seq and 0xFF)
            out.write((seq ushr 8) and 0xFF)
            out.write((seq ushr 16) and 0xFF)
            out.write((seq ushr 24) and 0xFF)
            repeat(4) { out.write(0) } // crc placeholder
            val segs = mutableListOf<Int>()
            var rem = packet.size
            while (rem >= 255) {
                segs.add(255)
                rem -= 255
            }
            segs.add(rem)
            out.write(segs.size)
            segs.forEach { out.write(it) }
            out.write(packet)
            val page = out.toByteArray()
            val crc = OggTagWriter.computeOggCrc32(page)
            page[22] = (crc and 0xFF).toByte()
            page[23] = ((crc ushr 8) and 0xFF).toByte()
            page[24] = ((crc ushr 16) and 0xFF).toByte()
            page[25] = ((crc ushr 24) and 0xFF).toByte()
            return page
        }

        val vorbisId = byteArrayOf(0x01) + "vorbis".toByteArray(Charsets.US_ASCII) + ByteArray(23)
        val vorbisCommentPayload = AudioTagWriter.encodeVorbisCommentBlock(
            vendor = "Test",
            comments = listOf("TITLE=Old Song")
        )
        val vorbisComment = byteArrayOf(0x03) + "vorbis".toByteArray(Charsets.US_ASCII) + vorbisCommentPayload + byteArrayOf(0x01)
        val rawVorbis = makeOggPage(0, 0x02, vorbisId) + makeOggPage(1, 0x04, vorbisComment)

        assertTrue(OggTagWriter.isOggHeader(rawVorbis))
        val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
        val updatedVorbis = OggTagWriter.rewriteOggBytes(
            rawVorbis,
            FileTagPayload(
                title = "New Vorbis",
                artist = "Ogg Artist",
                artworkBytes = fakePng,
                artworkMimeType = "image/png"
            )
        )
        val vorbisStr = String(updatedVorbis, Charsets.ISO_8859_1)
        assertTrue(vorbisStr.contains("TITLE=New Vorbis"))
        assertTrue(vorbisStr.contains("ARTIST=Ogg Artist"))
        assertTrue(vorbisStr.contains("METADATA_BLOCK_PICTURE="))

        // Verify stored CRC on page 0 matches recomputed CRC
        val firstPageSize = 27 + (updatedVorbis[26].toInt() and 0xFF) +
            (0 until (updatedVorbis[26].toInt() and 0xFF)).sumOf { updatedVorbis[27 + it].toInt() and 0xFF }
        val page0 = updatedVorbis.copyOfRange(0, firstPageSize)
        val storedCrc = (page0[22].toInt() and 0xFF) or
            ((page0[23].toInt() and 0xFF) shl 8) or
            ((page0[24].toInt() and 0xFF) shl 16) or
            ((page0[25].toInt() and 0xFF) shl 24)
        assertEquals(OggTagWriter.computeOggCrc32(page0), storedCrc)

        // Opus comment packet round-trip
        val opusHead = "OpusHead".toByteArray(Charsets.US_ASCII) + ByteArray(11)
        val opusTags = "OpusTags".toByteArray(Charsets.US_ASCII) + vorbisCommentPayload
        val rawOpus = makeOggPage(0, 0x02, opusHead) + makeOggPage(1, 0x04, opusTags)
        val updatedOpus = OggTagWriter.rewriteOggBytes(
            rawOpus,
            FileTagPayload(title = "Opus Track", artworkBytes = fakePng, artworkMimeType = "image/png")
        )
        val opusStr = String(updatedOpus, Charsets.ISO_8859_1)
        assertTrue(opusStr.contains("OpusTags"))
        assertTrue(opusStr.contains("TITLE=Opus Track"))
        val expectedB64Prefix = Base64.encodeToString(
            AudioTagWriter.encodeFlacPictureBlock(fakePng, "image/png"),
            Base64.NO_WRAP
        ).take(12)
        assertTrue(opusStr.contains("METADATA_BLOCK_PICTURE=$expectedB64Prefix"))
    }

    @Test
    fun sidecarLrcWriter_sanitizesFilenameAndAddsLrcExtension() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val track = sampleTrack(title = "Song: Live / Cut? *Final*")
        val fileName = SidecarLrcWriter.sidecarFileNameForTrack(context, track)
        assertTrue(fileName.endsWith(".lrc"))
        assertFalse(fileName.contains("/"))
        assertFalse(fileName.contains(":"))
        assertFalse(fileName.contains("?"))
        assertFalse(fileName.contains("*"))
    }

    @Test
    fun mediaLibraryTree_supportsRecursiveNestedFoldersAndQueueResolution() {
        val t1 = sampleTrack(id = "t1", title = "Deep Cut", relativeFolderPath = "Music/Electronic/House")
        val t2 = sampleTrack(id = "t2", title = "Ambient Drift", relativeFolderPath = "Music/Electronic/Ambient")
        val snapshot = LibraryTreeSnapshot(tracks = listOf(t1, t2))

        val rootFolders = SonicBloomMediaLibraryTree.getChildren(snapshot, SonicBloomMediaLibraryTree.NODE_FOLDERS, 0, 20)
        assertNotNull(rootFolders)
        assertEquals(1, rootFolders!!.size)
        assertTrue(rootFolders.first().mediaId.startsWith("sb_folder:"))

        val musicChildren = SonicBloomMediaLibraryTree.getChildren(snapshot, rootFolders.first().mediaId, 0, 20)
        assertEquals(1, musicChildren?.size) // Electronic

        val electronicChildren = SonicBloomMediaLibraryTree.getChildren(snapshot, musicChildren!!.first().mediaId, 0, 20)
        assertEquals(2, electronicChildren?.size) // Ambient + House

        val houseNodeId = electronicChildren!!.first { it.mediaMetadata.title == "House" }.mediaId
        val houseTracks = SonicBloomMediaLibraryTree.getChildren(snapshot, houseNodeId, 0, 20)
        assertEquals(1, houseTracks?.size)

        val resolved = SonicBloomMediaLibraryTree.resolvePlayableItems(
            snapshot = snapshot,
            requestedItems = listOf(houseTracks!!.first()),
            requestedStartIndex = 0
        )
        assertEquals(listOf("t1"), resolved.mediaItems.map { it.mediaId })
    }

    @Test
    fun repository_undoFlowsAndAtomicAutoEqUnbindWork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = newDb()
        val dao = db.sonicBloomDao()
        val repo = MusicLibraryRepository(context, dao, db)

        // 1. Metadata override snapshot + Undo restore
        repo.saveTrackMetadataOverride("t1", "Original Title", "Orig Artist", "Orig Album", "Jazz", 2020)
        val snapshot = repo.snapshotMetadataOverrides(listOf("t1", "t2"))
        repo.saveTrackMetadataOverride("t1", "Edited Title", "Edited Artist", "Edited Album", "Pop", 2025)
        repo.saveTrackMetadataOverride("t2", "New Override", "Artist", "Album", "Rock", 2024)

        repo.restoreMetadataOverrides(snapshot)
        val restored = dao.observeMetadataOverrides().first()
        assertEquals(1, restored.size)
        assertEquals("Original Title", restored.single().title)
        assertEquals(2020, restored.single().year)

        // 2. Atomic AutoEq delete clears route and Bluetooth references
        dao.upsertAutoEqProfile(
            AutoEqProfileEntity(
                name = "HD650",
                preampDb = -4.2f,
                filtersJson = "[]",
                createdAt = 1000L
            )
        )
        repo.setRouteAutoEqBinding(AudioOutputRoute.WIRED, "HD650")
        repo.saveBluetoothEqBinding(
            BluetoothDeviceEqBinding(
                deviceKey = "hd650 bt",
                displayName = "HD650 BT",
                autoEqProfileName = "HD650"
            )
        )
        assertEquals("HD650", repo.getDeviceEqProfile(AudioOutputRoute.WIRED)?.autoEqProfileName)
        assertEquals("HD650", repo.getBluetoothEqBinding("HD650 BT")?.autoEqProfileName)

        repo.deleteAutoEqProfile("HD650")
        assertNull(repo.getDeviceEqProfile(AudioOutputRoute.WIRED)?.autoEqProfileName)
        assertNull(repo.getBluetoothEqBinding("HD650 BT")?.autoEqProfileName)

        // 3. Imported track delete & Undo restore
        val imp = ImportedTrackEntity(
            id = "imp_1",
            contentUri = "content://docs/audio/1",
            title = "Vault Song",
            artist = "Keeper",
            album = "Archive",
            durationMs = 150_000L,
            mimeType = "audio/flac",
            bitrateKbps = 900,
            sizeBytes = 18_000_000L,
            folderName = "Vault",
            addedAt = 1234L
        )
        dao.insertImportedTracks(listOf(imp))
        assertEquals(1, dao.getAllImportedTracksSnapshot().size)
        dao.deleteImportedTracksByIds(listOf("imp_1"))
        assertTrue(dao.getAllImportedTracksSnapshot().isEmpty())

        repo.restoreImportedTracks(listOf(imp))
        assertEquals(1, dao.getAllImportedTracksSnapshot().size)
    }

    @Test
    fun equalizerSheet_rendersRouteAndBluetoothBindingChips() {
        var boundRoute: Pair<AudioOutputRoute, String?>? = null
        var boundBt: Pair<String, String?>? = null
        var removedBt: String? = null

        val state = EqualizerState(
            isAvailable = true,
            isEnabled = true,
            dspBands = default10BandEq(),
            activeOutputRoute = AudioOutputRoute.BLUETOOTH,
            activeOutputDeviceLabel = "Sony WH-1000XM5",
            activeAutoEqProfileName = "XM5 Harman",
            autoEqProfiles = listOf(AutoEqProfileSummary(name = "XM5 Harman", preampDb = -3.5f, filterCount = 5)),
            bluetoothEqBindings = listOf(
                BluetoothDeviceEqBinding(
                    deviceKey = "sony wh-1000xm5",
                    displayName = "Sony WH-1000XM5",
                    autoEqProfileName = "XM5 Harman"
                )
            )
        )

        composeRule.setContent {
            SonicBloomTheme {
                EqualizerBottomSheet(
                    equalizerState = state,
                    presets = listOf("Flat"),
                    onDismiss = {},
                    onToggleEnabled = {},
                    onSelectPreset = {},
                    onBandLevelChange = { _, _ -> },
                    onBassBoostChange = {},
                    onBindAutoEqToRoute = { route, profile -> boundRoute = route to profile },
                    onBindAutoEqToBluetoothDevice = { label, profile -> boundBt = label to profile },
                    onRemoveBluetoothDeviceBinding = { key, _ -> removedBt = key }
                )
            }
        }

        composeRule.onNodeWithTag("eq_bind_route_chip").performScrollTo().performClick()
        assertEquals(AudioOutputRoute.BLUETOOTH to "XM5 Harman", boundRoute)

        composeRule.onNodeWithTag("eq_bind_bt_chip").performScrollTo().performClick()
        assertEquals("Sony WH-1000XM5" to null, boundBt)

        composeRule.onNodeWithTag("eq_bt_bindings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("eq_bt_binding_remove_sony wh-1000xm5").performScrollTo().performClick()
        assertEquals("sony wh-1000xm5", removedBt)
    }

    @Test
    fun tagEditor_exposesEmbedArtSwitch() {
        var embedArtPassed: Boolean? = null

        composeRule.setContent {
            SonicBloomTheme {
                TrackDetailsDialog(
                    track = sampleTrack(hasCustomArt = true),
                    onDismiss = {},
                    onWriteTagsAndArtToFile = { _, _, _, _, _, embed -> embedArtPassed = embed }
                )
            }
        }

        composeRule.onNodeWithTag("track_details_edit_tags_button").performClick()
        composeRule.onNodeWithTag("edit_tag_write_to_file_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("edit_tag_embed_art_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("track_details_save_tags_button").performClick()
        assertEquals(true, embedArtPassed)
    }

    @Test
    fun lyricsStudio_exposesSaveSidecarButton() {
        var sidecarClicked = false

        composeRule.setContent {
            SonicBloomTheme {
                LyricsSyncStudioSheet(
                    trackTitle = "Starlight",
                    initialRawLyrics = "[00:05.00] Hello world",
                    currentPositionMs = 5_000L,
                    isPlaying = false,
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSaveLyrics = { _, _ -> },
                    onExportLrc = {},
                    onSaveSidecarLrc = { _, _ -> sidecarClicked = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("lyrics_studio_save_sidecar_button").assertIsDisplayed().performClick()
        assertTrue(sidecarClicked)
    }
}
