package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class AppFontPreset(val displayName: String, val subtitle: String) {
    STUDIO_SYNE("Studio Syne", "Geometric display & clean sans"),
    MODERN_CLEAN("Modern Clean", "Crisp Inter across every surface"),
    EDITORIAL_SERIF("Editorial Serif", "Lora headlines with Inter body"),
    MONO_TECH("Mono Tech", "Precision JetBrains Mono headings")
}

@Keep
@Serializable
enum class LyricsAlignment(val displayName: String) {
    LEFT("Left"),
    CENTER("Center")
}

@Keep
@Serializable
enum class SeekBarStyle(val displayName: String) {
    WAVEFORM_BARS("Waveform"),
    SMOOTH_PROGRESS("Smooth"),
    MINIMAL_LINE("Minimal"),
    MIRROR_WAVE("Mirror")
}

@Keep
@Serializable
enum class VisualizerStyle(val displayName: String) {
    OFF("Off"),
    BARS("Subtle Bars"),
    AMBIENT_PULSE("Ambient Pulse")
}

@Keep
@Serializable
enum class MiniPlayerStyle(val displayName: String) {
    STANDARD("Standard"),
    COMPACT("Compact"),
    GLASS_PILL("Glass Pill")
}

@Keep
@Serializable
enum class HomeCardDensity(val displayName: String) {
    COMFORTABLE("Comfortable"),
    BALANCED("Balanced"),
    COMPACT("Compact")
}

@Keep
@Serializable
enum class BottomNavLabelMode(val displayName: String) {
    ALWAYS("Always"),
    SELECTED_ONLY("Selected"),
    HIDDEN("Hidden")
}

@Keep
@Serializable
enum class BottomNavTabKey(val displayName: String, val pinned: Boolean = false) {
    HOME("Home", pinned = true),
    TRACKS("Tracks"),
    BROWSE("Browse"),
    PLAYLISTS("Playlists")
}

@Immutable
@Serializable
data class BottomNavTabConfig(
    val key: String,
    val visible: Boolean = true
)

@Keep
@Serializable
enum class MiniPlayerSwipeAction(val displayName: String) {
    SKIP_TRACK("Skip Track"),
    SEEK_INTERVAL("Seek Interval"),
    DISABLED("Off")
}

val ALLOWED_SEEK_INTERVALS: List<Int> = listOf(5, 10, 15, 30)

fun sanitizeSeekIntervalSeconds(raw: Int): Int {
    if (raw in ALLOWED_SEEK_INTERVALS) return raw
    return ALLOWED_SEEK_INTERVALS.minByOrNull { kotlin.math.abs(it - raw) } ?: 10
}

fun defaultBottomNavTabs(): List<BottomNavTabConfig> = BottomNavTabKey.entries.map {
    BottomNavTabConfig(key = it.name, visible = true)
}

/**
 * Guarantees every known tab appears exactly once, Home remains visible,
 * and at least two tabs remain visible so the user is never stranded.
 */
fun normalizeBottomNavTabs(raw: List<BottomNavTabConfig>): List<BottomNavTabConfig> {
    val validNames = BottomNavTabKey.entries.map { it.name }.toSet()
    val seen = mutableSetOf<String>()
    val merged = mutableListOf<BottomNavTabConfig>()

    for (entry in raw) {
        if (entry.key in validNames && seen.add(entry.key)) {
            val isHome = entry.key == BottomNavTabKey.HOME.name
            merged.add(entry.copy(visible = if (isHome) true else entry.visible))
        }
    }
    for (tab in BottomNavTabKey.entries) {
        if (seen.add(tab.name)) {
            merged.add(BottomNavTabConfig(key = tab.name, visible = true))
        }
    }

    var visibleCount = merged.count { it.visible }
    if (visibleCount < 2) {
        for (i in merged.indices) {
            if (!merged[i].visible) {
                merged[i] = merged[i].copy(visible = true)
                visibleCount++
                if (visibleCount >= 2) break
            }
        }
    }
    return merged
}

@Immutable
data class LyricsStylingConfig(
    val fontScale: Float = 1.0f,
    val alignment: LyricsAlignment = LyricsAlignment.CENTER,
    val lineSpacingScale: Float = 1.0f,
    val fadeInactiveLines: Boolean = true
)

@Keep
@Serializable
enum class NightScheduleTarget(val displayName: String) {
    AMOLED_ONLY("AMOLED Black"),
    PRESET("Preset")
}

