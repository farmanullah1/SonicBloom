package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

// ─── Settings Hub Organization ────────────────────────────────────────────────

@Keep
enum class SettingsCategory(val displayName: String) {
    ALL("All"),
    THEMES("Themes"),
    COLORS("Colors"),
    TABS("Tabs"),
    SCREENS("Screens"),
    PLAYER("Player"),
    AUDIO("Audio"),
    LIBRARY("Library"),
    BACKUP("Backup")
}

@Keep
enum class SettingsStudioPage {
    NONE,
    PALETTE,
    TABS_AND_BAR,
    SCREEN_LAYOUTS
}

// ─── Deep Theme, Palette & Surface Enums ──────────────────────────────────────

@Keep
@Serializable
enum class DynamicHarmonyMode(val displayName: String) {
    OFF("Off"),
    NATURAL("Natural"),
    SATURATED("Saturated"),
    PASTEL("Pastel"),
    MONOCHROME("Mono"),
    ANALOGOUS("Analogous"),
    COMPLEMENTARY("Complement"),
    TRIADIC("Triadic");

    companion object {
        fun fromStored(raw: String?): DynamicHarmonyMode =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: NATURAL
    }
}

@Keep
@Serializable
enum class IconTintMode(val displayName: String) {
    ADAPTIVE("Adaptive"),
    ACCENT("Accent"),
    MONOCHROME("Mono"),
    TONAL("Tonal");

    companion object {
        fun fromStored(raw: String?): IconTintMode =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: ADAPTIVE
    }
}

@Immutable
@Serializable
data class FullPaletteOverrides(
    val backgroundHex: String? = null,
    val surfaceHex: String? = null,
    val cardHex: String? = null,
    val primaryHex: String? = null,
    val secondaryHex: String? = null,
    val accentHex: String? = null,
    val textHex: String? = null,
    val indicatorHex: String? = null
) {
    fun hasAnyOverride(): Boolean = listOf(
        backgroundHex, surfaceHex, cardHex, primaryHex,
        secondaryHex, accentHex, textHex, indicatorHex
    ).any { !it.isNullOrBlank() }

    fun sanitized(): FullPaletteOverrides = FullPaletteOverrides(
        backgroundHex = sanitizeHexColorOrNull(backgroundHex),
        surfaceHex = sanitizeHexColorOrNull(surfaceHex),
        cardHex = sanitizeHexColorOrNull(cardHex),
        primaryHex = sanitizeHexColorOrNull(primaryHex),
        secondaryHex = sanitizeHexColorOrNull(secondaryHex),
        accentHex = sanitizeHexColorOrNull(accentHex),
        textHex = sanitizeHexColorOrNull(textHex),
        indicatorHex = sanitizeHexColorOrNull(indicatorHex)
    )
}

@Immutable
@Serializable
data class GradientStyleConfig(
    val enabled: Boolean = false,
    val stop1Hex: String = "#1B1608",
    val stop2Hex: String = "#0E0E12",
    val stop3Hex: String = "#2A1F0A",
    val useThreeStops: Boolean = false,
    val angleDegrees: Float = 135f,
    val softness: Float = 0.72f
) {
    fun sanitized(): GradientStyleConfig = copy(
        stop1Hex = sanitizeHexColorOrNull(stop1Hex) ?: "#1B1608",
        stop2Hex = sanitizeHexColorOrNull(stop2Hex) ?: "#0E0E12",
        stop3Hex = sanitizeHexColorOrNull(stop3Hex) ?: "#2A1F0A",
        angleDegrees = sanitizeGradientAngle(angleDegrees),
        softness = sanitizeUnitFloat(softness, 0.72f)
    )
}

// ─── Bottom Bar, Tabs & Mini-Player Enums ─────────────────────────────────────

@Keep
@Serializable
enum class BottomBarStyle(val displayName: String) {
    FLOATING_PILL("Floating Pill"),
    DOCKED_BAR("Docked"),
    MINIMAL_ICONS("Minimal"),
    COMPACT_STRIP("Compact");

    companion object {
        fun fromStored(raw: String?): BottomBarStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: FLOATING_PILL
    }
}

@Keep
@Serializable
enum class NavIconStyle(val displayName: String) {
    FILLED("Filled"),
    OUTLINED("Outlined"),
    ROUNDED("Rounded"),
    MINIMAL("Minimal");

    companion object {
        fun fromStored(raw: String?): NavIconStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: FILLED
    }
}

@Keep
@Serializable
enum class NavIndicatorStyle(val displayName: String) {
    CAPSULE("Capsule"),
    SOFT_GLOW("Glow"),
    UNDERLINE("Underline"),
    DOT("Dot"),
    NONE("None");

