package com.example

import android.content.Context
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.local.SonicBloomDatabase
import com.example.data.model.AudioTrack
import com.example.data.repository.MusicLibraryRepository
import com.example.playback.AudioEffectManager
import com.example.playback.CrossfadeCommand
import com.example.playback.CrossfadeEngine
import com.example.playback.CrossfadeSafeForwardingPlayer
import com.example.playback.SessionCheckpointPayload
import com.example.playback.SessionCheckpointStore
import com.example.playback.StereoBalanceAudioProcessor
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackControllerCrossfadeTest {

    private class RecordingFakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        var seekNextCalls = 0
        var seekToCalls = 0
        var lastSeekPositionMs = -1L
        var pauseCalls = 0
        var stopCalls = 0
        var speedCalls = 0
        var playState = false

        override fun getState(): State {
            val playlist = listOf(
                MediaItemData.Builder("track_1")
                    .setMediaItem(MediaItem.Builder().setMediaId("track_1").setUri("content://mock/1").build())
                    .setDurationUs(180_000_000L)
                    .setIsSeekable(true)
                    .build(),
                MediaItemData.Builder("track_2")
                    .setMediaItem(MediaItem.Builder().setMediaId("track_2").setUri("content://mock/2").build())
                    .setDurationUs(180_000_000L)
                    .setIsSeekable(true)
                    .build()
            )
            return State.Builder()
                .setAvailableCommands(
                    Player.Commands.Builder()
                        .addAll(
                            Player.COMMAND_PLAY_PAUSE,
                            Player.COMMAND_PREPARE,
                            Player.COMMAND_STOP,
                            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                            Player.COMMAND_SEEK_TO_NEXT,
                            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                            Player.COMMAND_SEEK_TO_PREVIOUS,
                            Player.COMMAND_SET_SPEED_AND_PITCH,
                            Player.COMMAND_SET_VOLUME
                        )
                        .build()
                )
                .setPlaylist(playlist)
                .setCurrentMediaItemIndex(0)
                .setPlayWhenReady(playState, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackState(Player.STATE_READY)
                .build()
        }

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            playState = playWhenReady
            if (!playWhenReady) pauseCalls++
            return Futures.immediateVoidFuture()
        }

        override fun handleStop(): ListenableFuture<*> {
            stopCalls++
            playState = false
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: Int
        ): ListenableFuture<*> {
            if (seekCommand == Player.COMMAND_SEEK_TO_NEXT ||
                seekCommand == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
            ) {
                seekNextCalls++
            } else {
                seekToCalls++
                lastSeekPositionMs = positionMs
            }
            return Futures.immediateVoidFuture()
        }

        override fun handleSetPlaybackParameters(
            playbackParameters: PlaybackParameters
        ): ListenableFuture<*> {
            speedCalls++
            return Futures.immediateVoidFuture()
        }
    }

    @Test
    fun forwardingPlayer_seekNextDuringCrossfade_commitsIncomingAndSkipsDoubleAdvance() {
        val outgoing = RecordingFakePlayer().apply { playState = true }
        var isCrossfading = true
        var committedIncoming = false
        var cancelCount = 0

        val wrapper = CrossfadeSafeForwardingPlayer(outgoing) { command ->
            if (!isCrossfading) return@CrossfadeSafeForwardingPlayer false
            if (command == CrossfadeCommand.SEEK_NEXT) {
                isCrossfading = false
                committedIncoming = true
                true
            } else {
                isCrossfading = false
                cancelCount++
                false
            }
        }

        wrapper.seekToNextMediaItem()
        assertTrue("Crossfade commit should fulfill SEEK_NEXT", committedIncoming)
        assertFalse(isCrossfading)
        assertEquals(0, cancelCount)
        assertEquals(0, outgoing.seekNextCalls)

        // Subsequent seekToNext after crossfade resolved proceeds normally on active deck
        wrapper.seekToNextMediaItem()
        assertEquals(1, outgoing.seekNextCalls)
    }

    @Test
    fun forwardingPlayer_pauseSeekSpeedAndStopDuringCrossfade_cancelFadeBeforeMutatingPlayer() {
        val outgoing = RecordingFakePlayer().apply { playState = true }
        val resolvedCommands = mutableListOf<CrossfadeCommand>()
        var isCrossfading = true

        val wrapper = CrossfadeSafeForwardingPlayer(outgoing) { command ->
            if (isCrossfading) {
                resolvedCommands.add(command)
                isCrossfading = false
            }
            false
        }

        wrapper.seekTo(42_000L)
        assertEquals(listOf(CrossfadeCommand.SEEK_OR_EDIT), resolvedCommands)
        assertEquals(1, outgoing.seekToCalls)
        assertEquals(42_000L, outgoing.lastSeekPositionMs)

        isCrossfading = true
        wrapper.pause()
        assertEquals(CrossfadeCommand.STOP_OR_PAUSE, resolvedCommands.last())
        assertEquals(1, outgoing.pauseCalls)

        isCrossfading = true
        wrapper.setPlaybackParameters(PlaybackParameters(1.25f, 1.0f))
        assertEquals(CrossfadeCommand.SEEK_OR_EDIT, resolvedCommands.last())
        assertEquals(1, outgoing.speedCalls)

        isCrossfading = true
        wrapper.stop()
        assertEquals(CrossfadeCommand.STOP_OR_PAUSE, resolvedCommands.last())
        assertEquals(1, outgoing.stopCalls)
    }

    @Test
    fun crossfadeEngine_equalPowerCurvesPreserveTotalAcousticPower() {
        val steps = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        steps.forEach { t ->
            val outG = CrossfadeEngine.equalPowerOutgoingGain(t)
            val inG = CrossfadeEngine.equalPowerIncomingGain(t)
            val powerSum = outG * outG + inG * inG
            assertEquals(1.0f, powerSum, 0.002f)
        }
    }

    @Test
    fun audioEffectManager_suspendAndResumeCrossfadeHelpersDoNotCrashWithoutHardwareSession() {
        val processor = StereoBalanceAudioProcessor()
        val manager = AudioEffectManager(processor)
        manager.setDspBandLevels(listOf(300, 0, 0, 0, 0, 0, 0, 0, 0, 200), presetName = "Custom")
        manager.suspendHardwareEffectsForCrossfade()
        manager.resumeHardwareEffectsAfterCrossfade(audioSessionId = 0)
        assertEquals("Custom", manager.state.value.activePreset)
    }

    @Test
    fun sessionCheckpointStore_persistsDebouncedAndImmediateCheckpointsOffMainThread() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = SonicBloomDatabase.getInstance(context)
        val repo = MusicLibraryRepository(context, db.sonicBloomDao(), db)
        val prefs = PreferencesRepository(context)
        val store = SessionCheckpointStore(
            libraryRepository = repo,
            preferencesRepository = prefs,
            ioDispatcher = Dispatchers.IO,
            debounceMs = 60L
        )
        try {
            val debouncedPayload = SessionCheckpointPayload(
                queueTrackIds = listOf("q_debounced_1", "q_debounced_2"),
                historyTrackIds = listOf("h_1"),
                currentIndex = 1,
                positionMs = 12_500L,
                lastTrackTitle = "Orbit",
                lastTrackArtist = "Nyx",
                lastTrackArtUri = null,
                isPlaying = true
            )
            store.schedule(debouncedPayload)
            delay(250L)

            val (roomQueue, roomHistory) = repo.getSessionQueueSnapshot()
            assertEquals(listOf("q_debounced_1", "q_debounced_2"), roomQueue)
            assertEquals(listOf("h_1"), roomHistory)

            val flushedPayload = debouncedPayload.copy(
                queueTrackIds = listOf("q_flushed_only"),
                currentIndex = 0,
                positionMs = 99_000L,
                isPlaying = false
            )
            store.flushNow(flushedPayload)
            val (flushedQueue, _) = repo.getSessionQueueSnapshot()
            val savedPrefs = prefs.getSavedPlaybackSession()
            assertEquals(listOf("q_flushed_only"), flushedQueue)
            assertEquals(99_000L, savedPrefs.positionMs)
        } finally {
            store.close()
        }
    }
}
