package com.example

import android.app.SearchManager
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.ui.SonicBloomApp
import com.example.ui.theme.SonicBloomTheme
import com.example.ui.theme.resolveIsDarkTheme
import com.example.ui.viewmodel.SonicBloomViewModel

class MainActivity : ComponentActivity() {

    private var incomingAudioUri by mutableStateOf<Uri?>(null)
    private var incomingShortcutAction by mutableStateOf<String?>(null)
    private var incomingVoiceSearchQuery by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        handleIncomingIntent(intent)
        publishDynamicShortcuts()

        val container = (application as SonicBloomApplication).container
        setContent {
            val vm: SonicBloomViewModel = viewModel(
                factory = SonicBloomViewModel.provideFactory(container)
            )
            val libraryState by vm.libraryState.collectAsStateWithLifecycle()
            val isDarkTheme = resolveIsDarkTheme(libraryState.themeMode)

            LaunchedEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            SonicBloomTheme(
                darkTheme = isDarkTheme,
                useMaterialYou = libraryState.useMaterialYou,
                accentPreset = libraryState.studioAccentPreset,
                amoledBlack = libraryState.amoledBlackEnabled,
                highContrast = libraryState.highContrastEnabled,
                fontPreset = libraryState.appFontPreset,
                uiTextScale = libraryState.uiTextScale
            ) {
                SonicBloomApp(
                    viewModel = vm,
                    incomingAudioUri = incomingAudioUri,
                    onConsumedIncomingUri = { incomingAudioUri = null },
                    incomingShortcutAction = incomingShortcutAction,
                    onConsumedShortcutAction = { incomingShortcutAction = null },
                    incomingVoiceSearchQuery = incomingVoiceSearchQuery,
                    onConsumedVoiceSearchQuery = { incomingVoiceSearchQuery = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            incomingAudioUri = intent.data
        }
        val shortcutAction = intent?.getStringExtra(EXTRA_SHORTCUT_ACTION)
        if (!shortcutAction.isNullOrBlank()) {
            incomingShortcutAction = shortcutAction
            reportDynamicShortcutUsage(shortcutAction)
        }
        if (intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            val query = extractVoiceSearchQuery(intent)
            incomingVoiceSearchQuery = query
        }
    }

    internal fun extractVoiceSearchQuery(intent: Intent): String {
        val rawQuery = intent.getStringExtra(SearchManager.QUERY)?.trim().orEmpty()
        if (rawQuery.isNotEmpty()) return rawQuery
        val title = intent.getStringExtra(MediaStore.EXTRA_MEDIA_TITLE)?.trim().orEmpty()
        if (title.isNotEmpty()) return title
        val album = intent.getStringExtra(MediaStore.EXTRA_MEDIA_ALBUM)?.trim().orEmpty()
        if (album.isNotEmpty()) return album
        val artist = intent.getStringExtra(MediaStore.EXTRA_MEDIA_ARTIST)?.trim().orEmpty()
        if (artist.isNotEmpty()) return artist
        val genre = intent.getStringExtra(MediaStore.EXTRA_MEDIA_GENRE)?.trim().orEmpty()
        if (genre.isNotEmpty()) return genre
        return ""
    }

    internal fun reportDynamicShortcutUsage(shortcutId: String) {
        if (shortcutId == SHORTCUT_PLAY_FAVORITES ||
            shortcutId == SHORTCUT_SHUFFLE_ALL ||
            shortcutId == SHORTCUT_DRIVE_MODE
        ) {
            runCatching {
                ShortcutManagerCompat.reportShortcutUsed(this, shortcutId)
            }
        }
    }

    private fun publishDynamicShortcuts() {
        runCatching {
            val favoritesIntent = Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra(EXTRA_SHORTCUT_ACTION, SHORTCUT_PLAY_FAVORITES)
            }
            val shuffleIntent = Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra(EXTRA_SHORTCUT_ACTION, SHORTCUT_SHUFFLE_ALL)
            }
            val driveIntent = Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra(EXTRA_SHORTCUT_ACTION, SHORTCUT_DRIVE_MODE)
            }

            val shortcuts = listOf(
                ShortcutInfoCompat.Builder(this, SHORTCUT_PLAY_FAVORITES)
                    .setShortLabel(getString(R.string.shortcut_favorites_short))
                    .setLongLabel(getString(R.string.shortcut_favorites_long))
                    .setIcon(IconCompat.createWithResource(this, R.drawable.ic_notif_fav_filled))
                    .setIntent(favoritesIntent)
                    .build(),
                ShortcutInfoCompat.Builder(this, SHORTCUT_SHUFFLE_ALL)
                    .setShortLabel(getString(R.string.shortcut_shuffle_short))
                    .setLongLabel(getString(R.string.shortcut_shuffle_long))
                    .setIcon(IconCompat.createWithResource(this, R.drawable.ic_widget_play))
                    .setIntent(shuffleIntent)
                    .build(),
                ShortcutInfoCompat.Builder(this, SHORTCUT_DRIVE_MODE)
                    .setShortLabel(getString(R.string.drive_mode_label))
                    .setLongLabel(getString(R.string.drive_mode_label))
                    .setIcon(IconCompat.createWithResource(this, R.drawable.ic_widget_next))
                    .setIntent(driveIntent)
                    .build()
            )
            ShortcutManagerCompat.setDynamicShortcuts(this, shortcuts)
        }
    }

    companion object {
        const val EXTRA_SHORTCUT_ACTION = "com.sonicbloom.player.EXTRA_SHORTCUT_ACTION"
        const val SHORTCUT_PLAY_FAVORITES = "shortcut_play_favorites"
        const val SHORTCUT_SHUFFLE_ALL = "shortcut_shuffle_all"
        const val SHORTCUT_DRIVE_MODE = "shortcut_drive_mode"
    }
}
