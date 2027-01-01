package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppFontPreset
import com.example.data.model.FontWeightBias
import com.example.data.model.sanitizeLetterSpacingSp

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

private fun shiftWeight(base: FontWeight, bias: FontWeightBias): FontWeight =
    FontWeight((base.weight + bias.delta).coerceIn(300, 800))

fun buildSonicBloomTypography(
    preset: AppFontPreset = AppFontPreset.STUDIO_SYNE,
    scale: Float = 1.0f,
    weightBias: FontWeightBias = FontWeightBias.REGULAR,
    letterSpacingSp: Float = 0f
): Typography {
    val safeScale = scale.takeIf { it.isFinite() }?.coerceIn(0.9f, 1.2f) ?: 1.0f
    val safeSpacing = sanitizeLetterSpacingSp(letterSpacingSp)
    val (displayFamily, bodyFamily, monoFamily) = fontPairForPreset(preset)
    val monoTrackingAdjust = if (preset == AppFontPreset.MONO_TECH) (-0.4f) else 0f

    return Typography(
        displayLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = shiftWeight(FontWeight.Bold, weightBias),
            fontSize = (36f * safeScale).sp,
            lineHeight = (42f * safeScale).sp,
            letterSpacing = (-0.5f + monoTrackingAdjust + safeSpacing).sp
        ),
        displayMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = shiftWeight(FontWeight.Bold, weightBias),
            fontSize = (30f * safeScale).sp,
            lineHeight = (36f * safeScale).sp,
            letterSpacing = (-0.4f + monoTrackingAdjust + safeSpacing).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = shiftWeight(FontWeight.Bold, weightBias),
            fontSize = (28f * safeScale).sp,
            lineHeight = (34f * safeScale).sp,
            letterSpacing = (-0.3f + monoTrackingAdjust + safeSpacing).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = shiftWeight(FontWeight.SemiBold, weightBias),
            fontSize = (22f * safeScale).sp,
            lineHeight = (28f * safeScale).sp,
            letterSpacing = safeSpacing.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = shiftWeight(FontWeight.SemiBold, weightBias),
            fontSize = (19f * safeScale).sp,
            lineHeight = (25f * safeScale).sp,
            letterSpacing = safeSpacing.sp
        ),
        titleLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = shiftWeight(FontWeight.Bold, weightBias),
            fontSize = (19f * safeScale).sp,
            lineHeight = (25f * safeScale).sp,
            letterSpacing = safeSpacing.sp
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = shiftWeight(FontWeight.SemiBold, weightBias),
            fontSize = (16f * safeScale).sp,
            lineHeight = (22f * safeScale).sp,
            letterSpacing = (0.1f + safeSpacing).sp
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = shiftWeight(FontWeight.SemiBold, weightBias),
            fontSize = (14f * safeScale).sp,
            lineHeight = (20f * safeScale).sp,
            letterSpacing = safeSpacing.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = shiftWeight(FontWeight.Normal, weightBias),
            fontSize = (15f * safeScale).sp,
            lineHeight = (22f * safeScale).sp,
            letterSpacing = safeSpacing.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = shiftWeight(FontWeight.Normal, weightBias),
            fontSize = (13f * safeScale).sp,
            lineHeight = (19f * safeScale).sp,
            letterSpacing = safeSpacing.sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = shiftWeight(FontWeight.Normal, weightBias),
            fontSize = (12f * safeScale).sp,
            lineHeight = (16f * safeScale).sp,
            letterSpacing = safeSpacing.sp
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = shiftWeight(FontWeight.SemiBold, weightBias),
            fontSize = (13f * safeScale).sp,
            lineHeight = (18f * safeScale).sp,
            letterSpacing = (0.2f + safeSpacing).sp,
            fontFeatureSettings = "tnum"
        ),
        labelMedium = TextStyle(
            fontFamily = monoFamily,
            fontWeight = shiftWeight(FontWeight.Medium, weightBias),
            fontSize = (11f * safeScale).sp,
            lineHeight = (15f * safeScale).sp,
            letterSpacing = (0.4f + safeSpacing).sp,
            fontFeatureSettings = "tnum"
        ),
        labelSmall = TextStyle(
            fontFamily = monoFamily,
            fontWeight = shiftWeight(FontWeight.Normal, weightBias),
            fontSize = (10f * safeScale).sp,
            lineHeight = (14f * safeScale).sp,
            letterSpacing = (0.5f + safeSpacing).sp,
            fontFeatureSettings = "tnum"
        )
    )
}

val SonicBloomTypography = buildSonicBloomTypography()
