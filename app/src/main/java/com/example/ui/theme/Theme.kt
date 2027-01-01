package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.AppFontPreset
import com.example.data.model.FontWeightBias
import com.example.data.model.FullPaletteOverrides
import com.example.data.model.HomeCardDensity
import com.example.data.model.IconTintMode
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode
import com.example.data.model.sanitizeCornerScale
import com.example.ui.util.PaletteHarmonyEngine

val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHomeCardDensity = staticCompositionLocalOf { HomeCardDensity.BALANCED }

private val SonicBloomDarkScheme = darkColorScheme(
    primary = SunYellowDark,
    onPrimary = LiquidDarkBg,
    primaryContainer = SunGoldContainerDark,
    onPrimaryContainer = SunGoldOnContainerDark,
    secondary = PearlGlassDark,
    onSecondary = LiquidDarkBg,
    secondaryContainer = PearlGlassContainerDark,
    onSecondaryContainer = LiquidDarkText,
    tertiary = Color(0xFFFFE066),
    onTertiary = LiquidDarkBg,
    background = LiquidDarkBg,
    onBackground = LiquidDarkText,
    surface = LiquidDarkSurface,
    onSurface = LiquidDarkText,
    surfaceVariant = LiquidDarkSurfaceContainer,
    onSurfaceVariant = LiquidDarkTextMuted,
    surfaceContainerLowest = LiquidDarkBg,
    surfaceContainerLow = LiquidDarkSurfaceLow,
    surfaceContainer = LiquidDarkSurfaceContainer,
    surfaceContainerHigh = LiquidDarkSurfaceHigh,
    surfaceContainerHighest = LiquidDarkSurfaceHighest,
    outline = LiquidDarkOutline,
    outlineVariant = LiquidDarkOutlineVariant,
    error = ErrorRoseDark,
    onError = LiquidDarkBg,
    errorContainer = Color(0xFF4D1622),
    onErrorContainer = Color(0xFFFFD9DF)
)

private val SonicBloomLightScheme = lightColorScheme(
    primary = SunGoldLight,
    onPrimary = Color.White,
    primaryContainer = SunGoldContainerLight,
    onPrimaryContainer = SunGoldOnContainerLight,
    secondary = GraphiteGlassLight,
    onSecondary = Color.White,
    secondaryContainer = GraphiteGlassContainerLight,
    onSecondaryContainer = LiquidLightText,
    tertiary = Color(0xFFC48B00),
    onTertiary = Color.White,
    background = LiquidLightBg,
    onBackground = LiquidLightText,
    surface = LiquidLightSurface,
    onSurface = LiquidLightText,
    surfaceVariant = LiquidLightSurfaceContainer,
    onSurfaceVariant = LiquidLightTextMuted,
    surfaceContainerLowest = LiquidLightSurface,
    surfaceContainerLow = LiquidLightSurfaceLow,
    surfaceContainer = LiquidLightSurfaceContainer,
    surfaceContainerHigh = LiquidLightSurfaceHigh,
    surfaceContainerHighest = LiquidLightSurfaceHighest,
    outline = LiquidLightOutline,
    outlineVariant = LiquidLightOutlineVariant,
    error = ErrorRoseLight,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD9),
    onErrorContainer = Color(0xFF41000B)
)

fun accentPreviewColor(preset: StudioAccentPreset): Color = when (preset) {
    StudioAccentPreset.AMBER -> SunYellowDark
    StudioAccentPreset.CORAL -> BloomCoralDark
    StudioAccentPreset.TEAL -> SageTealDark
    StudioAccentPreset.COBALT -> Color(0xFF5D9BFF)
    StudioAccentPreset.VIOLET -> Color(0xFFB388FF)
    StudioAccentPreset.CRIMSON -> Color(0xFFFF5978)
}

fun contrastOnAccent(accent: Color): Color =
    if (accent.luminance() > 0.42f) LiquidDarkBg else Color.White

