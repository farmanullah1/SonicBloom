package com.example.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Observes external audio device connections (Bluetooth A2DP/SCO/BLE, wired headsets, USB DACs)
 * and notifies [onExternalDeviceConnected] after startup debounce.
 */
class RouteObserver(
    private val context: Context,
    private val serviceCreatedElapsedMs: Long,
    private val isAutoPlayEnabled: () -> Boolean,
    private val onExternalDeviceConnected: () -> Unit
) {
    private var audioManager: AudioManager? = null
    private var registered = false

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            if (!isAutoPlayEnabled() || addedDevices.isNullOrEmpty()) return
            if (SystemClock.elapsedRealtime() - serviceCreatedElapsedMs < 800L) return
            val hasExternalAudioSink = addedDevices.any { device ->
                device.isSink && isExternalPlaybackDeviceType(device.type)
            }
            if (hasExternalAudioSink) {
                onExternalDeviceConnected()
            }
        }
    }

    fun register() {
        if (registered) return
        audioManager = (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.also { manager ->
            manager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
            registered = true
        }
    }

    fun unregister() {
        if (registered) {
            runCatching { audioManager?.unregisterAudioDeviceCallback(callback) }
            registered = false
        }
        audioManager = null
    }

    private fun isExternalPlaybackDeviceType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                type == AudioDeviceInfo.TYPE_USB_HEADSET)
        ) {
            return true
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        } else {
            false
        }
    }
}
