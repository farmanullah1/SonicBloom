package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

enum class CrossfadeCommand {
    STOP_OR_PAUSE,
    SEEK_NEXT,
    SEEK_OR_EDIT,
    PLAY
}

/**
 * [ForwardingPlayer] owned by [androidx.media3.session.MediaSession] that ensures any transport,
 * seek, queue-edit, speed, volume, notification, widget, or Bluetooth AVRCP command arriving on
 * the main application looper resolves any active dual-player crossfade before executing.
 *
 * Returning `true` from [resolveCrossfade] means a `SEEK_NEXT` command already committed and
 * promoted the incoming crossfade deck, so forwarding to the retired outgoing deck is skipped.
 */
@OptIn(UnstableApi::class)
class CrossfadeSafeForwardingPlayer(
    wrappedPlayer: Player,
    private val onPauseWithFade: (() -> Boolean)? = null,
    private val resolveCrossfade: (CrossfadeCommand) -> Boolean
) : ForwardingPlayer(wrappedPlayer) {

    override fun play() {
        resolveCrossfade(CrossfadeCommand.PLAY)
        super.play()
    }

    override fun pause() {
        resolveCrossfade(CrossfadeCommand.STOP_OR_PAUSE)
        if (onPauseWithFade?.invoke() == true) return
        super.pause()
    }

    override fun stop() {
        resolveCrossfade(CrossfadeCommand.STOP_OR_PAUSE)
        super.stop()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (!playWhenReady) {
            resolveCrossfade(CrossfadeCommand.STOP_OR_PAUSE)
            if (onPauseWithFade?.invoke() == true) return
        } else {
            resolveCrossfade(CrossfadeCommand.PLAY)
        }
        super.setPlayWhenReady(playWhenReady)
    }

    override fun seekToDefaultPosition() {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.seekToDefaultPosition()
    }

    override fun seekToDefaultPosition(mediaItemIndex: Int) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.seekToDefaultPosition(mediaItemIndex)
    }

    override fun seekTo(positionMs: Long) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.seekTo(positionMs)
    }

    override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.seekTo(mediaItemIndex, positionMs)
    }

    override fun seekBack() {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.seekBack()
    }

    override fun seekForward() {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.seekForward()
    }

    override fun seekToPrevious() {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.seekToPrevious()
    }

    override fun seekToPreviousMediaItem() {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.seekToPreviousMediaItem()
    }

    @Suppress("DEPRECATION")
    @Deprecated("Deprecated in Java")
    override fun seekToPreviousWindow() {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.seekToPreviousWindow()
    }

    override fun seekToNext() {
        if (resolveCrossfade(CrossfadeCommand.SEEK_NEXT)) return
        super.seekToNext()
    }

    override fun seekToNextMediaItem() {
        if (resolveCrossfade(CrossfadeCommand.SEEK_NEXT)) return
        super.seekToNextMediaItem()
    }

    @Suppress("DEPRECATION")
    @Deprecated("Deprecated in Java")
    override fun seekToNextWindow() {
        if (resolveCrossfade(CrossfadeCommand.SEEK_NEXT)) return
        super.seekToNextWindow()
    }

    @Suppress("DEPRECATION")
    @Deprecated("Deprecated in Java")
    override fun next() {
        if (resolveCrossfade(CrossfadeCommand.SEEK_NEXT)) return
        super.next()
    }

    override fun setMediaItem(mediaItem: MediaItem) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setMediaItem(mediaItem)
    }

    override fun setMediaItem(mediaItem: MediaItem, startPositionMs: Long) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setMediaItem(mediaItem, startPositionMs)
    }

    override fun setMediaItem(mediaItem: MediaItem, resetPosition: Boolean) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setMediaItem(mediaItem, resetPosition)
    }

    override fun setMediaItems(mediaItems: MutableList<MediaItem>) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setMediaItems(mediaItems)
    }

    override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setMediaItems(mediaItems, resetPosition)
    }

    override fun setMediaItems(
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long
    ) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setMediaItems(mediaItems, startIndex, startPositionMs)
    }

    override fun addMediaItem(mediaItem: MediaItem) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.addMediaItem(mediaItem)
    }

    override fun addMediaItem(index: Int, mediaItem: MediaItem) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.addMediaItem(index, mediaItem)
    }

    override fun addMediaItems(mediaItems: MutableList<MediaItem>) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.addMediaItems(mediaItems)
    }

    override fun addMediaItems(index: Int, mediaItems: MutableList<MediaItem>) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.addMediaItems(index, mediaItems)
    }

    override fun moveMediaItem(currentIndex: Int, newIndex: Int) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.moveMediaItem(currentIndex, newIndex)
    }

    override fun moveMediaItems(fromIndex: Int, toIndex: Int, newIndex: Int) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.moveMediaItems(fromIndex, toIndex, newIndex)
    }

    override fun replaceMediaItem(index: Int, mediaItem: MediaItem) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.replaceMediaItem(index, mediaItem)
    }

    override fun replaceMediaItems(
        fromIndex: Int,
        toIndex: Int,
        mediaItems: MutableList<MediaItem>
    ) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.replaceMediaItems(fromIndex, toIndex, mediaItems)
    }

    override fun removeMediaItem(index: Int) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.removeMediaItem(index)
    }

    override fun removeMediaItems(fromIndex: Int, toIndex: Int) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.removeMediaItems(fromIndex, toIndex)
    }

    override fun clearMediaItems() {
        resolveCrossfade(CrossfadeCommand.STOP_OR_PAUSE)
        super.clearMediaItems()
    }

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setPlaybackParameters(playbackParameters)
    }

    override fun setPlaybackSpeed(speed: Float) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setPlaybackSpeed(speed)
    }

    override fun setVolume(volume: Float) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setVolume(volume)
    }

    override fun setRepeatMode(repeatMode: Int) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setRepeatMode(repeatMode)
    }

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        resolveCrossfade(CrossfadeCommand.SEEK_OR_EDIT)
        super.setShuffleModeEnabled(shuffleModeEnabled)
    }
}
