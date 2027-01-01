package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.example.data.model.AlbumSummary
import com.example.data.model.AudioTrack
import com.example.data.model.BackupDiffLine
import com.example.data.model.BackupDiffSummary
import com.example.data.model.BackupExportBaseline
import com.example.data.model.EqSnapshotSlot
import com.example.data.model.ThrowbackMemory
import com.example.data.model.TrackAnnotation
import com.example.data.model.computeBackupDiff
import com.example.data.model.computeOnThisDayMemories
import com.example.data.model.groupAlbumsByDecade
import com.example.data.model.pickSmartRadioTrack
import com.example.data.model.sanitizeTiltEqDb
import com.example.data.model.sanitizeVolumeCapDb
import com.example.playback.HearingSafeCapStage
import com.example.playback.StereoBalanceAudioProcessor
import com.example.playback.TiltEqStage
import com.example.ui.components.BackupReminderDiffStrip
import com.example.ui.components.BrowseDecadeTimeline
import com.example.ui.components.EqualizerCompareAndTiltBar
import com.example.ui.components.OnThisDayCard
import com.example.ui.components.QuickTrackPeekContent
import com.example.ui.components.RadioSteeringSection
import com.example.ui.components.StudioUtilitySafetySection
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.util.LibraryBackupCodec
import kotlinx.serialization.json.Json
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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class Phase24UpgradeSuiteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String = "Nova",
        album: String = "Midnight",
        year: Int = 2022,
        lastPlayedAt: Long = 0L
    ) = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = 1L,
        durationMs = 180_000L,
        contentUri = "content://media/external/audio/media/$id",
        albumArtUri = null,
        folderName = "Music",
        mimeType = "audio/flac",
        sizeBytes = 6_000_000L,
        bitrateKbps = 1411,
        sampleRateHz = 48_000,
        channelCount = 2,
        year = year,
        dateAddedSec = 100L,
        lastPlayedAt = lastPlayedAt,
        rating = 4,
        moodTags = listOf("Focus", "Late Night")
    )

    @Test
    fun tiltEqStage_warmsAndBrightensAroundPivotAndZeroIsUnity() {
        val sampleRate = 48_000
        val stage = TiltEqStage()

        fun measureGain(tiltDb: Float, freqHz: Double): Double {
            stage.configure(sampleRate, tiltDb)
            stage.reset()
            var outSq = 0.0
            var inSq = 0.0
            val settle = 4_000
            val count = 4_000
            for (n in 0 until settle + count) {
                val x = (0.25 * sin(2.0 * PI * freqHz * n / sampleRate)).toFloat()
                stage.process(x, x)
                if (n >= settle) {
                    inSq += x * x
                    outSq += stage.outLeft * stage.outLeft
                }
            }
            return sqrt(outSq / count) / sqrt(inSq / count)
        }

        assertEquals(1.0, measureGain(0f, 150.0), 0.001)
        assertEquals(1.0, measureGain(0f, 6_000.0), 0.001)

        // Negative tilt = Warm (boosts bass, trims treble)
        val warmLow = measureGain(-6f, 120.0)
        val warmHigh = measureGain(-6f, 6_000.0)
        assertTrue("Expected warm tilt to boost lows, got $warmLow", warmLow > 1.20)
        assertTrue("Expected warm tilt to trim highs, got $warmHigh", warmHigh < 0.85)

        // Positive tilt = Bright (trims bass, boosts treble)
        val brightLow = measureGain(6f, 120.0)
        val brightHigh = measureGain(6f, 6_000.0)
        assertTrue("Expected bright tilt to trim lows, got $brightLow", brightLow < 0.85)
        assertTrue("Expected bright tilt to boost highs, got $brightHigh", brightHigh > 1.20)

        assertEquals(-6f, sanitizeTiltEqDb(-18f), 0.001f)
        assertEquals(6f, sanitizeTiltEqDb(18f), 0.001f)
        assertEquals(0f, sanitizeTiltEqDb(Float.NaN), 0.001f)
    }

    @Test
    fun hearingSafeCapStage_limitsLoudPeaksAndRaisesGuardFlag() {
        val stage = HearingSafeCapStage()
        stage.configure(48_000, -6f) // ~0.501 linear ceiling
        assertFalse(stage.isGuardActive)

        var lastGain = 1.0f
        repeat(400) {
            lastGain = stage.computeGain(0.95f, -0.95f)
        }
        assertTrue("Expected guard active while limiting", stage.isGuardActive)
        assertTrue("Expected attenuated output peak <= ~0.56, got ${lastGain * 0.95f}", lastGain * 0.95f <= 0.56f)

        stage.configure(48_000, 0f)
        assertFalse(stage.isGuardActive)
        assertEquals(1.0f, stage.computeGain(0.95f, 0.95f), 0.0001f)

        assertEquals(-9f, sanitizeVolumeCapDb(-8.2f), 0.001f)
        assertEquals(0f, sanitizeVolumeCapDb(Float.POSITIVE_INFINITY), 0.001f)
    }

    @Test
    fun stereoBalanceAudioProcessor_swapsChannelsAndInvertsPhase() {
        val processor = StereoBalanceAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.setStereoSwapChannels(true)
        processor.setPhaseInvertEnabled(true)
        processor.flush()

        val input = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).apply {
            putShort(10_000)
            putShort(-4_000)
            flip()
        }
        processor.queueInput(input)
        val out = processor.output.order(ByteOrder.nativeOrder())
        val outL = out.short.toInt()
        val outR = out.short.toInt()

        // Swap gives (-4000, 10000); phase invert gives (4000, -10000)
        assertTrue("Expected swapped+inverted L near +4000, got $outL", abs(outL - 4_000) <= 20)
        assertTrue("Expected swapped+inverted R near -10000, got $outR", abs(outR - (-10_000)) <= 20)
    }

    @Test
    fun eqSnapshotSlot_sanitizesAndRoundTripsJson() {
        val raw = EqSnapshotSlot(
            label = "   ".repeat(12),
            activePreset = "   ",
            bandLevelsMb = listOf(2_400, -2_400),
            tiltEqDb = 20f,
            bassBoostStrength = 1_500,
            preampGainDb = -30f,
            spatialPresetName = "UNKNOWN",
            crossfeedStrength = 2f,
            tubeWarmthStrength = -1f,
            roomAmbienceStrength = Float.NaN
        ).sanitized()
        assertEquals(10, raw.bandLevelsMb.size)
        assertEquals(1_500, raw.bandLevelsMb[0])
        assertEquals(-1_500, raw.bandLevelsMb[1])
        assertEquals(6f, raw.tiltEqDb, 0.001f)
        assertEquals(1_000, raw.bassBoostStrength)
        assertEquals(-12f, raw.preampGainDb, 0.001f)
        assertEquals("OFF", raw.spatialPresetName)
        assertEquals(1f, raw.crossfeedStrength, 0.001f)
        assertEquals(0f, raw.tubeWarmthStrength, 0.001f)
        assertEquals(0f, raw.roomAmbienceStrength, 0.001f)

        val encoded = Json.encodeToString(EqSnapshotSlot.serializer(), raw)
        val decoded = Json.decodeFromString(EqSnapshotSlot.serializer(), encoded)
        assertEquals(raw, decoded)
    }

    @Test
    fun groupAlbumsByDecade_ordersDescendingWithUndatedLast() {
        val albums = listOf(
            AlbumSummary("a1", "One", "A", null, 5, 1000L, year = 1994),
            AlbumSummary("a2", "Two", "A", null, 4, 1000L, year = 2023),
            AlbumSummary("a3", "Three", "A", null, 3, 1000L, year = 2021),
            AlbumSummary("a4", "Four", "A", null, 2, 1000L, year = 0)
        )
        val buckets = groupAlbumsByDecade(albums)
        assertEquals(listOf("2020s", "1990s", "Undated"), buckets.map { it.label })
        assertEquals(listOf(2023, 2021), buckets[0].years.map { it.year })
        assertEquals(2, buckets[0].albumCount)
        assertEquals(1, buckets[2].albumCount)
    }

    @Test
    fun computeOnThisDayMemories_prefersExactAnniversaryThenThirtyDayFallback() {
        val tz = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 30, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val lastYearSameDay = Calendar.getInstance(tz).apply {
            set(2025, Calendar.DECEMBER, 30, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val t1 = sampleTrack("t1", "Anniversary Song")
        val t2 = sampleTrack("t2", "Old Song 1")
        val t3 = sampleTrack("t3", "Old Song 2")
        val oldTs = nowCal.timeInMillis - (45L * 86_400_000L)

        val exact = computeOnThisDayMemories(
            allTracks = listOf(t1, t2, t3),
            historyTimestamps = mapOf("t1" to lastYearSameDay, "t2" to oldTs, "t3" to oldTs),
            nowMs = nowCal.timeInMillis,
            timeZone = tz
        )
        assertNotNull(exact)
        assertTrue(exact!!.isExactAnniversary)
        assertEquals(listOf("t1"), exact.tracks.map { it.id })

        val fallback = computeOnThisDayMemories(
            allTracks = listOf(t2, t3),
            historyTimestamps = mapOf("t2" to oldTs, "t3" to oldTs),
            nowMs = nowCal.timeInMillis,
            timeZone = tz
        )
        assertNotNull(fallback)
        assertFalse(fallback!!.isExactAnniversary)
        assertEquals(2, fallback.tracks.size)
    }

    @Test
    fun pickSmartRadioTrack_honorsMoodLockAndArtistSkipList() {
        val a = sampleTrack("a", "Calm", artist = "SkipMe")
        val b = sampleTrack("b", "Loud", artist = "KeepMe")
        val c = sampleTrack("c", "Zen", artist = "Peaceful")
        val annotations = mapOf(
            "a" to TrackAnnotation("a", moodTags = listOf("Chill")),
            "c" to TrackAnnotation("c", moodTags = listOf("Chill"))
        )
        val picked = pickSmartRadioTrack(
            candidates = listOf(a, b, c),
            recentIds = emptySet(),
            moodLock = "Chill",
            skippedArtists = setOf("skipme"),
            annotations = annotations
        )
        assertEquals("c", picked?.id)

        // Falls back cleanly when every candidate's artist is skipped
        val fallback = pickSmartRadioTrack(
            candidates = listOf(a),
            recentIds = emptySet(),
            moodLock = null,
            skippedArtists = setOf("skipme"),
            annotations = emptyMap()
        )
        assertEquals("a", fallback?.id)
    }

    @Test
    fun computeBackupDiff_handlesFirstBackupDeltaAgeAndUpToDate() {
        val now = 20L * 86_400_000L
        val current = BackupExportBaseline(timestampMs = now, favoriteCount = 4, playlistCount = 1)

        val first = computeBackupDiff(null, current, nowMs = now)
        assertTrue(first.isFirstBackup)
        assertEquals(5, first.totalDelta)
        assertTrue(first.isReminderRecommended)

        val upToDate = computeBackupDiff(
            baseline = current.copy(timestampMs = now - 86_400_000L),
            current = current,
            nowMs = now
        )
        assertFalse(upToDate.isReminderRecommended)
        assertEquals(0, upToDate.totalDelta)

        val aged = computeBackupDiff(
            baseline = current.copy(timestampMs = now - 15L * 86_400_000L),
            current = current,
            nowMs = now
        )
        assertTrue(aged.isReminderRecommended)
        assertEquals(15, aged.ageDays)
    }

    @Test
    fun backupCodec_v7RoundTripAndLegacyV1ToV6Compatibility() {
        val slotAJson = Json.encodeToString(
            EqSnapshotSlot.serializer(),
            EqSnapshotSlot(label = "Slot A", activePreset = "Jazz", tiltEqDb = -2.5f)
        )
        val snapshot = LibraryBackupCodec.buildSnapshot(
            favorites = emptyList(),
            playlists = emptyList(),
            playHistory = emptyList(),
            bookmarks = emptyList(),
            overrides = emptyList(),
            lyrics = emptyList(),
            eqPresets = emptyList(),
            tiltEqDb = 1.5f,
            volumeCapDb = -6f,
            stereoSwapChannels = true,
            phaseInvertEnabled = true,
            eqSnapshotSlotA = slotAJson,
            eqSnapshotSlotB = null,
            radioMoodLock = "Focus",
            radioSkippedArtists = listOf("Blocked Artist")
        )
        assertEquals(9, snapshot.schemaVersion)
        val decoded = LibraryBackupCodec.decode(LibraryBackupCodec.encode(snapshot)).getOrThrow()
        assertEquals(1.5f, decoded.tiltEqDb!!, 0.001f)
        assertEquals(-6f, decoded.volumeCapDb!!, 0.001f)
        assertEquals(true, decoded.stereoSwapChannels)
        assertEquals(true, decoded.phaseInvertEnabled)
        val decodedSlotA = Json.decodeFromString(EqSnapshotSlot.serializer(), decoded.eqSnapshotSlotA!!)
        assertEquals("Jazz", decodedSlotA.activePreset)
        assertEquals("Focus", decoded.radioMoodLock)
        assertEquals(listOf("Blocked Artist"), decoded.radioSkippedArtists)

        val summary = LibraryBackupCodec.buildPreviewSummary(decoded)
        assertTrue(summary.hasPhase24DspSettings)
        assertTrue(summary.hasRadioSettings)

        for (legacyVersion in 1..6) {
            val legacyJson = """{"schemaVersion":$legacyVersion,"favoriteTrackIds":["t1"]}"""
            val parsed = LibraryBackupCodec.decode(legacyJson).getOrThrow()
            assertEquals(legacyVersion, parsed.schemaVersion)
            assertNull(parsed.tiltEqDb)
            assertFalse(LibraryBackupCodec.buildPreviewSummary(parsed).hasPhase24DspSettings)
        }
    }

    @Test
    fun phase24Components_renderAndInvokeCallbacks() {
        var savedA = false
        var loadedA = false
        var selectedCap: Float? = null
        var swapped = false
        var inverted = false
        var selectedDecade: Int? = null
        var playedMemory = false
        var lockedMood: String? = null
        var peekedAction = ""

        val decades = groupAlbumsByDecade(
            listOf(
                AlbumSummary("a1", "Alpha", "Artist", null, 3, 1000L, 2024),
                AlbumSummary("a2", "Beta", "Artist", null, 2, 1000L, 2015)
            )
        )
        val memory = ThrowbackMemory("On This Day", "1 year ago • 1 track", listOf(sampleTrack("m1", "Oldie")), true)
        val diff = BackupDiffSummary(
            isFirstBackup = false,
            lastBackupTimestampMs = 1L,
            ageDays = 16,
            totalDelta = 3,
            isReminderRecommended = true,
            changedLines = listOf(BackupDiffLine("Favorites", 3, 7))
        )

        composeTestRule.setContent {
            SonicBloomTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    EqualizerCompareAndTiltBar(
                        isEqEnabled = true,
                        compareBypassActive = false,
                        loudnessMatchedEqAb = true,
                        abLoudnessMatchDb = -1.2f,
                        onLoudnessMatchedEqAbChange = {},
                        tiltEqDb = 1.0f,
                        onTiltEqDbChange = {},
                        eqSnapshotSlotA = EqSnapshotSlot("A", "Rock"),
                        onSaveEqSnapshotSlot = { savedA = it },
                        onLoadEqSnapshotSlot = { loadedA = it }
                    )
                    StudioUtilitySafetySection(
                        volumeCapDb = -6f,
                        volumeGuardActive = true,
                        stereoSwapChannels = false,
                        phaseInvertEnabled = false,
                        onVolumeCapDbChange = { selectedCap = it },
                        onStereoSwapChannelsChange = { swapped = it },
                        onPhaseInvertEnabledChange = { inverted = it }
                    )
                    BrowseDecadeTimeline(
                        decades = decades,
                        selectedDecadeStart = null,
                        selectedYear = null,
                        onSelectDecade = { selectedDecade = it },
                        onSelectYear = {}
                    )
                    OnThisDayCard(
                        memory = memory,
                        onPlayMix = { playedMemory = true },
                        onDismiss = {}
                    )
                    RadioSteeringSection(
                        infiniteRadioEnabled = true,
                        radioMoodLock = null,
                        radioSkippedArtists = emptySet(),
                        currentArtistName = "Nova",
                        onSetRadioMoodLock = { lockedMood = it },
                        onToggleRadioSkippedArtist = {},
                        onClearRadioSkippedArtists = {}
                    )
                    BackupReminderDiffStrip(diff = diff)
                    QuickTrackPeekContent(
                        track = sampleTrack("p1", "Peek Track"),
                        isDark = false,
                        onGoToAlbum = { peekedAction = "album" },
                        onGoToArtist = { peekedAction = "artist" },
                        onOpenFolder = { peekedAction = "folder" },
                        onPlayNext = { peekedAction = "play_next" },
                        onOpenSignalChain = { peekedAction = "signal_chain" },
                        modifier = Modifier.height(560.dp)
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("eq_snapshot_slot_a_save").performClick()
        assertTrue(savedA)
        composeTestRule.onNodeWithTag("eq_snapshot_slot_a").performClick()
        assertTrue(loadedA)
        composeTestRule.onNodeWithTag("eq_volume_guard_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_volume_cap_-9").performClick()
        assertEquals(-9f, selectedCap!!, 0.001f)
        composeTestRule.onNodeWithTag("eq_swap_channels_switch").performClick()
        assertTrue(swapped)
        composeTestRule.onNodeWithTag("eq_phase_invert_switch").performClick()
        assertTrue(inverted)
        composeTestRule.onNodeWithTag("browse_decade_2020").performClick()
        assertEquals(2020, selectedDecade)
        composeTestRule.onNodeWithTag("home_on_this_day_play_button").performClick()
        assertTrue(playedMemory)
        composeTestRule.onNodeWithTag("queue_radio_mood_focus").performClick()
        assertEquals("Focus", lockedMood)
        composeTestRule.onNodeWithTag("settings_backup_reminder_badge").performClick()
        composeTestRule.onNodeWithTag("settings_backup_diff_summary").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_peek_go_album")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("album", peekedAction)
    }
}
