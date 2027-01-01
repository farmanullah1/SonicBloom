package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ArtworkBorderStyle
import com.example.data.model.ArtworkStageMode
import com.example.data.model.AudioMeterSnapshot
import com.example.data.model.VinylLabelStyle
import com.example.ui.theme.LocalCustomizations
import com.example.ui.theme.LocalReduceMotion
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArtworkStageSwitcher(
    selectedMode: ArtworkStageMode,
    onSelectMode: (ArtworkStageMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val items = listOf(
        ArtworkStageMode.COVER to stringResource(R.string.stage_mode_cover),
        ArtworkStageMode.VINYL to stringResource(R.string.stage_mode_vinyl),
        ArtworkStageMode.SPECTRUM to stringResource(R.string.stage_mode_spectrum)
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        items.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = selectedMode == mode,
                onClick = { onSelectMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = items.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.90f else 0.96f),
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    inactiveContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.54f else 0.72f),
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("np_stage_mode_${mode.name}")
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SpinningVinylDiscStage(
    albumArtUri: String?,
    isPlaying: Boolean,
    accentColor: Color,
    stageSize: Dp,
    artSize: Dp,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val custom = LocalCustomizations.current
    val rotation = remember { Animatable(0f) }
    val spinDurationMs = custom.vinylSpinSpeed.rotationDurationMs
    LaunchedEffect(isPlaying, reduceMotion, spinDurationMs) {
        if (reduceMotion) return@LaunchedEffect
        while (isActive && isPlaying) {
            val target = rotation.value + 360f
            rotation.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = spinDurationMs, easing = LinearEasing)
            )
            if (rotation.value >= 360f) {
                rotation.snapTo(rotation.value % 360f)
            }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val discOuterMetal = if (isDark) Color(0xFF3A414E) else Color(0xFF8C94A1)
    val discOuterDark = if (isDark) Color(0xFF141820) else Color(0xFF2B303A)
    val vinylBase = Color(0xFF12141A)
    val vinylDeep = Color(0xFF0A0B0F)
    val grooveHighlight = Color.White.copy(alpha = if (isDark) 0.085f else 0.11f)
    val spindleOuter = if (isDark) Color(0xFFD5DAE2) else Color(0xFFECEFF4)
    val armMetal = if (isDark) Color(0xFFCFD6E2) else Color(0xFF565E6B)
    val armShadow = Color.Black.copy(alpha = 0.42f)

    Box(
        modifier = modifier
            .size(stageSize)
            .testTag("np_vinyl_stage"),
        contentAlignment = Alignment.Center
    ) {
        // Stationary grounded platter shadow and subtle accent underglow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.485f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isPlaying) 0.28f else 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = if (isDark) 0.62f else 0.28f),
                        Color.Transparent
                    ),
                    center = Offset(center.x, center.y + 8f),
                    radius = maxR * 1.06f
                ),
                radius = maxR * 1.06f,
                center = Offset(center.x, center.y + 8f)
            )
            // Machined brushed-aluminum platter rim
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        discOuterDark,
                        discOuterMetal,
                        discOuterDark,
                        discOuterMetal.copy(alpha = 0.8f),
                        discOuterDark
                    ),
                    center = center
                ),
                radius = maxR,
                center = center
            )
            // Recessed groove ring between platter and record
            drawCircle(
                color = Color.Black.copy(alpha = 0.72f),
                radius = maxR - 4.5f,
                center = center,
                style = Stroke(width = 3f)
            )
            if (custom.artworkBorderStyle != ArtworkBorderStyle.NONE) {
                val rimStroke = when (custom.artworkBorderStyle) {
                    ArtworkBorderStyle.ACCENT_RING -> 3.6f
                    ArtworkBorderStyle.GLASS_RIM -> 2.0f
                    ArtworkBorderStyle.HAIRLINE -> 1.0f
                    ArtworkBorderStyle.NONE -> 0f
                }
                val rimAlpha = when (custom.artworkBorderStyle) {
                    ArtworkBorderStyle.ACCENT_RING -> if (isPlaying) 0.90f else 0.55f
                    ArtworkBorderStyle.GLASS_RIM -> if (isPlaying) 0.52f else 0.20f
                    ArtworkBorderStyle.HAIRLINE -> 0.26f
                    ArtworkBorderStyle.NONE -> 0f
                }
                drawCircle(
                    color = accentColor.copy(alpha = rimAlpha),
                    radius = maxR - 1.5f,
                    center = center,
                    style = Stroke(width = rimStroke)
                )
            }
        }

        // Spinning vinyl record
        Box(
            modifier = Modifier
                .size(stageSize * 0.90f)
                .graphicsLayer { rotationZ = rotation.value },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f

                // Matte vinyl body
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(vinylBase, vinylDeep, vinylBase, vinylDeep),
                        center = center,
                        radius = maxR
                    ),
                    radius = maxR,
                    center = center
                )

                // Anisotropic dual specular light wedge arcs across record grooves
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent,
                            Color.Transparent,
                            Color.White.copy(alpha = 0.11f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(center.x - maxR, center.y - maxR),
                    size = Size(maxR * 2f, maxR * 2f)
                )

                // Dense concentric micro-grooves
                for (step in 1..14) {
                    val frac = 0.44f + step * 0.038f
                    val r = maxR * frac
                    if (r < maxR - 5f) {
                        val isTrackGap = step == 5 || step == 10
                        drawCircle(
                            color = if (isTrackGap) Color.Black.copy(alpha = 0.55f) else grooveHighlight,
                            radius = r,
                            center = center,
                            style = Stroke(width = if (isTrackGap) 2.2f else 0.9f)
                        )
                    }
                }

                // Subtle recessed run-out rim around center artwork label
                val labelRimR = maxR * 0.415f
                drawCircle(
                    color = accentColor.copy(alpha = if (isPlaying) 0.55f else 0.25f),
                    radius = labelRimR,
                    center = center,
                    style = Stroke(width = 2.2f)
                )
            }

            when (custom.vinylLabelStyle) {
                VinylLabelStyle.ARTWORK -> {
                    TrackArtwork(
                        albumArtUri = albumArtUri,
                        size = artSize * 0.56f,
                        shape = CircleShape,
                        modifier = Modifier.shadow(6.dp, CircleShape)
                    )
                }
                VinylLabelStyle.MINIMAL_COLOR -> {
                    Box(
                        modifier = Modifier
                            .size(artSize * 0.56f)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(accentColor, accentColor.copy(alpha = 0.65f))
                                )
                            )
                    )
                }
                VinylLabelStyle.CLASSIC_RING -> {
                    Box(
                        modifier = Modifier
                            .size(artSize * 0.56f)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color(0xFF1F2229))
                            .border(4.dp, accentColor.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(artSize * 0.36f)
                                .clip(CircleShape)
                                .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        )
                    }
                }
            }

            // Machined spindle cap
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White, spindleOuter, Color(0xFF47505E))
                        )
                    )
                    .border(1.5.dp, accentColor.copy(alpha = 0.85f), CircleShape)
            )
        }

        // Articulated S-shaped studio tonearm with counterweight, gimbal pivot, headshell, and stylus glow
        val tonearmAngle by animateFloatAsState(
            targetValue = if (isPlaying) 24f else 4f,
            animationSpec = if (reduceMotion) {
                snap()
            } else if (isPlaying) {
                spring(dampingRatio = 0.72f, stiffness = 220f)
            } else {
                tween(durationMillis = 360)
            },
            label = "vinyl_tonearm"
        )
        val tonearmLift by animateFloatAsState(
            targetValue = if (isPlaying) 0f else 1f,
            animationSpec = if (reduceMotion) snap() else tween(durationMillis = 280),
            label = "vinyl_tonearm_lift"
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.86f, size.height * 0.14f)
            val baseRad = Math.toRadians((110f + tonearmAngle).toDouble())
            val backRad = baseRad + Math.PI
            val minDim = size.minDimension

            fun offsetFrom(origin: Offset, angleRad: Double, dist: Float): Offset = Offset(
                x = origin.x + (cos(angleRad) * dist).toFloat(),
                y = origin.y + (sin(angleRad) * dist).toFloat()
            )

            val counterEnd = offsetFrom(pivot, backRad, minDim * 0.085f)
            val elbow = offsetFrom(pivot, baseRad + 0.06, minDim * 0.20f)
            val neck = offsetFrom(pivot, baseRad - 0.05, minDim * 0.34f)
            val headshellTip = offsetFrom(neck, baseRad + 0.22, minDim * 0.055f)

            val armPath = Path().apply {
                moveTo(counterEnd.x, counterEnd.y)
                lineTo(pivot.x, pivot.y)
                cubicTo(
                    elbow.x, elbow.y,
                    neck.x - (neck.x - elbow.x) * 0.18f, neck.y - (neck.y - elbow.y) * 0.25f,
                    neck.x, neck.y
                )
                lineTo(headshellTip.x, headshellTip.y)
            }

            // Grounded shadow beneath arm (spreads further when arm is lifted)
            val shadowPath = Path().apply {
                addPath(armPath, offset = Offset(3f + tonearmLift * 4f, 4f + tonearmLift * 6f))
            }
            drawPath(
                path = shadowPath,
                color = armShadow.copy(alpha = (0.44f - tonearmLift * 0.14f).coerceAtLeast(0.18f)),
                style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Brushed metallic arm tube
            drawPath(
                path = armPath,
                color = armMetal,
                style = Stroke(width = 5.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Counterweight cylinder
            drawCircle(
                color = discOuterDark,
                radius = minDim * 0.036f,
                center = counterEnd
            )
            drawCircle(
                color = armMetal.copy(alpha = 0.7f),
                radius = minDim * 0.036f,
                center = counterEnd,
                style = Stroke(width = 1.6f)
            )

            // Headshell + glowing stylus indicator
            drawLine(
                color = accentColor.copy(alpha = 0.9f),
                start = neck,
                end = headshellTip,
                strokeWidth = 7.5f,
                cap = StrokeCap.Round
            )
            if (isPlaying) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.40f),
                    radius = 9f,
                    center = headshellTip
                )
            }
            drawCircle(
                color = Color.White,
                radius = 2.6f,
                center = headshellTip
            )

            // Gimbal pivot base housing
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = minDim * 0.068f,
                center = Offset(pivot.x + 2f, pivot.y + 3f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(discOuterMetal, discOuterDark),
                    center = Offset(pivot.x - 3f, pivot.y - 3f),
                    radius = minDim * 0.07f
                ),
                radius = minDim * 0.062f,
                center = pivot
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.72f),
                radius = minDim * 0.022f,
                center = pivot
            )
        }
    }
}

