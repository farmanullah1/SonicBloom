package com.example.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.SessionCommand
import com.example.AppContainer
import com.example.R
import com.example.data.model.ErrorSeverity
import com.example.diagnostics.AppErrorLogger
import com.example.widget.SonicBloomWidgetProvider
import kotlinx.coroutines.flow.first

internal class PlaybackServiceWidgetController(
    private val service: MediaLibraryService,
    private val containerProvider: () -> AppContainer?,
    private val mediaSessionProvider: () -> MediaLibrarySession?,
    private val activePlayerProvider: () -> ExoPlayer?,
    private val isCrossfadingProvider: () -> Boolean,
    private val favoriteTrackIdsProvider: () -> Set<String>,
    private val setFavoriteTrackIds: (Set<String>) -> Unit
) {
    var widgetForegroundActive: Boolean = false
        private set

    fun cancelWidgetNotificationIfPlaying() {
        widgetForegroundActive = false
        (service.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
            ?.cancel(WIDGET_FG_NOTIFICATION_ID)
    }

    @OptIn(UnstableApi::class)
    fun updateCustomLayout() {
        val session = mediaSessionProvider() ?: return
        val currentId = activePlayerProvider()?.currentMediaItem?.mediaId
        val isFav = currentId != null && favoriteTrackIdsProvider().contains(currentId)
        val favButton = CommandButton.Builder(
            if (isFav) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED
        )
            .setCustomIconResId(if (isFav) R.drawable.ic_notif_fav_filled else R.drawable.ic_notif_fav_outline)
            .setDisplayName(if (isFav) "Remove Favorite" else "Add Favorite")
            .setSessionCommand(SessionCommand(SonicBloomPlaybackService.CUSTOM_CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
            .build()

        val repeatMode = activePlayerProvider()?.repeatMode ?: Player.REPEAT_MODE_OFF
        val (repIconConst, repIconRes, repName) = when (repeatMode) {
            Player.REPEAT_MODE_ALL -> Triple(CommandButton.ICON_REPEAT_ALL, R.drawable.ic_notif_repeat_all, "Repeat All")
            Player.REPEAT_MODE_ONE -> Triple(CommandButton.ICON_REPEAT_ONE, R.drawable.ic_notif_repeat_one, "Repeat One")
            else -> Triple(CommandButton.ICON_REPEAT_OFF, R.drawable.ic_notif_repeat_off, "Repeat Off")
        }
        val repeatButton = CommandButton.Builder(repIconConst)
            .setCustomIconResId(repIconRes)
            .setDisplayName(repName)
            .setSessionCommand(SessionCommand(SonicBloomPlaybackService.CUSTOM_CMD_CYCLE_REPEAT, Bundle.EMPTY))
            .build()

        session.setCustomLayout(listOf(favButton, repeatButton))
    }

    fun ensureWidgetNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val nm = service.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null && nm.getNotificationChannel(WIDGET_FG_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    WIDGET_FG_CHANNEL_ID,
                    service.getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_LOW
                )
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun ensureWidgetForegroundStarted() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            ensureWidgetNotificationChannel()
            val notification = NotificationCompat.Builder(service, WIDGET_FG_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_widget_play)
                .setContentTitle(service.getString(R.string.app_name))
                .setContentText("Preparing audio playback…")
                .setOngoing(true)
                .setSilent(true)
                .build()
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(service, WIDGET_FG_NOTIFICATION_ID, notification, fgType)
            widgetForegroundActive = true
        }.onFailure { err ->
            AppErrorLogger.logNonFatal(
                component = "PlaybackService",
                message = "Failed to promote widget foreground service.",
                throwable = err,
                severity = ErrorSeverity.ERROR
            )
        }
    }

    fun stopWidgetForegroundIfActive() {
        if (widgetForegroundActive) {
            widgetForegroundActive = false
            runCatching {
                ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE)
            }
        }
    }

    suspend fun handleWidgetCommand(action: String, startId: Int) {
        val rawPlayer = activePlayerProvider()
        val sessionPlayer = mediaSessionProvider()?.player ?: rawPlayer
        if (rawPlayer == null || sessionPlayer == null) {
            stopWidgetForegroundIfActive()
            service.stopSelf(startId)
            return
        }
        if (rawPlayer.mediaItemCount == 0) {
            restoreSavedQueueIntoPlayer(rawPlayer)
        }
        if (rawPlayer.mediaItemCount == 0) {
            pushWidgetUpdate()
            stopWidgetForegroundIfActive()
            service.stopSelf(startId)
            return
        }
        when (action) {
            SonicBloomPlaybackService.ACTION_WIDGET_PLAY_PAUSE -> {
                if (sessionPlayer.isPlaying) {
                    sessionPlayer.pause()
                } else {
                    if (sessionPlayer.playbackState == Player.STATE_IDLE) sessionPlayer.prepare()
                    sessionPlayer.play()
                }
            }
            SonicBloomPlaybackService.ACTION_WIDGET_NEXT -> {
                if (sessionPlayer.hasNextMediaItem() || isCrossfadingProvider()) {
                    sessionPlayer.seekToNextMediaItem()
                } else {
                    sessionPlayer.seekTo(0, 0L)
                }
                val currentSessionPlayer = mediaSessionProvider()?.player ?: activePlayerProvider()
                if (currentSessionPlayer != null) {
                    if (currentSessionPlayer.playbackState == Player.STATE_IDLE) currentSessionPlayer.prepare()
                    if (!currentSessionPlayer.isPlaying) currentSessionPlayer.play()
                }
            }
            SonicBloomPlaybackService.ACTION_WIDGET_PREVIOUS -> {
                if (sessionPlayer.currentPosition > 4000L) {
                    sessionPlayer.seekTo(0L)
                } else if (sessionPlayer.hasPreviousMediaItem()) {
                    sessionPlayer.seekToPreviousMediaItem()
                } else {
                    sessionPlayer.seekTo(0L)
                }
                val currentSessionPlayer = mediaSessionProvider()?.player ?: activePlayerProvider()
                if (currentSessionPlayer != null) {
                    if (currentSessionPlayer.playbackState == Player.STATE_IDLE) currentSessionPlayer.prepare()
                    currentSessionPlayer.play()
                }
            }
            SonicBloomPlaybackService.ACTION_WIDGET_TOGGLE_FAVORITE -> {
                val trackId = activePlayerProvider()?.currentMediaItem?.mediaId
                val container = containerProvider()
                if (trackId != null && container != null) {
                    val currentFavs = favoriteTrackIdsProvider()
                    val currentlyFav = currentFavs.contains(trackId)
                    setFavoriteTrackIds(if (currentlyFav) currentFavs - trackId else currentFavs + trackId)
                    container.musicLibraryRepository.toggleFavorite(trackId, currentlyFav)
                    updateCustomLayout()
                }
            }
        }
        pushWidgetUpdate()
        if (activePlayerProvider()?.playWhenReady != true) {
            stopWidgetForegroundIfActive()
        }
    }

    suspend fun restoreSavedQueueIntoPlayer(player: ExoPlayer) {
        val container = containerProvider() ?: return
        val snapshot = container.preferencesRepository.getSavedPlaybackSession()
        val (roomQueueIds, _) = container.musicLibraryRepository.getSessionQueueSnapshot()
        val effectiveQueueIds = if (roomQueueIds.isNotEmpty()) roomQueueIds else snapshot.queueTrackIds
        if (effectiveQueueIds.isEmpty()) return

        var tracks = container.musicLibraryRepository.allTracks.first()
        if (tracks.isEmpty()) {
            container.musicLibraryRepository.scanDeviceMediaStore()
            tracks = container.musicLibraryRepository.allTracks.first()
        }
        val byId = tracks.associateBy { it.id }
        val restoredQueue = effectiveQueueIds.mapNotNull { byId[it] }
        if (restoredQueue.isEmpty()) return

        val mediaItems = restoredQueue.mapNotNull { track ->
            val contentUri = runCatching {
                track.contentUri.takeIf { it.isNotBlank() }?.let(Uri::parse)
            }.getOrNull() ?: return@mapNotNull null
            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .apply {
                    val artUri = runCatching {
                        track.albumArtUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
                    }.getOrNull()
                    if (artUri != null) setArtworkUri(artUri)
                }
                .build()
            MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(contentUri)
                .setMediaMetadata(metadata)
                .build()
        }
        if (mediaItems.isEmpty()) return
        val safeIndex = snapshot.currentIndex.coerceIn(0, mediaItems.lastIndex)
        player.setMediaItems(mediaItems, safeIndex, snapshot.positionMs.coerceAtLeast(0L))
        player.prepare()
    }

    fun pushWidgetUpdate() {
        val player = activePlayerProvider() ?: return
        val item = player.currentMediaItem
        val metadata = item?.mediaMetadata
        val isFav = item?.mediaId?.let { favoriteTrackIdsProvider().contains(it) } == true
        SonicBloomWidgetProvider.updateWidgets(
            context = service,
            title = metadata?.title?.toString(),
            artist = metadata?.artist?.toString(),
            artUri = metadata?.artworkUri?.toString(),
            isPlaying = player.isPlaying,
            isFavorite = isFav,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.coerceAtLeast(0L)
        )
    }

    companion object {
        private const val WIDGET_FG_CHANNEL_ID = "sonicbloom_playback_fg"
        private const val WIDGET_FG_NOTIFICATION_ID = 1002
    }
}
