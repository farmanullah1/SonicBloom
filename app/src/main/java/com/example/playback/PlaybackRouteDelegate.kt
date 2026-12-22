package com.example.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudioOutputRoute
import com.example.data.model.BluetoothDeviceEqBinding
import com.example.data.model.DeviceEqProfile
import com.example.data.model.DeviceRouteInfo
import com.example.data.repository.MusicLibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal class PlaybackRouteDelegate(
    private val context: Context,
    private val scope: CoroutineScope,
    private val libraryRepository: MusicLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val stereoBalanceAudioProcessor: StereoBalanceAudioProcessor,
    private val audioEffectManager: AudioEffectManager?,
    private val stateProvider: () -> PlaybackUiState,
    private val updateState: ((PlaybackUiState) -> PlaybackUiState) -> Unit,
    private val onAutoEqAutoSwitchedProvider: () -> ((deviceLabel: String, profileName: String) -> Unit)?
) {
    private var audioManager: AudioManager? = null
    private var audioDeviceCallbackRegistered = false

    private val routeCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshActiveAudioRoute(allowAutoSwitch = true)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshActiveAudioRoute(allowAutoSwitch = true)
        }
    }

    fun registerAudioRouteObserver() {
        if (audioDeviceCallbackRegistered) return
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            audioManager = am
            am.registerAudioDeviceCallback(routeCallback, Handler(Looper.getMainLooper()))
            audioDeviceCallbackRegistered = true
        }
    }

    fun unregister() {
        if (audioDeviceCallbackRegistered) {
            runCatching { audioManager?.unregisterAudioDeviceCallback(routeCallback) }
            audioDeviceCallbackRegistered = false
        }
    }

    fun refreshActiveAudioRoute(allowAutoSwitch: Boolean) {
        val devices = runCatching { audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull()
        val info = resolveOutputRoute(devices)
        val prevInfo = stateProvider().activeRouteInfo
        updateState { it.copy(activeRouteInfo = info) }
        audioEffectManager?.setActiveOutputRoute(info.route, info.deviceLabel)

        val routeChanged = prevInfo.route != info.route ||
            !prevInfo.deviceLabel.equals(info.deviceLabel, ignoreCase = true)
        if (allowAutoSwitch && routeChanged) {
            scope.launch {
                val prefs = preferencesRepository.preferences.first()
                if (!prefs.autoSwitchDeviceEq) return@launch
                val btBinding = if (info.route == AudioOutputRoute.BLUETOOTH) {
                    libraryRepository.getBluetoothEqBinding(info.deviceLabel)
                } else {
                    null
                }
                val routeProfile = libraryRepository.getDeviceEqProfile(info.route)
                when {
                    btBinding != null -> applyBluetoothEqBinding(btBinding)
                    routeProfile != null -> applyDeviceEqProfile(routeProfile)
                }
                val targetAutoEq = resolveAutoEqProfileForOutput(
                    bluetoothBinding = btBinding,
                    routeProfile = routeProfile,
                    globalFallbackName = prefs.selectedAutoEqProfileName
                )
                val previousAutoEq = audioEffectManager?.state?.value?.activeAutoEqProfileName
                if (targetAutoEq != previousAutoEq) {
                    audioEffectManager?.applyAutoEqProfileByName(targetAutoEq)
                    if (prefs.btAutoSwitchToastEnabled && !targetAutoEq.isNullOrBlank()) {
                        onAutoEqAutoSwitchedProvider()?.invoke(info.deviceLabel, targetAutoEq)
                    }
                }
            }
        }
    }

    fun applyBluetoothEqBinding(binding: BluetoothDeviceEqBinding) {
        stereoBalanceAudioProcessor.setDspBandLevelsMb(binding.dspBandLevelsMb)
        stereoBalanceAudioProcessor.setStereoWidth(binding.stereoWidth)
        stereoBalanceAudioProcessor.setPreampDb(binding.preampDb)
        stereoBalanceAudioProcessor.setMonoDownmix(binding.monoDownmix)
        audioEffectManager?.applyBluetoothBinding(binding)
        updateState {
            it.copy(
                preampGainDb = binding.preampDb,
                monoDownmixEnabled = binding.monoDownmix
            )
        }
        scope.launch {
            preferencesRepository.setDspBandLevelsMb(binding.dspBandLevelsMb)
            preferencesRepository.setStereoWidth(binding.stereoWidth)
            preferencesRepository.setPreampGainDb(binding.preampDb)
            preferencesRepository.setMonoDownmixEnabled(binding.monoDownmix)
            val eqState = audioEffectManager?.state?.value
            if (eqState != null) {
                preferencesRepository.setEqSettings(
                    enabled = eqState.isEnabled,
                    presetName = eqState.activePreset,
                    bassBoostStrength = binding.bassBoostStrength,
                    virtualizerStrength = binding.virtualizerStrength
                )
            }
        }
    }

    fun applyDeviceEqProfile(profile: DeviceEqProfile) {
        stereoBalanceAudioProcessor.setDspBandLevelsMb(profile.dspBandLevelsMb)
        stereoBalanceAudioProcessor.setStereoWidth(profile.stereoWidth)
        stereoBalanceAudioProcessor.setPreampDb(profile.preampDb)
        stereoBalanceAudioProcessor.setMonoDownmix(profile.monoDownmix)
        audioEffectManager?.applyDeviceProfile(profile)
        updateState {
            it.copy(
                preampGainDb = profile.preampDb,
                monoDownmixEnabled = profile.monoDownmix
            )
        }
        scope.launch {
            preferencesRepository.setDspBandLevelsMb(profile.dspBandLevelsMb)
            preferencesRepository.setStereoWidth(profile.stereoWidth)
            preferencesRepository.setPreampGainDb(profile.preampDb)
            preferencesRepository.setMonoDownmixEnabled(profile.monoDownmix)
            val eqState = audioEffectManager?.state?.value
            if (eqState != null) {
                preferencesRepository.setEqSettings(
                    enabled = eqState.isEnabled,
                    presetName = eqState.activePreset,
                    bassBoostStrength = profile.bassBoostStrength,
                    virtualizerStrength = profile.virtualizerStrength
                )
            }
        }
    }

    companion object {
        fun resolveAutoEqProfileForOutput(
            bluetoothBinding: BluetoothDeviceEqBinding?,
            routeProfile: DeviceEqProfile?,
            globalFallbackName: String?
        ): String? {
            val btName = bluetoothBinding?.autoEqProfileName?.trim()?.takeIf { it.isNotEmpty() }
            if (btName != null) return btName
            val routeName = routeProfile?.autoEqProfileName?.trim()?.takeIf { it.isNotEmpty() }
            if (routeName != null) return routeName
            return globalFallbackName?.trim()?.takeIf { it.isNotEmpty() }
        }

        fun resolveOutputRoute(devices: Array<out AudioDeviceInfo>?): DeviceRouteInfo {
            if (devices.isNullOrEmpty()) return DeviceRouteInfo()
            val sinks = devices.filter { it.isSink }

            val btDevice = sinks.firstOrNull { device ->
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
            }
            if (btDevice != null) {
                val label = btDevice.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: AudioOutputRoute.BLUETOOTH.displayName
                return DeviceRouteInfo(AudioOutputRoute.BLUETOOTH, label)
            }

            val wiredDevice = sinks.firstOrNull { device ->
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        device.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
                    device.type == AudioDeviceInfo.TYPE_USB_DEVICE
            }
            if (wiredDevice != null) {
                val label = wiredDevice.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: AudioOutputRoute.WIRED.displayName
                return DeviceRouteInfo(AudioOutputRoute.WIRED, label)
            }

            return DeviceRouteInfo(AudioOutputRoute.SPEAKER, AudioOutputRoute.SPEAKER.displayName)
        }
    }
}
