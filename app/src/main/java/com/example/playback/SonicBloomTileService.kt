package com.example.playback

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.example.SonicBloomApplication

class SonicBloomTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val controller = (application as? SonicBloomApplication)?.container?.playbackController
        if (controller != null) {
            val state = controller.uiState.value
            if (state.currentTrack == null) {
                val intent = Intent(this, SonicBloomPlaybackService::class.java).apply {
                    action = SonicBloomPlaybackService.ACTION_WIDGET_PLAY_PAUSE
                }
                val startedFgs = runCatching {
                    ContextCompat.startForegroundService(this, intent)
                }.isSuccess
                if (!startedFgs) {
                    controller.togglePlayPause()
                }
            } else {
                controller.togglePlayPause()
            }
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val state = (application as? SonicBloomApplication)?.container?.playbackController?.uiState?.value
        val isPlaying = state?.isPlaying == true
        val trackTitle = state?.currentTrack?.title

        tile.state = when {
            isPlaying -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.label = "SonicBloom"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = trackTitle ?: if (isPlaying) "Playing" else "Tap to play"
        }
        tile.updateTile()
    }
}
