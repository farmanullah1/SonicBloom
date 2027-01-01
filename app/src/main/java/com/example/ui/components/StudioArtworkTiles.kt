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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.NpBackdropMode
import com.example.data.model.SmartPlaylistType
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalStudioExt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Category artwork tile for Artists, Genres, and Folders with bespoke Liquid Glass
 * fallback illustrations instead of a generic album placeholder.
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
 * Automatic 2x2 album-art collage cover tile for custom playlists with multiple distinct covers.
 * Falls back gracefully to a single cover or Liquid Glass playlist emblem when fewer covers exist.
 */
@Composable
fun PlaylistCollageArtwork(
    artUris: List<String>,
    playlistName: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp)
) {
    val uniqueUris = remember(artUris) { artUris.filter { it.isNotBlank() }.distinct().take(4) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val context = LocalContext.current
    val halfPx = with(LocalDensity.current) { (size / 2).roundToPx().coerceAtLeast(1) }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .studioGlassBorder(
                shape = shape,
                isDark = isDark,
                accentColor = MaterialTheme.colorScheme.primary,
                accentRimAlpha = if (uniqueUris.isNotEmpty()) 0.16f else 0.24f
            )
            .semantics { contentDescription = "$playlistName cover" }
            .testTag("playlist_collage_${playlistName}"),
        contentAlignment = Alignment.Center
    ) {
        when {
            uniqueUris.size >= 4 -> {
                val gap = 1.dp
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CollageCell(context, uniqueUris[0], halfPx, Modifier.weight(1f).fillMaxHeight())
                        Spacer(modifier = Modifier.width(gap))
                        CollageCell(context, uniqueUris[1], halfPx, Modifier.weight(1f).fillMaxHeight())
                    }
                    Spacer(modifier = Modifier.height(gap))
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CollageCell(context, uniqueUris[2], halfPx, Modifier.weight(1f).fillMaxHeight())
                        Spacer(modifier = Modifier.width(gap))
                        CollageCell(context, uniqueUris[3], halfPx, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            uniqueUris.size in 2..3 -> {
                val gap = 1.dp
                Row(modifier = Modifier.fillMaxSize()) {
                    CollageCell(context, uniqueUris[0], halfPx, Modifier.weight(1f).fillMaxHeight())
                    Spacer(modifier = Modifier.width(gap))
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        CollageCell(context, uniqueUris[1], halfPx, Modifier.weight(1f).fillMaxWidth())
                        if (uniqueUris.size == 3) {
                            Spacer(modifier = Modifier.height(gap))
                            CollageCell(context, uniqueUris[2], halfPx, Modifier.weight(1f).fillMaxWidth())
                        }
                    }
                }
            }
            uniqueUris.size == 1 -> {
                TrackArtwork(
                    albumArtUri = uniqueUris.first(),
                    size = size,
                    shape = shape,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(size * 0.44f)
                )
            }
        }
    }
}

