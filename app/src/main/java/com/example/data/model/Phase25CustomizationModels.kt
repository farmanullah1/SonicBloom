package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

// ─── Appearance & Optical Surface Enums ───────────────────────────────────────

@Keep
@Serializable
enum class BackgroundStyle(val displayName: String) {
    AURA("Aura"),
    MESH("Mesh"),
    GRADIENT("Gradient"),
    SOLID("Solid");

    companion object {
        fun fromStored(raw: String?): BackgroundStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: AURA
    }
}

@Keep
@Serializable
enum class FontWeightBias(val displayName: String, val delta: Int) {
    LIGHT("Light", -100),
    REGULAR("Regular", 0),
    MEDIUM("Medium", 100),
    BOLD("Bold", 200);

    companion object {
        fun fromStored(raw: String?): FontWeightBias =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: REGULAR
    }
}

// ─── Vinyl & Artwork Stage Enums ──────────────────────────────────────────────

@Keep
@Serializable
enum class VinylSpinSpeed(val displayName: String, val rotationDurationMs: Int) {
    SLOW_16("16 RPM", 10_400),
    RPM_33("33 RPM", 5_200),
    RPM_45("45 RPM", 3_850),
    RPM_78("78 RPM", 2_250);

    companion object {
        fun fromStored(raw: String?): VinylSpinSpeed =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: RPM_33
    }
}

@Keep
@Serializable
enum class VinylLabelStyle(val displayName: String) {
    ARTWORK("Artwork"),
    MINIMAL_COLOR("Minimal"),
    CLASSIC_RING("Classic");

    companion object {
        fun fromStored(raw: String?): VinylLabelStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: ARTWORK
    }
}

@Keep
@Serializable
enum class ArtworkBorderStyle(val displayName: String) {
    GLASS_RIM("Glass Rim"),
    ACCENT_RING("Accent"),
    HAIRLINE("Hairline"),
    NONE("None");

    companion object {
        fun fromStored(raw: String?): ArtworkBorderStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: GLASS_RIM
    }
}

@Keep
@Serializable
enum class ArtworkShadowDepth(val displayName: String, val elevationDp: Float) {
    NONE("None", 0f),
    SUBTLE("Subtle", 8f),
    ELEVATED("Elevated", 18f),
    DRAMATIC("Dramatic", 30f);

    companion object {
        fun fromStored(raw: String?): ArtworkShadowDepth =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: ELEVATED
    }
}

@Keep
@Serializable
enum class ArtworkTapAction(val displayName: String) {
    TOGGLE_LYRICS("Lyrics"),
    FULL_BLEED("Full-Bleed"),
    PLAY_PAUSE("Play/Pause"),
    QUICK_PEEK("Quick Peek");

    companion object {
        fun fromStored(raw: String?): ArtworkTapAction =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: FULL_BLEED
    }
}

// ─── Now Playing Layout & Transport Enums ─────────────────────────────────────

@Keep
@Serializable
enum class NowPlayingLayoutPreset(val displayName: String) {
    CLASSIC("Classic"),
    COMPACT("Compact"),
    HERO("Hero"),
    MINIMAL("Minimal");

    companion object {
        fun fromStored(raw: String?): NowPlayingLayoutPreset =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: CLASSIC
    }
}

@Keep
@Serializable
enum class TransportButtonShape(val displayName: String) {
    CIRCLE("Circle"),
    SQUIRCLE("Squircle"),
    ROUNDED_TILE("Tile"),
    PILL("Pill");

    companion object {
        fun fromStored(raw: String?): TransportButtonShape =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: CIRCLE
    }
}

@Keep
@Serializable
enum class PlayIconStyle(val displayName: String) {
    FILLED("Filled"),
    OUTLINED("Outlined"),
    TONAL("Tonal");

    companion object {
        fun fromStored(raw: String?): PlayIconStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: FILLED
    }
}

@Keep
@Serializable
enum class NpBadgeKey(val displayName: String) {
    FORMAT("Format"),
    SAMPLE_RATE("Sample Rate"),
    REPLAY_GAIN("ReplayGain"),
    YEAR_FOLDER("Year/Folder"),
    LOSSLESS("Lossless")
}

@Keep
@Serializable
enum class NpActionKey(val displayName: String) {
    BOOKMARKS("Bookmarks"),
    DRIVE_MODE("Drive Mode"),
    SPEED("Speed"),
    AB_LOOP("A-B Loop"),
    SLEEP_TIMER("Sleep"),
    SIGNAL_CHAIN("Signal Chain")
}

