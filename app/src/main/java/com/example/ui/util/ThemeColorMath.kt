package com.example.ui.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.example.data.model.NightScheduleConfig
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresetBundle
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Pure color validation, WCAG contrast helpers, and local-clock night-window evaluation.
 * Keeps SonicBloom strictly offline with zero location permissions.
 */
object ThemeColorMath {

    private val HEX_6_REGEX = Regex("^#?([0-9A-Fa-f]{6})$")

    /** Returns canonical uppercase `#RRGGBB` or `null` when invalid or blank. */
    fun sanitizeHexColorOrNull(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = HEX_6_REGEX.matchEntire(raw.trim()) ?: return null
        return "#${match.groupValues[1].uppercase(Locale.US)}"
    }

    /** Parses `#RRGGBB` (or `RRGGBB`) into an opaque Compose [Color], or `null` when invalid. */
    fun parseComposeColorOrNull(raw: String?): Color? {
        val canonical = sanitizeHexColorOrNull(raw) ?: return null
        val rgb = canonical.substring(1).toLongOrNull(16)?.toInt() ?: return null
        return Color(0xFF000000.toInt() or rgb)
    }

    /** Formats a Compose [Color] as uppercase `#RRGGBB`. */
    fun colorToHex(color: Color): String {
        val rgb = color.toArgb() and 0x00FFFFFF
        return String.format(Locale.US, "#%06X", rgb)
    }

    /** Computes WCAG 2.1 contrast ratio between [fg] and [bg] (range `1.0..21.0`). */
    fun contrastRatio(fg: Color, bg: Color): Float {
        val l1 = fg.luminance()
        val l2 = bg.luminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    fun isWcagAaPass(fg: Color, bg: Color, largeText: Boolean = false): Boolean {
        val threshold = if (largeText) 3.0f else 4.5f
        return contrastRatio(fg, bg) >= threshold
    }

    /**
     * Nudges [fg] toward white (on dark backgrounds) or black (on light backgrounds)
     * until it reaches [targetRatio] contrast against [bg].
     */
    fun autoAdjustForContrast(
        fg: Color,
        bg: Color,
        targetRatio: Float = 4.5f
    ): Color {
        if (contrastRatio(fg, bg) >= targetRatio) return fg
        val lighten = bg.luminance() < 0.5f
        val target = if (lighten) Color.White else Color.Black
        var best = fg
        for (step in 1..20) {
            val t = step / 20f
            val candidate = Color(
                red = fg.red + (target.red - fg.red) * t,
                green = fg.green + (target.green - fg.green) * t,
                blue = fg.blue + (target.blue - fg.blue) * t,
                alpha = 1f
            )
            best = candidate
            if (contrastRatio(candidate, bg) >= targetRatio) break
        }
        return best
    }

    fun deriveContainer(accent: Color, darkTheme: Boolean): Color = if (darkTheme) {
        Color(
            red = accent.red * 0.28f,
            green = accent.green * 0.28f,
            blue = accent.blue * 0.28f,
            alpha = 1f
        )
    } else {
        Color(
            red = 1f - (1f - accent.red) * 0.22f,
            green = 1f - (1f - accent.green) * 0.22f,
            blue = 1f - (1f - accent.blue) * 0.22f,
            alpha = 1f
        )
    }

    fun deriveOnContainer(accent: Color, darkTheme: Boolean): Color = if (darkTheme) {
        Color(
            red = accent.red + (1f - accent.red) * 0.70f,
            green = accent.green + (1f - accent.green) * 0.70f,
            blue = accent.blue + (1f - accent.blue) * 0.70f,
            alpha = 1f
        )
    } else {
        Color(
            red = accent.red * 0.22f,
            green = accent.green * 0.22f,
            blue = accent.blue * 0.22f,
            alpha = 1f
        )
    }

    fun idealOnAccent(accent: Color): Color =
        if (contrastRatio(Color.Black, accent) >= contrastRatio(Color.White, accent)) {
            Color(0xFF0A0D12)
        } else {
            Color.White
        }
}

object NightScheduleEvaluator {