@Immutable
@Serializable
data class NightScheduleConfig(
    val enabled: Boolean = false,
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 6,
    val endMinute: Int = 30,
    val target: NightScheduleTarget = NightScheduleTarget.AMOLED_ONLY,
    val presetName: String? = null
) {
    fun sanitized(): NightScheduleConfig = copy(
        startHour = startHour.coerceIn(0, 23),
        startMinute = startMinute.coerceIn(0, 59),
        endHour = endHour.coerceIn(0, 23),
        endMinute = endMinute.coerceIn(0, 59),
        presetName = presetName?.trim()?.take(36)?.takeIf { it.isNotEmpty() }
    )
}

fun collectionThemeKeyForPlaylist(playlistId: Long): String = "playlist:$playlistId"

fun collectionThemeKeyForAlbum(album: String, artist: String): String =
    "album:${album.trim().lowercase()}||${artist.trim().lowercase()}"

private val STUDIO_HEX_REGEX = Regex("^#?([0-9A-Fa-f]{6})$")

fun sanitizeHexColorOrNull(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val match = STUDIO_HEX_REGEX.matchEntire(raw.trim()) ?: return null
    return "#${match.groupValues[1].uppercase(java.util.Locale.US)}"
}

@Immutable
@Serializable
data class ThemePresetBundle(
    val version: Int = CURRENT_VERSION,
    val name: String,
    val isBuiltIn: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useMaterialYou: Boolean = false,
    val studioAccentPreset: StudioAccentPreset = StudioAccentPreset.AMBER,
    val customPrimaryHex: String? = null,
    val customSecondaryHex: String? = null,
    val amoledBlackEnabled: Boolean = false,
    val highContrastEnabled: Boolean = false,
    val reduceMotionEnabled: Boolean = false,
    val ambientGlowIntensity: Float = 1.0f,
    val appFontPreset: AppFontPreset = AppFontPreset.STUDIO_SYNE,
    val uiTextScale: Float = 1.0f,
    val lyricsFontScale: Float = 1.0f,
    val lyricsAlignment: LyricsAlignment = LyricsAlignment.CENTER,
    val lyricsLineSpacingScale: Float = 1.0f,
    val lyricsFadeInactiveLines: Boolean = true,
    val seekBarStyle: SeekBarStyle = SeekBarStyle.WAVEFORM_BARS,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.OFF,
    val miniPlayerStyle: MiniPlayerStyle = MiniPlayerStyle.GLASS_PILL,
    val miniPlayerShowProgress: Boolean = true,
    val miniPlayerShowFavorite: Boolean = true,
    val homeCardDensity: HomeCardDensity = HomeCardDensity.BALANCED,
    val bottomNavLabelMode: BottomNavLabelMode = BottomNavLabelMode.ALWAYS,
    val bottomNavTabsConfig: List<BottomNavTabConfig> = defaultBottomNavTabs(),
    val seekBackSeconds: Int = 10,
    val seekForwardSeconds: Int = 10,
    val miniPlayerSwipeAction: MiniPlayerSwipeAction = MiniPlayerSwipeAction.SKIP_TRACK,
    val nowPlayingArtworkSwipeEnabled: Boolean = true,
    val nowPlayingDoubleTapSeekEnabled: Boolean = true
) {
    fun sanitized(): ThemePresetBundle {
        val cleanName = name.trim().take(36).ifEmpty { "Custom Studio" }
        return copy(
            version = CURRENT_VERSION,
            name = cleanName,
            customPrimaryHex = sanitizeHexColorOrNull(customPrimaryHex),
            customSecondaryHex = sanitizeHexColorOrNull(customSecondaryHex),
            ambientGlowIntensity = ambientGlowIntensity.takeIf { it.isFinite() }?.coerceIn(0f, 1.5f) ?: 1.0f,
            uiTextScale = uiTextScale.takeIf { it.isFinite() }?.coerceIn(0.9f, 1.2f) ?: 1.0f,
            lyricsFontScale = lyricsFontScale.takeIf { it.isFinite() }?.coerceIn(0.85f, 1.6f) ?: 1.0f,
            lyricsLineSpacingScale = lyricsLineSpacingScale.takeIf { it.isFinite() }?.coerceIn(1.0f, 1.5f) ?: 1.0f,
            bottomNavTabsConfig = normalizeBottomNavTabs(bottomNavTabsConfig),
            seekBackSeconds = sanitizeSeekIntervalSeconds(seekBackSeconds),
            seekForwardSeconds = sanitizeSeekIntervalSeconds(seekForwardSeconds)
        )
    }

    companion object {
        const val CURRENT_VERSION = 2

        val builtInPresets: List<ThemePresetBundle> = listOf(
            ThemePresetBundle(
                name = "Studio Minimal",
                isBuiltIn = true,
                themeMode = ThemeMode.DARK,
                useMaterialYou = false,
                studioAccentPreset = StudioAccentPreset.AMBER,
                amoledBlackEnabled = false,
                highContrastEnabled = false,
                ambientGlowIntensity = 0.65f,
                appFontPreset = AppFontPreset.MODERN_CLEAN,
                uiTextScale = 1.0f,
                lyricsFontScale = 1.05f,
                lyricsAlignment = LyricsAlignment.CENTER,
                lyricsLineSpacingScale = 1.15f,
                lyricsFadeInactiveLines = true,
                seekBarStyle = SeekBarStyle.WAVEFORM_BARS,
                visualizerStyle = VisualizerStyle.BARS,
                miniPlayerStyle = MiniPlayerStyle.GLASS_PILL,
                miniPlayerShowProgress = true,
                miniPlayerShowFavorite = true,
                homeCardDensity = HomeCardDensity.BALANCED
            ),
            ThemePresetBundle(
                name = "Midnight OLED",
                isBuiltIn = true,
                themeMode = ThemeMode.DARK,
                useMaterialYou = false,
                studioAccentPreset = StudioAccentPreset.TEAL,
                amoledBlackEnabled = true,
                highContrastEnabled = true,
                ambientGlowIntensity = 0.2f,
                appFontPreset = AppFontPreset.MONO_TECH,
                uiTextScale = 0.98f,
                lyricsFontScale = 1.1f,
                lyricsAlignment = LyricsAlignment.LEFT,
                lyricsLineSpacingScale = 1.2f,
                lyricsFadeInactiveLines = true,
                seekBarStyle = SeekBarStyle.MINIMAL_LINE,
                visualizerStyle = VisualizerStyle.OFF,
                miniPlayerStyle = MiniPlayerStyle.GLASS_PILL,
                miniPlayerShowProgress = true,
                miniPlayerShowFavorite = false,
                homeCardDensity = HomeCardDensity.BALANCED,
                bottomNavLabelMode = BottomNavLabelMode.SELECTED_ONLY
            ),
            ThemePresetBundle(
                name = "Paper Editorial",
                isBuiltIn = true,
                themeMode = ThemeMode.LIGHT,
                useMaterialYou = false,
                studioAccentPreset = StudioAccentPreset.AMBER,
                amoledBlackEnabled = false,
                highContrastEnabled = false,
                ambientGlowIntensity = 0.45f,
                appFontPreset = AppFontPreset.EDITORIAL_SERIF,
                uiTextScale = 1.02f,
                lyricsFontScale = 1.2f,
                lyricsAlignment = LyricsAlignment.LEFT,
                lyricsLineSpacingScale = 1.3f,
                lyricsFadeInactiveLines = true,
                seekBarStyle = SeekBarStyle.SMOOTH_PROGRESS,
                visualizerStyle = VisualizerStyle.AMBIENT_PULSE,
                miniPlayerStyle = MiniPlayerStyle.STANDARD,
                miniPlayerShowProgress = true,
                miniPlayerShowFavorite = true,
                homeCardDensity = HomeCardDensity.COMFORTABLE,
                bottomNavLabelMode = BottomNavLabelMode.ALWAYS
            ),
            ThemePresetBundle(
                name = "Compact Pro",
                isBuiltIn = true,
                themeMode = ThemeMode.DARK,
                useMaterialYou = false,
                studioAccentPreset = StudioAccentPreset.COBALT,
                amoledBlackEnabled = true,
                highContrastEnabled = false,
                ambientGlowIntensity = 0.35f,
                appFontPreset = AppFontPreset.MODERN_CLEAN,
                uiTextScale = 0.94f,
                lyricsFontScale = 0.95f,
                lyricsAlignment = LyricsAlignment.CENTER,
                lyricsLineSpacingScale = 1.0f,
                lyricsFadeInactiveLines = false,
                seekBarStyle = SeekBarStyle.MIRROR_WAVE,
                visualizerStyle = VisualizerStyle.BARS,
                miniPlayerStyle = MiniPlayerStyle.COMPACT,
                miniPlayerShowProgress = true,
                miniPlayerShowFavorite = false,
                homeCardDensity = HomeCardDensity.COMPACT,
                bottomNavLabelMode = BottomNavLabelMode.HIDDEN,
                seekBackSeconds = 5,
                seekForwardSeconds = 15
            )
        )
    }
}
