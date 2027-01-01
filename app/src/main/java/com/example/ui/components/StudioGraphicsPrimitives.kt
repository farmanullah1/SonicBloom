package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class CategoryArtType {
    ARTIST,
    GENRE,
    FOLDER
}

/**
 * Adds a sleek Apple Liquid Glass vertical gradient hairline border with a crisp
 * top-edge specular rim highlight and subtle bottom refraction edge.
 */
fun Modifier.studioGlassBorder(
    shape: Shape,
    isDark: Boolean,
    highlightColor: Color = Color.White,
    accentRimAlpha: Float = 0f,
    accentColor: Color = highlightColor,
    strokeWidth: Dp = 1.dp
): Modifier {
    val topAlpha = if (isDark) 0.28f else 0.78f
    val midAlpha = if (isDark) 0.08f else 0.16f
    val bottomAlpha = if (isDark) 0.14f else 0.26f
    val topColor = if (accentRimAlpha > 0f) {
        accentColor.copy(alpha = (accentRimAlpha + 0.16f).coerceIn(0f, 0.72f))
    } else {
        highlightColor.copy(alpha = topAlpha)
    }
    val midColor = if (accentRimAlpha > 0f) {
        accentColor.copy(alpha = (accentRimAlpha * 0.42f).coerceIn(0f, 0.36f))
    } else {
        (if (isDark) Color.White else Color(0xFF1A1A22)).copy(alpha = midAlpha)
    }
    val bottomColor = if (accentRimAlpha > 0f) {
        highlightColor.copy(alpha = if (isDark) 0.10f else 0.40f)
    } else {
        (if (isDark) Color.White else Color.Black).copy(alpha = if (isDark) bottomAlpha else 0.06f)
    }
    if (strokeWidth <= 0.dp) return this
    return this.border(
        width = strokeWidth,
        brush = Brush.verticalGradient(
            colors = listOf(topColor, midColor, bottomColor)
        ),
        shape = shape
    )
}

/**
 * Applies an Apple Liquid Glass translucent frosted surface with an overhead
 * optical sheen gradient and crisp specular hairline rim. Safe for high-FPS
 * scrolling lists because it avoids expensive per-item RenderEffect blurs.
 */
fun Modifier.liquidGlassSurface(
    shape: Shape,
    isDark: Boolean,
    baseColor: Color,
    surfaceAlpha: Float = if (isDark) 0.74f else 0.80f,
    accentColor: Color = Color.Transparent,
    accentRimAlpha: Float = 0f,
    strokeWidth: Dp = 1.dp,
    glassIntensity: Float = 0.78f
): Modifier {
    val intensityRatio = (glassIntensity.coerceIn(0.35f, 1.0f) / 0.78f).coerceIn(0.45f, 1.28f)
    val topSheen = if (isDark) {
        Color.White.copy(alpha = (0.09f * intensityRatio).coerceIn(0.02f, 0.16f))
    } else {
        Color.White.copy(alpha = (0.62f * intensityRatio).coerceIn(0.20f, 0.84f))
    }
    val midSheen = if (isDark) {
        Color.White.copy(alpha = (0.02f * intensityRatio).coerceIn(0f, 0.06f))
    } else {
        Color.White.copy(alpha = (0.18f * intensityRatio).coerceIn(0.05f, 0.34f))
    }
    val botSheen = if (isDark) {
        Color.Black.copy(alpha = (0.14f * intensityRatio).coerceIn(0.04f, 0.24f))
    } else {
        Color(0xFF111114).copy(alpha = (0.025f * intensityRatio).coerceIn(0.01f, 0.06f))
    }
    val effectiveAlpha = (surfaceAlpha * (0.68f + 0.32f * (glassIntensity.coerceIn(0.35f, 1.0f)))).coerceIn(0.22f, 0.98f)
    return this
        .clip(shape)
        .background(baseColor.copy(alpha = effectiveAlpha))
        .drawBehind {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(topSheen, midSheen, botSheen)
                )
            )
            if (accentColor != Color.Transparent && accentRimAlpha > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = (accentRimAlpha * 0.35f).coerceIn(0f, 0.18f)),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.2f, 0f),
                        radius = size.maxDimension * 0.75f
                    ),
                    center = Offset(size.width * 0.2f, 0f),
                    radius = size.maxDimension * 0.75f
                )
            }
        }
        .studioGlassBorder(
            shape = shape,
            isDark = isDark,
            accentColor = if (accentColor != Color.Transparent) accentColor else Color.White,
            accentRimAlpha = accentRimAlpha,
            strokeWidth = strokeWidth
        )
}

/**
 * Styles a container as a recessed brushed-hardware display panel with a faint
 * inner top bevel shadow and optional subtle corner ambient glow.
 */
fun Modifier.studioRecessedPanel(
    shape: Shape,
    baseColor: Color,
    isDark: Boolean,
    accentGlow: Color = Color.Transparent,
    glowAlpha: Float = 0f,
    borderColor: Color = Color.Transparent
): Modifier = this
    .clip(shape)
    .background(baseColor)
    .drawWithContent {
        if (glowAlpha > 0f && accentGlow != Color.Transparent) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentGlow.copy(alpha = glowAlpha.coerceIn(0f, 0.32f)),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.86f, size.height * 0.12f),
                    radius = size.maxDimension * 0.72f
                ),
                center = Offset(size.width * 0.86f, size.height * 0.12f),
                radius = size.maxDimension * 0.72f
            )
        }
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = if (isDark) 0.22f else 0.05f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = (size.height * 0.18f).coerceAtLeast(10f)
            )
        )
    }
    .then(
        if (borderColor != Color.Transparent) {
            Modifier.border(1.dp, borderColor, shape)
        } else {
            Modifier.studioGlassBorder(shape = shape, isDark = isDark)
        }
    )
