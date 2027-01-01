package com.example.ui.util

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.data.model.DynamicHarmonyMode
import com.example.data.model.FullPaletteOverrides
import com.example.data.model.IconTintMode
import com.example.data.model.sanitizeUnitFloat
import kotlin.math.abs

/**
 * Pure offline palette harmony, full 8-slot override resolution, and WCAG contrast guard.
 */
object PaletteHarmonyEngine {

    /** Converts a Compose Color to HSL `(hue 0..360, sat 0..1, light 0..1)`. */
    fun colorToHsl(color: Color): FloatArray {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        val delta = maxC - minC
        val l = (maxC + minC) * 0.5f
        if (delta <= 1e-5f) return floatArrayOf(0f, 0f, l)
        val s = if (l > 0.5f) delta / (2f - maxC - minC) else delta / (maxC + minC)
        val hRaw = when (maxC) {
            r -> ((g - b) / delta) + (if (g < b) 6f else 0f)
            g -> ((b - r) / delta) + 2f
            else -> ((r - g) / delta) + 4f
        }
        return floatArrayOf((hRaw * 60f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    /** Converts HSL `(hue 0..360, sat 0..1, light 0..1)` back to an opaque Compose Color. */
    fun hslToColor(hue: Float, sat: Float, light: Float): Color {
        val h = ((hue % 360f) + 360f) % 360f
        val s = sat.coerceIn(0f, 1f)
        val l = light.coerceIn(0f, 1f)
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c * 0.5f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    /**
     * Transforms an extracted album-art color according to the user's chosen harmony mode,
     * then blends it toward [basePrimary] using [strength] (0..1).
     */
    fun harmonizeDynamicAccent(
        basePrimary: Color,
        artAccent: Color?,
        harmonyMode: DynamicHarmonyMode,
        strength: Float,
        isDark: Boolean
    ): Color {
        val s = sanitizeUnitFloat(strength, 0.52f)
        if (artAccent == null || harmonyMode == DynamicHarmonyMode.OFF || s <= 0.01f) {
            return basePrimary
        }
        val hsl = colorToHsl(artAccent)
        val transformed = when (harmonyMode) {
            DynamicHarmonyMode.OFF -> return basePrimary
            DynamicHarmonyMode.NATURAL -> artAccent
            DynamicHarmonyMode.SATURATED -> hslToColor(hsl[0], (hsl[1] * 1.35f).coerceAtMost(0.95f), hsl[2].coerceIn(0.42f, 0.68f))
            DynamicHarmonyMode.PASTEL -> hslToColor(hsl[0], (hsl[1] * 0.58f).coerceAtMost(0.55f), if (isDark) 0.76f else 0.52f)
            DynamicHarmonyMode.MONOCHROME -> {
                val baseHsl = colorToHsl(basePrimary)
                hslToColor(baseHsl[0], baseHsl[1] * 0.35f, if (isDark) 0.78f else 0.32f)
            }
            DynamicHarmonyMode.ANALOGOUS -> hslToColor(hsl[0] + 32f, hsl[1].coerceAtLeast(0.42f), hsl[2].coerceIn(0.45f, 0.70f))
            DynamicHarmonyMode.COMPLEMENTARY -> hslToColor(hsl[0] + 180f, hsl[1].coerceAtLeast(0.42f), hsl[2].coerceIn(0.45f, 0.70f))
            DynamicHarmonyMode.TRIADIC -> hslToColor(hsl[0] + 120f, hsl[1].coerceAtLeast(0.42f), hsl[2].coerceIn(0.45f, 0.70f))
        }
        val blended = lerp(basePrimary, transformed, s)
        return when {
            isDark && blended.luminance() < 0.30f -> lerp(blended, Color.White, 0.32f)
            !isDark && blended.luminance() > 0.58f -> lerp(blended, Color.Black, 0.28f)
            else -> blended
        }
    }

    /**
     * Applies any valid hex slot overrides from [overrides] onto [base].
     */
    fun applyFullPaletteOverrides(
        base: ColorScheme,
        overrides: FullPaletteOverrides,
        darkTheme: Boolean,
        iconTintMode: IconTintMode = IconTintMode.ADAPTIVE
    ): ColorScheme {
        var result = base
        ThemeColorMath.parseComposeColorOrNull(overrides.backgroundHex)?.let { bg ->
            result = result.copy(background = bg, surfaceContainerLowest = bg)
        }
        ThemeColorMath.parseComposeColorOrNull(overrides.surfaceHex)?.let { surf ->
            result = result.copy(
                surface = surf,
                surfaceContainerLow = lerp(surf, Color.White, if (darkTheme) 0.04f else 0f)
            )
        }
        ThemeColorMath.parseComposeColorOrNull(overrides.cardHex)?.let { card ->
            result = result.copy(
                surfaceVariant = card,
                surfaceContainer = card,
                surfaceContainerHigh = lerp(card, if (darkTheme) Color.White else Color.Black, 0.06f),
                surfaceContainerHighest = lerp(card, if (darkTheme) Color.White else Color.Black, 0.12f)
            )
        }
        ThemeColorMath.parseComposeColorOrNull(overrides.primaryHex)?.let { primary ->
            result = result.copy(
                primary = primary,
                onPrimary = ThemeColorMath.idealOnAccent(primary),
                primaryContainer = ThemeColorMath.deriveContainer(primary, darkTheme),
                onPrimaryContainer = ThemeColorMath.deriveOnContainer(primary, darkTheme)
            )
        }
        ThemeColorMath.parseComposeColorOrNull(overrides.secondaryHex)?.let { secondary ->
            result = result.copy(
                secondary = secondary,
                onSecondary = ThemeColorMath.idealOnAccent(secondary),
                secondaryContainer = ThemeColorMath.deriveContainer(secondary, darkTheme),
                onSecondaryContainer = ThemeColorMath.deriveOnContainer(secondary, darkTheme)
            )
        }
        ThemeColorMath.parseComposeColorOrNull(overrides.accentHex)?.let { tertiary ->
            result = result.copy(
                tertiary = tertiary,
                onTertiary = ThemeColorMath.idealOnAccent(tertiary)
            )
        }
        ThemeColorMath.parseComposeColorOrNull(overrides.textHex)?.let { text ->
            result = result.copy(
                onBackground = text,
                onSurface = text,
                onSurfaceVariant = text.copy(alpha = 0.74f)
            )
        }
        ThemeColorMath.parseComposeColorOrNull(overrides.indicatorHex)?.let { ind ->
            result = result.copy(
                primaryContainer = ind.copy(alpha = if (darkTheme) 0.34f else 0.24f),
                onPrimaryContainer = ThemeColorMath.autoAdjustForContrast(
                    fg = ind,
                    bg = result.background,
                    targetRatio = 4.5f
                )
            )
        }
        if (iconTintMode == IconTintMode.ACCENT) {
            result = result.copy(onSurfaceVariant = result.primary.copy(alpha = 0.85f))
        } else if (iconTintMode == IconTintMode.MONOCHROME) {
            result = result.copy(onSurfaceVariant = result.onSurface.copy(alpha = 0.72f))
        }
        return result
    }

    /**
     * Checks whether the effective text color passes WCAG AA (4.5:1) against background.
     */
    fun paletteContrastRatio(
        overrides: FullPaletteOverrides,
        fallbackBg: Color,
        fallbackText: Color
    ): Float {
        val bg = ThemeColorMath.parseComposeColorOrNull(overrides.backgroundHex) ?: fallbackBg
        val text = ThemeColorMath.parseComposeColorOrNull(overrides.textHex) ?: fallbackText
        return ThemeColorMath.contrastRatio(text, bg)
    }

    /**
     * Automatically adjusts text and primary hex overrides to ensure WCAG AA contrast against background.
     */
    fun autoFixContrast(
        overrides: FullPaletteOverrides,
        fallbackBg: Color,
        fallbackText: Color,
        fallbackPrimary: Color
    ): FullPaletteOverrides {
        val bg = ThemeColorMath.parseComposeColorOrNull(overrides.backgroundHex) ?: fallbackBg
        val text = ThemeColorMath.parseComposeColorOrNull(overrides.textHex) ?: fallbackText
        val primary = ThemeColorMath.parseComposeColorOrNull(overrides.primaryHex) ?: fallbackPrimary
        val fixedText = ThemeColorMath.autoAdjustForContrast(text, bg, targetRatio = 4.8f)
        val fixedPrimary = ThemeColorMath.autoAdjustForContrast(primary, bg, targetRatio = 4.5f)
        return overrides.copy(
            textHex = ThemeColorMath.colorToHex(fixedText),
            primaryHex = ThemeColorMath.colorToHex(fixedPrimary)
        ).sanitized()
    }
}