// ─── Track Rows, Gestures, Startup & Feel Enums ───────────────────────────────

@Keep
@Serializable
enum class TrackRowLayoutStyle(val displayName: String) {
    DETAILED("Detailed"),
    COMPACT("Compact"),
    ART_FORWARD("Art-Forward");

    companion object {
        fun fromStored(raw: String?): TrackRowLayoutStyle =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: DETAILED
    }
}

@Keep
@Serializable
enum class TrackRowBadgeKey(val displayName: String) {
    CODEC("Codec"),
    DURATION("Duration"),
    RATING("Rating"),
    MOOD("Mood"),
    PLAY_COUNT("Plays")
}

@Keep
@Serializable
enum class TrackRowSwipeAction(val displayName: String) {
    PLAY_NEXT("Play Next"),
    ADD_TO_QUEUE("Queue"),
    FAVORITE("Favorite"),
    ADD_TO_PLAYLIST("Playlist"),
    QUICK_PEEK("Quick Peek"),
    OFF("Off");

    companion object {
        fun fromStored(raw: String?): TrackRowSwipeAction =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: PLAY_NEXT
    }
}

@Keep
@Serializable
enum class HapticStrength(val displayName: String) {
    OFF("Off"),
    LIGHT("Light"),
    MEDIUM("Medium"),
    CRISP("Crisp");

