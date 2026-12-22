package com.example.playback

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.example.AppContainer
import com.example.data.model.RepeatModeOption
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal object PlaybackServiceLibraryCallbacks {
    private val TRUSTED_SYSTEM_CONTROLLER_PACKAGES = setOf(
        "com.android.systemui",
        "com.android.bluetooth",
        "com.google.android.projection.gearhead",
        "com.google.android.wearable.app",
        "com.google.android.apps.auto",
        "com.android.car.media"
    )

    @OptIn(UnstableApi::class)
    fun isTrustedMediaController(
        controllerInfo: MediaSession.ControllerInfo,
        selfPackage: String
    ): Boolean = isTrustedControllerCaller(
        isPlatformTrusted = controllerInfo.isTrusted,
        controllerPackage = controllerInfo.packageName,
        selfPackage = selfPackage
    )

    fun isTrustedControllerCaller(
        isPlatformTrusted: Boolean,
        controllerPackage: String?,
        selfPackage: String
    ): Boolean = isPlatformTrusted ||
        controllerPackage == selfPackage ||
        controllerPackage in TRUSTED_SYSTEM_CONTROLLER_PACKAGES

    fun createSessionCallback(
        serviceScope: CoroutineScope,
        containerProvider: () -> AppContainer?,
        snapshotProvider: () -> LibraryTreeSnapshot,
        favoriteTrackIdsProvider: () -> Set<String>,
        subscribedParentIds: MutableSet<String>,
        ensureBrowseLibraryLoaded: () -> Unit,
        updateCustomLayout: () -> Unit
    ): MediaLibrarySession.Callback = object : MediaLibrarySession.Callback {
        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(SonicBloomPlaybackService.CUSTOM_CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
                .add(SessionCommand(SonicBloomPlaybackService.CUSTOM_CMD_CYCLE_REPEAT, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .build()
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            ensureBrowseLibraryLoaded()
            return Futures.immediateFuture(LibraryResult.ofItem(SonicBloomMediaLibraryTree.rootItem(), params))
        }

        @OptIn(UnstableApi::class)
        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            ensureBrowseLibraryLoaded()
            val children = SonicBloomMediaLibraryTree.getChildren(snapshotProvider(), parentId, page, pageSize)
                ?: return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(children), params))
        }

        @OptIn(UnstableApi::class)
        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = SonicBloomMediaLibraryTree.getItem(snapshotProvider(), mediaId)
                ?: return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            return Futures.immediateFuture(LibraryResult.ofItem(item, null))
        }

        override fun onSubscribe(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            subscribedParentIds.add(parentId)
            val count = SonicBloomMediaLibraryTree.getChildCount(snapshotProvider(), parentId)
            session.notifyChildrenChanged(browser, parentId, count, params)
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onUnsubscribe(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String
        ): ListenableFuture<LibraryResult<Void>> {
            subscribedParentIds.remove(parentId)
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            val count = SonicBloomMediaLibraryTree.searchAll(snapshotProvider(), query).size
            session.notifySearchResultChanged(browser, query, count, params)
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val (results, _) = SonicBloomMediaLibraryTree.search(snapshotProvider(), query, page, pageSize)
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(results), params))
        }

        @OptIn(UnstableApi::class)
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val resolution = SonicBloomMediaLibraryTree.resolvePlayableItems(
                snapshot = snapshotProvider(),
                requestedItems = mediaItems,
                requestedStartIndex = startIndex
            )
            val pos = if (startPositionMs == C.TIME_UNSET) 0L else startPositionMs.coerceAtLeast(0L)
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(resolution.mediaItems, resolution.startIndex, pos)
            )
        }

        @OptIn(UnstableApi::class)
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolution = SonicBloomMediaLibraryTree.resolvePlayableItems(
                snapshot = snapshotProvider(),
                requestedItems = mediaItems,
                requestedStartIndex = 0
            )
            return Futures.immediateFuture(resolution.mediaItems.toMutableList())
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            val appContainer = containerProvider()
            when (customCommand.customAction) {
                SonicBloomPlaybackService.CUSTOM_CMD_TOGGLE_FAVORITE -> {
                    val trackId = session.player.currentMediaItem?.mediaId
                    if (trackId != null && appContainer != null) {
                        val currentlyFav = favoriteTrackIdsProvider().contains(trackId)
                        serviceScope.launch {
                            appContainer.musicLibraryRepository.toggleFavorite(trackId, currentlyFav)
                        }
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                SonicBloomPlaybackService.CUSTOM_CMD_CYCLE_REPEAT -> {
                    val player = session.player
                    val nextRepeat = when (player.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    player.repeatMode = nextRepeat
                    val mapped = when (nextRepeat) {
                        Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
                        Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
                        else -> RepeatModeOption.OFF
                    }
                    if (appContainer != null) {
                        serviceScope.launch {
                            appContainer.preferencesRepository.setRepeatMode(mapped)
                        }
                    }
                    updateCustomLayout()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }
}
