package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppFontPreset

val SyneFontFamily = FontFamily(
    Font(R.font.syne, FontWeight.Normal),
    Font(R.font.syne, FontWeight.SemiBold),
    Font(R.font.syne, FontWeight.Bold)
)

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val LoraFontFamily = FontFamily(
    Font(R.font.lora, FontWeight.Normal),
    Font(R.font.lora, FontWeight.Medium),
    Font(R.font.lora, FontWeight.SemiBold),
    Font(R.font.lora, FontWeight.Bold)
)

internal fun fontPairForPreset(preset: AppFontPreset): Triple<FontFamily, FontFamily, FontFamily> =
    when (preset) {
        AppFontPreset.STUDIO_SYNE -> Triple(SyneFontFamily, PlusJakartaSansFamily, JetBrainsMonoFamily)
        AppFontPreset.MODERN_CLEAN -> Triple(InterFontFamily, InterFontFamily, JetBrainsMonoFamily)
        AppFontPreset.EDITORIAL_SERIF -> Triple(LoraFontFamily, InterFontFamily, JetBrainsMonoFamily)
        AppFontPreset.MONO_TECH -> Triple(JetBrainsMonoFamily, InterFontFamily, JetBrainsMonoFamily)
    }

fun buildSonicBloomTypography(
    preset: AppFontPreset = AppFontPreset.STUDIO_SYNE,
    scale: Float = 1.0f
): Typography {
    val safeScale = scale.takeIf { it.isFinite() }?.coerceIn(0.9f, 1.2f) ?: 1.0f
    val (displayFamily, bodyFamily, monoFamily) = fontPairForPreset(preset)
    val monoTrackingAdjust = if (preset == AppFontPreset.MONO_TECH) (-0.4f) else 0f

    return Typography(
        displayLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (36f * safeScale).sp,
            lineHeight = (42f * safeScale).sp,
            letterSpacing = (-0.5f + monoTrackingAdjust).sp
        ),
        displayMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (30f * safeScale).sp,
            lineHeight = (36f * safeScale).sp,
            letterSpacing = (-0.4f + monoTrackingAdjust).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * safeScale).sp,
            lineHeight = (34f * safeScale).sp,
            letterSpacing = (-0.3f + monoTrackingAdjust).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22f * safeScale).sp,
            lineHeight = (28f * safeScale).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (19f * safeScale).sp,
            lineHeight = (25f * safeScale).sp
        ),
        titleLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (19f * safeScale).sp,
            lineHeight = (25f * safeScale).sp
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * safeScale).sp,
            lineHeight = (22f * safeScale).sp,
            letterSpacing = 0.1.sp
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * safeScale).sp,
            lineHeight = (20f * safeScale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * safeScale).sp,
            lineHeight = (22f * safeScale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13f * safeScale).sp,
            lineHeight = (19f * safeScale).sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * safeScale).sp,
            lineHeight = (16f * safeScale).sp
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13f * safeScale).sp,
            lineHeight = (18f * safeScale).sp,
            letterSpacing = 0.2.sp,
            fontFeatureSettings = "tnum"
        ),
        labelMedium = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * safeScale).sp,
            lineHeight = (15f * safeScale).sp,
            letterSpacing = 0.4.sp,
            fontFeatureSettings = "tnum"
        ),
        labelSmall = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (10f * safeScale).sp,
            lineHeight = (14f * safeScale).sp,
            letterSpacing = 0.5.sp,
            fontFeatureSettings = "tnum"
        )
    )
}

val SonicBloomTypography = buildSonicBloomTypography()