    /** Returns true when `(hour, minute)` falls inside `[start, end)` in local 24h time. */
    fun isWithinNightWindow(
        config: NightScheduleConfig,
        hour: Int,
        minute: Int
    ): Boolean {
        if (!config.enabled) return false
        val startTotal = config.startHour.coerceIn(0, 23) * 60 + config.startMinute.coerceIn(0, 59)
        val endTotal = config.endHour.coerceIn(0, 23) * 60 + config.endMinute.coerceIn(0, 59)
        if (startTotal == endTotal) return false
        val nowTotal = hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)
        return if (startTotal < endTotal) {
            nowTotal in startTotal until endTotal
        } else {
            nowTotal >= startTotal || nowTotal < endTotal
        }
    }

    fun isActiveNow(config: NightScheduleConfig, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!config.enabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return isWithinNightWindow(
            config = config,
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE)
        )
    }

    fun millisUntilNextBoundary(
        config: NightScheduleConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        if (!config.enabled) return 60 * 60 * 1000L
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val candidates = listOf(
            config.startHour.coerceIn(0, 23) to config.startMinute.coerceIn(0, 59),
            config.endHour.coerceIn(0, 23) to config.endMinute.coerceIn(0, 59)
        ).map { (h, m) ->
            val target = (cal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= nowMillis) add(Calendar.DAY_OF_YEAR, 1)
            }
            target.timeInMillis - nowMillis
        }
        return (candidates.minOrNull() ?: (60 * 60 * 1000L)).coerceAtLeast(1_000L)
    }

    fun formatClockTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
}

data class ResolvedThemeAppearance(
    val themeMode: ThemeMode,
    val useMaterialYou: Boolean,
    val studioAccentPreset: com.example.data.model.StudioAccentPreset,
    val customPrimaryHex: String?,
    val customSecondaryHex: String?,
    val amoledBlackEnabled: Boolean,
    val highContrastEnabled: Boolean,
    val reduceMotionEnabled: Boolean,
    val ambientGlowIntensity: Float,
    val appFontPreset: com.example.data.model.AppFontPreset,
    val uiTextScale: Float,
    val isNightScheduleActive: Boolean,
    val activeOverridePresetName: String?
)

fun resolveEffectiveThemeAppearance(
    basePreset: ThemePresetBundle,
    collectionOverridePreset: ThemePresetBundle?,
    nightScheduleActive: Boolean,
    nightTargetPreset: ThemePresetBundle?,
    nightAmoledOnly: Boolean
): ResolvedThemeAppearance {
    val withCollection = collectionOverridePreset ?: basePreset
    val applied = when {
        nightScheduleActive && nightTargetPreset != null -> nightTargetPreset
        nightScheduleActive && nightAmoledOnly -> withCollection.copy(
            themeMode = ThemeMode.DARK,
            amoledBlackEnabled = true
        )
        else -> withCollection
    }
    return ResolvedThemeAppearance(
        themeMode = applied.themeMode,
        useMaterialYou = applied.useMaterialYou,
        studioAccentPreset = applied.studioAccentPreset,
        customPrimaryHex = applied.customPrimaryHex,
        customSecondaryHex = applied.customSecondaryHex,
        amoledBlackEnabled = applied.amoledBlackEnabled,
        highContrastEnabled = applied.highContrastEnabled,
        reduceMotionEnabled = applied.reduceMotionEnabled,
        ambientGlowIntensity = applied.ambientGlowIntensity,
        appFontPreset = applied.appFontPreset,
        uiTextScale = applied.uiTextScale,
        isNightScheduleActive = nightScheduleActive,
        activeOverridePresetName = when {
            nightScheduleActive && nightTargetPreset != null -> nightTargetPreset.name
            collectionOverridePreset != null -> collectionOverridePreset.name
            else -> null
        }
    )
}