    companion object {
        fun fromStored(raw: String?): NavIndicatorStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: CAPSULE
    }
}

@Keep
@Serializable
enum class MiniPlayerDockPosition(val displayName: String) {
    ABOVE_TABS("Above Tabs"),
    FLOATING_EDGE("Floating Edge"),
    HIDDEN("Hidden");

    companion object {
        fun fromStored(raw: String?): MiniPlayerDockPosition =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: ABOVE_TABS
    }
}

@Keep
@Serializable
enum class MiniPlayerArtworkShape(val displayName: String) {
    CIRCLE("Circle"),
    SQUARE("Square"),
    SQUIRCLE("Squircle"),
    VINYL_DISC("Vinyl");

    companion object {
        fun fromStored(raw: String?): MiniPlayerArtworkShape =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: CIRCLE
    }
}

@Keep
@Serializable
enum class MiniPlayerButtonKey(val displayName: String) {
    PREV("Prev"),
    FAVORITE("Favorite"),
    PLAY_PAUSE("Play/Pause"),
    NEXT("Next"),
    QUEUE("Queue")
}

// ─── Per-Screen Layout Enums ──────────────────────────────────────────────────

@Keep
@Serializable
enum class HomeHeaderStyle(val displayName: String) {
    GREETING("Greeting"),
    COMPACT("Compact"),
    BANNER("Banner"),
    HIDDEN("Hidden");

    companion object {
        fun fromStored(raw: String?): HomeHeaderStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: GREETING
    }
}

@Keep
@Serializable
enum class LibraryViewMode(val displayName: String, val columns: Int) {
    LIST("List", 1),
    COMPACT("Compact", 1),
    GRID_2("Grid 2×", 2),
    GRID_3("Grid 3×", 3);

    companion object {
        fun fromStored(raw: String?): LibraryViewMode =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: LIST
    }
}

@Keep
@Serializable
enum class FastScrollerStyle(val displayName: String) {
    BUBBLE("Bubble"),
    BAR("Bar"),
    OFF("Off");

    companion object {
        fun fromStored(raw: String?): FastScrollerStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: BUBBLE
    }
}

@Keep
@Serializable
enum class PlaylistCoverStyle(val displayName: String) {
    MOSAIC_2X2("2×2 Mosaic"),
    SINGLE("Single"),
    GRADIENT_STAMP("Gradient"),
    MINIMAL_ICON("Minimal");

    companion object {
        fun fromStored(raw: String?): PlaylistCoverStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: MOSAIC_2X2
    }
}

@Keep
@Serializable
enum class PlaylistCardSize(val displayName: String) {
    COMPACT("Compact"),
    BALANCED("Balanced"),
    LARGE("Large");