internal fun applyAccentPreset(base: ColorScheme, preset: StudioAccentPreset, darkTheme: Boolean): ColorScheme {
    if (preset == StudioAccentPreset.AMBER) return base
    return if (darkTheme) {
        when (preset) {
            StudioAccentPreset.AMBER -> base
            StudioAccentPreset.CORAL -> base.copy(
                primary = BloomCoralDark,
                onPrimary = LiquidDarkBg,
                primaryContainer = BloomCoralDeep,
                onPrimaryContainer = BloomCoralSoft
            )
            StudioAccentPreset.TEAL -> base.copy(
                primary = SageTealDark,
                onPrimary = LiquidDarkBg,
                primaryContainer = SageTealDeep,
                onPrimaryContainer = SageTealSoft,
                secondary = BloomCoralDark,
                secondaryContainer = BloomCoralDeep,
                onSecondaryContainer = BloomCoralSoft
            )
            StudioAccentPreset.COBALT -> base.copy(
                primary = Color(0xFF69A6FF),
                onPrimary = LiquidDarkBg,
                primaryContainer = Color(0xFF142E57),
                onPrimaryContainer = Color(0xFFD4E5FF)
            )
            StudioAccentPreset.VIOLET -> base.copy(
                primary = Color(0xFFBD93FF),
                onPrimary = LiquidDarkBg,
                primaryContainer = Color(0xFF331C59),
                onPrimaryContainer = Color(0xFFEBD9FF)
            )
            StudioAccentPreset.CRIMSON -> base.copy(
                primary = Color(0xFFFF6684),
                onPrimary = LiquidDarkBg,
                primaryContainer = Color(0xFF4D1424),
                onPrimaryContainer = Color(0xFFFFD6DF)
            )
        }
    } else {
        when (preset) {
            StudioAccentPreset.AMBER -> base
            StudioAccentPreset.CORAL -> base.copy(
                primary = BloomCoralLight,
                onPrimary = Color.White,
                primaryContainer = BloomCoralContainerLight,
                onPrimaryContainer = BloomCoralOnContainerLight
            )
            StudioAccentPreset.TEAL -> base.copy(
                primary = SageTealLight,
                onPrimary = Color.White,
                primaryContainer = SageTealContainerLight,
                onPrimaryContainer = SageTealOnContainerLight
            )
            StudioAccentPreset.COBALT -> base.copy(
                primary = Color(0xFF1B5CD6),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDCE7FF),
                onPrimaryContainer = Color(0xFF0A2459)
            )
            StudioAccentPreset.VIOLET -> base.copy(
                primary = Color(0xFF6E35CC),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFEBDDFF),
                onPrimaryContainer = Color(0xFF2B0866)
            )
            StudioAccentPreset.CRIMSON -> base.copy(
                primary = Color(0xFFC2184B),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFD9E2),
                onPrimaryContainer = Color(0xFF47031A)
            )
        }
    }
}

fun buildSonicBloomShapes(cornerScale: Float = 1.0f): Shapes {
    val s = sanitizeCornerScale(cornerScale)
    return Shapes(
        small = RoundedCornerShape((12f * s).dp),
        medium = RoundedCornerShape((20f * s).dp),
        large = RoundedCornerShape((26f * s).dp),
        extraLarge = RoundedCornerShape((32f * s).dp)
    )
}

val SonicBloomShapes = buildSonicBloomShapes(1.0f)

@Composable
fun resolveIsDarkTheme(themeMode: ThemeMode): Boolean {
    return when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
}

internal fun applyAmoledDarkSurfaces(base: ColorScheme): ColorScheme = base.copy(
    background = Color.Black,
    surface = Color(0xFF060608),
    surfaceVariant = Color(0xFF101014),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0E),
    surfaceContainer = Color(0xFF111115),
    surfaceContainerHigh = Color(0xFF18181E),
    surfaceContainerHighest = Color(0xFF22222A),
    outline = Color(0xFF3E3E4A),
    outlineVariant = Color(0xFF1F1F26),
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onTertiary = Color.Black
)

internal fun applyHighContrast(base: ColorScheme, darkTheme: Boolean): ColorScheme =
    if (darkTheme) {
        base.copy(
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = Color(0xFFD6DCE8),
            outline = Color(0xFF8C96AA),
            outlineVariant = Color(0xFF525A6B)
        )
    } else {
        base.copy(
            onBackground = Color.Black,
            onSurface = Color.Black,
            onSurfaceVariant = Color(0xFF262A33),
            outline = Color(0xFF474C57),
            outlineVariant = Color(0xFF8A8F9B)
        )
    }

