package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.data.model.BackgroundStyle
import com.example.data.model.GradientStyleConfig
import com.example.data.model.sanitizeAmbientSoftness
import com.example.ui.util.ThemeColorMath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders the app-wide ambient backdrop matching the user's chosen BackgroundStyle,
 * ambient softness, or custom multi-stop GradientStyleConfig.
 */
@Composable
fun StudioBackgroundLayer(
    backgroundStyle: BackgroundStyle,
    ambientSoftness: Float,
    isDark: Boolean,
    isAmoled: Boolean,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    gradientStyle: GradientStyleConfig = GradientStyleConfig()
) {
    val bgBase = if (isDark && isAmoled) Color.Black else MaterialTheme.colorScheme.background
    val softness = sanitizeAmbientSoftness(ambientSoftness)
    val baseAlpha = when {
        isDark && isAmoled -> 0.14f
        isDark -> 0.22f
        else -> 0.18f
    } * (0.25f + softness * 0.95f)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = bgBase)
        if (gradientStyle.enabled) {
            val rad = gradientStyle.angleDegrees * (PI / 180.0)
            val dx = cos(rad).toFloat()
            val dy = sin(rad).toFloat()
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val halfSpan = size.maxDimension * 0.65f
            val c1 = ThemeColorMath.parseComposeColorOrNull(gradientStyle.stop1Hex) ?: accentColor
            val c2 = ThemeColorMath.parseComposeColorOrNull(gradientStyle.stop2Hex) ?: bgBase
            val c3 = ThemeColorMath.parseComposeColorOrNull(gradientStyle.stop3Hex) ?: secondaryColor
            val stops = if (gradientStyle.useThreeStops) listOf(c1, c2, c3) else listOf(c1, c2)
            drawRect(
                brush = Brush.linearGradient(
                    colors = stops.map { it.copy(alpha = (0.35f + gradientStyle.softness * 0.55f).coerceIn(0.15f, 0.95f)) },
                    start = Offset(cx - dx * halfSpan, cy - dy * halfSpan),
                    end = Offset(cx + dx * halfSpan, cy + dy * halfSpan)
                )
            )
            return@Canvas
        }
        if (backgroundStyle == BackgroundStyle.SOLID || baseAlpha <= 0.01f) {
            return@Canvas
        }
        when (backgroundStyle) {
            BackgroundStyle.AURA -> {
                val topRadius = size.maxDimension * (0.55f + softness * 0.45f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = baseAlpha.coerceIn(0f, 0.34f)),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.08f),
                        radius = topRadius
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.08f),
                    radius = topRadius
                )
                val botRadius = size.maxDimension * (0.48f + softness * 0.35f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryColor.copy(alpha = (baseAlpha * 0.55f).coerceIn(0f, 0.20f)),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.72f),
                        radius = botRadius
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.72f),
                    radius = botRadius
                )
            }
            BackgroundStyle.MESH -> {
                val meshCenters = listOf(
                    Triple(Offset(size.width * 0.12f, size.height * 0.14f), accentColor, 1.0f),
                    Triple(Offset(size.width * 0.86f, size.height * 0.18f), secondaryColor, 0.72f),
                    Triple(Offset(size.width * 0.22f, size.height * 0.62f), secondaryColor, 0.56f),
                    Triple(Offset(size.width * 0.82f, size.height * 0.84f), accentColor, 0.78f)
                )
                val r = size.maxDimension * (0.46f + softness * 0.36f)
                meshCenters.forEach { (center, color, weight) ->
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                color.copy(alpha = (baseAlpha * weight).coerceIn(0f, 0.30f)),
                                Color.Transparent
                            ),
                            center = center,
                            radius = r
                        ),
                        center = center,
                        radius = r
                    )
                }
            }
            BackgroundStyle.GRADIENT -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = (baseAlpha * 0.92f).coerceIn(0f, 0.28f)),
                            bgBase,
                            secondaryColor.copy(alpha = (baseAlpha * 0.45f).coerceIn(0f, 0.16f))
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
            }
            BackgroundStyle.SOLID -> Unit
        }
    }
}