    companion object {
        fun fromStored(raw: String?): HapticStrength =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

@Keep
@Serializable
enum class AnimationSpeedPreset(val displayName: String, val durationMultiplier: Float) {
    INSTANT("Instant", 0f),
    FAST("Fast 0.6×", 0.6f),
    NORMAL("Normal", 1.0f),
    RELAXED("Relaxed 1.4×", 1.4f);

    companion object {
        fun fromStored(raw: String?): AnimationSpeedPreset =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

// ─── Bounds Sanitizers ────────────────────────────────────────────────────────

fun sanitizeGlassIntensity(raw: Float): Float =
    (raw.takeIf { it.isFinite() } ?: 0.78f).coerceIn(0.35f, 1.0f)

fun sanitizeCornerScale(raw: Float): Float =
    (raw.takeIf { it.isFinite() } ?: 1.0f).coerceIn(0.4f, 1.4f)

fun sanitizeAmbientSoftness(raw: Float): Float =
    (raw.takeIf { it.isFinite() } ?: 0.55f).coerceIn(0f, 1.0f)

fun sanitizeLetterSpacingSp(raw: Float): Float =
    (raw.takeIf { it.isFinite() } ?: 0f).coerceIn(-0.5f, 1.5f)

fun sanitizeCustomGreeting(raw: String?): String =
    raw?.trim()?.replace(Regex("\\s+"), " ")?.take(32).orEmpty()

fun defaultVisibleNpBadges(): Set<String> = NpBadgeKey.entries.map { it.name }.toSet()
fun defaultVisibleNpActions(): Set<String> = NpActionKey.entries.map { it.name }.toSet()
fun defaultVisibleTrackRowBadges(): Set<String> = TrackRowBadgeKey.entries.map { it.name }.toSet()

fun sanitizeEnumKeySet(raw: Set<String>, allowed: Set<String>, fallback: Set<String>): Set<String> {
    val clean = raw.filter { it in allowed }.toSet()
    return clean.ifEmpty { fallback }
}

fun defaultGreetingForHour(hourOfDay: Int): String = when (hourOfDay) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Late night studio"
}

// ─── One-Tap Workspace Profile Bundle ─────────────────────────────────────────

@Immutable
@Serializable
data class StudioProfileBundle(
    val name: String,
    val isBuiltIn: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val amoledBlackEnabled: Boolean = false,
    val highContrastEnabled: Boolean = false,
    val studioAccentPreset: StudioAccentPreset = StudioAccentPreset.AMBER,
    val appFontPreset: AppFontPreset = AppFontPreset.STUDIO_SYNE,
    val glassIntensity: Float = 0.78f,
    val cornerScale: Float = 1.0f,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.AURA,
    val ambientSoftness: Float = 0.55f,
    val fontWeightBias: FontWeightBias = FontWeightBias.REGULAR,
    val letterSpacingSp: Float = 0f,
    val vinylSpinSpeed: VinylSpinSpeed = VinylSpinSpeed.RPM_33,
    val vinylLabelStyle: VinylLabelStyle = VinylLabelStyle.ARTWORK,
    val artworkBorderStyle: ArtworkBorderStyle = ArtworkBorderStyle.GLASS_RIM,
    val artworkShadowDepth: ArtworkShadowDepth = ArtworkShadowDepth.ELEVATED,
    val artworkTiltParallaxEnabled: Boolean = true,
    val artworkTapAction: ArtworkTapAction = ArtworkTapAction.FULL_BLEED,
    val nowPlayingLayoutPreset: NowPlayingLayoutPreset = NowPlayingLayoutPreset.CLASSIC,
    val transportButtonShape: TransportButtonShape = TransportButtonShape.CIRCLE,
    val playIconStyle: PlayIconStyle = PlayIconStyle.FILLED,
    val trackRowLayoutStyle: TrackRowLayoutStyle = TrackRowLayoutStyle.DETAILED,
    val homeCardDensity: HomeCardDensity = HomeCardDensity.BALANCED,
    val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
    val animationSpeedPreset: AnimationSpeedPreset = AnimationSpeedPreset.NORMAL
) {
    fun sanitized(): StudioProfileBundle = copy(
        name = name.trim().ifBlank { "Custom Profile" }.take(28),
        glassIntensity = sanitizeGlassIntensity(glassIntensity),
        cornerScale = sanitizeCornerScale(cornerScale),
        ambientSoftness = sanitizeAmbientSoftness(ambientSoftness),
        letterSpacingSp = sanitizeLetterSpacingSp(letterSpacingSp)
    )
}

fun builtInStudioProfiles(): List<StudioProfileBundle> = listOf(
    StudioProfileBundle(
        name = "Studio Dark",
        isBuiltIn = true,
        themeMode = ThemeMode.DARK,
        studioAccentPreset = StudioAccentPreset.AMBER,
        appFontPreset = AppFontPreset.STUDIO_SYNE,
        glassIntensity = 0.78f,
        cornerScale = 1.0f,
        backgroundStyle = BackgroundStyle.AURA,
        ambientSoftness = 0.55f,
        nowPlayingLayoutPreset = NowPlayingLayoutPreset.CLASSIC,
        transportButtonShape = TransportButtonShape.CIRCLE,
        playIconStyle = PlayIconStyle.FILLED,
        trackRowLayoutStyle = TrackRowLayoutStyle.DETAILED
    ),
    StudioProfileBundle(
        name = "AMOLED Focus",
        isBuiltIn = true,
        themeMode = ThemeMode.DARK,
        amoledBlackEnabled = true,
        studioAccentPreset = StudioAccentPreset.TEAL,
        appFontPreset = AppFontPreset.MODERN_CLEAN,
        glassIntensity = 0.52f,
        cornerScale = 0.85f,
        backgroundStyle = BackgroundStyle.SOLID,
        ambientSoftness = 0.15f,
        artworkShadowDepth = ArtworkShadowDepth.NONE,
        nowPlayingLayoutPreset = NowPlayingLayoutPreset.MINIMAL,
        transportButtonShape = TransportButtonShape.SQUIRCLE,
        playIconStyle = PlayIconStyle.OUTLINED,
        trackRowLayoutStyle = TrackRowLayoutStyle.COMPACT,
        homeCardDensity = HomeCardDensity.COMPACT,
        animationSpeedPreset = AnimationSpeedPreset.FAST
    ),
    StudioProfileBundle(
        name = "Vinyl Lounge",
        isBuiltIn = true,
        themeMode = ThemeMode.DARK,
        studioAccentPreset = StudioAccentPreset.CORAL,
        appFontPreset = AppFontPreset.EDITORIAL_SERIF,
        glassIntensity = 0.86f,
        cornerScale = 1.2f,
        backgroundStyle = BackgroundStyle.MESH,
        ambientSoftness = 0.8f,
        vinylSpinSpeed = VinylSpinSpeed.RPM_33,
        vinylLabelStyle = VinylLabelStyle.CLASSIC_RING,
        artworkBorderStyle = ArtworkBorderStyle.ACCENT_RING,
        artworkShadowDepth = ArtworkShadowDepth.DRAMATIC,
        nowPlayingLayoutPreset = NowPlayingLayoutPreset.HERO,
        transportButtonShape = TransportButtonShape.PILL,
        playIconStyle = PlayIconStyle.TONAL,
        trackRowLayoutStyle = TrackRowLayoutStyle.ART_FORWARD,
        animationSpeedPreset = AnimationSpeedPreset.RELAXED
    ),
    StudioProfileBundle(
        name = "Sunny Minimal",
        isBuiltIn = true,
        themeMode = ThemeMode.LIGHT,
        studioAccentPreset = StudioAccentPreset.AMBER,
        appFontPreset = AppFontPreset.MODERN_CLEAN,
        glassIntensity = 0.90f,
        cornerScale = 1.1f,
        backgroundStyle = BackgroundStyle.GRADIENT,
        ambientSoftness = 0.45f,
        artworkBorderStyle = ArtworkBorderStyle.HAIRLINE,
        artworkShadowDepth = ArtworkShadowDepth.SUBTLE,
        nowPlayingLayoutPreset = NowPlayingLayoutPreset.CLASSIC,
        transportButtonShape = TransportButtonShape.CIRCLE,
        playIconStyle = PlayIconStyle.FILLED,
        trackRowLayoutStyle = TrackRowLayoutStyle.DETAILED,
        homeCardDensity = HomeCardDensity.COMFORTABLE
    ),
    StudioProfileBundle(
        name = "Drive Contrast",
        isBuiltIn = true,
        themeMode = ThemeMode.DARK,
        amoledBlackEnabled = true,
        highContrastEnabled = true,
        studioAccentPreset = StudioAccentPreset.COBALT,
        appFontPreset = AppFontPreset.MONO_TECH,
        fontWeightBias = FontWeightBias.BOLD,
        letterSpacingSp = 0.3f,
        glassIntensity = 0.95f,
        cornerScale = 0.65f,
        backgroundStyle = BackgroundStyle.SOLID,
        ambientSoftness = 0.0f,
        artworkTapAction = ArtworkTapAction.PLAY_PAUSE,
        nowPlayingLayoutPreset = NowPlayingLayoutPreset.COMPACT,
        transportButtonShape = TransportButtonShape.ROUNDED_TILE,
        playIconStyle = PlayIconStyle.FILLED,
        trackRowLayoutStyle = TrackRowLayoutStyle.COMPACT,
        hapticStrength = HapticStrength.CRISP,
        animationSpeedPreset = AnimationSpeedPreset.INSTANT
    )
)

/**
 * Serializable Phase 25 customization bundle used in Backup Codec v8.
 */
@Immutable
@Serializable
data class Phase25BackupCustomizations(
    val glassIntensity: Float = 0.78f,
    val cornerScale: Float = 1.0f,
    val backgroundStyle: String = BackgroundStyle.AURA.name,
    val ambientSoftness: Float = 0.55f,
    val fontWeightBias: String = FontWeightBias.REGULAR.name,
    val letterSpacingSp: Float = 0f,
    val vinylSpinSpeed: String = VinylSpinSpeed.RPM_33.name,
    val vinylLabelStyle: String = VinylLabelStyle.ARTWORK.name,
    val artworkBorderStyle: String = ArtworkBorderStyle.GLASS_RIM.name,
    val artworkShadowDepth: String = ArtworkShadowDepth.ELEVATED.name,
    val artworkTiltParallaxEnabled: Boolean = true,
    val artworkTapAction: String = ArtworkTapAction.FULL_BLEED.name,
    val nowPlayingLayoutPreset: String = NowPlayingLayoutPreset.CLASSIC.name,
    val visibleNpBadges: List<String> = NpBadgeKey.entries.map { it.name },
    val visibleNpActions: List<String> = NpActionKey.entries.map { it.name },
    val transportButtonShape: String = TransportButtonShape.CIRCLE.name,
    val playIconStyle: String = PlayIconStyle.FILLED.name,
    val trackRowLayoutStyle: String = TrackRowLayoutStyle.DETAILED.name,
    val visibleTrackRowBadges: List<String> = TrackRowBadgeKey.entries.map { it.name },
    val trackRowSwipeRightAction: String = TrackRowSwipeAction.PLAY_NEXT.name,
    val trackRowSwipeLeftAction: String = TrackRowSwipeAction.FAVORITE.name,
    val customGreetingName: String = "",
    val startupTabKey: String = BottomNavTabKey.HOME.name,
    val hapticStrength: String = HapticStrength.MEDIUM.name,
    val animationSpeedPreset: String = AnimationSpeedPreset.NORMAL.name,
    val customProfiles: List<StudioProfileBundle> = emptyList()
)
