package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

val STUDIO_10_BAND_FREQS_HZ = listOf(
    31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000
)

fun default10BandEq(): List<EqualizerBandUi> = STUDIO_10_BAND_FREQS_HZ.mapIndexed { idx, freq ->
    EqualizerBandUi(index = idx, centerFreqHz = freq, levelMb = 0)
}

enum class AudioOutputRoute(val displayName: String) {
    SPEAKER("Phone Speaker"),
    WIRED("Wired / USB"),
    BLUETOOTH("Bluetooth")
}

@Immutable
data class DeviceRouteInfo(
    val route: AudioOutputRoute = AudioOutputRoute.SPEAKER,
    val deviceLabel: String = "Phone Speaker"
)

@Immutable
data class DeviceEqProfile(
    val route: AudioOutputRoute,
    val dspBandLevelsMb: List<Int> = List(10) { 0 },
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val monoDownmix: Boolean = false,
    val autoEqProfileName: String? = null
)

@Immutable
data class BluetoothDeviceEqBinding(
    val deviceKey: String,
    val displayName: String,
    val autoEqProfileName: String? = null,
    val dspBandLevelsMb: List<Int> = List(10) { 0 },
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val monoDownmix: Boolean = false,
    val updatedAt: Long = 0L
) {
    companion object {
        fun normalizeDeviceKey(rawLabel: String?): String =
            rawLabel.orEmpty().trim().lowercase().replace(Regex("\\s+"), " ")
    }
}

@Immutable
data class CustomEqPreset(
    val name: String,
    val bandLevelsMb: List<Int>,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int
)

@Immutable
data class EqualizerBandUi(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int
)

@Keep
@Serializable
enum class AutoEqFilterType {
    PEAKING,
    LOW_SHELF,
    HIGH_SHELF
}

@Immutable
@Serializable
data class AutoEqFilterSpec(
    val enabled: Boolean = true,
    val type: AutoEqFilterType = AutoEqFilterType.PEAKING,
    val freqHz: Float,
    val gainDb: Float,
    val q: Float = 1.41f
)

@Immutable
data class AutoEqProfile(
    val name: String,
    val sourceFormat: String = "ParametricEQ",
    val preampDb: Float = 0f,
    val filters: List<AutoEqFilterSpec> = emptyList()
)

@Immutable
data class AutoEqProfileSummary(
    val name: String,
    val preampDb: Float,
    val filterCount: Int
)

@Immutable
data class EqualizerState(
    val isAvailable: Boolean = false,
    val isEnabled: Boolean = false,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqualizerBandUi> = emptyList(),
    val dspBands: List<EqualizerBandUi> = default10BandEq(),
    val stereoWidth: Float = 1.0f,
    val activeOutputRoute: AudioOutputRoute = AudioOutputRoute.SPEAKER,
    val autoSwitchByOutput: Boolean = true,
    val activePreset: String = "Flat",
    val bassBoostStrength: Int = 0,
    val virtualizerAvailable: Boolean = false,
    val virtualizerStrength: Int = 0,
    val normalizationAvailable: Boolean = true,
    val customPresets: List<String> = emptyList(),
    val autoEqProfiles: List<AutoEqProfileSummary> = emptyList(),
    val activeAutoEqProfileName: String? = null,
    val autoEqPreampDb: Float = 0f,
    val activeOutputDeviceLabel: String = AudioOutputRoute.SPEAKER.displayName,
    val routeAutoEqBindings: Map<AudioOutputRoute, String> = emptyMap(),
    val bluetoothEqBindings: List<BluetoothDeviceEqBinding> = emptyList(),
    val statusMessage: String? = null
)

@Immutable
data class SleepTimerState(
    val remainingMs: Long = 0L,
    val stopAfterCurrentTrack: Boolean = false,
    val fadeOutEnabled: Boolean = true,
    val autoBookmarkOnSleep: Boolean = false
) {
    val isActive: Boolean
        get() = remainingMs > 0L || stopAfterCurrentTrack
}

@Immutable
data class CrossfadePreviewState(
    val isActive: Boolean = false,
    val incomingTrackId: String? = null,
    val incomingTitle: String = "",
    val incomingAmplitudes: List<Float> = emptyList(),
    val progress: Float = 0f,
    val remainingMs: Long = 0L
)

@Immutable
data class ReplayGainScanState(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val currentTrackTitle: String = "",
    val embedTags: Boolean = false,
    val lastSummary: String? = null
)

@Immutable
data class PlaylistUndoSnapshot(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val orderedTrackIds: List<String>
)

@Immutable
data class CustomEqPresetUndoSnapshot(
    val name: String,
    val bandLevelsCsv: String,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int,
    val createdAt: Long
)
