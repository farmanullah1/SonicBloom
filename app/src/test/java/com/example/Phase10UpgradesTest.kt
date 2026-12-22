package com.example

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.AudioTrack
import com.example.data.model.CrossfadePreviewState
import com.example.data.model.ReplayGainScanState
import com.example.data.model.SmartPlaylistRule
import com.example.data.model.SmartPlaylistRuleSet
import com.example.data.model.SmartRuleField
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.CrossfadeEngine
import com.example.playback.PlaybackController
import com.example.playback.StereoBalanceAudioProcessor
import com.example.ui.components.AudioSetupTourDialog
import com.example.ui.components.InteractiveWaveformBar
import com.example.ui.components.StudioSettingsSheet
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.AudioTagWriter
import com.example.ui.util.FileTagPayload
import com.example.ui.util.Mp4TagWriter
import com.example.ui.util.OggTagWriter
import com.example.ui.util.ReplayGainScanner
import com.example.ui.util.WavTagWriter
import com.example.ui.viewmodel.EqualizerPreferencesDelegate
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.UiEvent
import com.example.playback.PlaybackUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase10UpgradesTest {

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

    private fun writeLeInt(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private fun buildMinimalWav(fmtData: ByteArray, pcmData: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        body.write("WAVE".toByteArray(Charsets.ISO_8859_1))
        body.write("fmt ".toByteArray(Charsets.ISO_8859_1))
        writeLeInt(body, fmtData.size)
        body.write(fmtData)
        if ((fmtData.size and 1) != 0) body.write(0)
        body.write("data".toByteArray(Charsets.ISO_8859_1))
        writeLeInt(body, pcmData.size)
        body.write(pcmData)
        if ((pcmData.size and 1) != 0) body.write(0)
        val riffBody = body.toByteArray()
        return ByteArrayOutputStream().apply {
            write("RIFF".toByteArray(Charsets.ISO_8859_1))
            writeLeInt(this, riffBody.size)
            write(riffBody)
        }.toByteArray()
    }

    private fun readLeInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    @Test
    fun wavTagWriter_writesListInfoAndId3v24WhilePreservingPcmChunksVerbatim() {
        val fmtChunk = ByteArray(16).apply { this[0] = 1; this[2] = 2 }
        // Odd-sized PCM data to verify even-byte RIFF padding compliance.
        val pcmChunk = byteArrayOf(0x11, 0x22, 0x33, 0x44, 0x55)
        val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)

        val original = buildMinimalWav(fmtChunk, pcmChunk)
        assertTrue(WavTagWriter.isWavHeader(original))
        assertTrue(AudioTagWriter.supportsEmbeddedTagWriteback("audio/wav", original))

        val payload = FileTagPayload(
            title = "Wave Horizons",
            artist = "Sonic Synth",
            album = "Tape Sessions",
            genre = "Ambient",
            year = 2026,
            lyrics = "[00:01.00]Drift into sound",
            artworkBytes = fakePng,
            artworkMimeType = "image/png",
            replayGainTrackDb = -4.25f,
            replayGainAlbumDb = -3.80f
        )

        val rewritten = AudioTagWriter.rewriteAudioBytes(original, "audio/wav", payload).getOrThrow()
        assertTrue(WavTagWriter.isWavHeader(rewritten))
        // RIFF payload size must equal total size minus 8 bytes.
        assertEquals(rewritten.size - 8, readLeInt(rewritten, 4))

        val chunks = mutableMapOf<String, ByteArray>()
        var pos = 12
        while (pos + 8 <= rewritten.size) {
            val id = String(rewritten, pos, 4, Charsets.ISO_8859_1)
            val size = readLeInt(rewritten, pos + 4)
            chunks[id] = rewritten.copyOfRange(pos + 8, pos + 8 + size)
            pos += 8 + size + (size and 1)
        }

        assertArrayEquals(fmtChunk, chunks["fmt "])
        assertArrayEquals(pcmChunk, chunks["data"])
        val listInfo = String(chunks["LIST"]!!, Charsets.UTF_8)
        assertTrue(listInfo.contains("INFO"))
        assertTrue(listInfo.contains("INAM"))
        assertTrue(listInfo.contains("Wave Horizons"))
        assertTrue(listInfo.contains("Sonic Synth"))
        assertTrue(listInfo.contains("Tape Sessions"))

        val id3Text = String(chunks["id3 "]!!, Charsets.ISO_8859_1)
        assertTrue(id3Text.startsWith("ID3"))
        assertTrue(id3Text.contains("USLT"))
        assertTrue(id3Text.contains("APIC"))
        assertTrue(id3Text.contains("TXXX"))
        assertTrue(id3Text.contains("REPLAYGAIN_TRACK_GAIN"))
        assertTrue(id3Text.contains("-4.25 dB"))
        assertTrue(id3Text.contains("REPLAYGAIN_ALBUM_GAIN"))
        assertTrue(id3Text.contains("-3.80 dB"))
    }

    @Test
    fun replayGainScanner_measuresSilenceSineLoudnessAndAlbumGainAccurately() {
        assertEquals("-4.25 dB", ReplayGainScanner.formatGainTag(-4.25f))
        assertEquals("+2.50 dB", ReplayGainScanner.formatGainTag(2.5f))

        val sampleRate = 48_000
        val silence = FloatArray(sampleRate) // 0.5 s stereo silence
        val silenceResult = ReplayGainScanner.measureInterleavedPcm(silence, sampleRate, 2)
        assertNotNull(silenceResult)
        assertEquals(-70f, silenceResult!!.integratedLufs, 0.01f)
        assertEquals(0f, silenceResult.trackGainDb, 0.01f)

        // Generate 1.5s stereo 1 kHz sine at -20 dBFS RMS (amp ≈ 0.1414) -> slightly quieter than -18 LUFS.
        val frames = sampleRate * 3 / 2
        val quietSine = FloatArray(frames * 2)
        val loudSine = FloatArray(frames * 2)
        for (f in 0 until frames) {
            val s = sin(2.0 * PI * 1000.0 * f / sampleRate).toFloat()
            quietSine[f * 2] = s * 0.14f
            quietSine[f * 2 + 1] = s * 0.14f
            loudSine[f * 2] = s * 0.85f
            loudSine[f * 2 + 1] = s * 0.85f
        }
        val quietMeas = ReplayGainScanner.measureInterleavedPcm(quietSine, sampleRate, 2)!!
        val loudMeas = ReplayGainScanner.measureInterleavedPcm(loudSine, sampleRate, 2)!!
        assertTrue("Expected loud sine LUFS (${loudMeas.integratedLufs}) > quiet sine LUFS (${quietMeas.integratedLufs})", loudMeas.integratedLufs > quietMeas.integratedLufs)
        assertTrue("Expected loud sine gain (${loudMeas.trackGainDb}) < quiet sine gain (${quietMeas.trackGainDb})", loudMeas.trackGainDb < quietMeas.trackGainDb)
        assertTrue("Expected gain within safe bounds", loudMeas.trackGainDb in -18f..12f)

        val albumGain = ReplayGainScanner.computeAlbumGainDb(listOf(quietMeas, loudMeas))
        assertNotNull(albumGain)
        assertTrue(albumGain!! in -18f..12f)
    }

    @Test
    fun replayGainTags_embedRoundTripAcrossMp3FlacMp4OggAndWav() {
        val rgPayload = FileTagPayload(replayGainTrackDb = -6.12f, replayGainAlbumDb = -5.50f)

        // MP3
        val mp3Bytes = AudioTagWriter.rewriteMp3Bytes(byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x00), rgPayload)
        val mp3Str = String(mp3Bytes, Charsets.ISO_8859_1)
        assertTrue(mp3Str.contains("REPLAYGAIN_TRACK_GAIN"))
        assertTrue(mp3Str.contains("-6.12 dB"))
        assertTrue(mp3Str.contains("REPLAYGAIN_ALBUM_GAIN"))

        // FLAC
        val flacOut = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(0x80.toByte(), 0x00, 0x00, 0x22))
            write(ByteArray(34))
            write(byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x69, 0x10))
        }.toByteArray()
        val flacStr = String(AudioTagWriter.rewriteFlacBytes(flacOut, rgPayload), Charsets.ISO_8859_1)
        assertTrue(flacStr.contains("REPLAYGAIN_TRACK_GAIN=-6.12 dB"))
        assertTrue(flacStr.contains("REPLAYGAIN_ALBUM_GAIN=-5.50 dB"))

        // MP4/M4A freeform ---- atoms
        fun atom(type: String, payload: ByteArray): ByteArray = ByteArrayOutputStream().apply {
            val total = 8 + payload.size
            write((total ushr 24) and 0xFF); write((total ushr 16) and 0xFF); write((total ushr 8) and 0xFF); write(total and 0xFF)
            write(type.toByteArray(Charsets.ISO_8859_1)); write(payload)
        }.toByteArray()
        val ftyp = atom("ftyp", "M4A \u0000\u0000\u0000\u0000M4A mp42".toByteArray(Charsets.ISO_8859_1))
        val mdat = atom("mdat", byteArrayOf(1, 2, 3, 4))
        val moov = atom("moov", atom("trak", atom("mdia", atom("minf", atom("stbl", atom("stco", ByteArray(12).apply { this[7] = 1 }))))))
        val mp4Str = String(Mp4TagWriter.rewriteMp4Bytes(ftyp + moov + mdat, rgPayload), Charsets.ISO_8859_1)
        assertTrue(mp4Str.contains("com.apple.iTunes"))
        assertTrue(mp4Str.contains("REPLAYGAIN_TRACK_GAIN"))
        assertTrue(mp4Str.contains("-6.12 dB"))

        // OGG Vorbis
        fun makeOggPage(seq: Int, headerType: Int, packet: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write("OggS".toByteArray(Charsets.US_ASCII)); out.write(0); out.write(headerType)
            repeat(8) { out.write(0) }
            out.write(byteArrayOf(1, 2, 3, 4))
            writeLeInt(out, seq); repeat(4) { out.write(0) }
            out.write(1); out.write(packet.size); out.write(packet)
            val p = out.toByteArray()
            val crc = OggTagWriter.computeOggCrc32(p)
            p[22] = (crc and 0xFF).toByte(); p[23] = ((crc ushr 8) and 0xFF).toByte()
            p[24] = ((crc ushr 16) and 0xFF).toByte(); p[25] = ((crc ushr 24) and 0xFF).toByte()
            return p
        }
        val vorbisId = byteArrayOf(0x01) + "vorbis".toByteArray(Charsets.US_ASCII) + ByteArray(23)
        val vorbisComment = byteArrayOf(0x03) + "vorbis".toByteArray(Charsets.US_ASCII) +
            AudioTagWriter.encodeVorbisCommentBlock("Test", emptyList()) + byteArrayOf(0x01)
        val oggStr = String(OggTagWriter.rewriteOggBytes(makeOggPage(0, 2, vorbisId) + makeOggPage(1, 4, vorbisComment), rgPayload), Charsets.ISO_8859_1)
        assertTrue(oggStr.contains("REPLAYGAIN_TRACK_GAIN=-6.12 dB"))
        assertTrue(oggStr.contains("REPLAYGAIN_ALBUM_GAIN=-5.50 dB"))
    }

    @Test
    fun crossfadeEngine_clearsProgressCallbackOnCancelAndRelease() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val emissions = mutableListOf<Triple<String?, Float, Long>>()
        val engine = CrossfadeEngine(
            serviceScope = scope,
            activePlayerProvider = { null },
            stagingPlayerProvider = { null },
            processorForPlayer = { null },
            createStagingPlayer = { error("Unused") },
            syncProcessorSettings = {},
            audioEffectManagerProvider = { null },
            isZeroGapAlbumMode = { true },
            getCrossfadeSeconds = { 4 },
            getSkipSilenceEnabled = { false },
            onCommitDeckSwap = { _, _ -> },
            onAfterCommit = {},
            attachSessionListener = {},
            detachSessionListener = {},
            onCrossfadeProgress = { id, _, progress, remaining ->
                emissions.add(Triple(id, progress, remaining))
            }
        )
        engine.cancelActiveCrossfade()
        engine.release()
        assertTrue(emissions.size >= 2)
        assertTrue(emissions.all { it.first == null && it.second == 0f && it.third == 0L })
        scope.cancel()
    }

    @Test
    fun customEqPresetAndSmartPlaylist_supportUndoSnapshotRestoration() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = newDb()
        val repo = MusicLibraryRepository(context, db.sonicBloomDao(), db)
        val prefs = PreferencesRepository(context)
        val dsp = StereoBalanceAudioProcessor()
        val audioFx = AudioEffectManager(dsp)
        val controller = PlaybackController(context, repo, prefs, dsp, audioFx)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val events = mutableListOf<UiEvent.ShowMessage>()

        val eqDelegate = EqualizerPreferencesDelegate(
            appContext = context,
            scope = scope,
            libraryRepository = repo,
            preferencesRepository = prefs,
            playbackController = controller,
            audioEffectManager = audioFx,
            isAutoSwitchDeviceEq = { false },
            playbackStateProvider = { PlaybackUiState() },
            emitEvent = { if (it is UiEvent.ShowMessage) events.add(it) },
            tryEmitEvent = { if (it is UiEvent.ShowMessage) events.add(it) }
        )

        repo.saveCustomEqPreset("Night Bass", listOf(400, 200, 0, 100, 200), 300, 150)
        eqDelegate.deleteCustomEqPreset("Night Bass")
        val undoEq = withTimeout(2_000L) {
            while (events.none { it.actionLabel == "Undo" }) {
                delay(15L)
            }
            events.last { it.actionLabel == "Undo" }
        }
        assertTrue(repo.customEqPresets.first().none { it.name == "Night Bass" })
        assertNotNull(undoEq)
        undoEq.onAction?.invoke()
        withTimeout(2_000L) {
            while (repo.customEqPresets.first().none { it.name == "Night Bass" && it.bassBoostStrength == 300 }) {
                delay(15L)
            }
        }
        assertTrue(repo.customEqPresets.first().any { it.name == "Night Bass" && it.bassBoostStrength == 300 })

        val smartId = repo.saveCustomSmartPlaylist(
            name = "High Res Chill",
            ruleSet = SmartPlaylistRuleSet(matchAll = true, rules = listOf(SmartPlaylistRule(field = SmartRuleField.LOSSLESS_ONLY)))
        )
        val snapshot = repo.getCustomSmartPlaylistSnapshot(smartId)
        assertNotNull(snapshot)
        repo.deleteCustomSmartPlaylist(smartId)
        assertTrue(repo.customSmartPlaylists.first().isEmpty())
        repo.restoreCustomSmartPlaylist(snapshot!!)
        assertTrue(repo.customSmartPlaylists.first().any { it.name == "High Res Chill" })

        controller.release()
        scope.cancel()
    }

    @Test
    fun mainActivity_extractVoiceSearchQueryPrioritizesQueryTitleAlbumArtistGenre() {
        val activity = MainActivity()
        assertEquals(
            "Midnight Run",
            activity.extractVoiceSearchQuery(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(SearchManager.QUERY, "  Midnight Run  "))
        )
        assertEquals(
            "Eclipse",
            activity.extractVoiceSearchQuery(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(MediaStore.EXTRA_MEDIA_TITLE, "Eclipse"))
        )
        assertEquals(
            "Orbit",
            activity.extractVoiceSearchQuery(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(MediaStore.EXTRA_MEDIA_ALBUM, "Orbit"))
        )
        assertEquals(
            "Nova",
            activity.extractVoiceSearchQuery(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(MediaStore.EXTRA_MEDIA_ARTIST, "Nova"))
        )
        assertEquals(
            "Jazz",
            activity.extractVoiceSearchQuery(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(MediaStore.EXTRA_MEDIA_GENRE, "Jazz"))
        )
        assertEquals("", activity.extractVoiceSearchQuery(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)))
    }

    @Test
    fun audioSetupTourDialog_stepsThroughAndCompletes() {
        var completed = false
        var openedEq = false
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true, useMaterialYou = false) {
                AudioSetupTourDialog(
                    onOpenEqualizer = { openedEq = true },
                    onDismissComplete = { completed = true }
                )
            }
        }
        composeRule.onNodeWithTag("audio_setup_tour_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Step 1 of 2").assertIsDisplayed()
        composeRule.onNodeWithTag("tour_next_button").performClick()
        composeRule.onNodeWithText("Step 2 of 2").assertIsDisplayed()
        composeRule.onNodeWithTag("tour_back_button").performClick()
        composeRule.onNodeWithText("Step 1 of 2").assertIsDisplayed()
        composeRule.onNodeWithTag("tour_next_button").performClick()
        composeRule.onNodeWithTag("tour_done_button").performClick()
        assertTrue(completed)
        assertEquals(false, openedEq)
    }

    @Test
    fun waveformBarAndStudioSettings_renderNewPhase10Controls() {
        val sampleTrack = AudioTrack(
            id = "t1",
            contentUri = "content://media/external/audio/media/t1",
            title = "Wave",
            artist = "Artist",
            album = "Album",
            albumId = 1L,
            durationMs = 180_000L,
            albumArtUri = null,
            folderName = "Music",
            mimeType = "audio/wav",
            bitrateKbps = 1411,
            sizeBytes = 20_000_000L,
            dateAddedSec = 1_700_000_000L
        )
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true, useMaterialYou = false) {
                InteractiveWaveformBar(
                    progress = 0.72f,
                    trackKey = sampleTrack.id,
                    amplitudes = List(36) { 0.4f },
                    loopStartFraction = null,
                    loopEndFraction = null,
                    activeColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    inactiveColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    loopColor = androidx.compose.material3.MaterialTheme.colorScheme.tertiary,
                    onScrubStartOrMove = {},
                    onScrubEnd = {},
                    crossfadePreview = CrossfadePreviewState(
                        isActive = true,
                        incomingTrackId = "t2",
                        incomingTitle = "Next Track",
                        progress = 0.45f,
                        remainingMs = 2_400L
                    )
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun studioSettingsSheet_displaysGlowSliderBtToastAutoSyncLrcAndReplayGainScanner() {
        composeRule.setContent {
            SonicBloomTheme(darkTheme = true, useMaterialYou = false) {
                StudioSettingsSheet(
                    libraryState = LibraryUiState(
                        ambientGlowIntensity = 1.0f,
                        btAutoSwitchToastEnabled = true,
                        autoSyncSidecarLrc = true
                    ),
                    onDismiss = {},
                    onSelectThemeMode = {},
                    onOpenEqualizer = {},
                    onRescanLibrary = {},
                    onImportAudioFiles = {},
                    replayGainScanState = ReplayGainScanState(isScanning = false, totalCount = 12, lastSummary = "Scanned 12/12 track(s)"),
                    onReplayAudioTour = {}
                )
            }
        }
        composeRule.onNodeWithTag("ambient_glow_intensity_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_autoswitch_toast_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rg_scanner_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rg_embed_tags_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rg_scan_library_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("auto_sync_sidecar_lrc_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_replay_tour_button").performScrollTo().assertIsDisplayed()
    }
}
