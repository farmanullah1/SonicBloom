package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.net.toUri
import com.example.MainActivity
import com.example.R
import com.example.SonicBloomApplication
import com.example.playback.SonicBloomPlaybackService
import com.example.ui.util.formatDurationMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

enum class WidgetLayoutTier {
    COMPACT,
    STANDARD,
    EXPANDED
}

internal data class WidgetRenderSignature(
    val tier: WidgetLayoutTier,
    val title: String,
    val artist: String,
    val artUri: String?
)

class SonicBloomWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(4_500L) {
                    updateAppWidgetIdsFromPrefs(context, appWidgetManager, appWidgetIds)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        widgetRenderCache.remove(appWidgetId)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(4_500L) {
                    updateAppWidgetIdsFromPrefs(context, appWidgetManager, intArrayOf(appWidgetId), newOptions)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { widgetRenderCache.remove(it) }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        widgetRenderCache.clear()
    }

    private suspend fun updateAppWidgetIdsFromPrefs(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        overrideOptions: Bundle? = null
    ) {
        val app = context.applicationContext as? SonicBloomApplication
        val snapshot = app?.container?.preferencesRepository?.getSavedPlaybackSession()
        val liveState = app?.container?.playbackController?.uiState?.value
        val currentTrack = liveState?.currentTrack
        val title = currentTrack?.title?.takeIf { it.isNotBlank() }
            ?: snapshot?.lastTrackTitle?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.widget_empty_title)
        val artist = currentTrack?.artist?.takeIf { it.isNotBlank() }
            ?: snapshot?.lastTrackArtist?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.widget_empty_subtitle)
        val artUri = currentTrack?.albumArtUri ?: snapshot?.lastTrackArtUri
        val isPlaying = liveState?.isPlaying ?: snapshot?.lastIsPlaying ?: false
        val isFavorite = currentTrack?.isFavorite ?: false
        val positionMs = liveState?.positionMs ?: snapshot?.positionMs ?: 0L
        val durationMs = liveState?.durationMs?.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L

        appWidgetIds.forEach { appWidgetId ->
            val opts = overrideOptions ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            val tier = resolveWidgetTier(opts)
            val views = buildRemoteViews(
                context = context,
                title = title,
                artist = artist,
                artUri = artUri,
                isPlaying = isPlaying,
                isFavorite = isFavorite,
                positionMs = positionMs,
                durationMs = durationMs,
                layoutTier = tier
            )
            widgetRenderCache[appWidgetId] = WidgetRenderSignature(tier, title, artist, artUri)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        private val widgetRenderCache = ConcurrentHashMap<Int, WidgetRenderSignature>()

        internal fun clearRenderCacheForTest() {
            widgetRenderCache.clear()
        }

        internal fun cachedRenderSignatureForTest(appWidgetId: Int): WidgetRenderSignature? {
            return widgetRenderCache[appWidgetId]
        }

        internal fun targetArtworkSizePx(tier: WidgetLayoutTier): Int {
            return when (tier) {
                WidgetLayoutTier.COMPACT -> 96
                WidgetLayoutTier.STANDARD -> 128
                WidgetLayoutTier.EXPANDED -> 192
            }
        }

        internal fun resolveWidgetTier(options: Bundle?): WidgetLayoutTier {
            if (options == null) return WidgetLayoutTier.STANDARD
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 68)
            return resolveWidgetTier(minWidthDp, minHeightDp)
        }

        internal fun resolveWidgetTier(minWidthDp: Int, minHeightDp: Int): WidgetLayoutTier {
            return when {
                minWidthDp in 1 until 230 -> WidgetLayoutTier.COMPACT
                minHeightDp >= 115 -> WidgetLayoutTier.EXPANDED
                else -> WidgetLayoutTier.STANDARD
            }
        }

        private val widgetUpdateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        @Volatile
        private var pendingUpdateJob: Job? = null

        fun updateWidgets(
            context: Context,
            title: String?,
            artist: String?,
            artUri: String?,
            isPlaying: Boolean,
            isFavorite: Boolean = false,
            positionMs: Long = 0L,
            durationMs: Long = 0L
        ) {
            val appContext = context.applicationContext ?: context
            pendingUpdateJob?.cancel()
            pendingUpdateJob = widgetUpdateScope.launch {
                applyWidgetUpdates(
                    context = appContext,
                    title = title,
                    artist = artist,
                    artUri = artUri,
                    isPlaying = isPlaying,
                    isFavorite = isFavorite,
                    positionMs = positionMs,
                    durationMs = durationMs
                )
            }
        }

        internal fun applyWidgetUpdates(
            context: Context,
            title: String?,
            artist: String?,
            artUri: String?,
            isPlaying: Boolean,
            isFavorite: Boolean = false,
            positionMs: Long = 0L,
            durationMs: Long = 0L,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            widgetIdsOverride: IntArray? = null
        ) {
            runCatching {
                val component = ComponentName(context, SonicBloomWidgetProvider::class.java)
                val ids = widgetIdsOverride ?: manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return

                val resolvedTitle = title?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.widget_empty_title)
                val resolvedArtist = artist?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.widget_empty_subtitle)

                ids.forEach { appWidgetId ->
                    val tier = resolveWidgetTier(manager.getAppWidgetOptions(appWidgetId))
                    val signature = WidgetRenderSignature(
                        tier = tier,
                        title = resolvedTitle,
                        artist = resolvedArtist,
                        artUri = artUri
                    )
                    if (widgetRenderCache[appWidgetId] == signature) {
                        val partialViews = buildPartialRemoteViews(
                            context = context,
                            isPlaying = isPlaying,
                            isFavorite = isFavorite,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            layoutTier = tier
                        )
                        manager.partiallyUpdateAppWidget(appWidgetId, partialViews)
                    } else {
                        val fullViews = buildRemoteViews(
                            context = context,
                            title = resolvedTitle,
                            artist = resolvedArtist,
                            artUri = artUri,
                            isPlaying = isPlaying,
                            isFavorite = isFavorite,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            layoutTier = tier
                        )
                        widgetRenderCache[appWidgetId] = signature
                        manager.updateAppWidget(appWidgetId, fullViews)
                    }
                }
            }
        }

        internal fun buildPartialRemoteViews(
            context: Context,
            isPlaying: Boolean,
            isFavorite: Boolean = false,
            positionMs: Long = 0L,
            durationMs: Long = 0L,
            layoutTier: WidgetLayoutTier = WidgetLayoutTier.STANDARD
        ): RemoteViews {
            val layoutId = layoutForTier(layoutTier)
            val views = RemoteViews(context.packageName, layoutId)
            applyDynamicPlaybackFields(
                views = views,
                isPlaying = isPlaying,
                isFavorite = isFavorite,
                positionMs = positionMs,
                durationMs = durationMs,
                layoutTier = layoutTier
            )
            return views
        }

        internal fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            artUri: String?,
            isPlaying: Boolean,
            isFavorite: Boolean = false,
            positionMs: Long = 0L,
            durationMs: Long = 0L,
            layoutTier: WidgetLayoutTier = WidgetLayoutTier.STANDARD
        ): RemoteViews {
            val layoutId = layoutForTier(layoutTier)
            val views = RemoteViews(context.packageName, layoutId)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            if (layoutTier != WidgetLayoutTier.COMPACT) {
                views.setOnClickPendingIntent(
                    R.id.widget_btn_favorite,
                    serviceActionPendingIntent(context, SonicBloomPlaybackService.ACTION_WIDGET_TOGGLE_FAVORITE, 104)
                )
            }
            applyDynamicPlaybackFields(
                views = views,
                isPlaying = isPlaying,
                isFavorite = isFavorite,
                positionMs = positionMs,
                durationMs = durationMs,
                layoutTier = layoutTier
            )

            val bitmap = decodeWidgetArtwork(context, artUri, targetArtworkSizePx(layoutTier))
            if (bitmap != null) {
                views.setImageViewBitmap(R.id.widget_artwork, bitmap)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.drawable.img_widget_vinyl_art)
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val launchPending = PendingIntent.getActivity(
                context,
                100,
                launchIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_root, launchPending)

            views.setOnClickPendingIntent(
                R.id.widget_btn_prev,
                serviceActionPendingIntent(context, SonicBloomPlaybackService.ACTION_WIDGET_PREVIOUS, 101)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_play_pause,
                serviceActionPendingIntent(context, SonicBloomPlaybackService.ACTION_WIDGET_PLAY_PAUSE, 102)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_next,
                serviceActionPendingIntent(context, SonicBloomPlaybackService.ACTION_WIDGET_NEXT, 103)
            )
            if (layoutTier == WidgetLayoutTier.EXPANDED) {
                views.setOnClickPendingIntent(
                    R.id.widget_btn_play_favorites,
                    shortcutActivityPendingIntent(context, MainActivity.SHORTCUT_PLAY_FAVORITES, 105)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_drive_mode,
                    shortcutActivityPendingIntent(context, MainActivity.SHORTCUT_DRIVE_MODE, 106)
                )
            }

            return views
        }

        private fun shortcutActivityPendingIntent(
            context: Context,
            shortcutAction: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra(MainActivity.EXTRA_SHORTCUT_ACTION, shortcutAction)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        private fun layoutForTier(layoutTier: WidgetLayoutTier): Int {
            return when (layoutTier) {
                WidgetLayoutTier.COMPACT -> R.layout.widget_sonicbloom_compact
                WidgetLayoutTier.STANDARD -> R.layout.widget_sonicbloom
                WidgetLayoutTier.EXPANDED -> R.layout.widget_sonicbloom_expanded
            }
        }

        private fun applyDynamicPlaybackFields(
            views: RemoteViews,
            isPlaying: Boolean,
            isFavorite: Boolean,
            positionMs: Long,
            durationMs: Long,
            layoutTier: WidgetLayoutTier
        ) {
            if (layoutTier != WidgetLayoutTier.COMPACT) {
                views.setImageViewResource(
                    R.id.widget_btn_favorite,
                    if (isFavorite) R.drawable.ic_notif_fav_filled else R.drawable.ic_notif_fav_outline
                )
            }
            views.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )
            if (durationMs > 0L) {
                val clampedPos = positionMs.coerceIn(0L, durationMs)
                val progress = ((clampedPos.toDouble() / durationMs.toDouble()) * 1000.0)
                    .toInt()
                    .coerceIn(0, 1000)
                views.setViewVisibility(R.id.widget_progress, View.VISIBLE)
                views.setProgressBar(R.id.widget_progress, 1000, progress, false)
                if (layoutTier == WidgetLayoutTier.EXPANDED) {
                    views.setViewVisibility(R.id.widget_time_elapsed, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_time_total, View.VISIBLE)
                    views.setTextViewText(R.id.widget_time_elapsed, formatDurationMs(clampedPos))
                    views.setTextViewText(R.id.widget_time_total, formatDurationMs(durationMs))
                }
            } else {
                views.setViewVisibility(R.id.widget_progress, View.GONE)
                if (layoutTier == WidgetLayoutTier.EXPANDED) {
                    views.setViewVisibility(R.id.widget_time_elapsed, View.GONE)
                    views.setViewVisibility(R.id.widget_time_total, View.GONE)
                }
            }
        }

        private fun serviceActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, SonicBloomPlaybackService::class.java).apply {
                this.action = action
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            } else {
                PendingIntent.getService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            }
        }

        internal fun decodeWidgetArtwork(
            context: Context,
            artUriString: String?,
            targetMaxDimPx: Int = 128
        ): Bitmap? {
            if (artUriString.isNullOrBlank()) return null
            val limit = targetMaxDimPx.coerceAtLeast(32)
            return runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openBitmapBounds(context, artUriString, bounds)
                val maxDim = max(bounds.outWidth, bounds.outHeight)
                if (maxDim <= 0) return@runCatching null
                var sample = 1
                while (maxDim / sample > limit) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                decodeBitmapWithOptions(context, artUriString, opts)
            }.getOrNull()
        }

        private fun openBitmapBounds(context: Context, artUriString: String, opts: BitmapFactory.Options) {
            val trimmed = artUriString.trim()
            if (trimmed.isEmpty()) return
            if (trimmed.startsWith("/")) {
                BitmapFactory.decodeFile(trimmed, opts)
            } else {
                val uri = runCatching { trimmed.toUri() }.getOrNull() ?: return
                val scheme = uri.scheme?.lowercase()
                if (scheme == "file" && !uri.path.isNullOrBlank()) {
                    BitmapFactory.decodeFile(uri.path, opts)
                } else if (scheme == "content" || scheme == "android.resource") {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                }
            }
        }

        private fun decodeBitmapWithOptions(
            context: Context,
            artUriString: String,
            opts: BitmapFactory.Options
        ): Bitmap? {
            val trimmed = artUriString.trim()
            if (trimmed.isEmpty()) return null
            return if (trimmed.startsWith("/")) {
                BitmapFactory.decodeFile(trimmed, opts)
            } else {
                val uri = runCatching { trimmed.toUri() }.getOrNull() ?: return null
                val scheme = uri.scheme?.lowercase()
                val filePath = uri.path
                if (scheme == "file" && !filePath.isNullOrBlank()) {
                    BitmapFactory.decodeFile(File(filePath).absolutePath, opts)
                } else if (scheme == "content" || scheme == "android.resource") {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                } else {
                    null
                }
            }
        }
    }
}
