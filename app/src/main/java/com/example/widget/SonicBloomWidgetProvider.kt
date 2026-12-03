package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.SonicBloomApplication
import com.example.playback.SonicBloomPlaybackService
import com.example.ui.util.formatDurationMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.max

enum class WidgetLayoutTier {
    COMPACT,
    STANDARD,
    EXPANDED
}

class SonicBloomWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateAppWidgetIdsFromPrefs(context, appWidgetManager, appWidgetIds)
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
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateAppWidgetIdsFromPrefs(context, appWidgetManager, intArrayOf(appWidgetId), newOptions)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun updateAppWidgetIdsFromPrefs(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        overrideOptions: Bundle? = null
    ) {
        val app = context.applicationContext as? SonicBloomApplication
        val snapshot = app?.container?.preferencesRepository?.getSavedPlaybackSession()
        val title = snapshot?.lastTrackTitle?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.widget_empty_title)
        val artist = snapshot?.lastTrackArtist?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.widget_empty_subtitle)
        val artUri = snapshot?.lastTrackArtUri
        val isPlaying = snapshot?.lastIsPlaying ?: false
        val positionMs = snapshot?.positionMs ?: 0L

        appWidgetIds.forEach { appWidgetId ->
            val opts = overrideOptions ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            val tier = resolveWidgetTier(opts)
            val views = buildRemoteViews(
                context = context,
                title = title,
                artist = artist,
                artUri = artUri,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = 0L,
                layoutTier = tier
            )
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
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
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, SonicBloomWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return

                val resolvedTitle = title?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.widget_empty_title)
                val resolvedArtist = artist?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.widget_empty_subtitle)

                ids.forEach { appWidgetId ->
                    val tier = resolveWidgetTier(manager.getAppWidgetOptions(appWidgetId))
                    val views = buildRemoteViews(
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
                    manager.updateAppWidget(appWidgetId, views)
                }
            }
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
            val layoutId = when (layoutTier) {
                WidgetLayoutTier.COMPACT -> R.layout.widget_sonicbloom_compact
                WidgetLayoutTier.STANDARD -> R.layout.widget_sonicbloom
                WidgetLayoutTier.EXPANDED -> R.layout.widget_sonicbloom_expanded
            }
            val views = RemoteViews(context.packageName, layoutId)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            if (layoutTier != WidgetLayoutTier.COMPACT) {
                views.setImageViewResource(
                    R.id.widget_btn_favorite,
                    if (isFavorite) R.drawable.ic_notif_fav_filled else R.drawable.ic_notif_fav_outline
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_favorite,
                    serviceActionPendingIntent(context, SonicBloomPlaybackService.ACTION_WIDGET_TOGGLE_FAVORITE, 104)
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

            val bitmap = decodeWidgetArtwork(context, artUri)
            if (bitmap != null) {
                views.setImageViewBitmap(R.id.widget_artwork, bitmap)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.drawable.img_vinyl_bloom_art)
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

            return views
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

        private fun decodeWidgetArtwork(context: Context, artUriString: String?): Bitmap? {
            if (artUriString.isNullOrBlank()) return null
            return runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openBitmapBounds(context, artUriString, bounds)
                val maxDim = max(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxDim / sample > 128) {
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
            if (artUriString.startsWith("/")) {
                BitmapFactory.decodeFile(artUriString, opts)
            } else {
                val uri = Uri.parse(artUriString)
                if (uri.scheme == "file" && uri.path != null) {
                    BitmapFactory.decodeFile(uri.path, opts)
                } else {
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
            return if (artUriString.startsWith("/")) {
                BitmapFactory.decodeFile(artUriString, opts)
            } else {
                val uri = Uri.parse(artUriString)
                val filePath = uri.path
                if (uri.scheme == "file" && filePath != null) {
                    BitmapFactory.decodeFile(File(filePath).absolutePath, opts)
                } else {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                }
            }
        }
    }
}