@Composable
private fun CollageCell(
    context: android.content.Context,
    uri: String,
    sizePx: Int,
    modifier: Modifier
) {
    val req = remember(context, uri, sizePx) {
        ImageRequest.Builder(context)
            .data(uri)
            .size(sizePx, sizePx)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = req,
        placeholder = painterResource(R.drawable.img_vinyl_bloom_art),
        error = painterResource(R.drawable.img_vinyl_bloom_art),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

/**
 * Theme-reactive procedural cover tile for SonicBloom's 5 built-in Smart Mixes.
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
    val baseColor = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLowest
    val leadColor = when (type) {
        SmartPlaylistType.LIKED, SmartPlaylistType.MOST_PLAYED -> accentColor
        SmartPlaylistType.LOSSLESS_VAULT, SmartPlaylistType.RECENTLY_ADDED -> secondaryColor
        SmartPlaylistType.UNPLAYED_GEMS -> tertiaryColor
    }
    val supportColor = when (type) {
        SmartPlaylistType.LIKED -> secondaryColor
        SmartPlaylistType.LOSSLESS_VAULT, SmartPlaylistType.UNPLAYED_GEMS -> accentColor
        SmartPlaylistType.MOST_PLAYED, SmartPlaylistType.RECENTLY_ADDED -> tertiaryColor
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
                    drawPath(pulsePath, color = leadColor, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                SmartPlaylistType.LOSSLESS_VAULT -> {
                    val diamond = Path().apply {
                        moveTo(cx, cy - r * 0.44f); lineTo(cx + r * 0.40f, cy)
                        lineTo(cx, cy + r * 0.44f); lineTo(cx - r * 0.40f, cy); close()
                    }
                    drawPath(diamond, color = leadColor.copy(alpha = 0.24f))
                    drawPath(diamond, color = leadColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))
                    drawLine(supportColor.copy(alpha = 0.9f), Offset(cx - r * 0.18f, cy), Offset(cx + r * 0.18f, cy), strokeW, StrokeCap.Round)
                    drawCircle(leadColor.copy(alpha = 0.45f), r * 0.56f, Offset(cx, cy), style = Stroke(width = 1f))
                }
                SmartPlaylistType.UNPLAYED_GEMS -> {
                    val star = Path()
                    for (i in 0 until 8) {
                        val angle = -PI / 2.0 + i * (PI / 4.0)
                        val rad = if (i % 2 == 0) r * 0.44f else r * 0.16f
                        val px = cx + (cos(angle) * rad).toFloat()
                        val py = cy + (sin(angle) * rad).toFloat()
                        if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
                    }
                    star.close()
                    drawPath(star, color = leadColor.copy(alpha = 0.30f))
                    drawPath(star, color = leadColor, style = Stroke(width = strokeW * 0.9f, join = StrokeJoin.Round))
                    drawCircle(supportColor, r * 0.08f, Offset(cx + r * 0.34f, cy - r * 0.30f))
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
                            brush = Brush.verticalGradient(listOf(leadColor, supportColor.copy(alpha = 0.7f)), baseY - bh, baseY),
                            topLeft = Offset(bx, baseY - bh),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                        )
                    }
                }
                SmartPlaylistType.RECENTLY_ADDED -> {
                    drawArc(leadColor.copy(alpha = 0.32f), 0f, 360f, false, Offset(cx - r * 0.38f, cy - r * 0.38f), Size(r * 0.76f, r * 0.76f), style = Stroke(width = strokeW * 0.85f))
                    drawArc(leadColor, -90f, 225f, false, Offset(cx - r * 0.38f, cy - r * 0.38f), Size(r * 0.76f, r * 0.76f), style = Stroke(width = strokeW, cap = StrokeCap.Round))
                    drawLine(supportColor, Offset(cx, cy), Offset(cx, cy - r * 0.22f), strokeW * 0.85f, StrokeCap.Round)
                    drawLine(supportColor, Offset(cx, cy), Offset(cx + r * 0.16f, cy + r * 0.10f), strokeW * 0.85f, StrokeCap.Round)
                }
            }
        }
    }
}

/**
 * Full-screen atmospheric blurred album-art backdrop for Now Playing.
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
    val backdropMode = LocalStudioExt.current.npBackdropMode
    val background = MaterialTheme.colorScheme.background
    val surface = MaterialTheme.colorScheme.surface
    val isDark = background.luminance() < 0.5f
    val canHardwareBlur = backdropMode == NpBackdropMode.BLURRED_ART &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !albumArtUri.isNullOrBlank()
    val safeGlow = ambientGlowStrength.takeIf { it.isFinite() }?.coerceIn(0f, 0.55f) ?: 0.2f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isAmoledBlack) Color.Black else background)
    ) {
        if (backdropMode == NpBackdropMode.SOLID) {
            return@Box
        }
        if (canHardwareBlur) {
            AnimatedContent(
                targetState = albumArtUri,
                transitionSpec = {
                    if (reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(480)) togetherWith fadeOut(tween(420))
                },
                label = "np_blurred_art_fade"
            ) { uri ->
                AsyncImage(
                    model = remember(context, uri) {
                        ImageRequest.Builder(context)
                            .data(uri)
                            .size(128, 128)
                            .bitmapConfig(Bitmap.Config.RGB_565)
                            .crossfade(false)
                            .build()
                    },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(56.dp),
                    alpha = if (isAmoledBlack) 0.44f else if (isDark) 0.54f else 0.26f
                )
            }
        }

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
                            0.84f to (if (isAmoledBlack) Color.Black else background).copy(alpha = if (isAmoledBlack) 0.96f else 0.94f),
                            1.0f to (if (isAmoledBlack) Color.Black else surface)
                        )
                    )
                )
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = safeGlow), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.30f),
                            radius = size.maxDimension * 0.58f
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.30f),
                        radius = size.maxDimension * 0.58f
                    )
                    if (backdropMode == NpBackdropMode.MESH || (!canHardwareBlur && safeGlow > 0.01f)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(surfaceTint.copy(alpha = (safeGlow * 1.15f).coerceIn(0f, 0.42f)), Color.Transparent),
                                center = Offset(size.width * 0.18f, size.height * 0.14f),
                                radius = size.maxDimension * 0.52f
                            ),
                            center = Offset(size.width * 0.18f, size.height * 0.14f),
                            radius = size.maxDimension * 0.52f
                        )
                        if (backdropMode == NpBackdropMode.MESH) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(accentColor.copy(alpha = (safeGlow * 0.8f).coerceIn(0f, 0.32f)), Color.Transparent),
                                    center = Offset(size.width * 0.85f, size.height * 0.72f),
                                    radius = size.maxDimension * 0.48f
                                ),
                                center = Offset(size.width * 0.85f, size.height * 0.72f),
                                radius = size.maxDimension * 0.48f
                            )
                        }
                    }
                }
        )
    }
}
