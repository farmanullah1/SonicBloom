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
import com.example.data.model.HomeCardDensity
import com.example.data.model.StudioAccentPreset
import com.example.data.model.ThemeMode

val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHomeCardDensity = staticCompositionLocalOf { HomeCardDensity.BALANCED }

private val SonicBloomDarkScheme = darkColorScheme(
    primary = BloomCoralDark,
    onPrimary = ObsidianNight,
    primaryContainer = BloomCoralDeep,
    onPrimaryContainer = BloomCoralSoft,
    secondary = SageTealDark,
    onSecondary = ObsidianNight,
    secondaryContainer = SageTealDeep,
    onSecondaryContainer = SageTealSoft,
    tertiary = AmberGoldDark,
    onTertiary = ObsidianNight,
    background = ObsidianNight,
    onBackground = AlabasterText,
    surface = SlateSurface,
    onSurface = AlabasterText,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = SlateHighlight,
    surfaceContainerHighest = Color(0xFF2E374A),
    outline = SubtleOutlineDark,
    outlineVariant = Color(0xFF232B3A),
    error = ErrorRoseDark,
    onError = ObsidianNight,
    errorContainer = Color(0xFF4D1622),
    onErrorContainer = Color(0xFFFFD9DF)
)

private val SonicBloomLightScheme = lightColorScheme(
    primary = BloomCoralLight,
    onPrimary = Color.White,
    primaryContainer = BloomCoralContainerLight,
    onPrimaryContainer = BloomCoralOnContainerLight,
    secondary = SageTealLight,
    onSecondary = Color.White,
    secondaryContainer = SageTealContainerLight,
    onSecondaryContainer = SageTealOnContainerLight,
    tertiary = AmberGoldLight,
    onTertiary = Color.White,
    background = AlabasterDay,
    onBackground = InkBlack,
    surface = PaperSurface,
    onSurface = InkBlack,
    surfaceVariant = StoneSurfaceContainer,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = StoneSurfaceLow,
    surfaceContainer = StoneSurfaceContainer,
    surfaceContainerHigh = StoneSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD4CFC4),
    outline = SubtleOutlineLight,
    outlineVariant = Color(0xFFE3DFD6),
    error = ErrorRoseLight,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD9),
    onErrorContainer = Color(0xFF41000B)
)

fun accentPreviewColor(preset: StudioAccentPreset): Color = when (preset) {
    StudioAccentPreset.CORAL -> BloomCoralDark
    StudioAccentPreset.TEAL -> SageTealDark
    StudioAccentPreset.AMBER -> AmberGoldDark
    StudioAccentPreset.COBALT -> Color(0xFF5D9BFF)
    StudioAccentPreset.VIOLET -> Color(0xFFB388FF)
    StudioAccentPreset.CRIMSON -> Color(0xFFFF5978)
}

fun contrastOnAccent(accent: Color): Color =
    if (accent.luminance() > 0.45f) ObsidianNight else AlabasterText

internal fun applyAccentPreset(base: ColorScheme, preset: StudioAccentPreset, darkTheme: Boolean): ColorScheme {
    if (preset == StudioAccentPreset.CORAL) return base
    return if (darkTheme) {
        when (preset) {
            StudioAccentPreset.CORAL -> base
            StudioAccentPreset.TEAL -> base.copy(
                primary = SageTealDark,
                onPrimary = ObsidianNight,
                primaryContainer = SageTealDeep,
                onPrimaryContainer = SageTealSoft,
                secondary = BloomCoralDark,
                secondaryContainer = BloomCoralDeep,
                onSecondaryContainer = BloomCoralSoft
            )
            StudioAccentPreset.AMBER -> base.copy(
                primary = Color(0xFFFFCA52),
                onPrimary = ObsidianNight,
                primaryContainer = Color(0xFF45310A),
                onPrimaryContainer = Color(0xFFFFE7A6)
            )
            StudioAccentPreset.COBALT -> base.copy(
                primary = Color(0xFF69A6FF),
                onPrimary = ObsidianNight,
                primaryContainer = Color(0xFF142E57),
                onPrimaryContainer = Color(0xFFD4E5FF)
            )
            StudioAccentPreset.VIOLET -> base.copy(
                primary = Color(0xFFBD93FF),
                onPrimary = ObsidianNight,
                primaryContainer = Color(0xFF331C59),
                onPrimaryContainer = Color(0xFFEBD9FF)
            )
            StudioAccentPreset.CRIMSON -> base.copy(
                primary = Color(0xFFFF6684),
                onPrimary = ObsidianNight,
                primaryContainer = Color(0xFF4D1424),
                onPrimaryContainer = Color(0xFFFFD6DF)
            )
        }
    } else {
        when (preset) {
            StudioAccentPreset.CORAL -> base
            StudioAccentPreset.TEAL -> base.copy(
                primary = SageTealLight,
                onPrimary = Color.White,
                primaryContainer = SageTealContainerLight,
                onPrimaryContainer = SageTealOnContainerLight
            )
            StudioAccentPreset.AMBER -> base.copy(
                primary = Color(0xFF9C6400),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE7BA),
                onPrimaryContainer = Color(0xFF3D2400)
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

val SonicBloomShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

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

internal fun resolveSonicBloomColorScheme(
    base: ColorScheme,
    darkTheme: Boolean,
    accentPreset: StudioAccentPreset,
    amoledBlack: Boolean,
    highContrast: Boolean,
    isMaterialYou: Boolean
): ColorScheme {
    val withAccent = if (isMaterialYou) base else applyAccentPreset(base, accentPreset, darkTheme)
    val withAmoled = if (darkTheme && amoledBlack) applyAmoledDarkSurfaces(withAccent) else withAccent
    return if (highContrast) applyHighContrast(withAmoled, darkTheme) else withAmoled
}

@Composable
fun SonicBloomTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useMaterialYou: Boolean = false,
    accentPreset: StudioAccentPreset = StudioAccentPreset.CORAL,
    amoledBlack: Boolean = false,
    highContrast: Boolean = false,
    fontPreset: AppFontPreset = AppFontPreset.STUDIO_SYNE,
    uiTextScale: Float = 1.0f,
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
        isMaterialYou = isMaterialYouActive
    )
    val typography = remember(fontPreset, uiTextScale) {
        buildSonicBloomTypography(preset = fontPreset, scale = uiTextScale)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = SonicBloomShapes,
        content = content
    )
}