internal fun applyCustomHexAccents(
    base: ColorScheme,
    customPrimaryHex: String?,
    customSecondaryHex: String?,
    darkTheme: Boolean
): ColorScheme {
    var result = base
    com.example.ui.util.ThemeColorMath.parseComposeColorOrNull(customPrimaryHex)?.let { primary ->
        result = result.copy(
            primary = primary,
            onPrimary = com.example.ui.util.ThemeColorMath.idealOnAccent(primary),
            primaryContainer = com.example.ui.util.ThemeColorMath.deriveContainer(primary, darkTheme),
            onPrimaryContainer = com.example.ui.util.ThemeColorMath.deriveOnContainer(primary, darkTheme)
        )
    }
    com.example.ui.util.ThemeColorMath.parseComposeColorOrNull(customSecondaryHex)?.let { secondary ->
        result = result.copy(
            secondary = secondary,
            onSecondary = com.example.ui.util.ThemeColorMath.idealOnAccent(secondary),
            secondaryContainer = com.example.ui.util.ThemeColorMath.deriveContainer(secondary, darkTheme),
            onSecondaryContainer = com.example.ui.util.ThemeColorMath.deriveOnContainer(secondary, darkTheme)
        )
    }
    return result
}

internal fun resolveSonicBloomColorScheme(
    base: ColorScheme,
    darkTheme: Boolean,
    accentPreset: StudioAccentPreset,
    amoledBlack: Boolean,
    highContrast: Boolean,
    isMaterialYou: Boolean,
    customPrimaryHex: String? = null,
    customSecondaryHex: String? = null,
    fullPaletteOverrides: FullPaletteOverrides = FullPaletteOverrides(),
    iconTintMode: IconTintMode = IconTintMode.ADAPTIVE
): ColorScheme {
    val withAccent = if (isMaterialYou) base else applyAccentPreset(base, accentPreset, darkTheme)
    val withCustomHex = if (isMaterialYou) withAccent else applyCustomHexAccents(
        base = withAccent,
        customPrimaryHex = customPrimaryHex,
        customSecondaryHex = customSecondaryHex,
        darkTheme = darkTheme
    )
    val withAmoled = if (darkTheme && amoledBlack) {
        val amoled = applyAmoledDarkSurfaces(withCustomHex)
        amoled.copy(
            onPrimary = com.example.ui.util.ThemeColorMath.idealOnAccent(amoled.primary),
            onSecondary = com.example.ui.util.ThemeColorMath.idealOnAccent(amoled.secondary)
        )
    } else {
        withCustomHex
    }
    val withFullPalette = if (isMaterialYou) {
        withAmoled
    } else {
        PaletteHarmonyEngine.applyFullPaletteOverrides(
            base = withAmoled,
            overrides = fullPaletteOverrides,
            darkTheme = darkTheme,
            iconTintMode = iconTintMode
        )
    }
    return if (highContrast) applyHighContrast(withFullPalette, darkTheme) else withFullPalette
}

@Composable
fun SonicBloomTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useMaterialYou: Boolean = false,
    accentPreset: StudioAccentPreset = StudioAccentPreset.AMBER,
    customPrimaryHex: String? = null,
    customSecondaryHex: String? = null,
    fullPaletteOverrides: FullPaletteOverrides = FullPaletteOverrides(),
    iconTintMode: IconTintMode = IconTintMode.ADAPTIVE,
    amoledBlack: Boolean = false,
    highContrast: Boolean = false,
    fontPreset: AppFontPreset = AppFontPreset.STUDIO_SYNE,
    uiTextScale: Float = 1.0f,
    cornerScale: Float = 1.0f,
    fontWeightBias: FontWeightBias = FontWeightBias.REGULAR,
    letterSpacingSp: Float = 0f,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isMaterialYouActive = useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val base = if (isMaterialYouActive) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) SonicBloomDarkScheme else SonicBloomLightScheme
    }
    val colorScheme = resolveSonicBloomColorScheme(
        base = base,
        darkTheme = darkTheme,
        accentPreset = accentPreset,
        amoledBlack = amoledBlack,
        highContrast = highContrast,
        isMaterialYou = isMaterialYouActive,
        customPrimaryHex = customPrimaryHex,
        customSecondaryHex = customSecondaryHex,
        fullPaletteOverrides = fullPaletteOverrides,
        iconTintMode = iconTintMode
    )
    val typography = remember(fontPreset, uiTextScale, fontWeightBias, letterSpacingSp) {
        buildSonicBloomTypography(
            preset = fontPreset,
            scale = uiTextScale,
            weightBias = fontWeightBias,
            letterSpacingSp = letterSpacingSp
        )
    }
    val shapes = remember(cornerScale) {
        buildSonicBloomShapes(cornerScale = cornerScale)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = shapes,
        content = content
    )
}
