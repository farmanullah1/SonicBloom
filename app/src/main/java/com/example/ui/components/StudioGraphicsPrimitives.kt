package com.example.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.SmartPlaylistType
import com.example.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    strokeWidth: Dp = 1.dp
): Modifier {
    val topSheen = if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.62f)
    val midSheen = if (isDark) Color.White.copy(alpha = 0.02f) else Color.White.copy(alpha = 0.18f)
    val botSheen = if (isDark) Color.Black.copy(alpha = 0.14f) else Color(0xFF111114).copy(alpha = 0.025f)
    return this
        .clip(shape)
        .background(baseColor.copy(alpha = surfaceAlpha.coerceIn(0f, 1f)))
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
        // Faint recessed inner top sheen / edge shading
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    (if (isDark) Color.Black else Color.Black).copy(alpha = if (isDark) 0.22f else 0.05f),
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

/**
 * Category artwork tile for Artists, Genres, and Folders with bespoke hardware
 * fallback illustrations instead of the generic album vinyl placeholder.
 */
@Composable
fun CategoryArtwork(
    artUri: String?,
    categoryType: CategoryArtType,
    name: String,
    size: Dp,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fallbackRes = when (categoryType) {
        CategoryArtType.ARTIST -> R.drawable.img_placeholder_artist
        CategoryArtType.GENRE -> R.drawable.img_placeholder_genre
        CategoryArtType.FOLDER -> R.drawable.img_placeholder_folder
    }
    val rimColor = when (categoryType) {
        CategoryArtType.ARTIST -> MaterialTheme.colorScheme.primary
        CategoryArtType.GENRE -> MaterialTheme.colorScheme.secondary
        CategoryArtType.FOLDER -> MaterialTheme.colorScheme.tertiary
    }
    val descLabel = when (categoryType) {
        CategoryArtType.ARTIST -> "$name artist artwork"
        CategoryArtType.GENRE -> "$name genre artwork"
        CategoryArtType.FOLDER -> "$name folder artwork"
    }

    val imageRequest = remember(context, artUri, fallbackRes, sizePx) {
        ImageRequest.Builder(context)
            .data(artUri ?: fallbackRes)
            .size(sizePx, sizePx)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .crossfade(true)
            .build()
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .studioGlassBorder(
                shape = shape,
                isDark = isDark,
                accentColor = rimColor,
                accentRimAlpha = if (artUri == null) 0.22f else 0.10f
            )
    ) {
        AsyncImage(
            model = imageRequest,
            placeholder = painterResource(fallbackRes),
            error = painterResource(fallbackRes),
            fallback = painterResource(fallbackRes),
            contentDescription = descLabel,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Theme-reactive procedural cover tile for SonicBloom's 5 built-in Smart Mixes.
 * Draws layered acoustic geometry and a minimal hardware emblem without extra bitmaps.
 */
@Composable
fun SmartMixCoverTile(
    type: SmartPlaylistType,
    size: Dp,
    accentColor: Color,
    secondaryColor: Color,
    tertiaryColor: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp)
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val baseColor = when {
        isDark -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val leadColor = when (type) {
        SmartPlaylistType.LIKED -> accentColor
        SmartPlaylistType.LOSSLESS_VAULT -> secondaryColor
        SmartPlaylistType.UNPLAYED_GEMS -> tertiaryColor
        SmartPlaylistType.MOST_PLAYED -> accentColor
        SmartPlaylistType.RECENTLY_ADDED -> secondaryColor
    }
    val supportColor = when (type) {
        SmartPlaylistType.LIKED -> secondaryColor
        SmartPlaylistType.LOSSLESS_VAULT -> accentColor
        SmartPlaylistType.UNPLAYED_GEMS -> accentColor
        SmartPlaylistType.MOST_PLAYED -> tertiaryColor
        SmartPlaylistType.RECENTLY_ADDED -> tertiaryColor
    }
    val desc = when (type) {
        SmartPlaylistType.LIKED -> "Liked Songs cover"
        SmartPlaylistType.LOSSLESS_VAULT -> "Lossless Vault cover"
        SmartPlaylistType.UNPLAYED_GEMS -> "Unplayed Gems cover"
        SmartPlaylistType.MOST_PLAYED -> "Most Played cover"
        SmartPlaylistType.RECENTLY_ADDED -> "Recently Added cover"
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(baseColor)
            .studioGlassBorder(
                shape = shape,
                isDark = isDark,
                accentColor = leadColor,
                accentRimAlpha = 0.28f
            )
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = minOf(w, h) * 0.5f

            // Ambient corner wash
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        leadColor.copy(alpha = if (isDark) 0.28f else 0.18f),
                        Color.Transparent,
                        supportColor.copy(alpha = if (isDark) 0.18f else 0.12f)
                    ),
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(leadColor.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 1.1f
                ),
                center = Offset(cx, cy),
                radius = r * 1.1f
            )

            // Faint acoustic concentric guide ring
            drawCircle(
                color = leadColor.copy(alpha = 0.20f),
                radius = r * 0.72f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2f)
            )

            val strokeW = (r * 0.11f).coerceAtLeast(2f)
            when (type) {
                SmartPlaylistType.LIKED -> {
                    val pulsePath = Path().apply {
                        val s = r * 0.38f
                        moveTo(cx, cy + s * 0.92f)
                        cubicTo(cx - s * 1.45f, cy + s * 0.05f, cx - s * 1.1f, cy - s * 1.05f, cx, cy - s * 0.28f)
                        cubicTo(cx + s * 1.1f, cy - s * 1.05f, cx + s * 1.45f, cy + s * 0.05f, cx, cy + s * 0.92f)
                        close()
                    }
                    drawPath(pulsePath, color = leadColor.copy(alpha = 0.28f))
                    drawPath(
                        pulsePath,
                        color = leadColor,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                SmartPlaylistType.LOSSLESS_VAULT -> {
                    val diamond = Path().apply {
                        moveTo(cx, cy - r * 0.44f)
                        lineTo(cx + r * 0.40f, cy)
                        lineTo(cx, cy + r * 0.44f)
                        lineTo(cx - r * 0.40f, cy)
                        close()
                    }
                    drawPath(diamond, color = leadColor.copy(alpha = 0.24f))
                    drawPath(
                        diamond,
                        color = leadColor,
                        style = Stroke(width = strokeW, join = StrokeJoin.Round)
                    )
                    // Inner horizontal Hi-Res bars
                    val barY = cy
                    drawLine(
                        color = supportColor.copy(alpha = 0.9f),
                        start = Offset(cx - r * 0.18f, barY),
                        end = Offset(cx + r * 0.18f, barY),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = leadColor.copy(alpha = 0.45f),
                        radius = r * 0.56f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1f)
                    )
                }

                SmartPlaylistType.UNPLAYED_GEMS -> {
                    val star = Path()
                    val outer = r * 0.44f
                    val inner = r * 0.16f
                    for (i in 0 until 8) {
                        val angle = -PI / 2.0 + i * (PI / 4.0)
                        val rad = if (i % 2 == 0) outer else inner
                        val px = cx + (cos(angle) * rad).toFloat()
                        val py = cy + (sin(angle) * rad).toFloat()
                        if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
                    }
                    star.close()
                    drawPath(star, color = leadColor.copy(alpha = 0.30f))
                    drawPath(
                        star,
                        color = leadColor,
                        style = Stroke(width = strokeW * 0.9f, join = StrokeJoin.Round)
                    )
                    drawCircle(
                        color = supportColor,
                        radius = r * 0.08f,
                        center = Offset(cx + r * 0.34f, cy - r * 0.30f)
                    )
                }

                SmartPlaylistType.MOST_PLAYED -> {
                    val barHeights = listOf(0.32f, 0.54f, 0.78f, 0.46f)
                    val totalW = r * 0.92f
                    val slot = totalW / barHeights.size
                    val bw = (slot * 0.58f).coerceAtLeast(2.5f)
                    val startX = cx - totalW / 2f + (slot - bw) / 2f
                    val baseY = cy + r * 0.38f
                    barHeights.forEachIndexed { idx, frac ->
                        val bh = r * 0.80f * frac
                        val bx = startX + idx * slot
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(leadColor, supportColor.copy(alpha = 0.7f)),
                                startY = baseY - bh,
                                endY = baseY
                            ),
                            topLeft = Offset(bx, baseY - bh),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                        )
                    }
                }

                SmartPlaylistType.RECENTLY_ADDED -> {
                    // Spinning arc + center pulse dot
                    drawArc(
                        color = leadColor.copy(alpha = 0.32f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.38f, cy - r * 0.38f),
                        size = Size(r * 0.76f, r * 0.76f),
                        style = Stroke(width = strokeW * 0.85f)
                    )
                    drawArc(
                        color = leadColor,
                        startAngle = -90f,
                        sweepAngle = 225f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.38f, cy - r * 0.38f),
                        size = Size(r * 0.76f, r * 0.76f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawLine(
                        color = supportColor,
                        start = Offset(cx, cy),
                        end = Offset(cx, cy - r * 0.22f),
                        strokeWidth = strokeW * 0.85f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = supportColor,
                        start = Offset(cx, cy),
                        end = Offset(cx + r * 0.16f, cy + r * 0.10f),
                        strokeWidth = strokeW * 0.85f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * Full-screen atmospheric blurred album-art backdrop for Now Playing.
 * Uses Android 12+ hardware `Modifier.blur` over a tiny 128x128 downscaled image,
 * with a rich radial palette wash fallback on API 24-30 and an AMOLED pure-black
 * bottom fade when true-black mode is active.
 */
@Composable
fun BlurredArtworkBackdrop(
    albumArtUri: String?,
    surfaceTint: Color,
    accentColor: Color,
    ambientGlowStrength: Float,
    isAmoledBlack: Boolean,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val context = LocalContext.current
    val background = MaterialTheme.colorScheme.background
    val surface = MaterialTheme.colorScheme.surface
    val isDark = background.luminance() < 0.5f
    val canHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !albumArtUri.isNullOrBlank()
    val safeGlow = ambientGlowStrength.takeIf { it.isFinite() }?.coerceIn(0f, 0.55f) ?: 0.2f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background)
    ) {
        if (canHardwareBlur) {
            AnimatedContent(
                targetState = albumArtUri,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(480)) togetherWith fadeOut(tween(420))
                    }
                },
                label = "np_blurred_art_fade"
            ) { uri ->
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(uri)
                        .size(128, 128)
                        .bitmapConfig(Bitmap.Config.RGB_565)
                        .crossfade(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(56.dp),
                    alpha = if (isAmoledBlack) 0.44f else if (isDark) 0.54f else 0.26f
                )
            }
        }

        // Obsidian / surface gradient scrim preserving text contrast and AMOLED pure-black floor
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to surfaceTint.copy(
                                alpha = when {
                                    isAmoledBlack -> 0.54f
                                    canHardwareBlur && isDark -> 0.48f
                                    isDark -> 0.62f
                                    else -> 0.56f
                                }
                            ),
                            0.46f to background.copy(
                                alpha = when {
                                    isAmoledBlack -> 0.78f
                                    canHardwareBlur && isDark -> 0.70f
                                    isDark -> 0.88f
                                    else -> 0.84f
                                }
                            ),
                            0.84f to (if (isAmoledBlack) Color.Black else background).copy(
                                alpha = if (isAmoledBlack) 0.96f else 0.94f
                            ),
                            1.0f to (if (isAmoledBlack) Color.Black else surface)
                        )
                    )
                )
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = safeGlow),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.30f),
                            radius = size.maxDimension * 0.58f
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.30f),
                        radius = size.maxDimension * 0.58f
                    )
                    if (!canHardwareBlur && safeGlow > 0.01f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    surfaceTint.copy(alpha = (safeGlow * 1.15f).coerceIn(0f, 0.42f)),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.18f, size.height * 0.14f),
                                radius = size.maxDimension * 0.52f
                            ),
                            center = Offset(size.width * 0.18f, size.height * 0.14f),
                            radius = size.maxDimension * 0.52f
                        )
                    }
                }
        )
    }
}