    companion object {
        fun fromStored(raw: String?): PlaylistCardSize =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

@Keep
@Serializable
enum class QueueDensity(val displayName: String) {
    COMPACT("Compact"),
    STANDARD("Standard"),
    AIRY("Airy");

    companion object {
        fun fromStored(raw: String?): QueueDensity =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: STANDARD
    }
}

@Keep
@Serializable
enum class LyricsBackdropMode(val displayName: String) {
    BLURRED_ART("Blurred Art"),
    SOLID("Solid"),
    GRADIENT("Gradient"),
    AURA("Aura");

    companion object {
        fun fromStored(raw: String?): LyricsBackdropMode =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: BLURRED_ART
    }
}

@Keep
@Serializable
enum class LyricsHighlightStyle(val displayName: String) {
    SOFT_FILL("Soft Fill"),
    GLOW("Glow"),
    UNDERLINE("Underline"),
    BOLD_ONLY("Bold Only");

    companion object {
        fun fromStored(raw: String?): LyricsHighlightStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: GLOW
    }
}

@Keep
@Serializable
enum class NpTitleAlignment(val displayName: String) {
    LEFT("Left"),
    CENTER("Center");

    companion object {
        fun fromStored(raw: String?): NpTitleAlignment =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: LEFT
    }
}

@Keep
@Serializable
enum class MarqueeSpeed(val displayName: String, val velocityDpPerSec: Int) {
    OFF("Off", 0),
    SLOW("Slow", 18),
    NORMAL("Normal", 30),
    FAST("Fast", 48);

    companion object {
        fun fromStored(raw: String?): MarqueeSpeed =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

@Keep
@Serializable
enum class SeekThumbStyle(val displayName: String) {
    CIRCLE("Circle"),
    PILL("Pill"),
    DIAMOND("Diamond"),
    HIDDEN("Hidden");

    companion object {
        fun fromStored(raw: String?): SeekThumbStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: CIRCLE
    }
}

@Keep
@Serializable
enum class TimeDisplayMode(val displayName: String) {
    TOTAL("Total"),
    REMAINING("Remaining");

    companion object {
        fun fromStored(raw: String?): TimeDisplayMode =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: TOTAL
    }
}

@Keep
@Serializable
enum class NpBackdropMode(val displayName: String) {
    DYNAMIC_AURA("Dynamic Aura"),
    BLURRED_ART("Blurred Art"),
    MESH("Mesh"),
    SOLID("Solid");

    companion object {
        fun fromStored(raw: String?): NpBackdropMode =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: DYNAMIC_AURA
    }
}

@Keep
@Serializable
enum class NpGestureShortcut(val displayName: String) {
    OFF("Off"),
    SEEK_BACK("Seek Back"),
    SEEK_FORWARD("Seek Forward"),
    TOGGLE_FAVORITE("Like"),
    SKIP_NEXT("Next Track"),
    SKIP_PREVIOUS("Prev Track"),
    OPEN_LYRICS("Lyrics"),
    PLAY_PAUSE("Play / Pause"),
    QUICK_PEEK("Track Info");

    companion object {
        fun fromStored(raw: String?, fallback: NpGestureShortcut = OFF): NpGestureShortcut =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: fallback
    }
}

// ─── Sanitizers ───────────────────────────────────────────────────────────────

fun sanitizeUnitFloat(raw: Float, fallback: Float): Float =
    (raw.takeIf { it.isFinite() } ?: fallback).coerceIn(0f, 1f)

fun sanitizeBorderThicknessDp(raw: Float): Float =
    (raw.takeIf { it.isFinite() } ?: 1.0f).coerceIn(0f, 2.5f)

fun sanitizeDividerOpacity(raw: Float): Float =
    sanitizeUnitFloat(raw, 0.45f)

fun sanitizeGradientAngle(raw: Float): Float {
    val clean = raw.takeIf { it.isFinite() } ?: 135f
    val mod = clean % 360f
    return if (mod < 0f) mod + 360f else mod
}

fun sanitizeTabBarHeightDp(raw: Float): Float =
    (raw.takeIf { it.isFinite() } ?: 64f).coerceIn(56f, 88f)

fun sanitizeTabLabel(raw: String?): String =
    raw?.trim()?.replace(Regex("\\s+"), " ")?.take(12).orEmpty()

fun sanitizeHomeGridColumns(raw: Int): Int = raw.coerceIn(1, 3)

fun sanitizeSeekThicknessDp(raw: Float): Float =
    (raw.takeIf { it.isFinite() } ?: 4f).coerceIn(2f, 10f)

fun sanitizeArtworkScale(raw: Float): Float =
    (raw.takeIf { it.isFinite() } ?: 1.0f).coerceIn(0.70f, 1.05f)

fun sanitizeArtworkCornerDp(raw: Float): Float =
    (raw.takeIf { it.isFinite() } ?: 24f).coerceIn(0f, 40f)

fun defaultMiniPlayerButtons(): Set<String> = setOf(
    MiniPlayerButtonKey.FAVORITE.name,
    MiniPlayerButtonKey.PLAY_PAUSE.name,
    MiniPlayerButtonKey.NEXT.name
)

fun sanitizeMiniPlayerButtons(raw: Set<String>): Set<String> {
    val allowed = MiniPlayerButtonKey.entries.map { it.name }.toSet()
    val filtered = raw.filter { it in allowed }.toMutableSet()
    // Keep Play/Pause permanently enabled so playback is never stranded.
    filtered.add(MiniPlayerButtonKey.PLAY_PAUSE.name)
    return filtered
}

// ─── Unified Phase 26 Config & Backup v9 Payload ──────────────────────────────

@Immutable
@Serializable
data class Phase26StudioConfig(
    // Deep Theme, Palette, Gradient & Surface
    val fullPaletteOverrides: FullPaletteOverrides = FullPaletteOverrides(),
    val gradientStyle: GradientStyleConfig = GradientStyleConfig(),
    val dynamicHarmonyMode: DynamicHarmonyMode = DynamicHarmonyMode.NATURAL,
    val dynamicPaletteStrength: Float = 0.52f,
    val borderThicknessDp: Float = 1.0f,
    val dividerOpacity: Float = 0.45f,
    val iconTintMode: IconTintMode = IconTintMode.ADAPTIVE,
    // Tabs, Bottom Bar & Mini-Player
    val bottomBarStyle: BottomBarStyle = BottomBarStyle.FLOATING_PILL,
    val customTabLabels: Map<String, String> = emptyMap(),
    val navIconStyle: NavIconStyle = NavIconStyle.FILLED,
    val navIndicatorStyle: NavIndicatorStyle = NavIndicatorStyle.CAPSULE,
    val tabBarHeightDp: Float = 64f,
    val tabBarCornerScale: Float = 1.0f,
    val miniPlayerDockPosition: MiniPlayerDockPosition = MiniPlayerDockPosition.ABOVE_TABS,
    val miniPlayerArtworkShape: MiniPlayerArtworkShape = MiniPlayerArtworkShape.CIRCLE,
    val miniPlayerOpacity: Float = 0.84f,
    val miniPlayerButtons: Set<String> = defaultMiniPlayerButtons(),
    // Home Screen
    val homeHeaderStyle: HomeHeaderStyle = HomeHeaderStyle.GREETING,
    val homeGridColumns: Int = 2,
    // Tracks & Browse
    val tracksViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val browseViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val fastScrollerStyle: FastScrollerStyle = FastScrollerStyle.BUBBLE,
    val showScreenHeaderBanner: Boolean = true,
    val stickyFilterBarEnabled: Boolean = true,
    // Playlists
    val playlistCoverStyle: PlaylistCoverStyle = PlaylistCoverStyle.MOSAIC_2X2,
    val playlistCardSize: PlaylistCardSize = PlaylistCardSize.BALANCED,
    val playlistShowStats: Boolean = true,
    // Queue
    val queueShowArtwork: Boolean = true,
    val queueShowRemainingTotal: Boolean = true,
    val queueDensity: QueueDensity = QueueDensity.STANDARD,
    val queueSwipeToRemoveEnabled: Boolean = true,
    // Lyrics
    val lyricsBackdropMode: LyricsBackdropMode = LyricsBackdropMode.BLURRED_ART,
    val lyricsActiveGlowEnabled: Boolean = true,
    val lyricsAutoHideControls: Boolean = false,
    val lyricsHighlightStyle: LyricsHighlightStyle = LyricsHighlightStyle.GLOW,
    // Now Playing
    val npTitleAlignment: NpTitleAlignment = NpTitleAlignment.LEFT,
    val npMarqueeSpeed: MarqueeSpeed = MarqueeSpeed.NORMAL,
    val seekThumbStyle: SeekThumbStyle = SeekThumbStyle.CIRCLE,
    val seekTrackThicknessDp: Float = 4f,
    val timeDisplayMode: TimeDisplayMode = TimeDisplayMode.TOTAL,
    val npShowVolumeSlider: Boolean = false,
    val npArtworkScale: Float = 1.0f,
    val npArtworkCornerDp: Float = 24f,
    val npBackdropMode: NpBackdropMode = NpBackdropMode.DYNAMIC_AURA,
    // Now Playing Gesture Shortcuts
    val npDoubleTapLeftAction: NpGestureShortcut = NpGestureShortcut.SEEK_BACK,
    val npDoubleTapCenterAction: NpGestureShortcut = NpGestureShortcut.TOGGLE_FAVORITE,
    val npDoubleTapRightAction: NpGestureShortcut = NpGestureShortcut.SEEK_FORWARD,
    val npSwipeLeftAction: NpGestureShortcut = NpGestureShortcut.SKIP_NEXT,
    val npSwipeRightAction: NpGestureShortcut = NpGestureShortcut.SKIP_PREVIOUS
) {
    fun sanitized(): Phase26StudioConfig = copy(
        fullPaletteOverrides = fullPaletteOverrides.sanitized(),
        gradientStyle = gradientStyle.sanitized(),
        dynamicPaletteStrength = sanitizeUnitFloat(dynamicPaletteStrength, 0.52f),
        borderThicknessDp = sanitizeBorderThicknessDp(borderThicknessDp),
        dividerOpacity = sanitizeDividerOpacity(dividerOpacity),
        customTabLabels = customTabLabels
            .mapValues { (_, v) -> sanitizeTabLabel(v) }
            .filterValues { it.isNotEmpty() },
        tabBarHeightDp = sanitizeTabBarHeightDp(tabBarHeightDp),
        tabBarCornerScale = sanitizeCornerScale(tabBarCornerScale),
        miniPlayerOpacity = sanitizeUnitFloat(miniPlayerOpacity, 0.84f).coerceIn(0.45f, 1.0f),
        miniPlayerButtons = sanitizeMiniPlayerButtons(miniPlayerButtons),
        homeGridColumns = sanitizeHomeGridColumns(homeGridColumns),
        seekTrackThicknessDp = sanitizeSeekThicknessDp(seekTrackThicknessDp),
        npArtworkScale = sanitizeArtworkScale(npArtworkScale),
        npArtworkCornerDp = sanitizeArtworkCornerDp(npArtworkCornerDp)
    )
}
