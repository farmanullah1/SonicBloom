package com.example

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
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
                accentPreset = libraryState.studioAccentPreset
            ) {
                SonicBloomApp(
                    viewModel = vm,
                    incomingAudioUri = incomingAudioUri,
                    onConsumedIncomingUri = { incomingAudioUri = null },
                    incomingShortcutAction = incomingShortcutAction,
                    onConsumedShortcutAction = { incomingShortcutAction = null }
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
        const val EXTRA_SHORTCUT_ACTION = "com.example.EXTRA_SHORTCUT_ACTION"
        const val SHORTCUT_PLAY_FAVORITES = "shortcut_play_favorites"
        const val SHORTCUT_SHUFFLE_ALL = "shortcut_shuffle_all"
        const val SHORTCUT_DRIVE_MODE = "shortcut_drive_mode"
    }
}
