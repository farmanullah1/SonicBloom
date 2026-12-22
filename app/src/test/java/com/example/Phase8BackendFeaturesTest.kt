package com.example

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.audio.AudioProcessor
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ImportedTrackEntity
import com.example.data.local.SonicBloomDatabase
import com.example.data.local.TrackLyricsEntity
import com.example.data.model.AudioTrack
import com.example.data.model.AutoEqFilterSpec
import com.example.data.model.AutoEqFilterType
import com.example.data.model.AutoEqProfile
import com.example.data.model.PlaylistInfo
import com.example.data.model.QueueSnapshotSummary
import com.example.data.repository.MediaStoreScanner
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.LibraryTreeSnapshot
import com.example.playback.SonicBloomMediaLibraryTree
import com.example.playback.SonicBloomPlaybackService
import com.example.playback.StereoBalanceAudioProcessor
import com.example.ui.util.AudioTagWriter
import com.example.ui.util.AutoEqParser
import com.example.ui.util.FileTagPayload
import com.example.ui.util.LyricsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8BackendFeaturesTest {

    @Test
    fun autoEqParser_parsesEqualizerApoFiltersCommaDecimalsAndSanitizesNames() {
        val raw = """
            # Sample AutoEq profile
            Preamp: -6,4 dB
            Filter 1: ON PK Fc 105 Hz Gain -4.2 dB Q 0.90
            Filter 2: ON LS Fc 80 Hz Gain +3,5 dB Q 0.71
            Filter 3: ON HS Fc 8000 Hz Gain +2.0 dB Q 0.71
            Filter 4: OFF PK Fc 500 Hz Gain +9.0 dB Q 1.20
            Filter 5: ON PK Fc 1000 Hz Gain 0.0 dB Q 1.00
        """.trimIndent()

        val parsed = AutoEqParser.parse(raw, "Sony_WH-1000XM5_ParametricEQ.txt").getOrThrow()
        assertEquals("Sony WH-1000XM5", parsed.name)
        assertEquals(-6.4f, parsed.preampDb, 0.001f)
        assertEquals(3, parsed.filters.size)
        assertEquals(AutoEqFilterType.PEAKING, parsed.filters[0].type)
        assertEquals(105f, parsed.filters[0].freqHz, 0.01f)
        assertEquals(-4.2f, parsed.filters[0].gainDb, 0.01f)
        assertEquals(0.90f, parsed.filters[0].q, 0.01f)
        assertEquals(AutoEqFilterType.LOW_SHELF, parsed.filters[1].type)
        assertEquals(3.5f, parsed.filters[1].gainDb, 0.01f)
        assertEquals(AutoEqFilterType.HIGH_SHELF, parsed.filters[2].type)
        assertEquals(2.0f, parsed.filters[2].gainDb, 0.01f)

        assertTrue(AutoEqParser.parse("   ", "Empty.txt").isFailure)
    }

    @Test
    fun stereoBalanceProcessor_parametricRbjBiquadCascadePreampAndBypassWork() {
        val flatProc = StereoBalanceAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
            flush()
        }
        val peakBoostProc = StereoBalanceAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
            flush()
            setParametricFilters(
                listOf(AutoEqFilterSpec(type = AutoEqFilterType.PEAKING, freqHz = 1000f, gainDb = 8.0f, q = 1.4f)),
                preampDb = 0f
            )
        }
        val highShelfCutProc = StereoBalanceAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
            flush()
            setParametricFilters(
                listOf(AutoEqFilterSpec(type = AutoEqFilterType.HIGH_SHELF, freqHz = 4000f, gainDb = -9.0f, q = 0.707f)),
                preampDb = -4.0f
            )
        }

        val midTone = generateStereoSinePcm16(freqHz = 1000.0, frames = 4096, amplitude = 0.2f)
        flatProc.queueInput(midTone.slice().order(ByteOrder.nativeOrder()))
        peakBoostProc.queueInput(midTone.slice().order(ByteOrder.nativeOrder()))
        val flatRms = measureStereoRmsPcm16(flatProc.getOutput())
        val boostRms = measureStereoRmsPcm16(peakBoostProc.getOutput())
        assertTrue("Parametric 1kHz boost ($boostRms) should exceed flat ($flatRms)", boostRms > flatRms * 1.6)

        val highTone = generateStereoSinePcm16(freqHz = 9000.0, frames = 4096, amplitude = 0.2f)
        flatProc.flush()
        flatProc.queueInput(highTone.slice().order(ByteOrder.nativeOrder()))
        highShelfCutProc.queueInput(highTone.slice().order(ByteOrder.nativeOrder()))
        val flatHighRms = measureStereoRmsPcm16(flatProc.getOutput())
        val cutHighRms = measureStereoRmsPcm16(highShelfCutProc.getOutput())
        assertTrue("High-shelf cut + negative preamp ($cutHighRms) should reduce 9kHz RMS vs flat ($flatHighRms)", cutHighRms < flatHighRms * 0.45)

        val activeSnap = highShelfCutProc.getConfigSnapshot()
        assertTrue(activeSnap.hasActiveParametric)
        assertTrue(activeSnap.effectivePreampLinear < 0.7f)

        highShelfCutProc.setDspEqEnabled(false)
        val bypassedSnap = highShelfCutProc.getConfigSnapshot()
        assertFalse(bypassedSnap.hasActiveParametric)
        assertEquals(bypassedSnap.preampLinear, bypassedSnap.effectivePreampLinear, 0.0001f)
    }

    @Test
    fun audioTagWriter_rewritesMp3AndFlacContainersPreservingAudioAndLyricsRoundTrip() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioPayload = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64, 0x11, 0x22, 0x33, 0x44)
        val emptyId3v23 = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0, 0, 0, 0, 0)
        val origMp3 = emptyId3v23 + audioPayload

        val rewrittenMp3 = AudioTagWriter.rewriteAudioBytes(
            originalBytes = origMp3,
            mimeType = "audio/mpeg",
            payload = FileTagPayload(
                title = "Velvet Sky",
                artist = "Kairo",
                album = "Afterglow",
                genre = "Synthwave",
                year = 2025,
                lyrics = "[00:05.00]Glowing neon horizon"
            )
        ).getOrThrow()

        assertArrayEquals(
            audioPayload,
            rewrittenMp3.copyOfRange(rewrittenMp3.size - audioPayload.size, rewrittenMp3.size)
        )
        val tempMp3 = File(context.cacheDir, "test_tag_roundtrip.mp3").apply { writeBytes(rewrittenMp3) }
        try {
            val extractedMp3Lyrics = LyricsParser.extractEmbeddedId3Lyrics(context, Uri.fromFile(tempMp3))
            assertEquals("[00:05.00]Glowing neon horizon", extractedMp3Lyrics)
        } finally {
            tempMp3.delete()
        }

        // Minimal valid FLAC: "fLaC" + final STREAMINFO block (type 0, length 34) + audio payload
        val streamInfoData = ByteArray(34) { idx -> (idx + 1).toByte() }
        val origFlac = byteArrayOf(
            'f'.code.toByte(), 'L'.code.toByte(), 'a'.code.toByte(), 'C'.code.toByte(),
            0x80.toByte(), 0x00, 0x00, 34
        ) + streamInfoData + audioPayload

        val rewrittenFlac = AudioTagWriter.rewriteAudioBytes(
            originalBytes = origFlac,
            mimeType = "audio/flac",
            payload = FileTagPayload(
                title = "Crystal Lossless",
                artist = "Solstice",
                album = "Tide",
                genre = "Ambient",
                year = 2024,
                lyrics = "[00:10.00]Deep ocean bloom"
            )
        ).getOrThrow()

        assertEquals("fLaC", String(rewrittenFlac, 0, 4, Charsets.US_ASCII))
        assertArrayEquals(streamInfoData, rewrittenFlac.copyOfRange(8, 8 + 34))
        assertArrayEquals(
            audioPayload,
            rewrittenFlac.copyOfRange(rewrittenFlac.size - audioPayload.size, rewrittenFlac.size)
        )
        val tempFlac = File(context.cacheDir, "test_tag_roundtrip.flac").apply { writeBytes(rewrittenFlac) }
        try {
            val extractedFlacLyrics = LyricsParser.extractEmbeddedId3Lyrics(context, Uri.fromFile(tempFlac))
            assertEquals("[00:10.00]Deep ocean bloom", extractedFlacLyrics)
        } finally {
            tempFlac.delete()
        }
    }

    @Test
    fun sidecarLrcKeyNormalizesPaths_andInsertLyricsIfMissingNeverOverwritesUserEdits() = runBlocking {
        assertEquals(
            MediaStoreScanner.sidecarLrcKey("Music\\Ambient\\", " Track One.FLAC "),
            MediaStoreScanner.sidecarLrcKey("music/ambient", "track one.lrc")
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.sonicBloomDao()
            dao.upsertLyrics(
                TrackLyricsEntity(
                    trackId = "ms_42",
                    rawLyrics = "[00:01.00]User edited line",
                    sourceLabel = "Studio Text",
                    offsetMs = 250
                )
            )
            val ignoredRowId = dao.insertLyricsIfMissing(
                TrackLyricsEntity(
                    trackId = "ms_42",
                    rawLyrics = "[00:02.00]Sidecar line",
                    sourceLabel = "Sidecar .lrc",
                    offsetMs = 0
                )
            )
            assertEquals(-1L, ignoredRowId)
            val stored = dao.observeLyricsForTrack("ms_42").first()
            assertEquals("[00:01.00]User edited line", stored?.rawLyrics)
            assertEquals("Studio Text", stored?.sourceLabel)
            assertEquals(250, stored?.offsetMs)

            val insertedRowId = dao.insertLyricsIfMissing(
                TrackLyricsEntity(
                    trackId = "ms_43",
                    rawLyrics = "[00:04.00]Fresh sidecar",
                    sourceLabel = "Sidecar .lrc",
                    offsetMs = 0
                )
            )
            assertTrue(insertedRowId > 0L)
        } finally {
            db.close()
        }
    }

    @Test
    fun repository_queueWorkspacesRoundTrip_andAnnotationsDoNotReemitAllTracks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SonicBloomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.sonicBloomDao()
            val repo = MusicLibraryRepository(context, dao, db)

            // Queue snapshot workspace CRUD + AutoEq profile persistence
            val savedId = repo.saveQueueSnapshot(
                name = "Focus Session",
                trackIds = listOf("t1", "t2", "t3"),
                pinnedTrackIds = setOf("t2"),
                currentIndex = 1
            )
            val workspaces = repo.queueSnapshots.first { it.isNotEmpty() }
            assertEquals(1, workspaces.size)
            assertEquals(savedId, workspaces[0].id)
            assertEquals("Focus Session", workspaces[0].name)
            assertEquals(listOf("t1", "t2", "t3"), workspaces[0].trackIds)
            assertEquals(setOf("t2"), workspaces[0].pinnedTrackIds)
            assertEquals(1, workspaces[0].currentIndex)

            assertNotNull(repo.getQueueSnapshotEntity(savedId))
            repo.deleteQueueSnapshot(savedId)
            assertNull(repo.getQueueSnapshotEntity(savedId))

            val autoProfile = AutoEqProfile(
                name = "HD600",
                preampDb = -5.2f,
                filters = listOf(AutoEqFilterSpec(freqHz = 3000f, gainDb = -2.4f, q = 1.8f))
            )
            repo.saveAutoEqProfile(autoProfile)
            assertEquals("HD600", repo.getAutoEqProfile("HD600")?.name)
            repo.deleteAutoEqProfile("HD600")
            assertNull(repo.getAutoEqProfile("HD600"))

            // Verify annotations update trackAnnotations without triggering allTracks re-emissions
            dao.insertImportedTrack(
                ImportedTrackEntity(
                    id = "imp_1",
                    contentUri = "content://docs/imp_1",
                    title = "Silent Bloom",
                    artist = "Aura",
                    album = "Nocturne",
                    durationMs = 1_200_000L,
                    mimeType = "audio/flac",
                    bitrateKbps = 1000,
                    sizeBytes = 32_000_000L,
                    folderName = "Studio"
                )
            )
            repo.allTracks.first { it.any { t -> t.id == "imp_1" } }

            val emissions = AtomicInteger(0)
            val collectJob = launch(Dispatchers.Unconfined) {
                repo.allTracks.collect {
                    emissions.incrementAndGet()
                }
            }
            var waitWaitedMs = 0
            while (emissions.get() == 0 && waitWaitedMs < 2_000) {
                delay(15)
                waitWaitedMs += 15
            }
            assertTrue("Expected initial allTracks emission before testing annotations isolation", emissions.get() >= 1)
            val baselineEmissions = emissions.get()
            repo.saveTrackResumePosition("imp_1", 180_000L)
            repo.setTrackRating("imp_1", 5)
            repo.setTrackMoodTags("imp_1", listOf("Focus", "Late Night"))
            delay(150)

            val annotation = repo.trackAnnotations.first { it["imp_1"]?.rating == 5 }["imp_1"]
            assertNotNull(annotation)
            assertEquals(180_000L, annotation?.resumePositionMs)
            assertEquals(listOf("Focus", "Late Night"), annotation?.moodTags)
            assertEquals(
                "Updating track_annotations must not trigger allTracks re-emission",
                baselineEmissions,
                emissions.get()
            )
            collectJob.cancel()
        } finally {
            db.close()
        }
    }

    @Test
    fun mediaLibraryTree_buildsRootCategoriesResolvesWorkspacesSearches_andGuardsCallers() {
        val t1 = sampleTrack("t1", "Velvet Echo", isFav = true, album = "Dawn", artist = "Kairo")
        val t2 = sampleTrack("t2", "Solar Drift", isFav = false, album = "Dawn", artist = "Kairo")
        val t3 = sampleTrack("t3", "Glass Rain", isFav = false, album = "Tide", artist = "Mira")
        val snapshot = LibraryTreeSnapshot(
            tracks = listOf(t1, t2, t3),
            playlists = listOf(PlaylistInfo(id = 10L, name = "Road Trip", trackIds = listOf("t2", "t3"), coverArtUri = null)),
            queueSnapshots = listOf(
                QueueSnapshotSummary(
                    id = 77L,
                    name = "Commute",
                    trackIds = listOf("t3", "t1"),
                    pinnedTrackIds = setOf("t1"),
                    currentIndex = 1
                )
            )
        )

        val rootChildren = SonicBloomMediaLibraryTree.getChildren(snapshot, SonicBloomMediaLibraryTree.NODE_ROOT, 0, 20)
        assertNotNull(rootChildren)
        assertEquals(7, rootChildren!!.size)
        assertEquals(
            listOf(
                SonicBloomMediaLibraryTree.NODE_FAVORITES,
                SonicBloomMediaLibraryTree.NODE_ALBUMS,
                SonicBloomMediaLibraryTree.NODE_ARTISTS,
                SonicBloomMediaLibraryTree.NODE_FOLDERS,
                SonicBloomMediaLibraryTree.NODE_PLAYLISTS,
                SonicBloomMediaLibraryTree.NODE_SMART_MIXES,
                SonicBloomMediaLibraryTree.NODE_WORKSPACES
            ),
            rootChildren.map { it.mediaId }
        )

        val pagedAlbums = SonicBloomMediaLibraryTree.getChildren(snapshot, SonicBloomMediaLibraryTree.NODE_ALBUMS, page = 1, pageSize = 1)
        assertEquals(1, pagedAlbums?.size)

        val albumItemResolution = SonicBloomMediaLibraryTree.resolvePlayableItems(
            snapshot = snapshot,
            requestedItems = listOf(MediaItem.Builder().setMediaId("sb_play|sb_album:Dawn||Kairo|t1").build()),
            requestedStartIndex = 0
        )
        assertEquals(listOf("t2", "t1"), albumItemResolution.mediaItems.map { it.mediaId })
        assertEquals(1, albumItemResolution.startIndex)

        val workspaceResolution = SonicBloomMediaLibraryTree.resolvePlayableItems(
            snapshot = snapshot,
            requestedItems = listOf(MediaItem.Builder().setMediaId("sb_workspace:77").build()),
            requestedStartIndex = 0
        )
        assertEquals(listOf("t3", "t1"), workspaceResolution.mediaItems.map { it.mediaId })
        assertEquals(1, workspaceResolution.startIndex)
        assertEquals(setOf("t1"), workspaceResolution.pinnedTrackIds)

        val voiceResolution = SonicBloomMediaLibraryTree.resolvePlayableItems(
            snapshot = snapshot,
            requestedItems = listOf(
                MediaItem.Builder()
                    .setMediaId("voice_req")
                    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery("Glass").build())
                    .build()
            ),
            requestedStartIndex = 0
        )
        assertEquals(listOf("t3"), voiceResolution.mediaItems.map { it.mediaId })

        val (searchResults, totalHits) = SonicBloomMediaLibraryTree.search(snapshot, "Velvet", 0, 10)
        assertEquals(1, totalHits)
        assertEquals("Velvet Echo", searchResults.first().mediaMetadata.title.toString())

        val selfPkg = "com.sonicbloom.player"
        assertTrue(SonicBloomPlaybackService.isTrustedControllerCaller(false, selfPkg, selfPkg))
        assertTrue(SonicBloomPlaybackService.isTrustedControllerCaller(false, "com.google.android.projection.gearhead", selfPkg))
        assertTrue(SonicBloomPlaybackService.isTrustedControllerCaller(false, "com.android.car.media", selfPkg))
        assertTrue(SonicBloomPlaybackService.isTrustedControllerCaller(true, "com.unknown.oem", selfPkg))
        assertFalse(SonicBloomPlaybackService.isTrustedControllerCaller(false, "com.malicious.spy", selfPkg))
    }

    private fun generateStereoSinePcm16(
        freqHz: Double,
        sampleRateHz: Int = 44100,
        frames: Int = 4096,
        amplitude: Float = 0.2f
    ): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val s = sin(2.0 * PI * freqHz * i / sampleRateHz) * amplitude
            val sample = (s * 32767.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            buffer.putShort(sample)
            buffer.putShort(sample)
        }
        buffer.flip()
        return buffer
    }

    private fun measureStereoRmsPcm16(buffer: ByteBuffer): Double {
        val dup = buffer.slice().order(ByteOrder.nativeOrder())
        var sum = 0.0
        var frames = 0
        var idx = 0
        while (dup.remaining() >= 4) {
            val l = dup.short.toDouble() / 32768.0
            dup.short
            if (idx >= 512) {
                sum += l * l
                frames++
            }
            idx++
        }
        return sqrt(sum / frames.coerceAtLeast(1))
    }

    private fun sampleTrack(
        id: String,
        title: String,
        isFav: Boolean = false,
        album: String = "Afterglow",
        artist: String = "Kairo"
    ) = AudioTrack(
        id = id,
        contentUri = "content://media/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = 1L,
        durationMs = 195_000L,
        albumArtUri = null,
        folderName = "Studio",
        mimeType = "audio/mpeg",
        bitrateKbps = 320,
        sizeBytes = 6_200_000L,
        dateAddedSec = 1700000000L,
        isFavorite = isFav
    )
}
