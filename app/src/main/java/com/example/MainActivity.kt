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
import androidx.compose.runtime.remember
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
            val playbackHeader by vm.playbackHeaderState.collectAsStateWithLifecycle()
            val nightTick by androidx.compose.runtime.produceState(
                initialValue = System.currentTimeMillis(),
                key1 = libraryState.nightSchedule
            ) {
                while (true) {
                    value = System.currentTimeMillis()
                    if (!libraryState.nightSchedule.enabled) break
                    val delayMs = com.example.ui.util.NightScheduleEvaluator
                        .millisUntilNextBoundary(libraryState.nightSchedule, value)
                    kotlinx.coroutines.delay(delayMs.coerceAtMost(60_000L * 15L))
                }
            }
            val nightActive = remember(libraryState.nightSchedule, nightTick) {
                com.example.ui.util.NightScheduleEvaluator.isActiveNow(libraryState.nightSchedule, nightTick)
            }
            val allPresets = remember(libraryState.customThemePresets) {
                com.example.data.model.ThemePresetBundle.builtInPresets + libraryState.customThemePresets
            }
            val activePlaylistContextId by vm.activePlaylistContextId.collectAsStateWithLifecycle()
            val activeCollectionPreset = remember(
                libraryState.collectionThemeOverridesEnabled,
                activePlaylistContextId,
                playbackHeader.currentTrack?.album,
                playbackHeader.currentTrack?.artist,
                libraryState.collectionThemeOverrides,
                allPresets
            ) {
                if (!libraryState.collectionThemeOverridesEnabled) return@remember null
                val playlistTarget = activePlaylistContextId?.let { pid ->
                    libraryState.collectionThemeOverrides[
                        com.example.data.model.collectionThemeKeyForPlaylist(pid)
                    ]
                }
                val albumTarget = playbackHeader.currentTrack?.let { track ->
                    val key = com.example.data.model.collectionThemeKeyForAlbum(track.album, track.artist)
                    libraryState.collectionThemeOverrides[key]
                }
                val targetName = playlistTarget ?: albumTarget ?: return@remember null
                allPresets.firstOrNull { it.name.equals(targetName, ignoreCase = true) }
            }
            val nightTargetPreset = remember(libraryState.nightSchedule, allPresets) {
                val cfg = libraryState.nightSchedule
                if (cfg.target == com.example.data.model.NightScheduleTarget.PRESET && cfg.presetName != null) {
                    allPresets.firstOrNull { it.name.equals(cfg.presetName, ignoreCase = true) }
                } else null
            }
            val resolvedAppearance = remember(
                libraryState,
                activeCollectionPreset,
                nightActive,
                nightTargetPreset
            ) {
                com.example.ui.util.resolveEffectiveThemeAppearance(
                    basePreset = libraryState.toThemePresetBundle("Current"),
                    collectionOverridePreset = activeCollectionPreset,
                    nightScheduleActive = nightActive,
                    nightTargetPreset = nightTargetPreset,
                    nightAmoledOnly = libraryState.nightSchedule.target == com.example.data.model.NightScheduleTarget.AMOLED_ONLY
                )
            }
            val isDarkTheme = resolveIsDarkTheme(resolvedAppearance.themeMode)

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
                useMaterialYou = resolvedAppearance.useMaterialYou,
                accentPreset = resolvedAppearance.studioAccentPreset,
                customPrimaryHex = resolvedAppearance.customPrimaryHex,
                customSecondaryHex = resolvedAppearance.customSecondaryHex,
                fullPaletteOverrides = libraryState.studioExt.fullPaletteOverrides,
                iconTintMode = libraryState.studioExt.iconTintMode,
                amoledBlack = resolvedAppearance.amoledBlackEnabled,
                highContrast = resolvedAppearance.highContrastEnabled,
                fontPreset = resolvedAppearance.appFontPreset,
                uiTextScale = resolvedAppearance.uiTextScale,
                cornerScale = libraryState.cornerScale,
                fontWeightBias = libraryState.fontWeightBias,
                letterSpacingSp = libraryState.letterSpacingSp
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
